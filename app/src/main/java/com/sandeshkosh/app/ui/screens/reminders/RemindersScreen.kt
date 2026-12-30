package com.sandeshkosh.app.ui.screens.reminders

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.widget.Toast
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payment
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sandeshkosh.app.R
import com.sandeshkosh.app.data.local.entity.ReminderEntity
import com.sandeshkosh.app.domain.model.formatInrFromPaise
import com.sandeshkosh.app.ui.components.glass.AccentGradientPillButton
import com.sandeshkosh.app.ui.components.glass.AmbientGlassScaffold
import com.sandeshkosh.app.ui.components.glass.GlassCard
import com.sandeshkosh.app.ui.components.glass.GlassGroupedListCard
import com.sandeshkosh.app.ui.components.glass.GlassIconBadge
import com.sandeshkosh.app.ui.components.glass.GlassInputField
import com.sandeshkosh.app.ui.components.glass.GlassSectionHeader
import com.sandeshkosh.app.ui.components.glass.GlassTabHeader
import com.sandeshkosh.app.ui.components.matte.MatteBottomSheet
import com.sandeshkosh.app.ui.components.matte.MattePill
import com.sandeshkosh.app.ui.theme.LocalMattePalette
import com.sandeshkosh.app.ui.theme.SandeshCorner
import com.sandeshkosh.app.ui.theme.SandeshMonoType
import com.sandeshkosh.app.ui.theme.SandeshSpacing
import java.util.Locale

@Composable
fun RemindersScreen(
    onOpenThread: (threadId: Long) -> Unit,
    onOpenAskAi: () -> Unit = {},
    viewModel: RemindersViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    RemindersScreenContent(
        uiState = uiState,
        onOpenThread = onOpenThread,
        onOpenAskAi = onOpenAskAi,
        onSelectTab = viewModel::selectTab,
        onSetCompleted = viewModel::setCompleted,
        onAddCustomReminder = viewModel::addCustomReminder,
    )
}

