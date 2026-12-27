package com.sandeshkosh.app.domain.parser

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.util.regex.Pattern

@Serializable
data class OtpPatternRule(
    val name: String,
    val regex: String,
    val group: Int = 1,
    val requiresContext: Boolean = false,
)

@Serializable
data class OtpRulesConfig(
    val version: Int = 1,
    val otpContextKeywords: List<String> = emptyList(),
    val negativeLineKeywords: List<String> = emptyList(),
    val patterns: List<OtpPatternRule> = emptyList(),
    val falsePositiveBeforeRegexes: List<String> = emptyList(),
    val falsePositiveAfterRegexes: List<String> = emptyList(),
)

class OtpParser(
    private val config: OtpRulesConfig,
) {
    private data class CompiledRule(
        val rule: OtpPatternRule,
        val pattern: Pattern,
    )

    private val contextKeywords = config.otpContextKeywords.map { it.lowercase() }
    private val compiledRules = config.patterns.map { rule ->
        CompiledRule(rule = rule, pattern = Pattern.compile(rule.regex))
    }
    private val beforeFalsePositives = config.falsePositiveBeforeRegexes.map { Pattern.compile(it) }
    private val afterFalsePositives = config.falsePositiveAfterRegexes.map { Pattern.compile(it) }
    private val currencyBeforePattern = Pattern.compile("(?i)(?:rs\\.?|inr|₹)\\s*[\\d,]*$")

    fun extractOtp(body: String): String? {
        if (body.isBlank()) return null
        val lowerBody = body.lowercase()
        val hasContext = contextKeywords.any { lowerBody.contains(it) }

        for (compiled in compiledRules) {
            if (compiled.rule.requiresContext && !hasContext) continue
            val matcher = compiled.pattern.matcher(body)
            while (matcher.find()) {
                val groupIdx = compiled.rule.group
                if (groupIdx > matcher.groupCount()) continue
                val candidate = matcher.group(groupIdx) ?: continue
                val start = matcher.start(groupIdx)
                val end = matcher.end(groupIdx)

                if (candidate.length !in 4..8) continue
                if (!candidate.all { it.isDigit() }) continue
                if (start > 0 && body[start - 1].isDigit()) continue
                if (end < body.length && body[end].isDigit()) continue

                if (isFalsePositive(body, start, end)) continue
                return candidate
            }
        }
        return null
    }

    private fun isFalsePositive(body: String, start: Int, end: Int): Boolean {
        val beforeWindow = body.substring((start - 32).coerceAtLeast(0), start)
        val afterWindow = body.substring(end, (end + 16).coerceAtMost(body.length))

        if (currencyBeforePattern.matcher(beforeWindow).find()) return true
        if (beforeFalsePositives.any { it.matcher(beforeWindow).find() }) return true
        if (afterFalsePositives.any { it.matcher(afterWindow).find() }) return true

        // Reject comma-grouped numeric fragments like 1,250 or 14,999
        if (start > 0 && body[start - 1] == ',') return true
        if (end < body.length && body[end] == ',') return true

        return false
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun fromJson(rawJson: String): OtpParser {
            val config = json.decodeFromString<OtpRulesConfig>(rawJson)
            return OtpParser(config)
        }

        fun fromStream(inputStream: InputStream): OtpParser =
            fromJson(inputStream.bufferedReader().use { it.readText() })
    }
}
