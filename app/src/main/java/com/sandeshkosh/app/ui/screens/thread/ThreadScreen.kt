package com.sandeshkosh.app.ui.screens.thread

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.speech.RecognizerIntent
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sandeshkosh.app.R
import com.sandeshkosh.app.data.ml.SupportedTargetLanguage
import com.sandeshkosh.app.domain.model.SimSlot
import com.sandeshkosh.app.domain.model.SmsCategory
import com.sandeshkosh.app.domain.model.SmsDeliveryStatus
import com.sandeshkosh.app.domain.model.SmsMessage
import com.sandeshkosh.app.ui.components.matte.MatteBackTopBar
import com.sandeshkosh.app.ui.components.matte.MatteBottomSheet
import com.sandeshkosh.app.ui.components.matte.MatteOtpCard
import com.sandeshkosh.app.ui.components.matte.MattePill
import com.sandeshkosh.app.ui.components.matte.MatteScreenContainer
import com.sandeshkosh.app.ui.components.matte.SimBadgePill
import com.sandeshkosh.app.ui.theme.LocalMattePalette
import com.sandeshkosh.app.ui.theme.SandeshMonoType
import com.sandeshkosh.app.ui.theme.SandeshRadius
import com.sandeshkosh.app.ui.util.MessageDateTimeFormatter
import java.util.Date

private sealed interface ThreadTimelineItem {
    val stableKey: String

    data class DayHeader(
        override val stableKey: String,
        val label: String,
    ) : ThreadTimelineItem

    data class MessageRow(
        override val stableKey: String,
        val message: SmsMessage,
        val dayLabel: String,
    ) : ThreadTimelineItem
}

