package com.sandeshkosh.app.screenshots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import com.github.takahirom.roborazzi.captureRoboImage
import com.sandeshkosh.app.domain.model.AppFontSize
import com.sandeshkosh.app.domain.model.AppThemeMode
import com.sandeshkosh.app.ui.components.matte.BottomNavTab
import com.sandeshkosh.app.ui.components.matte.FloatingPillBottomBar
import com.sandeshkosh.app.ui.screens.ai.AskAiScreenContent
import com.sandeshkosh.app.ui.screens.ai.OfflineModelManagerScreenContent
import com.sandeshkosh.app.ui.screens.finance.AccountTransactionsScreenContent
import com.sandeshkosh.app.ui.screens.finance.FinanceScreenContent
import com.sandeshkosh.app.ui.screens.inbox.InboxScreenContent
import com.sandeshkosh.app.ui.screens.inbox.InboxTab
import com.sandeshkosh.app.ui.screens.offers.OffersScreenContent
import com.sandeshkosh.app.ui.screens.reminders.RemindersScreenContent
import com.sandeshkosh.app.ui.screens.settings.SettingsScreenContent
import com.sandeshkosh.app.ui.theme.SandeshKoshTheme
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-420dpi")
class SandeshKoshScreenshotTest(
    private val themeDir: String,
    private val themeMode: AppThemeMode,
    private val screenId: String,
) {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun renderScreenshot() {
        composeRule.setContent {
            SandeshKoshTheme(
                themeMode = themeMode,
                fontSize = AppFontSize.DEFAULT,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    when (screenId) {
                        "01-inbox-all" -> {
                            val pagingItems = flowOf(PagingData.from(FakeScreenshotFixtures.allThreads)).collectAsLazyPagingItems()
                            InboxScreenContent(
                                uiState = FakeScreenshotFixtures.inboxUiState(InboxTab.ALL),
                                lazyThreads = pagingItems,
                            )
                            FloatingPillBottomBar(
                                selectedTab = BottomNavTab.MESSAGES,
                                showOffersTab = true,
                                onSelectTab = {},
                                modifier = Modifier.align(Alignment.BottomCenter),
                            )
                        }
                        "02-inbox-transactions" -> {
                            val pagingItems = flowOf(PagingData.from(FakeScreenshotFixtures.transactionThreads)).collectAsLazyPagingItems()
                            InboxScreenContent(
                                uiState = FakeScreenshotFixtures.inboxUiState(InboxTab.TRANSACTIONS),
                                lazyThreads = pagingItems,
                            )
                            FloatingPillBottomBar(
                                selectedTab = BottomNavTab.MESSAGES,
                                showOffersTab = true,
                                onSelectTab = {},
                                modifier = Modifier.align(Alignment.BottomCenter),
                            )
                        }
                        "03-inbox-personal" -> {
                            val pagingItems = flowOf(PagingData.from(FakeScreenshotFixtures.personalThreads)).collectAsLazyPagingItems()
                            InboxScreenContent(
                                uiState = FakeScreenshotFixtures.inboxUiState(InboxTab.PERSONAL),
                                lazyThreads = pagingItems,
                            )
                            FloatingPillBottomBar(
                                selectedTab = BottomNavTab.MESSAGES,
                                showOffersTab = true,
                                onSelectTab = {},
                                modifier = Modifier.align(Alignment.BottomCenter),
                            )
                        }
                        "04-inbox-promos" -> {
                            val pagingItems = flowOf(PagingData.from(FakeScreenshotFixtures.promoThreads)).collectAsLazyPagingItems()
                            InboxScreenContent(
                                uiState = FakeScreenshotFixtures.inboxUiState(InboxTab.PROMOTIONS),
                                lazyThreads = pagingItems,
                            )
                            FloatingPillBottomBar(
                                selectedTab = BottomNavTab.MESSAGES,
                                showOffersTab = true,
                                onSelectTab = {},
                                modifier = Modifier.align(Alignment.BottomCenter),
                            )
                        }
                        "05-finance-accounts" -> {
                            FinanceScreenContent(uiState = FakeScreenshotFixtures.financeUiState)
                            FloatingPillBottomBar(
                                selectedTab = BottomNavTab.FINANCE,
                                showOffersTab = true,
                                onSelectTab = {},
                                modifier = Modifier.align(Alignment.BottomCenter),
                            )
                        }
                        "05b-finance-masked" -> {
                            FinanceScreenContent(uiState = FakeScreenshotFixtures.financeMaskedUiState)
                            FloatingPillBottomBar(
                                selectedTab = BottomNavTab.FINANCE,
                                showOffersTab = true,
                                onSelectTab = {},
                                modifier = Modifier.align(Alignment.BottomCenter),
                            )
                        }
                        "06-account-ledger" -> AccountTransactionsScreenContent(uiState = FakeScreenshotFixtures.accountLedgerUiState)
                        "06b-account-ledger-masked" -> AccountTransactionsScreenContent(uiState = FakeScreenshotFixtures.accountLedgerMaskedUiState)
                        "06c-account-ledger-search" -> AccountTransactionsScreenContent(
                            uiState = FakeScreenshotFixtures.accountLedgerUiState,
                            initialSearchExpanded = true,
                        )
                        "06d-credit-card-with-limit" -> AccountTransactionsScreenContent(uiState = FakeScreenshotFixtures.creditCardWithLimitUiState)
                        "06e-credit-card-no-limit" -> AccountTransactionsScreenContent(uiState = FakeScreenshotFixtures.creditCardNoLimitUiState)
                        "06f-credit-card-masked" -> AccountTransactionsScreenContent(uiState = FakeScreenshotFixtures.creditCardMaskedUiState)
                        "07-reminders" -> {
                            RemindersScreenContent(uiState = FakeScreenshotFixtures.remindersUiState, onOpenThread = {})
                            FloatingPillBottomBar(
                                selectedTab = BottomNavTab.REMINDERS,
                                showOffersTab = true,
                                onSelectTab = {},
                                modifier = Modifier.align(Alignment.BottomCenter),
                            )
                        }
                        "08-offers" -> {
                            OffersScreenContent(
                                uiState = FakeScreenshotFixtures.offersUiState,
                                onSelectCategory = {},
                                onOpenThread = {},
                            )
                            FloatingPillBottomBar(
                                selectedTab = BottomNavTab.OFFERS,
                                showOffersTab = true,
                                onSelectTab = {},
                                modifier = Modifier.align(Alignment.BottomCenter),
                            )
                        }
                        "09-ask-ai-locked" -> AskAiScreenContent(uiState = FakeScreenshotFixtures.askAiLockedUiState)
                        "10-ask-ai-spend-summary" -> AskAiScreenContent(uiState = FakeScreenshotFixtures.askAiSpendUiState)
                        "10b-ask-ai-thinking" -> AskAiScreenContent(uiState = FakeScreenshotFixtures.askAiThinkingUiState)
                        "11-offline-models" -> OfflineModelManagerScreenContent(uiState = FakeScreenshotFixtures.offlineModelsUiState)
                        "12-settings" -> SettingsScreenContent(uiState = FakeScreenshotFixtures.settingsUiState)
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(
            filePath = "build/outputs/roborazzi/$themeDir/$screenId.png"
        )
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}_{2}")
        fun data(): List<Array<Any>> {
            val themes = listOf(
                "light" to AppThemeMode.MATTE_LIGHT,
                "dark" to AppThemeMode.MATTE_DARK,
                "amoled" to AppThemeMode.AMOLED,
            )
            val screens = listOf(
                "01-inbox-all",
                "02-inbox-transactions",
                "03-inbox-personal",
                "04-inbox-promos",
                "05-finance-accounts",
                "05b-finance-masked",
                "06-account-ledger",
                "06b-account-ledger-masked",
                "06c-account-ledger-search",
                "06d-credit-card-with-limit",
                "06e-credit-card-no-limit",
                "06f-credit-card-masked",
                "07-reminders",
                "08-offers",
                "09-ask-ai-locked",
                "10-ask-ai-spend-summary",
                "10b-ask-ai-thinking",
                "11-offline-models",
                "12-settings",
            )
            return themes.flatMap { (dir, mode) ->
                screens.map { screen -> arrayOf(dir, mode, screen) }
            }
        }
    }
}
