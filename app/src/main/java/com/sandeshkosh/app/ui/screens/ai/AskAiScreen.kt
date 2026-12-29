package com.sandeshkosh.app.ui.screens.ai

import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sandeshkosh.app.R
import com.sandeshkosh.app.domain.model.AgentCardPayload
import com.sandeshkosh.app.domain.model.SimSlot
import com.sandeshkosh.app.domain.model.TxCardItem
import com.sandeshkosh.app.domain.model.formatInrFromPaise
import com.sandeshkosh.app.ui.components.glass.AccentGradientPillButton
import com.sandeshkosh.app.ui.components.glass.AmbientGlassScaffold
import com.sandeshkosh.app.ui.components.glass.GlassCard
import com.sandeshkosh.app.ui.components.matte.MatteBadge
import com.sandeshkosh.app.ui.components.matte.MatteBottomSheet
import com.sandeshkosh.app.ui.components.matte.MatteDivider
import com.sandeshkosh.app.ui.components.matte.MattePill
import com.sandeshkosh.app.ui.components.matte.SimBadgePill
import com.sandeshkosh.app.ui.theme.LocalMattePalette
import com.sandeshkosh.app.ui.theme.SandeshCorner
import com.sandeshkosh.app.ui.theme.SandeshMonoType
import com.sandeshkosh.app.ui.theme.SandeshSpacing
import com.sandeshkosh.app.ui.util.MessageDateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun AskAiScreen(
    onBackClick: () -> Unit,
    onOpenModelManager: () -> Unit,
    onOpenThread: (threadId: Long) -> Unit,
    viewModel: AskAiViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val listState = rememberLazyListState()

    LaunchedEffect(uiState.messages.size, uiState.isGenerating) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    val bioTitle = stringResource(R.string.finance_biometric_title)
    val bioSubtitle = stringResource(R.string.finance_biometric_subtitle)

    fun triggerBiometricUnlock(pendingQuery: String) {
        val activity = context as? FragmentActivity ?: run {
            viewModel.onBiometricUnlocked(pendingQuery)
            return
        }
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (BiometricManager.from(activity).canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            viewModel.onBiometricUnlocked(pendingQuery)
            return
        }
        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    viewModel.onBiometricUnlocked(pendingQuery)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON
                    ) {
                        Toast.makeText(activity, errString, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
        runCatching {
            prompt.authenticate(
                BiometricPrompt.PromptInfo.Builder()
                    .setTitle(bioTitle)
                    .setSubtitle(bioSubtitle)
                    .setAllowedAuthenticators(authenticators)
                    .build()
            )
        }.onFailure { viewModel.onBiometricUnlocked(pendingQuery) }
    }

    AskAiScreenContent(
        uiState = uiState,
        listState = listState,
        onBackClick = onBackClick,
        onOpenModelManager = onOpenModelManager,
        onOpenThread = onOpenThread,
        onClearChat = viewModel::clearChat,
        onInspectTransaction = viewModel::inspectTransaction,
        onDismissInspection = viewModel::dismissInspection,
        onSendQuery = viewModel::sendQuery,
        onUpdateInput = viewModel::updateInput,
        onStopGeneration = viewModel::stopGeneration,
        onTriggerBiometricUnlock = ::triggerBiometricUnlock,
    )
}

@Composable
internal fun AskAiScreenContent(
    uiState: AskAiUiState,
    listState: LazyListState = rememberLazyListState(),
    onBackClick: () -> Unit = {},
    onOpenModelManager: () -> Unit = {},
    onOpenThread: (threadId: Long) -> Unit = {},
    onClearChat: () -> Unit = {},
    onInspectTransaction: (TxCardItem) -> Unit = {},
    onDismissInspection: () -> Unit = {},
    onSendQuery: (String?) -> Unit = {},
    onUpdateInput: (String) -> Unit = {},
    onStopGeneration: () -> Unit = {},
    onTriggerBiometricUnlock: (String) -> Unit = {},
) {
    val palette = LocalMattePalette.current
    var expandedTransactionsCard by remember { mutableStateOf<AgentCardPayload.TransactionsCard?>(null) }

    val engineName = uiState.activeModelName?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.ai_fast_mode_badge)

    AmbientGlassScaffold {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding(),
        ) {
            // 1. Clean Warm Frosted Header + On-Device Status Pill
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = SandeshSpacing.sm),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SandeshSpacing.sm, vertical = SandeshSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = palette.onSurface,
                        )
                    }
                    Text(
                        text = stringResource(R.string.ai_title),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = palette.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onClearChat) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = palette.onSurfaceMuted,
                        )
                    }
                }

                // Tappable frosted On-Device Engine Badge Pill (matches reference mockup)
                Row(
                    modifier = Modifier
                        .padding(horizontal = SandeshSpacing.lg)
                        .shadow(
                            elevation = if (!palette.isAmoled && !palette.isDark) 4.dp else 0.dp,
                            shape = CircleShape,
                            ambientColor = palette.glassShadowColor,
                            spotColor = palette.glassShadowColor,
                        )
                        .clip(CircleShape)
                        .background(palette.glassSurface)
                        .border(1.dp, palette.glassBorderStart, CircleShape)
                        .clickable(onClick = onOpenModelManager)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = stringResource(R.string.ai_header_status_pill, engineName),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = palette.onSurfaceMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.height(SandeshSpacing.sm))
                HorizontalDivider(thickness = 0.5.dp, color = palette.glassHairline)
            }

            // 2. Chat Feed
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(
                    horizontal = SandeshSpacing.lg,
                    vertical = SandeshSpacing.md,
                ),
                verticalArrangement = Arrangement.spacedBy(SandeshSpacing.md),
            ) {
                item(key = "ai_greeting_header") {
                    Text(
                        text = stringResource(R.string.ai_greeting_headline),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = palette.onSurfaceMuted,
                        modifier = Modifier.padding(bottom = SandeshSpacing.xs),
                    )
                }

                items(
                    items = uiState.messages,
                    key = { it.id },
                ) { msg ->
                    if (msg.isUser) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.CenterEnd,
                        ) {
                            Column(
                                modifier = Modifier
                                    .widthIn(max = 310.dp)
                                    .shadow(
                                        elevation = if (!palette.isAmoled && !palette.isDark) 6.dp else 0.dp,
                                        shape = RoundedCornerShape(
                                            topStart = 20.dp,
                                            topEnd = 20.dp,
                                            bottomStart = 20.dp,
                                            bottomEnd = 6.dp,
                                        ),
                                        ambientColor = palette.glassShadowColor,
                                        spotColor = palette.glassShadowColor,
                                    )
                                    .clip(
                                        RoundedCornerShape(
                                            topStart = 20.dp,
                                            topEnd = 20.dp,
                                            bottomStart = 20.dp,
                                            bottomEnd = 6.dp,
                                        )
                                    )
                                    .background(palette.accentContainer)
                                    .border(
                                        width = 1.dp,
                                        color = palette.primary.copy(alpha = if (palette.isDark) 0.35f else 0.22f),
                                        shape = RoundedCornerShape(
                                            topStart = 20.dp,
                                            topEnd = 20.dp,
                                            bottomStart = 20.dp,
                                            bottomEnd = 6.dp,
                                        ),
                                    )
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.onSurface,
                                )
                                Text(
                                    text = MessageDateTimeFormatter.formatCompactTimestamp(msg.timestamp),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = palette.onSurfaceMuted,
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(SandeshSpacing.sm),
                        ) {
                            if (msg.isStreaming && msg.text.isBlank()) {
                                AiProcessingGlassCard(engineName = engineName)
                            } else {
                                if (msg.text.isNotBlank()) {
                                    GlassCard(
                                        modifier = Modifier.fillMaxWidth(),
                                        cornerRadius = SandeshCorner.card,
                                        contentPadding = SandeshSpacing.lg,
                                        elevation = 8.dp,
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(SandeshSpacing.sm)) {
                                            Text(
                                                text = msg.text,
                                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                                                color = palette.onSurface,
                                            )
                                            if (msg.isStreaming) {
                                                StreamingPulseIndicator()
                                            }
                                        }
                                    }
                                }
                                msg.cards.forEach { card ->
                                    AgentCardRenderer(
                                        card = card,
                                        onTxClick = onInspectTransaction,
                                        onExpandTx = { expandedTransactionsCard = it },
                                        onUnlockBiometric = onTriggerBiometricUnlock,
                                        onOpenThread = onOpenThread,
                                    )
                                }
                            }
                        }
                    }
                }

                // Fallback processing card when isGenerating is true before placeholder assistant message arrives
                val lastIsStreamingBlank = uiState.messages.lastOrNull()?.let { !it.isUser && it.isStreaming && it.text.isBlank() } == true
                if (uiState.isGenerating && !lastIsStreamingBlank && uiState.messages.lastOrNull()?.isUser == true) {
                    item(key = "ai_processing_active") {
                        AiProcessingGlassCard(engineName = engineName)
                    }
                }
            }

            // 3. Starter Prompt Frosted Chips
            val prompts = listOf(
                stringResource(R.string.ai_prompt_bills_week),
                stringResource(R.string.ai_prompt_compare),
                stringResource(R.string.ai_prompt_top_merchants),
                stringResource(R.string.ai_prompt_month_spend),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = SandeshSpacing.lg, vertical = SandeshSpacing.xs),
                horizontalArrangement = Arrangement.spacedBy(SandeshSpacing.sm),
            ) {
                prompts.forEachIndexed { idx, prompt ->
                    MattePill(
                        text = prompt,
                        selected = idx == 1,
                        onClick = { onSendQuery(prompt) },
                    )
                }
            }

            // 4. Floating Frosted Composer Pill (strictly zero microphone / zero RECORD_AUDIO)
            val canSend = uiState.inputText.isNotBlank()
            val sendGradient = Brush.horizontalGradient(
                listOf(palette.accentGradientStart, palette.accentGradientEnd)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SandeshSpacing.lg, vertical = SandeshSpacing.sm)
                    .shadow(
                        elevation = if (!palette.isAmoled) 10.dp else 0.dp,
                        shape = CircleShape,
                        ambientColor = palette.glassShadowColor,
                        spotColor = palette.glassShadowColor,
                    )
                    .clip(CircleShape)
                    .background(palette.glassSurface)
                    .border(
                        width = 1.dp,
                        brush = Brush.horizontalGradient(
                            listOf(palette.glassBorderStart, palette.glassBorderEnd)
                        ),
                        shape = CircleShape,
                    )
                    .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(18.dp),
                )

                BasicTextField(
                    value = uiState.inputText,
                    onValueChange = onUpdateInput,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.onSurface),
                    cursorBrush = SolidColor(palette.primary),
                    maxLines = 3,
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 8.dp),
                    decorationBox = { inner ->
                        if (uiState.inputText.isEmpty()) {
                            Text(
                                text = stringResource(R.string.ai_composer_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onSurfaceMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        inner()
                    },
                )

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .shadow(
                            elevation = if (!palette.isAmoled && (uiState.isGenerating || canSend)) 8.dp else 0.dp,
                            shape = CircleShape,
                            ambientColor = palette.accentGradientEnd.copy(alpha = 0.45f),
                            spotColor = palette.accentGradientEnd.copy(alpha = 0.45f),
                        )
                        .clip(CircleShape)
                        .then(
                            if (uiState.isGenerating || canSend) {
                                Modifier.background(sendGradient)
                            } else {
                                Modifier.background(palette.iconBadgeBg)
                            }
                        )
                        .clickable(enabled = uiState.isGenerating || canSend) {
                            if (uiState.isGenerating) {
                                onStopGeneration()
                            } else {
                                onSendQuery(null)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (uiState.isGenerating) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = if (uiState.isGenerating || canSend) Color.White else palette.onSurfaceMuted,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }

            // 5. Verified On-Device Privacy Caption
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = SandeshSpacing.sm),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = palette.onSurfaceMuted,
                    modifier = Modifier.size(12.dp),
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = stringResource(R.string.ai_privacy_verified_footer),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = palette.onSurfaceMuted,
                )
            }
        }
    }

    expandedTransactionsCard?.let { card ->
        MatteBottomSheet(onDismissRequest = { expandedTransactionsCard = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "${card.title} • ${card.rangeLabel}",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.onSurface,
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(card.transactions, key = { it.id }) { tx ->
                        TxCardRow(
                            tx = tx,
                            onClick = {
                                expandedTransactionsCard = null
                                onInspectTransaction(tx)
                            },
                        )
                    }
                }
            }
        }
    }

    uiState.inspectedTx?.let { tx ->
        MatteBottomSheet(onDismissRequest = onDismissInspection) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.finance_source_sms_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.onSurface,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = uiState.inspectedSourceSms?.address ?: tx.accountName,
                        style = SandeshMonoType.medium,
                        color = palette.primary,
                    )
                    SimBadgePill(
                        simSlot = SimSlot.fromSlotNumber(uiState.inspectedSourceSms?.simSlot ?: 0)
                    )
                }
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = SandeshCorner.innerPill,
                    contentPadding = 12.dp,
                    elevation = 0.dp,
                ) {
                    Text(
                        text = uiState.inspectedSourceSms?.body ?: "${tx.merchant} • ${
                            MessageDateTimeFormatter.formatFinanceTimestamp(tx.timestamp)
                        }",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onSurface,
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    MattePill(
                        text = stringResource(R.string.finance_view_in_thread),
                        selected = true,
                        onClick = {
                            val tid = tx.threadId
                            onDismissInspection()
                            onOpenThread(tid)
                        },
                    )
                }
            }
        }
    }
}

