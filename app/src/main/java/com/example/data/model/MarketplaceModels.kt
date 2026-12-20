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
    val originCountryIso: String = "UG",
    val originCurrency: String = "UGX",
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

enum class FairPriceVerdict {
    EMPTY,
    TOO_LOW,
    GREAT_DEAL,
    FAIR_PRICE,
    SLIGHTLY_HIGH,
    OVERPRICED_BLOCKED
}

data class FairPriceBand(
    val minLocal: Double,
    val suggestedLocal: Double,
    val maxFairLocal: Double,
    val hardCeilingLocal: Double,
    val maxFairDeliveryLocal: Double,
    val currencyCode: String
)

data class FairPriceAssessment(
    val verdict: FairPriceVerdict,
    val label: String,
    val detail: String,
    val band: FairPriceBand,
    val isAllowedToPublish: Boolean
)

enum class SellerProductFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    LOW_STOCK("Low Stock"),
    PAUSED("Paused"),
    SOLD_OUT("Sold Out")
}

enum class SellerProductSort(val label: String) {
    NEWEST("Newest"),
    TOP_SELLERS("Top Sellers"),
    LOW_STOCK("Low Stock First"),
    HIGHEST_PRICE("Price: High → Low")
}

data class SellerShopStats(
    val totalProducts: Int = 0,
    val activeCount: Int = 0,
    val pausedCount: Int = 0,
    val soldOutCount: Int = 0,
    val lowStockCount: Int = 0,
    val totalStockUnits: Int = 0,
    val totalUnitsSold: Int = 0,
    val grossRevenueUgx: Double = 0.0,
    val totalOrders: Int = 0,
    val awaitingPaymentOrders: Int = 0,
    val toShipOrders: Int = 0,
    val inTransitOrders: Int = 0,
    val deliveredOrders: Int = 0
)

object MarketPricingHelper {
    const val LOW_STOCK_THRESHOLD = 3

    private data class CategoryRangeUgx(
        val minUgx: Double,
        val suggestedUgx: Double,
        val maxFairUgx: Double,
        val hardCeilingUgx: Double
    )

    private val countryPriceIndices: Map<String, Double> = mapOf(
        "UG" to 1.00,
        "KE" to 0.97,
        "TZ" to 0.96,
        "RW" to 0.99,
        "BI" to 0.94,
        "SS" to 1.02,
        "CD" to 0.97,
        "NG" to 0.92,
        "GH" to 0.94,
        "ZA" to 0.96,
        "EG" to 0.90,
        "ET" to 0.92,
        "IN" to 0.86,
        "CN" to 0.88,
        "BR" to 0.95,
        "MX" to 0.94,
        "AE" to 0.98,
        "SA" to 0.99,
        "US" to 1.02,
        "GB" to 1.04,
        "DE" to 1.04,
        "FR" to 1.04,
        "IT" to 1.04,
        "ES" to 1.03,
        "NL" to 1.04,
        "IE" to 1.04,
        "BE" to 1.04,
        "PT" to 1.02,
        "JP" to 1.02,
        "AU" to 1.03
    )

    private val baseCategoryRanges: Map<String, CategoryRangeUgx> = mapOf(
        "Phones" to CategoryRangeUgx(
            minUgx = 180_000.0,
            suggestedUgx = 1_180_000.0,
            maxFairUgx = 4_200_000.0,
            hardCeilingUgx = 6_500_000.0
        ),
        "Electronics" to CategoryRangeUgx(
            minUgx = 45_000.0,
            suggestedUgx = 320_000.0,
            maxFairUgx = 3_500_000.0,
            hardCeilingUgx = 6_000_000.0
        ),
        "Fashion" to CategoryRangeUgx(
            minUgx = 20_000.0,
            suggestedUgx = 135_000.0,
            maxFairUgx = 450_000.0,
            hardCeilingUgx = 950_000.0
        ),
        "Home" to CategoryRangeUgx(
            minUgx = 25_000.0,
            suggestedUgx = 280_000.0,
            maxFairUgx = 2_400_000.0,
            hardCeilingUgx = 4_500_000.0
        ),
        "Studio" to CategoryRangeUgx(
            minUgx = 35_000.0,
            suggestedUgx = 220_000.0,
            maxFairUgx = 1_800_000.0,
            hardCeilingUgx = 3_500_000.0
        ),
        "Beauty" to CategoryRangeUgx(
            minUgx = 12_000.0,
            suggestedUgx = 65_000.0,
            maxFairUgx = 320_000.0,
            hardCeilingUgx = 700_000.0
        ),
        "Motors" to CategoryRangeUgx(
            minUgx = 40_000.0,
            suggestedUgx = 1_800_000.0,
            maxFairUgx = 95_000_000.0,
            hardCeilingUgx = 180_000_000.0
        )
    )

