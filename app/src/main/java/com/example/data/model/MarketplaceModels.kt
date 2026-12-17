package com.example.data.model

import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

@IgnoreExtraProperties
data class MarketItem(
    @DocumentId val id: String = "",
    val sellerUid: String = "",
    val sellerWalletId: String = "",
    val sellerName: String = "",
    val sellerHandle: String = "",
    val sellerPhone: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "Electronics",
    val condition: String = "Brand New",
    val location: String = "Kampala",
    val priceUgx: Double = 0.0,
    val originalPriceUgx: Double = 0.0,
    val deliveryFeeUgx: Double = 0.0,
    val estimatedDays: String = "1-2 days",
    val stock: Int = 1,
    val soldCount: Int = 0,
    val emoji: String = "🛍️",
    val accentHex: String = "#F59E0B",
    val imageBase64: String = "",
    val imageUrl: String = "",
    val status: String = "ACTIVE",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val discountPercent: Int
        get() = if (originalPriceUgx > priceUgx && originalPriceUgx > 0.0) {
            (((originalPriceUgx - priceUgx) / originalPriceUgx) * 100.0).toInt().coerceIn(1, 90)
        } else 0

    val isAvailable: Boolean
        get() = status == "ACTIVE" && stock > 0
}

@IgnoreExtraProperties
data class MarketOrder(
    @DocumentId val id: String = "",
    val itemId: String = "",
    val itemTitle: String = "",
    val itemEmoji: String = "🛍️",
    val itemImageBase64: String = "",
    val itemImageUrl: String = "",
    val sellerUid: String = "",
    val sellerWalletId: String = "",
    val sellerName: String = "",
    val buyerUid: String = "",
    val buyerName: String = "",
    val buyerPhone: String = "",
    val deliveryAddress: String = "",
    val deliveryNote: String = "",
    val participantUids: List<String> = emptyList(),
    val quantity: Int = 1,
    val unitPriceUgx: Double = 0.0,
    val deliveryFeeUgx: Double = 0.0,
    val totalUgx: Double = 0.0,
    val paymentMethod: String = "ELIJAH_WALLET",
    val paymentStatus: String = "PAID",
    val deliveryStatus: String = "PAID_CONFIRMED",
    val trackingCode: String = "",
    val courierName: String = "Elijah Express",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val isPaid: Boolean
        get() = paymentStatus == "PAID"

    val deliveryStepIndex: Int
        get() = when (deliveryStatus) {
            "AWAITING_PAYMENT" -> 0
            "PAID_CONFIRMED" -> 1
            "PACKED" -> 2
            "IN_TRANSIT" -> 3
            "DELIVERED" -> 4
            else -> 1
        }
}

object ElijahMarketCatalog {
    const val EXPRESS_SELLER_UID = "ELIJAH_MARKET_HUB"
    const val EXPRESS_WALLET_ID = "elijah_treasury"

    val categories = listOf(
        "All",
        "Phones",
        "Electronics",
        "Fashion",
        "Home",
        "Studio",
        "Beauty",
        "Motors"
    )

    val conditions = listOf(
        "Brand New",
        "Like New",
        "Verified Used"
    )

    val paymentMethods = listOf(
        "ELIJAH_WALLET" to "Elijah Wallet",
        "MOBILE_MONEY" to "ELIJAH Mobile Money"
    )

