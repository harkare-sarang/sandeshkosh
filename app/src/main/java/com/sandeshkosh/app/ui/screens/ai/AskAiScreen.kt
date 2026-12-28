package com.sandeshkosh.app.ui.screens.ai

import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sandeshkosh.app.R
import com.sandeshkosh.app.domain.model.AgentCardPayload
import com.sandeshkosh.app.domain.model.SimSlot
import com.sandeshkosh.app.domain.model.TxCardItem
import com.sandeshkosh.app.domain.model.formatInrFromPaise
import com.sandeshkosh.app.ui.components.matte.MatteBackTopBar
import com.sandeshkosh.app.ui.components.matte.MatteBadge
import com.sandeshkosh.app.ui.components.matte.MatteBottomSheet
import com.sandeshkosh.app.ui.components.matte.MatteCard
import com.sandeshkosh.app.ui.components.matte.MatteDivider
import com.sandeshkosh.app.ui.components.matte.MattePill
import com.sandeshkosh.app.ui.components.matte.MatteScreenContainer
import com.sandeshkosh.app.ui.components.matte.SimBadgePill
import com.sandeshkosh.app.ui.theme.LocalMattePalette
import com.sandeshkosh.app.ui.theme.SandeshMonoType
import com.sandeshkosh.app.ui.util.MessageDateTimeFormatter

@Composable
fun AskAiScreen(
    onBackClick: () -> Unit,
    onOpenModelManager: () -> Unit,
    onOpenThread: (threadId: Long) -> Unit,
    viewModel: AskAiViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalMattePalette.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val listState = rememberLazyListState()

    var expandedTransactionsCard by remember { mutableStateOf<AgentCardPayload.TransactionsCard?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.hideBalancesOnStop()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(uiState.messages.size) {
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
    val triggerBiometricUnlock = onTriggerBiometricUnlock

    MatteScreenContainer {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
        ) {
            MatteBackTopBar(
                title = stringResource(R.string.ai_title),
                onBackClick = onBackClick,
                actions = {
                    val engineBadge = if (uiState.activeModelName.isNullOrBlank()) {
                        stringResource(R.string.ai_fast_mode_badge)
                    } else {
                        stringResource(R.string.ai_model_badge, uiState.activeModelName!!)
                    }
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(palette.surfaceElevated)
                            .border(1.dp, palette.border, CircleShape)
                            .clickable(onClick = onOpenModelManager)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(palette.primary),
                        )
                        Text(
                            text = engineBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = onClearChat) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = palette.onSurfaceMuted,
                        )
                    }
                },
            )

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "privacy_pill") {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(palette.surface)
                                .border(1.dp, palette.border, CircleShape)
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = stringResource(R.string.ai_privacy_pill),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.onSurfaceMuted,
                            )
                        }
                    }
                }

                items(
                    items = uiState.messages,
                    key = { it.id },
                ) { msg ->
                    if (msg.isUser) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.End,
                        ) {
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 300.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(palette.accentContainer)
                                    .border(1.dp, palette.primary.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.onAccentContainer,
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = MessageDateTimeFormatter.formatCompactTimestamp(msg.timestamp),
                                style = SandeshMonoType.small,
                                color = palette.onSurfaceMuted,
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (msg.text.isNotBlank() || msg.isStreaming) {
                                Text(
                                    text = msg.text.ifBlank { "..." },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.onSurface,
                                )
                            }
                            msg.cards.forEach { card ->
                                AgentCardRenderer(
                                    card = card,
                                    onTxClick = onInspectTransaction,
                                    onExpandTx = { expandedTransactionsCard = it },
                                    onUnlockBiometric = { pending -> triggerBiometricUnlock(pending) },
                                    onOpenThread = onOpenThread,
                                )
                            }
                        }
                    }
                }
            }

            // Starter Prompt Chips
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
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                prompts.forEach { prompt ->
                    MattePill(
                        text = prompt,
                        selected = false,
                        onClick = { onSendQuery(prompt) },
                    )
                }
            }

            // Bottom Composer (no microphone button)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(palette.surface)
                    .border(1.dp, palette.border, RoundedCornerShape(24.dp))
                    .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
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
                            )
                        }
                        inner()
                    },
                )

                val canSend = uiState.inputText.isNotBlank()
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (uiState.isGenerating || canSend) palette.primary else palette.surfaceElevated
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
                        imageVector = if (uiState.isGenerating) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.Send,
                        contentDescription = null,
                        tint = if (uiState.isGenerating || canSend) palette.onPrimary else palette.onSurfaceMuted,
                        modifier = Modifier.size(18.dp),
                    )
                }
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
                MatteCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = palette.surface,
                    contentPadding = 12.dp,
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
            MatteCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "BILLS SUMMARY • ${card.rangeLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary,
                        )
                        MatteBadge(
                            text = "${card.billCount}",
                            containerColor = palette.accentContainer,
                            contentColor = palette.onAccentContainer,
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
                                        containerColor = palette.surfaceElevated,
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
            MatteCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${card.title} • ${card.accountLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary,
                            modifier = Modifier.weight(1f),
                        )
                        MatteBadge(
                            text = card.rangeLabel,
                            containerColor = palette.surfaceElevated,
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
                                style = MaterialTheme.typography.labelMedium,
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
            MatteCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(card.title, style = MaterialTheme.typography.labelMedium, color = palette.primary)
                        Text(formatInrFromPaise(card.grandTotalPaise), style = SandeshMonoType.medium, color = palette.onSurface)
                    }
                    MatteDivider()
                    card.rows.forEachIndexed { idx, row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("${row.label} (${row.count})", style = MaterialTheme.typography.bodySmall, color = palette.onSurface, modifier = Modifier.weight(1f))
                            Text(formatInrFromPaise(row.totalPaise), style = SandeshMonoType.small.copy(fontWeight = FontWeight.SemiBold), color = palette.onSurface)
                        }
                        if (idx < card.rows.lastIndex) MatteDivider()
                    }
                }
            }
        }

        is AgentCardPayload.PeriodComparisonCard -> {
            MatteCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(card.subject, style = MaterialTheme.typography.labelMedium, color = palette.primary)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        KpiColumn(card.labelA, formatInrFromPaise(card.totalAPaise), palette.onSurface)
                        KpiColumn(card.labelB, formatInrFromPaise(card.totalBPaise), palette.onSurface)
                        KpiColumn(
                            "Delta",
                            String.format("%.1f%%", card.percentChange),
                            if (card.deltaPaise > 0) palette.danger else palette.success,
                        )
                    }
                }
            }
        }

        is AgentCardPayload.BalancesCard -> {
            MatteCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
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
            MatteCard(modifier = Modifier.fillMaxWidth(), contentPadding = 16.dp) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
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
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.onSurface,
                        )
                    }
                    Text(
                        text = stringResource(R.string.ai_balances_hidden_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.onSurfaceMuted,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .background(palette.primary)
                            .clickable { onUnlockBiometric(card.pendingQuery) }
                            .padding(vertical = 11.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fingerprint,
                            contentDescription = null,
                            tint = palette.onPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = stringResource(R.string.ai_unlock_fingerprint),
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.onPrimary,
                        )
                    }
                }
            }
        }

        is AgentCardPayload.MessagesSearchCard -> {
            MatteCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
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
private fun KpiColumn(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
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
