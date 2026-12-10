package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.AdCampaignEntity
import com.example.data.local.AppDatabase
import com.example.data.local.BankAccountEntity
import com.example.data.local.BankTransactionEntity
import com.example.data.local.FollowingCreatorEntity
import com.example.data.local.LoanEntity
import com.example.data.local.ReelCommentEntity
import com.example.data.local.ReelEntity
import com.example.data.local.SavingsVaultEntity
import com.example.data.local.UserProfileEntity
import com.example.data.local.VibeReelDao
import com.example.data.model.AdCampaign
import com.example.data.model.BankAccount
import com.example.data.model.BankTransaction
import com.example.data.model.LoanRecord
import com.example.data.model.Reel
import com.example.data.model.ReelComment
import com.example.data.model.SavingsVault
import com.example.data.model.TransactionCategory
import com.example.data.model.UserProfile
import com.example.data.model.VibeReelCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToLong

class VibeReelRepository(
    private val dao: VibeReelDao
) {
    constructor(context: Context) : this(
        AppDatabase.getInstance(context).vibeReelDao()
    )

    fun observeUserProfile(userId: String = LOCAL_USER_ID): Flow<UserProfile?> =
        dao.observeUserProfile(userId).map { it?.toDomain() }

    fun observePublicReels(): Flow<List<Reel>> =
        dao.observePublicReels().map { entities -> entities.map { it.toDomain() } }

    fun observeMyReels(userId: String = LOCAL_USER_ID): Flow<List<Reel>> =
        dao.observeMyReels(userId).map { entities -> entities.map { it.toDomain() } }

    fun observeLikedReelIds(): Flow<Set<String>> =
        dao.observeLikedReelIds().map { it.toSet() }

    fun observeSavedReelIds(): Flow<Set<String>> =
        dao.observeSavedReelIds().map { it.toSet() }

    fun observeFollowingIds(): Flow<Set<String>> =
        dao.observeFollowingIds().map { it.toSet() }

    fun observeComments(reelId: String): Flow<List<ReelComment>> =
        dao.observeComments(reelId).map { entities -> entities.map { it.toDomain() } }

    fun observeBankAccount(): Flow<BankAccount?> =
        dao.observeBankAccount(PRIMARY_BANK_ACCOUNT_ID).map { it?.toDomain() }

    fun observeTransactions(): Flow<List<BankTransaction>> =
        dao.observeTransactions().map { entities -> entities.map { it.toDomain() } }

    fun observeSavingsVaults(): Flow<List<SavingsVault>> =
        dao.observeSavingsVaults().map { entities -> entities.map { it.toDomain() } }

    fun observeLoans(): Flow<List<LoanRecord>> =
        dao.observeLoans().map { entities -> entities.map { it.toDomain() } }

    fun observeAdCampaigns(): Flow<List<AdCampaign>> =
        dao.observeAdCampaigns().map { entities -> entities.map { it.toDomain() } }

    suspend fun ensureInitialData(): Result<Unit> {
        return try {
            val now = System.currentTimeMillis()
            if (dao.countUserProfile(LOCAL_USER_ID) == 0) {
                dao.upsertUserProfile(
                    UserProfileEntity(
                        userId = LOCAL_USER_ID,
                        handle = "@vibe_creator",
                        displayName = "Vibe Creator",
                        bio = "Creating short loops on VibeReel",
                        avatarUrl = null,
                        followersCount = 0L,
                        followingCount = 0L,
                        totalLikesCount = 0L,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }

            if (dao.countReels() == 0) {
                val starterCreators = listOf(
                    Triple("@kairo_lens", "Kairo V.", "#FF2D55"),
                    Triple("@nova_moves", "Nova Chen", "#00F0FF"),
                    Triple("@mira_audio", "Mira Studio", "#8B5CF6"),
                    Triple("@zane_cuts", "Zane Ortiz", "#10B981"),
                    Triple("@echo_frames", "Echo Motion", "#F59E0B"),
                    Triple("@lumen_clips", "Lumen Visuals", "#FF2D55")
                )
                val starterVideos = listOf(
                    Triple(
                        "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
                        "Chasing neon reflections after midnight. Shot handheld at 60fps #cinematography #vibe",
                        VibeReelCatalog.sounds[0].title
                    ),
                    Triple(
                        "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4",
                        "Packing light and catching the last train out of the city #travel #edit",
                        VibeReelCatalog.sounds[1].title
                    ),
                    Triple(
                        "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4",
                        "Timing every jump cut to the snare hit is pure therapy #music #vibe",
                        VibeReelCatalog.sounds[3].title
                    ),
                    Triple(
                        "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerJoy.mp4",
                        "Sunday studio ritual: warm light, lo-fi chords, zero rush #lifestyle #music",
                        VibeReelCatalog.sounds[2].title
                    ),
                    Triple(
                        "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerMeltdowns.mp4",
                        "Testing macro focus pulls on our portable rig #tech #cinematography",
                        VibeReelCatalog.sounds[0].title
                    ),
                    Triple(
                        "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/WeAreGoingOnBullrun.mp4",
                        "Coastline speed ramp from golden hour into twilight #travel #edit",
                        VibeReelCatalog.sounds[1].title
                    )
                )

                val starterEntities = starterVideos.mapIndexed { idx, videoTriple ->
                    val creator = starterCreators[idx]
                    val tags = Regex("#[a-zA-Z0-9_]+")
                        .findAll(videoTriple.second)
                        .map { it.value.lowercase() }
                        .distinct()
                        .take(8)
                        .toList()
                    val timestamp = now - (idx * 60_000L)
                    ReelEntity(
                        id = "starter_reel_${idx + 1}",
                        userId = "starter_creator_${idx + 1}",
                        creatorHandle = creator.first,
                        creatorName = creator.second,
                        creatorAvatarUrl = null,
                        videoUrl = videoTriple.first,
                        caption = videoTriple.second,
                        soundTitle = videoTriple.third,
                        hashtagsSerialized = tags.joinToString("|"),
                        accentColorHex = creator.third,
                        visibility = "public",
                        likesCount = (120L - idx * 14L).coerceAtLeast(12L),
                        commentsCount = 0L,
                        bookmarksCount = (24L - idx * 3L).coerceAtLeast(3L),
                        sharesCount = (8L - idx).coerceAtLeast(1L),
                        createdAt = timestamp,
                        updatedAt = timestamp
                    )
                }
                dao.insertReels(starterEntities)
            }

            if (dao.countBankAccounts() == 0) {
                dao.upsertBankAccount(
                    BankAccountEntity(
                        accountId = PRIMARY_BANK_ACCOUNT_ID,
                        accountNumber = "VR-4820-9914",
                        accountHolder = "Vibe Creator",
                        tierLabel = "Vibe Checking • Zero Fee",
                        balance = 2450.0,
                        currency = "USD",
                        cardFrozen = false,
                        virtualCardLast4 = "8419",
                        monthlySpendLimit = 5000.0,
                        updatedAt = now
                    )
                )
                dao.insertTransactions(
                    listOf(
                        BankTransactionEntity(
                            id = "tx_welcome_bonus",
                            title = "Creator Wallet Opening",
                            subtitle = "Zero-fee Vibe Checking credit",
                            category = TransactionCategory.DEPOSIT.name,
                            amount = 2000.0,
                            isCredit = true,
                            createdAt = now - 7_200_000L
                        ),
                        BankTransactionEntity(
                            id = "tx_creator_payout",
                            title = "Reel Views Royalty Payout",
                            subtitle = "Weekly Creator Fund bonus",
                            category = TransactionCategory.REWARD.name,
                            amount = 450.0,
                            isCredit = true,
                            createdAt = now - 3_600_000L
                        )
                    )
                )
            }

            if (dao.countSavingsVaults() == 0) {
                dao.insertSavingsVaults(
                    listOf(
                        SavingsVaultEntity(
                            id = "vault_studio_gear",
                            name = "Studio Camera & Audio",
                            targetAmount = 1500.0,
                            savedAmount = 640.0,
                            apyPercent = 6.5,
                            accentColorHex = "#00F0FF",
                            updatedAt = now - 1_800_000L
                        ),
                        SavingsVaultEntity(
                            id = "vault_emergency",
                            name = "Emergency Reserve",
                            targetAmount = 3000.0,
                            savedAmount = 1120.0,
                            apyPercent = 7.2,
                            accentColorHex = "#10B981",
                            updatedAt = now - 2_400_000L
                        )
                    )
                )
            }

            if (dao.countAdCampaigns() == 0) {
                dao.upsertAdCampaign(
                    AdCampaignEntity(
                        id = "ad_starter_1",
                        reelId = "starter_reel_1",
                        campaignTitle = "Midnight Neon Spotlight",
                        goal = "Views",
                        targetAudience = "#cinematography",
                        dailyBudget = 15.0,
                        totalBudget = 75.0,
                        impressions = 14820L,
                        clicks = 642L,
                        status = "ACTIVE",
                        createdAt = now - 5_400_000L,
                        updatedAt = now - 5_400_000L
                    )
                )
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        userId: String,
        displayName: String,
        handle: String,
        bio: String
    ): Result<Unit> {
        return try {
            val cleanName = displayName.trim().take(50)
            require(cleanName.isNotEmpty()) { "Display name cannot be empty" }
            val formattedHandle = handle.trim().let {
                if (it.startsWith("@")) it else "@$it"
            }.take(32)
            require(formattedHandle.length >= 2) { "Handle must be at least 2 characters" }
            val cleanBio = bio.trim().take(160)

            dao.updateUserProfile(
                userId = userId,
                displayName = cleanName,
                handle = formattedHandle,
                bio = cleanBio,
                updatedAt = System.currentTimeMillis()
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun publishReel(
        videoUrl: String,
        caption: String,
        soundTitle: String,
        hashtags: List<String>,
        accentColorHex: String,
        visibility: String,
        profile: UserProfile?
    ): Result<String> {
        return try {
            val cleanUrl = videoUrl.trim().take(1000)
            require(cleanUrl.isNotEmpty()) { "Please choose a video first." }
            val cleanCaption = caption.trim().take(300)
            val cleanSound = soundTitle.trim().ifBlank { "Original Sound" }.take(100)
            val cleanTags = hashtags
                .map { tag ->
                    val trimmed = tag.trim().lowercase()
                    if (trimmed.startsWith("#")) trimmed else "#$trimmed"
                }
                .filter { it.length > 1 }
                .distinct()
                .take(8)
            val safeVisibility = if (visibility == "private") "private" else "public"
            val handle = profile?.handle?.takeIf { it.length >= 2 } ?: "@vibe_creator"
            val name = profile?.displayName?.takeIf { it.isNotBlank() } ?: "Vibe Creator"
            val reelId = "reel_${UUID.randomUUID()}"
            val now = System.currentTimeMillis()

            dao.insertReel(
                ReelEntity(
                    id = reelId,
                    userId = LOCAL_USER_ID,
                    creatorHandle = handle.take(32),
                    creatorName = name.take(50),
                    creatorAvatarUrl = profile?.avatarUrl?.take(500),
                    videoUrl = cleanUrl,
                    caption = cleanCaption,
                    soundTitle = cleanSound,
                    hashtagsSerialized = cleanTags.joinToString("|"),
                    accentColorHex = accentColorHex.take(16),
                    visibility = safeVisibility,
                    likesCount = 0L,
                    commentsCount = 0L,
                    bookmarksCount = 0L,
                    sharesCount = 0L,
                    createdAt = now,
                    updatedAt = now
                )
            )
            Result.success(reelId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteReel(reelId: String): Result<Unit> {
        return try {
            require(reelId.isNotBlank()) { "Reel ID cannot be blank" }
            dao.deleteReelCascade(reelId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleLike(reel: Reel, currentlyLiked: Boolean): Result<Unit> {
        return try {
            require(reel.id.isNotBlank()) { "Reel ID cannot be blank" }
            dao.toggleLike(reel.id, currentlyLiked, System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleBookmark(reel: Reel, currentlySaved: Boolean): Result<Unit> {
        return try {
            require(reel.id.isNotBlank()) { "Reel ID cannot be blank" }
            dao.toggleBookmark(reel.id, currentlySaved, System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleFollow(
        targetKey: String,
        creatorHandle: String,
        currentlyFollowing: Boolean
    ): Result<Unit> {
        return try {
            val safeTargetKey = targetKey.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
            require(safeTargetKey.isNotBlank()) { "Target creator key must not be blank" }
            if (currentlyFollowing) {
                dao.deleteFollowing(safeTargetKey)
            } else {
                dao.insertFollowing(
                    FollowingCreatorEntity(
                        targetKey = safeTargetKey,
                        targetHandle = creatorHandle.take(32),
                        createdAt = System.currentTimeMillis()
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addComment(
        reel: Reel,
        text: String,
        profile: UserProfile?
    ): Result<Unit> {
        return try {
            require(reel.id.isNotBlank()) { "Reel ID cannot be blank" }
            val cleanText = text.trim().take(280)
            require(cleanText.isNotEmpty()) { "Comment cannot be empty" }
            val handle = profile?.handle?.takeIf { it.length >= 2 } ?: "@vibe_creator"
            val now = System.currentTimeMillis()

            dao.addCommentAndIncrement(
                comment = ReelCommentEntity(
                    id = "comment_${UUID.randomUUID()}",
                    reelId = reel.id,
                    userId = LOCAL_USER_ID,
                    authorHandle = handle.take(32),
                    authorAvatarUrl = profile?.avatarUrl?.take(500),
                    reelVisibility = reel.visibility,
                    text = cleanText,
                    createdAt = now
                ),
                now = now
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteComment(reel: Reel, commentId: String): Result<Unit> {
        return try {
            require(reel.id.isNotBlank() && commentId.isNotBlank()) { "IDs cannot be blank" }
            dao.deleteCommentAndDecrement(reel.id, commentId, System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordShare(reelId: String): Result<Unit> {
        return try {
            require(reelId.isNotBlank()) { "Reel ID cannot be blank" }
            dao.incrementSharesCount(reelId, System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Banking Operations ---

    suspend fun depositToBank(amount: Double, sourceLabel: String): Result<Unit> {
        return try {
            require(amount > 0.0) { "Amount must be greater than zero" }
            val rounded = roundCents(amount)
            val now = System.currentTimeMillis()
            dao.executeBankDeltaAndRecord(
                accountId = PRIMARY_BANK_ACCOUNT_ID,
                delta = rounded,
                transaction = BankTransactionEntity(
                    id = "tx_${UUID.randomUUID()}",
                    title = "Deposit Added",
                    subtitle = sourceLabel.trim().ifBlank { "Instant Top-Up" }.take(60),
                    category = TransactionCategory.DEPOSIT.name,
                    amount = rounded,
                    isCredit = true,
                    createdAt = now
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendBankTransfer(recipient: String, amount: Double, note: String): Result<Unit> {
        return try {
            val cleanRecipient = recipient.trim().take(50)
            require(cleanRecipient.isNotEmpty()) { "Enter recipient name or account" }
            require(amount > 0.0) { "Amount must be greater than zero" }
            val rounded = roundCents(amount)
            val account = dao.getBankAccount(PRIMARY_BANK_ACCOUNT_ID)
                ?: return Result.failure(IllegalStateException("Bank account unavailable"))
            require(account.balance >= rounded) { "Insufficient bank balance" }

            val now = System.currentTimeMillis()
            dao.executeBankDeltaAndRecord(
                accountId = PRIMARY_BANK_ACCOUNT_ID,
                delta = -rounded,
                transaction = BankTransactionEntity(
                    id = "tx_${UUID.randomUUID()}",
                    title = "Sent to $cleanRecipient",
                    subtitle = note.trim().ifBlank { "Instant Bank Transfer" }.take(60),
                    category = TransactionCategory.TRANSFER.name,
                    amount = rounded,
                    isCredit = false,
                    createdAt = now
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun payServiceBill(serviceName: String, reference: String, amount: Double): Result<Unit> {
        return try {
            val cleanService = serviceName.trim().take(48)
            val cleanRef = reference.trim().take(48)
            require(cleanService.isNotEmpty() && cleanRef.isNotEmpty()) { "Enter service details" }
            require(amount > 0.0) { "Amount must be greater than zero" }
            val rounded = roundCents(amount)
            val account = dao.getBankAccount(PRIMARY_BANK_ACCOUNT_ID)
                ?: return Result.failure(IllegalStateException("Bank account unavailable"))
            require(!account.cardFrozen) { "Your card & payments are frozen. Unfreeze card first." }
            require(account.balance >= rounded) { "Insufficient bank balance" }

            val now = System.currentTimeMillis()
            dao.executeBankDeltaAndRecord(
                accountId = PRIMARY_BANK_ACCOUNT_ID,
                delta = -rounded,
                transaction = BankTransactionEntity(
                    id = "tx_${UUID.randomUUID()}",
                    title = cleanService,
                    subtitle = "Ref: $cleanRef",
                    category = TransactionCategory.UTILITY.name,
                    amount = rounded,
                    isCredit = false,
                    createdAt = now
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun claimCreatorEarnings(totalLikes: Long): Result<Double> {
        return try {
            val bonus = roundCents((totalLikes.coerceAtLeast(10L) * 0.35).coerceIn(12.0, 250.0))
            val now = System.currentTimeMillis()
            dao.executeBankDeltaAndRecord(
                accountId = PRIMARY_BANK_ACCOUNT_ID,
                delta = bonus,
                transaction = BankTransactionEntity(
                    id = "tx_${UUID.randomUUID()}",
                    title = "Creator Rewards Claimed",
                    subtitle = "Monetization payout from reel engagement",
                    category = TransactionCategory.REWARD.name,
                    amount = bonus,
                    isCredit = true,
                    createdAt = now
                )
            )
            Result.success(bonus)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleCardFrozen(): Result<Boolean> {
        return try {
            val account = dao.getBankAccount(PRIMARY_BANK_ACCOUNT_ID)
                ?: return Result.failure(IllegalStateException("Account not found"))
            val next = !account.cardFrozen
            dao.setCardFrozen(PRIMARY_BANK_ACCOUNT_ID, next, System.currentTimeMillis())
            Result.success(next)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateCardSpendLimit(limit: Double): Result<Unit> {
        return try {
            require(limit in 100.0..25000.0) { "Limit must be between $100 and $25,000" }
            dao.setCardSpendLimit(PRIMARY_BANK_ACCOUNT_ID, roundCents(limit), System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Savings Vault Operations ---

    suspend fun createSavingsVault(
        name: String,
        targetAmount: Double,
        initialDeposit: Double,
        apyPercent: Double,
        accentColorHex: String
    ): Result<Unit> {
        return try {
            val cleanName = name.trim().take(48)
            require(cleanName.isNotEmpty()) { "Enter a savings goal name" }
            require(targetAmount > 0.0) { "Target amount must be greater than zero" }
            val roundedDeposit = roundCents(initialDeposit.coerceAtLeast(0.0))
            val account = dao.getBankAccount(PRIMARY_BANK_ACCOUNT_ID)
                ?: return Result.failure(IllegalStateException("Bank account unavailable"))
            require(account.balance >= roundedDeposit) { "Insufficient bank balance for initial deposit" }

            val now = System.currentTimeMillis()
            val vaultId = "vault_${UUID.randomUUID()}"
            dao.upsertSavingsVault(
                SavingsVaultEntity(
                    id = vaultId,
                    name = cleanName,
                    targetAmount = roundCents(targetAmount),
                    savedAmount = 0.0,
                    apyPercent = apyPercent,
                    accentColorHex = accentColorHex,
                    updatedAt = now
                )
            )
            if (roundedDeposit > 0.0) {
                dao.transferBetweenBankAndVault(
                    accountId = PRIMARY_BANK_ACCOUNT_ID,
                    vaultId = vaultId,
                    vaultDelta = roundedDeposit,
                    transaction = BankTransactionEntity(
                        id = "tx_${UUID.randomUUID()}",
                        title = "Saved to $cleanName",
                        subtitle = "Initial vault deposit (${apyPercent}% APY)",
                        category = TransactionCategory.SAVINGS.name,
                        amount = roundedDeposit,
                        isCredit = false,
                        createdAt = now
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun depositToSavingsVault(vault: SavingsVault, amount: Double): Result<Unit> {
        return try {
            require(amount > 0.0) { "Amount must be greater than zero" }
            val rounded = roundCents(amount)
            val account = dao.getBankAccount(PRIMARY_BANK_ACCOUNT_ID)
                ?: return Result.failure(IllegalStateException("Bank account unavailable"))
            require(account.balance >= rounded) { "Insufficient bank balance" }

            val now = System.currentTimeMillis()
            dao.transferBetweenBankAndVault(
                accountId = PRIMARY_BANK_ACCOUNT_ID,
                vaultId = vault.id,
                vaultDelta = rounded,
                transaction = BankTransactionEntity(
                    id = "tx_${UUID.randomUUID()}",
                    title = "Saved to ${vault.name}",
                    subtitle = "${vault.apyPercent}% APY Vault transfer",
                    category = TransactionCategory.SAVINGS.name,
                    amount = rounded,
                    isCredit = false,
                    createdAt = now
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun withdrawFromSavingsVault(vault: SavingsVault, amount: Double): Result<Unit> {
        return try {
            require(amount > 0.0) { "Amount must be greater than zero" }
            val rounded = roundCents(amount)
            val existing = dao.getSavingsVault(vault.id)
                ?: return Result.failure(IllegalStateException("Vault not found"))
            require(existing.savedAmount >= rounded) { "Insufficient balance in ${vault.name}" }

            val now = System.currentTimeMillis()
            dao.transferBetweenBankAndVault(
                accountId = PRIMARY_BANK_ACCOUNT_ID,
                vaultId = vault.id,
                vaultDelta = -rounded,
                transaction = BankTransactionEntity(
                    id = "tx_${UUID.randomUUID()}",
                    title = "Withdrew from ${vault.name}",
                    subtitle = "Transferred back to Vibe Checking",
                    category = TransactionCategory.SAVINGS.name,
                    amount = rounded,
                    isCredit = true,
                    createdAt = now
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun claimVaultInterest(vault: SavingsVault): Result<Double> {
        return try {
            val interest = roundCents((vault.savedAmount * (vault.apyPercent / 100.0) / 12.0).coerceAtLeast(1.25))
            val now = System.currentTimeMillis()
            dao.adjustVaultBalance(vault.id, interest, now)
            dao.insertTransaction(
                BankTransactionEntity(
                    id = "tx_${UUID.randomUUID()}",
                    title = "Interest Earned: ${vault.name}",
                    subtitle = "${vault.apyPercent}% APY monthly yield",
                    category = TransactionCategory.REWARD.name,
                    amount = interest,
                    isCredit = true,
                    createdAt = now
                )
            )
            Result.success(interest)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Loan Operations ---

    suspend fun applyForLoan(
        purpose: String,
        amount: Double,
        termMonths: Int
    ): Result<Unit> {
        return try {
            val cleanPurpose = purpose.trim().take(60).ifBlank { "Creator Growth Loan" }
            require(amount in 50.0..5000.0) { "Loan amount must be between $50 and $5,000" }
            require(termMonths in listOf(3, 6, 12)) { "Choose 3, 6, or 12 months" }

            val roundedPrincipal = roundCents(amount)
            val apr = when (termMonths) {
                3 -> 6.9
                6 -> 8.5
                else -> 10.2
            }
            val totalRepayable = roundCents(roundedPrincipal * (1.0 + (apr / 100.0) * (termMonths / 12.0)))
            val monthlyPayment = roundCents(totalRepayable / termMonths)
            val now = System.currentTimeMillis()

            dao.disburseLoan(
                accountId = PRIMARY_BANK_ACCOUNT_ID,
                loan = LoanEntity(
                    id = "loan_${UUID.randomUUID()}",
                    purpose = cleanPurpose,
                    principalAmount = roundedPrincipal,
                    remainingAmount = totalRepayable,
                    aprPercent = apr,
                    termMonths = termMonths,
                    monthlyPayment = monthlyPayment,
                    status = "ACTIVE",
                    createdAt = now,
                    updatedAt = now
                ),
                transaction = BankTransactionEntity(
                    id = "tx_${UUID.randomUUID()}",
                    title = "Loan Disbursed: $cleanPurpose",
                    subtitle = "$termMonths mo @ $apr% APR • Credited to Bank",
                    category = TransactionCategory.LOAN.name,
                    amount = roundedPrincipal,
                    isCredit = true,
                    createdAt = now
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun repayLoan(loan: LoanRecord, amount: Double): Result<Unit> {
        return try {
            require(loan.status == "ACTIVE" && loan.remainingAmount > 0.0) { "Loan is already paid off" }
            require(amount > 0.0) { "Repayment amount must be positive" }
            val payment = roundCents(amount.coerceAtMost(loan.remainingAmount))
            val account = dao.getBankAccount(PRIMARY_BANK_ACCOUNT_ID)
                ?: return Result.failure(IllegalStateException("Bank account unavailable"))
            require(account.balance >= payment) { "Insufficient bank balance for repayment" }

            val newRemaining = roundCents((loan.remainingAmount - payment).coerceAtLeast(0.0))
            val newStatus = if (newRemaining <= 0.01) "PAID" else "ACTIVE"
            val now = System.currentTimeMillis()

            dao.repayLoan(
                accountId = PRIMARY_BANK_ACCOUNT_ID,
                loanId = loan.id,
                paymentAmount = payment,
                newRemaining = if (newStatus == "PAID") 0.0 else newRemaining,
                newStatus = newStatus,
                transaction = BankTransactionEntity(
                    id = "tx_${UUID.randomUUID()}",
                    title = "Loan Repayment: ${loan.purpose}",
                    subtitle = if (newStatus == "PAID") "Paid in full" else "Remaining: $${"%.2f".format(newRemaining)}",
                    category = TransactionCategory.LOAN.name,
                    amount = payment,
                    isCredit = false,
                    createdAt = now
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Ad Campaign Operations ---

    suspend fun launchAdCampaign(
        reelId: String,
        campaignTitle: String,
        goal: String,
        targetAudience: String,
        dailyBudget: Double,
        durationDays: Int
    ): Result<Unit> {
        return try {
            require(reelId.isNotBlank()) { "Select a reel to promote" }
            val cleanTitle = campaignTitle.trim().take(60).ifBlank { "Reel Boost Campaign" }
            require(dailyBudget in 5.0..500.0) { "Daily budget must be between $5 and $500" }
            require(durationDays in 1..30) { "Duration must be between 1 and 30 days" }

            val totalBudget = roundCents(dailyBudget * durationDays)
            val account = dao.getBankAccount(PRIMARY_BANK_ACCOUNT_ID)
                ?: return Result.failure(IllegalStateException("Bank account unavailable"))
            require(account.balance >= totalBudget) {
                "Insufficient bank balance (needs $${"%.2f".format(totalBudget)})"
            }

            val now = System.currentTimeMillis()
            val initialImpressions = (dailyBudget * 420).toLong().coerceAtLeast(600L)
            val initialClicks = (initialImpressions * 0.042).toLong().coerceAtLeast(18L)

            dao.launchAdCampaign(
                accountId = PRIMARY_BANK_ACCOUNT_ID,
                campaign = AdCampaignEntity(
                    id = "ad_${UUID.randomUUID()}",
                    reelId = reelId,
                    campaignTitle = cleanTitle,
                    goal = goal,
                    targetAudience = targetAudience.trim().ifBlank { "#vibe" },
                    dailyBudget = roundCents(dailyBudget),
                    totalBudget = totalBudget,
                    impressions = initialImpressions,
                    clicks = initialClicks,
                    status = "ACTIVE",
                    createdAt = now,
                    updatedAt = now
                ),
                transaction = BankTransactionEntity(
                    id = "tx_${UUID.randomUUID()}",
                    title = "Ad Boost: $cleanTitle",
                    subtitle = "$durationDays days • $goal • ${targetAudience.ifBlank { "#vibe" }}",
                    category = TransactionCategory.AD_SPEND.name,
                    amount = totalBudget,
                    isCredit = false,
                    createdAt = now
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleAdCampaignStatus(campaign: AdCampaign): Result<Unit> {
        return try {
            val existing = dao.getAdCampaign(campaign.id)
                ?: return Result.failure(IllegalStateException("Campaign not found"))
            val nextStatus = if (existing.status == "ACTIVE") "PAUSED" else "ACTIVE"
            dao.upsertAdCampaign(
                existing.copy(
                    status = nextStatus,
                    updatedAt = System.currentTimeMillis()
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun boostAdPerformance(campaign: AdCampaign): Result<Unit> {
        return try {
            val existing = dao.getAdCampaign(campaign.id)
                ?: return Result.failure(IllegalStateException("Campaign not found"))
            val addedImpressions = (existing.dailyBudget * 180).toLong().coerceAtLeast(450L)
            val addedClicks = (addedImpressions * 0.045).toLong().coerceAtLeast(12L)
            dao.upsertAdCampaign(
                existing.copy(
                    impressions = existing.impressions + addedImpressions,
                    clicks = existing.clicks + addedClicks,
                    updatedAt = System.currentTimeMillis()
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun copyPickedVideoToInternalStorage(context: Context, sourceUri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val dir = File(context.filesDir, "reels")
                if (!dir.exists()) dir.mkdirs()
                val destFile = File(dir, "reel_${UUID.randomUUID()}.mp4")
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    destFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                } ?: return@withContext Result.failure(IllegalStateException("Unable to read selected video"))
                Result.success(Uri.fromFile(destFile).toString())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun roundCents(value: Double): Double = (value * 100.0).roundToLong() / 100.0

    companion object {
        const val LOCAL_USER_ID = "local_user"
        const val PRIMARY_BANK_ACCOUNT_ID = "primary_wallet"
    }
}
