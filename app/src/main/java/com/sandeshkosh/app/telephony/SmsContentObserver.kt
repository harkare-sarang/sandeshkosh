package com.sandeshkosh.app.telephony

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Telephony
import com.sandeshkosh.app.data.worker.IncrementalSyncWorker
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Watches content://sms for external changes (e.g., messages synced or modified outside
 * SandeshKosh) and triggers debounced delta sync via [IncrementalSyncWorker].
 */
@Singleton
class SmsContentObserver @Inject constructor(
    @ApplicationContext private val context: Context,
) : ContentObserver(Handler(Looper.getMainLooper())) {

    private val registered = AtomicBoolean(false)

    fun registerIfPermitted(hasReadSms: Boolean) {
        if (!hasReadSms) return
        if (registered.compareAndSet(false, true)) {
            runCatching {
                context.contentResolver.registerContentObserver(
                    Telephony.Sms.CONTENT_URI,
                    true,
                    this,
                )
            }.onFailure {
                registered.set(false)
            }
        }
    }

    override fun onChange(selfChange: Boolean, uri: Uri?) {
        super.onChange(selfChange, uri)
        IncrementalSyncWorker.enqueueDebounced(context)
    }
}
