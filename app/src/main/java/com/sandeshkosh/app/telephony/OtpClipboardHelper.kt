package com.sandeshkosh.app.telephony

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import android.widget.Toast
import com.sandeshkosh.app.R

object OtpClipboardHelper {

    private const val EXTRA_IS_SENSITIVE_KEY = "android.content.extra.IS_SENSITIVE"

    fun copyOtp(context: Context, otp: String) {
        if (otp.isBlank()) return
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        val clip = ClipData.newPlainText("SandeshKosh OTP", otp).apply {
            description.extras = PersistableBundle().apply {
                val key = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    ClipDescription.EXTRA_IS_SENSITIVE
                } else {
                    EXTRA_IS_SENSITIVE_KEY
                }
                putBoolean(key, true)
            }
        }
        clipboard?.setPrimaryClip(clip)

        // Suppress redundant toast on API 33+ where Android renders the native clipboard overlay,
        // and never include the OTP digits in the toast text on older Android versions.
        if (shouldShowLegacyCopyToast(Build.VERSION.SDK_INT)) {
            Toast.makeText(
                context,
                context.getString(R.string.notif_otp_copied_generic),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    fun shouldShowLegacyCopyToast(sdkInt: Int): Boolean = sdkInt < Build.VERSION_CODES.TIRAMISU
}
