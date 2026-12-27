package com.sandeshkosh.app.telephony

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.telephony.TelephonyManager
import com.sandeshkosh.app.data.preferences.UserPreferencesDataStore
import com.sandeshkosh.app.data.repository.TelephonySmsRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Mandatory Default SMS App component #4:
 * Handles quick-response SMS from incoming call screens (ACTION_RESPOND_VIA_MESSAGE).
 */
@AndroidEntryPoint
class HeadlessSmsSendService : Service() {

    @Inject
    lateinit var smsRepository: TelephonySmsRepository

    @Inject
    lateinit var preferences: UserPreferencesDataStore

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == TelephonyManager.ACTION_RESPOND_VIA_MESSAGE) {
            val recipient = intent.data?.schemeSpecificPart?.substringBefore('?')
            val message = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!recipient.isNullOrBlank() && !message.isNullOrBlank()) {
                serviceScope.launch {
                    val preferredSubId = preferences.preferredSimSubId.first()
                    smsRepository.sendSms(
                        address = recipient,
                        body = message,
                        subscriptionId = preferredSubId,
                    )
                    stopSelf(startId)
                }
            } else {
                stopSelf(startId)
            }
        } else {
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }
}
