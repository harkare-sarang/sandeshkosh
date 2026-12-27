package com.sandeshkosh.app.domain.model

enum class AppLanguage(
    val tag: String,
    val nativeLabel: String,
    val englishName: String,
    val mlKitCode: String? = null,
) {
    SYSTEM("", "System Default", "System Default"),
    ENGLISH("en", "English", "English"),
    HINDI("hi", "हिन्दी", "Hindi", "hi"),
    MARATHI("mr", "मराठी", "Marathi", "mr"),
    GUJARATI("gu", "ગુજરાતી", "Gujarati", "gu"),
    TAMIL("ta", "தமிழ்", "Tamil", "ta"),
    TELUGU("te", "తెలుగు", "Telugu"),
    KANNADA("kn", "ಕನ್ನಡ", "Kannada", "kn"),
    BENGALI("bn", "বাংলা", "Bengali"),
    MALAYALAM("ml", "മലയാളം", "Malayalam"),
    PUNJABI("pa", "ਪੰਜਾਬੀ", "Punjabi");

    companion object {
        fun fromTag(tag: String?): AppLanguage {
            val clean = tag?.trim()?.lowercase().orEmpty()
            if (clean.isBlank()) return SYSTEM
            return entries.firstOrNull { it.tag == clean || clean.startsWith("${it.tag}-") }
                ?: SYSTEM
        }
    }
}
