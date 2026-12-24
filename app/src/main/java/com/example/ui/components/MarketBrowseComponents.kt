package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CountryCurrency
import com.example.data.model.MarketItem
import com.example.data.model.MarketPricingHelper
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.MistGray
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.WarningAmber
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.delay

/**
 * Jumia-inspired Flash Sales banner with a live ticking countdown timer.
 */
@Composable
fun JumiaFlashSalesBanner(
    dealCount: Int,
    onSeeAllDeals: () -> Unit,
    modifier: Modifier = Modifier
) {
    // End of the current 6-hour sales window so countdown always looks live and realistic
    val windowSeconds = 6L * 3600L
    var remainingSeconds by remember {
        val nowSec = System.currentTimeMillis() / 1000L
        mutableLongStateOf((windowSeconds - (nowSec % windowSeconds)).coerceAtLeast(1L))
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            remainingSeconds = if (remainingSeconds > 1L) remainingSeconds - 1L else windowSeconds
        }
    }

    val hours = remainingSeconds / 3600L
    val mins = (remainingSeconds % 3600L) / 60L
    val secs = remainingSeconds % 60L

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFFE53935),
                        Color(0xFFF4511E),
                        Color(0xFFFF8F00)
                    )
                )
            )
            .clickable(onClick = onSeeAllDeals)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("market_flash_sales_banner")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = Color.Yellow,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Flash Sales",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (dealCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White.copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = "$dealCount Live",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Ends in:",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.9f),
                        fontWeight = FontWeight.Medium
                    )
                    CountdownDigitPill(String.format(Locale.US, "%02d", hours))
                    Text(":", color = Color.White, fontWeight = FontWeight.Bold)
                    CountdownDigitPill(String.format(Locale.US, "%02d", mins))
                    Text(":", color = Color.White, fontWeight = FontWeight.Bold)
                    CountdownDigitPill(String.format(Locale.US, "%02d", secs))
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(
                    text = "See All",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
                    contentDescription = "See all flash deals",
                    tint = Color.White,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

@Composable
private fun CountdownDigitPill(value: String) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = Color.Black.copy(alpha = 0.42f)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

/**
 * Jumia-style horizontal Flash Deals carousel showing top discounted products with urgency bars.
 */
@Composable
fun JumiaFlashDealsCarousel(
    deals: List<MarketItem>,
    activeCountry: CountryCurrency,
    savedIds: Set<String>,
    onToggleSave: (String) -> Unit,
    onClickItem: (MarketItem) -> Unit
) {
    if (deals.isEmpty()) return
    val displayCurrency = activeCountry.currencyCode

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("market_flash_deals_carousel")
    ) {
        items(deals, key = { "deal_${it.id}" }) { item ->
            val displayPrice = MarketPricingHelper.displayUnitPrice(item, activeCountry)
            val oldPrice = if (item.originalPriceUgx > item.priceUgx) {
                MarketPricingHelper.displayOriginalPrice(item, activeCountry)
            } else 0.0
            val stockRatio = (item.stock.coerceIn(0, 10) / 10f).coerceIn(0.12f, 1f)
            val isSaved = item.id in savedIds

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianSurface,
                modifier = Modifier
                    .width(146.dp)
                    .border(1.dp, WarningAmber.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onClickItem(item) }
                    .testTag("market_deal_card_${item.id}")
            ) {
                Column(
                    modifier = Modifier.padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        MarketProductThumbnail(
                            item = item,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(102.dp)
                        )
                        if (item.discountPercent > 0) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFFE53935),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(4.dp)
                            ) {
                                Text(
                                    text = "-${item.discountPercent}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                                .clickable { onToggleSave(item.id) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isSaved) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = if (isSaved) "Remove from saved" else "Save item",
                                tint = if (isSaved) PulseCoral else Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.SemiBold
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = formatWalletAmount(displayPrice, displayCurrency),
                            style = MaterialTheme.typography.labelLarge,
                            color = WarningAmber,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (oldPrice > displayPrice) {
                            Text(
                                text = formatWalletAmount(oldPrice, displayCurrency),
                                style = MaterialTheme.typography.labelSmall,
                                color = MistGray,
                                textDecoration = TextDecoration.LineThrough,
                                maxLines = 1
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        LinearProgressIndicator(
                            progress = { stockRatio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(CircleShape),
                            color = if (item.stock <= 3) PulseCoral else WarningAmber,
                            trackColor = ObsidianElevated
                        )
                        Text(
                            text = if (item.stock <= 0) "Sold out" else "${item.stock} left",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (item.stock <= 3) PulseCoral else MistGray
                        )
                    }
                }
            }
        }
    }
}

/**
 * Jiji-style category icon strip with vibrant circular category badges.
 */
@Composable
fun JijiCategoryIconStrip(
    categories: List<String>,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("market_category_icon_strip")
    ) {
        items(categories, key = { "cat_icon_$it" }) { cat ->
            val isSelected = selectedCategory.equals(cat, ignoreCase = true)
            val (icon, tint) = categoryIconAndTint(cat)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .width(64.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectCategory(cat) }
                    .padding(vertical = 4.dp)
                    .testTag("market_cat_${cat.lowercase()}")
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) tint.copy(alpha = 0.28f) else ObsidianSurface
                        )
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) tint else ObsidianOutline,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = cat,
                        tint = if (isSelected) tint else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = cat,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) Color.White else MistGray,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