/**
 * Pure-Compose Warm Frosted Glass AI processing animation:
 * rotating warm amber->tangerine orbital sparkle ring, staggered 3-dot wave,
 * animated cycling on-device step caption, and shimmering skeleton bars.
 */
@Composable
private fun AiProcessingGlassCard(
    engineName: String,
) {
    val palette = LocalMattePalette.current
    val transition = rememberInfiniteTransition(label = "ask_ai_processing")

    val orbitAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orbit_angle",
    )

    val wavePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wave_phase",
    )

    val shimmerProgress by transition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmer_progress",
    )

    val stepCycle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "step_cycle",
    )

    val statusText = when (stepCycle.toInt().coerceIn(0, 2)) {
        0 -> stringResource(R.string.ai_processing_searching)
        1 -> stringResource(R.string.ai_processing_computing)
        else -> stringResource(R.string.ai_processing_formatting)
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = SandeshCorner.card,
        contentPadding = SandeshSpacing.lg,
        elevation = 10.dp,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(SandeshSpacing.md)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SandeshSpacing.md),
            ) {
                // Animated Orbital Sparkle Ring
                Box(
                    modifier = Modifier.size(36.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeW = 2.5.dp.toPx()
                        drawCircle(
                            color = palette.chartTrack,
                            radius = (size.minDimension - strokeW) / 2f,
                            style = Stroke(width = strokeW),
                        )
                        rotate(degrees = orbitAngle) {
                            drawArc(
                                brush = Brush.sweepGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        palette.accentGradientStart,
                                        palette.accentGradientEnd,
                                    )
                                ),
                                startAngle = 0f,
                                sweepAngle = 250f,
                                useCenter = false,
                                topLeft = Offset(strokeW / 2f, strokeW / 2f),
                                size = Size(size.width - strokeW, size.height - strokeW),
                                style = Stroke(width = strokeW, cap = StrokeCap.Round),
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = stringResource(R.string.ai_processing_sub, engineName),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = palette.onSurfaceMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Staggered 3-Dot Wave
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(3) { idx ->
                        val offsetY = (sin(wavePhase - idx * 0.9f) * 3.5f).dp
                        val alpha = (0.45f + 0.55f * ((sin(wavePhase - idx * 0.9f) + 1f) / 2f))
                        Box(
                            modifier = Modifier
                                .offset(y = offsetY)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(palette.primary.copy(alpha = alpha)),
                        )
                    }
                }
            }

            // Shimmering Skeleton Lines
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ShimmerSkeletonBar(widthFraction = 0.92f, progress = shimmerProgress)
                ShimmerSkeletonBar(widthFraction = 0.68f, progress = shimmerProgress)
            }
        }
    }
}

