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

        val isFinalAttempt = runAttemptCount >= MAX_SCHEDULED_RETRIES
        val result = smsRepository.sendScheduledSmsNow(messageId, isFinalAttempt = isFinalAttempt)
        return when {
            result.isSuccess -> Result.success()
            isFinalAttempt -> Result.failure()
            else -> Result.retry()
        }
    }

    companion object {
        const val KEY_MESSAGE_ID = "scheduled_message_id"
        private const val MAX_SCHEDULED_RETRIES = 3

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
