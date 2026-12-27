package com.sandeshkosh.app.data.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.sandeshkosh.app.data.repository.TelephonySmsRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class InitialSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val smsRepository: TelephonySmsRepository,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        if (!smsRepository.hasSmsPermissions()) {
            return Result.failure(workDataOf(KEY_ERROR to "Missing READ_SMS permission"))
        }
        val forceFull = inputData.getBoolean(KEY_FORCE_FULL_RESYNC, false)
        return runCatching {
            val runFull = smsRepository.shouldRunFullInitialSync(forceFullResync = forceFull)
            val synced = if (runFull) {
                smsRepository.syncFromContentProvider(forceFull = forceFull) { syncedSoFar, total ->
                    setProgress(
                        workDataOf(
                            KEY_SYNCED_COUNT to syncedSoFar,
                            KEY_TOTAL_COUNT to total,
                            KEY_IS_DELTA to false,
                        )
                    )
                }
            } else {
                smsRepository.syncDeltaFromContentProvider()
            }
            Result.success(
                workDataOf(
                    KEY_SYNCED_COUNT to synced,
                    KEY_IS_DELTA to !runFull,
                )
            )
        }.getOrElse {
            Result.retry()
        }
    }

    companion object {
        const val WORK_NAME = "sandeshkosh_initial_sms_sync"
        const val KEY_SYNCED_COUNT = "synced_count"
        const val KEY_TOTAL_COUNT = "total_count"
        const val KEY_IS_DELTA = "is_delta"
        const val KEY_FORCE_FULL_RESYNC = "force_full_resync"
        const val KEY_ERROR = "error"

        fun enqueue(
            context: Context,
            replace: Boolean = false,
            forceFullResync: Boolean = false,
        ) {
            val request = OneTimeWorkRequestBuilder<InitialSyncWorker>()
                .setInputData(workDataOf(KEY_FORCE_FULL_RESYNC to forceFullResync))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                WORK_NAME,
                if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
                request,
            )
        }
    }
}
