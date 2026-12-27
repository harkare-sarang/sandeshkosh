package com.sandeshkosh.app.ui.screens.inbox

import android.content.Context
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.filter
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.sandeshkosh.app.R
import com.sandeshkosh.app.data.preferences.UserPreferencesDataStore
import com.sandeshkosh.app.data.repository.TelephonySmsRepository
import com.sandeshkosh.app.data.worker.InitialSyncWorker
import com.sandeshkosh.app.domain.model.SmsCategory
import com.sandeshkosh.app.domain.model.SmsThread
import com.sandeshkosh.app.domain.model.SwipeAction
import com.sandeshkosh.app.telephony.DefaultSmsRoleHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class InboxTab(@StringRes val labelRes: Int, val category: SmsCategory? = null) {
    ALL(R.string.inbox_tab_all),
    PERSONAL(R.string.inbox_tab_personal, SmsCategory.PERSONAL),
    TRANSACTIONS(R.string.inbox_tab_transactions, SmsCategory.TRANSACTIONS),
    PROMOTIONS(R.string.inbox_tab_promotions, SmsCategory.PROMOTIONS),
    STARRED(R.string.inbox_tab_starred),
}

data class InboxUndoEvent(
    val id: Long = System.nanoTime(),
    val action: SwipeAction,
    val thread: SmsThread,
)

