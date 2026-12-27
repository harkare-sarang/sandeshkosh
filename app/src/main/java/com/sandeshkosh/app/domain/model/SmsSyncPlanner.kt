package com.sandeshkosh.app.domain.model

enum class StartupSyncMode {
    FULL_INITIAL_OR_RESUME,
    DELTA_ONLY,
}

/**
 * Pure-JVM planner that decides whether app startup should run a full/resumed initial sync
 * or a silent incremental delta sync, and whether the UI sync banner should be shown.
 */
object SmsSyncPlanner {

    const val BANNER_MIN_UNSYNCED_THRESHOLD = 50

    fun decideStartupSyncMode(
        initialSyncCompleted: Boolean,
        existingThreadCount: Int,
        forceFullResync: Boolean,
    ): StartupSyncMode {
        if (forceFullResync) return StartupSyncMode.FULL_INITIAL_OR_RESUME
        if (initialSyncCompleted || existingThreadCount > 0) return StartupSyncMode.DELTA_ONLY
        return StartupSyncMode.FULL_INITIAL_OR_RESUME
    }

    fun nextBatchSelectionArgs(lastSyncedSmsId: Long): Array<String> =
        arrayOf(lastSyncedSmsId.coerceAtLeast(0L).toString())

    fun shouldShowSyncBanner(
        isSyncing: Boolean,
        syncedCount: Int,
        totalCount: Int,
        isDeltaSync: Boolean,
    ): Boolean {
        if (!isSyncing || isDeltaSync) return false
        return totalCount > BANNER_MIN_UNSYNCED_THRESHOLD &&
            (totalCount - syncedCount) > 0
    }
}
