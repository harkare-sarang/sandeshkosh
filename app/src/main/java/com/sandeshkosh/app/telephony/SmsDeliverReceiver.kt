package com.sandeshkosh.app.telephony

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.telephony.SubscriptionManager
import com.sandeshkosh.app.data.repository.TelephonySmsRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Mandatory Default SMS App component #1:
 * Handles android.provider.Telephony.SMS_DELIVER broadcasts when SandeshKosh holds ROLE_SMS.
 */
@AndroidEntryPoint
class SmsDeliverReceiver : BroadcastReceiver() {

    @Inject
    lateinit var smsRepository: TelephonySmsRepository

    @Inject
    lateinit var notificationHelper: SmsNotificationHelper

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        val grouped = linkedMapOf<String, StringBuilder>()
        var timestamp = System.currentTimeMillis()
        for (sms in messages) {
            val address = sms.displayOriginatingAddress ?: sms.originatingAddress ?: "Unknown"
            grouped.getOrPut(address) { StringBuilder() }.append(sms.displayMessageBody ?: sms.messageBody.orEmpty())
            if (sms.timestampMillis > 0) timestamp = sms.timestampMillis
        }

        val subId = intent.getIntExtra(
            SubscriptionManager.EXTRA_SUBSCRIPTION_INDEX,
            intent.getIntExtra("subscription", -1),
        )

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                for ((address, body) in grouped) {
                    val payload = smsRepository.upsertIncomingSms(
                        address = address,
                        body = body.toString(),
                        timestamp = timestamp,
                        subscriptionId = subId,
                    )
                    if (payload != null) {
                        notificationHelper.showIncomingSmsNotification(payload)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
