package com.sandeshkosh.app.ui.screens.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sandeshkosh.app.data.preferences.UserPreferencesDataStore
import com.sandeshkosh.app.data.repository.TelephonySmsRepository
import com.sandeshkosh.app.data.worker.AutoDeleteWorker
import com.sandeshkosh.app.data.worker.ReindexRemindersWorker
import com.sandeshkosh.app.domain.model.ActiveSimInfo
import com.sandeshkosh.app.domain.model.AppFontSize
import com.sandeshkosh.app.domain.model.AppLanguage
import com.sandeshkosh.app.domain.model.AppThemeMode
import com.sandeshkosh.app.domain.model.SwipeAction
import com.sandeshkosh.app.telephony.SimInfoProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val fontSize: AppFontSize = AppFontSize.DEFAULT,
    val showOffersTab: Boolean = true,
    val swipeRightAction: SwipeAction = SwipeAction.MARK_READ_UNREAD,
    val swipeLeftAction: SwipeAction = SwipeAction.DELETE,
    val otpRetentionDays: Int = 3,
    val promoRetentionDays: Int = 15,
    val protectStarred: Boolean = true,
    val biometricFinanceLock: Boolean = true,
    val blockedCount: Int = 0,
    val preferredSimSubId: Int = -1,
    val activeSims: List<ActiveSimInfo> = emptyList(),
    val notifPersonalEnabled: Boolean = true,
    val notifTxEnabled: Boolean = true,
    val notifPromoEnabled: Boolean = true,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferences: UserPreferencesDataStore,
    private val smsRepository: TelephonySmsRepository,
    simInfoProvider: SimInfoProvider,
) : ViewModel() {

    private val activeSims = MutableStateFlow(simInfoProvider.getActiveSims())

    private val appearanceFlow = combine(
        preferences.themeMode,
        preferences.appLanguageTag,
        preferences.fontSize,
        preferences.showOffersTab,
    ) { theme, langTag, fontSize, showOffers ->
        AppearanceSettings(theme, AppLanguage.fromTag(langTag), fontSize, showOffers)
    }

    private val swipeAndRetentionFlow = combine(
        preferences.swipeRightAction,
        preferences.swipeLeftAction,
        preferences.autoDeleteOtpDays,
        preferences.autoDeletePromoDays,
        preferences.protectStarredMessages,
    ) { rightAction, leftAction, otpDays, promoDays, protectStarred ->
        SwipeRetentionSettings(rightAction, leftAction, otpDays, promoDays, protectStarred)
    }

    private val securityAndNotifFlow = combine(
        preferences.biometricFinanceLock,
        preferences.preferredSimSubId,
        preferences.notifPersonalEnabled,
        preferences.notifTxEnabled,
        preferences.notifPromoEnabled,
    ) { bioLock, simSubId, notifPersonal, notifTx, notifPromo ->
        SecurityNotifSettings(bioLock, simSubId, notifPersonal, notifTx, notifPromo)
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        appearanceFlow,
        swipeAndRetentionFlow,
        securityAndNotifFlow,
        smsRepository.observeBlockedSenders(),
        activeSims,
    ) { appearance, swipeRet, secNotif, blocked, sims ->
        SettingsUiState(
            themeMode = appearance.themeMode,
            appLanguage = appearance.appLanguage,
            fontSize = appearance.fontSize,
            showOffersTab = appearance.showOffersTab,
            swipeRightAction = swipeRet.swipeRightAction,
            swipeLeftAction = swipeRet.swipeLeftAction,
            otpRetentionDays = swipeRet.otpDays,
            promoRetentionDays = swipeRet.promoDays,
            protectStarred = swipeRet.protectStarred,
            biometricFinanceLock = secNotif.biometricFinanceLock,
            blockedCount = blocked.size,
            preferredSimSubId = secNotif.preferredSimSubId,
            activeSims = sims,
            notifPersonalEnabled = secNotif.notifPersonalEnabled,
            notifTxEnabled = secNotif.notifTxEnabled,
            notifPromoEnabled = secNotif.notifPromoEnabled,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(),
    )

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch { preferences.setAppLanguageTag(language.tag) }
    }

    fun setFontSize(size: AppFontSize) {
        viewModelScope.launch { preferences.setFontSize(size) }
    }

    fun setShowOffersTab(show: Boolean) {
        viewModelScope.launch { preferences.setShowOffersTab(show) }
    }

    fun setSwipeRightAction(action: SwipeAction) {
        viewModelScope.launch { preferences.setSwipeRightAction(action) }
    }

    fun setSwipeLeftAction(action: SwipeAction) {
        viewModelScope.launch { preferences.setSwipeLeftAction(action) }
    }

    fun setOtpRetentionDays(days: Int) {
        viewModelScope.launch { preferences.setAutoDeleteOtpDays(days) }
    }

    fun setPromoRetentionDays(days: Int) {
        viewModelScope.launch { preferences.setAutoDeletePromoDays(days) }
    }

    fun setProtectStarredMessages(enabled: Boolean) {
        viewModelScope.launch { preferences.setProtectStarredMessages(enabled) }
    }

    fun setBiometricFinanceLock(enabled: Boolean) {
        viewModelScope.launch { preferences.setBiometricFinanceLock(enabled) }
    }

    fun setPreferredSimSubId(subId: Int) {
        viewModelScope.launch { preferences.setPreferredSimSubId(subId) }
    }

    fun setNotifPersonalEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setNotifPersonalEnabled(enabled) }
    }

    fun setNotifTxEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setNotifTxEnabled(enabled) }
    }

    fun setNotifPromoEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setNotifPromoEnabled(enabled) }
    }

    fun runAutoCleanupNow() {
        AutoDeleteWorker.runNow(context)
    }

    fun rescanAndCleanReminders() {
        ReindexRemindersWorker.enqueue(context, replace = true)
    }
}

private data class AppearanceSettings(
    val themeMode: AppThemeMode,
    val appLanguage: AppLanguage,
    val fontSize: AppFontSize,
    val showOffersTab: Boolean,
)

private data class SwipeRetentionSettings(
    val swipeRightAction: SwipeAction,
    val swipeLeftAction: SwipeAction,
    val otpDays: Int,
    val promoDays: Int,
    val protectStarred: Boolean,
)

private data class SecurityNotifSettings(
    val biometricFinanceLock: Boolean,
    val preferredSimSubId: Int,
    val notifPersonalEnabled: Boolean,
    val notifTxEnabled: Boolean,
    val notifPromoEnabled: Boolean,
)
