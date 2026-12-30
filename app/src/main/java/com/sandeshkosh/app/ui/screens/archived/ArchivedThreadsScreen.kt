package com.sandeshkosh.app.ui.screens.archived

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.sandeshkosh.app.R
import com.sandeshkosh.app.data.repository.TelephonySmsRepository
import com.sandeshkosh.app.domain.model.SmsThread
import com.sandeshkosh.app.ui.components.glass.AmbientGlassScaffold
import com.sandeshkosh.app.ui.components.glass.GlassCard
import com.sandeshkosh.app.ui.components.glass.GlassDetailTopBar
import com.sandeshkosh.app.ui.components.glass.GlassGroupedListCard
import com.sandeshkosh.app.ui.components.glass.GlassIconBadge
import com.sandeshkosh.app.ui.components.matte.MattePill
import com.sandeshkosh.app.ui.theme.LocalMattePalette
import com.sandeshkosh.app.ui.theme.SandeshSpacing
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ArchivedThreadsViewModel @Inject constructor(
    private val smsRepository: TelephonySmsRepository,
) : ViewModel() {

    val archivedThreads: StateFlow<List<SmsThread>> =
        smsRepository.observeArchivedThreads()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList(),
            )

    fun unarchive(threadId: Long) {
        viewModelScope.launch {
            smsRepository.setThreadsArchived(listOf(threadId), archived = false)
        }
    }
}

@Composable
fun ArchivedThreadsScreen(
    onBackClick: () -> Unit,
    onThreadClick: (SmsThread) -> Unit,
    viewModel: ArchivedThreadsViewModel = hiltViewModel(),
) {
    val archived by viewModel.archivedThreads.collectAsStateWithLifecycle()
    val palette = LocalMattePalette.current

    AmbientGlassScaffold {
        Column(modifier = Modifier.fillMaxSize()) {
            GlassDetailTopBar(
                title = stringResource(R.string.archived_title),
                subtitle = stringResource(R.string.archived_count, archived.size),
                onBackClick = onBackClick,
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(SandeshSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(SandeshSpacing.md),
            ) {
                if (archived.isEmpty()) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = stringResource(R.string.archived_empty_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.archived_empty_sub),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.onSurfaceMuted,
                                )
                            }
                        }
                    }
                } else {
                    item {
                        GlassGroupedListCard {
                            archived.forEachIndexed { idx, thread ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onThreadClick(thread) }
                                        .padding(horizontal = SandeshSpacing.lg, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(SandeshSpacing.md),
                                ) {
                                    GlassIconBadge(icon = Icons.Rounded.Archive)
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = thread.displayName,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = palette.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = thread.snippet,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.onSurfaceMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    MattePill(
                                        text = stringResource(R.string.archived_unarchive),
                                        selected = true,
                                        onClick = { viewModel.unarchive(thread.threadId) },
                                    )
                                }
                                if (idx < archived.lastIndex) {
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