    fun countryPriceIndex(isoCode: String?): Double {
        val clean = isoCode?.trim()?.uppercase().orEmpty()
        return countryPriceIndices[clean] ?: 1.00
    }

    fun conditionFactor(condition: String): Double = when (condition) {
        "Like New" -> 0.85
        "Verified Used" -> 0.70
        else -> 1.00
    }

    fun resolveUserCountry(
        savedIsoCode: String? = null,
        phoneNumber: String? = null,
        walletCurrencyCode: String? = null,
        deviceCountry: CountryCurrency = CountryCurrencyHelper.defaultUganda
    ): CountryCurrency {
        CountryCurrencyHelper.findByIso(savedIsoCode)?.let { return it }
        val cleanPhone = phoneNumber?.trim().orEmpty()
        if (cleanPhone.startsWith("+") || cleanPhone.count { it.isDigit() } >= 10) {
            return CountryCurrencyHelper.resolveFromPhone(cleanPhone, deviceCountry)
        }
        val walletCountry = CountryCurrencyHelper.findByCurrency(walletCurrencyCode)
        if (walletCountry != null && walletCountry.isoCode != "US") {
            return walletCountry
        }
        if (deviceCountry.isoCode.isNotBlank()) {
            return deviceCountry
        }
        return walletCountry ?: CountryCurrencyHelper.defaultUganda
    }

    fun roundFairLocalAmount(amount: Double, currencyCode: String): Double {
        if (amount <= 0.0 || amount.isNaN() || amount.isInfinite()) return 0.0
        val code = currencyCode.trim().uppercase()
        val decimals = CountryCurrencyHelper.findByCurrency(code)?.decimals ?: 2
        if (decimals > 0) {
            return when {
                amount >= 50.0 -> kotlin.math.round(amount)
                amount >= 10.0 -> kotlin.math.round(amount * 2.0) / 2.0
                else -> kotlin.math.round(amount * 100.0) / 100.0
            }
        }
        val step = when (code) {
            "UGX", "TZS", "BIF", "CDF", "RWF", "SSP" -> when {
                amount >= 100_000.0 -> 5_000.0
                amount >= 20_000.0 -> 1_000.0
                else -> 500.0
            }
            "KES", "JPY" -> when {
                amount >= 10_000.0 -> 100.0
                else -> 50.0
            }
            "NGN" -> when {
                amount >= 20_000.0 -> 500.0
                else -> 100.0
            }
            else -> 10.0
        }
        return kotlin.math.round(amount / step) * step
    }

    fun countryMultiplier(originCountryIso: String, viewerCountry: CountryCurrency): Double {
        val originIso = originCountryIso.trim().uppercase().ifBlank { "UG" }
        val viewerIso = viewerCountry.isoCode.trim().uppercase().ifBlank { "UG" }
        if (originIso == viewerIso) return 1.0
        val originIdx = countryPriceIndex(originIso)
        val viewerIdx = countryPriceIndex(viewerIso)
        return (viewerIdx / originIdx).coerceIn(0.80, 1.25)
    }

    fun displayUnitPrice(item: MarketItem, viewerCountry: CountryCurrency): Double =
        displayAmountFromBaseUgx(item.priceUgx, item.originCountryIso, viewerCountry)

    fun displayOriginalPrice(item: MarketItem, viewerCountry: CountryCurrency): Double =
        displayAmountFromBaseUgx(item.originalPriceUgx, item.originCountryIso, viewerCountry)

    fun displayDeliveryFee(item: MarketItem, viewerCountry: CountryCurrency): Double {
        if (item.deliveryFeeUgx <= 0.0) return 0.0
        return displayAmountFromBaseUgx(item.deliveryFeeUgx, item.originCountryIso, viewerCountry)
    }

