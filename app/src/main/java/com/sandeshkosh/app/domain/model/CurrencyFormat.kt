package com.sandeshkosh.app.domain.model

import kotlin.math.abs

/**
 * Formats integer paise using Indian numbering commas (e.g., ₹1,42,850 or ₹1,450.50).
 */
fun formatInrFromPaise(
    paise: Long,
    includePlusSign: Boolean = false,
    isDebit: Boolean = false,
    alwaysShowDecimals: Boolean = false,
): String {
    val absPaise = abs(paise)
    val rupees = absPaise / 100L
    val remPaise = (absPaise % 100L).toInt()
    val grouped = formatIndianGrouping(rupees)
    val decimalPart = if (remPaise == 0 && !alwaysShowDecimals) "" else ".${remPaise.toString().padStart(2, '0')}"
    val prefix = when {
        isDebit -> "-₹"
        includePlusSign -> "+₹"
        else -> "₹"
    }
    return "$prefix$grouped$decimalPart"
}

private fun formatIndianGrouping(value: Long): String {
    val s = value.toString()
    if (s.length <= 3) return s
    val lastThree = s.takeLast(3)
    var rest = s.dropLast(3)
    val parts = ArrayDeque<String>()
    parts.addFirst(lastThree)
    while (rest.isNotEmpty()) {
        val chunk = rest.takeLast(2)
        parts.addFirst(chunk)
        rest = rest.dropLast(chunk.length)
    }
    return parts.joinToString(",")
}
