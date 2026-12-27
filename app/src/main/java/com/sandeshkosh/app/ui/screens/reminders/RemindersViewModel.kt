package com.sandeshkosh.app.ui.screens.reminders

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sandeshkosh.app.data.local.entity.ReminderEntity
import com.sandeshkosh.app.data.preferences.UserPreferencesDataStore
import com.sandeshkosh.app.data.repository.TelephonySmsRepository
import com.sandeshkosh.app.data.worker.ReindexRemindersWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ReminderTab(val label: String) {
    UPCOMING("Upcoming"),
    PAST("Past"),
}

data class RemindersUiState(
    val selectedTab: ReminderTab = ReminderTab.UPCOMING,
    val reminders: List<ReminderEntity> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RemindersViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val smsRepository: TelephonySmsRepository,
    private val preferences: UserPreferencesDataStore,
) : ViewModel() {

    private val selectedTab = MutableStateFlow(ReminderTab.UPCOMING)

    init {
        viewModelScope.launch {
            if (preferences.reminderEngineVersion.first() < TelephonySmsRepository.CURRENT_REMINDER_ENGINE_VERSION) {
                ReindexRemindersWorker.enqueue(context, replace = false)
            }
        }
    }

    private val remindersFlow = selectedTab.flatMapLatest { tab ->
        when (tab) {
            ReminderTab.UPCOMING -> smsRepository.observeUpcomingReminders()
            ReminderTab.PAST -> smsRepository.observePastReminders()
        }
    }

    val uiState: StateFlow<RemindersUiState> = combine(selectedTab, remindersFlow) { tab, list ->
        RemindersUiState(selectedTab = tab, reminders = list)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RemindersUiState(),
    )

    fun selectTab(tab: ReminderTab) {
        selectedTab.value = tab
    }

    fun setCompleted(id: Long, completed: Boolean) {
        viewModelScope.launch {
            smsRepository.setReminderCompleted(id, completed)
        }
    }

    fun addCustomReminder(title: String, note: String, dueDate: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            smsRepository.addCustomReminder(
                title = title,
                subtitle = note.ifBlank { "Personal reminder" },
                dueDateText = dueDate.ifBlank { "Upcoming" },
                dueTimestamp = System.currentTimeMillis(),
            )
        }
    }
}