    fun displayAmountFromBaseUgx(
        baseUgx: Double,
        originCountryIso: String,
        viewerCountry: CountryCurrency
    ): Double {
        if (baseUgx <= 0.0) return 0.0
        val mult = countryMultiplier(originCountryIso, viewerCountry)
        val converted = CountryCurrencyHelper.convertAmount(
            amount = baseUgx * mult,
            fromCurrency = "UGX",
            toCurrency = viewerCountry.currencyCode
        )
        return if (mult == 1.0) {
            converted
        } else {
            roundFairLocalAmount(converted, viewerCountry.currencyCode).coerceAtLeast(
                if (viewerCountry.decimals == 0) 500.0 else 0.50
            )
        }
    }

    /**
     * Exact canonical UGX charged at checkout for a viewer in [viewerCountry],
     * matching [displayUnitPrice] so displayed local price == debited total.
     */
    fun countryAdjustedUgx(
        baseUgx: Double,
        originCountryIso: String,
        viewerCountry: CountryCurrency
    ): Double {
        if (baseUgx <= 0.0) return 0.0
        val originIso = originCountryIso.trim().uppercase().ifBlank { "UG" }
        val viewerIso = viewerCountry.isoCode.trim().uppercase().ifBlank { "UG" }
        if (originIso == viewerIso) return kotlin.math.round(baseUgx).coerceAtLeast(1_000.0)
        val localDisplay = displayAmountFromBaseUgx(baseUgx, originIso, viewerCountry)
        return kotlin.math.round(
            CountryCurrencyHelper.convertAmount(localDisplay, viewerCountry.currencyCode, "UGX")
        ).coerceAtLeast(1_000.0)
    }

    fun countryAdjustedDeliveryUgx(
        baseFeeUgx: Double,
        originCountryIso: String,
        viewerCountry: CountryCurrency
    ): Double {
        if (baseFeeUgx <= 0.0) return 0.0
        val originIso = originCountryIso.trim().uppercase().ifBlank { "UG" }
        val viewerIso = viewerCountry.isoCode.trim().uppercase().ifBlank { "UG" }
        if (originIso == viewerIso) return kotlin.math.round(baseFeeUgx).coerceAtLeast(0.0)
        val localFee = displayAmountFromBaseUgx(baseFeeUgx, originIso, viewerCountry)
        return kotlin.math.round(
            CountryCurrencyHelper.convertAmount(localFee, viewerCountry.currencyCode, "UGX")
        ).coerceAtLeast(0.0)
    }

    fun fairPriceBand(
        category: String,
        condition: String,
        country: CountryCurrency
    ): FairPriceBand {
        val base = baseCategoryRanges[category] ?: baseCategoryRanges.getValue("Electronics")
        val condMult = conditionFactor(condition)
        val countryMult = countryPriceIndex(country.isoCode)

        fun toFairLocal(ugx: Double): Double {
            val scaledUgx = ugx * condMult * countryMult
            val converted = CountryCurrencyHelper.convertAmount(scaledUgx, "UGX", country.currencyCode)
            return roundFairLocalAmount(converted, country.currencyCode).coerceAtLeast(
                if (country.decimals == 0) 1_000.0 else 1.0
            )
        }

        val minLocal = toFairLocal(base.minUgx)
        val suggestedLocal = toFairLocal(base.suggestedUgx).coerceAtLeast(minLocal)
        val maxFairLocal = toFairLocal(base.maxFairUgx).coerceAtLeast(suggestedLocal)
        val hardCeilingLocal = toFairLocal(base.hardCeilingUgx).coerceAtLeast(maxFairLocal)
        val maxFairDeliveryLocal = toFairLocal(85_000.0 / condMult).coerceAtLeast(
            if (country.decimals == 0) 2_000.0 else 2.0
        )

        return FairPriceBand(
            minLocal = minLocal,
            suggestedLocal = suggestedLocal,
            maxFairLocal = maxFairLocal,
            hardCeilingLocal = hardCeilingLocal,
            maxFairDeliveryLocal = maxFairDeliveryLocal,
            currencyCode = country.currencyCode
        )
    }

