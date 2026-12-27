package com.sandeshkosh.app.ui.screens.ai

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sandeshkosh.app.data.ai.ModelImportProgress
import com.sandeshkosh.app.data.ai.OfflineFinanceAgent
import com.sandeshkosh.app.data.ai.OfflineModelManager
import com.sandeshkosh.app.domain.model.HardwareBackend
import com.sandeshkosh.app.domain.model.OfflineModelStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OfflineModelManagerUiState(
    val models: List<OfflineModelStatus> = emptyList(),
    val activeEngineName: String? = null,
    val activeSizeLabel: String = "0 MB",
    val hardwareBackend: HardwareBackend = HardwareBackend.AUTO_GPU_TO_CPU,
    val importProgress: ModelImportProgress? = null,
    val statusMessage: String? = null,
)

@HiltViewModel
class OfflineModelManagerViewModel @Inject constructor(
    private val modelManager: OfflineModelManager,
    private val agent: OfflineFinanceAgent,
) : ViewModel() {

    private val statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<OfflineModelManagerUiState> = combine(
        modelManager.observeModels(),
        modelManager.hardwareBackend,
        modelManager.importProgress,
        statusMessage,
    ) { models, backend, progress, status ->
        val active = models.firstOrNull { it.isActive }
        OfflineModelManagerUiState(
            models = models,
            activeEngineName = active?.spec?.displayName,
            activeSizeLabel = active?.spec?.sizeLabel ?: "0 MB",
            hardwareBackend = backend,
            importProgress = progress,
            statusMessage = status,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = OfflineModelManagerUiState(),
    )

    fun setHardwareBackend(backend: HardwareBackend) {
        viewModelScope.launch {
            agent.releaseEngine()
            modelManager.setHardwareBackend(backend)
        }
    }

    fun activateFastMode() {
        viewModelScope.launch {
            agent.releaseEngine()
            modelManager.activateFastMode()
        }
    }

    fun activateModel(modelId: String) {
        viewModelScope.launch {
            agent.releaseEngine()
            modelManager.activateModel(modelId)
        }
    }

    fun deleteModel(modelId: String) {
        viewModelScope.launch {
            agent.releaseEngine()
            modelManager.deleteModel(modelId)
        }
    }

    fun importModel(uri: Uri, expectedModelId: String? = null) {
        viewModelScope.launch {
            val res = modelManager.importModelFromUri(uri, expectedModelId)
            statusMessage.value = res.fold(
                onSuccess = { "${it.displayName} imported & activated" },
                onFailure = { it.message ?: "Import failed" },
            )
        }
    }

    fun clearStatus() {
        statusMessage.value = null
    }
}
