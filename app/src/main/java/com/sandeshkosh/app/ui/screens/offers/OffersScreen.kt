package com.sandeshkosh.app.ui.screens.offers

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBag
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sandeshkosh.app.R
import com.sandeshkosh.app.data.local.entity.OfferEntity
import com.sandeshkosh.app.ui.components.glass.AccentGradientPillButton
import com.sandeshkosh.app.ui.components.glass.AmbientGlassScaffold
import com.sandeshkosh.app.ui.components.glass.GlassCard
import com.sandeshkosh.app.ui.components.matte.MattePill
import com.sandeshkosh.app.ui.theme.LocalMattePalette
import com.sandeshkosh.app.ui.theme.SandeshCorner
import com.sandeshkosh.app.ui.theme.SandeshMonoType
import com.sandeshkosh.app.ui.theme.SandeshSpacing
import com.sandeshkosh.app.ui.util.MessageDateTimeFormatter
import java.util.Locale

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
    var isSearchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val displayedOffers = remember(uiState.offers, searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) uiState.offers
        else uiState.offers.filter {
            it.brand.contains(q, ignoreCase = true) ||
                it.headline.contains(q, ignoreCase = true) ||
                it.couponCode.orEmpty().contains(q, ignoreCase = true) ||
                it.category.contains(q, ignoreCase = true)
        }
    }

    val featuredOffer = displayedOffers.firstOrNull()
    val moreOffers = if (displayedOffers.size > 1) displayedOffers.drop(1) else emptyList()

    fun copyCoupon(code: String) {
        val cb = context.getSystemService(ClipboardManager::class.java)
        cb?.setPrimaryClip(ClipData.newPlainText("Coupon Code", code))
        Toast.makeText(
            context,
            context.getString(R.string.offers_copy_code, code),
            Toast.LENGTH_SHORT,
        ).show()
    }

    AmbientGlassScaffold {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(
                start = SandeshSpacing.lg,
                end = SandeshSpacing.lg,
                top = SandeshSpacing.md,
                bottom = 128.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(SandeshSpacing.lg),
        ) {
            // 1. Clean Header (matches Finance tab)
            item(key = "offers_header") {
                Column(verticalArrangement = Arrangement.spacedBy(SandeshSpacing.sm)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.offers_title),
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = palette.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.offers_subtitle_active, displayedOffers.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.onSurfaceMuted,
                            )
                        }

                        IconButton(
                            onClick = {
                                if (isSearchExpanded) {
                                    searchQuery = ""
                                    isSearchExpanded = false
                                } else {
                                    isSearchExpanded = true
                                }
                            },
                        ) {
                            Icon(
                                imageVector = if (isSearchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = stringResource(R.string.action_search),
                                tint = if (isSearchExpanded) palette.primary else palette.onSurface,
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = isSearchExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(SandeshCorner.fullPill))
                                .background(palette.glassSurface)
                                .border(1.dp, palette.glassBorderStart, RoundedCornerShape(SandeshCorner.fullPill))
                                .padding(horizontal = SandeshSpacing.md, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(SandeshSpacing.sm),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = palette.onSurfaceMuted,
                                modifier = Modifier.size(18.dp),
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.onSurface),
                                    cursorBrush = SolidColor(palette.primary),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    decorationBox = { inner ->
                                        if (searchQuery.isEmpty()) {
                                            Text(
                                                text = stringResource(R.string.offers_search_hint),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = palette.onSurfaceMuted,
                                                maxLines = 1,
                                            )
                                        }
                                        inner()
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // 2. Warm Frosted Category Filter Pills
            item(key = "offers_category_pills") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(SandeshSpacing.sm),
                ) {
                    OfferCategoryTab.entries.forEach { tab ->
                        val label = when (tab) {
                            OfferCategoryTab.ALL -> stringResource(R.string.offers_cat_all)
                            OfferCategoryTab.BANKING -> stringResource(R.string.offers_cat_banking)
                            OfferCategoryTab.FOOD -> stringResource(R.string.offers_cat_food)
                            OfferCategoryTab.TRAVEL -> stringResource(R.string.offers_cat_travel)
                            OfferCategoryTab.SHOPPING -> stringResource(R.string.offers_cat_shopping)
                        }
                        MattePill(
                            text = label,
                            selected = uiState.selectedCategory == tab,
                            showSelectedDot = true,
                            onClick = { onSelectCategory(tab) },
                        )
                    }
                }
            }

            if (featuredOffer == null) {
                item(key = "offers_empty") {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = SandeshCorner.card,
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(SandeshSpacing.md),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.iconBadgeBg),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalOffer,
                                    contentDescription = null,
                                    tint = palette.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(SandeshSpacing.xs)) {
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
                // 3. Featured Hero Offer GlassCard
                item(key = "featured_offer_${featuredOffer.id}") {
                    FeaturedOfferHeroGlassCard(
                        offer = featuredOffer,
                        onCopyCode = ::copyCoupon,
                        onViewSms = { onOpenThread(featuredOffer.threadId) },
                    )
                }

                // 4. Grouped "MORE ACTIVE OFFERS" GlassCard
                if (moreOffers.isNotEmpty()) {
                    item(key = "more_active_offers_section") {
                        Column(verticalArrangement = Arrangement.spacedBy(SandeshSpacing.sm)) {
                            Text(
                                text = stringResource(R.string.offers_more_active),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp,
                                ),
                                color = palette.onSurfaceMuted,
                                modifier = Modifier.padding(horizontal = SandeshSpacing.xs),
                            )

                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = SandeshCorner.card,
                                contentPadding = 0.dp,
                                elevation = 8.dp,
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    moreOffers.forEachIndexed { idx, offer ->
                                        OfferGlassListRow(
                                            offer = offer,
                                            onCopyCode = ::copyCoupon,
                                            onViewSms = { onOpenThread(offer.threadId) },
                                        )
                                        if (idx < moreOffers.lastIndex) {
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
    }
}

@Composable
private fun FeaturedOfferHeroGlassCard(
    offer: OfferEntity,
    onCopyCode: (String) -> Unit,
    onViewSms: () -> Unit,
) {
    val palette = LocalMattePalette.current
    val dateLabel = MessageDateTimeFormatter.formatShortDate(offer.timestamp)
    val dashColor = palette.onSurfaceMuted.copy(alpha = 0.45f)

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = SandeshCorner.hero,
        contentPadding = SandeshSpacing.xl,
        elevation = 14.dp,
        onClick = onViewSms,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(SandeshSpacing.md)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = "${stringResource(R.string.offers_featured_tag)} • ${offer.brand.uppercase(Locale.ENGLISH)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp,
                    ),
                    color = palette.onSurfaceMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = offer.headline,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 27.sp,
                    ),
                    color = palette.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${offer.category.lowercase(Locale.ENGLISH).replaceFirstChar { it.titlecase(Locale.ENGLISH) }} • $dateLabel",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = palette.onSurfaceMuted,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val code = offer.couponCode?.takeIf { it.isNotBlank() }
                if (code != null) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(palette.glassInnerPillBg)
                            .drawBehind {
                                drawRoundRect(
                                    color = dashColor,
                                    cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                                    style = Stroke(
                                        width = 1.2.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
                                    ),
                                )
                            }
                            .clickable { onCopyCode(code) }
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = code,
                            style = SandeshMonoType.medium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                            ),
                            color = palette.onSurface,
                            maxLines = 1,
                        )
                    }

                    AccentGradientPillButton(
                        text = stringResource(R.string.offers_copy_code_btn),
                        leadingIcon = Icons.Rounded.ContentCopy,
                        onClick = { onCopyCode(code) },
                    )
                } else {
                    Text(
                        text = offer.brand,
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.onSurfaceMuted,
                    )
                    AccentGradientPillButton(
                        text = stringResource(R.string.finance_view_in_thread),
                        leadingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                        onClick = onViewSms,
                    )
                }
            }
        }
    }
}

