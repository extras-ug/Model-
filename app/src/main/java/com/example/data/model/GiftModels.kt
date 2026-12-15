package com.example.data.model

data class GiftWallet(
    val userId: String = "",
    val coinBalance: Long = 200L,
    val diamondsEarned: Long = 0L,
    val totalGiftsSent: Long = 0L,
    val totalGiftsReceived: Long = 0L,
    val totalCoinsSpent: Long = 0L,
    val updatedAt: Long = 0L
) {
    val estimatedDiamondUsd: Double
        get() = diamondsEarned * 0.01
}

data class GiftTransaction(
    val id: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val senderHandle: String = "",
    val recipientUid: String = "",
    val recipientName: String = "",
    val recipientHandle: String = "",
    val participantUids: List<String> = emptyList(),
    val giftId: String = "",
    val giftName: String = "",
    val giftEmoji: String = "",
    val giftTier: String = "CLASSIC", // CLASSIC, PREMIUM, LUXURY
    val accentHex: String = "#FF2D55",
    val quantity: Int = 1,
    val unitCoins: Int = 1,
    val totalCoins: Int = 1,
    val sourceType: String = "LIVE", // LIVE, REEL, STORY, CHAT
    val sourceId: String = "",
    val note: String = "",
    val createdAt: Long = 0L
)

data class GiftTarget(
    val recipientUid: String,
    val recipientName: String,
    val recipientHandle: String,
    val sourceType: String, // LIVE, REEL, STORY, CHAT
    val sourceId: String,
    val contextLabel: String = ""
)

data class GiftLeaderboardEntry(
    val senderUid: String,
    val senderName: String,
    val senderHandle: String,
    val totalCoins: Long,
    val giftsCount: Int,
    val topEmoji: String
)

data class CoinTopUpPack(
    val id: String,
    val coins: Int,
    val priceUsd: Double,
    val bonusLabel: String = "",
    val accentHex: String = "#F59E0B"
)

data class GiftBurstEvent(
    val id: String,
    val giftName: String,
    val giftEmoji: String,
    val giftTier: String,
    val quantity: Int,
    val totalCoins: Int,
    val senderName: String,
    val recipientName: String,
    val accentHex: String,
    val note: String = ""
)

enum class GiftTier(val label: String) {
    ALL("All"),
    CLASSIC("Classic"),
    PREMIUM("Premium"),
    LUXURY("Luxury")
}

object GiftCatalog {
    const val WELCOME_COINS: Long = 200L
    const val DIAMOND_TO_USD_RATE: Double = 0.01

    val comboQuantities = listOf(1, 5, 10, 25)

    val allGifts: List<LiveGiftOption> = listOf(
        // Classic (1 - 25 coins)
        LiveGiftOption("rose", "Rose", "🌹", 1, "#FF2D55", "CLASSIC"),
        LiveGiftOption("heart", "Heart Pop", "💖", 5, "#FF5E7E", "CLASSIC"),
        LiveGiftOption("fire", "Flame", "🔥", 10, "#F59E0B", "CLASSIC"),
        LiveGiftOption("coffee", "Espresso", "☕", 15, "#D97706", "CLASSIC"),
        LiveGiftOption("mic", "Golden Mic", "🎤", 25, "#00F0FF", "CLASSIC"),
        // Premium (50 - 150 coins)
        LiveGiftOption("rocket", "Rocket", "🚀", 50, "#8B5CF6", "PREMIUM"),
        LiveGiftOption("ring", "Diamond Ring", "💍", 75, "#38BDF8", "PREMIUM"),
        LiveGiftOption("crown", "Royal Crown", "👑", 100, "#FBBF24", "PREMIUM"),
        LiveGiftOption("trophy", "Star Trophy", "🏆", 150, "#F59E0B", "PREMIUM"),
        // Luxury (250 - 1000 coins)
        LiveGiftOption("sports_car", "Hyper Car", "🏎️", 250, "#EF4444", "LUXURY"),
        LiveGiftOption("yacht", "Super Yacht", "🛥️", 500, "#00F0FF", "LUXURY"),
        LiveGiftOption("galaxy", "Galaxy", "🌌", 1000, "#A855F7", "LUXURY")
    )

    val topUpPacks: List<CoinTopUpPack> = listOf(
        CoinTopUpPack("pack_100", 100, 1.00, "Starter", "#00F0FF"),
        CoinTopUpPack("pack_500", 500, 4.50, "Save 10%", "#10B981"),
        CoinTopUpPack("pack_1000", 1000, 8.50, "Popular", "#F59E0B"),
        CoinTopUpPack("pack_2500", 2500, 19.99, "Best Value", "#FF2D55")
    )
}
