package com.sandeshkosh.app.domain.model

enum class AppThemeMode {
    SYSTEM,
    MATTE_DARK,
    MATTE_LIGHT,
    AMOLED;

    companion object {
        fun fromStored(raw: String?): AppThemeMode = when (raw) {
            "SYSTEM" -> SYSTEM
            "MATTE_DARK", "DARK_GLASS" -> MATTE_DARK
            "MATTE_LIGHT", "LIGHT_FROST" -> MATTE_LIGHT
            "AMOLED" -> AMOLED
            else -> SYSTEM
        }
    }
}
