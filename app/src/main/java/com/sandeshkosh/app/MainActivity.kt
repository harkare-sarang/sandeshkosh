package com.sandeshkosh.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sandeshkosh.app.data.ai.AgentSessionSecurityState
import com.sandeshkosh.app.data.preferences.UserPreferencesDataStore
import com.sandeshkosh.app.domain.model.AppFontSize
import com.sandeshkosh.app.domain.model.AppThemeMode
import com.sandeshkosh.app.telephony.ComposeSmsActivity
import com.sandeshkosh.app.telephony.SmsNotificationHelper
import com.sandeshkosh.app.ui.navigation.SandeshKoshNavHost
import com.sandeshkosh.app.ui.theme.SandeshKoshTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject
    lateinit var preferences: UserPreferencesDataStore

    @Inject
    lateinit var sessionSecurityState: AgentSessionSecurityState

    private val externalComposeRequest = MutableStateFlow<Pair<String, String>?>(null)
    private val externalOpenThreadRequest = MutableStateFlow<Pair<Long, String>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntents(intent)

        setContent {
            val themeMode by preferences.themeMode.collectAsStateWithLifecycle(
                initialValue = AppThemeMode.SYSTEM
            )
            val fontSize by preferences.fontSize.collectAsStateWithLifecycle(
                initialValue = AppFontSize.DEFAULT
            )
            val onboardingCompleted by preferences.onboardingCompleted.collectAsStateWithLifecycle(
                initialValue = false
            )
            val showOffersTab by preferences.showOffersTab.collectAsStateWithLifecycle(
                initialValue = true
            )
            val composeRequest by externalComposeRequest.collectAsStateWithLifecycle()
            val openThreadRequest by externalOpenThreadRequest.collectAsStateWithLifecycle()

            SandeshKoshTheme(
                themeMode = themeMode,
                fontSize = fontSize,
            ) {
                SandeshKoshNavHost(
                    onboardingCompleted = onboardingCompleted,
                    showOffersTab = showOffersTab,
                    externalComposeRequest = composeRequest,
                    onConsumeExternalCompose = { externalComposeRequest.value = null },
                    externalOpenThreadRequest = openThreadRequest,
                    onConsumeExternalOpenThread = { externalOpenThreadRequest.value = null },
                    onLeaveFinanceFlow = { sessionSecurityState.setBalanceRevealed(false) },
                )
            }
        }
    }

    override fun onStop() {
        super.onStop()
        sessionSecurityState.setBalanceRevealed(false)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntents(intent)
    }

    private fun handleIncomingIntents(intent: Intent?) {
        val threadId = intent?.getLongExtra(SmsNotificationHelper.EXTRA_THREAD_ID, -1L) ?: -1L
        if (threadId > 0L) {
            val addr = intent?.getStringExtra(SmsNotificationHelper.EXTRA_THREAD_ADDRESS).orEmpty()
            externalOpenThreadRequest.value = threadId to addr
            return
        }
        val recipient = intent?.getStringExtra(ComposeSmsActivity.EXTRA_COMPOSE_RECIPIENT).orEmpty()
        val body = intent?.getStringExtra(ComposeSmsActivity.EXTRA_COMPOSE_BODY).orEmpty()
        if (recipient.isNotBlank() || body.isNotBlank()) {
            externalComposeRequest.value = recipient to body
        }
    }
}
