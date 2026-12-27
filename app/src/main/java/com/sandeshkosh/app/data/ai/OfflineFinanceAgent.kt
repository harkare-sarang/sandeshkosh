package com.sandeshkosh.app.data.ai

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.LiteRtLmJniException
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.ThinkingConfig
import com.google.ai.edge.litertlm.tool
import com.sandeshkosh.app.domain.model.AgentCardPayload
import com.sandeshkosh.app.domain.model.HardwareBackend
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

sealed interface AgentStreamEvent {
    data class Token(val accumulatedText: String) : AgentStreamEvent
    data class Completed(
        val finalText: String,
        val cards: List<AgentCardPayload>,
        val usedLlm: Boolean,
    ) : AgentStreamEvent
}

/**
 * Hybrid offline financial assistant:
 * - Tier 1 (Fast Mode / fallback): DeterministicFinanceQueryEngine (0 MB RAM, <10 ms)
 * - Tier 2 (When a .litertlm model is active): Google AI Edge LiteRT-LM with single-owner executor lifecycle.
 */
@Singleton
class OfflineFinanceAgent @Inject constructor(
    private val modelManager: OfflineModelManager,
    private val toolSet: FinanceToolSet,
    private val deterministicEngine: DeterministicFinanceQueryEngine,
) {
    private val singleExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "SandeshKosh-LiteRtLm").apply { isDaemon = true }
    }.asCoroutineDispatcher()

    private var activeEngine: Engine? = null
    private var activeConversation: Conversation? = null
    private var loadedModelPath: String? = null
    private var loadedBackend: HardwareBackend? = null
    private val engineClosed = AtomicBoolean(true)

    fun ask(userQuery: String): Flow<AgentStreamEvent> = flow {
        val activeModel = modelManager.getActiveModelFile()
        if (activeModel == null) {
            val fast = deterministicEngine.execute(userQuery)
            emit(AgentStreamEvent.Completed(fast.summary, fast.cards, usedLlm = false))
            return@flow
        }

        val (spec, modelFile) = activeModel
        val requestedBackend = modelManager.hardwareBackend.first()

        val initialized = ensureEngineAndConversation(modelFile, requestedBackend)
        if (!initialized || activeConversation == null) {
            val fast = deterministicEngine.execute(userQuery)
            emit(AgentStreamEvent.Completed(fast.summary, fast.cards, usedLlm = false))
            return@flow
        }

        val conv = activeConversation!!
        toolSet.beginTurn(userQuery)
        val accumulated = StringBuilder()

        conv.sendMessageAsync(
            userQuery,
            thinkingConfig = ThinkingConfig(enableThinking = false),
        ).collect { msg: Message ->
            val chunk = msg.contents.toString()
            if (chunk.isNotEmpty()) {
                accumulated.append(chunk)
                emit(AgentStreamEvent.Token(accumulated.toString()))
            }
        }

        val cards = toolSet.drainCards()
        val finalText = accumulated.toString().trim().ifBlank {
            "Answered using ${spec.displayName} (Offline)."
        }
        emit(AgentStreamEvent.Completed(finalText, cards, usedLlm = true))
    }.catch {
        val fast = deterministicEngine.execute(userQuery)
        emit(AgentStreamEvent.Completed(fast.summary, fast.cards, usedLlm = false))
    }.flowOn(singleExecutor)

    suspend fun cancelActiveGeneration() = withContext(singleExecutor) {
        runCatching {
            if (activeConversation?.isAlive == true) {
                activeConversation?.cancelProcess()
            }
        }
    }

    suspend fun releaseEngine() = withContext(singleExecutor) {
        closeInternal()
    }

    private fun ensureEngineAndConversation(
        modelFile: File,
        requestedBackend: HardwareBackend,
    ): Boolean {
        if (activeEngine != null &&
            activeConversation != null &&
            loadedModelPath == modelFile.absolutePath &&
            loadedBackend == requestedBackend &&
            !engineClosed.get()
        ) {
            return true
        }

        closeInternal()

        val backendsToTry = when (requestedBackend) {
            HardwareBackend.AUTO_GPU_TO_CPU -> listOf(Backend.GPU(), Backend.CPU())
            HardwareBackend.CPU_ONLY -> listOf(Backend.CPU())
        }

        for (backend in backendsToTry) {
            var candidateEngine: Engine? = null
            try {
                val config = EngineConfig(
                    modelPath = modelFile.absolutePath,
                    backend = backend,
                    maxNumTokens = 2048,
                )
                val engine = Engine(config)
                engine.initialize()
                candidateEngine = engine
                val conv = engine.createConversation(
                    ConversationConfig(
                        systemInstruction = Contents.of(buildSystemPrompt()),
                        tools = listOf(tool(toolSet)),
                    )
                )
                activeEngine = engine
                activeConversation = conv
                loadedModelPath = modelFile.absolutePath
                loadedBackend = requestedBackend
                engineClosed.set(false)
                return true
            } catch (_: LiteRtLmJniException) {
                // Only close if initialize() succeeded
                if (candidateEngine?.isInitialized() == true) {
                    runCatching { candidateEngine.close() }
                }
            } catch (_: Throwable) {
                if (candidateEngine?.isInitialized() == true) {
                    runCatching { candidateEngine.close() }
                }
            }
        }
        return false
    }

    private fun closeInternal() {
        runCatching {
            if (activeConversation?.isAlive == true) {
                activeConversation?.cancelProcess()
            }
            activeConversation?.close()
        }
        activeConversation = null
        if (engineClosed.compareAndSet(false, true)) {
            runCatching {
                if (activeEngine?.isInitialized() == true) {
                    activeEngine?.close()
                }
            }
        }
        activeEngine = null
        loadedModelPath = null
        loadedBackend = null
    }

    private fun buildSystemPrompt(): String {
        val today = SimpleDateFormat("yyyy-MM-dd (EEEE)", Locale.ENGLISH).format(Date())
        return """
            You are SandeshKosh, a 100% offline Indian personal finance assistant.
            Current Date: $today
            Always call the provided SQLite tools for amounts, dates, bills, and balances—never guess or compute totals yourself.
            Keep replies concise (1-3 sentences), use ₹ for INR, and preserve biometric privacy when balances are locked.
        """.trimIndent()
    }
}
