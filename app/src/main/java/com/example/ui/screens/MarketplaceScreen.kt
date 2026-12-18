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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.ui.components.MarketCountryPickerDialog
import com.example.ui.components.MarketOrderThumbnail
import com.example.ui.components.MarketProductThumbnail
import com.example.ui.components.PayFirstCheckoutDialog
import com.example.ui.components.SellMarketItemDialog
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
    var checkoutItem by remember { mutableStateOf<MarketItem?>(null) }
    var showSellDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<MarketItem?>(null) }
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

    val filteredItems = remember(items, searchQuery, selectedCategory, selectedShopFilter, activeCountry.isoCode) {
        val q = searchQuery.trim().lowercase()
        val matched = items.filter { item ->
            val catOk = selectedCategory == "All" || item.category.equals(selectedCategory, ignoreCase = true)
            val queryOk = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.description.lowercase().contains(q) ||
                item.location.lowercase().contains(q) ||
                item.category.lowercase().contains(q) ||
                item.sellerName.lowercase().contains(q)
            val filterOk = when (selectedShopFilter) {
                MarketShopFilter.FREE_DELIVERY -> item.deliveryFeeUgx <= 0.0
                MarketShopFilter.DEALS -> item.discountPercent > 0
                else -> true
            }
            catOk && queryOk && filterOk && item.status != "PAUSED"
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
                            val badge = if (sellerOrders.isNotEmpty()) "${myListings.size}•${sellerOrders.size}" else "${myListings.size}"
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
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("market_shop_list"),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        // Pay-First Express Delivery Banner
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            WarningAmber.copy(alpha = 0.22f),
                                            ObsidianSurface,
                                            SuccessMint.copy(alpha = 0.16f)
                                        )
                                    )
                                )
                                .border(1.dp, WarningAmber.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                                .padding(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(WarningAmber.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalShipping,
                                        contentDescription = null,
                                        tint = WarningAmber
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Pay First • Express Doorstep Delivery",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Checkout securely with Elijah Wallet or ELIJAH Mobile Money first, then track your courier to delivery.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MistGray
                                    )
                                }
                            }
                        }
                    }

                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search phones, sneakers, Kampala deals...") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = MistGray) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Rounded.Clear, contentDescription = "Clear search", tint = MistGray)
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("market_search_input")
                        )
                    }

                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(ElijahMarketCatalog.categories) { cat ->
                                FilterChip(
                                    selected = selectedCategory == cat,
                                    onClick = { selectedCategory = cat },
                                    label = { Text(cat) }
                                )
                            }
                        }
                    }

                    item {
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

                    if (rows.isEmpty()) {
                        item {
                            EmptyFinanceCard(
                                title = "No items match your search",
                                subtitle = "Try another category or tap Sell Item to list a new product."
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
                                 subtitle = "Tap any item in Shop, pay first with Wallet or ELIJAH, and track your delivery here."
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
                    if (sellerOrders.isNotEmpty()) {
                        item {
                            Text(
                                text = "Paid Customer Orders (${sellerOrders.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = WarningAmber,
                                fontWeight = FontWeight.Bold
                            )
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
                                text = "My Listed Items (${myListings.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedButton(onClick = handleOpenSell) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = SuccessMint, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (isGuestMode) "Sign In to Post" else "Post Item", color = Color.White)
                            }
                        }
                    }

                    if (myListings.isEmpty()) {
                        item {
                            EmptyFinanceCard(
                                title = if (isGuestMode) "Sign in to sell on Elijah Market" else "Start selling on Elijah Market",
                                subtitle = if (isGuestMode) {
                                    "Log in with Google or Phone to upload product photos, set fair prices in your country, and receive pay-first orders."
                                } else {
                                    "Post electronics, fashion, or gear like Jiji & Jumia. Upload a photo and set a fair local price."
                                }
                            )
                        }
                    } else {
                        items(myListings, key = { "mine_${it.id}" }) { item ->
                            SellerListingCard(
                                item = item,
                                activeCountry = activeCountry,
                                onEdit = { editingItem = item },
                                onRestock = { onUpdateListingStockOrStatus(item, item.stock + 5, "ACTIVE") },
                                onTogglePause = {
                                    val nextStatus = if (item.status == "PAUSED") "ACTIVE" else "PAUSED"
                                    onUpdateListingStockOrStatus(item, item.stock, nextStatus)
                                },
                                onDelete = { onDeleteListing(item) }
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val displayCurrency = activeCountry.currencyCode
    val displayPrice = MarketPricingHelper.displayUnitPrice(item, activeCountry)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        modifier = modifier
            .border(1.dp, ObsidianOutline, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("market_item_card_${item.id}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                MarketProductThumbnail(
                    item = item,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                )
                if (item.discountPercent > 0) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = PulseCoral,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = "-${item.discountPercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                ) {
                    Text(
                        text = item.condition,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                if (item.deliveryFeeUgx <= 0.0) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SuccessMint,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = "Free Delivery",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.Black,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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
                    fontWeight = FontWeight.Bold,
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
                Text(
                    text = if (item.soldCount > 0) "${activeCountry.flagEmoji} Fair Price • ${item.soldCount} sold"
                    else "${activeCountry.flagEmoji} Fair Price ✓",
                    style = MaterialTheme.typography.labelSmall,
                    color = SuccessMint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MistGray, modifier = Modifier.size(13.dp))
                Text(
                    text = item.location,
                    style = MaterialTheme.typography.labelSmall,
                    color = MistGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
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
                        else -> "Pay & Buy • ${item.stock} left"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                        isOwnListing -> NeonCyan
                        item.stock <= 0 -> MistGray
                        else -> WarningAmber
                    },
                    fontWeight = FontWeight.Bold,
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
                            text = "Delivery locked until ELIJAH PIN payment clears, or pay instantly with your Wallet below.",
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
                                text = "Payment Verified • Waiting for ${order.sellerName} to dispatch",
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
private fun SellerOrderDispatchCard(
    order: MarketOrder,
    displayCurrency: String,
    onAdvanceDelivery: (String) -> Unit
) {
    val totalDisplay = CountryCurrencyHelper.convertAmount(order.totalUgx, "UGX", displayCurrency)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, WarningAmber.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = "${order.quantity}× ${order.itemTitle}",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formatWalletAmount(totalDisplay, displayCurrency),
                    style = MaterialTheme.typography.titleSmall,
                    color = SuccessMint,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "Buyer: ${order.buyerName} (${order.buyerPhone}) • ${order.deliveryAddress}",
                style = MaterialTheme.typography.bodySmall,
                color = MistGray
            )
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
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(nextAction.second, color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Text("Delivered ✓", style = MaterialTheme.typography.labelMedium, color = SuccessMint, fontWeight = FontWeight.Bold)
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
    onRestock: () -> Unit,
    onTogglePause: () -> Unit,
    onDelete: () -> Unit
) {
    val displayCurrency = activeCountry.currencyCode
    val displayPrice = MarketPricingHelper.displayUnitPrice(item, activeCountry)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianOutline, RoundedCornerShape(16.dp))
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
                MarketProductThumbnail(item = item, modifier = Modifier.size(56.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.title, style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = "${formatWalletAmount(displayPrice, displayCurrency)} • Stock ${item.stock} • Sold ${item.soldCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SuccessMint
                    )
                    Text("${item.condition} • ${item.status}", style = MaterialTheme.typography.labelSmall, color = MistGray)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete listing", tint = PulseCoral)
                }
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
                    onClick = onRestock,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = SuccessMint, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("+5", color = Color.White, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onTogglePause,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (item.status == "PAUSED") "Resume" else "Pause", color = WarningAmber, maxLines = 1)
                }
            }
        }
    }
}