@Composable
fun ThreadScreen(
    isNewMessage: Boolean,
    onBackClick: () -> Unit,
    viewModel: ThreadViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalMattePalette.current
    val context = LocalContext.current
    val listState = rememberLazyListState()

    var showScheduleSheet by remember { mutableStateOf(false) }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull().orEmpty()
            viewModel.appendVoiceInput(spoken)
        }
    }

    val timelineItems = remember(uiState.messages) {
        buildList {
            var lastDayKey: Long? = null
            uiState.messages.forEach { msg ->
                val dk = MessageDateTimeFormatter.dayKey(msg.timestamp)
                val label = MessageDateTimeFormatter.formatDayHeader(msg.timestamp)
                if (dk != lastDayKey) {
                    add(ThreadTimelineItem.DayHeader(stableKey = "day_$dk", label = label))
                    lastDayKey = dk
                }
                add(ThreadTimelineItem.MessageRow(stableKey = "msg_${msg.id}", message = msg, dayLabel = label))
            }
        }
    }

    val stickyDateLabel by remember(timelineItems, listState) {
        derivedStateOf {
            if (timelineItems.isEmpty() ||
                (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 24)
            ) {
                ""
            } else {
                when (val item = timelineItems.getOrNull(listState.firstVisibleItemIndex)) {
                    is ThreadTimelineItem.DayHeader -> item.label
                    is ThreadTimelineItem.MessageRow -> item.dayLabel
                    null -> ""
                }
            }
        }
    }

    LaunchedEffect(timelineItems.size) {
        if (timelineItems.isNotEmpty()) {
            listState.animateScrollToItem(timelineItems.lastIndex)
        }
    }

    val title = when {
        isNewMessage && uiState.recipientAddress.isBlank() -> stringResource(R.string.thread_new_message)
        uiState.thread != null -> uiState.thread!!.displayName
        else -> uiState.recipientAddress
    }
    val subtitle = uiState.thread?.let { "${it.address} • ${it.category.label}" }

    MatteScreenContainer {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
        ) {
            MatteBackTopBar(
                title = title,
                subtitle = subtitle,
                onBackClick = onBackClick,
                actions = {
                    if (!isNewMessage && uiState.thread != null) {
                        var showMenu by remember { mutableStateOf(false) }
                        IconButton(onClick = { viewModel.toggleThreadStar() }) {
                            Icon(
                                imageVector = if (uiState.thread?.isStarred == true) {
                                    Icons.Rounded.Star
                                } else {
                                    Icons.Rounded.StarOutline
                                },
                                contentDescription = stringResource(R.string.thread_star_cd),
                                tint = if (uiState.thread?.isStarred == true) {
                                    palette.warning
                                } else {
                                    palette.onSurfaceMuted
                                },
                            )
                        }
                        Box {
                            IconButton(onClick = { showMenu = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = stringResource(R.string.action_more_options),
                                    tint = palette.onSurface,
                                )
                            }
                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false },
                                modifier = Modifier.background(palette.surfaceElevated),
                            ) {
                                SmsCategory.entries.forEach { category ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = stringResource(R.string.thread_move_to, category.label),
                                                color = palette.onSurface,
                                            )
                                        },
                                        onClick = {
                                            showMenu = false
                                            viewModel.reclassifySender(category)
                                        },
                                    )
                                }
                                SupportedTargetLanguage.entries.forEach { lang ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = stringResource(R.string.thread_translate_target, lang.displayName),
                                                color = palette.onSurface,
                                            )
                                        },
                                        onClick = {
                                            showMenu = false
                                            viewModel.selectTargetLanguage(lang)
                                        },
                                    )
                                }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.thread_archive_chat),
                                            color = palette.onSurface,
                                        )
                                    },
                                    onClick = {
                                        showMenu = false
                                        viewModel.archiveConversation(onArchived = onBackClick)
                                    },
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.thread_report_1909),
                                            color = palette.onSurface,
                                        )
                                    },
                                    onClick = {
                                        showMenu = false
                                        viewModel.reportSpam1909()
                                    },
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.thread_block_sender),
                                            color = palette.danger,
                                        )
                                    },
                                    onClick = {
                                        showMenu = false
                                        viewModel.blockSender(onBlocked = onBackClick)
                                    },
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.thread_delete_chat),
                                            color = palette.danger,
                                        )
                                    },
                                    onClick = {
                                        showMenu = false
                                        viewModel.deleteConversation(onDeleted = onBackClick)
                                    },
                                )
                            }
                        }
                    }
                },
            )

            if (isNewMessage) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .clip(CircleShape)
                        .background(palette.surface)
                        .border(1.dp, palette.border, CircleShape)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.thread_to_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.onSurfaceMuted,
                    )
                    BasicTextField(
                        value = uiState.recipientAddress,
                        onValueChange = viewModel::updateRecipient,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.onSurface),
                        cursorBrush = SolidColor(palette.primary),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            if (uiState.recipientAddress.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.thread_recipient_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.onSurfaceMuted,
                                )
                            }
                            inner()
                        },
                    )
                }
            }

            // Pinned Smart OTP Matte Card
            uiState.pinnedOtpMessage?.let { otpMsg ->
                val otpCode = otpMsg.detectedOtp.orEmpty()
                if (otpCode.isNotBlank()) {
                    val otpCopiedMsg = stringResource(R.string.notif_otp_copied, otpCode)
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                        MatteOtpCard(
                            otpCode = otpCode,
                            senderLabel = uiState.thread?.displayName ?: otpMsg.address,
                            simSlot = otpMsg.simSlot,
                            onCopyOtp = { code ->
                                val clipboard = context.getSystemService(ClipboardManager::class.java)
                                clipboard?.setPrimaryClip(ClipData.newPlainText("SandeshKosh OTP", code))
                                viewModel.markMessageRead(otpMsg.id)
                                Toast.makeText(
                                    context,
                                    otpCopiedMsg,
                                    Toast.LENGTH_SHORT,
                                ).show()
                            },
                            onDeleteOtp = {
                                viewModel.deleteOtpMessage(otpMsg.id)
                            },
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(
                        items = timelineItems,
                        key = { it.stableKey },
                    ) { item ->
                        when (item) {
                            is ThreadTimelineItem.DayHeader -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = item.label,
                                        style = SandeshMonoType.small,
                                        color = palette.onSurfaceMuted,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(palette.surface)
                                            .border(1.dp, palette.border, CircleShape)
                                            .padding(horizontal = 12.dp, vertical = 4.dp),
                                    )
                                }
                            }

                            is ThreadTimelineItem.MessageRow -> {
                                val message = item.message
                                MessageBubble(
                                    message = message,
                                    targetLanguage = uiState.targetLanguage,
                                    translationState = uiState.translations[message.id],
                                    onTranslateClick = { viewModel.translateMessage(message) },
                                    onCancelScheduled = { viewModel.cancelScheduledMessage(message.id) },
                                )
                            }
                        }
                    }
                }

                if (stickyDateLabel.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 8.dp)
                            .clip(CircleShape)
                            .background(palette.surfaceElevated)
                            .border(1.dp, palette.border, CircleShape)
                            .padding(horizontal = 14.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = stickyDateLabel,
                            style = SandeshMonoType.small,
                            color = palette.onSurface,
                        )
                    }
                }
            }

            if (uiState.statusBanner != null) {
                Text(
                    text = uiState.statusBanner.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.primary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
                )
            }

            if (uiState.errorMessage != null) {
                Text(
                    text = uiState.errorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.danger,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }

            if (uiState.quickReplies.isNotEmpty() && !isNewMessage) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    uiState.quickReplies.forEach { reply ->
                        MattePill(
                            text = reply,
                            selected = false,
                            onClick = { viewModel.applyQuickReply(reply) },
                        )
                    }
                }
            }

            // Bottom Matte Compose Bar with Dual-SIM, Schedule, Voice Mic, and Send
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(palette.surface)
                    .border(1.dp, palette.border, RoundedCornerShape(24.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (uiState.activeSims.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        uiState.activeSims.forEach { sim ->
                            val selected = sim.subscriptionId == uiState.selectedSubscriptionId
                            val tint = if (selected) palette.primary else palette.onSurfaceMuted
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) palette.accentContainer else palette.surfaceElevated
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) palette.primary.copy(alpha = 0.60f) else palette.border,
                                        shape = CircleShape,
                                    )
                                    .clickable { viewModel.selectSim(sim.subscriptionId) }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SimCard,
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = "${sim.simSlot.label} • ${sim.carrierName}",
                                    style = SandeshMonoType.small,
                                    color = tint,
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    BasicTextField(
                        value = uiState.draftText,
                        onValueChange = viewModel::updateDraft,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.onSurface),
                        cursorBrush = SolidColor(palette.primary),
                        maxLines = 4,
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 6.dp),
                        decorationBox = { inner ->
                            if (uiState.draftText.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.thread_compose_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.onSurfaceMuted,
                                )
                            }
                            inner()
                        },
                    )

                    val canSend = uiState.draftText.isNotBlank() &&
                        uiState.recipientAddress.isNotBlank() &&
                        !uiState.isSending

                    IconButton(
                        onClick = { showScheduleSheet = true },
                        enabled = canSend,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = stringResource(R.string.thread_schedule_cd),
                            tint = if (canSend) palette.primary else palette.onSurfaceMuted,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    val speakPrompt = stringResource(R.string.thread_speak_prompt)
                    val voiceUnavailable = stringResource(R.string.thread_voice_unavailable)
                    IconButton(
                        onClick = {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(
                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                                )
                                putExtra(RecognizerIntent.EXTRA_PROMPT, speakPrompt)
                            }
                            runCatching { speechLauncher.launch(intent) }.onFailure {
                                Toast.makeText(context, voiceUnavailable, Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = stringResource(R.string.thread_voice_cd),
                            tint = palette.onSurfaceMuted,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (canSend) palette.primary else palette.surfaceElevated)
                            .clickable(enabled = canSend) {
                                viewModel.sendMessage {
                                    if (isNewMessage) onBackClick()
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(R.string.thread_send_cd),
                            tint = if (canSend) palette.onPrimary else palette.onSurfaceMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }

    if (showScheduleSheet) {
        MatteBottomSheet(
            onDismissRequest = { showScheduleSheet = false },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.thread_schedule_sms),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.onSurface,
                )
                Text(
                    text = stringResource(R.string.thread_schedule_prompt),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onSurfaceMuted,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    listOf(
                        stringResource(R.string.thread_schedule_15m) to 15L,
                        stringResource(R.string.thread_schedule_1h) to 60L,
                        stringResource(R.string.thread_schedule_3h) to 180L,
                        stringResource(R.string.thread_schedule_12h) to 720L,
                    ).forEach { (label, mins) ->
                        MattePill(
                            text = label,
                            selected = true,
                            onClick = {
                                showScheduleSheet = false
                                viewModel.scheduleMessage(mins) {
                                    if (isNewMessage) onBackClick()
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(
    message: SmsMessage,
    targetLanguage: SupportedTargetLanguage,
    translationState: MessageTranslationState?,
    onTranslateClick: () -> Unit,
    onCancelScheduled: () -> Unit,
) {
    val palette = LocalMattePalette.current
    val alignment = if (message.isIncoming) Alignment.Start else Alignment.End
    val shape = RoundedCornerShape(
        topStart = SandeshRadius.lg,
        topEnd = SandeshRadius.lg,
        bottomStart = if (message.isIncoming) 4.dp else SandeshRadius.lg,
        bottomEnd = if (message.isIncoming) SandeshRadius.lg else 4.dp,
    )
    val fillColor = if (message.isIncoming) palette.surface else palette.accentContainer
    val borderColor = if (message.isIncoming) palette.border else palette.primary.copy(alpha = 0.45f)

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .clip(shape)
                .background(fillColor)
                .border(1.dp, borderColor, shape)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = message.body,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onSurface,
            )

            when (translationState) {
                is MessageTranslationState.Loading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = palette.primary,
                        )
                        Text(
                            text = stringResource(R.string.thread_translating),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.primary,
                        )
                    }
                }
                is MessageTranslationState.Translated -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.accentContainer)
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.thread_translated_label, translationState.language.displayName),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.onAccentContainer,
                        )
                        Text(
                            text = translationState.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.onSurface,
                        )
                    }
                }
                is MessageTranslationState.Error -> {
                    Text(
                        text = translationState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.warning,
                    )
                }
                null -> Unit
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (message.simSlot != SimSlot.UNKNOWN) {
                    SimBadgePill(simSlot = message.simSlot)
                }
                Text(
                    text = MessageDateTimeFormatter.formatExplicitDateTime(message.timestamp),
                    style = SandeshMonoType.small,
                    color = palette.onSurfaceMuted,
                )
                if (!message.isIncoming) {
                    val statusLabel = when (message.status) {
                        SmsDeliveryStatus.SCHEDULED -> stringResource(R.string.thread_status_scheduled)
                        SmsDeliveryStatus.SENDING -> stringResource(R.string.thread_status_sending)
                        SmsDeliveryStatus.FAILED -> stringResource(R.string.thread_status_failed)
                        SmsDeliveryStatus.DELIVERED -> stringResource(R.string.thread_status_delivered)
                        else -> stringResource(R.string.thread_status_sent)
                    }
                    Text(
                        text = "• $statusLabel",
                        style = SandeshMonoType.small,
                        color = when (message.status) {
                            SmsDeliveryStatus.FAILED -> palette.danger
                            SmsDeliveryStatus.SCHEDULED -> palette.primary
                            else -> palette.onSurfaceMuted
                        },
                    )
                }
            }

            if (message.isIncoming && translationState !is MessageTranslationState.Translated) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.surfaceElevated)
                        .border(1.dp, palette.border, CircleShape)
                        .clickable(onClick = onTranslateClick)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Translate,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = stringResource(R.string.thread_translate_to, targetLanguage.displayName),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onSurface,
                    )
                }
            }

            if (message.status == SmsDeliveryStatus.SCHEDULED) {
                Text(
                    text = stringResource(R.string.thread_cancel_scheduled),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.danger,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onCancelScheduled)
                        .padding(vertical = 2.dp),
                )
            }
        }
    }
}
