package com.sandeshkosh.app.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.sandeshkosh.app.ui.components.matte.BottomNavTab
import com.sandeshkosh.app.ui.components.matte.FloatingPillBottomBar
import com.sandeshkosh.app.ui.screens.archived.ArchivedThreadsScreen
import com.sandeshkosh.app.ui.screens.ai.AskAiScreen
import com.sandeshkosh.app.ui.screens.ai.OfflineModelManagerScreen
import com.sandeshkosh.app.ui.screens.backup.BackupRestoreScreen
import com.sandeshkosh.app.ui.screens.blocked.BlockedSendersScreen
import com.sandeshkosh.app.ui.screens.finance.AccountTransactionsScreen
import com.sandeshkosh.app.ui.screens.finance.FinanceScreen
import com.sandeshkosh.app.ui.screens.inbox.InboxScreen
import com.sandeshkosh.app.ui.screens.offers.OffersScreen
import com.sandeshkosh.app.ui.screens.onboarding.OnboardingScreen
import com.sandeshkosh.app.ui.screens.reminders.RemindersScreen
import com.sandeshkosh.app.ui.screens.rules.CustomRulesScreen
import com.sandeshkosh.app.ui.screens.search.GlobalSearchScreen
import com.sandeshkosh.app.ui.screens.settings.SettingsScreen
import com.sandeshkosh.app.ui.screens.thread.ThreadScreen

