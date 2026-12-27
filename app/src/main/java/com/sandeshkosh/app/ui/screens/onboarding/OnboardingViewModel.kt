package com.sandeshkosh.app.ui.screens.onboarding

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.sandeshkosh.app.data.preferences.UserPreferencesDataStore
import com.sandeshkosh.app.data.worker.InitialSyncWorker
import com.sandeshkosh.app.telephony.DefaultSmsRoleHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OnboardingUiState(
    val isDefaultSmsApp: Boolean = false,
    val hasSmsPermissions: Boolean = false,
    val isSyncing: Boolean = false,
    val syncedCount: Int = 0,
    val totalCount: Int = 0,
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val defaultSmsRoleHelper: DefaultSmsRoleHelper,
    private val preferences: UserPreferencesDataStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        OnboardingUiState(
            isDefaultSmsApp = defaultSmsRoleHelper.isDefaultSmsApp(),
            hasSmsPermissions = checkSmsPermissions(),
        )
    )
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            WorkManager.getInstance(context)
                .getWorkInfosForUniqueWorkFlow(InitialSyncWorker.WORK_NAME)
                .collect { infos ->
                    val info = infos.firstOrNull()
                    val running = info?.state == WorkInfo.State.RUNNING || info?.state == WorkInfo.State.ENQUEUED
                    val synced = info?.progress?.getInt(InitialSyncWorker.KEY_SYNCED_COUNT, 0)
                        ?: info?.outputData?.getInt(InitialSyncWorker.KEY_SYNCED_COUNT, 0)
                        ?: 0
                    val total = info?.progress?.getInt(InitialSyncWorker.KEY_TOTAL_COUNT, 0) ?: 0
                    _uiState.update {
                        it.copy(
                            isSyncing = running,
                            syncedCount = synced,
                            totalCount = total,
                        )
                    }
                }
        }
    }

    fun getRequestDefaultSmsIntent(): Intent? = defaultSmsRoleHelper.createRequestDefaultSmsIntent()

    fun requiredRuntimePermissions(): Array<String> {
        val perms = mutableListOf(
            Manifest.permission.READ_SMS,
            Manifest.permission.SEND_SMS,
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CONTACTS,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        return perms.toTypedArray()
    }

    fun refreshStatusAndSyncIfReady() {
        val isDefault = defaultSmsRoleHelper.isDefaultSmsApp()
        val hasPerms = checkSmsPermissions()
        _uiState.update {
            it.copy(
                isDefaultSmsApp = isDefault,
                hasSmsPermissions = hasPerms,
            )
        }
        if (hasPerms) {
            InitialSyncWorker.enqueue(context)
        }
    }

    fun completeOnboarding(onDone: () -> Unit) {
        viewModelScope.launch {
            if (checkSmsPermissions()) {
                InitialSyncWorker.enqueue(context)
            }
            preferences.setOnboardingCompleted(true)
            onDone()
        }
    }

    private fun checkSmsPermissions(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) ==
            PackageManager.PERMISSION_GRANTED
}