data class InboxUiState(
    val selectedTab: InboxTab = InboxTab.ALL,
    val unreadOnly: Boolean = false,
    val unreadCounts: Map<SmsCategory, Int> = emptyMap(),
    val selectedThreadIds: Set<Long> = emptySet(),
    val swipeRightAction: SwipeAction = SwipeAction.MARK_READ_UNREAD,
    val swipeLeftAction: SwipeAction = SwipeAction.DELETE,
    val archivedCount: Int = 0,
    val blockedCount: Int = 0,
    val statusMessage: String? = null,
    val undoEvent: InboxUndoEvent? = null,
    val isDefaultSmsApp: Boolean = false,
    val hasSmsPermissions: Boolean = false,
    val isSyncing: Boolean = false,
    val isDeltaSync: Boolean = false,
    val syncedCount: Int = 0,
    val totalCount: Int = 0,
) {
    val showSyncProgressBanner: Boolean
        get() = com.sandeshkosh.app.domain.model.SmsSyncPlanner.shouldShowSyncBanner(
            isSyncing = isSyncing,
            syncedCount = syncedCount,
            totalCount = totalCount,
            isDeltaSync = isDeltaSync,
        )
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class InboxViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val smsRepository: TelephonySmsRepository,
    private val defaultSmsRoleHelper: DefaultSmsRoleHelper,
    preferences: UserPreferencesDataStore,
) : ViewModel() {

    private val selectedTab = MutableStateFlow(InboxTab.ALL)
    private val unreadOnly = MutableStateFlow(false)
    private val selectedThreadIds = MutableStateFlow<Set<Long>>(emptySet())
    private val pendingDeleteIds = MutableStateFlow<Set<Long>>(emptySet())
    private val statusMessage = MutableStateFlow<String?>(null)
    private val undoEvent = MutableStateFlow<InboxUndoEvent?>(null)
    private var pendingDeleteJob: Job? = null

    private val roleAndPermState = MutableStateFlow(
        defaultSmsRoleHelper.isDefaultSmsApp() to smsRepository.hasSmsPermissions()
    )

    private val basePagingThreads: Flow<PagingData<SmsThread>> =
        combine(selectedTab, unreadOnly) { tab, unread -> tab to unread }
            .flatMapLatest { (tab, unread) ->
                smsRepository.pagingThreads(
                    category = tab.category,
                    unreadOnly = unread,
                    starredOnly = tab == InboxTab.STARRED,
                )
            }
            .cachedIn(viewModelScope)

    val pagingThreads: Flow<PagingData<SmsThread>> =
        combine(basePagingThreads, pendingDeleteIds) { paging, hiddenIds ->
            if (hiddenIds.isEmpty()) paging
            else paging.filter { it.threadId !in hiddenIds }
        }

    private val syncProgressFlow = WorkManager.getInstance(context)
        .getWorkInfosForUniqueWorkFlow(InitialSyncWorker.WORK_NAME)
        .map { infos ->
            val info = infos.firstOrNull()
            val running = info?.state == WorkInfo.State.RUNNING || info?.state == WorkInfo.State.ENQUEUED
            val synced = info?.progress?.getInt(InitialSyncWorker.KEY_SYNCED_COUNT, 0)
                ?: info?.outputData?.getInt(InitialSyncWorker.KEY_SYNCED_COUNT, 0)
                ?: 0
            val total = info?.progress?.getInt(InitialSyncWorker.KEY_TOTAL_COUNT, 0) ?: 0
            val isDelta = info?.progress?.getBoolean(InitialSyncWorker.KEY_IS_DELTA, true)
                ?: info?.outputData?.getBoolean(InitialSyncWorker.KEY_IS_DELTA, true)
                ?: true
            SyncProgressSnapshot(running, isDelta, synced, total)
        }

    private val countsAndSwipesFlow = combine(
        preferences.swipeRightAction,
        preferences.swipeLeftAction,
        smsRepository.observeArchivedThreads().map { it.size },
        smsRepository.observeBlockedSenders().map { it.size },
    ) { right, left, archived, blocked ->
        listOf(right, left, archived, blocked)
    }

    val uiState: StateFlow<InboxUiState> = combine(
        selectedTab,
        unreadOnly,
        smsRepository.observeUnreadCountsByCategory(),
        selectedThreadIds,
        statusMessage,
        undoEvent,
        roleAndPermState,
        syncProgressFlow,
        countsAndSwipesFlow,
    ) { values ->
        val tab = values[0] as InboxTab
        val unread = values[1] as Boolean
        @Suppress("UNCHECKED_CAST")
        val counts = values[2] as Map<SmsCategory, Int>
        @Suppress("UNCHECKED_CAST")
        val selected = values[3] as Set<Long>
        val status = values[4] as String?
        val undo = values[5] as InboxUndoEvent?
        @Suppress("UNCHECKED_CAST")
        val rolePerm = values[6] as Pair<Boolean, Boolean>
        val sync = values[7] as SyncProgressSnapshot
        @Suppress("UNCHECKED_CAST")
        val swipeMeta = values[8] as List<Any>

        InboxUiState(
            selectedTab = tab,
            unreadOnly = unread,
            unreadCounts = counts,
            selectedThreadIds = selected,
            statusMessage = status,
            undoEvent = undo,
            swipeRightAction = swipeMeta[0] as SwipeAction,
            swipeLeftAction = swipeMeta[1] as SwipeAction,
            archivedCount = swipeMeta[2] as Int,
            blockedCount = swipeMeta[3] as Int,
            isDefaultSmsApp = rolePerm.first,
            hasSmsPermissions = rolePerm.second,
            isSyncing = sync.isSyncing,
            isDeltaSync = sync.isDeltaSync,
            syncedCount = sync.syncedCount,
            totalCount = sync.totalCount,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = InboxUiState(
            isDefaultSmsApp = defaultSmsRoleHelper.isDefaultSmsApp(),
            hasSmsPermissions = smsRepository.hasSmsPermissions(),
        ),
    )

    init {
        viewModelScope.launch {
            if (smsRepository.hasSmsPermissions()) {
                InitialSyncWorker.enqueue(context, replace = false, forceFullResync = false)
            }
        }
    }

    fun selectTab(tab: InboxTab) {
        selectedTab.value = tab
    }

    fun toggleUnreadOnly() {
        unreadOnly.value = !unreadOnly.value
    }

    fun markAllRead() {
        viewModelScope.launch {
            smsRepository.markAllRead()
        }
    }

    fun toggleThreadStar(threadId: Long) {
        viewModelScope.launch {
            smsRepository.toggleThreadStar(threadId)
        }
    }

    fun reclassifyThread(thread: SmsThread, newCategory: SmsCategory) {
        viewModelScope.launch {
            smsRepository.reclassifySender(
                address = thread.address,
                displayName = thread.displayName,
                newCategory = newCategory,
            )
        }
    }

    fun blockThreadSender(thread: SmsThread) {
        viewModelScope.launch {
            smsRepository.blockSender(
                address = thread.address,
                displayName = thread.displayName,
            )
            undoEvent.value = InboxUndoEvent(action = SwipeAction.BLOCK_SENDER, thread = thread)
        }
    }

    fun togglePinThread(thread: SmsThread) {
        viewModelScope.launch {
            smsRepository.setThreadsPinned(listOf(thread.threadId), pinned = !thread.isPinned)
        }
    }

    fun archiveThread(thread: SmsThread) {
        viewModelScope.launch {
            smsRepository.setThreadsArchived(listOf(thread.threadId), archived = true)
            undoEvent.value = InboxUndoEvent(action = SwipeAction.ARCHIVE, thread = thread)
        }
    }

    fun deleteThread(thread: SmsThread) {
        schedulePendingDelete(thread)
    }

    fun executeSwipeAction(action: SwipeAction, thread: SmsThread) {
        when (action) {
            SwipeAction.MARK_READ_UNREAD -> {
                viewModelScope.launch {
                    if (thread.unreadCount > 0) {
                        smsRepository.markThreadsRead(listOf(thread.threadId))
                    } else {
                        smsRepository.markThreadUnread(thread.threadId)
                    }
                }
            }
            SwipeAction.STAR_UNSTAR -> toggleThreadStar(thread.threadId)
            SwipeAction.PIN_UNPIN -> togglePinThread(thread)
            SwipeAction.ARCHIVE -> archiveThread(thread)
            SwipeAction.BLOCK_SENDER -> blockThreadSender(thread)
            SwipeAction.DELETE -> schedulePendingDelete(thread)
            SwipeAction.NONE -> Unit
        }
    }

    private fun schedulePendingDelete(thread: SmsThread) {
        // Flush any previous pending delete before starting a new one
        commitPendingDeleteNow()
        pendingDeleteIds.update { it + thread.threadId }
        undoEvent.value = InboxUndoEvent(action = SwipeAction.DELETE, thread = thread)
        pendingDeleteJob = viewModelScope.launch {
            delay(5_200L)
            commitPendingDeleteNow()
            undoEvent.value = null
        }
    }

    fun undoLastAction() {
        val event = undoEvent.value ?: return
        undoEvent.value = null
        when (event.action) {
            SwipeAction.DELETE -> {
                pendingDeleteJob?.cancel()
                pendingDeleteJob = null
                pendingDeleteIds.update { it - event.thread.threadId }
            }
            SwipeAction.ARCHIVE -> {
                viewModelScope.launch {
                    smsRepository.setThreadsArchived(listOf(event.thread.threadId), archived = false)
                }
            }
            SwipeAction.BLOCK_SENDER -> {
                viewModelScope.launch {
                    smsRepository.unblockSender(event.thread.normalizedSender)
                }
            }
            else -> Unit
        }
    }

    fun onUndoSnackbarDismissed() {
        if (undoEvent.value?.action == SwipeAction.DELETE) {
            commitPendingDeleteNow()
        }
        undoEvent.value = null
    }

    private fun commitPendingDeleteNow() {
        pendingDeleteJob?.cancel()
        pendingDeleteJob = null
        val ids = pendingDeleteIds.value.toList()
        if (ids.isNotEmpty()) {
            pendingDeleteIds.value = emptySet()
            viewModelScope.launch {
                smsRepository.deleteThreads(ids)
            }
        }
    }

    fun reportSpam1909(thread: SmsThread) {
        viewModelScope.launch {
            val result = smsRepository.reportSpamTo1909(
                address = thread.address,
                snippet = thread.snippet,
                timestamp = thread.lastMessageTimestamp,
            )
            statusMessage.value = result.fold(
                onSuccess = { "TRAI 1909: ${thread.displayName}" },
                onFailure = { it.message ?: "Failed to send 1909" },
            )
        }
    }

    fun toggleSelection(threadId: Long) {
        selectedThreadIds.update { current ->
            if (threadId in current) current - threadId else current + threadId
        }
    }

    fun clearSelection() {
        selectedThreadIds.value = emptySet()
    }

    fun bulkMarkRead() {
        val ids = selectedThreadIds.value.toList()
        if (ids.isEmpty()) return
        selectedThreadIds.value = emptySet()
        viewModelScope.launch {
            smsRepository.markThreadsRead(ids)
        }
    }

    fun bulkPin(pinned: Boolean) {
        val ids = selectedThreadIds.value.toList()
        if (ids.isEmpty()) return
        selectedThreadIds.value = emptySet()
        viewModelScope.launch {
            smsRepository.setThreadsPinned(ids, pinned)
        }
    }

    fun bulkArchive() {
        val ids = selectedThreadIds.value.toList()
        if (ids.isEmpty()) return
        selectedThreadIds.value = emptySet()
        viewModelScope.launch {
            smsRepository.setThreadsArchived(ids, archived = true)
        }
    }

    fun bulkDelete() {
        val ids = selectedThreadIds.value.toList()
        if (ids.isEmpty()) return
        selectedThreadIds.value = emptySet()
        viewModelScope.launch {
            smsRepository.deleteThreads(ids)
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }

    fun refreshPermissionsAndSync() {
        roleAndPermState.value = defaultSmsRoleHelper.isDefaultSmsApp() to smsRepository.hasSmsPermissions()
        if (smsRepository.hasSmsPermissions()) {
            InitialSyncWorker.enqueue(context, replace = true, forceFullResync = true)
        }
    }
}

private data class SyncProgressSnapshot(
    val isSyncing: Boolean,
    val isDeltaSync: Boolean,
    val syncedCount: Int,
    val totalCount: Int,
)
