package com.sandeshkosh.app.ui.screens.inbox

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.sandeshkosh.app.R
import com.sandeshkosh.app.data.parser.SmsIntent
import com.sandeshkosh.app.data.parser.SmsIntentClassifier
import com.sandeshkosh.app.domain.model.SmsCategory
import com.sandeshkosh.app.domain.model.formatInrFromPaise
import com.sandeshkosh.app.domain.model.SmsThread
import com.sandeshkosh.app.domain.model.SwipeAction
import com.sandeshkosh.app.ui.components.matte.MatteBottomSheet
import com.sandeshkosh.app.ui.components.matte.MatteCard
import com.sandeshkosh.app.ui.components.matte.MatteMenuItem
import com.sandeshkosh.app.ui.components.matte.MatteOverflowMenu
import com.sandeshkosh.app.ui.components.matte.MattePill
import com.sandeshkosh.app.ui.components.matte.MatteScreenContainer
import com.sandeshkosh.app.ui.components.matte.MatteSearchTopBar
import com.sandeshkosh.app.ui.components.matte.SimBadgePill
import com.sandeshkosh.app.ui.components.matte.SwipeableThreadRow
import com.sandeshkosh.app.ui.theme.LocalMattePalette
import com.sandeshkosh.app.ui.theme.SandeshMonoType
import com.sandeshkosh.app.ui.util.MessageDateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    onThreadClick: (SmsThread) -> Unit,
    onComposeClick: () -> Unit,
    onSearchClick: () -> Unit,
    onOpenBlockedSenders: () -> Unit,
    onOpenArchived: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenOnboarding: () -> Unit,
    viewModel: InboxViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lazyThreads = viewModel.pagingThreads.collectAsLazyPagingItems()
    val palette = LocalMattePalette.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showTopMenu by remember { mutableStateOf(false) }
    var actionTargetThread by remember { mutableStateOf<SmsThread?>(null) }

    val undoLabel = stringResource(R.string.action_undo)
    val undoEvent = uiState.undoEvent
    val undoMsg = undoEvent?.let { ev ->
        when (ev.action) {
            SwipeAction.DELETE -> stringResource(R.string.inbox_snackbar_deleted, ev.thread.displayName)
            SwipeAction.ARCHIVE -> stringResource(R.string.inbox_snackbar_archived, ev.thread.displayName)
            SwipeAction.BLOCK_SENDER -> stringResource(R.string.inbox_snackbar_blocked, ev.thread.displayName)
            else -> ""
        }
    }

    LaunchedEffect(undoEvent?.id) {
        if (undoEvent != null && !undoMsg.isNullOrBlank()) {
            val result = snackbarHostState.showSnackbar(
                message = undoMsg,
                actionLabel = undoLabel,
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.undoLastAction()
            } else {
                viewModel.onUndoSnackbarDismissed()
            }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissionsAndSync()
    }

    InboxScreenContent(
        uiState = uiState,
        lazyThreads = lazyThreads,
        snackbarHostState = snackbarHostState,
        onThreadClick = onThreadClick,
        onComposeClick = onComposeClick,
        onSearchClick = onSearchClick,
        onOpenBlockedSenders = onOpenBlockedSenders,
        onOpenArchived = onOpenArchived,
        onOpenSettings = onOpenSettings,
        onOpenOnboarding = onOpenOnboarding,
        onRequestSmsPermissions = {
            permLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_SMS,
                    Manifest.permission.SEND_SMS,
                    Manifest.permission.RECEIVE_SMS,
                    Manifest.permission.READ_PHONE_STATE,
                    Manifest.permission.READ_CONTACTS,
                )
            )
        },
        onRefreshSync = viewModel::refreshPermissionsAndSync,
        onClearSelection = viewModel::clearSelection,
        onBulkMarkRead = viewModel::bulkMarkRead,
        onBulkPin = { viewModel.bulkPin(true) },
        onBulkArchive = viewModel::bulkArchive,
        onBulkDelete = viewModel::bulkDelete,
        onSelectTab = viewModel::selectTab,
        onToggleUnreadOnly = viewModel::toggleUnreadOnly,
        onMarkAllRead = viewModel::markAllRead,
        onClearStatusMessage = viewModel::clearStatusMessage,
        onExecuteSwipeAction = viewModel::executeSwipeAction,
        onToggleSelection = viewModel::toggleSelection,
        onToggleThreadStar = viewModel::toggleThreadStar,
        onReclassifyThread = viewModel::reclassifyThread,
        onTogglePinThread = viewModel::togglePinThread,
        onArchiveThread = viewModel::archiveThread,
        onReportSpam1909 = viewModel::reportSpam1909,
        onBlockThreadSender = viewModel::blockThreadSender,
        onDeleteThread = viewModel::deleteThread,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InboxScreenContent(
    uiState: InboxUiState,
    lazyThreads: androidx.paging.compose.LazyPagingItems<SmsThread>,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onThreadClick: (SmsThread) -> Unit = {},
    onComposeClick: () -> Unit = {},
    onSearchClick: () -> Unit = {},
    onOpenBlockedSenders: () -> Unit = {},
    onOpenArchived: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenOnboarding: () -> Unit = {},
    onRequestSmsPermissions: () -> Unit = {},
    onRefreshSync: () -> Unit = {},
    onClearSelection: () -> Unit = {},
    onBulkMarkRead: () -> Unit = {},
    onBulkPin: () -> Unit = {},
    onBulkArchive: () -> Unit = {},
    onBulkDelete: () -> Unit = {},
    onSelectTab: (InboxTab) -> Unit = {},
    onToggleUnreadOnly: () -> Unit = {},
    onMarkAllRead: () -> Unit = {},
    onClearStatusMessage: () -> Unit = {},
    onExecuteSwipeAction: (SwipeAction, SmsThread) -> Unit = { _, _ -> },
    onToggleSelection: (Long) -> Unit = {},
    onToggleThreadStar: (Long) -> Unit = {},
    onReclassifyThread: (SmsThread, SmsCategory) -> Unit = { _, _ -> },
    onTogglePinThread: (SmsThread) -> Unit = {},
    onArchiveThread: (SmsThread) -> Unit = {},
    onReportSpam1909: (SmsThread) -> Unit = {},
    onBlockThreadSender: (SmsThread) -> Unit = {},
    onDeleteThread: (SmsThread) -> Unit = {},
) {
    val palette = LocalMattePalette.current
    var showTopMenu by remember { mutableStateOf(false) }
    var actionTargetThread by remember { mutableStateOf<SmsThread?>(null) }

    MatteScreenContainer {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (uiState.selectedThreadIds.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.accentContainer)
                            .statusBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IconButton(onClick = onClearSelection) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_close),
                                tint = palette.onAccentContainer,
                            )
                        }
                        Text(
                            text = stringResource(R.string.inbox_selected_count, uiState.selectedThreadIds.size),
                            style = SandeshMonoType.medium.copy(fontWeight = FontWeight.Bold),
                            color = palette.onAccentContainer,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onBulkMarkRead) {
                            Icon(
                                imageVector = Icons.Rounded.DoneAll,
                                contentDescription = stringResource(R.string.swipe_mark_read),
                                tint = palette.onAccentContainer,
                            )
                        }
                        IconButton(onClick = onBulkPin) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = stringResource(R.string.inbox_pin),
                                tint = palette.onAccentContainer,
                            )
                        }
                        IconButton(onClick = onBulkArchive) {
                            Icon(
                                imageVector = Icons.Rounded.Archive,
                                contentDescription = stringResource(R.string.inbox_archive),
                                tint = palette.onAccentContainer,
                            )
                        }
                        IconButton(onClick = onBulkDelete) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = palette.danger,
                            )
                        }
                    }
                } else {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        MatteSearchTopBar(
                            placeholder = stringResource(R.string.inbox_search_hint),
                            onSearchClick = onSearchClick,
                            onMoreClick = { showTopMenu = true },
                        )

                        MatteOverflowMenu(
                            expanded = showTopMenu,
                            onDismissRequest = { showTopMenu = false },
                            groups = listOf(
                                listOf(
                                    MatteMenuItem(
                                        label = stringResource(R.string.menu_archived_threads),
                                        icon = Icons.Rounded.Archive,
                                        countBadge = uiState.archivedCount,
                                        onClick = onOpenArchived,
                                    ),
                                    MatteMenuItem(
                                        label = stringResource(R.string.menu_blocked_senders),
                                        icon = Icons.Rounded.Block,
                                        countBadge = uiState.blockedCount,
                                        onClick = onOpenBlockedSenders,
                                    ),
                                ),
                                listOf(
                                    MatteMenuItem(
                                        label = stringResource(R.string.menu_resync_sms),
                                        icon = Icons.Rounded.Sync,
                                        onClick = onRefreshSync,
                                    ),
                                    MatteMenuItem(
                                        label = stringResource(R.string.menu_default_sms_setup),
                                        icon = Icons.Rounded.Sms,
                                        statusDotColor = if (uiState.isDefaultSmsApp) palette.success else palette.warning,
                                        onClick = onOpenOnboarding,
                                    ),
                                ),
                                listOf(
                                    MatteMenuItem(
                                        label = stringResource(R.string.menu_settings),
                                        icon = Icons.Rounded.Settings,
                                        isHighlighted = true,
                                        onClick = onOpenSettings,
                                    ),
                                ),
                            ),
                        )
                    }
                }

                // Category Tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    InboxTab.entries.forEach { tab ->
                        val count = tab.category?.let { uiState.unreadCounts[it] ?: 0 } ?: 0
                        MattePill(
                            text = stringResource(tab.labelRes),
                            selected = uiState.selectedTab == tab,
                            badgeCount = count,
                            showSelectedDot = true,
                            onClick = { onSelectTab(tab) },
                        )
                    }
                }

                // Unread Only + Mark all read bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MattePill(
                        text = stringResource(R.string.inbox_unread_only),
                        selected = uiState.unreadOnly,
                        onClick = onToggleUnreadOnly,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.MarkEmailUnread,
                                contentDescription = null,
                                tint = if (uiState.unreadOnly) palette.onAccentContainer else palette.onSurfaceMuted,
                                modifier = Modifier.size(15.dp),
                            )
                        },
                    )

                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onMarkAllRead)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DoneAll,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.inbox_mark_all_read),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary,
                        )
                    }
                }

                if (!uiState.hasSmsPermissions || !uiState.isDefaultSmsApp) {
                    MatteCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        containerColor = palette.accentContainer,
                        borderColor = palette.primary,
                        contentPadding = 12.dp,
                        onClick = {
                            if (!uiState.hasSmsPermissions) {
                                onRequestSmsPermissions()
                            } else {
                                onOpenOnboarding()
                            }
                        },
                    ) {
                        Text(
                            text = if (!uiState.hasSmsPermissions) {
                                stringResource(R.string.inbox_perm_banner)
                            } else {
                                stringResource(R.string.inbox_default_sms_banner)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.onAccentContainer,
                        )
                    }
                }

                if (uiState.showSyncProgressBanner) {
                    MatteCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        contentPadding = 12.dp,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Sync,
                                    contentDescription = null,
                                    tint = palette.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(R.string.inbox_syncing_banner, uiState.syncedCount, uiState.totalCount),
                                    style = SandeshMonoType.small,
                                    color = palette.onSurface,
                                )
                            }
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = palette.primary,
                                trackColor = palette.border,
                            )
                        }
                    }
                }

                uiState.statusMessage?.let { status ->
                    MatteCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        containerColor = palette.accentContainer,
                        borderColor = palette.primary,
                        contentPadding = 10.dp,
                        onClick = onClearStatusMessage,
                    ) {
                        Text(
                            text = stringResource(R.string.inbox_tap_dismiss, status),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.onAccentContainer,
                        )
                    }
                }

                if (lazyThreads.itemCount == 0 &&
                    lazyThreads.loadState.refresh !is LoadState.Loading &&
                    !uiState.isSyncing
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp, vertical = 48.dp),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        MatteCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.inbox_empty_title,
                                        stringResource(uiState.selectedTab.labelRes),
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.inbox_empty_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.onSurfaceMuted,
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            top = 4.dp,
                            bottom = 112.dp,
                        ),
                    ) {
                        items(
                            count = lazyThreads.itemCount,
                            key = lazyThreads.itemKey { it.threadId },
                        ) { index ->
                            val thread = lazyThreads[index] ?: return@items
                            val isSelected = thread.threadId in uiState.selectedThreadIds
                            Column(modifier = Modifier.fillMaxWidth()) {
                                SwipeableThreadRow(
                                    thread = thread,
                                    swipeRightAction = uiState.swipeRightAction,
                                    swipeLeftAction = uiState.swipeLeftAction,
                                    onExecuteSwipeAction = onExecuteSwipeAction,
                                ) {
                                    ThreadMatteRow(
                                        thread = thread,
                                        isSelected = isSelected,
                                        onClick = {
                                            if (uiState.selectedThreadIds.isNotEmpty()) {
                                                onToggleSelection(thread.threadId)
                                            } else {
                                                onThreadClick(thread)
                                            }
                                        },
                                        onAvatarClick = { onToggleSelection(thread.threadId) },
                                        onLongClick = { actionTargetThread = thread },
                                        onToggleStar = { onToggleThreadStar(thread.threadId) },
                                    )
                                }
                                if (index < lazyThreads.itemCount - 1) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 72.dp, end = 16.dp),
                                        thickness = 1.dp,
                                        color = palette.border,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Luminous Warm Gradient Compose FAB positioned cleanly above FloatingPillBottomBar
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 18.dp, bottom = 92.dp)
                    .size(56.dp)
                    .shadow(
                        elevation = if (palette.isAmoled) 0.dp else 14.dp,
                        shape = CircleShape,
                        ambientColor = palette.accentGradientEnd.copy(alpha = 0.45f),
                        spotColor = palette.accentGradientEnd.copy(alpha = 0.48f),
                    )
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            listOf(palette.accentGradientStart, palette.accentGradientEnd)
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = if (palette.isDark) 0.22f else 0.45f),
                        shape = CircleShape,
                    )
                    .clickable(onClick = onComposeClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = stringResource(R.string.inbox_new_message_cd),
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }

            // Matte Undo Snackbar Host above FloatingPillBottomBar
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 90.dp),
            ) { data ->
                Snackbar(
                    shape = RoundedCornerShape(14.dp),
                    containerColor = palette.surfaceElevated,
                    contentColor = palette.onSurface,
                    action = {
                        data.visuals.actionLabel?.let { label ->
                            TextButton(onClick = { data.performAction() }) {
                                Text(
                                    text = label,
                                    color = palette.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    },
                ) {
                    Text(
                        text = data.visuals.message,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }

    actionTargetThread?.let { target ->
        MatteBottomSheet(
            onDismissRequest = { actionTargetThread = null },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = target.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.onSurface,
                )
                Text(
                    text = stringResource(R.string.inbox_move_sender_prompt, target.address),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onSurfaceMuted,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    SmsCategory.entries.forEach { category ->
                        val catLabel = when (category) {
                            SmsCategory.PERSONAL -> stringResource(R.string.inbox_tab_personal)
                            SmsCategory.TRANSACTIONS -> stringResource(R.string.inbox_tab_transactions)
                            SmsCategory.PROMOTIONS -> stringResource(R.string.inbox_tab_promotions)
                        }
                        MattePill(
                            text = catLabel,
                            selected = target.category == category,
                            onClick = {
                                onReclassifyThread(target, category)
                                actionTargetThread = null
                            },
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(top = 4.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MattePill(
                        text = if (target.isPinned) stringResource(R.string.inbox_unpin) else stringResource(R.string.inbox_pin),
                        selected = target.isPinned,
                        onClick = {
                            onTogglePinThread(target)
                            actionTargetThread = null
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = null,
                                tint = if (target.isPinned) palette.onAccentContainer else palette.onSurfaceMuted,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                    MattePill(
                        text = if (target.isStarred) stringResource(R.string.inbox_unstar) else stringResource(R.string.inbox_star),
                        selected = target.isStarred,
                        onClick = {
                            onToggleThreadStar(target.threadId)
                            actionTargetThread = null
                        },
                    )
                    MattePill(
                        text = stringResource(R.string.inbox_archive),
                        selected = false,
                        onClick = {
                            onArchiveThread(target)
                            actionTargetThread = null
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Archive,
                                contentDescription = null,
                                tint = palette.onSurfaceMuted,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                    MattePill(
                        text = stringResource(R.string.inbox_report_1909),
                        selected = false,
                        onClick = {
                            onReportSpam1909(target)
                            actionTargetThread = null
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Flag,
                                contentDescription = null,
                                tint = palette.warning,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                    MattePill(
                        text = stringResource(R.string.inbox_block),
                        selected = false,
                        onClick = {
                            onBlockThreadSender(target)
                            actionTargetThread = null
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Block,
                                contentDescription = null,
                                tint = palette.danger,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                    MattePill(
                        text = stringResource(R.string.action_delete),
                        selected = false,
                        onClick = {
                            onDeleteThread(target)
                            actionTargetThread = null
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = null,
                                tint = palette.danger,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ThreadMatteRow(
    thread: SmsThread,
    isSelected: Boolean,
    onClick: () -> Unit,
    onAvatarClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleStar: () -> Unit,
) {
    val palette = LocalMattePalette.current
    val isUnread = thread.unreadCount > 0
    val todayWord = stringResource(R.string.date_today)
    val yesterdayWord = stringResource(R.string.date_yesterday)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isSelected) palette.accentContainer else Color.Transparent)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 16.dp, vertical = 13.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ThreadAvatar(
                thread = thread,
                isSelected = isSelected,
                onClick = onAvatarClick,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (thread.isPinned) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = stringResource(R.string.inbox_pin),
                                tint = palette.primary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Text(
                            text = thread.displayName,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold
                            ),
                            color = palette.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        SimBadgePill(simSlot = thread.lastSimSlot)
                    }

                    Spacer(modifier = Modifier.size(6.dp))

                    Text(
                        text = MessageDateTimeFormatter.formatCompactTimestamp(
                            timestampMillis = thread.lastMessageTimestamp,
                            todayWord = todayWord,
                            yesterdayWord = yesterdayWord,
                        ),
                        style = SandeshMonoType.small,
                        color = if (isUnread) palette.primary else palette.onSurfaceMuted,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = thread.snippet,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isUnread) palette.onSurface else palette.onSurfaceMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val intentBadge = remember(thread.address, thread.snippet, thread.category) {
                            if (thread.category == SmsCategory.PERSONAL) null
                            else buildIntentRowBadge(thread.address, thread.snippet)
                        }
                        if (intentBadge != null) {
                            val badgeColor = when (intentBadge.tone) {
                                IntentBadgeTone.DEBIT -> palette.danger
                                IntentBadgeTone.CREDIT -> palette.success
                                IntentBadgeTone.COPPER -> palette.primary
                                IntentBadgeTone.MUTED -> palette.onSurfaceMuted
                            }
                            Text(
                                text = intentBadge.label,
                                style = SandeshMonoType.small.copy(fontWeight = FontWeight.SemiBold),
                                color = badgeColor,
                                modifier = Modifier
                                    .padding(start = 6.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(badgeColor.copy(alpha = 0.12f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                maxLines = 1,
                            )
                        }
                        if (isUnread) {
                            Box(
                                modifier = Modifier
                                    .padding(start = 6.dp)
                                    .clip(CircleShape)
                                    .background(palette.primary)
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = thread.unreadCount.toString(),
                                    style = SandeshMonoType.small.copy(fontWeight = FontWeight.Bold),
                                    color = palette.onPrimary,
                                )
                            }
                        }
                        IconButton(
                            onClick = onToggleStar,
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(
                                imageVector = if (thread.isStarred) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                contentDescription = stringResource(R.string.inbox_star),
                                tint = if (thread.isStarred) palette.warning else palette.onSurfaceMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThreadAvatar(
    thread: SmsThread,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalMattePalette.current
    val accent = when (thread.category) {
        SmsCategory.PERSONAL -> palette.primary
        SmsCategory.TRANSACTIONS -> palette.success
        SmsCategory.PROMOTIONS -> palette.warning
    }

    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(if (isSelected) palette.primary else accent.copy(alpha = 0.14f))
            .border(1.dp, if (isSelected) palette.primary else accent.copy(alpha = 0.38f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (isSelected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = palette.onPrimary,
                modifier = Modifier.size(22.dp),
            )
            return
        }
        val initial = thread.displayName.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()
        if (thread.category == SmsCategory.PERSONAL && initial != null) {
            Text(
                text = initial.toString(),
                style = MaterialTheme.typography.titleMedium,
                color = accent,
            )
        } else {
            val icon = when (thread.category) {
                SmsCategory.PERSONAL -> Icons.Rounded.Person
                SmsCategory.TRANSACTIONS -> Icons.Rounded.AccountBalance
                SmsCategory.PROMOTIONS -> Icons.Rounded.LocalOffer
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private enum class IntentBadgeTone {
    DEBIT,
    CREDIT,
    COPPER,
    MUTED,
}

private data class IntentRowBadge(
    val label: String,
    val tone: IntentBadgeTone,
)

private fun buildIntentRowBadge(address: String, snippet: String): IntentRowBadge? {
    val result = SmsIntentClassifier.classify(address, snippet)
    val plainAmount = result.amountPaise?.let {
        formatInrFromPaise(paise = it, includePlusSign = false, isDebit = false)
    }
    return when (result.intent) {
        SmsIntent.LEDGER_DEBIT -> result.amountPaise?.let {
            IntentRowBadge(
                label = formatInrFromPaise(paise = it, includePlusSign = false, isDebit = true),
                tone = IntentBadgeTone.DEBIT,
            )
        }
        SmsIntent.LEDGER_CREDIT, SmsIntent.REFUND_REVERSAL -> result.amountPaise?.let {
            IntentRowBadge(
                label = formatInrFromPaise(paise = it, includePlusSign = true, isDebit = false),
                tone = IntentBadgeTone.CREDIT,
            )
        }
        SmsIntent.BILL_PAYMENT_CONFIRMATION -> IntentRowBadge(
            label = if (plainAmount != null) "Bill Paid • $plainAmount" else "Bill Paid",
            tone = IntentBadgeTone.COPPER,
        )
        SmsIntent.BILL_GENERATED_OR_DUE -> IntentRowBadge(
            label = if (plainAmount != null) "Bill Due • $plainAmount" else "Bill Due",
            tone = IntentBadgeTone.COPPER,
        )
        SmsIntent.PRE_DEBIT_REMINDER -> IntentRowBadge(
            label = if (plainAmount != null) "Auto-Debit • $plainAmount" else "Auto-Debit",
            tone = IntentBadgeTone.MUTED,
        )
        SmsIntent.TRANSACTION_FAILED -> IntentRowBadge(
            label = if (plainAmount != null) "Failed • $plainAmount" else "Failed",
            tone = IntentBadgeTone.MUTED,
        )
        SmsIntent.OTP_AUTH -> IntentRowBadge(
            label = "OTP",
            tone = IntentBadgeTone.COPPER,
        )
        else -> null
    }
}
