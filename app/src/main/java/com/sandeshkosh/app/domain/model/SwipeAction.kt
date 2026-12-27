package com.sandeshkosh.app.domain.model

enum class SwipeAction {
    MARK_READ_UNREAD,
    DELETE,
    ARCHIVE,
    STAR_UNSTAR,
    PIN_UNPIN,
    BLOCK_SENDER,
    NONE;

    companion object {
        fun fromStored(raw: String?, default: SwipeAction): SwipeAction =
            entries.firstOrNull { it.name == raw } ?: default
    }
}
