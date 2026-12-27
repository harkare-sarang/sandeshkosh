package com.sandeshkosh.app.telephony

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.app.RemoteInput
import com.sandeshkosh.app.R
import com.sandeshkosh.app.data.repository.TelephonySmsRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class NotificationActionReceiver : BroadcastReceiver() {

    @Inject
    lateinit var smsRepository: TelephonySmsRepository

    @Inject
    lateinit var notificationHelper: SmsNotificationHelper

    override fun onReceive(context: Context, intent: Intent) {
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        val messageId = intent.getLongExtra(EXTRA_MESSAGE_ID, -1L)
        val threadId = intent.getLongExtra(EXTRA_THREAD_ID, -1L)

        when (intent.action) {
            ACTION_COPY_OTP -> {
                val otp = intent.getStringExtra(EXTRA_OTP).orEmpty()
                if (otp.isNotBlank()) {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(ClipData.newPlainText("SandeshKosh OTP", otp))
                    Toast.makeText(
                        context,
                        context.getString(R.string.notif_otp_copied, otp),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
                if (notificationId != -1) notificationHelper.cancelNotification(notificationId)
                if (messageId > 0L) {
                    val pending = goAsync()
                    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                        try {
                            smsRepository.markMessageRead(messageId)
                        } finally {
                            pending.finish()
                        }
                    }
                }
            }

            ACTION_DELETE_SMS -> {
                if (notificationId != -1) notificationHelper.cancelNotification(notificationId)
                if (messageId > 0L) {
                    val pending = goAsync()
                    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                        try {
                            smsRepository.deleteMessage(messageId)
                        } finally {
                            pending.finish()
                        }
                    }
                }
            }

            ACTION_MARK_READ -> {
                if (notificationId != -1) notificationHelper.cancelNotification(notificationId)
                val pending = goAsync()
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    try {
                        if (threadId > 0L) {
                            smsRepository.markThreadRead(threadId)
                        } else if (messageId > 0L) {
                            smsRepository.markMessageRead(messageId)
                        }
                    } finally {
                        pending.finish()
                    }
                }
            }

            ACTION_INLINE_REPLY -> {
                val replyText = RemoteInput.getResultsFromIntent(intent)
                    ?.getCharSequence(KEY_TEXT_REPLY)
                    ?.toString()
                    ?.trim()
                    .orEmpty()
                val address = intent.getStringExtra(EXTRA_ADDRESS).orEmpty()
                val subId = intent.getIntExtra(EXTRA_SUBSCRIPTION_ID, -1)

                if (notificationId != -1) notificationHelper.cancelNotification(notificationId)
                if (replyText.isNotBlank() && address.isNotBlank()) {
                    val pending = goAsync()
                    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                        try {
                            if (threadId > 0L) smsRepository.markThreadRead(threadId)
                            smsRepository.sendSms(
                                address = address,
                                body = replyText,
                                subscriptionId = subId,
                                existingThreadId = threadId.takeIf { it > 0L },
                            )
                        } finally {
                            pending.finish()
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_COPY_OTP = "com.sandeshkosh.app.ACTION_COPY_OTP"
        const val ACTION_DELETE_SMS = "com.sandeshkosh.app.ACTION_DELETE_SMS"
        const val ACTION_MARK_READ = "com.sandeshkosh.app.ACTION_MARK_READ"
        const val ACTION_INLINE_REPLY = "com.sandeshkosh.app.ACTION_INLINE_REPLY"

        const val KEY_TEXT_REPLY = "key_text_reply"
        const val EXTRA_OTP = "extra_otp"
        const val EXTRA_MESSAGE_ID = "extra_message_id"
        const val EXTRA_THREAD_ID = "extra_thread_id"
        const val EXTRA_ADDRESS = "extra_address"
        const val EXTRA_SUBSCRIPTION_ID = "extra_subscription_id"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }
}
