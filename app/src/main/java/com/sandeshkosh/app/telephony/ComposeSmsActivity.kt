package com.sandeshkosh.app.telephony

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.sandeshkosh.app.MainActivity

/**
 * Mandatory Default SMS App component #3:
 * Handles ACTION_SEND / ACTION_SENDTO for sms, smsto, mms, mmsto intents and forwards into MainActivity.
 */
class ComposeSmsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val recipient = intent?.data?.schemeSpecificPart?.substringBefore('?').orEmpty()
        val body = intent?.getStringExtra(Intent.EXTRA_TEXT)
            ?: intent?.getStringExtra("sms_body")
            ?: ""

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_COMPOSE_RECIPIENT, recipient)
            putExtra(EXTRA_COMPOSE_BODY, body)
        }
        startActivity(launchIntent)
        finish()
    }

    companion object {
        const val EXTRA_COMPOSE_RECIPIENT = "extra_compose_recipient"
        const val EXTRA_COMPOSE_BODY = "extra_compose_body"
    }
}
