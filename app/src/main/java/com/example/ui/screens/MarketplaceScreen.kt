package com.example.ui.screens

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auth.PhoneLoginHelper
import com.example.data.model.BankAccount
import com.example.data.model.CountryCurrency
import com.example.data.model.CountryCurrencyHelper
import com.example.data.model.ElijahMarketCatalog
import com.example.data.model.MarketItem
import com.example.data.model.MarketOrder
import com.example.data.model.MarketPricingHelper
import com.example.data.model.PersonAccount
import com.example.data.model.SellerProductFilter
import com.example.data.model.SellerProductSort
import com.example.data.model.SellerShopStats
import com.example.ui.components.ConfirmDeleteListingDialog
import com.example.ui.components.JijiCategoryIconStrip
import com.example.ui.components.JijiLocationAndConditionBar
import com.example.ui.components.JumiaFlashDealsCarousel
import com.example.ui.components.JumiaFlashSalesBanner
import com.example.ui.components.JumiaRatingAndExpressRow
import com.example.ui.components.MarketCountryPickerDialog
import com.example.ui.components.MarketOrderThumbnail
import com.example.ui.components.MarketProductThumbnail
import com.example.ui.components.PayFirstCheckoutDialog
import com.example.ui.components.SellMarketItemDialog
import com.example.ui.components.SellerRestockDialog
import com.example.ui.components.SignInToSellDialog
import com.example.ui.components.formatTxTimestamp
import com.example.ui.components.formatWalletAmount
import com.example.ui.theme.MistGray
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.WarningAmber

enum class MarketShopFilter(val label: String) {
    ALL("Featured"),
    FREE_DELIVERY("Free Delivery"),
    DEALS("Flash Deals"),
    PRICE_LOW("Price: Low → High"),
    PRICE_HIGH("Price: High → Low")
}

