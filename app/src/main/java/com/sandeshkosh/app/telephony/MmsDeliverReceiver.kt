package com.sandeshkosh.app.telephony

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.telephony.SubscriptionManager
import android.util.Log
import com.sandeshkosh.app.data.repository.TelephonySmsRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.nio.charset.StandardCharsets
import javax.inject.Inject

/**
 * Mandatory Default SMS App component #2:
 * Handles android.provider.Telephony.WAP_PUSH_DELIVER for MMS messages when SandeshKosh holds ROLE_SMS.
 * Persists an MMS notification/message entry into Room so MMS arrivals appear in the inbox.
 */
@AndroidEntryPoint
class MmsDeliverReceiver : BroadcastReceiver() {

    @Inject
    lateinit var smsRepository: TelephonySmsRepository

    @Inject
    lateinit var notificationHelper: SmsNotificationHelper

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.WAP_PUSH_DELIVER_ACTION) return
        val pdu = intent.getByteArrayExtra("data")
        val sender = extractSenderHint(pdu) ?: "MMS"
        val subId = intent.getIntExtra(
            SubscriptionManager.EXTRA_SUBSCRIPTION_INDEX,
            intent.getIntExtra("subscription", -1),
        )
        val timestamp = System.currentTimeMillis()
        val body = "[MMS received — media download not supported]"

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val payload = smsRepository.upsertIncomingSms(
                    address = sender,
                    body = body,
                    timestamp = timestamp,
                    subscriptionId = subId,
                )
                if (payload != null) {
                    notificationHelper.showIncomingSmsNotification(payload)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Failed persisting MMS WAP push", t)
            } finally {
                pendingResult.finish()
            }
        }
    }

    /**
     * Best-effort extraction of ASCII phone/email sender from WAP MMS PDU header bytes.
     */
    private fun extractSenderHint(pdu: ByteArray?): String? {
        if (pdu == null || pdu.isEmpty()) return null
        val text = String(pdu.copyOf(minOf(pdu.size, 512)), StandardCharsets.ISO_8859_1)
        val phoneMatch = Regex("(\\+?\\d{10,13})").find(text)
        return phoneMatch?.groupValues?.getOrNull(1)
    }

    companion object {
        private const val TAG = "MmsDeliverReceiver"
    }
}
