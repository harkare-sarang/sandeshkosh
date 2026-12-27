package com.sandeshkosh.app.data.ai

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.sandeshkosh.app.data.preferences.UserPreferencesDataStore
import com.sandeshkosh.app.domain.model.HardwareBackend
import com.sandeshkosh.app.domain.model.OfflineModelSpec
import com.sandeshkosh.app.domain.model.OfflineModelStatus
import com.sandeshkosh.app.domain.model.OfflineModelTier
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

data class ModelImportProgress(
    val modelId: String,
    val bytesCopied: Long,
    val totalBytes: Long,
) {
    val fraction: Float
        get() = if (totalBytes > 0L) (bytesCopied.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
}

/**
 * Manages curated & custom .litertlm models stored inside app-private filesDir/models/
 * with zero network permissions (downloads open in external browser; imports use SAF).
 */
@Singleton
class OfflineModelManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferences: UserPreferencesDataStore,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val modelsDir: File by lazy {
        File(context.filesDir, "models").apply { mkdirs() }
    }

    private val localInventoryRefresh = MutableStateFlow(0)
    private val _importProgress = MutableStateFlow<ModelImportProgress?>(null)
    val importProgress: Flow<ModelImportProgress?> = _importProgress

    val activeModelId: Flow<String?> = preferences.aiActiveModelId
    val hardwareBackend: Flow<HardwareBackend> = preferences.aiHardwareBackend

    fun getDeviceRamGb(): Double {
        val am = context.getSystemService(ActivityManager::class.java) ?: return 6.0
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        return info.totalMem.toDouble() / (1024.0 * 1024.0 * 1024.0)
    }

    fun observeModels(): Flow<List<OfflineModelStatus>> = combine(
        preferences.aiActiveModelId,
        preferences.aiCustomModelsJson,
        localInventoryRefresh,
    ) { activeId, customJson, _ ->
        val customSpecs = decodeCustomModels(customJson)
        val allSpecs = CURATED_MODELS + customSpecs
        val recommendedId = recommendedModelIdForRamGb(getDeviceRamGb())

        allSpecs.map { spec ->
            val file = File(modelsDir, spec.fileName)
            val installed = file.exists() && file.length() >= MIN_MODEL_BYTES
            OfflineModelStatus(
                spec = spec,
                isInstalled = installed,
                isRecommended = spec.id == recommendedId,
                isActive = installed && activeId == spec.id,
                localPath = if (installed) file.absolutePath else null,
                actualSizeBytes = if (installed) file.length() else 0L,
            )
        }
    }

    suspend fun getActiveModelFile(): Pair<OfflineModelSpec, File>? = withContext(Dispatchers.IO) {
        val activeId = preferences.aiActiveModelId.first() ?: return@withContext null
        val customSpecs = decodeCustomModels(preferences.aiCustomModelsJson.first())
        val spec = (CURATED_MODELS + customSpecs).firstOrNull { it.id == activeId } ?: return@withContext null
        val file = File(modelsDir, spec.fileName)
        if (file.exists() && file.length() >= MIN_MODEL_BYTES) spec to file else null
    }

    suspend fun activateFastMode() {
        preferences.setAiActiveModelId(null)
    }

    suspend fun activateModel(modelId: String) {
        preferences.setAiActiveModelId(modelId)
    }

    suspend fun setHardwareBackend(backend: HardwareBackend) {
        preferences.setAiHardwareBackend(backend)
    }

    suspend fun deleteModel(modelId: String) = withContext(Dispatchers.IO) {
        val customSpecs = decodeCustomModels(preferences.aiCustomModelsJson.first())
        val spec = (CURATED_MODELS + customSpecs).firstOrNull { it.id == modelId } ?: return@withContext
        val file = File(modelsDir, spec.fileName)
        if (file.exists()) {
            file.delete()
        }
        if (spec.isCustom) {
            val remaining = customSpecs.filterNot { it.id == modelId }
            preferences.setAiCustomModelsJson(json.encodeToString(remaining))
        }
        if (preferences.aiActiveModelId.first() == modelId) {
            preferences.setAiActiveModelId(null)
        }
        localInventoryRefresh.value += 1
    }

    suspend fun importModelFromUri(
        uri: Uri,
        expectedModelId: String? = null,
    ): Result<OfflineModelSpec> = withContext(Dispatchers.IO) {
        runCatching {
            val (displayName, reportedSize) = queryUriMeta(uri)
            val safeName = displayName.ifBlank { "custom_model.litertlm" }
            require(isValidLitertLmFileName(safeName)) {
                "Please select a valid .litertlm model file"
            }

            val matchedCatalog = expectedModelId?.let { id ->
                CURATED_MODELS.firstOrNull { it.id == id }
            } ?: CURATED_MODELS.firstOrNull {
                it.fileName.equals(safeName, ignoreCase = true)
            }

            val targetSpec = matchedCatalog ?: OfflineModelSpec(
                id = "custom_${safeName.lowercase().replace(Regex("[^a-z0-9]+"), "_")}",
                displayName = safeName.removeSuffix(".litertlm"),
                sizeLabel = formatSizeMbOrGb(reportedSize),
                approxSizeBytes = reportedSize,
                ramGuidance = "Custom local model",
                capabilityNote = "User-imported LiteRT-LM model",
                fileName = safeName,
                tier = OfflineModelTier.CUSTOM,
                isCustom = true,
            )

            val destFile = File(modelsDir, targetSpec.fileName)
            val tempFile = File(modelsDir, "${targetSpec.fileName}.tmp")
            _importProgress.value = ModelImportProgress(targetSpec.id, 0L, reportedSize)

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var copied = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        copied += read
                        _importProgress.value = ModelImportProgress(targetSpec.id, copied, reportedSize)
                    }
                    output.flush()
                }
            } ?: error("Unable to open selected file")

            if (tempFile.length() < MIN_MODEL_BYTES) {
                tempFile.delete()
                error("Selected .litertlm file is too small (${tempFile.length()} bytes)")
            }

            if (destFile.exists()) destFile.delete()
            check(tempFile.renameTo(destFile)) { "Failed to save model locally" }

            if (targetSpec.isCustom) {
                val existing = decodeCustomModels(preferences.aiCustomModelsJson.first())
                val updated = existing.filterNot { it.id == targetSpec.id } + targetSpec
                preferences.setAiCustomModelsJson(json.encodeToString(updated))
            }

            preferences.setAiActiveModelId(targetSpec.id)
            localInventoryRefresh.value += 1
            _importProgress.value = null
            targetSpec
        }.onFailure {
            _importProgress.value = null
        }
    }

    private fun queryUriMeta(uri: Uri): Pair<String, Long> {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: ""
        var size = 0L
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) name = cursor.getString(nameIdx).orEmpty()
                if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
            }
        }
        return name to size
    }

    private fun decodeCustomModels(raw: String): List<OfflineModelSpec> =
        runCatching { json.decodeFromString<List<OfflineModelSpec>>(raw) }.getOrDefault(emptyList())

    companion object {
        const val MIN_MODEL_BYTES = 10L * 1024L * 1024L // 10 MB minimum sanity check

        val CURATED_MODELS = listOf(
            OfflineModelSpec(
                id = "qwen3_1_7b_int4",
                displayName = "Qwen3 1.7B (INT4)",
                sizeLabel = "932 MB",
                approxSizeBytes = 932L * 1024L * 1024L,
                ramGuidance = "Best for 6–8 GB RAM",
                capabilityNote = "Multi-filter spends & bills",
                fileName = "Qwen3-1.7B_dynamic_wi4b32_afp32.litertlm",
                downloadUrl = "https://huggingface.co/litert-community/Qwen3-1.7B/resolve/main/Qwen3-1.7B_dynamic_wi4b32_afp32.litertlm?download=true",
                tier = OfflineModelTier.BALANCED,
            ),
            OfflineModelSpec(
                id = "qwen3_0_6b_int4",
                displayName = "Qwen3 0.6B (INT4)",
                sizeLabel = "328 MB",
                approxSizeBytes = 328L * 1024L * 1024L,
                ramGuidance = "Best for 4–6 GB RAM",
                capabilityNote = "Fast tool calling",
                fileName = "Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",
                downloadUrl = "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm?download=true",
                tier = OfflineModelTier.LIGHTWEIGHT,
            ),
            OfflineModelSpec(
                id = "gemma_4_e2b",
                displayName = "Gemma 4 E2B",
                sizeLabel = "2.48 GB",
                approxSizeBytes = 2540L * 1024L * 1024L,
                ramGuidance = "Best for 8–12 GB RAM",
                capabilityNote = "Rich summaries",
                fileName = "gemma-4-E2B-it.litertlm",
                downloadUrl = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm?download=true",
                tier = OfflineModelTier.FLAGSHIP,
            ),
        )

        fun recommendedModelIdForRamGb(ramGb: Double): String = when {
            ramGb <= 5.5 -> "qwen3_0_6b_int4"
            ramGb <= 9.5 -> "qwen3_1_7b_int4"
            else -> "gemma_4_e2b"
        }

        fun isValidLitertLmFileName(name: String): Boolean =
            name.trim().lowercase().endsWith(".litertlm")

        private fun formatSizeMbOrGb(bytes: Long): String {
            if (bytes <= 0L) return "Custom"
            val gb = bytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
            return if (gb >= 1.0) String.format("%.2f GB", gb)
            else "${(bytes / (1024L * 1024L)).coerceAtLeast(1L)} MB"
        }
    }
}
