package com.sandeshkosh.app.ui.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Unified, pure-JVM date/time formatter ensuring users always see full arrival dates
 * across Inbox rows, Thread bubbles, Sticky Thread headers, and Finance ledger rows,
 * while strictly preserving Latin digits (0-9) across all Indian language locales.
 */
object MessageDateTimeFormatter {

    private fun latinLocale(locale: Locale): Locale {
        return Locale.Builder()
            .setLanguage(locale.language.ifBlank { "en" })
            .setRegion(locale.country)
            .setUnicodeLocaleKeyword("nu", "latn")
            .build()
    }

    fun formatCompactTimestamp(
        timestampMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        todayWord: String = "Today",
        yesterdayWord: String = "Yesterday",
        locale: Locale = Locale.getDefault(),
    ): String {
        if (timestampMillis <= 0L) return ""
        val msgCal = calendarAt(timestampMillis, timeZone)
        val nowCal = calendarAt(nowMillis, timeZone)
        val timeStr = formatTime(timestampMillis, timeZone)

        return when {
            isSameDay(msgCal, nowCal) -> "$todayWord, $timeStr"
            isYesterday(msgCal, nowCal) -> "$yesterdayWord, $timeStr"
            msgCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) ->
                "${formatDate(timestampMillis, "dd MMM", timeZone, locale)}, $timeStr"
            else ->
                "${formatDate(timestampMillis, "dd MMM yyyy", timeZone, locale)}, $timeStr"
        }
    }

    fun formatDayHeader(
        timestampMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        todayWord: String = "Today",
        yesterdayWord: String = "Yesterday",
        locale: Locale = Locale.getDefault(),
    ): String {
        if (timestampMillis <= 0L) return ""
        val msgCal = calendarAt(timestampMillis, timeZone)
        val nowCal = calendarAt(nowMillis, timeZone)
        return when {
            isSameDay(msgCal, nowCal) -> todayWord
            isYesterday(msgCal, nowCal) -> yesterdayWord
            else -> formatDate(timestampMillis, "dd MMM yyyy", timeZone, locale)
        }
    }

    fun formatExplicitDateTime(
        timestampMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault(),
    ): String {
        if (timestampMillis <= 0L) return ""
        val msgCal = calendarAt(timestampMillis, timeZone)
        val nowCal = calendarAt(nowMillis, timeZone)
        val datePattern = if (msgCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR)) {
            "dd MMM"
        } else {
            "dd MMM yyyy"
        }
        return "${formatDate(timestampMillis, datePattern, timeZone, locale)}, ${formatDate(timestampMillis, "hh:mm a", timeZone, Locale.ENGLISH)}"
    }

    fun formatFinanceTimestamp(
        timestampMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault(),
    ): String {
        if (timestampMillis <= 0L) return ""
        val datePart = formatDate(timestampMillis, "dd MMM yyyy", timeZone, locale)
        val timePart = formatDate(timestampMillis, "h:mm a", timeZone, Locale.ENGLISH)
        return "$datePart • $timePart"
    }

    fun formatShortDate(
        timestampMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault(),
    ): String {
        if (timestampMillis <= 0L) return ""
        val msgCal = calendarAt(timestampMillis, timeZone)
        val nowCal = calendarAt(nowMillis, timeZone)
        val pattern = if (msgCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR)) {
            "dd MMM"
        } else {
            "dd MMM yyyy"
        }
        return formatDate(timestampMillis, pattern, timeZone, locale)
    }

    fun formatMonthYearHeader(
        timestampMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault(),
    ): String {
        if (timestampMillis <= 0L) return ""
        val month = formatDate(timestampMillis, "LLLL", timeZone, latinLocale(locale))
            .replaceFirstChar { it.titlecase(locale) }
        val year = formatDate(timestampMillis, "yyyy", timeZone, Locale.ENGLISH)
        return "$month $year"
    }

    fun dayKey(
        timestampMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Long {
        val cal = calendarAt(timestampMillis, timeZone)
        return cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR)
    }

    fun monthYearKey(
        timestampMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Long {
        val cal = calendarAt(timestampMillis, timeZone)
        return cal.get(Calendar.YEAR) * 100L + (cal.get(Calendar.MONTH) + 1)
    }

    private fun formatTime(timestampMillis: Long, timeZone: TimeZone): String =
        formatDate(timestampMillis, "h:mm a", timeZone, Locale.ENGLISH)

    private fun formatDate(
        timestampMillis: Long,
        pattern: String,
        timeZone: TimeZone,
        locale: Locale,
    ): String {
        val sdf = SimpleDateFormat(pattern, latinLocale(locale)).apply {
            this.timeZone = timeZone
        }
        val formatted = sdf.format(Date(timestampMillis))
        // Standardize 4-letter English "Sept" (from en_GB / en_IN CLDR) to 3-letter "Sep"
        return formatted.replace(SEPT_REGEX, "Sep")
    }

    private val SEPT_REGEX = Regex("\\bSept\\.?\\b")

    private fun calendarAt(millis: Long, timeZone: TimeZone): Calendar =
        Calendar.getInstance(timeZone, Locale.ENGLISH).apply {
            timeInMillis = millis
        }

    private fun isSameDay(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

    private fun isYesterday(msgCal: Calendar, nowCal: Calendar): Boolean {
        val yesterday = (nowCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, -1)
        }
        return isSameDay(msgCal, yesterday)
    }
}
