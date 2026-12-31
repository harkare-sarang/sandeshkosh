package com.sandeshkosh.app.ui.screens.search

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sandeshkosh.app.R
import com.sandeshkosh.app.domain.model.SearchFilterChip
import com.sandeshkosh.app.domain.model.SearchMessageResult
import com.sandeshkosh.app.domain.model.SmsCategory
import com.sandeshkosh.app.domain.model.SmsThread
import com.sandeshkosh.app.ui.components.glass.AmbientGlassScaffold
import com.sandeshkosh.app.ui.components.glass.GlassSectionHeader
import com.sandeshkosh.app.ui.components.matte.MatteCard
import com.sandeshkosh.app.ui.components.matte.MattePill
import com.sandeshkosh.app.ui.components.matte.SimBadgePill
import com.sandeshkosh.app.ui.theme.LocalMattePalette
import com.sandeshkosh.app.ui.theme.SandeshMonoType
import com.sandeshkosh.app.ui.util.MessageDateTimeFormatter

@Composable
fun GlobalSearchScreen(
    onBackClick: () -> Unit,
    onResultClick: (threadId: Long, address: String) -> Unit,
    viewModel: GlobalSearchViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalMattePalette.current
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    AmbientGlassScaffold {
        Column(modifier = Modifier.fillMaxSize()) {
            // Frosted Glass Search Pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .shadow(
                        elevation = if (!palette.isAmoled) 8.dp else 0.dp,
                        shape = CircleShape,
                        ambientColor = palette.glassShadowColor,
                        spotColor = palette.glassShadowColor,
                    )
                    .clip(CircleShape)
                    .background(palette.glassSurface)
                    .border(
                        width = 1.dp,
                        brush = Brush.horizontalGradient(
                            listOf(palette.glassBorderStart, palette.glassBorderEnd)
                        ),
                        shape = CircleShape,
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = palette.onSurface,
                    )
                }

                BasicTextField(
                    value = uiState.query,
                    onValueChange = viewModel::updateQuery,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.onSurface),
                    cursorBrush = SolidColor(palette.primary),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester),
                    decorationBox = { inner ->
                        if (uiState.query.isEmpty()) {
                            Text(
                                text = stringResource(R.string.search_title_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onSurfaceMuted,
                            )
                        }
                        inner()
                    },
                )

                if (uiState.query.isNotEmpty()) {
                    IconButton(onClick = { viewModel.updateQuery("") }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = palette.onSurfaceMuted,
                        )
                    }
                }
            }

            // Orange-Accent Filter Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SearchFilterChip.entries.forEach { chip ->
                    val label = when (chip) {
                        SearchFilterChip.ALL -> stringResource(R.string.search_filter_all)
                        SearchFilterChip.HAS_OTP -> stringResource(R.string.search_filter_has_otp)
                        SearchFilterChip.TRANSACTIONS -> stringResource(R.string.search_filter_transactions)
                        SearchFilterChip.STARRED -> stringResource(R.string.search_filter_starred)
                        SearchFilterChip.SIM_1 -> stringResource(R.string.search_filter_sim1)
                        SearchFilterChip.SIM_2 -> stringResource(R.string.search_filter_sim2)
                    }
                    MattePill(
                        text = label,
                        selected = uiState.selectedFilter == chip,
                        showSelectedDot = true,
                        onClick = { viewModel.selectFilter(chip) },
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (uiState.matchingSenders.isNotEmpty()) {
                    item {
                        GlassSectionHeader(title = stringResource(R.string.search_matching_threads))
                    }
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            uiState.matchingSenders.forEach { senderThread ->
                                MatchingSenderChip(
                                    thread = senderThread,
                                    onClick = { onResultClick(senderThread.threadId, senderThread.address) },
                                )
                            }
                        }
                    }
                }

                item {
                    GlassSectionHeader(
                        title = stringResource(R.string.search_messages_heading, uiState.results.size),
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }

                if (uiState.results.isEmpty()) {
                    item {
                        MatteCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = stringResource(R.string.search_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onSurfaceMuted,
                            )
                        }
                    }
                } else {
                    items(
                        items = uiState.results,
                        key = { it.messageId },
                    ) { result ->
                        SearchResultCard(
                            result = result,
                            query = uiState.query,
                            onClick = { onResultClick(result.threadId, result.address) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchingSenderChip(
    thread: SmsThread,
    onClick: () -> Unit,
) {
    val palette = LocalMattePalette.current
    val icon = when (thread.category) {
        SmsCategory.PERSONAL -> Icons.Rounded.Person
        SmsCategory.TRANSACTIONS -> Icons.Rounded.AccountBalance
        SmsCategory.PROMOTIONS -> Icons.Rounded.LocalOffer
    }
    MattePill(
        text = thread.displayName,
        selected = false,
        onClick = onClick,
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(15.dp),
            )
        },
    )
}

@Composable
private fun SearchResultCard(
    result: SearchMessageResult,
    query: String,
    onClick: () -> Unit,
) {
    val palette = LocalMattePalette.current
    val highlightedBody = remember(result.body, query, palette.primary, palette.accentContainer, palette.onSurfaceMuted) {
        buildHighlightedText(
            text = result.body,
            query = query.trim(),
            highlightColor = palette.primary,
            highlightBg = palette.accentContainer,
            baseColor = palette.onSurfaceMuted,
        )
    }

    MatteCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = 14.dp,
        onClick = onClick,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = result.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(palette.surfaceElevated)
                            .border(1.dp, palette.border, CircleShape)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = result.category.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.onSurfaceMuted,
                        )
                    }
                }

                Text(
                    text = MessageDateTimeFormatter.formatCompactTimestamp(result.timestamp),
                    style = SandeshMonoType.small,
                    color = palette.onSurfaceMuted,
                )
            }

            Text(
                text = highlightedBody,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SimBadgePill(simSlot = result.simSlot)
                Text(
                    text = result.address,
                    style = SandeshMonoType.small,
                    color = palette.onSurfaceMuted,
                )
            }
        }
    }
}

private fun buildHighlightedText(
    text: String,
    query: String,
    highlightColor: Color,
    highlightBg: Color,
    baseColor: Color,
) = buildAnnotatedString {
    if (query.isBlank()) {
        withStyle(SpanStyle(color = baseColor)) { append(text) }
        return@buildAnnotatedString
    }
    var index = 0
    val lowerText = text.lowercase()
    val lowerQuery = query.lowercase()
    while (index < text.length) {
        val matchIndex = lowerText.indexOf(lowerQuery, startIndex = index)
        if (matchIndex < 0) {
            withStyle(SpanStyle(color = baseColor)) {
                append(text.substring(index))
            }
            break
        }
        if (matchIndex > index) {
            withStyle(SpanStyle(color = baseColor)) {
                append(text.substring(index, matchIndex))
            }
        }
        withStyle(
            SpanStyle(
                color = highlightColor,
                background = highlightBg,
                fontWeight = FontWeight.SemiBold,
            )
        ) {
            append(text.substring(matchIndex, matchIndex + query.length))
        }
        index = matchIndex + query.length
    }
}
