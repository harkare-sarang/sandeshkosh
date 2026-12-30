package com.sandeshkosh.app.ui.navigation

import kotlinx.serialization.Serializable

sealed interface SandeshRoute {
    @Serializable
    data object Onboarding : SandeshRoute

    @Serializable
    data object Messages : SandeshRoute

    @Serializable
    data object Reminders : SandeshRoute

    @Serializable
    data object Finance : SandeshRoute

    @Serializable
    data object Offers : SandeshRoute

    @Serializable
    data class Conversation(
        val threadId: Long,
        val recipientAddress: String = "",
        val initialBody: String = "",
    ) : SandeshRoute

    @Serializable
    data class NewMessage(
        val recipientAddress: String = "",
        val initialBody: String = "",
    ) : SandeshRoute

    @Serializable
    data object GlobalSearch : SandeshRoute

    @Serializable
    data object BlockedSenders : SandeshRoute

    @Serializable
    data object ArchivedThreads : SandeshRoute

    @Serializable
    data object CustomRules : SandeshRoute

    @Serializable
    data object Settings : SandeshRoute

    @Serializable
    data object BackupRestore : SandeshRoute

    @Serializable
    data class AccountTransactions(
        val accountKey: String = "",
        val revealed: Boolean = false,
    ) : SandeshRoute

    @Serializable
    data class AskAi(
        val initialPrompt: String = "",
    ) : SandeshRoute

    @Serializable
    data object OfflineModels : SandeshRoute
}
