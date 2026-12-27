package com.sandeshkosh.app.ui.screens.offers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sandeshkosh.app.data.local.entity.OfferEntity
import com.sandeshkosh.app.data.repository.TelephonySmsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

enum class OfferCategoryTab(val label: String, val filterValue: String?) {
    ALL("All", null),
    FOOD("Food", "Food"),
    SHOPPING("Shopping", "Shopping"),
    TRAVEL("Travel", "Travel"),
    BANKING("Banking", "Banking"),
}

data class OffersUiState(
    val selectedCategory: OfferCategoryTab = OfferCategoryTab.ALL,
    val offers: List<OfferEntity> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class OffersViewModel @Inject constructor(
    private val smsRepository: TelephonySmsRepository,
) : ViewModel() {

    private val selectedCategory = MutableStateFlow(OfferCategoryTab.ALL)

    private val offersFlow = selectedCategory.flatMapLatest { tab ->
        smsRepository.observeOffers(tab.filterValue)
    }

    val uiState: StateFlow<OffersUiState> = combine(selectedCategory, offersFlow) { tab, list ->
        OffersUiState(selectedCategory = tab, offers = list)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = OffersUiState(),
    )

    fun selectCategory(tab: OfferCategoryTab) {
        selectedCategory.value = tab
    }
}
