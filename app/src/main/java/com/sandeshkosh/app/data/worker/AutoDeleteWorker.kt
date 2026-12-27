package com.sandeshkosh.app.data.worker

import android.content.Context
import android.provider.Telephony
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.sandeshkosh.app.data.local.dao.SmsMessageDao
import com.sandeshkosh.app.data.preferences.UserPreferencesDataStore
import com.sandeshkosh.app.domain.model.AutoDeletePolicy
import com.sandeshkosh.app.telephony.DefaultSmsRoleHelper
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

@HiltWorker
class AutoDeleteWorker @AssistedInject constructor(
    @Assisted private val appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val messageDao: SmsMessageDao,
    private val preferences: UserPreferencesDataStore,
    private val defaultSmsRoleHelper: DefaultSmsRoleHelper,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val otpDays = preferences.autoDeleteOtpDays.first()
        val promoDays = preferences.autoDeletePromoDays.first()
        val now = System.currentTimeMillis()
        var deletedCount = 0

        if (otpDays > 0) {
            val otpCutoff = now - otpDays * AutoDeletePolicy.MILLIS_PER_DAY
            val systemIds = messageDao.getOldOtpSystemIdsBefore(otpCutoff)
            deletedCount += messageDao.softDeleteOldOtpsBefore(otpCutoff)
            deleteSystemMessagesIfDefault(systemIds)
        }

        if (promoDays > 0) {
            val promoCutoff = now - promoDays * AutoDeletePolicy.MILLIS_PER_DAY
            val systemIds = messageDao.getOldPromoSystemIdsBefore(promoCutoff)
            deletedCount += messageDao.softDeleteOldPromosBefore(promoCutoff)
            deleteSystemMessagesIfDefault(systemIds)
        }

        return Result.success(workDataOf(KEY_DELETED_COUNT to deletedCount))
    }

    private fun deleteSystemMessagesIfDefault(systemIds: List<Long>) {
        if (systemIds.isEmpty() || !defaultSmsRoleHelper.isDefaultSmsApp()) return
        systemIds.chunked(200).forEach { chunk ->
            val placeholders = chunk.joinToString(",") { "?" }
            val args = chunk.map { it.toString() }.toTypedArray()
            runCatching {
                appContext.contentResolver.delete(
                    Telephony.Sms.CONTENT_URI,
                    "${Telephony.Sms._ID} IN ($placeholders)",
                    args,
                )
            }
        }
    }

    companion object {
        const val PERIODIC_WORK_NAME = "sandeshkosh_auto_delete_periodic"
        const val ONE_TIME_WORK_NAME = "sandeshkosh_auto_delete_now"
        const val KEY_DELETED_COUNT = "deleted_count"

        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<AutoDeleteWorker>(1, TimeUnit.DAYS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }

        fun runNow(context: Context) {
            val request = OneTimeWorkRequestBuilder<AutoDeleteWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                ONE_TIME_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }
    }
}