    fun assessListingPrice(
        enteredLocalPrice: Double,
        enteredLocalDeliveryFee: Double,
        category: String,
        condition: String,
        country: CountryCurrency
    ): FairPriceAssessment {
        val band = fairPriceBand(category, condition, country)
        val cur = country.currencyCode
        if (enteredLocalPrice.isNaN() || enteredLocalPrice.isInfinite() || enteredLocalPrice <= 0.0) {
            return FairPriceAssessment(
                verdict = FairPriceVerdict.EMPTY,
                label = "Enter a fair price in $cur",
                detail = "Fair $category ($condition) in ${country.countryName}: ${CountryCurrencyHelper.formatAmount(band.minLocal, cur)} – ${CountryCurrencyHelper.formatAmount(band.maxFairLocal, cur)}",
                band = band,
                isAllowedToPublish = false
            )
        }
        val priceUgxEquiv = CountryCurrencyHelper.convertAmount(enteredLocalPrice, cur, "UGX")
        if (priceUgxEquiv < 1_000.0 || enteredLocalPrice < band.minLocal) {
            return FairPriceAssessment(
                verdict = FairPriceVerdict.TOO_LOW,
                label = "Price too low",
                detail = "Minimum fair price for $category ($condition) in ${country.countryName} is ${CountryCurrencyHelper.formatAmount(band.minLocal, cur)}.",
                band = band,
                isAllowedToPublish = false
            )
        }
        if (enteredLocalPrice > band.hardCeilingLocal) {
            return FairPriceAssessment(
                verdict = FairPriceVerdict.OVERPRICED_BLOCKED,
                label = "Overpriced — lower to stay fair",
                detail = "Exceeds fair $category cap (${CountryCurrencyHelper.formatAmount(band.hardCeilingLocal, cur)}) in ${country.countryName}.",
                band = band,
                isAllowedToPublish = false
            )
        }
        if (enteredLocalDeliveryFee > band.maxFairDeliveryLocal && category != "Motors") {
            return FairPriceAssessment(
                verdict = FairPriceVerdict.OVERPRICED_BLOCKED,
                label = "Delivery fee too high",
                detail = "Keep delivery at or below ${CountryCurrencyHelper.formatAmount(band.maxFairDeliveryLocal, cur)} in ${country.countryName} for fair shipping.",
                band = band,
                isAllowedToPublish = false
            )
        }
        return when {
            enteredLocalPrice <= band.suggestedLocal * 0.85 -> FairPriceAssessment(
                verdict = FairPriceVerdict.GREAT_DEAL,
                label = "Great Fair Deal ✓",
                detail = "Priced competitively for buyers in ${country.flagEmoji} ${country.countryName}.",
                band = band,
                isAllowedToPublish = true
            )
            enteredLocalPrice <= band.maxFairLocal -> FairPriceAssessment(
                verdict = FairPriceVerdict.FAIR_PRICE,
                label = "Fair Market Price ✓",
                detail = "Matches fair $category pricing in ${country.flagEmoji} ${country.countryName}.",
                band = band,
                isAllowedToPublish = true
            )
            else -> FairPriceAssessment(
                verdict = FairPriceVerdict.SLIGHTLY_HIGH,
                label = "Above typical market average",
                detail = "Typical ${country.countryName} fair price is up to ${CountryCurrencyHelper.formatAmount(band.maxFairLocal, cur)}.",
                band = band,
                isAllowedToPublish = true
            )
        }
    }

    fun validateFairListingUgx(
        category: String,
        condition: String,
        priceUgx: Double,
        deliveryFeeUgx: Double,
        originCountryIso: String
    ): String? {
        val country = CountryCurrencyHelper.findByIso(originCountryIso) ?: CountryCurrencyHelper.defaultUganda
        val localPrice = CountryCurrencyHelper.convertAmount(priceUgx, "UGX", country.currencyCode)
        val localDelivery = CountryCurrencyHelper.convertAmount(deliveryFeeUgx, "UGX", country.currencyCode)
        val assessment = assessListingPrice(localPrice, localDelivery, category, condition, country)
        return if (assessment.isAllowedToPublish) null else assessment.detail
    }

    fun isLowStock(item: MarketItem): Boolean =
        item.status == "ACTIVE" && item.stock in 1..LOW_STOCK_THRESHOLD

    fun isSoldOut(item: MarketItem): Boolean =
        item.status == "SOLD_OUT" || item.stock <= 0

    fun itemRevenueUgx(item: MarketItem): Double =
        (item.priceUgx.coerceAtLeast(0.0) * item.soldCount.coerceAtLeast(0))

