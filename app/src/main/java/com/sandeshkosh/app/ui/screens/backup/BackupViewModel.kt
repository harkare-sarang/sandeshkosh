package com.sandeshkosh.app.ui.screens.backup

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sandeshkosh.app.data.preferences.UserPreferencesDataStore
import com.sandeshkosh.app.data.repository.TelephonySmsRepository
import com.sandeshkosh.app.data.repository.VaultBackupRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class BackupUiState(
    val lastBackupTimestamp: Long = 0L,
    val messageCount: Int = 0,
    val reminderCount: Int = 0,
    val frequency: String = "Daily",
    val wifiOnly: Boolean = true,
    val isBusy: Boolean = false,
    val statusMessage: String? = null,
)

@HiltViewModel
class BackupViewModel @Inject constructor(
    private val vaultBackupRepository: VaultBackupRepository,
    smsRepository: TelephonySmsRepository,
    private val preferences: UserPreferencesDataStore,
) : ViewModel() {

    private val isBusy = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<BackupUiState> = combine<Any?, BackupUiState>(
        preferences.lastBackupTimestamp,
        smsRepository.observeTotalMessageCount(),
        smsRepository.observeReminderCount(),
        preferences.backupFrequency,
        preferences.backupWifiOnly,
        isBusy,
        statusMessage,
    ) { values ->
        BackupUiState(
            lastBackupTimestamp = values[0] as Long,
            messageCount = values[1] as Int,
            reminderCount = values[2] as Int,
            frequency = values[3] as String,
            wifiOnly = values[4] as Boolean,
            isBusy = values[5] as Boolean,
            statusMessage = values[6] as String?,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BackupUiState(),
    )

    fun setFrequency(frequency: String) {
        viewModelScope.launch { preferences.setBackupFrequency(frequency) }
    }

    fun setWifiOnly(wifiOnly: Boolean) {
        viewModelScope.launch { preferences.setBackupWifiOnly(wifiOnly) }
    }

    fun exportToUri(uri: Uri, passphrase: String) {
        viewModelScope.launch {
            isBusy.value = true
            statusMessage.value = null
            val res = vaultBackupRepository.exportEncryptedVault(uri, passphrase)
            isBusy.value = false
            statusMessage.value = res.fold(
                onSuccess = { bytes -> "Encrypted .skvault saved (${bytes / 1024} KB)" },
                onFailure = { err -> err.message ?: "Backup export failed" },
            )
        }
    }

    fun createShareFile(passphrase: String, onReady: (File) -> Unit) {
        viewModelScope.launch {
            isBusy.value = true
            statusMessage.value = null
            val res = vaultBackupRepository.createShareableVaultFile(passphrase)
            isBusy.value = false
            res.onSuccess { file ->
                statusMessage.value = "Encrypted .skvault ready to upload to Google Drive"
                onReady(file)
            }.onFailure { err ->
                statusMessage.value = err.message ?: "Failed to create .skvault"
            }
        }
    }

    fun restoreFromUri(uri: Uri, passphrase: String) {
        viewModelScope.launch {
            isBusy.value = true
            statusMessage.value = null
            val res = vaultBackupRepository.restoreFromEncryptedVault(uri, passphrase)
            isBusy.value = false
            statusMessage.value = res.fold(
                onSuccess = { s ->
                    "Restored ${s.restoredCount} SMS (${s.skippedDuplicatesCount} duplicates skipped, ${s.failedCount} failed)"
                },
                onFailure = { "Decryption failed — verify passphrase and .skvault file" },
            )
        }
    }
}
