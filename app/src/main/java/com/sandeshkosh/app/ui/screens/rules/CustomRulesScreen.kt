package com.sandeshkosh.app.ui.screens.rules

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.sandeshkosh.app.R
import com.sandeshkosh.app.data.local.entity.CustomRuleEntity
import com.sandeshkosh.app.data.repository.TelephonySmsRepository
import com.sandeshkosh.app.domain.model.SmsCategory
import com.sandeshkosh.app.ui.components.glass.AccentGradientPillButton
import com.sandeshkosh.app.ui.components.glass.AmbientGlassScaffold
import com.sandeshkosh.app.ui.components.glass.GlassCard
import com.sandeshkosh.app.ui.components.glass.GlassDetailTopBar
import com.sandeshkosh.app.ui.components.glass.GlassGroupedListCard
import com.sandeshkosh.app.ui.components.glass.GlassInputField
import com.sandeshkosh.app.ui.components.matte.MattePill
import com.sandeshkosh.app.ui.components.matte.SandeshKoshSwitch
import com.sandeshkosh.app.ui.theme.LocalMattePalette
import com.sandeshkosh.app.ui.theme.SandeshSpacing
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CustomRulesViewModel @Inject constructor(
    private val smsRepository: TelephonySmsRepository,
) : ViewModel() {

    val rules: StateFlow<List<CustomRuleEntity>> =
        smsRepository.observeCustomRules()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList(),
            )

    fun addRule(keyword: String, category: SmsCategory, createBillReminder: Boolean) {
        if (keyword.isBlank()) return
        viewModelScope.launch {
            smsRepository.addCustomRule(keyword, category, createBillReminder)
        }
    }

    fun toggleRule(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            smsRepository.toggleCustomRule(id, enabled)
        }
    }

    fun deleteRule(id: Long) {
        viewModelScope.launch {
            smsRepository.deleteCustomRule(id)
        }
    }
}

@Composable
fun CustomRulesScreen(
    onBackClick: () -> Unit,
    viewModel: CustomRulesViewModel = hiltViewModel(),
) {
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    val palette = LocalMattePalette.current

    var keywordInput by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(SmsCategory.TRANSACTIONS) }
    var createBillReminder by remember { mutableStateOf(false) }

    AmbientGlassScaffold {
        Column(modifier = Modifier.fillMaxSize()) {
            GlassDetailTopBar(
                title = stringResource(R.string.rules_title),
                subtitle = stringResource(R.string.rules_subtitle),
                onBackClick = onBackClick,
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(SandeshSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(SandeshSpacing.md),
            ) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = stringResource(R.string.rules_create_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.onSurface,
                            )

                            GlassInputField(
                                value = keywordInput,
                                onValueChange = { keywordInput = it },
                                placeholder = stringResource(R.string.rules_keyword_hint),
                            )

                            Text(
                                text = stringResource(R.string.rules_route_to),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.onSurfaceMuted,
                            )

                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SmsCategory.entries.forEach { category ->
                                    MattePill(
                                        text = category.label,
                                        selected = selectedCategory == category,
                                        showSelectedDot = true,
                                        onClick = { selectedCategory = category },
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.rules_create_bill_toggle),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.onSurface,
                                    )
                                    Text(
                                        text = stringResource(R.string.rules_create_bill_sub),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.onSurfaceMuted,
                                    )
                                }
                                SandeshKoshSwitch(
                                    checked = createBillReminder,
                                    onCheckedChange = { createBillReminder = it },
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                AccentGradientPillButton(
                                    text = stringResource(R.string.rules_add_btn),
                                    onClick = {
                                        if (keywordInput.isNotBlank()) {
                                            viewModel.addRule(
                                                keyword = keywordInput,
                                                category = selectedCategory,
                                                createBillReminder = createBillReminder,
                                            )
                                            keywordInput = ""
                                            createBillReminder = false
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                if (rules.isEmpty()) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = stringResource(R.string.rules_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.onSurfaceMuted,
                            )
                        }
                    }
                } else {
                    item {
                        GlassGroupedListCard {
                            rules.forEachIndexed { idx, rule ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = SandeshSpacing.lg, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = "\"${rule.keyword}\" → ${rule.targetCategory.label}",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = palette.onSurface,
                                        )
                                        Text(
                                            text = if (rule.createBillReminder) {
                                                stringResource(R.string.rules_create_bill_toggle)
                                            } else {
                                                stringResource(R.string.rules_subtitle)
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.onSurfaceMuted,
                                        )
                                    }
                                    SandeshKoshSwitch(
                                        checked = rule.isEnabled,
                                        onCheckedChange = { enabled -> viewModel.toggleRule(rule.id, enabled) },
                                    )
                                    IconButton(onClick = { viewModel.deleteRule(rule.id) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = stringResource(R.string.action_delete),
                                            tint = palette.danger,
                                        )
                                    }
                                }
                                if (idx < rules.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = SandeshSpacing.lg),
                                        thickness = 0.5.dp,
                                        color = palette.glassHairline,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