@Composable
private fun OfferGlassListRow(
    offer: OfferEntity,
    onCopyCode: (String) -> Unit,
    onViewSms: () -> Unit,
) {
    val palette = LocalMattePalette.current
    val dateLabel = MessageDateTimeFormatter.formatShortDate(offer.timestamp)
    val code = offer.couponCode?.takeIf { it.isNotBlank() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onViewSms)
            .padding(horizontal = SandeshSpacing.lg, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SandeshSpacing.md),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.iconBadgeBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = categoryIconFor(offer.category),
                contentDescription = null,
                tint = palette.onSurfaceMuted,
                modifier = Modifier.size(18.dp),
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = offer.brand,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = offer.headline,
                style = MaterialTheme.typography.bodySmall,
                color = palette.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (code != null) "$code • $dateLabel" else dateLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = palette.onSurfaceMuted,
                maxLines = 1,
            )
        }

        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(palette.glassInnerPillBg)
                .border(1.dp, palette.glassBorderStart, CircleShape)
                .clickable {
                    if (code != null) onCopyCode(code) else onViewSms()
                }
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = if (code != null) Icons.Rounded.ContentCopy else Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = palette.onSurface,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = if (code != null) {
                    stringResource(R.string.offers_copy_short)
                } else {
                    stringResource(R.string.offers_view_short)
                },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.onSurface,
                maxLines = 1,
            )
        }
    }
}

private fun categoryIconFor(category: String): ImageVector = when (category.uppercase(Locale.ENGLISH)) {
    "BANKING", "BANK", "CARD" -> Icons.Rounded.AccountBalance
    "FOOD", "DINING" -> Icons.Rounded.Restaurant
    "TRAVEL", "FLIGHT" -> Icons.Rounded.Flight
    "SHOPPING" -> Icons.Rounded.ShoppingBag
    else -> Icons.Rounded.LocalOffer
}
