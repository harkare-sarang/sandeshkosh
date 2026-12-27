package com.sandeshkosh.app.ui.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sandeshkosh.app.data.repository.TelephonySmsRepository
import com.sandeshkosh.app.domain.model.SearchFilterChip
import com.sandeshkosh.app.domain.model.SearchMessageResult
import com.sandeshkosh.app.domain.model.SmsThread
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class GlobalSearchUiState(
    val query: String = "",
    val selectedFilter: SearchFilterChip = SearchFilterChip.ALL,
    val matchingSenders: List<SmsThread> = emptyList(),
    val results: List<SearchMessageResult> = emptyList(),
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class GlobalSearchViewModel @Inject constructor(
    private val smsRepository: TelephonySmsRepository,
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val filterFlow = MutableStateFlow(SearchFilterChip.ALL)
    private val debouncedQuery = queryFlow.debounce(150)

    private val matchingSendersFlow = debouncedQuery.flatMapLatest { q ->
        smsRepository.searchMatchingSenders(q)
    }

    private val resultsFlow = combine(debouncedQuery, filterFlow) { q, filter ->
        q to filter
    }.flatMapLatest { (q, filter) ->
        smsRepository.searchMessages(q, filter)
    }

    val uiState: StateFlow<GlobalSearchUiState> = combine(
        queryFlow,
        filterFlow,
        matchingSendersFlow,
        resultsFlow,
    ) { q, filter, senders, results ->
        GlobalSearchUiState(
            query = q,
            selectedFilter = filter,
            matchingSenders = senders,
            results = results,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = GlobalSearchUiState(),
    )

    fun updateQuery(newQuery: String) {
        queryFlow.value = newQuery
    }

    fun selectFilter(filter: SearchFilterChip) {
        filterFlow.value = filter
    }
}