@Composable
private fun ShimmerSkeletonBar(
    widthFraction: Float,
    progress: Float,
) {
    val palette = LocalMattePalette.current
    Canvas(
        modifier = Modifier
            .fillMaxWidth(widthFraction)
            .height(9.dp)
            .clip(CircleShape),
    ) {
        val shimmerX = size.width * progress
        val band = size.width * 0.35f
        val brush = Brush.horizontalGradient(
            colors = listOf(
                palette.chartTrack,
                palette.accentGradientStart.copy(alpha = if (palette.isDark) 0.30f else 0.24f),
                palette.chartTrack,
            ),
            startX = shimmerX - band,
            endX = shimmerX + band,
        )
        drawRoundRect(
            brush = brush,
            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
        )
    }
}

@Composable
private fun StreamingPulseIndicator() {
    val palette = LocalMattePalette.current
    val transition = rememberInfiniteTransition(label = "streaming_pulse")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulse_phase",
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) { idx ->
            val alpha = 0.35f + 0.65f * ((sin(phase - idx * 0.85f) + 1f) / 2f)
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(palette.primary.copy(alpha = alpha)),
            )
        }
    }
}

/**
 * Pure-Compose 10-segment amber->tangerine progress bar matching the Ask SandeshKosh reference mockup.
 */
