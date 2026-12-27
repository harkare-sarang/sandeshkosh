package com.sandeshkosh.app.telephony

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.sandeshkosh.app.data.repository.TelephonySmsRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class SmsSentReceiver : BroadcastReceiver() {

    @Inject
    lateinit var smsRepository: TelephonySmsRepository

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SMS_SENT) return
        val localId = intent.getLongExtra(EXTRA_LOCAL_MESSAGE_ID, -1L)
        if (localId <= 0L) return

        val success = resultCode == Activity.RESULT_OK
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                smsRepository.updateSentMessageStatus(localId, success)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_SMS_SENT = "com.sandeshkosh.app.ACTION_SMS_SENT"
        const val EXTRA_LOCAL_MESSAGE_ID = "extra_local_message_id"
    }
}