private fun categoryIconAndTint(category: String): Pair<ImageVector, Color> = when (category.lowercase()) {
    "all" -> Icons.Rounded.GridView to WarningAmber
    "phones" -> Icons.Rounded.Smartphone to NeonCyan
    "electronics" -> Icons.Rounded.Devices to ElectricViolet
    "fashion" -> Icons.Rounded.Checkroom to PulseCoral
    "home" -> Icons.Rounded.Home to SuccessMint
    "studio" -> Icons.Rounded.GraphicEq to NeonCyan
    "beauty" -> Icons.Rounded.AutoAwesome to WarningAmber
    "motors" -> Icons.Rounded.DirectionsCar to PulseCoral
    else -> Icons.Rounded.GridView to MistGray
}

/**
 * Jiji-style quick Location, Condition, and Saved Ads filter row.
 */
@Composable
fun JijiLocationAndConditionBar(
    locations: List<String>,
    selectedLocation: String,
    onSelectLocation: (String) -> Unit,
    conditions: List<String>,
    selectedCondition: String,
    onSelectCondition: (String) -> Unit,
    savedCount: Int,
    showSavedOnly: Boolean,
    onToggleSavedOnly: () -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        item(key = "filter_saved") {
            FilterChip(
                selected = showSavedOnly,
                onClick = onToggleSavedOnly,
                leadingIcon = {
                    Icon(
                        imageVector = if (showSavedOnly) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = null,
                        tint = if (showSavedOnly) PulseCoral else MistGray,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text(if (savedCount > 0) "Saved ($savedCount)" else "Saved") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = PulseCoral.copy(alpha = 0.22f),
                    selectedLabelColor = Color.White
                ),
                modifier = Modifier.testTag("market_filter_saved")
            )
        }

        if (locations.size > 1) {
            items(locations, key = { "loc_$it" }) { loc ->
                val isSelected = selectedLocation == loc
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectLocation(if (isSelected && loc != "All") "All" else loc) },
                    leadingIcon = if (loc != "All") {
                        {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = if (isSelected) SuccessMint else MistGray,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    } else null,
                    label = { Text(if (loc == "All") "All Locations" else loc, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SuccessMint.copy(alpha = 0.20f),
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.testTag("market_loc_${loc.lowercase().replace(" ", "_")}")
                )
            }
        }

        items(conditions, key = { "cond_$it" }) { cond ->
            val isSelected = selectedCondition == cond
            FilterChip(
                selected = isSelected,
                onClick = { onSelectCondition(if (isSelected) "All" else cond) },
                label = { Text(cond, maxLines = 1) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = NeonCyan.copy(alpha = 0.20f),
                    selectedLabelColor = Color.White
                ),
                modifier = Modifier.testTag("market_cond_${cond.lowercase().replace(" ", "_")}")
            )
        }
    }
}

/**
 * Jumia-style star rating + verified express badge row for anonymous product cards.
 */
@Composable
fun JumiaRatingAndExpressRow(
    item: MarketItem,
    modifier: Modifier = Modifier
) {
    // Deterministic realistic rating derived from item id so cards remain stable across recompositions
    val ratingTenths = remember(item.id) { 45 + (abs(item.id.hashCode()) % 5) }
    val ratingText = "${ratingTenths / 10}.${ratingTenths % 10}"
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = "Rating",
                tint = WarningAmber,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = if (item.soldCount > 0) "$ratingText (${item.soldCount})" else "$ratingText • New",
                style = MaterialTheme.typography.labelSmall,
                color = MistGray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Verified,
                contentDescription = "Verified Express",
                tint = SuccessMint,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = "EXPRESS",
                style = MaterialTheme.typography.labelSmall,
                color = SuccessMint,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}