    fun computeSellerShopStats(
        myListings: List<MarketItem>,
        sellerOrders: List<MarketOrder>
    ): SellerShopStats {
        var activeCount = 0
        var pausedCount = 0
        var soldOutCount = 0
        var lowStockCount = 0
        var totalStockUnits = 0
        var totalUnitsSold = 0
        var catalogRevenueUgx = 0.0

        myListings.forEach { item ->
            totalStockUnits += item.stock.coerceAtLeast(0)
            totalUnitsSold += item.soldCount.coerceAtLeast(0)
            catalogRevenueUgx += itemRevenueUgx(item)
            when {
                isSoldOut(item) -> soldOutCount++
                item.status == "PAUSED" -> pausedCount++
                else -> {
                    activeCount++
                    if (isLowStock(item)) lowStockCount++
                }
            }
        }

        var awaitingPaymentOrders = 0
        var toShipOrders = 0
        var inTransitOrders = 0
        var deliveredOrders = 0
        var paidOrdersRevenueUgx = 0.0

        sellerOrders.forEach { order ->
            if (!order.isPaid) {
                awaitingPaymentOrders++
            } else {
                paidOrdersRevenueUgx += order.totalUgx.coerceAtLeast(0.0)
                when (order.deliveryStatus) {
                    "PAID_CONFIRMED", "PACKED" -> toShipOrders++
                    "IN_TRANSIT" -> inTransitOrders++
                    "DELIVERED" -> deliveredOrders++
                    else -> toShipOrders++
                }
            }
        }

        return SellerShopStats(
            totalProducts = myListings.size,
            activeCount = activeCount,
            pausedCount = pausedCount,
            soldOutCount = soldOutCount,
            lowStockCount = lowStockCount,
            totalStockUnits = totalStockUnits,
            totalUnitsSold = totalUnitsSold,
            grossRevenueUgx = maxOf(paidOrdersRevenueUgx, catalogRevenueUgx),
            totalOrders = sellerOrders.size,
            awaitingPaymentOrders = awaitingPaymentOrders,
            toShipOrders = toShipOrders,
            inTransitOrders = inTransitOrders,
            deliveredOrders = deliveredOrders
        )
    }

