package com.sandeshkosh.app.telephony

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat
import com.sandeshkosh.app.domain.model.ActiveSimInfo
import com.sandeshkosh.app.domain.model.SimSlot
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SimInfoProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    @SuppressLint("MissingPermission")
    fun getActiveSims(): List<ActiveSimInfo> {
        if (!hasPhoneStatePermission()) return emptyList()
        val subManager = context.getSystemService(SubscriptionManager::class.java) ?: return emptyList()
        val list = runCatching { subManager.activeSubscriptionInfoList }.getOrNull().orEmpty()
        return list.map { info ->
            val slot = when (info.simSlotIndex) {
                0 -> SimSlot.SIM_1
                1 -> SimSlot.SIM_2
                else -> SimSlot.UNKNOWN
            }
            ActiveSimInfo(
                subscriptionId = info.subscriptionId,
                simSlot = slot,
                carrierName = info.carrierName?.toString().orEmpty().ifBlank { slot.label },
                displayName = info.displayName?.toString().orEmpty().ifBlank { slot.label },
            )
        }.sortedBy { it.simSlot.slotNumber }
    }

    fun getSimSlotMap(): Map<Int, SimSlot> =
        getActiveSims().associate { it.subscriptionId to it.simSlot }

    fun resolveSimSlot(subscriptionId: Int, cachedMap: Map<Int, SimSlot>? = null): SimSlot {
        if (subscriptionId <= 0) return SimSlot.UNKNOWN
        val map = cachedMap ?: getSimSlotMap()
        return map[subscriptionId] ?: SimSlot.UNKNOWN
    }

    fun hasPhoneStatePermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
}
