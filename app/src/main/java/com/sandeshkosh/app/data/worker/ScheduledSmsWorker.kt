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
import java.util.concurrent.TimeUnit

@HiltWorker
class ScheduledSmsWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val smsRepository: TelephonySmsRepository,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val messageId = inputData.getLong(KEY_MESSAGE_ID, -1L)
        if (messageId <= 0L) return Result.failure()

        val result = smsRepository.sendScheduledSmsNow(messageId)
        return if (result.isSuccess) Result.success() else Result.retry()
    }

    companion object {
        const val KEY_MESSAGE_ID = "scheduled_message_id"

        fun uniqueWorkName(messageId: Long): String = "scheduled_sms_$messageId"

        fun schedule(context: Context, messageId: Long, scheduledAtMillis: Long) {
            val delayMs = (scheduledAtMillis - System.currentTimeMillis()).coerceAtLeast(1_000L)
            val request = OneTimeWorkRequestBuilder<ScheduledSmsWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(KEY_MESSAGE_ID to messageId))
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                uniqueWorkName(messageId),
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }

        fun cancel(context: Context, messageId: Long) {
            WorkManager.getInstance(context).cancelUniqueWork(uniqueWorkName(messageId))
        }
    }
}