@Composable
internal fun RemindersScreenContent(
    uiState: RemindersUiState,
    onOpenThread: (threadId: Long) -> Unit,
    onOpenAskAi: () -> Unit = {},
    onSelectTab: (ReminderTab) -> Unit = {},
    onSetCompleted: (id: Long, completed: Boolean) -> Unit = { _, _ -> },
    onAddCustomReminder: (title: String, subtitle: String, dueDateText: String) -> Unit = { _, _, _ -> },
) {
    val palette = LocalMattePalette.current
    val context = LocalContext.current
    var showAddSheet by remember { mutableStateOf(false) }

    AmbientGlassScaffold {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                contentPadding = PaddingValues(
                    start = SandeshSpacing.lg,
                    end = SandeshSpacing.lg,
                    top = SandeshSpacing.md,
                    bottom = 184.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(SandeshSpacing.md),
            ) {
                item(key = "reminders_header") {
                    GlassTabHeader(
                        title = stringResource(R.string.reminders_title),
                        subtitle = stringResource(R.string.reminders_subtitle_count, uiState.reminders.size),
                        actions = {
                            MattePill(
                                text = stringResource(R.string.ai_ask_pill),
                                selected = true,
                                onClick = onOpenAskAi,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = palette.primary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                },
                            )
                        },
                    )
                }

                item(key = "reminders_tabs") {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(SandeshSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ReminderTab.entries.forEach { tab ->
                            val label = when (tab) {
                                ReminderTab.UPCOMING -> stringResource(R.string.reminders_tab_upcoming)
                                ReminderTab.PAST -> stringResource(R.string.reminders_tab_past)
                            }
                            MattePill(
                                text = label,
                                selected = uiState.selectedTab == tab,
                                showSelectedDot = true,
                                onClick = { onSelectTab(tab) },
                            )
                        }
                    }
                }

                if (uiState.reminders.isEmpty()) {
                    item {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = SandeshCorner.card,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = if (uiState.selectedTab == ReminderTab.UPCOMING) {
                                        stringResource(R.string.reminders_empty_upcoming)
                                    } else {
                                        stringResource(R.string.reminders_empty_past)
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.reminders_empty_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.onSurfaceMuted,
                                )
                            }
                        }
                    }
                } else {
                    val groupedSections = if (uiState.selectedTab == ReminderTab.PAST) {
                        listOf(
                            Triple("COMPLETED", Icons.Rounded.CheckCircle, uiState.reminders)
                        )
                    } else {
                        val bills = uiState.reminders.filter { it.reminderType == "BILL" }
                        val travelDelivery = uiState.reminders.filter {
                            it.reminderType in setOf("TRAIN", "FLIGHT", "DELIVERY")
                        }
                        val others = uiState.reminders.filter {
                            it.reminderType !in setOf("BILL", "TRAIN", "FLIGHT", "DELIVERY")
                        }
                        buildList {
                            if (bills.isNotEmpty()) add(Triple("UPCOMING BILLS", Icons.Rounded.ReceiptLong, bills))
                            if (travelDelivery.isNotEmpty()) add(Triple("TRAVEL & DELIVERIES", Icons.Rounded.Train, travelDelivery))
                            if (others.isNotEmpty()) add(Triple("OTHER REMINDERS", Icons.Rounded.NotificationsActive, others))
                        }
                    }

                    groupedSections.forEach { (sectionTitle, sectionIcon, sectionItems) ->
                        item(key = "rem_section_$sectionTitle") {
                            val forwardBillTitle = stringResource(R.string.reminders_forward_bill)
                            Column(verticalArrangement = Arrangement.spacedBy(SandeshSpacing.sm)) {
                                GlassSectionHeader(title = sectionTitle, icon = sectionIcon)
                                GlassGroupedListCard {
                                    sectionItems.forEachIndexed { idx, item ->
                                        ReminderGlassRow(
                                            reminder = item,
                                            onToggleCompleted = { onSetCompleted(item.id, !item.isCompleted) },
                                            onCopyCode = { code, label ->
                                                val cb = context.getSystemService(ClipboardManager::class.java)
                                                cb?.setPrimaryClip(ClipData.newPlainText(label, code))
                                                Toast.makeText(context, "$label $code", Toast.LENGTH_SHORT).show()
                                            },
                                            onForwardBill = {
                                                val share = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_TEXT, "${item.title}\n${item.subtitle}")
                                                }
                                                context.startActivity(
                                                    Intent.createChooser(share, forwardBillTitle)
                                                )
                                            },
                                            onOpenSourceSms = {
                                                item.threadId?.let(onOpenThread)
                                            },
                                        )
                                        if (idx < sectionItems.lastIndex) {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(horizontal = SandeshSpacing.lg),
                                                thickness = 0.5.dp,
                                                color = palette.glassHairline,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Warm Gradient Add Reminder Pill CTA above FloatingPillBottomBar
            AccentGradientPillButton(
                text = stringResource(R.string.reminders_add_btn),
                leadingIcon = Icons.Rounded.Add,
                onClick = { showAddSheet = true },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 88.dp),
            )
        }
    }

    if (showAddSheet) {
        var title by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        var due by remember { mutableStateOf("") }

        MatteBottomSheet(
            onDismissRequest = { showAddSheet = false },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.reminders_new_custom_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.onSurface,
                )
                GlassInputField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = stringResource(R.string.reminders_field_title),
                )
                GlassInputField(
                    value = note,
                    onValueChange = { note = it },
                    placeholder = stringResource(R.string.reminders_field_note),
                )
                GlassInputField(
                    value = due,
                    onValueChange = { due = it },
                    placeholder = stringResource(R.string.reminders_field_due),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    AccentGradientPillButton(
                        text = stringResource(R.string.reminders_save),
                        onClick = {
                            if (title.isNotBlank()) {
                                onAddCustomReminder(title, note, due)
                                showAddSheet = false
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ReminderGlassRow(
    reminder: ReminderEntity,
    onToggleCompleted: () -> Unit,
    onCopyCode: (code: String, label: String) -> Unit,
    onForwardBill: () -> Unit,
    onOpenSourceSms: () -> Unit,
) {
    val palette = LocalMattePalette.current
    val context = LocalContext.current
    val (icon, accent) = when (reminder.reminderType) {
        "BILL" -> Icons.Rounded.ReceiptLong to palette.warning
        "TRAIN" -> Icons.Rounded.Train to palette.primary
        "FLIGHT" -> Icons.Rounded.Flight to palette.primary
        "DELIVERY" -> Icons.Rounded.LocalShipping to palette.success
        else -> Icons.Rounded.NotificationsActive to palette.primary
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (reminder.threadId != null) Modifier.clickable(onClick = onOpenSourceSms) else Modifier)
            .padding(horizontal = SandeshSpacing.lg, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(SandeshSpacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassIconBadge(
                    icon = icon,
                    size = 38.dp,
                    cornerRadius = 10.dp,
                    iconSize = 18.dp,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = reminder.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.onSurface,
                    )
                    if (!reminder.dueDateText.isNullOrBlank()) {
                        Text(
                            text = reminder.dueDateText,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = accent,
                        )
                    }
                }
            }

                Column(horizontalAlignment = Alignment.End) {
                    reminder.amountPaise?.let { paise ->
                        Text(
                            text = formatInrFromPaise(paise),
                            style = SandeshMonoType.large,
                            color = palette.onSurface,
                        )
                    }
                    reminder.minimumDuePaise?.let { minPaise ->
                        Text(
                            text = stringResource(R.string.reminders_min_due, formatInrFromPaise(minPaise)),
                            style = SandeshMonoType.small,
                            color = palette.onSurfaceMuted,
                        )
                    }
                }
            }

            if (reminder.viaAggregators.isNotBlank() || reminder.linkedSmsCount() > 1 || reminder.status == "PAID") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (reminder.viaAggregators.isNotBlank()) {
                        Text(
                            text = stringResource(R.string.reminders_via_prefix, reminder.viaAggregators),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary,
                        )
                    }
                    val count = reminder.linkedSmsCount()
                    if (count > 1) {
                        Text(
                            text = stringResource(R.string.reminders_linked_alerts, count),
                            style = SandeshMonoType.small,
                            color = palette.onSurfaceMuted,
                        )
                    }
                    if (reminder.status == "PAID") {
                        Text(
                            text = stringResource(R.string.reminders_paid_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.success,
                        )
                    }
                }
            }

            Text(
                text = reminder.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.onSurfaceMuted,
                maxLines = 2,
            )

            if (!reminder.pnrOrTrackingCode.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.surfaceElevated)
                        .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (reminder.reminderType == "DELIVERY") "AWB" else "PNR",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onSurfaceMuted,
                    )
                    Text(
                        text = reminder.pnrOrTrackingCode,
                        style = SandeshMonoType.medium,
                        color = palette.onSurface,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MattePill(
                    text = if (reminder.isCompleted) {
                        stringResource(R.string.reminders_reopen)
                    } else if (reminder.reminderType == "BILL") {
                        stringResource(R.string.reminders_mark_paid)
                    } else {
                        stringResource(R.string.reminders_mark_done)
                    },
                    selected = !reminder.isCompleted && reminder.reminderType != "BILL",
                    onClick = onToggleCompleted,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = if (!reminder.isCompleted && reminder.reminderType != "BILL") palette.primary else palette.onSurfaceMuted,
                            modifier = Modifier.size(15.dp),
                        )
                    },
                )

                if (reminder.reminderType == "BILL") {
                    val payLabel = stringResource(R.string.reminders_pay_upi)
                    MattePill(
                        text = payLabel,
                        selected = true,
                        onClick = {
                            val amountParam = reminder.amountPaise?.let { paise ->
                                val rupees = String.format(Locale.ENGLISH, "%.2f", paise / 100.0)
                                "&am=$rupees"
                            }.orEmpty()
                            val upiUri = Uri.parse(
                                "upi://pay?pn=${Uri.encode(reminder.title)}$amountParam&tn=${Uri.encode(reminder.subtitle.take(40))}&cu=INR"
                            )
                            val intent = Intent(Intent.ACTION_VIEW, upiUri)
                            runCatching {
                                context.startActivity(Intent.createChooser(intent, payLabel))
                            }.onFailure {
                                Toast.makeText(context, "UPI", Toast.LENGTH_SHORT).show()
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Payment,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(15.dp),
                            )
                        },
                    )
                    MattePill(
                        text = stringResource(R.string.reminders_forward_bill),
                        selected = false,
                        onClick = onForwardBill,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                tint = palette.onSurfaceMuted,
                                modifier = Modifier.size(15.dp),
                            )
                        },
                    )
                }

                if (reminder.reminderType == "TRAIN") {
                    MattePill(
                        text = stringResource(R.string.reminders_track_train),
                        selected = false,
                        onClick = {
                            val browser = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://enquiry.indianrail.gov.in/")
                            )
                            runCatching { context.startActivity(browser) }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Train,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(15.dp),
                            )
                        },
                    )
                }

                if (reminder.reminderType in setOf("BILL", "TRAIN", "FLIGHT")) {
                    MattePill(
                        text = stringResource(R.string.reminders_add_calendar),
                        selected = false,
                        onClick = {
                            val calIntent = Intent(Intent.ACTION_INSERT).apply {
                                data = CalendarContract.Events.CONTENT_URI
                                putExtra(CalendarContract.Events.TITLE, reminder.title)
                                putExtra(CalendarContract.Events.DESCRIPTION, reminder.subtitle)
                                putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, reminder.dueTimestamp)
                            }
                            runCatching { context.startActivity(calIntent) }.onFailure {
                                Toast.makeText(context, "Calendar", Toast.LENGTH_SHORT).show()
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = palette.onSurfaceMuted,
                                modifier = Modifier.size(15.dp),
                            )
                        },
                    )
                }

                if (!reminder.pnrOrTrackingCode.isNullOrBlank()) {
                    MattePill(
                        text = stringResource(R.string.reminders_copy_pnr),
                        selected = false,
                        onClick = { onCopyCode(reminder.pnrOrTrackingCode, "PNR") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(14.dp),
                            )
                        },
                    )
                }

                if (!reminder.deliveryOtp.isNullOrBlank()) {
                    MattePill(
                        text = stringResource(R.string.reminders_copy_otp, reminder.deliveryOtp),
                        selected = true,
                        onClick = { onCopyCode(reminder.deliveryOtp, "OTP") },
                    )
                }
            }
    }
}
