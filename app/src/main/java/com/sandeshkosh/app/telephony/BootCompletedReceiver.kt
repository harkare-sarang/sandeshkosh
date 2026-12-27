package com.sandeshkosh.app.telephony

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.sandeshkosh.app.data.local.dao.SmsMessageDao
import com.sandeshkosh.app.data.worker.AutoDeleteWorker
import com.sandeshkosh.app.data.worker.ScheduledSmsWorker
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Restores periodic auto-delete work and any pending scheduled SMS after device reboot.
 */
@AndroidEntryPoint
class BootCompletedReceiver : BroadcastReceiver() {

    @Inject
    lateinit var messageDao: SmsMessageDao

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != "android.intent.action.QUICKBOOT_POWERON"
        ) {
            return
        }

        AutoDeleteWorker.schedulePeriodic(context)

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val pending = messageDao.getPendingScheduledMessagesOnce()
                val now = System.currentTimeMillis()
                pending.forEach { msg ->
                    val targetTime = (msg.scheduledAt ?: now).coerceAtLeast(now + 5_000L)
                    ScheduledSmsWorker.schedule(context, msg.id, targetTime)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