    fun starterItems(now: Long): List<MarketItem> = listOf(
        MarketItem(
            id = "mkt_express_iphone_13",
            sellerUid = EXPRESS_SELLER_UID,
            sellerWalletId = EXPRESS_WALLET_ID,
            sellerName = "Elijah Official Store",
            sellerHandle = "@elijah_mall",
            sellerPhone = "+256700000001",
            title = "Apple iPhone 13 128GB (Factory Unlocked)",
            description = "6.1-inch Super Retina XDR OLED, A15 Bionic chip, dual 12MP cinema camera, Face ID & clean battery health.",
            category = "Phones",
            condition = "Brand New",
            location = "Kampala • Acacia Mall Hub",
            priceUgx = 1_850_000.0,
            originalPriceUgx = 2_250_000.0,
            deliveryFeeUgx = 0.0,
            estimatedDays = "Same-day",
            stock = 7,
            soldCount = 28,
            emoji = "📱",
            accentHex = "#00F0FF",
            imageUrl = com.example.storage.CloudflareR2Client.IPHONE_13_S3_URL,
            status = "ACTIVE",
            createdAt = now - 50_000L,
            updatedAt = now - 50_000L
        ),
        MarketItem(
            id = "mkt_express_iphone_12",
            sellerUid = EXPRESS_SELLER_UID,
            sellerWalletId = EXPRESS_WALLET_ID,
            sellerName = "Elijah Official Store",
            sellerHandle = "@elijah_mall",
            sellerPhone = "+256700000001",
            title = "Apple iPhone 12 128GB (Factory Unlocked)",
            description = "6.1-inch Super Retina XDR OLED, A14 Bionic 5G, Ceramic Shield glass, dual 12MP Night Mode camera & clean battery health.",
            category = "Phones",
            condition = "Brand New",
            location = "Kampala • Acacia Mall Hub",
            priceUgx = 1_450_000.0,
            originalPriceUgx = 1_750_000.0,
            deliveryFeeUgx = 0.0,
            estimatedDays = "Same-day",
            stock = 9,
            soldCount = 34,
            emoji = "📱",
            accentHex = "#38BDF8",
            imageUrl = com.example.storage.CloudflareR2Client.IPHONE_12_S3_URL,
            status = "ACTIVE",
            createdAt = now - 75_000L,
            updatedAt = now - 75_000L
        ),
        MarketItem(
            id = "mkt_express_phone_s24",
            sellerUid = EXPRESS_SELLER_UID,
            sellerWalletId = EXPRESS_WALLET_ID,
            sellerName = "Elijah Official Store",
            sellerHandle = "@elijah_mall",
            sellerPhone = "+256700000001",
            title = "Galaxy S24 Ultra 256GB (Sealed Box)",
            description = "Brand new factory-unlocked flagship with 200MP camera, S-Pen, and 1-year local warranty.",
            category = "Phones",
            condition = "Brand New",
            location = "Kampala • Acacia Mall Hub",
            priceUgx = 3_450_000.0,
            originalPriceUgx = 3_950_000.0,
            deliveryFeeUgx = 0.0,
            estimatedDays = "Same-day",
            stock = 8,
            soldCount = 19,
            emoji = "📱",
            accentHex = "#00F0FF",
            status = "ACTIVE",
            createdAt = now - 600_000L,
            updatedAt = now - 600_000L
        ),
        MarketItem(
            id = "mkt_express_audio_xm5",
            sellerUid = EXPRESS_SELLER_UID,
            sellerWalletId = EXPRESS_WALLET_ID,
            sellerName = "Elijah Audio Express",
            sellerHandle = "@elijah_audio",
            sellerPhone = "+256700000001",
            title = "Studio ANC Wireless Headphones Pro",
            description = "30-hour battery, crystal call mics, and USB-C fast charging. Tested and sealed.",
            category = "Electronics",
            condition = "Brand New",
            location = "Kampala • Nakasero",
            priceUgx = 420_000.0,
            originalPriceUgx = 520_000.0,
            deliveryFeeUgx = 5_000.0,
            estimatedDays = "Same-day",
            stock = 14,
            soldCount = 31,
            emoji = "🎧",
            accentHex = "#8B5CF6",
            status = "ACTIVE",
            createdAt = now - 500_000L,
            updatedAt = now - 500_000L
        ),
        MarketItem(
            id = "mkt_express_studio_mic",
            sellerUid = EXPRESS_SELLER_UID,
            sellerWalletId = EXPRESS_WALLET_ID,
            sellerName = "Creator Gear UG",
            sellerHandle = "@creator_gear",
            sellerPhone = "+256700000001",
            title = "4K Creator Ring Light & Podcast Mic Kit",
            description = "Complete desk arm, USB-C condenser microphone, pop filter, and dimmable studio LED ring.",
            category = "Studio",
            condition = "Brand New",
            location = "Kampala • Kololo",
            priceUgx = 265_000.0,
            originalPriceUgx = 320_000.0,
            deliveryFeeUgx = 0.0,
            estimatedDays = "1-2 days",
            stock = 12,
            soldCount = 24,
            emoji = "🎙️",
            accentHex = "#FF2D55",
            status = "ACTIVE",
            createdAt = now - 400_000L,
            updatedAt = now - 400_000L
        ),
        MarketItem(
            id = "mkt_express_sneakers",
            sellerUid = EXPRESS_SELLER_UID,
            sellerWalletId = EXPRESS_WALLET_ID,
            sellerName = "Urban Kicks Kampala",
            sellerHandle = "@urbankicks_ug",
            sellerPhone = "+256700000001",
            title = "Air Pulse Runner Sneakers (EU 40–45)",
            description = "Breathable mesh upper with cushioned air sole for daily street and gym comfort.",
            category = "Fashion",
            condition = "Brand New",
            location = "Kampala • Garden City",
            priceUgx = 185_000.0,
            originalPriceUgx = 230_000.0,
            deliveryFeeUgx = 6_000.0,
            estimatedDays = "1-2 days",
            stock = 20,
            soldCount = 47,
            emoji = "👟",
            accentHex = "#10B981",
            status = "ACTIVE",
            createdAt = now - 300_000L,
            updatedAt = now - 300_000L
        ),
        MarketItem(
            id = "mkt_express_solar_power",
            sellerUid = EXPRESS_SELLER_UID,
            sellerWalletId = EXPRESS_WALLET_ID,
            sellerName = "HomePower Store",
            sellerHandle = "@homepower_ug",
            sellerPhone = "+256700000001",
            title = "Portable 600W Solar Power Station",
            description = "LiFePO4 backup battery with pure sine AC outlet, dual USB-C PD, and solar panel port.",
            category = "Home",
            condition = "Brand New",
            location = "Entebbe • Hub Express",
            priceUgx = 980_000.0,
            originalPriceUgx = 1_150_000.0,
            deliveryFeeUgx = 10_000.0,
            estimatedDays = "1-2 days",
            stock = 6,
            soldCount = 11,
            emoji = "🔋",
            accentHex = "#F59E0B",
            status = "ACTIVE",
            createdAt = now - 200_000L,
            updatedAt = now - 200_000L
        ),
        MarketItem(
            id = "mkt_express_smartwatch",
            sellerUid = EXPRESS_SELLER_UID,
            sellerWalletId = EXPRESS_WALLET_ID,
            sellerName = "Elijah Official Store",
            sellerHandle = "@elijah_mall",
            sellerPhone = "+256700000001",
            title = "AMOLED Titanium Smartwatch Series 9",
            description = "Water-resistant fitness & Bluetooth call watch with 10-day battery and extra sport strap.",
            category = "Electronics",
            condition = "Like New",
            location = "Kampala • Bugolobi",
            priceUgx = 310_000.0,
            originalPriceUgx = 380_000.0,
            deliveryFeeUgx = 0.0,
            estimatedDays = "Same-day",
            stock = 10,
            soldCount = 16,
            emoji = "⌚",
            accentHex = "#38BDF8",
            status = "ACTIVE",
            createdAt = now - 100_000L,
            updatedAt = now - 100_000L
        )
    )
}
