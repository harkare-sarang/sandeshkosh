package com.sandeshkosh.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sandeshkosh.app.domain.model.AppFontSize
import com.sandeshkosh.app.domain.model.AppThemeMode
import com.sandeshkosh.app.domain.model.HardwareBackend
import com.sandeshkosh.app.domain.model.SwipeAction
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "sandeshkosh_prefs")

@Singleton
class UserPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val APP_LANGUAGE_TAG = stringPreferencesKey("app_language_tag")
        val APP_FONT_SIZE = stringPreferencesKey("app_font_size")
        val SHOW_OFFERS_TAB = booleanPreferencesKey("show_offers_tab")
        val PREFERRED_SIM_SUB_ID = intPreferencesKey("preferred_sim_sub_id")
        val INITIAL_SYNC_COMPLETED = booleanPreferencesKey("initial_sync_completed")
        val LAST_SYNCED_SMS_ID = longPreferencesKey("last_synced_sms_id")
        val LAST_SYNC_TIMESTAMP = longPreferencesKey("last_sync_timestamp")

        val SWIPE_RIGHT_ACTION = stringPreferencesKey("swipe_right_action")
        val SWIPE_LEFT_ACTION = stringPreferencesKey("swipe_left_action")

        val BIOMETRIC_FINANCE_LOCK = booleanPreferencesKey("biometric_finance_lock")
        val HIDDEN_FINANCE_ACCOUNTS = stringSetPreferencesKey("hidden_finance_accounts")
        val AUTO_DELETE_OTP_DAYS = intPreferencesKey("auto_delete_otp_days")
        val AUTO_DELETE_PROMO_DAYS = intPreferencesKey("auto_delete_promo_days")
        val PROTECT_STARRED_MESSAGES = booleanPreferencesKey("protect_starred_messages")
        val BACKUP_FREQUENCY = stringPreferencesKey("backup_frequency")
        val BACKUP_WIFI_ONLY = booleanPreferencesKey("backup_wifi_only")
        val LAST_BACKUP_TIMESTAMP = longPreferencesKey("last_backup_timestamp")
        val REMINDER_ENGINE_VERSION = intPreferencesKey("reminder_engine_version")
        val FINANCE_ENGINE_VERSION = intPreferencesKey("finance_engine_version")

        val NOTIF_PERSONAL_ENABLED = booleanPreferencesKey("notif_personal_enabled")
        val NOTIF_TX_ENABLED = booleanPreferencesKey("notif_tx_enabled")
        val NOTIF_PROMO_ENABLED = booleanPreferencesKey("notif_promo_enabled")

        val AI_ACTIVE_MODEL_ID = stringPreferencesKey("ai_active_model_id")
        val AI_HARDWARE_BACKEND = stringPreferencesKey("ai_hardware_backend")
        val AI_CUSTOM_MODELS_JSON = stringPreferencesKey("ai_custom_models_json")
    }

    val onboardingCompleted: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.ONBOARDING_COMPLETED] ?: false
    }

    val themeMode: Flow<AppThemeMode> = context.dataStore.data.map { prefs ->
        AppThemeMode.fromStored(prefs[Keys.THEME_MODE])
    }

    val appLanguageTag: Flow<String> = context.dataStore.data.map {
        it[Keys.APP_LANGUAGE_TAG] ?: ""
    }

    val fontSize: Flow<AppFontSize> = context.dataStore.data.map { prefs ->
        AppFontSize.fromStored(prefs[Keys.APP_FONT_SIZE])
    }

    val showOffersTab: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.SHOW_OFFERS_TAB] ?: true
    }

    val preferredSimSubId: Flow<Int> = context.dataStore.data.map {
        it[Keys.PREFERRED_SIM_SUB_ID] ?: -1
    }

    val lastSyncTimestamp: Flow<Long> = context.dataStore.data.map {
        it[Keys.LAST_SYNC_TIMESTAMP] ?: 0L
    }

    val initialSyncCompleted: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.INITIAL_SYNC_COMPLETED] ?: false
    }

    val lastSyncedSmsId: Flow<Long> = context.dataStore.data.map {
        it[Keys.LAST_SYNCED_SMS_ID] ?: 0L
    }

    val swipeRightAction: Flow<SwipeAction> = context.dataStore.data.map { prefs ->
        SwipeAction.fromStored(prefs[Keys.SWIPE_RIGHT_ACTION], SwipeAction.MARK_READ_UNREAD)
    }

    val swipeLeftAction: Flow<SwipeAction> = context.dataStore.data.map { prefs ->
        SwipeAction.fromStored(prefs[Keys.SWIPE_LEFT_ACTION], SwipeAction.DELETE)
    }

    val biometricFinanceLock: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.BIOMETRIC_FINANCE_LOCK] ?: true
    }

    suspend fun isBiometricLockRequired(): Boolean = biometricFinanceLock.first()

    val hiddenFinanceAccounts: Flow<Set<String>> = context.dataStore.data.map {
        it[Keys.HIDDEN_FINANCE_ACCOUNTS] ?: emptySet()
    }

    val autoDeleteOtpDays: Flow<Int> = context.dataStore.data.map {
        it[Keys.AUTO_DELETE_OTP_DAYS] ?: 3
    }

    val autoDeletePromoDays: Flow<Int> = context.dataStore.data.map {
        it[Keys.AUTO_DELETE_PROMO_DAYS] ?: 15
    }

    val protectStarredMessages: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.PROTECT_STARRED_MESSAGES] ?: true
    }

    val backupFrequency: Flow<String> = context.dataStore.data.map {
        it[Keys.BACKUP_FREQUENCY] ?: "Daily"
    }

    val backupWifiOnly: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.BACKUP_WIFI_ONLY] ?: true
    }

    val lastBackupTimestamp: Flow<Long> = context.dataStore.data.map {
        it[Keys.LAST_BACKUP_TIMESTAMP] ?: 0L
    }

    val reminderEngineVersion: Flow<Int> = context.dataStore.data.map {
        it[Keys.REMINDER_ENGINE_VERSION] ?: 1
    }

    val financeEngineVersion: Flow<Int> = context.dataStore.data.map {
        it[Keys.FINANCE_ENGINE_VERSION] ?: 1
    }

    val notifPersonalEnabled: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.NOTIF_PERSONAL_ENABLED] ?: true
    }

    val notifTxEnabled: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.NOTIF_TX_ENABLED] ?: true
    }

    val notifPromoEnabled: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.NOTIF_PROMO_ENABLED] ?: true
    }

    val aiActiveModelId: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[Keys.AI_ACTIVE_MODEL_ID]?.takeIf { it.isNotBlank() }
    }

    val aiHardwareBackend: Flow<HardwareBackend> = context.dataStore.data.map { prefs ->
        HardwareBackend.fromStored(prefs[Keys.AI_HARDWARE_BACKEND])
    }

    val aiCustomModelsJson: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.AI_CUSTOM_MODELS_JSON] ?: "[]"
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAppLanguageTag(tag: String) {
        context.dataStore.edit { it[Keys.APP_LANGUAGE_TAG] = tag }
    }

    suspend fun setFontSize(size: AppFontSize) {
        context.dataStore.edit { it[Keys.APP_FONT_SIZE] = size.name }
    }

    suspend fun setShowOffersTab(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_OFFERS_TAB] = show }
    }

    suspend fun setPreferredSimSubId(subId: Int) {
        context.dataStore.edit { it[Keys.PREFERRED_SIM_SUB_ID] = subId }
    }

    suspend fun setLastSyncTimestamp(timestamp: Long) {
        context.dataStore.edit { it[Keys.LAST_SYNC_TIMESTAMP] = timestamp }
    }

    suspend fun setInitialSyncCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.INITIAL_SYNC_COMPLETED] = completed }
    }

    suspend fun setLastSyncedSmsId(smsId: Long) {
        context.dataStore.edit { it[Keys.LAST_SYNCED_SMS_ID] = smsId }
    }

    suspend fun setSwipeRightAction(action: SwipeAction) {
        context.dataStore.edit { it[Keys.SWIPE_RIGHT_ACTION] = action.name }
    }

    suspend fun setSwipeLeftAction(action: SwipeAction) {
        context.dataStore.edit { it[Keys.SWIPE_LEFT_ACTION] = action.name }
    }

    suspend fun setBiometricFinanceLock(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BIOMETRIC_FINANCE_LOCK] = enabled }
    }

    suspend fun setAccountHidden(accountKey: String, hidden: Boolean) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_FINANCE_ACCOUNTS] ?: emptySet()
            prefs[Keys.HIDDEN_FINANCE_ACCOUNTS] = if (hidden) current + accountKey else current - accountKey
        }
    }

    suspend fun clearHiddenAccounts() {
        context.dataStore.edit { it[Keys.HIDDEN_FINANCE_ACCOUNTS] = emptySet() }
    }

    suspend fun setAutoDeleteOtpDays(days: Int) {
        context.dataStore.edit { it[Keys.AUTO_DELETE_OTP_DAYS] = days }
    }

    suspend fun setAutoDeletePromoDays(days: Int) {
        context.dataStore.edit { it[Keys.AUTO_DELETE_PROMO_DAYS] = days }
    }

    suspend fun setProtectStarredMessages(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PROTECT_STARRED_MESSAGES] = enabled }
    }

    suspend fun setBackupFrequency(frequency: String) {
        context.dataStore.edit { it[Keys.BACKUP_FREQUENCY] = frequency }
    }

    suspend fun setBackupWifiOnly(wifiOnly: Boolean) {
        context.dataStore.edit { it[Keys.BACKUP_WIFI_ONLY] = wifiOnly }
    }

    suspend fun setLastBackupTimestamp(timestamp: Long) {
        context.dataStore.edit { it[Keys.LAST_BACKUP_TIMESTAMP] = timestamp }
    }

    suspend fun setReminderEngineVersion(version: Int) {
        context.dataStore.edit { it[Keys.REMINDER_ENGINE_VERSION] = version }
    }

    suspend fun setFinanceEngineVersion(version: Int) {
        context.dataStore.edit { it[Keys.FINANCE_ENGINE_VERSION] = version }
    }

    suspend fun setNotifPersonalEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIF_PERSONAL_ENABLED] = enabled }
    }

    suspend fun setNotifTxEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIF_TX_ENABLED] = enabled }
    }

    suspend fun setNotifPromoEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIF_PROMO_ENABLED] = enabled }
    }

    suspend fun setAiActiveModelId(modelId: String?) {
        context.dataStore.edit { prefs ->
            if (modelId.isNullOrBlank()) {
                prefs.remove(Keys.AI_ACTIVE_MODEL_ID)
            } else {
                prefs[Keys.AI_ACTIVE_MODEL_ID] = modelId
            }
        }
    }

    suspend fun setAiHardwareBackend(backend: HardwareBackend) {
        context.dataStore.edit { it[Keys.AI_HARDWARE_BACKEND] = backend.name }
    }

    suspend fun setAiCustomModelsJson(json: String) {
        context.dataStore.edit { it[Keys.AI_CUSTOM_MODELS_JSON] = json }
    }
}
