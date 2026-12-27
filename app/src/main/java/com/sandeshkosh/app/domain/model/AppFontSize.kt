package com.sandeshkosh.app.domain.model

enum class AppFontSize(val scaleFactor: Float) {
    SMALL(0.90f),
    DEFAULT(1.00f),
    LARGE(1.15f);

    companion object {
        fun fromStored(raw: String?): AppFontSize =
            entries.firstOrNull { it.name == raw } ?: DEFAULT
    }
}