@Composable
fun MarketplaceScreen(
    items: List<MarketItem>,
    orders: List<MarketOrder>,
    currentUserId: String,
    isGuestMode: Boolean = false,
    bankAccount: BankAccount?,
    people: List<PersonAccount>,
    defaultUserName: String,
    defaultUserHandle: String,
    defaultUserPhone: String,
    isProcessing: Boolean,
    onRequireSignIn: () -> Unit = {},
    onCreateListing: (
        title: String,
        description: String,
        category: String,
        condition: String,
        location: String,
        priceUgx: Double,
        deliveryFeeUgx: Double,
        estimatedDays: String,
        stock: Int,
        emoji: String,
        sellerName: String,
        sellerHandle: String,
        sellerPhone: String,
        sellerWalletId: String,
        context: Context,
        imageUri: Uri?,
        imageUrl: String,
        originCountryIso: String,
        onDone: () -> Unit
    ) -> Unit,
    onEditListing: (
        item: MarketItem,
        title: String,
        description: String,
        category: String,
        condition: String,
        location: String,
        priceUgx: Double,
        deliveryFeeUgx: Double,
        estimatedDays: String,
        stock: Int,
        emoji: String,
        context: Context,
        newImageUri: Uri?,
        keepExistingBase64: Boolean,
        imageUrl: String,
        originCountryIso: String,
        onDone: () -> Unit
    ) -> Unit,
    onUpdateListingStockOrStatus: (MarketItem, Int, String) -> Unit,
    onDeleteListing: (MarketItem) -> Unit,
    onMessageSeller: (MarketItem) -> Unit = {},
    onPayFirstWithWallet: (
        item: MarketItem,
        quantity: Int,
        buyerName: String,
        buyerPhone: String,
        deliveryAddress: String,
        deliveryNote: String,
        walletDocId: String,
        viewerCountryIso: String,
        onDone: () -> Unit
    ) -> Unit,
    onPayFirstWithMobileMoney: (
        item: MarketItem,
        quantity: Int,
        buyerName: String,
        paymentPhone: String,
        deliveryAddress: String,
        deliveryNote: String,
        viewerCountryIso: String,
        onDone: () -> Unit
    ) -> Unit,
    onCompletePendingOrderWithWallet: (MarketOrder, String) -> Unit,
    onAdvanceDelivery: (MarketOrder, String) -> Unit
) {
    val context = LocalContext.current
    var selectedSubTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var selectedShopFilter by remember { mutableStateOf(MarketShopFilter.ALL) }
    var selectedLocation by remember { mutableStateOf("All") }
    var selectedCondition by remember { mutableStateOf("All") }
    var showSavedOnly by remember { mutableStateOf(false) }
    var savedItemIds by remember { mutableStateOf(setOf<String>()) }
    val toggleSaveItem: (String) -> Unit = { id ->
        savedItemIds = if (id in savedItemIds) savedItemIds - id else savedItemIds + id
    }
    var checkoutItem by remember { mutableStateOf<MarketItem?>(null) }
    var showSellDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<MarketItem?>(null) }
    var restockItem by remember { mutableStateOf<MarketItem?>(null) }
    var pendingDeleteItem by remember { mutableStateOf<MarketItem?>(null) }
    var sellerFilter by remember { mutableStateOf(SellerProductFilter.ALL) }
    var sellerSort by remember { mutableStateOf(SellerProductSort.NEWEST) }
    var sellerSearchQuery by remember { mutableStateOf("") }
    var showSignInPrompt by remember { mutableStateOf(false) }
    var showCountryPicker by remember { mutableStateOf(false) }

    val ownerWallets = remember(people) {
        people.filter { it.isOwner && !it.isTreasury }
    }
    val primaryWallet = remember(ownerWallets) {
        ownerWallets.sortedByDescending {
            CountryCurrencyHelper.convertAmount(it.balance, it.currency, "UGX")
        }.firstOrNull()
    }
    val detectedInitialCountry = remember(defaultUserPhone, primaryWallet?.currency, bankAccount?.currency) {
        MarketPricingHelper.resolveUserCountry(
            savedIsoCode = PhoneLoginHelper.getSavedCountryIso(context),
            phoneNumber = defaultUserPhone,
            walletCurrencyCode = primaryWallet?.currency ?: bankAccount?.currency,
            deviceCountry = CountryCurrencyHelper.detectDeviceCountry(context)
        )
    }
    var selectedCountryIso by remember(detectedInitialCountry.isoCode) {
        mutableStateOf(detectedInitialCountry.isoCode)
    }
    val activeCountry = remember(selectedCountryIso) {
        CountryCurrencyHelper.findByIso(selectedCountryIso) ?: CountryCurrencyHelper.defaultUganda
    }
    val displayCurrency = activeCountry.currencyCode
    val receivingWalletId = primaryWallet?.id ?: bankAccount?.accountId ?: currentUserId
    val handleOpenSell = {
        if (isGuestMode) {
            showSignInPrompt = true
        } else {
            showSellDialog = true
        }
    }

    val availableLocations = remember(items) {
        val locs = items.filter { it.status != "PAUSED" }
            .map { it.location.substringBefore("•").trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
        listOf("All") + locs
    }

    val flashDeals = remember(items) {
        items.filter { it.status != "PAUSED" && it.discountPercent > 0 }
            .sortedByDescending { it.discountPercent }
            .take(8)
    }

    val filteredItems = remember(
        items,
        searchQuery,
        selectedCategory,
        selectedShopFilter,
        selectedLocation,
        selectedCondition,
        showSavedOnly,
        savedItemIds,
        activeCountry.isoCode
    ) {
        val q = searchQuery.trim().lowercase()
        val matched = items.filter { item ->
            val catOk = selectedCategory == "All" || item.category.equals(selectedCategory, ignoreCase = true)
            val locOk = selectedLocation == "All" || item.location.contains(selectedLocation, ignoreCase = true)
            val condOk = selectedCondition == "All" || item.condition.equals(selectedCondition, ignoreCase = true)
            val savedOk = !showSavedOnly || item.id in savedItemIds
            val queryOk = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.description.lowercase().contains(q) ||
                item.location.lowercase().contains(q) ||
                item.category.lowercase().contains(q)
            val filterOk = when (selectedShopFilter) {
                MarketShopFilter.FREE_DELIVERY -> item.deliveryFeeUgx <= 0.0
                MarketShopFilter.DEALS -> item.discountPercent > 0
                else -> true
            }
            catOk && locOk && condOk && savedOk && queryOk && filterOk && item.status != "PAUSED"
        }
        when (selectedShopFilter) {
            MarketShopFilter.PRICE_LOW -> matched.sortedBy { MarketPricingHelper.displayUnitPrice(it, activeCountry) }
            MarketShopFilter.PRICE_HIGH -> matched.sortedByDescending { MarketPricingHelper.displayUnitPrice(it, activeCountry) }
            else -> matched
        }
    }

    val buyerOrders = remember(orders, currentUserId) {
        orders.filter { it.buyerUid == currentUserId }
    }
    val sellerOrders = remember(orders, currentUserId) {
        orders.filter { it.sellerUid == currentUserId }
    }
    val myListings = remember(items, currentUserId) {
        items.filter { it.sellerUid == currentUserId }
    }
    val sellerStats = remember(myListings, sellerOrders) {
        MarketPricingHelper.computeSellerShopStats(myListings, sellerOrders)
    }
    val filteredMyListings = remember(myListings, sellerFilter, sellerSearchQuery, sellerSort) {
        MarketPricingHelper.filterSellerListings(myListings, sellerFilter, sellerSearchQuery, sellerSort)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
    ) {
        // Jumia / Jiji Header + Sell CTA
        Surface(
            color = ObsidianBlack,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Storefront,
                                contentDescription = null,
                                tint = WarningAmber,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = stringResource(R.string.market_title),
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = stringResource(R.string.market_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = MistGray
                        )
                    }
                    Button(
                        onClick = handleOpenSell,
                        colors = ButtonDefaults.buttonColors(containerColor = WarningAmber),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("market_open_sell_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isGuestMode) "Sign In to Sell" else "Sell Item",
                            color = Color.Black,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Active Country & Fair Pricing Selector Strip
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .border(1.dp, ObsidianOutline, RoundedCornerShape(12.dp))
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showCountryPicker = true }
                        .testTag("market_country_selector")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = "Active country pricing",
                                tint = SuccessMint,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${activeCountry.flagEmoji} ${activeCountry.countryName} (${activeCountry.currencyCode})",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Fair Local Prices",
                                style = MaterialTheme.typography.labelSmall,
                                color = SuccessMint,
                                fontWeight = FontWeight.SemiBold
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Change country",
                                tint = MistGray,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                TabRow(
                    selectedTabIndex = selectedSubTab,
                    containerColor = ObsidianSurface,
                    contentColor = WarningAmber,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    Tab(
                        selected = selectedSubTab == 0,
                        onClick = { selectedSubTab = 0 },
                        text = { Text("Shop (${filteredItems.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("market_tab_shop")
                    )
                    Tab(
                        selected = selectedSubTab == 1,
                        onClick = { selectedSubTab = 1 },
                        text = { Text("Orders (${buyerOrders.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("market_tab_orders")
                    )
                    Tab(
                        selected = selectedSubTab == 2,
                        onClick = { selectedSubTab = 2 },
                        text = {
                            val badge = if (sellerStats.toShipOrders > 0) {
                                "${myListings.size}•${sellerStats.toShipOrders}"
                            } else {
                                "${myListings.size}"
                            }
                            Text("My Shop ($badge)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        modifier = Modifier.testTag("market_tab_selling")
                    )
                }
            }
        }

        when (selectedSubTab) {
            0 -> {
                val rows = remember(filteredItems) { filteredItems.chunked(2) }
                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("market_shop_list"),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "market_search_bar") {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search phones, fashion, cars, local deals...") },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = WarningAmber) },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(Icons.Rounded.Clear, contentDescription = "Clear search", tint = MistGray)
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("market_search_input")
                            )
                        }

                        if (flashDeals.isNotEmpty() && !showSavedOnly && searchQuery.isBlank()) {
                            item(key = "jumia_flash_banner") {
                                JumiaFlashSalesBanner(
                                    dealCount = flashDeals.size,
                                    onSeeAllDeals = {
                                        selectedCategory = "All"
                                        selectedShopFilter = MarketShopFilter.DEALS
                                    }
                                )
                            }
                            item(key = "jumia_flash_carousel") {
                                JumiaFlashDealsCarousel(
                                    deals = flashDeals,
                                    activeCountry = activeCountry,
                                    savedIds = savedItemIds,
                                    onToggleSave = toggleSaveItem,
                                    onClickItem = { checkoutItem = it }
                                )
                            }
                        }

                        item(key = "jiji_categories") {
                            JijiCategoryIconStrip(
                                categories = ElijahMarketCatalog.categories,
                                selectedCategory = selectedCategory,
                                onSelectCategory = { selectedCategory = it }
                            )
                        }

                        item(key = "jiji_loc_cond_filters") {
                            JijiLocationAndConditionBar(
                                locations = availableLocations,
                                selectedLocation = selectedLocation,
                                onSelectLocation = { selectedLocation = it },
                                conditions = ElijahMarketCatalog.conditions,
                                selectedCondition = selectedCondition,
                                onSelectCondition = { selectedCondition = it },
                                savedCount = savedItemIds.size,
                                showSavedOnly = showSavedOnly,
                                onToggleSavedOnly = { showSavedOnly = !showSavedOnly }
                            )
                        }

                        item(key = "market_sort_filters") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(MarketShopFilter.entries) { filter ->
                                    FilterChip(
                                        selected = selectedShopFilter == filter,
                                        onClick = { selectedShopFilter = filter },
                                        label = { Text(filter.label) },
                                        modifier = Modifier.testTag("market_filter_${filter.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        item(key = "express_guarantee_banner") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                SuccessMint.copy(alpha = 0.16f),
                                                ObsidianSurface,
                                                WarningAmber.copy(alpha = 0.14f)
                                            )
                                        )
                                    )
                                    .border(1.dp, SuccessMint.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(SuccessMint.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.LocalShipping,
                                            contentDescription = null,
                                            tint = SuccessMint,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Pay First • Express Doorstep Delivery",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Secure checkout with ZR AH Wallet or ST Mobile Money with live courier tracking.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MistGray
                                        )
                                    }
                                }
                            }
                        }

                        if (rows.isEmpty()) {
                            item(key = "market_empty") {
                                EmptyFinanceCard(
                                    title = if (showSavedOnly) "No saved items yet" else "No items match your search",
                                    subtitle = if (showSavedOnly) "Tap the heart icon on any product to bookmark it here."
                                    else "Try clearing filters or tap Post Ad to list a new product."
                                )
                            }
                        } else {
                            items(rows) { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    pair.forEach { item ->
                                        MarketGridItemCard(
                                            item = item,
                                            activeCountry = activeCountry,
                                            isOwnListing = item.sellerUid == currentUserId,
                                            isSaved = item.id in savedItemIds,
                                            onToggleSave = { toggleSaveItem(item.id) },
                                            onClick = { checkoutItem = item },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    // Jiji-style quick Post Ad FAB
                    ExtendedFloatingActionButton(
                        onClick = handleOpenSell,
                        containerColor = WarningAmber,
                        contentColor = Color.Black,
                        icon = { Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(19.dp)) },
                        text = { Text(if (isGuestMode) "Sell" else "Post Ad", fontWeight = FontWeight.ExtraBold) },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .navigationBarsPadding()
                            .padding(end = 16.dp, bottom = 14.dp)
                            .testTag("market_fab_post_ad")
                    )
                }
            }

            1 -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("market_orders_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (buyerOrders.isEmpty()) {
                        item {
                            EmptyFinanceCard(
                                 title = "No orders placed yet",
                                 subtitle = "Tap any item in Shop, pay first with Wallet or ST, and track your delivery here."
                            )
                        }
                    } else {
                        items(buyerOrders, key = { it.id }) { order ->
                            BuyerOrderTrackingCard(
                                order = order,
                                displayCurrency = displayCurrency,
                                primaryWalletId = receivingWalletId,
                                canUseWallet = ownerWallets.any { !it.cardFrozen },
                                isProcessing = isProcessing,
                                onCompleteWithWallet = { onCompletePendingOrderWithWallet(order, receivingWalletId) },
                                onAdvanceExpressOrConfirm = { nextStatus -> onAdvanceDelivery(order, nextStatus) }
                            )
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("market_selling_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        SellerDashboardCard(
                            stats = sellerStats,
                            displayCurrency = displayCurrency,
                            isGuestMode = isGuestMode,
                            onUploadClick = handleOpenSell,
                            onSelectFilter = { filter -> sellerFilter = filter }
                        )
                    }

                    if (sellerOrders.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Customer Orders (${sellerOrders.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = WarningAmber,
                                    fontWeight = FontWeight.Bold
                                )
                                if (sellerStats.toShipOrders > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = WarningAmber.copy(alpha = 0.18f)
                                    ) {
                                        Text(
                                            text = "${sellerStats.toShipOrders} to dispatch",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = WarningAmber,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                        items(sellerOrders, key = { "sell_ord_${it.id}" }) { order ->
                            SellerOrderDispatchCard(
                                order = order,
                                displayCurrency = displayCurrency,
                                onAdvanceDelivery = { next -> onAdvanceDelivery(order, next) }
                            )
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "My Products (${myListings.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedButton(
                                onClick = handleOpenSell,
                                modifier = Modifier.testTag("seller_upload_product_button")
                            ) {
                                Icon(Icons.Rounded.AddAPhoto, contentDescription = null, tint = SuccessMint, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isGuestMode) "Sign In to Sell" else "Upload Product", color = Color.White)
                            }
                        }
                    }

                    if (myListings.isNotEmpty()) {
                        item {
                            OutlinedTextField(
                                value = sellerSearchQuery,
                                onValueChange = { sellerSearchQuery = it },
                                placeholder = { Text("Track or search your uploaded products...") },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = MistGray) },
                                trailingIcon = {
                                    if (sellerSearchQuery.isNotEmpty()) {
                                        IconButton(onClick = { sellerSearchQuery = "" }) {
                                            Icon(Icons.Rounded.Clear, contentDescription = "Clear product search", tint = MistGray)
                                        }
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("seller_product_search_input")
                            )
                        }
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(SellerProductFilter.entries) { filter ->
                                    val count = when (filter) {
                                        SellerProductFilter.ALL -> sellerStats.totalProducts
                                        SellerProductFilter.ACTIVE -> sellerStats.activeCount
                                        SellerProductFilter.LOW_STOCK -> sellerStats.lowStockCount
                                        SellerProductFilter.PAUSED -> sellerStats.pausedCount
                                        SellerProductFilter.SOLD_OUT -> sellerStats.soldOutCount
                                    }
                                    FilterChip(
                                        selected = sellerFilter == filter,
                                        onClick = { sellerFilter = filter },
                                        label = { Text("${filter.label} ($count)") },
                                        modifier = Modifier.testTag("seller_filter_${filter.name.lowercase()}")
                                    )
                                }
                            }
                        }
                        item {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                item {
                                    Text(
                                        text = "Sort:",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MistGray,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(end = 2.dp)
                                    )
                                }
                                items(SellerProductSort.entries) { sortOption ->
                                    FilterChip(
                                        selected = sellerSort == sortOption,
                                        onClick = { sellerSort = sortOption },
                                        label = { Text(sortOption.label) },
                                        modifier = Modifier.testTag("seller_sort_${sortOption.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }

                    if (myListings.isEmpty()) {
                        item {
                            SellerEmptyStateCard(
                                isGuestMode = isGuestMode,
                                onUploadClick = handleOpenSell
                            )
                        }
                    } else if (filteredMyListings.isEmpty()) {
                        item {
                            EmptyFinanceCard(
                                title = "No products in ${sellerFilter.label}",
                                subtitle = "Try switching filters or clearing your search to view all uploaded products."
                            )
                        }
                    } else {
                        items(filteredMyListings, key = { "mine_${it.id}" }) { item ->
                            SellerListingCard(
                                item = item,
                                activeCountry = activeCountry,
                                onEdit = { editingItem = item },
                                onManageStock = { restockItem = item },
                                onTogglePause = {
                                    if (item.stock > 0) {
                                        val nextStatus = if (item.status == "PAUSED") "ACTIVE" else "PAUSED"
                                        onUpdateListingStockOrStatus(item, item.stock, nextStatus)
                                    } else {
                                        restockItem = item
                                    }
                                },
                                onDelete = { pendingDeleteItem = item }
                            )
                        }
                    }
                }
            }
        }
    }

    checkoutItem?.let { item ->
        PayFirstCheckoutDialog(
            item = item,
            currentUserId = currentUserId,
            ownerWallets = ownerWallets,
            viewerCountry = activeCountry,
            defaultBuyerName = defaultUserName,
            defaultPhone = defaultUserPhone,
            isProcessing = isProcessing,
            onPayWithWallet = { qty, bName, bPhone, address, note, walletId ->
                onPayFirstWithWallet(item, qty, bName, bPhone, address, note, walletId, activeCountry.isoCode) {
                    checkoutItem = null
                    selectedSubTab = 1
                }
            },
            onPayWithMobileMoney = { qty, bName, pPhone, address, note ->
                onPayFirstWithMobileMoney(item, qty, bName, pPhone, address, note, activeCountry.isoCode) {
                    checkoutItem = null
                    selectedSubTab = 1
                }
            },
            onMessageSeller = {
                checkoutItem = null
                onMessageSeller(item)
            },
            onDismiss = { checkoutItem = null }
        )
    }

    if (showSellDialog && !isGuestMode) {
        SellMarketItemDialog(
            activeCountry = activeCountry,
            isProcessing = isProcessing,
            onPublish = { title, desc, cat, cond, loc, priceUgx, feeUgx, days, stock, emoji, ctx, uri, _, imgUrl ->
                onCreateListing(
                    title,
                    desc,
                    cat,
                    cond,
                    loc,
                    priceUgx,
                    feeUgx,
                    days,
                    stock,
                    emoji,
                    defaultUserName.ifBlank { "Seller" },
                    defaultUserHandle.ifBlank { "@seller" },
                    defaultUserPhone,
                    receivingWalletId,
                    ctx,
                    uri,
                    imgUrl,
                    activeCountry.isoCode
                ) {
                    showSellDialog = false
                    selectedSubTab = 2
                }
            },
            onDismiss = { showSellDialog = false }
        )
    }

    editingItem?.let { targetItem ->
        if (!isGuestMode) {
            SellMarketItemDialog(
                activeCountry = activeCountry,
                editingItem = targetItem,
                isProcessing = isProcessing,
                onPublish = { title, desc, cat, cond, loc, priceUgx, feeUgx, days, stock, emoji, ctx, uri, keepBase64, imgUrl ->
                    onEditListing(
                        targetItem,
                        title,
                        desc,
                        cat,
                        cond,
                        loc,
                        priceUgx,
                        feeUgx,
                        days,
                        stock,
                        emoji,
                        ctx,
                        uri,
                        keepBase64,
                        imgUrl,
                        activeCountry.isoCode
                    ) {
                        editingItem = null
                    }
                },
                onDismiss = { editingItem = null }
            )
        }
    }

    if (showSignInPrompt) {
        SignInToSellDialog(
            onSignInClick = {
                showSignInPrompt = false
                onRequireSignIn()
            },
            onDismiss = { showSignInPrompt = false }
        )
    }

    restockItem?.let { targetItem ->
        if (!isGuestMode) {
            SellerRestockDialog(
                item = targetItem,
                isProcessing = isProcessing,
                onSaveStock = { newStock, newStatus ->
                    onUpdateListingStockOrStatus(targetItem, newStock, newStatus)
                    restockItem = null
                },
                onDismiss = { restockItem = null }
            )
        }
    }

    pendingDeleteItem?.let { targetItem ->
        if (!isGuestMode) {
            ConfirmDeleteListingDialog(
                item = targetItem,
                isProcessing = isProcessing,
                onConfirmDelete = {
                    onDeleteListing(targetItem)
                    pendingDeleteItem = null
                },
                onDismiss = { pendingDeleteItem = null }
            )
        }
    }

    if (showCountryPicker) {
        MarketCountryPickerDialog(
            currentCountry = activeCountry,
            onSelectCountry = { chosen ->
                selectedCountryIso = chosen.isoCode
                PhoneLoginHelper.saveLoginCountry(context, chosen.isoCode, chosen.currencyCode)
                showCountryPicker = false
            },
            onDismiss = { showCountryPicker = false }
        )
    }
}

@Composable
private fun MarketGridItemCard(
    item: MarketItem,
    activeCountry: CountryCurrency,
    isOwnListing: Boolean,
    isSaved: Boolean,
    onToggleSave: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val displayCurrency = activeCountry.currencyCode
    val displayPrice = MarketPricingHelper.displayUnitPrice(item, activeCountry)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurface,
        modifier = modifier
            .border(1.dp, ObsidianOutline, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("market_item_card_${item.id}")
    ) {
        Column(
            modifier = Modifier.padding(9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                MarketProductThumbnail(
                    item = item,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(136.dp)
                )
                if (item.discountPercent > 0) {
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = Color(0xFFE53935),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = "-${item.discountPercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .minimumInteractiveComponentSize()
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.56f))
                        .clickable(onClick = onToggleSave)
                        .testTag("market_save_${item.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (isSaved) "Remove bookmark" else "Save item",
                        tint = if (isSaved) PulseCoral else Color.White,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (item.deliveryFeeUgx <= 0.0) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = SuccessMint
                        ) {
                            Text(
                                text = "Free Ship",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.Black,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Black.copy(alpha = 0.68f)
                    ) {
                        Text(
                            text = item.condition,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.height(38.dp)
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = formatWalletAmount(displayPrice, displayCurrency),
                    style = MaterialTheme.typography.titleMedium,
                    color = WarningAmber,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.originalPriceUgx > item.priceUgx) {
                    val oldDisplay = MarketPricingHelper.displayOriginalPrice(item, activeCountry)
                    Text(
                        text = formatWalletAmount(oldDisplay, displayCurrency),
                        style = MaterialTheme.typography.labelSmall,
                        color = MistGray,
                        textDecoration = TextDecoration.LineThrough,
                        maxLines = 1
                    )
                }
            }

            JumiaRatingAndExpressRow(item = item)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MistGray, modifier = Modifier.size(13.dp))
                Text(
                    text = "${item.location} • ${activeCountry.flagEmoji}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MistGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (item.stock in 1..5) {
                LinearProgressIndicator(
                    progress = { (item.stock / 5f).coerceIn(0.18f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape),
                    color = if (item.stock <= 2) PulseCoral else WarningAmber,
                    trackColor = ObsidianElevated
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = when {
                    isOwnListing -> NeonCyan.copy(alpha = 0.14f)
                    item.stock <= 0 -> MistGray.copy(alpha = 0.14f)
                    else -> WarningAmber.copy(alpha = 0.18f)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = when {
                        isOwnListing -> "Your Listing"
                        item.stock <= 0 -> "Sold Out"
                        item.stock <= 3 -> "Buy Now • Only ${item.stock} left"
                        else -> "Buy Now • ${item.stock} in stock"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                        isOwnListing -> NeonCyan
                        item.stock <= 0 -> MistGray
                        item.stock <= 3 -> PulseCoral
                        else -> WarningAmber
                    },
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun BuyerOrderTrackingCard(
    order: MarketOrder,
    displayCurrency: String,
    primaryWalletId: String,
    canUseWallet: Boolean,
    isProcessing: Boolean,
    onCompleteWithWallet: () -> Unit,
    onAdvanceExpressOrConfirm: (String) -> Unit
) {
    val totalDisplay = CountryCurrencyHelper.convertAmount(order.totalUgx, "UGX", displayCurrency)
    val steps = listOf("Paid", "Packed", "On Way", "Delivered")
    val progress = when (order.deliveryStatus) {
        "AWAITING_PAYMENT" -> 0.08f
        "PAID_CONFIRMED" -> 0.30f
        "PACKED" -> 0.55f
        "IN_TRANSIT" -> 0.80f
        "DELIVERED" -> 1f
        else -> 0.25f
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (order.isPaid) SuccessMint.copy(alpha = 0.4f) else WarningAmber.copy(alpha = 0.45f),
                RoundedCornerShape(18.dp)
            )
            .testTag("market_order_card_${order.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    MarketOrderThumbnail(
                        order = order,
                        modifier = Modifier.size(44.dp)
                    )
                    Column {
                        Text(
                            text = "${order.quantity}× ${order.itemTitle}",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Tracking ${order.trackingCode} • ${formatTxTimestamp(order.createdAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MistGray
                        )
                    }
                }
                Text(
                    text = formatWalletAmount(totalDisplay, displayCurrency),
                    style = MaterialTheme.typography.titleSmall,
                    color = WarningAmber,
                    fontWeight = FontWeight.Bold
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
                color = if (order.isPaid) SuccessMint else WarningAmber,
                trackColor = ObsidianElevated
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                steps.forEachIndexed { idx, label ->
                    val reached = order.isPaid && order.deliveryStepIndex >= (idx + 1)
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (reached) SuccessMint else MistGray,
                        fontWeight = if (reached) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }

            Text(
                text = "Deliver to: ${order.deliveryAddress} (${order.buyerPhone})",
                style = MaterialTheme.typography.bodySmall,
                color = MistGray
            )

            if (!order.isPaid) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = WarningAmber.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Delivery locked until ST PIN payment clears, or pay instantly with your Wallet below.",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarningAmber
                        )
                    }
                }
                if (canUseWallet && primaryWalletId.isNotBlank()) {
                    Button(
                        onClick = onCompleteWithWallet,
                        enabled = !isProcessing,
                        colors = ButtonDefaults.buttonColors(containerColor = WarningAmber),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Pay Now with Wallet to Unlock Delivery", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                when {
                    order.deliveryStatus == "DELIVERED" -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SuccessMint, modifier = Modifier.size(18.dp))
                            Text("Delivered by ${order.courierName}", style = MaterialTheme.typography.labelMedium, color = SuccessMint, fontWeight = FontWeight.Bold)
                        }
                    }
                    order.sellerUid == ElijahMarketCatalog.EXPRESS_SELLER_UID -> {
                        val nextStep = when (order.deliveryStatus) {
                            "PAID_CONFIRMED" -> "PACKED" to "Simulate Courier Pack"
                            "PACKED" -> "IN_TRANSIT" to "Dispatch Rider Now"
                            else -> "DELIVERED" to "Confirm Package Delivered"
                        }
                        OutlinedButton(
                            onClick = { onAdvanceExpressOrConfirm(nextStep.first) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.LocalShipping, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(nextStep.second, color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    order.deliveryStatus == "IN_TRANSIT" -> {
                        Button(
                            onClick = { onAdvanceExpressOrConfirm("DELIVERED") },
                            colors = ButtonDefaults.buttonColors(containerColor = SuccessMint),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Confirm Package Delivered", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                    else -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Verified, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Payment Verified • Waiting for verified seller to dispatch",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SellerDashboardCard(
    stats: SellerShopStats,
    displayCurrency: String,
    isGuestMode: Boolean,
    onUploadClick: () -> Unit,
    onSelectFilter: (SellerProductFilter) -> Unit
) {
    val revenueDisplay = CountryCurrencyHelper.convertAmount(stats.grossRevenueUgx, "UGX", displayCurrency)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, WarningAmber.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
            .testTag("seller_dashboard_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "My Shop Tracker",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isGuestMode) {
                            "Sign in to upload products and track live orders"
                        } else {
                            "${stats.totalProducts} products • ${stats.totalStockUnits} units in stock"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MistGray
                    )
                }
                Button(
                    onClick = onUploadClick,
                    colors = ButtonDefaults.buttonColors(containerColor = WarningAmber),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("seller_dashboard_upload_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isGuestMode) "Sign In" else "Sell", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SellerStatTile(
                    label = "Revenue Earned",
                    value = formatWalletAmount(revenueDisplay, displayCurrency),
                    subLabel = "${stats.totalUnitsSold} units sold",
                    accentColor = SuccessMint,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectFilter(SellerProductFilter.ALL) }
                )
                SellerStatTile(
                    label = "Active Listings",
                    value = "${stats.activeCount} / ${stats.totalProducts}",
                    subLabel = "${stats.pausedCount} paused",
                    accentColor = NeonCyan,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectFilter(SellerProductFilter.ACTIVE) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SellerStatTile(
                    label = "To Dispatch",
                    value = "${stats.toShipOrders}",
                    subLabel = "${stats.inTransitOrders} on way • ${stats.deliveredOrders} done",
                    accentColor = if (stats.toShipOrders > 0) WarningAmber else MistGray,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectFilter(SellerProductFilter.ALL) }
                )
                val alertCount = stats.lowStockCount + stats.soldOutCount
                SellerStatTile(
                    label = "Stock Alerts",
                    value = if (alertCount == 0) "Healthy" else "$alertCount alert${if (alertCount == 1) "" else "s"}",
                    subLabel = "${stats.lowStockCount} low • ${stats.soldOutCount} sold out",
                    accentColor = when {
                        stats.soldOutCount > 0 -> PulseCoral
                        stats.lowStockCount > 0 -> WarningAmber
                        else -> SuccessMint
                    },
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onSelectFilter(
                            if (stats.lowStockCount > 0) SellerProductFilter.LOW_STOCK
                            else if (stats.soldOutCount > 0) SellerProductFilter.SOLD_OUT
                            else SellerProductFilter.ALL
                        )
                    }
                )
            }

            if (stats.totalOrders > 0) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ObsidianElevated,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        OrderPipelineChip("Awaiting", stats.awaitingPaymentOrders, MistGray)
                        OrderPipelineChip("To Ship", stats.toShipOrders, WarningAmber)
                        OrderPipelineChip("Transit", stats.inTransitOrders, NeonCyan)
                        OrderPipelineChip("Delivered", stats.deliveredOrders, SuccessMint)
                    }
                }
            }
        }
    }
}

@Composable
private fun SellerStatTile(
    label: String,
    value: String,
    subLabel: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianElevated,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .border(1.dp, accentColor.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MistGray, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, style = MaterialTheme.typography.titleMedium, color = accentColor, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subLabel, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun OrderPipelineChip(label: String, count: Int, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelLarge,
            color = if (count > 0) color else MistGray,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MistGray
        )
    }
}

@Composable
private fun SellerEmptyStateCard(
    isGuestMode: Boolean,
    onUploadClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianOutline, RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = WarningAmber.copy(alpha = 0.16f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddAPhoto,
                    contentDescription = null,
                    tint = WarningAmber,
                    modifier = Modifier.padding(14.dp).size(28.dp)
                )
            }
            Text(
                text = if (isGuestMode) "Sign in to sell on ZR AH Market" else "Upload your first product",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (isGuestMode) {
                    "Log in with Phone or Google to upload product photos, track your stock, earn revenue, and manage customer deliveries."
                } else {
                    "Take or pick a product photo, set a fair local price, and track stock alerts, sales revenue, and every customer order right here."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MistGray
            )
            Button(
                onClick = onUploadClick,
                colors = ButtonDefaults.buttonColors(containerColor = SuccessMint),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("seller_empty_upload_button")
            ) {
                Icon(Icons.Rounded.AddAPhoto, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isGuestMode) "Sign In to Upload Product" else "Upload Product Photo & Sell",
                    color = Color.Black,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun SellerOrderDispatchCard(
    order: MarketOrder,
    displayCurrency: String,
    onAdvanceDelivery: (String) -> Unit
) {
    val totalDisplay = CountryCurrencyHelper.convertAmount(order.totalUgx, "UGX", displayCurrency)
    val steps = listOf("Paid", "Packed", "On Way", "Delivered")
    val progress = when (order.deliveryStatus) {
        "AWAITING_PAYMENT" -> 0.08f
        "PAID_CONFIRMED" -> 0.30f
        "PACKED" -> 0.55f
        "IN_TRANSIT" -> 0.80f
        "DELIVERED" -> 1f
        else -> 0.25f
    }
    val borderTint = when {
        !order.isPaid -> WarningAmber.copy(alpha = 0.5f)
        order.deliveryStatus == "DELIVERED" -> SuccessMint.copy(alpha = 0.45f)
        else -> NeonCyan.copy(alpha = 0.45f)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, borderTint, RoundedCornerShape(16.dp))
            .testTag("seller_order_card_${order.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    MarketOrderThumbnail(order = order, modifier = Modifier.size(44.dp))
                    Column {
                        Text(
                            text = "${order.quantity}× ${order.itemTitle}",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${order.trackingCode.ifBlank { "Order" }} • ${formatTxTimestamp(order.createdAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MistGray
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatWalletAmount(totalDisplay, displayCurrency),
                        style = MaterialTheme.typography.titleSmall,
                        color = SuccessMint,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (order.isPaid) SuccessMint.copy(alpha = 0.16f) else WarningAmber.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = if (order.isPaid) "PAID" else "AWAITING PIN",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (order.isPaid) SuccessMint else WarningAmber,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
                color = if (order.isPaid) SuccessMint else WarningAmber,
                trackColor = ObsidianElevated
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                steps.forEachIndexed { idx, label ->
                    val reached = order.isPaid && order.deliveryStepIndex >= (idx + 1)
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (reached) SuccessMint else MistGray,
                        fontWeight = if (reached) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }

            Text(
                text = "Buyer: ${order.buyerName} (${order.buyerPhone}) • ${order.deliveryAddress}",
                style = MaterialTheme.typography.bodySmall,
                color = MistGray
            )
            if (order.deliveryNote.isNotBlank()) {
                Text(
                    text = "Note: ${order.deliveryNote}",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan
                )
            }

            if (!order.isPaid) {
                Text("Waiting for buyer's payment to clear before shipping.", style = MaterialTheme.typography.labelSmall, color = WarningAmber)
            } else {
                val nextAction = when (order.deliveryStatus) {
                    "PAID_CONFIRMED" -> "PACKED" to "Mark Packed"
                    "PACKED" -> "IN_TRANSIT" to "Send Out for Delivery"
                    "IN_TRANSIT" -> "DELIVERED" to "Mark Delivered"
                    else -> null
                }
                if (nextAction != null) {
                    Button(
                        onClick = { onAdvanceDelivery(nextAction.first) },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("seller_advance_order_${order.id}")
                    ) {
                        Icon(Icons.Rounded.LocalShipping, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(nextAction.second, color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SuccessMint, modifier = Modifier.size(16.dp))
                        Text("Delivered ✓", style = MaterialTheme.typography.labelMedium, color = SuccessMint, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SellerListingCard(
    item: MarketItem,
    activeCountry: CountryCurrency,
    onEdit: () -> Unit,
    onManageStock: () -> Unit,
    onTogglePause: () -> Unit,
    onDelete: () -> Unit
) {
    val displayCurrency = activeCountry.currencyCode
    val displayPrice = MarketPricingHelper.displayUnitPrice(item, activeCountry)
    val itemRevenueUgx = MarketPricingHelper.itemRevenueUgx(item)
    val displayRevenue = CountryCurrencyHelper.convertAmount(itemRevenueUgx, "UGX", displayCurrency)
    val isSoldOut = MarketPricingHelper.isSoldOut(item)
    val isLowStock = MarketPricingHelper.isLowStock(item)
    val isPaused = item.status == "PAUSED" && item.stock > 0

    val badgeLabel = when {
        isSoldOut -> "SOLD OUT"
        isPaused -> "PAUSED"
        isLowStock -> "LOW STOCK"
        else -> "ACTIVE"
    }
    val badgeColor = when {
        isSoldOut -> PulseCoral
        isPaused -> MistGray
        isLowStock -> WarningAmber
        else -> SuccessMint
    }
    val totalUnitsHandled = (item.stock.coerceAtLeast(0) + item.soldCount.coerceAtLeast(0)).coerceAtLeast(1)
    val sellThrough = (item.soldCount.coerceAtLeast(0).toFloat() / totalUnitsHandled.toFloat()).coerceIn(0f, 1f)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (isSoldOut || isLowStock) badgeColor.copy(alpha = 0.4f) else ObsidianOutline,
                RoundedCornerShape(16.dp)
            )
            .testTag("seller_listing_card_${item.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MarketProductThumbnail(item = item, modifier = Modifier.size(60.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = badgeColor.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = badgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "${formatWalletAmount(displayPrice, displayCurrency)} • ${item.category} • ${item.condition}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MistGray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Earned ${formatWalletAmount(displayRevenue, displayCurrency)} (${item.soldCount} sold)",
                        style = MaterialTheme.typography.labelSmall,
                        color = SuccessMint,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_listing_${item.id}")
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete listing", tint = PulseCoral)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isLowStock || isSoldOut) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = badgeColor,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = when {
                                isSoldOut -> "Out of stock — restock to resume selling"
                                isLowStock -> "Only ${item.stock} left — running low"
                                else -> "${item.stock} in stock"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isLowStock || isSoldOut) badgeColor else Color.White.copy(alpha = 0.8f)
                        )
                    }
                    Text(
                        text = "${item.soldCount} / $totalUnitsHandled sold",
                        style = MaterialTheme.typography.labelSmall,
                        color = MistGray
                    )
                }
                LinearProgressIndicator(
                    progress = { sellThrough },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape),
                    color = if (isSoldOut) PulseCoral else SuccessMint,
                    trackColor = ObsidianElevated
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("edit_listing_${item.id}")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit", color = Color.White, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onManageStock,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("restock_listing_${item.id}")
                ) {
                    Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = SuccessMint, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isSoldOut) "Restock" else "Stock", color = Color.White, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onTogglePause,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("toggle_pause_${item.id}")
                ) {
                    Icon(
                        imageVector = if (isPaused || isSoldOut) Icons.Rounded.PlayCircle else Icons.Rounded.PauseCircle,
                        contentDescription = null,
                        tint = if (isSoldOut) SuccessMint else WarningAmber,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = when {
                            isSoldOut -> "Add"
                            isPaused -> "Resume"
                            else -> "Pause"
                        },
                        color = if (isSoldOut) SuccessMint else WarningAmber,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

