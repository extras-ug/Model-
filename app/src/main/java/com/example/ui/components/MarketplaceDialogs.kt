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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.VerifiedUser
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
import com.example.data.model.CountryCurrencyHelper
import com.example.data.model.ElijahMarketCatalog
import com.example.data.model.MarketItem
import com.example.data.model.MarketOrder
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
    displayCurrency: String,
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
    onDismiss: () -> Unit
) {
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
    val unitDisplay = CountryCurrencyHelper.convertAmount(item.priceUgx, "UGX", displayCurrency)
    val feeDisplay = CountryCurrencyHelper.convertAmount(item.deliveryFeeUgx, "UGX", displayCurrency)
    val totalUgx = (item.priceUgx * quantity) + item.deliveryFeeUgx
    val totalDisplay = (unitDisplay * quantity) + feeDisplay

    val walletCurrency = selectedWallet?.currency?.ifBlank { displayCurrency } ?: displayCurrency
    val walletNeeded = CountryCurrencyHelper.convertAmount(totalUgx, "UGX", walletCurrency)
    val hasEnoughWalletBalance = selectedWallet != null && !selectedWallet.cardFrozen && selectedWallet.balance >= walletNeeded
    val isSelfListing = item.sellerUid == currentUserId

    val cleanAddress = deliveryAddress.trim()
    val cleanPhone = ObPayClient.sanitizePhoneInput(buyerPhone)
    val canProceedBase = !isSelfListing &&
        item.stock >= quantity &&
        cleanAddress.length >= 4 &&
        cleanPhone.count { it.isDigit() } in 9..15 &&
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
                                val oldDisplay = CountryCurrencyHelper.convertAmount(item.originalPriceUgx, "UGX", displayCurrency)
                                Text(
                                    text = formatWalletAmount(oldDisplay, displayCurrency),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MistGray,
                                    textDecoration = TextDecoration.LineThrough
                                )
                            }
                        }
                    }
                }

                if (item.description.isNotBlank()) {
                    Text(
                        text = item.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MistGray
                    )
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
                    value = buyerPhone,
                    onValueChange = { buyerPhone = ObPayClient.sanitizePhoneInput(it) },
                    label = {
                        Text(
                            if (paymentMethod == "MOBILE_MONEY") "ELIJAH & Courier Phone"
                            else "Delivery Contact Phone"
                        )
                    },
                    placeholder = { Text("0732884216") },
                    leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, tint = SuccessMint) },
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
                        Text(
                            text = "ELIJAH prompt for ${CountryCurrencyHelper.formatAmount(totalUgx, "UGX")} will be sent first. Delivery dispatches once payment clears.",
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
                            cleanPhone,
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
    displayCurrency: String,
    defaultLocation: String = "Kampala • City Center",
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
        imageUrl: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Electronics") }
    var condition by remember { mutableStateOf("Brand New") }
    var location by remember { mutableStateOf(defaultLocation) }
    var priceInput by remember { mutableStateOf("") }
    var deliveryFeeInput by remember { mutableStateOf("0") }
    var estimatedDays by remember { mutableStateOf("1-2 days") }
    var stockInput by remember { mutableStateOf("5") }
    var selectedEmoji by remember { mutableStateOf("📦") }
    var pickedImageUri by remember { mutableStateOf<Uri?>(null) }
    var imageUrlInput by remember { mutableStateOf("") }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) pickedImageUri = uri
    }

    val emojiChoices = listOf("📦", "📱", "💻", "🎧", "👟", "⌚", "🎙️", "🪑", "🚗", "👗")
    val enteredPrice = priceInput.toDoubleOrNull() ?: 0.0
    val enteredFee = deliveryFeeInput.toDoubleOrNull() ?: 0.0
    val priceUgx = CountryCurrencyHelper.convertAmount(enteredPrice, displayCurrency, "UGX")
    val feeUgx = if (enteredFee <= 0.0) 0.0 else CountryCurrencyHelper.convertAmount(enteredFee, displayCurrency, "UGX")
    val parsedStock = (stockInput.toIntOrNull() ?: 0).coerceIn(0, 9999)

    AlertDialog(
        onDismissRequest = { if (!isProcessing) onDismiss() },
        containerColor = ObsidianSurface,
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = { Text("Sell on Elijah Market", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sell_pick_photo_button")
                ) {
                    Icon(Icons.Rounded.AddAPhoto, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (pickedImageUri != null) "Photo Attached ✓ (Tap to Change)" else "Add Product Photo (Optional)",
                        color = if (pickedImageUri != null) SuccessMint else Color.White
                    )
                }

                OutlinedTextField(
                    value = imageUrlInput,
                    onValueChange = { imageUrlInput = it },
                    label = { Text("Cloudflare R2 Image Key or URL (Optional)") },
                    placeholder = { Text("IPHONE13.jpg, iphone12.webp or https://...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sell_image_url_input")
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = imageUrlInput.trim().equals(CloudflareR2Client.IPHONE_13_KEY, ignoreCase = true) ||
                                imageUrlInput.trim() == CloudflareR2Client.IPHONE_13_S3_URL,
                            onClick = { imageUrlInput = CloudflareR2Client.IPHONE_13_KEY },
                            label = { Text("Use R2: IPHONE13.jpg") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = imageUrlInput.trim().equals(CloudflareR2Client.IPHONE_12_KEY, ignoreCase = true) ||
                                imageUrlInput.trim() == CloudflareR2Client.IPHONE_12_S3_URL,
                            onClick = { imageUrlInput = CloudflareR2Client.IPHONE_12_KEY },
                            label = { Text("Use R2: iphone12.webp") }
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
                        label = { Text("Price ($displayCurrency)") },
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
                        modifier = Modifier.weight(0.9f)
                    )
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
                        imageUrlInput
                    )
                },
                enabled = title.trim().length >= 2 && priceUgx >= 1000.0 && parsedStock >= 1 && !isProcessing,
                colors = ButtonDefaults.buttonColors(containerColor = SuccessMint),
                modifier = Modifier.testTag("publish_market_item_button")
            ) {
                if (isProcessing) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.Black)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text("Publish Item", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isProcessing) {
                Text("Cancel", color = MistGray)
            }
        }
    )
}