    fun filterSellerListings(
        myListings: List<MarketItem>,
        filter: SellerProductFilter,
        query: String = "",
        sort: SellerProductSort = SellerProductSort.NEWEST
    ): List<MarketItem> {
        val q = query.trim().lowercase()
        val matched = myListings.filter { item ->
            val filterOk = when (filter) {
                SellerProductFilter.ALL -> true
                SellerProductFilter.ACTIVE -> item.status == "ACTIVE" && item.stock > 0
                SellerProductFilter.LOW_STOCK -> isLowStock(item)
                SellerProductFilter.PAUSED -> item.status == "PAUSED" && item.stock > 0
                SellerProductFilter.SOLD_OUT -> isSoldOut(item)
            }
            val queryOk = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.category.lowercase().contains(q) ||
                item.location.lowercase().contains(q)
            filterOk && queryOk
        }
        return when (sort) {
            SellerProductSort.NEWEST -> matched.sortedByDescending { it.updatedAt.takeIf { ts -> ts > 0L } ?: it.createdAt }
            SellerProductSort.TOP_SELLERS -> matched.sortedWith(
                compareByDescending<MarketItem> { it.soldCount }
                    .thenByDescending { itemRevenueUgx(it) }
            )
            SellerProductSort.LOW_STOCK -> matched.sortedWith(
                compareBy<MarketItem> { it.stock.coerceAtLeast(0) }
                    .thenByDescending { it.soldCount }
            )
            SellerProductSort.HIGHEST_PRICE -> matched.sortedByDescending { it.priceUgx }
        }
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
            priceUgx = 1_590_000.0,
            originalPriceUgx = 1_850_000.0,
            deliveryFeeUgx = 0.0,
            estimatedDays = "Same-day",
            stock = 7,
            soldCount = 0,
            emoji = "📱",
            accentHex = "#00F0FF",
            imageUrl = com.example.storage.CloudflareR2Client.IPHONE_13_S3_URL,
            originCountryIso = "UG",
            originCurrency = "UGX",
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
            priceUgx = 1_180_000.0,
            originalPriceUgx = 1_420_000.0,
            deliveryFeeUgx = 0.0,
            estimatedDays = "Same-day",
            stock = 9,
            soldCount = 0,
            emoji = "📱",
            accentHex = "#38BDF8",
            imageUrl = com.example.storage.CloudflareR2Client.IPHONE_12_S3_URL,
            originCountryIso = "UG",
            originCurrency = "UGX",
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
            priceUgx = 2_950_000.0,
            originalPriceUgx = 3_450_000.0,
            deliveryFeeUgx = 0.0,
            estimatedDays = "Same-day",
            stock = 8,
            soldCount = 0,
            emoji = "📱",
            accentHex = "#00F0FF",
            originCountryIso = "UG",
            originCurrency = "UGX",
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
            priceUgx = 320_000.0,
            originalPriceUgx = 410_000.0,
            deliveryFeeUgx = 5_000.0,
            estimatedDays = "Same-day",
            stock = 14,
            soldCount = 0,
            emoji = "🎧",
            accentHex = "#8B5CF6",
            originCountryIso = "UG",
            originCurrency = "UGX",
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
            priceUgx = 220_000.0,
            originalPriceUgx = 280_000.0,
            deliveryFeeUgx = 0.0,
            estimatedDays = "1-2 days",
            stock = 12,
            soldCount = 0,
            emoji = "🎙️",
            accentHex = "#FF2D55",
            originCountryIso = "UG",
            originCurrency = "UGX",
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
            priceUgx = 145_000.0,
            originalPriceUgx = 185_000.0,
            deliveryFeeUgx = 5_000.0,
            estimatedDays = "1-2 days",
            stock = 20,
            soldCount = 0,
            emoji = "👟",
            accentHex = "#10B981",
            originCountryIso = "UG",
            originCurrency = "UGX",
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
            priceUgx = 820_000.0,
            originalPriceUgx = 980_000.0,
            deliveryFeeUgx = 8_000.0,
            estimatedDays = "1-2 days",
            stock = 6,
            soldCount = 0,
            emoji = "🔋",
            accentHex = "#F59E0B",
            originCountryIso = "UG",
            originCurrency = "UGX",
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
            priceUgx = 245_000.0,
            originalPriceUgx = 310_000.0,
            deliveryFeeUgx = 0.0,
            estimatedDays = "Same-day",
            stock = 10,
            soldCount = 0,
            emoji = "⌚",
            accentHex = "#38BDF8",
            originCountryIso = "UG",
            originCurrency = "UGX",
            status = "ACTIVE",
            createdAt = now - 100_000L,
            updatedAt = now - 100_000L
        ),
        MarketItem(
            id = "mkt_express_beauty_kit",
            sellerUid = EXPRESS_SELLER_UID,
            sellerWalletId = EXPRESS_WALLET_ID,
            sellerName = "GlowCare Uganda",
            sellerHandle = "@glowcare_ug",
            sellerPhone = "+256700000001",
            title = "Vitamin C & Shea Glow Skincare Kit",
            description = "Dermatologist-tested cleanser, brightening Vitamin C serum, and raw Ugandan shea moisturizer set.",
            category = "Beauty",
            condition = "Brand New",
            location = "Kampala • Oasis Mall",
            priceUgx = 52_000.0,
            originalPriceUgx = 68_000.0,
            deliveryFeeUgx = 0.0,
            estimatedDays = "Same-day",
            stock = 18,
            soldCount = 0,
            emoji = "✨",
            accentHex = "#EC4899",
            originCountryIso = "UG",
            originCurrency = "UGX",
            status = "ACTIVE",
            createdAt = now - 90_000L,
            updatedAt = now - 90_000L
        ),
        MarketItem(
            id = "mkt_express_motors_inflator",
            sellerUid = EXPRESS_SELLER_UID,
            sellerWalletId = EXPRESS_WALLET_ID,
            sellerName = "AutoGear East Africa",
            sellerHandle = "@autogear_ea",
            sellerPhone = "+256700000001",
            title = "150PSI Car Tire Inflator & Jump Starter",
            description = "Digital auto-stop tire pump, 12V emergency car battery jump starter, and SOS LED flashlight.",
            category = "Motors",
            condition = "Brand New",
            location = "Kampala • Industrial Area",
            priceUgx = 175_000.0,
            originalPriceUgx = 225_000.0,
            deliveryFeeUgx = 5_000.0,
            estimatedDays = "1-2 days",
            stock = 11,
            soldCount = 0,
            emoji = "🚗",
            accentHex = "#3B82F6",
            originCountryIso = "UG",
            originCurrency = "UGX",
            status = "ACTIVE",
            createdAt = now - 80_000L,
            updatedAt = now - 80_000L
        )
    )
}
