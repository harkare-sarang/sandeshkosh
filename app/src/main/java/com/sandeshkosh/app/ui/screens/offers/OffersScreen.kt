package com.sandeshkosh.app.ui.screens.offers

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sandeshkosh.app.R
import com.sandeshkosh.app.data.local.entity.OfferEntity
import com.sandeshkosh.app.ui.components.matte.MatteCard
import com.sandeshkosh.app.ui.components.matte.MattePill
import com.sandeshkosh.app.ui.components.matte.MatteScreenContainer
import com.sandeshkosh.app.ui.theme.LocalMattePalette
import com.sandeshkosh.app.ui.theme.SandeshMonoType

@Composable
fun OffersScreen(
    onOpenThread: (threadId: Long) -> Unit,
    viewModel: OffersViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    OffersScreenContent(
        uiState = uiState,
        onSelectCategory = viewModel::selectCategory,
        onOpenThread = onOpenThread,
    )
}

@Composable
internal fun OffersScreenContent(
    uiState: OffersUiState,
    onSelectCategory: (OfferCategoryTab) -> Unit,
    onOpenThread: (threadId: Long) -> Unit,
) {
    val palette = LocalMattePalette.current
    val context = LocalContext.current

    MatteScreenContainer {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.offers_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = palette.onSurface,
                )
            }

            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OfferCategoryTab.entries.forEach { tab ->
                        val label = when (tab) {
                            OfferCategoryTab.ALL -> stringResource(R.string.offers_cat_all)
                            OfferCategoryTab.FOOD -> stringResource(R.string.offers_cat_food)
                            OfferCategoryTab.SHOPPING -> stringResource(R.string.offers_cat_shopping)
                            OfferCategoryTab.TRAVEL -> stringResource(R.string.offers_cat_travel)
                            OfferCategoryTab.BANKING -> stringResource(R.string.offers_cat_banking)
                        }
                        MattePill(
                            text = label,
                            selected = uiState.selectedCategory == tab,
                            onClick = { onSelectCategory(tab) },
                        )
                    }
                }
            }

            if (uiState.offers.isEmpty()) {
                item {
                    MatteCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalOffer,
                                contentDescription = null,
                                tint = palette.primary,
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = stringResource(R.string.offers_empty_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.offers_empty_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.onSurfaceMuted,
                                )
                            }
                        }
                    }
                }
            } else {
                items(
                    items = uiState.offers,
                    key = { it.id },
                ) { offer ->
                    val copyCodeText = stringResource(R.string.offers_copy_code, offer.couponCode.orEmpty())
                    OfferCard(
                        offer = offer,
                        onCopyCode = { code ->
                            val cb = context.getSystemService(ClipboardManager::class.java)
                            cb?.setPrimaryClip(ClipData.newPlainText("Coupon Code", code))
                            Toast.makeText(
                                context,
                                copyCodeText,
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                        onViewSms = { onOpenThread(offer.threadId) },
                    )
                }
            }

            item {
                Text(
                    text = stringResource(R.string.offline_privacy_footer),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onSurfaceMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun OfferCard(
    offer: OfferEntity,
    onCopyCode: (String) -> Unit,
    onViewSms: () -> Unit,
) {
    val palette = LocalMattePalette.current
    MatteCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = offer.brand,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.primary,
                )
                Text(
                    text = offer.category,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.onSurfaceMuted,
                )
            }

            Text(
                text = offer.headline,
                style = MaterialTheme.typography.titleMedium,
                color = palette.onSurface,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!offer.couponCode.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.accentContainer)
                            .border(1.dp, palette.primary.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .clickable { onCopyCode(offer.couponCode) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = offer.couponCode,
                            style = SandeshMonoType.medium,
                            color = palette.primary,
                        )
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(R.string.offers_copy_code, offer.couponCode),
                            tint = palette.primary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                } else {
                    Text(
                        text = offer.category,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.onSurfaceMuted,
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onViewSms)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.finance_view_in_thread),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.primary,
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}
