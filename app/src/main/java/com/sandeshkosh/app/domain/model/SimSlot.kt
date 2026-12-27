package com.sandeshkosh.app.domain.model

enum class SimSlot(val slotNumber: Int, val label: String) {
    SIM_1(1, "SIM 1"),
    SIM_2(2, "SIM 2"),
    UNKNOWN(0, "SIM");

    companion object {
        fun fromSlotNumber(slotNumber: Int): SimSlot = when (slotNumber) {
            1 -> SIM_1
            2 -> SIM_2
            else -> UNKNOWN
        }
    }
}

data class ActiveSimInfo(
    val subscriptionId: Int,
    val simSlot: SimSlot,
    val carrierName: String,
    val displayName: String,
)