@Composable
fun SandeshKoshNavHost(
    onboardingCompleted: Boolean,
    showOffersTab: Boolean,
    externalComposeRequest: Pair<String, String>?,
    onConsumeExternalCompose: () -> Unit,
    externalOpenThreadRequest: Pair<Long, String>? = null,
    onConsumeExternalOpenThread: () -> Unit = {},
    onLeaveFinanceFlow: () -> Unit = {},
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination

    val activeBottomTab = when {
        currentDest?.hasRoute<SandeshRoute.Messages>() == true -> BottomNavTab.MESSAGES
        currentDest?.hasRoute<SandeshRoute.Reminders>() == true -> BottomNavTab.REMINDERS
        currentDest?.hasRoute<SandeshRoute.Finance>() == true -> BottomNavTab.FINANCE
        currentDest?.hasRoute<SandeshRoute.Offers>() == true -> BottomNavTab.OFFERS
        else -> null
    }

    // Keep Finance biometric session unlocked while navigating between Finance, Account/Card Detail,
    // and Ask AI; automatically re-lock as soon as the user leaves the Finance flow.
    val isInFinanceFlow = currentDest != null && (
        currentDest.hasRoute<SandeshRoute.Finance>() ||
            currentDest.hasRoute<SandeshRoute.AccountTransactions>() ||
            currentDest.hasRoute<SandeshRoute.AskAi>()
        )
    LaunchedEffect(isInFinanceFlow, currentDest) {
        if (currentDest != null && !isInFinanceFlow) {
            onLeaveFinanceFlow()
        }
    }

    LaunchedEffect(externalComposeRequest) {
        if (externalComposeRequest != null) {
            navController.navigate(
                SandeshRoute.NewMessage(
                    recipientAddress = externalComposeRequest.first,
                    initialBody = externalComposeRequest.second,
                )
            )
            onConsumeExternalCompose()
        }
    }

    LaunchedEffect(externalOpenThreadRequest) {
        if (externalOpenThreadRequest != null) {
            navController.navigate(
                SandeshRoute.Conversation(
                    threadId = externalOpenThreadRequest.first,
                    recipientAddress = externalOpenThreadRequest.second,
                )
            )
            onConsumeExternalOpenThread()
        }
    }

    val startDestination: SandeshRoute = if (onboardingCompleted) {
        SandeshRoute.Messages
    } else {
        SandeshRoute.Onboarding
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = startDestination,
        ) {
            composable<SandeshRoute.Onboarding> {
                OnboardingScreen(
                    onFinished = {
                        navController.navigate(SandeshRoute.Messages) {
                            popUpTo<SandeshRoute.Onboarding> { inclusive = true }
                        }
                    }
                )
            }

            composable<SandeshRoute.Messages> {
                InboxScreen(
                    onThreadClick = { thread ->
                        navController.navigate(
                            SandeshRoute.Conversation(
                                threadId = thread.threadId,
                                recipientAddress = thread.address,
                            )
                        )
                    },
                    onComposeClick = {
                        navController.navigate(SandeshRoute.NewMessage())
                    },
                    onSearchClick = {
                        navController.navigate(SandeshRoute.GlobalSearch)
                    },
                    onOpenBlockedSenders = {
                        navController.navigate(SandeshRoute.BlockedSenders)
                    },
                    onOpenArchived = {
                        navController.navigate(SandeshRoute.ArchivedThreads)
                    },
                    onOpenSettings = {
                        navController.navigate(SandeshRoute.Settings)
                    },
                    onOpenOnboarding = {
                        navController.navigate(SandeshRoute.Onboarding)
                    },
                )
            }

            composable<SandeshRoute.GlobalSearch> {
                GlobalSearchScreen(
                    onBackClick = { navController.popBackStack() },
                    onResultClick = { threadId, address ->
                        navController.navigate(
                            SandeshRoute.Conversation(
                                threadId = threadId,
                                recipientAddress = address,
                            )
                        )
                    },
                )
            }

            composable<SandeshRoute.BlockedSenders> {
                BlockedSendersScreen(
                    onBackClick = { navController.popBackStack() },
                )
            }

            composable<SandeshRoute.ArchivedThreads> {
                ArchivedThreadsScreen(
                    onBackClick = { navController.popBackStack() },
                    onThreadClick = { thread ->
                        navController.navigate(
                            SandeshRoute.Conversation(
                                threadId = thread.threadId,
                                recipientAddress = thread.address,
                            )
                        )
                    },
                )
            }

            composable<SandeshRoute.CustomRules> {
                CustomRulesScreen(
                    onBackClick = { navController.popBackStack() },
                )
            }

            composable<SandeshRoute.Settings> {
                SettingsScreen(
                    onBackClick = { navController.popBackStack() },
                    onOpenBackupRestore = { navController.navigate(SandeshRoute.BackupRestore) },
                    onOpenBlockedSenders = { navController.navigate(SandeshRoute.BlockedSenders) },
                    onOpenCustomRules = { navController.navigate(SandeshRoute.CustomRules) },
                    onOpenOfflineModels = { navController.navigate(SandeshRoute.OfflineModels) },
                )
            }

            composable<SandeshRoute.BackupRestore> {
                BackupRestoreScreen(
                    onBackClick = { navController.popBackStack() },
                )
            }

            composable<SandeshRoute.Reminders> {
                RemindersScreen(
                    onOpenThread = { threadId ->
                        navController.navigate(SandeshRoute.Conversation(threadId = threadId))
                    },
                    onOpenAskAi = { navController.navigate(SandeshRoute.AskAi()) },
                )
            }

            composable<SandeshRoute.Finance> {
                FinanceScreen(
                    onOpenAccountLedger = { accountKey, revealed ->
                        navController.navigate(
                            SandeshRoute.AccountTransactions(
                                accountKey = accountKey,
                                revealed = revealed,
                            )
                        )
                    },
                    onOpenAllTransactions = { revealed ->
                        navController.navigate(
                            SandeshRoute.AccountTransactions(
                                accountKey = "",
                                revealed = revealed,
                            )
                        )
                    },
                    onOpenAskAi = { navController.navigate(SandeshRoute.AskAi()) },
                    onOpenReminders = {
                        navController.navigate(SandeshRoute.Reminders) {
                            popUpTo<SandeshRoute.Messages> { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }

            composable<SandeshRoute.AskAi> {
                AskAiScreen(
                    onBackClick = { navController.popBackStack() },
                    onOpenModelManager = { navController.navigate(SandeshRoute.OfflineModels) },
                    onOpenThread = { threadId ->
                        navController.navigate(SandeshRoute.Conversation(threadId = threadId))
                    },
                )
            }

            composable<SandeshRoute.OfflineModels> {
                OfflineModelManagerScreen(
                    onBackClick = { navController.popBackStack() },
                )
            }

            composable<SandeshRoute.AccountTransactions> {
                AccountTransactionsScreen(
                    onBackClick = { navController.popBackStack() },
                    onOpenThread = { threadId ->
                        navController.navigate(SandeshRoute.Conversation(threadId = threadId))
                    },
                    onOpenAskAi = { scopedPrompt ->
                        navController.navigate(SandeshRoute.AskAi(initialPrompt = scopedPrompt))
                    },
                    onOpenReminders = {
                        navController.navigate(SandeshRoute.Reminders) {
                            popUpTo<SandeshRoute.Messages> { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }

            composable<SandeshRoute.Offers> {
                OffersScreen(
                    onOpenThread = { threadId ->
                        navController.navigate(SandeshRoute.Conversation(threadId = threadId))
                    },
                )
            }

            composable<SandeshRoute.Conversation> {
                ThreadScreen(
                    isNewMessage = false,
                    onBackClick = { navController.popBackStack() },
                )
            }

            composable<SandeshRoute.NewMessage> {
                ThreadScreen(
                    isNewMessage = true,
                    onBackClick = { navController.popBackStack() },
                )
            }
        }

        if (activeBottomTab != null) {
            FloatingPillBottomBar(
                selectedTab = activeBottomTab,
                showOffersTab = showOffersTab,
                onSelectTab = { tab ->
                    navController.navigate(tab.route) {
                        popUpTo<SandeshRoute.Messages> { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}