@Composable
private fun SegmentedSpendBlocks(
    fraction: Float,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMattePalette.current
    val filledCount = (fraction.coerceIn(0f, 1f) * 10f).toInt().coerceIn(1, 10)

    Canvas(
        modifier = modifier
            .width(94.dp)
            .height(10.dp),
    ) {
        val blocks = 10
        val gap = 3.dp.toPx()
        val blockW = (size.width - gap * (blocks - 1)) / blocks
        val blockH = size.height
        val cr = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx())
        val activeBrush = Brush.horizontalGradient(
            colors = listOf(palette.accentGradientStart, palette.accentGradientEnd),
            startX = 0f,
            endX = size.width,
        )
        for (i in 0 until blocks) {
            val left = i * (blockW + gap)
            if (i < filledCount) {
                drawRoundRect(
                    brush = activeBrush,
                    topLeft = Offset(left, 0f),
                    size = Size(blockW, blockH),
                    cornerRadius = cr,
                )
            } else {
                drawRoundRect(
                    color = palette.chartTrack,
                    topLeft = Offset(left, 0f),
                    size = Size(blockW, blockH),
                    cornerRadius = cr,
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
        }
    }
}

@Composable
private fun AgentCardRenderer(
    card: AgentCardPayload,
    onTxClick: (TxCardItem) -> Unit,
    onExpandTx: (AgentCardPayload.TransactionsCard) -> Unit,
    onUnlockBiometric: (String) -> Unit,
    onOpenThread: (Long) -> Unit,
) {
    val palette = LocalMattePalette.current
    when (card) {
        is AgentCardPayload.BillsSummaryCard -> {
            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = SandeshSpacing.lg, elevation = 8.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "BILLS SUMMARY • ${card.rangeLabel}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.primary,
                        )
                        MatteBadge(
                            text = "${card.billCount}",
                            containerColor = palette.accentContainer,
                            contentColor = palette.primary,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        KpiColumn("Total", formatInrFromPaise(card.totalAmountPaise), palette.onSurface)
                        KpiColumn("Paid", formatInrFromPaise(card.paidAmountPaise), palette.success)
                        KpiColumn("Due", formatInrFromPaise(card.dueAmountPaise), palette.primary)
                    }
                    if (card.bills.isNotEmpty()) {
                        MatteDivider()
                        card.bills.take(5).forEachIndexed { idx, bill ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = bill.threadId != null) {
                                        bill.threadId?.let(onOpenThread)
                                    }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bill.biller,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.onSurface,
                                    )
                                    Text(
                                        text = bill.dueDateText,
                                        style = SandeshMonoType.small,
                                        color = palette.onSurfaceMuted,
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    bill.amountPaise?.let { amt ->
                                        Text(
                                            text = formatInrFromPaise(amt),
                                            style = SandeshMonoType.medium.copy(fontWeight = FontWeight.Bold),
                                            color = palette.onSurface,
                                        )
                                    }
                                    val statusColor = when (bill.status) {
                                        "PAID" -> palette.success
                                        "OVERDUE" -> palette.danger
                                        else -> palette.primary
                                    }
                                    MatteBadge(
                                        text = bill.status,
                                        containerColor = palette.glassInnerPillBg,
                                        contentColor = statusColor,
                                    )
                                }
                            }
                            if (idx < minOf(4, card.bills.lastIndex)) MatteDivider()
                        }
                    }
                }
            }
        }

        is AgentCardPayload.TransactionsCard -> {
            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = SandeshSpacing.lg, elevation = 8.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${card.title} • ${card.accountLabel}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.primary,
                            modifier = Modifier.weight(1f),
                        )
                        MatteBadge(
                            text = card.rangeLabel,
                            containerColor = palette.glassInnerPillBg,
                            contentColor = palette.onSurfaceMuted,
                        )
                    }
                    val showCredit = card.totalDebitPaise == 0L && card.totalCreditPaise > 0L
                    val bigTotal = if (showCredit) {
                        formatInrFromPaise(card.totalCreditPaise, includePlusSign = true)
                    } else {
                        formatInrFromPaise(card.totalDebitPaise, isDebit = true)
                    }
                    Text(
                        text = bigTotal,
                        style = SandeshMonoType.large.copy(fontWeight = FontWeight.Bold),
                        color = if (showCredit) palette.success else palette.danger,
                    )
                    Text(
                        text = "${card.count} txns • Avg ${formatInrFromPaise(card.averagePaise)}",
                        style = SandeshMonoType.small,
                        color = palette.onSurfaceMuted,
                    )
                    if (card.transactions.isNotEmpty()) {
                        MatteDivider()
                        card.transactions.take(3).forEachIndexed { idx, tx ->
                            TxCardRow(tx = tx, onClick = { onTxClick(tx) })
                            if (idx < minOf(2, card.transactions.lastIndex)) MatteDivider()
                        }
                    }
                    if (card.transactions.size > 3) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onExpandTx(card) }
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.ai_view_all_tx, card.count),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.primary,
                            )
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }

        is AgentCardPayload.SpendingBreakdownCard -> {
            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = SandeshSpacing.lg, elevation = 8.dp) {
                val maxPaise = (card.rows.maxOfOrNull { it.totalPaise } ?: card.grandTotalPaise).coerceAtLeast(1L)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = card.title,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.primary,
                        )
                        Text(
                            text = formatInrFromPaise(card.grandTotalPaise),
                            style = SandeshMonoType.medium.copy(fontWeight = FontWeight.Bold),
                            color = palette.onSurface,
                        )
                    }
                    MatteDivider()
                    card.rows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(SandeshSpacing.sm),
                        ) {
                            Text(
                                text = row.label,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = palette.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            SegmentedSpendBlocks(
                                fraction = (row.totalPaise.toFloat() / maxPaise.toFloat()),
                            )
                            Text(
                                text = "${formatInrFromPaise(row.totalPaise)} • ${row.count}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = palette.onSurface,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        is AgentCardPayload.PeriodComparisonCard -> {
            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = SandeshSpacing.lg, elevation = 8.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = card.subject,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.primary,
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        KpiColumn(card.labelA, formatInrFromPaise(card.totalAPaise), palette.onSurface)
                        KpiColumn(card.labelB, formatInrFromPaise(card.totalBPaise), palette.onSurface)
                        KpiColumn(
                            "Delta",
                            String.format(Locale.ENGLISH, "%.1f%%", card.percentChange),
                            if (card.deltaPaise > 0) palette.danger else palette.success,
                        )
                    }
                }
            }
        }

        is AgentCardPayload.BalancesCard -> {
            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = SandeshSpacing.lg, elevation = 8.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    card.accounts.forEachIndexed { idx, acc ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(acc.accountLabel, style = MaterialTheme.typography.titleSmall, color = palette.onSurface)
                            Text(formatInrFromPaise(acc.balancePaise), style = SandeshMonoType.medium.copy(fontWeight = FontWeight.Bold), color = palette.success)
                        }
                        if (idx < card.accounts.lastIndex) MatteDivider()
                    }
                }
            }
        }

        is AgentCardPayload.BiometricLockCard -> {
            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = SandeshSpacing.xl, elevation = 10.dp) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(SandeshSpacing.md),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.ai_balances_hidden_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.onSurface,
                        )
                    }
                    Text(
                        text = stringResource(R.string.ai_balances_hidden_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.onSurfaceMuted,
                    )
                    AccentGradientPillButton(
                        text = stringResource(R.string.ai_unlock_fingerprint),
                        leadingIcon = Icons.Rounded.Fingerprint,
                        onClick = { onUnlockBiometric(card.pendingQuery) },
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
            }
        }

        is AgentCardPayload.MessagesSearchCard -> {
            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = SandeshSpacing.lg, elevation = 8.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    card.items.take(4).forEachIndexed { idx, item ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenThread(item.threadId) }
                                .padding(vertical = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(item.sender, style = MaterialTheme.typography.titleSmall, color = palette.primary)
                                Text(MessageDateTimeFormatter.formatCompactTimestamp(item.timestamp), style = SandeshMonoType.small, color = palette.onSurfaceMuted)
                            }
                            Text(item.snippet, style = MaterialTheme.typography.bodySmall, color = palette.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        if (idx < minOf(3, card.items.lastIndex)) MatteDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiColumn(label: String, value: String, color: Color) {
    val palette = LocalMattePalette.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = palette.onSurfaceMuted)
        Text(text = value, style = SandeshMonoType.medium.copy(fontWeight = FontWeight.Bold), color = color)
    }
}

@Composable
private fun TxCardRow(
    tx: TxCardItem,
    onClick: () -> Unit,
) {
    val palette = LocalMattePalette.current
    val isDebit = tx.direction == "DEBIT"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = tx.merchant,
                style = MaterialTheme.typography.titleSmall,
                color = palette.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${tx.accountName} ${tx.accountMask} • ${MessageDateTimeFormatter.formatFinanceTimestamp(tx.timestamp)}",
                style = SandeshMonoType.small,
                color = palette.onSurfaceMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = formatInrFromPaise(tx.amountPaise, includePlusSign = !isDebit, isDebit = isDebit),
                style = SandeshMonoType.medium.copy(fontWeight = FontWeight.Bold),
                color = if (isDebit) palette.danger else palette.success,
            )
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = palette.onSurfaceMuted,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
