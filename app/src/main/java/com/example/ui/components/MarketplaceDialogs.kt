package com.example.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.CountryCurrency
import com.example.data.model.CountryCurrencyHelper
import com.example.data.model.ElijahMarketCatalog
import com.example.data.model.FairPriceVerdict
import com.example.data.model.MarketItem
import com.example.data.model.MarketOrder
import com.example.data.model.MarketPricingHelper
import com.example.data.model.PersonAccount
import com.example.payments.ObPayClient
import com.example.storage.CloudflareR2Client
import com.example.ui.theme.MistGray
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.WarningAmber

@Composable
private fun rememberMarketProductBitmap(base64: String): ImageBitmap? {
    return remember(base64) {
        if (base64.isBlank()) null
        else runCatching {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }
}

@Composable
fun MarketImageVisual(
    imageBase64: String,
    imageUrl: String,
    emoji: String,
    accentHex: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val accent = parseHexColor(accentHex)
    val bitmap = rememberMarketProductBitmap(imageBase64)
    val resolvedUrl = remember(imageUrl) {
        CloudflareR2Client.resolveProductImageUrl(imageUrl)
    }
    var remoteFailed by remember(resolvedUrl) { mutableStateOf(false) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        when {
            bitmap != null -> {
                Image(
                    bitmap = bitmap,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            resolvedUrl.isNotBlank() && !remoteFailed -> {
                AsyncImage(
                    model = remember(resolvedUrl) {
                        ImageRequest.Builder(context)
                            .data(resolvedUrl)
                            .crossfade(true)
                            .build()
                    },
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    onError = { remoteFailed = true },
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                Text(
                    text = emoji.ifBlank { "🛍️" },
                    style = MaterialTheme.typography.displaySmall
                )
            }
        }
    }
}

@Composable
fun MarketProductThumbnail(
    item: MarketItem,
    modifier: Modifier = Modifier
) {
    MarketImageVisual(
        imageBase64 = item.imageBase64,
        imageUrl = item.imageUrl,
        emoji = item.emoji,
        accentHex = item.accentHex,
        contentDescription = item.title,
        modifier = modifier
    )
}

@Composable
fun MarketOrderThumbnail(
    order: MarketOrder,
    modifier: Modifier = Modifier
) {
    MarketImageVisual(
        imageBase64 = order.itemImageBase64,
        imageUrl = order.itemImageUrl,
        emoji = order.itemEmoji,
        accentHex = "#F59E0B",
        contentDescription = order.itemTitle,
        modifier = modifier
    )
}

@Composable
fun PayFirstCheckoutDialog(
    item: MarketItem,
    currentUserId: String,
    ownerWallets: List<PersonAccount>,
    viewerCountry: CountryCurrency,
    defaultBuyerName: String,
    defaultPhone: String,
    isProcessing: Boolean,
    onPayWithWallet: (
        quantity: Int,
        buyerName: String,
        buyerPhone: String,
        deliveryAddress: String,
        deliveryNote: String,
        walletDocId: String
    ) -> Unit,
    onPayWithMobileMoney: (
        quantity: Int,
        buyerName: String,
        paymentPhone: String,
        deliveryAddress: String,
        deliveryNote: String
    ) -> Unit,
    onMessageSeller: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val displayCurrency = viewerCountry.currencyCode
    var quantity by remember(item.id) { mutableIntStateOf(1) }
    var paymentMethod by remember { mutableStateOf("ELIJAH_WALLET") }
    var selectedWalletId by remember(ownerWallets) {
        val preferred = ownerWallets.sortedByDescending {
            CountryCurrencyHelper.convertAmount(it.balance, it.currency, "UGX")
        }.firstOrNull()
        mutableStateOf(preferred?.id.orEmpty())
    }
    var deliveryAddress by remember { mutableStateOf("") }
    var buyerPhone by remember { mutableStateOf(defaultPhone) }
    var deliveryNote by remember { mutableStateOf("") }

    val selectedWallet = ownerWallets.firstOrNull { it.id == selectedWalletId } ?: ownerWallets.firstOrNull()
    val maxQty = item.stock.coerceIn(1, 99)
    val unitDisplay = MarketPricingHelper.displayUnitPrice(item, viewerCountry)
    val feeDisplay = MarketPricingHelper.displayDeliveryFee(item, viewerCountry)
    val adjustedUnitUgx = MarketPricingHelper.countryAdjustedUgx(item.priceUgx, item.originCountryIso, viewerCountry)
    val adjustedFeeUgx = MarketPricingHelper.countryAdjustedDeliveryUgx(item.deliveryFeeUgx, item.originCountryIso, viewerCountry)
    val totalUgx = (adjustedUnitUgx * quantity) + adjustedFeeUgx
    val totalDisplay = (unitDisplay * quantity) + feeDisplay

    val walletCurrency = selectedWallet?.currency?.ifBlank { displayCurrency } ?: displayCurrency
    val walletNeeded = CountryCurrencyHelper.convertAmount(totalUgx, "UGX", walletCurrency)
    val hasEnoughWalletBalance = selectedWallet != null && !selectedWallet.cardFrozen && selectedWallet.balance >= walletNeeded
    val isSelfListing = item.sellerUid == currentUserId

    val registeredPhone = defaultPhone.trim()
    val hasRegisteredPhone = registeredPhone.count { it.isDigit() } in 9..15
    val cleanAddress = deliveryAddress.trim()
    val cleanPhone = ObPayClient.sanitizePhoneInput(buyerPhone)
    val effectivePaymentPhone = if (paymentMethod == "MOBILE_MONEY") registeredPhone else cleanPhone
    val canProceedBase = !isSelfListing &&
        item.stock >= quantity &&
        cleanAddress.length >= 4 &&
        effectivePaymentPhone.count { it.isDigit() } in 9..15 &&
        !isProcessing

    AlertDialog(
        onDismissRequest = { if (!isProcessing) onDismiss() },
        containerColor = ObsidianSurface,
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = SuccessMint)
                Text("Pay First & Deliver", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MarketProductThumbnail(item = item, modifier = Modifier.size(64.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${item.sellerName} • ${item.condition}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MistGray
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = formatWalletAmount(unitDisplay, displayCurrency),
                                style = MaterialTheme.typography.labelLarge,
                                color = WarningAmber,
                                fontWeight = FontWeight.Bold
                            )
                            if (item.originalPriceUgx > item.priceUgx) {
                                val oldDisplay = MarketPricingHelper.displayOriginalPrice(item, viewerCountry)
                                Text(
                                    text = formatWalletAmount(oldDisplay, displayCurrency),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MistGray,
                                    textDecoration = TextDecoration.LineThrough
                                )
                            }
                        }
                        Text(
                            text = "${viewerCountry.flagEmoji} ${viewerCountry.countryName} Fair Price • ${viewerCountry.currencyCode}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SuccessMint
                        )
                    }
                }

                if (item.description.isNotBlank()) {
                    Text(
                        text = item.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MistGray
                    )
                }

                if (!isSelfListing &&
                    item.sellerUid != ElijahMarketCatalog.EXPRESS_SELLER_UID &&
                    onMessageSeller != null
                ) {
                    OutlinedButton(
                        onClick = onMessageSeller,
                        enabled = !isProcessing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("market_message_seller_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Chat,
                            contentDescription = "Message seller",
                            tint = NeonCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Message ${item.sellerName}",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianElevated,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Quantity", style = MaterialTheme.typography.labelMedium, color = Color.White)
                            Text("${item.stock} available • ${item.estimatedDays}", style = MaterialTheme.typography.labelSmall, color = MistGray)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { if (quantity > 1) quantity-- },
                                enabled = quantity > 1 && !isProcessing,
                                modifier = Modifier.testTag("market_qty_minus")
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Decrease quantity", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                            Text(
                                text = "$quantity",
                                style = MaterialTheme.typography.titleMedium,
                                color = NeonCyan,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                            IconButton(
                                onClick = { if (quantity < maxQty) quantity++ },
                                enabled = quantity < maxQty && !isProcessing,
                                modifier = Modifier.testTag("market_qty_plus")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Increase quantity", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = deliveryAddress,
                    onValueChange = { deliveryAddress = it },
                    label = { Text("Delivery Address (Street, Area, Landmark)") },
                    placeholder = { Text("e.g. Plot 14 Acacia Ave, Kololo, Kampala") },
                    leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = WarningAmber) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("market_delivery_address_input")
                )

                OutlinedTextField(
                    value = if (paymentMethod == "MOBILE_MONEY") {
                        if (registeredPhone.isNotBlank()) ObPayClient.formatPhoneForDisplay(registeredPhone) else ""
                    } else {
                        buyerPhone
                    },
                    onValueChange = {
                        if (paymentMethod != "MOBILE_MONEY") {
                            buyerPhone = ObPayClient.sanitizePhoneInput(it)
                        }
                    },
                    readOnly = paymentMethod == "MOBILE_MONEY",
                    label = {
                        Text(
                            if (paymentMethod == "MOBILE_MONEY") "Registered Payment Phone"
                            else "Delivery Contact Phone"
                        )
                    },
                    placeholder = {
                        Text(if (paymentMethod == "MOBILE_MONEY") "No registered phone number" else "0712345678")
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (paymentMethod == "MOBILE_MONEY") Icons.Rounded.Lock else Icons.Rounded.PhoneAndroid,
                            contentDescription = if (paymentMethod == "MOBILE_MONEY") "Locked to registered phone" else null,
                            tint = if (paymentMethod == "MOBILE_MONEY" && !hasRegisteredPhone) WarningAmber else SuccessMint
                        )
                    },
                    supportingText = if (paymentMethod == "MOBILE_MONEY") {
                        {
                            Text(
                                text = if (hasRegisteredPhone) {
                                    "Funds move only on the phone number you registered."
                                } else {
                                    "Open Profile and verify your phone number first."
                                },
                                color = if (hasRegisteredPhone) MistGray else WarningAmber
                            )
                        }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("market_buyer_phone_input")
                )

                OutlinedTextField(
                    value = deliveryNote,
                    onValueChange = { deliveryNote = it },
                    label = { Text("Delivery Note (optional)") },
                    placeholder = { Text("Call gate security on arrival") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Payment Method (Pay First to Dispatch)", style = MaterialTheme.typography.labelMedium, color = NeonCyan)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = paymentMethod == "ELIJAH_WALLET",
                        onClick = { paymentMethod = "ELIJAH_WALLET" },
                        leadingIcon = { Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Wallet") },
                        modifier = Modifier.testTag("market_pay_wallet_chip")
                    )
                    FilterChip(
                        selected = paymentMethod == "MOBILE_MONEY",
                        onClick = { paymentMethod = "MOBILE_MONEY" },
                        leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("ELIJAH") },
                        modifier = Modifier.testTag("market_pay_momo_chip")
                    )
                }

                if (paymentMethod == "ELIJAH_WALLET") {
                    if (ownerWallets.size > 1) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(ownerWallets, key = { it.id }) { wallet ->
                                FilterChip(
                                    selected = selectedWallet?.id == wallet.id,
                                    onClick = { selectedWalletId = wallet.id },
                                    label = {
                                        Text("${wallet.currency} ${formatWalletAmount(wallet.balance, wallet.currency, compact = true)}")
                                    }
                                )
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (hasEnoughWalletBalance) SuccessMint.copy(alpha = 0.12f) else PulseCoral.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = when {
                                selectedWallet == null -> "No wallet ready yet. Use ELIJAH instead."
                                selectedWallet.cardFrozen -> "Your wallet card is frozen. Unfreeze it or use ELIJAH."
                                hasEnoughWalletBalance -> "Available: ${formatWalletAmount(selectedWallet.balance, walletCurrency)} • Instant dispatch after payment."
                                else -> "Need ${formatWalletAmount(walletNeeded, walletCurrency)} in wallet (Available: ${formatWalletAmount(selectedWallet.balance, walletCurrency)}). Top up or use ELIJAH."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasEnoughWalletBalance) SuccessMint else PulseCoral,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SuccessMint.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val promptAmountText = if (displayCurrency == "UGX") {
                            CountryCurrencyHelper.formatAmount(totalUgx, "UGX")
                        } else {
                            "${formatWalletAmount(totalDisplay, displayCurrency)} (${CountryCurrencyHelper.formatAmount(totalUgx, "UGX")})"
                        }
                        Text(
                            text = "ELIJAH prompt for $promptAmountText will be sent first. Delivery dispatches once payment clears.",
                            style = MaterialTheme.typography.labelSmall,
                            color = SuccessMint,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianElevated,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Items (${quantity}×)", style = MaterialTheme.typography.labelSmall, color = MistGray)
                            Text(formatWalletAmount(unitDisplay * quantity, displayCurrency), style = MaterialTheme.typography.labelSmall, color = Color.White)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Express Delivery (${item.estimatedDays})", style = MaterialTheme.typography.labelSmall, color = MistGray)
                            Text(
                                text = if (item.deliveryFeeUgx <= 0.0) "FREE" else formatWalletAmount(feeDisplay, displayCurrency),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (item.deliveryFeeUgx <= 0.0) SuccessMint else Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        HorizontalDivider(color = ObsidianOutline, modifier = Modifier.padding(vertical = 2.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Total to Pay First", style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.Bold)
                            Text(
                                text = formatWalletAmount(totalDisplay, displayCurrency),
                                style = MaterialTheme.typography.titleSmall,
                                color = WarningAmber,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (isSelfListing) {
                    Text(
                        text = "This is your own listing. Switch to Seller view to manage stock.",
                        style = MaterialTheme.typography.labelSmall,
                        color = PulseCoral
                    )
                }
            }
        },
        confirmButton = {
            if (paymentMethod == "ELIJAH_WALLET") {
                Button(
                    onClick = {
                        onPayWithWallet(
                            quantity,
                            defaultBuyerName,
                            cleanPhone,
                            cleanAddress,
                            deliveryNote,
                            selectedWallet?.id.orEmpty()
                        )
                    },
                    enabled = canProceedBase && hasEnoughWalletBalance,
                    colors = ButtonDefaults.buttonColors(containerColor = WarningAmber),
                    modifier = Modifier.testTag("confirm_market_wallet_pay_button")
                ) {
                    if (isProcessing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.Black)
                        Spacer(modifier = Modifier.width(6.dp))
                    } else {
                        Icon(Icons.Rounded.LocalShipping, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text("Pay & Deliver", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = {
                        onPayWithMobileMoney(
                            quantity,
                            defaultBuyerName,
                            effectivePaymentPhone,
                            cleanAddress,
                            deliveryNote
                        )
                    },
                    enabled = canProceedBase,
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessMint),
                    modifier = Modifier.testTag("confirm_market_momo_pay_button")
                ) {
                    if (isProcessing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.Black)
                        Spacer(modifier = Modifier.width(6.dp))
                    } else {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text("Pay with ELIJAH", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isProcessing) {
                Text("Cancel", color = MistGray)
            }
        }
    )
}

@Composable
fun SellMarketItemDialog(
    activeCountry: CountryCurrency,
    editingItem: MarketItem? = null,
    defaultLocation: String = "${activeCountry.countryName} • City Hub",
    isProcessing: Boolean,
    onPublish: (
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
        imageUri: Uri?,
        keepExistingBase64: Boolean,
        imageUrl: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isEditing = editingItem != null
    val displayCurrency = activeCountry.currencyCode
    fun formatLocalNumber(value: Double): String {
        if (value <= 0.0) return ""
        return if (activeCountry.decimals == 0) {
            kotlin.math.round(value).toLong().toString()
        } else {
            "%.2f".format(java.util.Locale.US, value)
        }
    }

    var title by remember(editingItem?.id) { mutableStateOf(editingItem?.title.orEmpty()) }
    var description by remember(editingItem?.id) { mutableStateOf(editingItem?.description.orEmpty()) }
    var category by remember(editingItem?.id) {
        mutableStateOf(editingItem?.category?.takeIf { it in ElijahMarketCatalog.categories && it != "All" } ?: "Electronics")
    }
    var condition by remember(editingItem?.id) {
        mutableStateOf(editingItem?.condition?.takeIf { it in ElijahMarketCatalog.conditions } ?: "Brand New")
    }
    var location by remember(editingItem?.id, activeCountry.isoCode) {
        val fallbackLoc = if (activeCountry.isoCode == "UG") defaultLocation else activeCountry.countryName
        mutableStateOf(editingItem?.location?.ifBlank { fallbackLoc } ?: fallbackLoc)
    }
    var priceInput by remember(editingItem?.id, activeCountry.isoCode) {
        val initialLocal = editingItem?.let { MarketPricingHelper.displayUnitPrice(it, activeCountry) } ?: 0.0
        mutableStateOf(formatLocalNumber(initialLocal))
    }
    var deliveryFeeInput by remember(editingItem?.id, activeCountry.isoCode) {
        val initialFee = editingItem?.let { MarketPricingHelper.displayDeliveryFee(it, activeCountry) } ?: 0.0
        mutableStateOf(if (initialFee <= 0.0) "0" else formatLocalNumber(initialFee))
    }
    var estimatedDays by remember(editingItem?.id) {
        mutableStateOf(editingItem?.estimatedDays?.ifBlank { "1-2 days" } ?: "1-2 days")
    }
    var stockInput by remember(editingItem?.id) {
        mutableStateOf((editingItem?.stock ?: 5).toString())
    }
    var selectedEmoji by remember(editingItem?.id) {
        mutableStateOf(editingItem?.emoji?.ifBlank { "📦" } ?: "📦")
    }
    var pickedImageUri by remember(editingItem?.id) { mutableStateOf<Uri?>(null) }
    var keepExistingBase64 by remember(editingItem?.id) {
        mutableStateOf(editingItem?.imageBase64?.isNotBlank() == true)
    }
    var imageUrlInput by remember(editingItem?.id) { mutableStateOf(editingItem?.imageUrl.orEmpty()) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) pickedImageUri = uri
    }

    val emojiChoices = listOf("📦", "📱", "💻", "🎧", "👟", "⌚", "🎙️", "🪑", "🚗", "👗", "✨")
    val enteredPrice = priceInput.toDoubleOrNull() ?: 0.0
    val enteredFee = deliveryFeeInput.toDoubleOrNull() ?: 0.0
    val priceUgx = CountryCurrencyHelper.convertAmount(enteredPrice, displayCurrency, "UGX")
    val feeUgx = if (enteredFee <= 0.0) 0.0 else CountryCurrencyHelper.convertAmount(enteredFee, displayCurrency, "UGX")
    val parsedStock = (stockInput.toIntOrNull() ?: 0).coerceIn(0, 9999)

    val fairAssessment = remember(enteredPrice, enteredFee, category, condition, activeCountry.isoCode) {
        MarketPricingHelper.assessListingPrice(
            enteredLocalPrice = enteredPrice,
            enteredLocalDeliveryFee = enteredFee,
            category = category,
            condition = condition,
            country = activeCountry
        )
    }
    val hasExistingPhoto = keepExistingBase64 && editingItem?.imageBase64?.isNotBlank() == true
    val hasResolvedImageUrl = remember(imageUrlInput) {
        CloudflareR2Client.resolveProductImageUrl(imageUrlInput).isNotBlank()
    }
    val hasUploadedPhoto = pickedImageUri != null || hasExistingPhoto || hasResolvedImageUrl

    val verdictColor = when (fairAssessment.verdict) {
        FairPriceVerdict.GREAT_DEAL, FairPriceVerdict.FAIR_PRICE -> SuccessMint
        FairPriceVerdict.SLIGHTLY_HIGH -> WarningAmber
        FairPriceVerdict.TOO_LOW, FairPriceVerdict.OVERPRICED_BLOCKED -> PulseCoral
        FairPriceVerdict.EMPTY -> MistGray
    }

    AlertDialog(
        onDismissRequest = { if (!isProcessing) onDismiss() },
        containerColor = ObsidianSurface,
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isEditing) "Edit Product Listing" else "Post Product on Elijah Market",
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${activeCountry.flagEmoji} ${activeCountry.countryName} (${activeCountry.currencyCode}) • Fair Pricing Active",
                    style = MaterialTheme.typography.labelSmall,
                    color = SuccessMint
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Visual Product Photo Upload Box with Live Preview
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .border(
                            width = 1.dp,
                            color = if (hasUploadedPhoto) SuccessMint.copy(alpha = 0.7f) else WarningAmber.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(enabled = !isProcessing) {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .testTag("sell_pick_photo_button")
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        when {
                            pickedImageUri != null -> {
                                AsyncImage(
                                    model = remember(pickedImageUri) {
                                        ImageRequest.Builder(context)
                                            .data(pickedImageUri)
                                            .crossfade(true)
                                            .build()
                                    },
                                    contentDescription = "Uploaded product photo preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.Black.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(8.dp)
                                ) {
                                    Text(
                                        text = "Photo Ready ✓ • Tap to Change",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SuccessMint,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { pickedImageUri = null },
                                    modifier = Modifier.align(Alignment.TopEnd)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.7f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove uploaded photo",
                                            tint = Color.White,
                                            modifier = Modifier.padding(6.dp).size(18.dp)
                                        )
                                    }
                                }
                            }
                            hasExistingPhoto -> {
                                MarketImageVisual(
                                    imageBase64 = editingItem?.imageBase64.orEmpty(),
                                    imageUrl = "",
                                    emoji = selectedEmoji,
                                    accentHex = "#10B981",
                                    contentDescription = "Existing product photo preview",
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.Black.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(8.dp)
                                ) {
                                    Text(
                                        text = "Current Photo • Tap to Replace",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SuccessMint,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { keepExistingBase64 = false },
                                    modifier = Modifier.align(Alignment.TopEnd)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.7f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove saved photo",
                                            tint = Color.White,
                                            modifier = Modifier.padding(6.dp).size(18.dp)
                                        )
                                    }
                                }
                            }
                            hasResolvedImageUrl -> {
                                MarketImageVisual(
                                    imageBase64 = "",
                                    imageUrl = imageUrlInput,
                                    emoji = selectedEmoji,
                                    accentHex = "#00F0FF",
                                    contentDescription = "Product image preview",
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.Black.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(8.dp)
                                ) {
                                    Text(
                                        text = "Cloud Image Preview • Tap to Upload Photo",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NeonCyan,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            else -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = WarningAmber.copy(alpha = 0.18f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AddAPhoto,
                                            contentDescription = null,
                                            tint = WarningAmber,
                                            modifier = Modifier.padding(10.dp).size(24.dp)
                                        )
                                    }
                                    Text(
                                        text = "Tap to Upload Product Image",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Required • Pick a clear photo from your device",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MistGray
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = imageUrlInput,
                    onValueChange = { imageUrlInput = it },
                    label = { Text("Or Paste Image URL / R2 Key (Optional)") },
                    placeholder = { Text("IPHONE13.jpg, iphone12.webp or https://...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sell_image_url_input")
                )
                Text(
                    text = "Optional sample links (or leave blank when uploading your own photo above):",
                    style = MaterialTheme.typography.labelSmall,
                    color = MistGray
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = imageUrlInput.trim().equals(CloudflareR2Client.IPHONE_13_KEY, ignoreCase = true) ||
                                imageUrlInput.trim() == CloudflareR2Client.IPHONE_13_S3_URL,
                            onClick = { imageUrlInput = CloudflareR2Client.IPHONE_13_KEY },
                            label = { Text("Sample: iPhone 13") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = imageUrlInput.trim().equals(CloudflareR2Client.IPHONE_12_KEY, ignoreCase = true) ||
                                imageUrlInput.trim() == CloudflareR2Client.IPHONE_12_S3_URL,
                            onClick = { imageUrlInput = CloudflareR2Client.IPHONE_12_KEY },
                            label = { Text("Sample: iPhone 12") }
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Item Title (e.g. iPhone 14 Pro 128GB)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sell_title_input")
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Details (specs, warranty, color)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Category", style = MaterialTheme.typography.labelSmall, color = MistGray)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ElijahMarketCatalog.categories.filter { it != "All" }) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }

                Text("Condition", style = MaterialTheme.typography.labelSmall, color = MistGray)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ElijahMarketCatalog.conditions) { cond ->
                        FilterChip(
                            selected = condition == cond,
                            onClick = { condition = cond },
                            label = { Text(cond) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = priceInput,
                        onValueChange = { priceInput = it },
                        label = { Text("Price (${activeCountry.currencyCode})") },
                        placeholder = {
                            val example = if (activeCountry.decimals == 0) {
                                "%.0f".format(java.util.Locale.US, fairAssessment.band.suggestedLocal)
                            } else {
                                "%.2f".format(java.util.Locale.US, fairAssessment.band.suggestedLocal)
                            }
                            Text(example)
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.4f)
                            .testTag("sell_price_input")
                    )
                    OutlinedTextField(
                        value = stockInput,
                        onValueChange = { stockInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Stock") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("sell_stock_input")
                    )
                }
                Text(
                    text = "Track inventory in My Shop • Low stock alerts trigger at ${MarketPricingHelper.LOW_STOCK_THRESHOLD} units or fewer.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MistGray
                )

                // Live Country-Aware Fair Price Guardrail Card
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = verdictColor.copy(alpha = 0.12f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, verdictColor.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = when (fairAssessment.verdict) {
                                    FairPriceVerdict.GREAT_DEAL, FairPriceVerdict.FAIR_PRICE -> Icons.Rounded.CheckCircle
                                    FairPriceVerdict.TOO_LOW, FairPriceVerdict.OVERPRICED_BLOCKED, FairPriceVerdict.SLIGHTLY_HIGH -> Icons.Rounded.WarningAmber
                                    FairPriceVerdict.EMPTY -> Icons.Rounded.Public
                                },
                                contentDescription = null,
                                tint = verdictColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = fairAssessment.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = verdictColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = fairAssessment.detail,
                            style = MaterialTheme.typography.labelSmall,
                            color = MistGray
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        val s = fairAssessment.band.suggestedLocal
                                        priceInput = if (activeCountry.decimals == 0) {
                                            s.toLong().toString()
                                        } else {
                                            "%.2f".format(java.util.Locale.US, s)
                                        }
                                    },
                                    label = {
                                        Text("Use Fair Price: ${formatWalletAmount(fairAssessment.band.suggestedLocal, displayCurrency)}")
                                    }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = enteredFee == 0.0,
                                    onClick = { deliveryFeeInput = "0" },
                                    label = { Text("Free Delivery") }
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = deliveryFeeInput,
                        onValueChange = { deliveryFeeInput = it },
                        label = { Text("Delivery ($displayCurrency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = location,
                        onValueChange = { location = it },
                        label = { Text("Location") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                }

                Text("Delivery Window", style = MaterialTheme.typography.labelSmall, color = MistGray)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("Same-day", "1-2 days", "2-4 days")) { win ->
                        FilterChip(
                            selected = estimatedDays == win,
                            onClick = { estimatedDays = win },
                            label = { Text(win) }
                        )
                    }
                }

                Text("Display Icon", style = MaterialTheme.typography.labelSmall, color = MistGray)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(emojiChoices) { em ->
                        FilterChip(
                            selected = selectedEmoji == em,
                            onClick = { selectedEmoji = em },
                            label = { Text(em) }
                        )
                    }
                }

                if (!hasUploadedPhoto) {
                    Text(
                        text = "Upload a product photo above (or select an image URL) before publishing.",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarningAmber
                    )
                } else if (title.trim().length < 2) {
                    Text(
                        text = "Enter a product title (at least 2 characters) to publish.",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarningAmber
                    )
                } else if (!isEditing && parsedStock < 1) {
                    Text(
                        text = "Set starting stock to at least 1 unit.",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarningAmber
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onPublish(
                        title,
                        description,
                        category,
                        condition,
                        location,
                        priceUgx,
                        feeUgx,
                        estimatedDays,
                        parsedStock,
                        selectedEmoji,
                        context,
                        pickedImageUri,
                        keepExistingBase64,
                        imageUrlInput
                    )
                },
                enabled = title.trim().length >= 2 &&
                    hasUploadedPhoto &&
                    priceUgx >= 1000.0 &&
                    fairAssessment.isAllowedToPublish &&
                    (if (isEditing) parsedStock >= 0 else parsedStock >= 1) &&
                    !isProcessing,
                colors = ButtonDefaults.buttonColors(containerColor = SuccessMint),
                modifier = Modifier.testTag("publish_market_item_button")
            ) {
                if (isProcessing) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.Black)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = if (isEditing) "Save Changes" else "Publish Product",
                    color = Color.Black,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isProcessing) {
                Text("Cancel", color = MistGray)
            }
        }
    )
}

@Composable
fun MarketCountryPickerDialog(
    currentCountry: CountryCurrency,
    onSelectCountry: (CountryCurrency) -> Unit,
    onDismiss: () -> Unit
) {
    var filter by remember { mutableStateOf("") }
    val filteredCountries = remember(filter) {
        val q = filter.trim().lowercase()
        if (q.isEmpty()) CountryCurrencyHelper.supportedCountries
        else CountryCurrencyHelper.supportedCountries.filter {
            it.countryName.lowercase().contains(q) ||
                it.currencyCode.lowercase().contains(q) ||
                it.isoCode.lowercase().contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Select Your Country", fontWeight = FontWeight.Bold)
                Text(
                    text = "Market prices adapt fairly to your local country & currency",
                    style = MaterialTheme.typography.labelSmall,
                    color = MistGray
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    placeholder = { Text("Search country or currency...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredCountries, key = { it.isoCode }) { country ->
                        val isSelected = country.isoCode == currentCountry.isoCode
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) WarningAmber.copy(alpha = 0.16f) else ObsidianElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (isSelected) WarningAmber else ObsidianOutline,
                                    RoundedCornerShape(12.dp)
                                )
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectCountry(country) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${country.flagEmoji} ${country.countryName}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                                Text(
                                    text = "${country.currencyCode} (${country.currencySymbol})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) WarningAmber else SuccessMint,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = MistGray)
            }
        }
    )
}

@Composable
fun SignInToSellDialog(
    onSignInClick: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = { Text("Sign In to Post Products", fontWeight = FontWeight.Bold) },
        text = {
            Text(
                text = "Only logged-in users can upload product photos, set fair country prices, and publish live listings on Elijah Market.",
                style = MaterialTheme.typography.bodyMedium,
                color = MistGray
            )
        },
        confirmButton = {
            Button(
                onClick = onSignInClick,
                colors = ButtonDefaults.buttonColors(containerColor = WarningAmber),
                modifier = Modifier.testTag("market_sign_in_to_sell_button")
            ) {
                Text("Sign In Now", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MistGray)
            }
        }
    )
}

@Composable
fun SellerRestockDialog(
    item: MarketItem,
    isProcessing: Boolean,
    onSaveStock: (Int, String) -> Unit,
    onDismiss: () -> Unit
) {
    var stockText by remember(item.id) { mutableStateOf(item.stock.coerceAtLeast(0).toString()) }
    val nextStock = (stockText.toIntOrNull() ?: 0).coerceIn(0, 9999)
    val nextStatus = when {
        nextStock == 0 -> "SOLD_OUT"
        item.status == "PAUSED" -> "PAUSED"
        else -> "ACTIVE"
    }
    val statusPreviewColor = when {
        nextStock == 0 -> PulseCoral
        nextStatus == "PAUSED" -> WarningAmber
        nextStock <= MarketPricingHelper.LOW_STOCK_THRESHOLD -> WarningAmber
        else -> SuccessMint
    }
    val statusPreviewLabel = when {
        nextStock == 0 -> "Will show as Sold Out"
        nextStatus == "PAUSED" -> "Stock updated (listing stays Paused until resumed)"
        nextStock <= MarketPricingHelper.LOW_STOCK_THRESHOLD -> "Active • Low stock alert"
        else -> "Active • Healthy stock"
    }

    AlertDialog(
        onDismissRequest = { if (!isProcessing) onDismiss() },
        containerColor = ObsidianSurface,
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Manage Stock", fontWeight = FontWeight.Bold)
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MistGray,
                    maxLines = 1
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Current: ${item.stock} left • ${item.soldCount} sold",
                    style = MaterialTheme.typography.bodySmall,
                    color = MistGray
                )
                OutlinedTextField(
                    value = stockText,
                    onValueChange = { stockText = it.filter(Char::isDigit).take(4) },
                    label = { Text("Available Stock Quantity") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("restock_quantity_input")
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(-1 to "-1", 1 to "+1", 5 to "+5", 10 to "+10", 25 to "+25")) { (delta, label) ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                val updated = (nextStock + delta).coerceIn(0, 9999)
                                stockText = updated.toString()
                            },
                            label = { Text(label) }
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = statusPreviewColor.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, statusPreviewColor.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                ) {
                    Text(
                        text = statusPreviewLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusPreviewColor,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveStock(nextStock, nextStatus) },
                enabled = !isProcessing,
                colors = ButtonDefaults.buttonColors(containerColor = SuccessMint),
                modifier = Modifier.testTag("save_restock_button")
            ) {
                Text("Save Stock", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isProcessing) {
                Text("Cancel", color = MistGray)
            }
        }
    )
}

@Composable
fun ConfirmDeleteListingDialog(
    item: MarketItem,
    isProcessing: Boolean,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isProcessing) onDismiss() },
        containerColor = ObsidianSurface,
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = { Text("Remove Product?", fontWeight = FontWeight.Bold) },
        text = {
            Text(
                text = "Delete \"${item.title}\" from Elijah Market? Buyers will no longer see this listing (${item.stock} in stock, ${item.soldCount} sold). You can pause it instead to keep your sales tracking history.",
                style = MaterialTheme.typography.bodyMedium,
                color = MistGray
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                enabled = !isProcessing,
                colors = ButtonDefaults.buttonColors(containerColor = PulseCoral),
                modifier = Modifier.testTag("confirm_delete_listing_button")
            ) {
                Text("Delete", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isProcessing) {
                Text("Keep Listing", color = MistGray)
            }
        }
    )
}

