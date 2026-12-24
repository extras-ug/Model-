package com.example.data.repository

import com.example.data.model.AdCampaign
import com.example.data.model.AppNotification
import com.example.data.model.BankAccount
import com.example.data.model.BankTransaction
import com.example.data.model.CallAudioClip
import com.example.data.model.CallSession
import com.example.data.model.ChatConversation
import com.example.data.model.ChatMessage
import com.example.data.model.LibraryVideoClip
import com.example.data.model.LoanRecord
import com.example.data.model.NotificationType
import com.example.data.model.PersonAccount
import com.example.data.model.Reel
import com.example.data.model.ReelComment
import com.example.data.model.SavedContact
import com.example.data.model.SavedMoleculeRecord
import com.example.data.model.SavingsVault
import com.example.data.model.SoundTrack
import com.example.data.model.StudioCatalogConfig
import com.example.data.model.TechProjectRecord
import com.example.data.model.TechProjectType
import com.example.data.model.TransactionCategory
import com.example.data.model.CountryCurrencyHelper
import com.example.data.model.LabServiceTier
import com.example.data.model.UserLookupEntry
import com.example.data.model.UserProfile
import com.example.data.model.VibeReelCatalog
import com.example.payments.ObPayClient
import com.example.payments.ObPayPurpose
import com.example.science.ChemElementSpec
import com.example.science.ElijahScienceClient
import com.example.science.MoleculeAnalysis
import com.example.science.MoleculeGraph
import com.example.studio.ArchitectureRoom
import com.example.studio.StudioExportRecord
import java.io.File
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlin.math.roundToLong

/**
 * In-memory local session store used only when the user explicitly selects
 * "Use Without Login (Guest Mode)". Never accesses Cloud Firestore.
 * Mirrors the exact single-Treasury economy and database catalog shapes.
 */
class GuestLocalStore {
    private val now = System.currentTimeMillis()

    private val _userProfile = MutableStateFlow<UserProfile?>(
        UserProfile(
            userId = GUEST_USER_ID,
            handle = "",
            displayName = "Guest Creator",
            bio = "Using ZR AH locally without login • Sign in with Google anytime to sync",
            avatarUrl = null,
            followersCount = 0L,
            followingCount = 0L,
            totalLikesCount = 0L,
            createdAt = now,
            updatedAt = now
        )
    )

    private val _allReels = MutableStateFlow(buildStarterReels(now))
    private val _likedIds = MutableStateFlow<Set<String>>(emptySet())
    private val _savedIds = MutableStateFlow<Set<String>>(emptySet())
    private val _followingIds = MutableStateFlow<Set<String>>(emptySet())
    private val _commentsByReel = MutableStateFlow<Map<String, List<ReelComment>>>(emptyMap())
    private val _notifications = MutableStateFlow<List<AppNotification>>(
        listOf(
            AppNotification(
                id = "guest_notif_welcome",
                userId = GUEST_USER_ID,
                senderId = VibeReelRepository.TREASURY_UID,
                senderName = "ZR AH",
                senderHandle = "@zr",
                type = NotificationType.DISBURSEMENT,
                title = "Welcome to ZR AH",
                body = "Your wallet starts at $0.00. Only verified VIP accounts start with a funded balance. Sign in with Google to receive funds or chat with real users.",
                isRead = false,
                createdAt = now
            )
        )
    )
    private val _conversations = MutableStateFlow<List<ChatConversation>>(emptyList())
    private val _messagesByConv = MutableStateFlow<Map<String, List<ChatMessage>>>(emptyMap())
    private val _calls = MutableStateFlow<List<CallSession>>(emptyList())
    private val _callClipsByCall = MutableStateFlow<Map<String, List<CallAudioClip>>>(emptyMap())
    private val _contacts = MutableStateFlow<List<SavedContact>>(emptyList())
    private val _myLookupPhone = MutableStateFlow("")
    private val _userLookup = MutableStateFlow<List<UserLookupEntry>>(
        UserLookupHelper.buildEntriesForUser(
            uid = GUEST_USER_ID,
            displayName = "Guest Creator",
            handle = "",
            accountNumber = "",
            phoneNumber = "",
            updatedAt = now
        )
    )

    // Single Treasury ($1,000,000 reserve) + Guest Wallet starting strictly at $0.00
    private val _wallets = MutableStateFlow(
        listOf(
            PersonAccount(
                id = VibeReelRepository.TREASURY_ACCOUNT_ID,
                ownerUid = VibeReelRepository.TREASURY_UID,
                name = "Central Treasury",
                handle = "@central_treasury",
                accountNumber = VibeReelRepository.TREASURY_ACCOUNT_NUMBER,
                balance = VibeReelRepository.TREASURY_INITIAL_RESERVE,
                accentColorHex = "#F59E0B",
                isOwner = false,
                isTreasury = true,
                cardFrozen = false,
                virtualCardLast4 = "0001",
                monthlySpendLimit = 25000.0,
                createdAt = now,
                updatedAt = now
            ),
            PersonAccount(
                id = GUEST_USER_ID,
                ownerUid = GUEST_USER_ID,
                name = "Guest Creator",
                handle = "",
                accountNumber = "",
                balance = 0.0,
                currency = "USD",
                accentColorHex = "#FF2D55",
                isOwner = true,
                isTreasury = false,
                cardFrozen = false,
                virtualCardLast4 = "0000",
                monthlySpendLimit = 5000.0,
                createdAt = now + 1,
                updatedAt = now + 1
            ),
            PersonAccount(
                id = VibeReelRepository.VIP_UGX_ACCOUNT_ID,
                ownerUid = VibeReelRepository.VIP_UGX_OWNER_UID,
                name = VibeReelRepository.VIP_UGX_NAME,
                handle = "@vip_ugx",
                accountNumber = VibeReelRepository.VIP_UGX_ACCOUNT_NUMBER,
                balance = VibeReelRepository.VIP_UGX_STARTING_BALANCE,
                currency = VibeReelRepository.VIP_UGX_CURRENCY,
                accentColorHex = "#F59E0B",
                isOwner = false,
                isTreasury = false,
                cardFrozen = false,
                virtualCardLast4 = "4216",
                monthlySpendLimit = 100_000_000.0,
                createdAt = now + 2,
                updatedAt = now + 2
            )
        )
    )

    private val _transactions = MutableStateFlow<List<BankTransaction>>(emptyList())

    private val _vaults = MutableStateFlow<List<SavingsVault>>(emptyList())
    private val _loans = MutableStateFlow<List<LoanRecord>>(emptyList())
    private val _adCampaigns = MutableStateFlow(buildStarterAds(now))
    private val _studioExports = MutableStateFlow<List<StudioExportRecord>>(emptyList())
    private val _archProject = MutableStateFlow<Triple<String, Float, Pair<Float, List<ArchitectureRoom>>>?>(null)
    private val _savedMolecules = MutableStateFlow<List<SavedMoleculeRecord>>(emptyList())
    private val _techProjects = MutableStateFlow<List<TechProjectRecord>>(emptyList())

    private val _sounds = MutableStateFlow(VibeReelCatalog.sounds)
    private val _libraryClips = MutableStateFlow(VibeReelCatalog.libraryVideoClips)
    private val _hashtags = MutableStateFlow(VibeReelCatalog.trendingHashtags)
    private val _scienceElements = MutableStateFlow(ElijahScienceClient.defaultElements)
    private val _sciencePresets = MutableStateFlow(ElijahScienceClient.defaultPresets)
    private val _studioPresets = MutableStateFlow(StudioCatalogConfig())

    fun observeUserProfile(): Flow<UserProfile?> = _userProfile.asStateFlow()

    fun observePublicReels(): Flow<List<Reel>> = _allReels.map { list ->
        list.filter { it.visibility == "public" }.sortedByDescending { it.createdAt }
    }

    fun observeMyReels(): Flow<List<Reel>> = _allReels.map { list ->
        list.filter { it.userId == GUEST_USER_ID && !it.id.startsWith("starter_reel_") }
            .sortedByDescending { it.createdAt }
    }

    fun observeLikedReelIds(): Flow<Set<String>> = _likedIds.asStateFlow()
    fun observeSavedReelIds(): Flow<Set<String>> = _savedIds.asStateFlow()
    fun observeFollowingIds(): Flow<Set<String>> = _followingIds.asStateFlow()

    fun observeComments(reelId: String): Flow<List<ReelComment>> = _commentsByReel.map { map ->
        map[reelId].orEmpty().sortedBy { it.createdAt }
    }

    fun observeBankAccount(): Flow<BankAccount?> = _wallets.map { list ->
        list.firstOrNull { it.id == GUEST_USER_ID }?.let { w ->
            BankAccount(
                accountId = w.id,
                accountNumber = w.accountNumber,
                accountHolder = w.name,
                tierLabel = "Checking • Guest Mode",
                balance = w.balance,
                currency = w.currency,
                isTreasury = false,
                cardFrozen = w.cardFrozen,
                virtualCardLast4 = w.virtualCardLast4,
                monthlySpendLimit = w.monthlySpendLimit,
                updatedAt = w.updatedAt
            )
        }
    }

    fun observePeople(): Flow<List<PersonAccount>> = _wallets.map { list ->
        list.filter { wallet ->
            !wallet.isTreasury && wallet.isOwner
        }.sortedWith(
            compareByDescending<PersonAccount> { it.isOwner }
                .thenBy { it.createdAt }
        )
    }

    fun observeTransactions(): Flow<List<BankTransaction>> = _transactions.map { list ->
        list.map { tx ->
            tx.copy(
                personId = GUEST_USER_ID,
                isCredit = tx.toAccountId == GUEST_USER_ID
            )
        }.sortedByDescending { it.createdAt }
    }

    fun observeTransactionsForPerson(accountId: String): Flow<List<BankTransaction>> = _transactions.map { list ->
        list.filter {
            it.fromAccountId == accountId ||
                it.toAccountId == accountId ||
                (accountId == GUEST_USER_ID && (it.fromAccountId.startsWith("vault_") || it.toAccountId.startsWith("vault_")))
        }.map { tx ->
            tx.copy(
                personId = accountId,
                isCredit = tx.toAccountId == accountId
            )
        }.sortedByDescending { it.createdAt }
    }

    fun observeSavingsVaults(): Flow<List<SavingsVault>> = _vaults.map { list ->
        list.sortedByDescending { it.updatedAt }
    }

    fun observeLoans(): Flow<List<LoanRecord>> = _loans.map { list ->
        list.sortedByDescending { it.createdAt }
    }

    fun observeAdCampaigns(): Flow<List<AdCampaign>> = _adCampaigns.map { list ->
        list.sortedByDescending { it.createdAt }
    }

    fun observeStudioExports(): Flow<List<StudioExportRecord>> = _studioExports.map { list ->
        list.sortedByDescending { it.createdAt }
    }

    fun observeArchitectureProject(): Flow<Triple<String, Float, Pair<Float, List<ArchitectureRoom>>>?> =
        _archProject.asStateFlow()

    fun observeSavedMolecules(): Flow<List<SavedMoleculeRecord>> = _savedMolecules.map { list ->
        list.sortedByDescending { it.updatedAt }
    }

    fun observeTechProjects(): Flow<List<TechProjectRecord>> = _techProjects.map { list ->
        list.sortedByDescending { it.updatedAt }
    }

    fun observeSounds(): Flow<List<SoundTrack>> = _sounds.asStateFlow()
    fun observeLibraryClips(): Flow<List<LibraryVideoClip>> = _libraryClips.asStateFlow()
    fun observeTrendingHashtags(): Flow<List<String>> = _hashtags.asStateFlow()
    fun observeScienceElements(): Flow<List<ChemElementSpec>> = _scienceElements.asStateFlow()
    fun observeSciencePresets(): Flow<List<MoleculeGraph>> = _sciencePresets.asStateFlow()
    fun observeStudioPresets(): Flow<StudioCatalogConfig> = _studioPresets.asStateFlow()

    fun updateUserProfile(displayName: String, handle: String, bio: String): Result<Unit> {
        val cleanName = displayName.trim().take(50)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Display name cannot be empty"))
        val formattedHandle = handle.trim().let { if (it.startsWith("@")) it else "@$it" }.take(32)
        if (formattedHandle.length < 2) return Result.failure(IllegalArgumentException("Handle must be at least 2 characters"))
        val cleanBio = bio.trim().take(160)
        val ts = System.currentTimeMillis()
        _userProfile.update { cur ->
            (cur ?: UserProfile(userId = GUEST_USER_ID)).copy(
                displayName = cleanName,
                handle = formattedHandle,
                bio = cleanBio,
                updatedAt = ts
            )
        }
        _wallets.update { list ->
            list.map { if (it.id == GUEST_USER_ID) it.copy(name = cleanName, handle = formattedHandle, updatedAt = ts) else it }
        }
        syncGuestLookup(ts)
        return Result.success(Unit)
    }

    fun updateUserAvatar(avatarDataUrl: String): Result<Unit> {
        val clean = avatarDataUrl.trim()
        val ts = System.currentTimeMillis()
        _userProfile.update { cur ->
            (cur ?: UserProfile(userId = GUEST_USER_ID)).copy(
                avatarUrl = clean.ifBlank { null },
                updatedAt = ts
            )
        }
        return Result.success(Unit)
    }

    fun publishReel(
        videoUrl: String,
        caption: String,
        soundTitle: String,
        hashtags: List<String>,
        accentColorHex: String,
        visibility: String,
        profile: UserProfile?,
        mediaType: String = "VIDEO",
        imageDataBase64: String = ""
    ): Result<String> {
        val isImage = mediaType.equals("IMAGE", ignoreCase = true) || imageDataBase64.isNotBlank()
        val cleanUrl = if (isImage) "" else videoUrl.trim().take(1000)
        val cleanImage = if (isImage) imageDataBase64.trim() else ""
        if (!isImage && cleanUrl.isEmpty()) return Result.failure(IllegalArgumentException("Please choose a video first."))
        if (isImage && cleanImage.isEmpty()) return Result.failure(IllegalArgumentException("Please choose an image first."))
        val cleanTags = hashtags
            .map { tag ->
                val trimmed = tag.trim().lowercase()
                if (trimmed.startsWith("#")) trimmed else "#$trimmed"
            }
            .filter { it.length in 2..32 }
            .distinct()
            .take(8)
        val ts = System.currentTimeMillis()
        val reelId = "reel_${UUID.randomUUID()}"
        val reel = Reel(
            id = reelId,
            userId = GUEST_USER_ID,
            creatorHandle = profile?.handle?.takeIf { it.length in 2..32 } ?: "@guest",
            creatorName = profile?.displayName?.takeIf { it.isNotBlank() }?.take(50) ?: "Guest Creator",
            creatorAvatarUrl = ImageUploadHelper.sanitizeEmbeddedAvatar(profile?.avatarUrl),
            videoUrl = cleanUrl,
            mediaType = if (isImage) "IMAGE" else "VIDEO",
            imageDataBase64 = cleanImage,
            caption = caption.trim().take(300),
            soundTitle = soundTitle.trim().ifBlank { "Original Sound" }.take(100),
            hashtags = cleanTags,
            accentColorHex = accentColorHex.take(16).ifBlank { "#FF2D55" },
            visibility = if (visibility == "private") "private" else "public",
            createdAt = ts,
            updatedAt = ts
        )
        _allReels.update { listOf(reel) + it }
        return Result.success(reelId)
    }

    fun deleteReel(reelId: String): Result<Unit> {
        _allReels.update { list -> list.filterNot { it.id == reelId } }
        return Result.success(Unit)
    }

    fun toggleLike(reel: Reel): Result<Unit> {
        val wasLiked = _likedIds.value.contains(reel.id)
        _likedIds.update { if (wasLiked) it - reel.id else it + reel.id }
        _allReels.update { list ->
            list.map { item ->
                if (item.id == reel.id) {
                    val delta = if (wasLiked) -1L else 1L
                    item.copy(likesCount = (item.likesCount + delta).coerceAtLeast(0L))
                } else item
            }
        }
        return Result.success(Unit)
    }

    fun toggleBookmark(reel: Reel): Result<Unit> {
        val wasSaved = _savedIds.value.contains(reel.id)
        _savedIds.update { if (wasSaved) it - reel.id else it + reel.id }
        _allReels.update { list ->
            list.map { item ->
                if (item.id == reel.id) {
                    val delta = if (wasSaved) -1L else 1L
                    item.copy(bookmarksCount = (item.bookmarksCount + delta).coerceAtLeast(0L))
                } else item
            }
        }
        return Result.success(Unit)
    }

    fun toggleFollow(targetKey: String, currentlyFollowing: Boolean): Result<Unit> {
        val safeKey = targetKey.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        _followingIds.update { if (currentlyFollowing) it - safeKey else it + safeKey }
        return Result.success(Unit)
    }

    fun addComment(reel: Reel, text: String, profile: UserProfile?): Result<Unit> {
        val cleanText = text.trim().take(280)
        if (cleanText.isEmpty()) return Result.failure(IllegalArgumentException("Comment cannot be empty"))
        val comment = ReelComment(
            id = "comment_${UUID.randomUUID()}",
            userId = GUEST_USER_ID,
            authorHandle = profile?.handle?.takeIf { it.length in 2..32 } ?: "@guest",
            authorAvatarUrl = profile?.avatarUrl,
            reelVisibility = reel.visibility,
            text = cleanText,
            createdAt = System.currentTimeMillis()
        )
        _commentsByReel.update { map ->
            map + (reel.id to (map[reel.id].orEmpty() + comment))
        }
        _allReels.update { list ->
            list.map { if (it.id == reel.id) it.copy(commentsCount = it.commentsCount + 1L) else it }
        }
        return Result.success(Unit)
    }

    fun deleteComment(reel: Reel, commentId: String): Result<Unit> {
        var removed = false
        _commentsByReel.update { map ->
            val current = map[reel.id].orEmpty()
            val next = current.filterNot { it.id == commentId }
            removed = next.size != current.size
            map + (reel.id to next)
        }
        if (removed) {
            _allReels.update { list ->
                list.map {
                    if (it.id == reel.id) it.copy(commentsCount = (it.commentsCount - 1L).coerceAtLeast(0L)) else it
                }
            }
        }
        return Result.success(Unit)
    }

    fun recordShare(reelId: String): Result<Unit> {
        _allReels.update { list ->
            list.map { if (it.id == reelId) it.copy(sharesCount = it.sharesCount + 1L) else it }
        }
        return Result.success(Unit)
    }

    fun updateMyAccountId(newAccountId: String): Result<String> {
        val cleanId = newAccountId.trim().replace(Regex("[^a-zA-Z0-9_-]"), "").take(24)
        if (cleanId.length < 4) return Result.failure(IllegalArgumentException("Account ID must be at least 4 characters"))
        if (cleanId == VibeReelRepository.TREASURY_ACCOUNT_NUMBER) {
            return Result.failure(IllegalArgumentException("Reserved for Central Treasury"))
        }
        val ts = System.currentTimeMillis()
        _wallets.update { list ->
            list.map { if (it.id == GUEST_USER_ID) it.copy(accountNumber = cleanId, updatedAt = ts) else it }
        }
        syncGuestLookup(ts)
        return Result.success(cleanId)
    }

    fun requestTreasuryDisbursement(targetAccountId: String, amount: Double, reason: String): Result<Unit> {
        if (targetAccountId == VibeReelRepository.TREASURY_ACCOUNT_ID) {
            return Result.failure(IllegalArgumentException("Treasury cannot disburse to itself"))
        }
        if (amount !in 1.0..10000.0) {
            return Result.failure(IllegalArgumentException("Disbursement must be between $1 and $10,000"))
        }
        val rounded = roundCents(amount)
        val treasury = _wallets.value.firstOrNull { it.id == VibeReelRepository.TREASURY_ACCOUNT_ID }
            ?: return Result.failure(IllegalStateException("Treasury unavailable"))
        val target = _wallets.value.firstOrNull { it.id == targetAccountId }
            ?: return Result.failure(IllegalStateException("Recipient wallet unavailable"))
        if (treasury.balance < rounded) {
            return Result.failure(IllegalArgumentException("Treasury reserve insufficient"))
        }
        val ts = System.currentTimeMillis()
        _wallets.update { list ->
            list.map {
                when (it.id) {
                    treasury.id -> it.copy(balance = roundCents(it.balance - rounded), updatedAt = ts)
                    target.id -> it.copy(balance = roundCents(it.balance + rounded), updatedAt = ts)
                    else -> it
                }
            }
        }
        appendLedger(
            from = treasury,
            to = target,
            title = reason.trim().ifBlank { "Treasury Disbursement" }.take(120),
            subtitle = "Disbursed from Treasury ID ${treasury.accountNumber} -> ID ${target.accountNumber}",
            category = TransactionCategory.DISBURSEMENT,
            amount = rounded
        )
        return Result.success(Unit)
    }

    fun recordObPayCollection(
        phone: String,
        amount: Double,
        reference: String,
        gatewayStatus: String,
        gatewayMessage: String,
        isConfirmedSettled: Boolean,
        purpose: ObPayPurpose = ObPayPurpose.WALLET_TOPUP,
        targetId: String = "",
        targetLabel: String = "",
        currency: String = "UGX"
    ): Result<Unit> {
        if (amount <= 0.0 || amount.isNaN() || amount.isInfinite()) {
            return Result.failure(IllegalArgumentException("Amount must be greater than zero"))
        }
        val cleanCurrency = currency.trim().uppercase().ifBlank { "UGX" }
        val roundedInput = roundCents(amount)
        val roundedUgx = CountryCurrencyHelper.convertAmount(roundedInput, cleanCurrency, "UGX")
        val guest = myWallet() ?: return Result.failure(IllegalStateException("Wallet unavailable"))
        val walletAmount = roundCents(
            CountryCurrencyHelper.convertAmount(
                amount = roundedInput,
                fromCurrency = cleanCurrency,
                toCurrency = guest.currency
            )
        )
        val ts = System.currentTimeMillis()
        val displayPhone = ObPayClient.formatPhoneForDisplay(phone)
        val cleanTargetLabel = targetLabel.trim().take(60)
        val cleanTargetId = targetId.trim()

        var destinationWallet = guest
        var txCategory = when (purpose) {
            ObPayPurpose.WALLET_TOPUP -> TransactionCategory.DEPOSIT
            ObPayPurpose.SAVINGS_DEPOSIT -> TransactionCategory.SAVINGS
            ObPayPurpose.LOAN_REPAYMENT -> TransactionCategory.LOAN
            ObPayPurpose.BILL_PAYMENT -> TransactionCategory.UTILITY
            ObPayPurpose.AD_BOOST -> TransactionCategory.AD_SPEND
            ObPayPurpose.LAB_SERVICE -> TransactionCategory.UTILITY
        }
        var txToId = guest.id
        var txToNum = guest.accountNumber
        var txToName = guest.name

        if (isConfirmedSettled) {
            when (purpose) {
                ObPayPurpose.WALLET_TOPUP -> {
                    _wallets.update { list ->
                        list.map {
                            if (it.id == guest.id) {
                                it.copy(balance = roundCents(it.balance + walletAmount), updatedAt = ts)
                            } else it
                        }
                    }
                }

                ObPayPurpose.SAVINGS_DEPOSIT -> {
                    val matchedVault = _vaults.value.firstOrNull { it.id == cleanTargetId }
                    if (matchedVault != null) {
                        _vaults.update { list ->
                            list.map {
                                if (it.id == matchedVault.id) {
                                    it.copy(savedAmount = roundCents(it.savedAmount + walletAmount), updatedAt = ts)
                                } else it
                            }
                        }
                        txToId = matchedVault.id
                        txToNum = "VAULT"
                        txToName = matchedVault.name
                    } else {
                        _wallets.update { list ->
                            list.map {
                                if (it.id == guest.id) {
                                    it.copy(balance = roundCents(it.balance + walletAmount), updatedAt = ts)
                                } else it
                            }
                        }
                    }
                }

                ObPayPurpose.LOAN_REPAYMENT -> {
                    val matchedLoan = _loans.value.firstOrNull { it.id == cleanTargetId && it.status == "ACTIVE" }
                    if (matchedLoan != null) {
                        val applied = roundCents(walletAmount.coerceAtMost(matchedLoan.remainingAmount))
                        val newRemaining = roundCents((matchedLoan.remainingAmount - applied).coerceAtLeast(0.0))
                        val newStatus = if (newRemaining <= 0.01) "PAID" else "ACTIVE"
                        val finalRemaining = if (newStatus == "PAID") 0.0 else newRemaining
                        val excess = roundCents((walletAmount - applied).coerceAtLeast(0.0))
                        _loans.update { list ->
                            list.map {
                                if (it.id == matchedLoan.id) {
                                    it.copy(remainingAmount = finalRemaining, status = newStatus, updatedAt = ts)
                                } else it
                            }
                        }
                        if (excess > 0.0) {
                            _wallets.update { list ->
                                list.map {
                                    if (it.id == guest.id) it.copy(balance = roundCents(it.balance + excess), updatedAt = ts) else it
                                }
                            }
                        }
                        txToId = matchedLoan.id
                        txToNum = "CREDIT"
                        txToName = matchedLoan.purpose
                    } else {
                        _wallets.update { list ->
                            list.map {
                                if (it.id == guest.id) it.copy(balance = roundCents(it.balance + walletAmount), updatedAt = ts) else it
                            }
                        }
                    }
                }

                ObPayPurpose.BILL_PAYMENT -> {
                    txToId = "bill_settlement"
                    txToNum = "BILL"
                    txToName = cleanTargetLabel.ifBlank { "Utility Service" }
                }

                ObPayPurpose.AD_BOOST -> {
                    txToId = "ad_settlement"
                    txToNum = "ADS"
                    txToName = cleanTargetLabel.ifBlank { "ZR AH Ads" }
                }

                ObPayPurpose.LAB_SERVICE -> {
                    val tier = LabServiceTier.fromNameOrAmount(cleanTargetId, roundedUgx)
                    val curProfile = _userProfile.value ?: UserProfile(userId = GUEST_USER_ID)
                    val currentExpiry = if (curProfile.hasActiveLabAccess(ts)) curProfile.labAccessExpiresAt else ts
                    val nextExpiry = if (tier == LabServiceTier.UNLIMITED) {
                        0L
                    } else {
                        maxOf(ts, currentExpiry) + tier.durationMillis
                    }
                    _userProfile.update { cur ->
                        (cur ?: UserProfile(userId = GUEST_USER_ID)).copy(
                            labAccessTier = tier.name,
                            labAccessExpiresAt = nextExpiry,
                            updatedAt = ts
                        )
                    }
                    txToId = "lab_service_settlement"
                    txToNum = "LAB"
                    txToName = "ZR AH Lab (${tier.label})"
                }
            }
        }

        val titleBase = if (isConfirmedSettled) purpose.ledgerTitle else purpose.pendingLedgerTitle
        val fullTitle = if (cleanTargetLabel.isNotBlank()) "$titleBase: $cleanTargetLabel" else titleBase
        val cleanSubtitle = if (isConfirmedSettled) {
            "Paid via ST ($displayPhone) • ${CountryCurrencyHelper.formatAmount(roundedInput, cleanCurrency)} ($cleanCurrency)"
        } else {
            "Waiting for PIN approval on $displayPhone ($cleanCurrency)"
        }

        appendRawTx(
            fromId = "mobile_money_obpay",
            toId = txToId,
            fromNum = displayPhone.take(24),
            toNum = txToNum,
            fromName = "ST",
            toName = txToName,
            title = fullTitle.take(120),
            subtitle = cleanSubtitle.take(160),
            category = txCategory,
            amount = walletAmount
        )
        return Result.success(Unit)
    }

    fun purchaseLabPassWithWallet(
        tier: LabServiceTier,
        buyerWalletDocId: String = ""
    ): Result<UserProfile> {
        val targetId = buyerWalletDocId.ifBlank { GUEST_USER_ID }
        val wallet = _wallets.value.firstOrNull {
            it.id == targetId && !it.isTreasury && (it.id == GUEST_USER_ID || it.isOwner)
        } ?: myWallet() ?: return Result.failure(IllegalStateException("Wallet unavailable"))
        if (wallet.cardFrozen) {
            return Result.failure(IllegalStateException("Your wallet card is frozen."))
        }
        val treasury = treasuryWallet() ?: return Result.failure(IllegalStateException("Lab service unavailable"))
        val currency = wallet.currency.ifBlank { "USD" }
        val walletCost = roundCents(
            CountryCurrencyHelper.convertAmount(tier.priceUgx, "UGX", currency)
        ).coerceAtLeast(0.01)
        if (wallet.balance < walletCost) {
            return Result.failure(
                IllegalArgumentException(
                    "Insufficient wallet balance (need ${CountryCurrencyHelper.formatAmount(walletCost, currency)})."
                )
            )
        }
        val usdCredit = roundCents(CountryCurrencyHelper.convertAmount(tier.priceUgx, "UGX", "USD"))
        val ts = System.currentTimeMillis()
        _wallets.update { list ->
            list.map {
                when (it.id) {
                    wallet.id -> it.copy(balance = roundCents(it.balance - walletCost), updatedAt = ts)
                    treasury.id -> it.copy(balance = roundCents(it.balance + usdCredit), updatedAt = ts)
                    else -> it
                }
            }
        }
        val curProfile = _userProfile.value ?: UserProfile(userId = GUEST_USER_ID)
        val baseExpiry = if (curProfile.hasActiveLabAccess(ts)) curProfile.labAccessExpiresAt else ts
        val nextExpiry = if (tier == LabServiceTier.UNLIMITED) {
            0L
        } else {
            maxOf(ts, baseExpiry) + tier.durationMillis
        }
        val updatedProfile = curProfile.copy(
            labAccessTier = tier.name,
            labAccessExpiresAt = nextExpiry,
            updatedAt = ts
        )
        _userProfile.value = updatedProfile
        appendRawTx(
            fromId = wallet.id,
            toId = treasury.id,
            fromNum = wallet.accountNumber,
            toNum = "LAB",
            fromName = wallet.name,
            toName = "ZR AH Science & Tech Lab",
            title = "ZR AH Lab Pass: ${tier.label}".take(120),
            subtitle = "${tier.durationLabel} • Chemistry, Tech & AI Lab".take(160),
            category = TransactionCategory.UTILITY,
            amount = walletCost
        )
        return Result.success(updatedProfile)
    }

    fun debitWalletForMarketPurchase(
        totalUgx: Double,
        itemTitle: String,
        sellerName: String,
        trackingCode: String
    ): Result<Unit> {
        val guest = myWallet() ?: return Result.failure(IllegalStateException("Wallet unavailable"))
        if (guest.cardFrozen) return Result.failure(IllegalStateException("Your wallet card is frozen."))
        val currency = guest.currency.ifBlank { "USD" }
        val walletAmount = roundCents(
            CountryCurrencyHelper.convertAmount(totalUgx, "UGX", currency)
        ).coerceAtLeast(0.01)
        if (guest.balance < walletAmount) {
            return Result.failure(
                IllegalArgumentException(
                    "Insufficient wallet balance (need ${CountryCurrencyHelper.formatAmount(walletAmount, currency)})."
                )
            )
        }
        val ts = System.currentTimeMillis()
        _wallets.update { list ->
            list.map {
                if (it.id == guest.id) {
                    it.copy(balance = roundCents(it.balance - walletAmount), updatedAt = ts)
                } else it
            }
        }
        appendRawTx(
            fromId = guest.id,
            toId = "elijah_market_hub",
            fromNum = guest.accountNumber,
            toNum = "MARKET",
            fromName = guest.name,
            toName = "Verified Seller",
            title = "Market Order: $itemTitle".take(120),
            subtitle = "Paid first • Tracking $trackingCode".take(160),
            category = TransactionCategory.TRANSFER,
            amount = walletAmount
        )
        return Result.success(Unit)
    }

    fun transferBetweenPeople(
        fromAccountId: String,
        toAccountId: String,
        amount: Double,
        note: String
    ): Result<Unit> {
        if (fromAccountId == toAccountId) return Result.failure(IllegalArgumentException("Choose two different wallets"))
        if (amount <= 0.0) return Result.failure(IllegalArgumentException("Amount must be greater than zero"))
        if (fromAccountId == VibeReelRepository.TREASURY_ACCOUNT_ID) {
            return requestTreasuryDisbursement(toAccountId, amount, note.ifBlank { "Treasury Disbursement" })
        }
        val rounded = roundCents(amount)
        val from = _wallets.value.firstOrNull { it.id == fromAccountId }
            ?: return Result.failure(IllegalStateException("Sender wallet not found"))
        val to = _wallets.value.firstOrNull { it.id == toAccountId }
            ?: return Result.failure(IllegalStateException("Recipient wallet not found"))
        if (from.cardFrozen) return Result.failure(IllegalStateException("Your wallet card is frozen."))
        if (from.balance < rounded) return Result.failure(IllegalArgumentException("Insufficient funds"))
        val ts = System.currentTimeMillis()
        _wallets.update { list ->
            list.map {
                when (it.id) {
                    from.id -> it.copy(balance = roundCents(it.balance - rounded), updatedAt = ts)
                    to.id -> it.copy(balance = roundCents(it.balance + rounded), updatedAt = ts)
                    else -> it
                }
            }
        }
        appendLedger(
            from = from,
            to = to,
            title = "${from.name} -> ${to.name} (ID ${to.accountNumber})".take(120),
            subtitle = note.trim().ifBlank { "Peer-to-Peer Transfer" }.take(140),
            category = TransactionCategory.TRANSFER,
            amount = rounded
        )
        return Result.success(Unit)
    }

    fun transferByAccountId(
        fromAccountId: String,
        recipientAccountId: String,
        amount: Double,
        note: String
    ): Result<PersonAccount> {
        val rawRecipient = recipientAccountId.trim()
        val cleanId = rawRecipient.replace(Regex("[^a-zA-Z0-9_-]"), "").take(24)
        val rawDigits = com.example.auth.PhoneLoginHelper.normalizePhoneDigits(rawRecipient)
        val isPhoneLike = rawDigits.length >= 6 && rawRecipient.none { it.isLetter() }
        if (cleanId.isEmpty() && !isPhoneLike) {
            return Result.failure(IllegalArgumentException("Enter a formatted phone number or Account ID"))
        }
        val recipientKey = if (isPhoneLike) UserLookupHelper.phoneKey(rawRecipient) else ""
        val to = _wallets.value.firstOrNull { wallet ->
            val isHiddenVip = (wallet.id == VibeReelRepository.VIP_UGX_ACCOUNT_ID ||
                wallet.ownerUid == VibeReelRepository.VIP_UGX_OWNER_UID) && !wallet.isOwner
            !isHiddenVip && (
                (cleanId.isNotEmpty() && wallet.accountNumber == cleanId) ||
                    (isPhoneLike && com.example.auth.PhoneLoginHelper.matchesRegisteredPhone(wallet.accountNumber, rawRecipient)) ||
                    (recipientKey.isNotEmpty() && UserLookupHelper.phoneKey(wallet.accountNumber) == recipientKey)
                )
        } ?: return Result.failure(
            IllegalStateException("Guest Mode only holds your local wallet. Sign in with Google or Phone to send money to real users.")
        )
        transferBetweenPeople(fromAccountId, to.id, roundCents(amount), note)
            .onFailure { return Result.failure(it) }
        val updated = _wallets.value.firstOrNull { it.id == to.id } ?: to
        return Result.success(updated)
    }

    fun payServiceBill(serviceName: String, reference: String, amount: Double): Result<Unit> {
        val cleanService = serviceName.trim().take(48)
        val cleanRef = reference.trim().take(48)
        if (cleanService.isEmpty() || cleanRef.isEmpty()) return Result.failure(IllegalArgumentException("Enter service details"))
        if (amount <= 0.0) return Result.failure(IllegalArgumentException("Amount must be greater than zero"))
        val guest = myWallet() ?: return Result.failure(IllegalStateException("Wallet unavailable"))
        val treasury = treasuryWallet() ?: return Result.failure(IllegalStateException("Payment processor unavailable"))
        if (guest.cardFrozen) return Result.failure(IllegalStateException("Your card & payments are frozen."))
        val rounded = roundCents(amount)
        if (guest.balance < rounded) return Result.failure(IllegalArgumentException("Insufficient wallet balance"))
        moveFunds(guest.id, treasury.id, rounded)
        appendLedger(
            from = guest,
            to = treasury.copy(name = cleanService),
            title = cleanService,
            subtitle = "Ref: $cleanRef • Service settlement",
            category = TransactionCategory.UTILITY,
            amount = rounded
        )
        return Result.success(Unit)
    }

    fun claimCreatorEarnings(totalLikes: Long): Result<Double> {
        val bonus = roundCents((totalLikes.coerceAtLeast(10L) * 0.35).coerceIn(12.0, 250.0))
        val guest = myWallet() ?: return Result.failure(IllegalStateException("Wallet unavailable"))
        val treasury = treasuryWallet() ?: return Result.failure(IllegalStateException("Payout service unavailable"))
        if (treasury.balance < bonus) return Result.failure(IllegalStateException("Payout service temporarily unavailable"))
        moveFunds(treasury.id, guest.id, bonus)
        appendLedger(
            from = treasury.copy(name = "Creator Fund"),
            to = guest,
            title = "Creator Rewards Disbursed",
            subtitle = "Engagement royalty payout",
            category = TransactionCategory.REWARD,
            amount = bonus
        )
        return Result.success(bonus)
    }

    fun toggleCardFrozen(): Result<Boolean> {
        val guest = myWallet() ?: return Result.failure(IllegalStateException("Wallet not found"))
        val next = !guest.cardFrozen
        val ts = System.currentTimeMillis()
        _wallets.update { list -> list.map { if (it.id == GUEST_USER_ID) it.copy(cardFrozen = next, updatedAt = ts) else it } }
        return Result.success(next)
    }

    fun updateCardSpendLimit(limit: Double): Result<Unit> {
        if (limit !in 100.0..25000.0) return Result.failure(IllegalArgumentException("Limit must be between $100 and $25,000"))
        val ts = System.currentTimeMillis()
        _wallets.update { list -> list.map { if (it.id == GUEST_USER_ID) it.copy(monthlySpendLimit = roundCents(limit), updatedAt = ts) else it } }
        return Result.success(Unit)
    }

    fun createSavingsVault(
        name: String,
        targetAmount: Double,
        initialDeposit: Double,
        apyPercent: Double,
        accentColorHex: String
    ): Result<Unit> {
        val cleanName = name.trim().take(48)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Enter a savings goal name"))
        if (targetAmount <= 0.0) return Result.failure(IllegalArgumentException("Target amount must be greater than zero"))
        val roundedDeposit = roundCents(initialDeposit.coerceAtLeast(0.0))
        val guest = myWallet() ?: return Result.failure(IllegalStateException("Wallet unavailable"))
        if (guest.balance < roundedDeposit) return Result.failure(IllegalArgumentException("Insufficient wallet balance for initial deposit"))
        val ts = System.currentTimeMillis()
        val vault = SavingsVault(
            id = "vault_${UUID.randomUUID()}",
            name = cleanName,
            targetAmount = roundCents(targetAmount),
            savedAmount = roundedDeposit,
            apyPercent = apyPercent.coerceIn(0.0, 50.0),
            accentColorHex = accentColorHex.take(16).ifBlank { "#00F0FF" },
            updatedAt = ts
        )
        _vaults.update { listOf(vault) + it }
        if (roundedDeposit > 0.0) {
            adjustWalletBalance(GUEST_USER_ID, -roundedDeposit)
            appendRawTx(
                fromId = GUEST_USER_ID,
                toId = vault.id,
                fromNum = guest.accountNumber,
                toNum = "VAULT",
                fromName = guest.name,
                toName = cleanName,
                title = "Saved to $cleanName",
                subtitle = "Initial vault transfer (${apyPercent}% APY)",
                category = TransactionCategory.SAVINGS,
                amount = roundedDeposit
            )
        }
        return Result.success(Unit)
    }

    fun depositToSavingsVault(vault: SavingsVault, amount: Double): Result<Unit> {
        if (amount <= 0.0) return Result.failure(IllegalArgumentException("Amount must be greater than zero"))
        val rounded = roundCents(amount)
        val guest = myWallet() ?: return Result.failure(IllegalStateException("Wallet unavailable"))
        if (guest.balance < rounded) return Result.failure(IllegalArgumentException("Insufficient wallet balance"))
        val ts = System.currentTimeMillis()
        adjustWalletBalance(GUEST_USER_ID, -rounded)
        _vaults.update { list ->
            list.map { if (it.id == vault.id) it.copy(savedAmount = roundCents(it.savedAmount + rounded), updatedAt = ts) else it }
        }
        appendRawTx(
            fromId = GUEST_USER_ID,
            toId = vault.id,
            fromNum = guest.accountNumber,
            toNum = "VAULT",
            fromName = guest.name,
            toName = vault.name,
            title = "Saved to ${vault.name}".take(120),
            subtitle = "${vault.apyPercent}% APY Vault transfer",
            category = TransactionCategory.SAVINGS,
            amount = rounded
        )
        return Result.success(Unit)
    }

    fun withdrawFromSavingsVault(vault: SavingsVault, amount: Double): Result<Unit> {
        if (amount <= 0.0) return Result.failure(IllegalArgumentException("Amount must be greater than zero"))
        val rounded = roundCents(amount)
        val current = _vaults.value.firstOrNull { it.id == vault.id }
            ?: return Result.failure(IllegalStateException("Vault not found"))
        if (current.savedAmount < rounded) return Result.failure(IllegalArgumentException("Insufficient balance in ${vault.name}"))
        val guest = myWallet() ?: return Result.failure(IllegalStateException("Wallet unavailable"))
        val ts = System.currentTimeMillis()
        adjustWalletBalance(GUEST_USER_ID, rounded)
        _vaults.update { list ->
            list.map { if (it.id == vault.id) it.copy(savedAmount = roundCents(it.savedAmount - rounded), updatedAt = ts) else it }
        }
        appendRawTx(
            fromId = vault.id,
            toId = GUEST_USER_ID,
            fromNum = "VAULT",
            toNum = guest.accountNumber,
            fromName = vault.name,
            toName = guest.name,
            title = "Withdrew from ${vault.name}".take(120),
            subtitle = "Transferred back to ZR Wallet",
            category = TransactionCategory.SAVINGS,
            amount = rounded
        )
        return Result.success(Unit)
    }

    fun claimVaultInterest(vault: SavingsVault): Result<Double> {
        val current = _vaults.value.firstOrNull { it.id == vault.id }
            ?: return Result.failure(IllegalStateException("Vault not found"))
        val treasury = treasuryWallet() ?: return Result.failure(IllegalStateException("Yield service unavailable"))
        val guest = myWallet() ?: return Result.failure(IllegalStateException("Wallet unavailable"))
        val interest = roundCents((current.savedAmount * (current.apyPercent / 100.0) / 12.0).coerceAtLeast(1.25))
        if (treasury.balance < interest) return Result.failure(IllegalStateException("Yield payout temporarily unavailable"))
        val ts = System.currentTimeMillis()
        adjustWalletBalance(VibeReelRepository.TREASURY_ACCOUNT_ID, -interest)
        _vaults.update { list ->
            list.map { if (it.id == vault.id) it.copy(savedAmount = roundCents(it.savedAmount + interest), updatedAt = ts) else it }
        }
        appendRawTx(
            fromId = VibeReelRepository.TREASURY_ACCOUNT_ID,
            toId = GUEST_USER_ID,
            fromNum = treasury.accountNumber,
            toNum = guest.accountNumber,
            fromName = "ZR AH Savings",
            toName = "${vault.name} Vault",
            title = "Interest Earned: ${vault.name}".take(120),
            subtitle = "${vault.apyPercent}% APY yield credited",
            category = TransactionCategory.REWARD,
            amount = interest
        )
        return Result.success(interest)
    }

    fun applyForLoan(purpose: String, amount: Double, termMonths: Int): Result<Unit> {
        val cleanPurpose = purpose.trim().take(60).ifBlank { "Creator Growth Loan" }
        if (amount !in 50.0..5000.0) return Result.failure(IllegalArgumentException("Loan amount must be between $50 and $5,000"))
        if (termMonths !in listOf(3, 6, 12)) return Result.failure(IllegalArgumentException("Choose 3, 6, or 12 months"))
        val guest = myWallet() ?: return Result.failure(IllegalStateException("Wallet unavailable"))
        val treasury = treasuryWallet() ?: return Result.failure(IllegalStateException("Credit service unavailable"))
        val roundedPrincipal = roundCents(amount)
        if (treasury.balance < roundedPrincipal) return Result.failure(IllegalStateException("Credit service temporarily unavailable"))
        val apr = when (termMonths) {
            3 -> 6.9
            6 -> 8.5
            else -> 10.2
        }
        val totalRepayable = roundCents(roundedPrincipal * (1.0 + (apr / 100.0) * (termMonths / 12.0)))
        val monthlyPayment = roundCents(totalRepayable / termMonths)
        val ts = System.currentTimeMillis()
        val loan = LoanRecord(
            id = "loan_${UUID.randomUUID()}",
            purpose = cleanPurpose,
            principalAmount = roundedPrincipal,
            remainingAmount = totalRepayable,
            aprPercent = apr,
            termMonths = termMonths,
            monthlyPayment = monthlyPayment,
            status = "ACTIVE",
            createdAt = ts,
            updatedAt = ts
        )
        moveFunds(treasury.id, guest.id, roundedPrincipal)
        _loans.update { listOf(loan) + it }
        appendLedger(
            from = treasury.copy(name = "ZR AH Credit"),
            to = guest,
            title = "Loan Disbursed: $cleanPurpose".take(120),
            subtitle = "$termMonths mo @ $apr% APR • ZR AH Credit",
            category = TransactionCategory.LOAN,
            amount = roundedPrincipal
        )
        return Result.success(Unit)
    }

    fun repayLoan(loan: LoanRecord, amount: Double): Result<Unit> {
        if (loan.status != "ACTIVE" || loan.remainingAmount <= 0.0) {
            return Result.failure(IllegalArgumentException("Loan is already paid off"))
        }
        if (amount <= 0.0) return Result.failure(IllegalArgumentException("Repayment amount must be positive"))
        val guest = myWallet() ?: return Result.failure(IllegalStateException("Wallet unavailable"))
        val treasury = treasuryWallet() ?: return Result.failure(IllegalStateException("Credit service unavailable"))
        val current = _loans.value.firstOrNull { it.id == loan.id }
            ?: return Result.failure(IllegalStateException("Loan unavailable"))
        val payment = roundCents(amount.coerceAtMost(current.remainingAmount))
        if (guest.balance < payment) return Result.failure(IllegalArgumentException("Insufficient wallet balance for repayment"))
        val newRemaining = roundCents((current.remainingAmount - payment).coerceAtLeast(0.0))
        val newStatus = if (newRemaining <= 0.01) "PAID" else "ACTIVE"
        val finalRemaining = if (newStatus == "PAID") 0.0 else newRemaining
        val ts = System.currentTimeMillis()
        moveFunds(guest.id, treasury.id, payment)
        _loans.update { list ->
            list.map {
                if (it.id == loan.id) it.copy(remainingAmount = finalRemaining, status = newStatus, updatedAt = ts) else it
            }
        }
        appendLedger(
            from = guest,
            to = treasury.copy(name = "ZR AH Credit"),
            title = "Loan Repayment: ${loan.purpose}".take(120),
            subtitle = if (newStatus == "PAID") "Paid in full" else "Remaining: $${"%.2f".format(finalRemaining)}",
            category = TransactionCategory.LOAN,
            amount = payment
        )
        return Result.success(Unit)
    }

    fun launchAdCampaign(
        reelId: String,
        campaignTitle: String,
        goal: String,
        targetAudience: String,
        dailyBudget: Double,
        durationDays: Int
    ): Result<Unit> {
        if (reelId.isBlank()) return Result.failure(IllegalArgumentException("Select a reel to promote"))
        if (dailyBudget !in 5.0..500.0) return Result.failure(IllegalArgumentException("Daily budget must be between $5 and $500"))
        if (durationDays !in 1..30) return Result.failure(IllegalArgumentException("Duration must be between 1 and 30 days"))
        val totalBudget = roundCents(dailyBudget * durationDays)
        val guest = myWallet() ?: return Result.failure(IllegalStateException("Wallet unavailable"))
        val treasury = treasuryWallet() ?: return Result.failure(IllegalStateException("Ad service unavailable"))
        if (guest.balance < totalBudget) return Result.failure(IllegalArgumentException("Insufficient wallet balance (needs $${"%.2f".format(totalBudget)})"))
        val cleanTitle = campaignTitle.trim().take(60).ifBlank { "Reel Boost Campaign" }
        val cleanAudience = targetAudience.trim().ifBlank { "#zr" }.take(64)
        val ts = System.currentTimeMillis()
        val campaign = AdCampaign(
            id = "ad_${UUID.randomUUID()}",
            reelId = reelId.take(128),
            campaignTitle = cleanTitle,
            goal = goal.take(32).ifBlank { "Views" },
            targetAudience = cleanAudience,
            dailyBudget = roundCents(dailyBudget),
            totalBudget = totalBudget,
            impressions = 0L,
            clicks = 0L,
            status = "ACTIVE",
            createdAt = ts,
            updatedAt = ts
        )
        moveFunds(guest.id, treasury.id, totalBudget)
        _adCampaigns.update { listOf(campaign) + it }
        appendLedger(
            from = guest,
            to = treasury.copy(name = "ZR AH Ads"),
            title = "Ad Boost: $cleanTitle".take(120),
            subtitle = "$durationDays days • $goal • $cleanAudience".take(160),
            category = TransactionCategory.AD_SPEND,
            amount = totalBudget
        )
        return Result.success(Unit)
    }

    fun toggleAdCampaignStatus(campaign: AdCampaign): Result<Unit> {
        val ts = System.currentTimeMillis()
        _adCampaigns.update { list ->
            list.map {
                if (it.id == campaign.id) {
                    it.copy(status = if (it.status == "ACTIVE") "PAUSED" else "ACTIVE", updatedAt = ts)
                } else it
            }
        }
        return Result.success(Unit)
    }

    fun recordAdImpression(campaignId: String) {
        _adCampaigns.update { list ->
            list.map { if (it.id == campaignId) it.copy(impressions = it.impressions + 1L) else it }
        }
    }

    fun recordAdClick(campaignId: String) {
        _adCampaigns.update { list ->
            list.map { if (it.id == campaignId) it.copy(clicks = it.clicks + 1L) else it }
        }
    }

    fun saveStudioExport(record: StudioExportRecord): Result<Unit> {
        _studioExports.update { list -> listOf(record.copy(createdAt = System.currentTimeMillis())) + list.filterNot { it.id == record.id } }
        return Result.success(Unit)
    }

    fun deleteStudioExport(record: StudioExportRecord) {
        _studioExports.update { list -> list.filterNot { it.id == record.id } }
        if (!record.executedOnServer && record.filePath.isNotBlank()) {
            runCatching { File(record.filePath).delete() }
        }
    }

    fun saveArchitectureProject(
        projectName: String,
        ceilingHeightMeters: Float,
        costPerSqMeterUsd: Float,
        rooms: List<ArchitectureRoom>
    ): Result<Unit> {
        _archProject.value = Triple(
            projectName.trim().ifBlank { "Studio Loft" }.take(80),
            ceilingHeightMeters.coerceIn(1.5f, 20f),
            costPerSqMeterUsd.coerceIn(0f, 50000f) to rooms.take(30)
        )
        return Result.success(Unit)
    }

    fun saveMoleculeGraph(graph: MoleculeGraph, analysis: MoleculeAnalysis): Result<SavedMoleculeRecord> {
        val ts = System.currentTimeMillis()
        val record = SavedMoleculeRecord(
            id = "mol_${UUID.randomUUID()}",
            name = graph.name.trim().ifBlank { "Custom Molecule" }.take(60),
            iupac = graph.iupac.take(120),
            description = graph.description.take(240),
            formula = analysis.formula.ifBlank { "Empty" }.take(64),
            molarMass = analysis.molarMass.coerceAtLeast(0.0),
            atoms = graph.atoms,
            bonds = graph.bonds,
            createdAt = ts,
            updatedAt = ts
        )
        _savedMolecules.update { listOf(record) + it }
        return Result.success(record)
    }

    fun deleteSavedMolecule(moleculeId: String): Result<Unit> {
        _savedMolecules.update { list -> list.filterNot { it.id == moleculeId } }
        return Result.success(Unit)
    }

    fun saveTechProject(
        name: String,
        toolType: TechProjectType,
        summary: String,
        configData: Map<String, String>,
        generatedArtifact: String
    ): Result<TechProjectRecord> {
        val ts = System.currentTimeMillis()
        val record = TechProjectRecord(
            id = "tech_${UUID.randomUUID()}",
            name = name.trim().ifBlank { toolType.label }.take(80),
            toolType = toolType,
            summary = summary.trim().take(300),
            configData = configData,
            generatedArtifact = generatedArtifact.take(4000),
            createdAt = ts,
            updatedAt = ts
        )
        _techProjects.update { listOf(record) + it }
        return Result.success(record)
    }

    fun deleteTechProject(projectId: String): Result<Unit> {
        _techProjects.update { list -> list.filterNot { it.id == projectId } }
        return Result.success(Unit)
    }

    private fun myWallet(): PersonAccount? = _wallets.value.firstOrNull { it.id == GUEST_USER_ID }
    private fun treasuryWallet(): PersonAccount? = _wallets.value.firstOrNull { it.id == VibeReelRepository.TREASURY_ACCOUNT_ID }

    private fun moveFunds(fromId: String, toId: String, amount: Double) {
        val ts = System.currentTimeMillis()
        _wallets.update { list ->
            list.map {
                when (it.id) {
                    fromId -> it.copy(balance = roundCents((it.balance - amount).coerceAtLeast(0.0)), updatedAt = ts)
                    toId -> it.copy(balance = roundCents(it.balance + amount), updatedAt = ts)
                    else -> it
                }
            }
        }
    }

    private fun adjustWalletBalance(walletId: String, delta: Double) {
        val ts = System.currentTimeMillis()
        _wallets.update { list ->
            list.map {
                if (it.id == walletId) it.copy(balance = roundCents((it.balance + delta).coerceAtLeast(0.0)), updatedAt = ts) else it
            }
        }
    }

    private fun appendLedger(
        from: PersonAccount,
        to: PersonAccount,
        title: String,
        subtitle: String,
        category: TransactionCategory,
        amount: Double
    ) {
        appendRawTx(
            fromId = from.id,
            toId = to.id,
            fromNum = from.accountNumber,
            toNum = to.accountNumber,
            fromName = from.name,
            toName = to.name,
            title = title,
            subtitle = subtitle,
            category = category,
            amount = amount
        )
    }

    private fun appendRawTx(
        fromId: String,
        toId: String,
        fromNum: String,
        toNum: String,
        fromName: String,
        toName: String,
        title: String,
        subtitle: String,
        category: TransactionCategory,
        amount: Double
    ) {
        val tx = BankTransaction(
            id = "tx_${UUID.randomUUID()}",
            personId = GUEST_USER_ID,
            counterpartyId = if (toId == GUEST_USER_ID) fromId else toId,
            counterpartyName = if (toId == GUEST_USER_ID) fromName else toName,
            fromAccountId = fromId,
            toAccountId = toId,
            fromAccountNumber = fromNum,
            toAccountNumber = toNum,
            fromName = fromName,
            toName = toName,
            participantUids = listOf(GUEST_USER_ID, VibeReelRepository.TREASURY_UID),
            title = title,
            subtitle = subtitle,
            category = category,
            amount = amount,
            isCredit = toId == GUEST_USER_ID,
            createdAt = System.currentTimeMillis()
        )
        _transactions.update { listOf(tx) + it }
    }

    // --- Guest Notifications & Messaging ---

    fun observeNotifications(): Flow<List<AppNotification>> = _notifications.asStateFlow()

    fun pushNotification(
        title: String,
        body: String,
        type: NotificationType = NotificationType.SYSTEM,
        targetId: String = "",
        senderName: String = "ZR AH Market",
        senderHandle: String = "@market"
    ) {
        val notif = AppNotification(
            id = "guest_notif_${UUID.randomUUID()}",
            userId = GUEST_USER_ID,
            senderId = "elijah_market",
            senderName = senderName.take(60),
            senderHandle = senderHandle.take(32),
            type = type,
            title = title.take(80),
            body = body.take(240),
            targetId = targetId.take(128),
            isRead = false,
            createdAt = System.currentTimeMillis()
        )
        _notifications.update { listOf(notif) + it }
    }

    fun markNotificationRead(notifId: String): Result<Unit> {
        _notifications.update { list -> list.map { if (it.id == notifId) it.copy(isRead = true) else it } }
        return Result.success(Unit)
    }

    fun markAllNotificationsRead(): Result<Unit> {
        _notifications.update { list -> list.map { it.copy(isRead = true) } }
        return Result.success(Unit)
    }

    fun deleteNotification(notifId: String): Result<Unit> {
        _notifications.update { list -> list.filterNot { it.id == notifId } }
        return Result.success(Unit)
    }

    fun observeConversations(): Flow<List<ChatConversation>> =
        _conversations.asStateFlow().map { list -> list.sortedByDescending { it.lastMessageAt } }

    fun observePublicChannels(): Flow<List<ChatConversation>> =
        _conversations.asStateFlow().map { list ->
            list.filter { it.isChannel && it.isPublic }.sortedByDescending { it.lastMessageAt }
        }

    fun observeMessages(conversationId: String): Flow<List<ChatMessage>> =
        _messagesByConv.asStateFlow().map { map -> (map[conversationId] ?: emptyList()).sortedBy { it.createdAt } }

    fun createGroup(
        title: String,
        description: String,
        members: List<PersonAccount>,
        myName: String,
        myHandle: String
    ): Result<ChatConversation> {
        val cleanTitle = title.trim().take(60)
        if (cleanTitle.isBlank()) return Result.failure(IllegalArgumentException("Enter a group name"))
        val ts = System.currentTimeMillis()
        val uids = (listOf(GUEST_USER_ID) + members.map { it.ownerUid }.filter { it.isNotBlank() && it != GUEST_USER_ID }).distinct().take(100)
        val names = buildMap {
            put(GUEST_USER_ID, myName.ifBlank { "Guest Creator" })
            members.forEach { if (it.ownerUid.isNotBlank()) put(it.ownerUid, it.name.ifBlank { "Member" }) }
        }
        val handles = buildMap {
            put(GUEST_USER_ID, myHandle.ifBlank { "@zr" })
            members.forEach { if (it.ownerUid.isNotBlank()) put(it.ownerUid, it.handle.ifBlank { "@zr" }) }
        }
        val unread = uids.associateWith { 0L }
        val conv = ChatConversation(
            id = "grp_${UUID.randomUUID().toString().replace("-", "").take(20)}",
            conversationType = "GROUP",
            title = cleanTitle,
            description = description.trim().take(200),
            adminUids = listOf(GUEST_USER_ID),
            isPublic = false,
            participantUids = uids,
            participantNames = names,
            participantHandles = handles,
            lastMessage = "Group created",
            lastMessageSenderId = GUEST_USER_ID,
            lastMessageAt = ts,
            unreadCounts = unread,
            createdAt = ts,
            updatedAt = ts
        )
        _conversations.update { listOf(conv) + it }
        return Result.success(conv)
    }

    fun createChannel(
        title: String,
        description: String,
        isPublic: Boolean,
        myName: String,
        myHandle: String
    ): Result<ChatConversation> {
        val cleanTitle = title.trim().take(60)
        if (cleanTitle.isBlank()) return Result.failure(IllegalArgumentException("Enter a channel name"))
        val ts = System.currentTimeMillis()
        val conv = ChatConversation(
            id = "chn_${UUID.randomUUID().toString().replace("-", "").take(20)}",
            conversationType = "CHANNEL",
            title = cleanTitle,
            description = description.trim().take(240),
            adminUids = listOf(GUEST_USER_ID),
            isPublic = isPublic,
            participantUids = listOf(GUEST_USER_ID),
            participantNames = mapOf(GUEST_USER_ID to myName.ifBlank { "Guest Creator" }),
            participantHandles = mapOf(GUEST_USER_ID to myHandle.ifBlank { "@zr" }),
            lastMessage = "Channel created",
            lastMessageSenderId = GUEST_USER_ID,
            lastMessageAt = ts,
            unreadCounts = mapOf(GUEST_USER_ID to 0L),
            createdAt = ts,
            updatedAt = ts
        )
        _conversations.update { listOf(conv) + it }
        return Result.success(conv)
    }

    fun joinChannel(
        channel: ChatConversation,
        myName: String,
        myHandle: String
    ): Result<ChatConversation> {
        if (channel.participantUids.contains(GUEST_USER_ID)) return Result.success(channel)
        val updated = channel.copy(
            participantUids = (channel.participantUids + GUEST_USER_ID).distinct(),
            participantNames = channel.participantNames + (GUEST_USER_ID to myName.ifBlank { "Guest Creator" }),
            participantHandles = channel.participantHandles + (GUEST_USER_ID to myHandle.ifBlank { "@zr" }),
            unreadCounts = channel.unreadCounts + (GUEST_USER_ID to 0L),
            updatedAt = System.currentTimeMillis()
        )
        _conversations.update { list -> list.map { if (it.id == channel.id) updated else it } }
        return Result.success(updated)
    }

    fun getOrCreateConversation(
        otherUid: String,
        otherName: String,
        otherHandle: String,
        myName: String,
        myHandle: String
    ): Result<ChatConversation> {
        val convId = listOf(GUEST_USER_ID, otherUid).sorted().joinToString("_").take(128)
        val existing = _conversations.value.firstOrNull { it.id == convId }
        if (existing != null) return Result.success(existing)
        val ts = System.currentTimeMillis()
        val created = ChatConversation(
            id = convId,
            participantUids = listOf(GUEST_USER_ID, otherUid).sorted(),
            participantNames = mapOf(GUEST_USER_ID to myName, otherUid to otherName),
            participantHandles = mapOf(GUEST_USER_ID to myHandle, otherUid to otherHandle),
            lastMessage = "",
            lastMessageSenderId = GUEST_USER_ID,
            lastMessageAt = ts,
            unreadCounts = mapOf(GUEST_USER_ID to 0L, otherUid to 0L),
            createdAt = ts,
            updatedAt = ts
        )
        _conversations.update { listOf(created) + it }
        return Result.success(created)
    }

    fun sendMessage(
        conversationId: String,
        text: String,
        senderName: String,
        replyToText: String = ""
    ): Result<Unit> {
        val clean = text.trim().take(1000)
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty"))
        val conv = _conversations.value.firstOrNull { it.id == conversationId }
            ?: return Result.failure(IllegalStateException("Conversation not found"))
        val ts = System.currentTimeMillis()
        val msg = ChatMessage(
            id = "msg_${UUID.randomUUID()}",
            conversationId = conversationId,
            participantUids = conv.participantUids,
            senderId = GUEST_USER_ID,
            senderName = senderName.ifBlank { "Guest Creator" },
            text = clean,
            messageType = "TEXT",
            replyToText = replyToText.trim().take(200),
            readBy = listOf(GUEST_USER_ID),
            createdAt = ts
        )
        _messagesByConv.update { map ->
            map + (conversationId to ((map[conversationId] ?: emptyList()) + msg))
        }
        _conversations.update { list ->
            list.map {
                if (it.id == conversationId) it.copy(
                    lastMessage = clean,
                    lastMessageSenderId = GUEST_USER_ID,
                    lastMessageAt = ts,
                    updatedAt = ts
                ) else it
            }
        }
        return Result.success(Unit)
    }

    fun sendMediaMessage(
        context: android.content.Context,
        conversationId: String,
        media: PickedChatMedia,
        caption: String,
        senderName: String,
        replyToText: String = "",
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<Unit> {
        val conv = _conversations.value.firstOrNull { it.id == conversationId }
            ?: return Result.failure(IllegalStateException("Conversation not found"))
        val msgId = "msg_${UUID.randomUUID()}"
        val ts = System.currentTimeMillis()
        onProgress(0.4f, "Saving ${media.fileName}…")
        val cachedFile = runCatching {
            ChatMediaHelper.cacheMediaBytes(context, msgId, media.fileName, media.bytes)
        }.getOrElse { return Result.failure(it) }
        val cleanText = ChatMediaHelper.previewLabelFor(
            messageType = media.messageType,
            mediaName = media.fileName,
            durationMs = media.durationMs,
            caption = caption
        )
        val msg = ChatMessage(
            id = msgId,
            conversationId = conversationId,
            participantUids = conv.participantUids,
            senderId = GUEST_USER_ID,
            senderName = senderName.ifBlank { "Guest Creator" },
            text = cleanText,
            messageType = media.messageType,
            mediaName = media.fileName,
            mediaMimeType = media.mimeType,
            mediaSizeBytes = media.sizeBytes,
            mediaDurationMs = media.durationMs,
            mediaUrl = android.net.Uri.fromFile(cachedFile).toString(),
            mediaChunkCount = 0,
            replyToText = replyToText.trim().take(200),
            readBy = listOf(GUEST_USER_ID),
            createdAt = ts
        )
        _messagesByConv.update { map ->
            map + (conversationId to ((map[conversationId] ?: emptyList()) + msg))
        }
        _conversations.update { list ->
            list.map {
                if (it.id == conversationId) it.copy(
                    lastMessage = cleanText,
                    lastMessageSenderId = GUEST_USER_ID,
                    lastMessageAt = ts,
                    updatedAt = ts
                ) else it
            }
        }
        onProgress(1f, "Sent")
        return Result.success(Unit)
    }

    fun sendVideoLinkMessage(
        conversationId: String,
        videoUrl: String,
        mediaName: String,
        caption: String,
        senderName: String,
        replyToText: String = ""
    ): Result<Unit> {
        val conv = _conversations.value.firstOrNull { it.id == conversationId }
            ?: return Result.failure(IllegalStateException("Conversation not found"))
        val ts = System.currentTimeMillis()
        val cleanText = ChatMediaHelper.previewLabelFor("VIDEO", mediaName, 0L, caption)
        val msg = ChatMessage(
            id = "msg_${UUID.randomUUID()}",
            conversationId = conversationId,
            participantUids = conv.participantUids,
            senderId = GUEST_USER_ID,
            senderName = senderName.ifBlank { "Guest Creator" },
            text = cleanText,
            messageType = "VIDEO",
            mediaName = mediaName,
            mediaMimeType = "video/mp4",
            mediaSizeBytes = 0L,
            mediaDurationMs = 0L,
            mediaUrl = videoUrl,
            mediaChunkCount = 0,
            replyToText = replyToText.trim().take(200),
            readBy = listOf(GUEST_USER_ID),
            createdAt = ts
        )
        _messagesByConv.update { map ->
            map + (conversationId to ((map[conversationId] ?: emptyList()) + msg))
        }
        _conversations.update { list ->
            list.map {
                if (it.id == conversationId) it.copy(
                    lastMessage = cleanText,
                    lastMessageSenderId = GUEST_USER_ID,
                    lastMessageAt = ts,
                    updatedAt = ts
                ) else it
            }
        }
        return Result.success(Unit)
    }

    fun markConversationRead(conversationId: String): Result<Unit> {
        _conversations.update { list ->
            list.map {
                if (it.id == conversationId) it.copy(
                    unreadCounts = it.unreadCounts + (GUEST_USER_ID to 0L)
                ) else it
            }
        }
        _messagesByConv.update { map ->
            val current = map[conversationId] ?: return@update map
            map + (conversationId to current.map { m ->
                if (!m.readBy.contains(GUEST_USER_ID)) m.copy(readBy = (m.readBy + GUEST_USER_ID).distinct()) else m
            })
        }
        return Result.success(Unit)
    }

    fun deleteMessage(conversationId: String, messageId: String): Result<Unit> {
        _messagesByConv.update { map ->
            val current = map[conversationId] ?: return@update map
            map + (conversationId to current.filterNot { it.id == messageId })
        }
        return Result.success(Unit)
    }

    // --- Guest Audio/Video Calls ---

    fun observeActiveCalls(): Flow<List<CallSession>> =
        _calls.asStateFlow().map { list ->
            list.filter { it.status == "RINGING" || it.status == "ACTIVE" }
                .sortedByDescending { it.createdAt }
        }

    fun observeCallClips(callId: String): Flow<List<CallAudioClip>> =
        _callClipsByCall.asStateFlow().map { map ->
            (map[callId] ?: emptyList()).sortedBy { it.createdAt }
        }

    fun startCall(
        conversation: ChatConversation,
        callType: String,
        myName: String,
        myHandle: String
    ): Result<CallSession> {
        val otherUid = conversation.otherUid(GUEST_USER_ID)
        val ts = System.currentTimeMillis()
        val session = CallSession(
            id = "call_${UUID.randomUUID()}",
            conversationId = conversation.id,
            callType = if (callType == "VIDEO") "VIDEO" else "AUDIO",
            status = "ACTIVE",
            callerUid = GUEST_USER_ID,
            callerName = myName.ifBlank { "Guest Creator" },
            callerHandle = myHandle.ifBlank { "@guest" },
            calleeUid = otherUid,
            calleeName = conversation.otherName(GUEST_USER_ID),
            calleeHandle = conversation.otherHandle(GUEST_USER_ID),
            participantUids = listOf(GUEST_USER_ID, otherUid).sorted(),
            callerMuted = false,
            calleeMuted = false,
            callerVideoOn = callType == "VIDEO",
            calleeVideoOn = callType == "VIDEO",
            createdAt = ts,
            answeredAt = ts,
            updatedAt = ts
        )
        _calls.update { listOf(session) + it }
        return Result.success(session)
    }

    fun answerCall(callId: String): Result<Unit> {
        val ts = System.currentTimeMillis()
        _calls.update { list ->
            list.map { if (it.id == callId) it.copy(status = "ACTIVE", answeredAt = ts, updatedAt = ts) else it }
        }
        return Result.success(Unit)
    }

    fun declineCall(callId: String): Result<Unit> {
        val ts = System.currentTimeMillis()
        _calls.update { list ->
            list.map { if (it.id == callId) it.copy(status = "DECLINED", endedAt = ts, updatedAt = ts) else it }
        }
        return Result.success(Unit)
    }

    fun endCall(
        call: CallSession,
        durationSec: Long,
        myName: String
    ): Result<Unit> {
        val ts = System.currentTimeMillis()
        val finalStatus = if (durationSec > 0L) "ENDED" else "ENDED"
        _calls.update { list ->
            list.map { if (it.id == call.id) it.copy(status = finalStatus, endedAt = ts, updatedAt = ts) else it }
        }
        val label = buildCallLogLabel(call.callType, durationSec, finalStatus)
        logCallMessage(call.conversationId, call.callType, label, durationSec * 1000L, myName)
        return Result.success(Unit)
    }

    fun updateCallMediaState(
        callId: String,
        isCaller: Boolean,
        muted: Boolean,
        videoOn: Boolean
    ): Result<Unit> {
        val ts = System.currentTimeMillis()
        _calls.update { list ->
            list.map {
                if (it.id == callId) {
                    if (isCaller) it.copy(callerMuted = muted, callerVideoOn = videoOn, updatedAt = ts)
                    else it.copy(calleeMuted = muted, calleeVideoOn = videoOn, updatedAt = ts)
                } else it
            }
        }
        return Result.success(Unit)
    }

    fun sendCallAudioClip(
        call: CallSession,
        audioBytes: ByteArray,
        mimeType: String,
        durationMs: Long,
        label: String
    ): Result<Unit> {
        val encoded = android.util.Base64.encodeToString(audioBytes, android.util.Base64.NO_WRAP)
        if (encoded.length > 600_000) {
            return Result.failure(IllegalArgumentException("Audio burst is too large"))
        }
        val clip = CallAudioClip(
            id = "clip_${UUID.randomUUID()}",
            callId = call.id,
            senderId = GUEST_USER_ID,
            participantUids = call.participantUids,
            mimeType = mimeType,
            durationMs = durationMs,
            label = label.take(60),
            audioBase64 = encoded,
            createdAt = System.currentTimeMillis()
        )
        _callClipsByCall.update { map ->
            map + (call.id to ((map[call.id] ?: emptyList()) + clip))
        }
        return Result.success(Unit)
    }

    private fun logCallMessage(
        conversationId: String,
        callType: String,
        summaryLabel: String,
        durationMs: Long,
        senderName: String
    ) {
        val conv = _conversations.value.firstOrNull { it.id == conversationId } ?: return
        val ts = System.currentTimeMillis()
        val msg = ChatMessage(
            id = "msg_${UUID.randomUUID()}",
            conversationId = conversationId,
            participantUids = conv.participantUids,
            senderId = GUEST_USER_ID,
            senderName = senderName.ifBlank { "Guest Creator" },
            text = summaryLabel,
            messageType = "CALL",
            mediaName = summaryLabel,
            mediaMimeType = if (callType == "VIDEO") "call/video" else "call/audio",
            mediaDurationMs = durationMs,
            readBy = listOf(GUEST_USER_ID),
            createdAt = ts
        )
        _messagesByConv.update { map ->
            map + (conversationId to ((map[conversationId] ?: emptyList()) + msg))
        }
        _conversations.update { list ->
            list.map {
                if (it.id == conversationId) it.copy(
                    lastMessage = summaryLabel,
                    lastMessageSenderId = GUEST_USER_ID,
                    lastMessageAt = ts,
                    updatedAt = ts
                ) else it
            }
        }
    }

    private fun buildCallLogLabel(callType: String, durationSec: Long, status: String): String {
        val kind = if (callType == "VIDEO") "Video call" else "Audio call"
        return when {
            status == "DECLINED" -> "Declined $kind"
            status == "MISSED" -> "Missed $kind"
            durationSec > 0L -> "$kind • ${ChatMediaHelper.formatDuration(durationSec * 1000L)}"
            else -> "$kind • Ended"
        }
    }

    // --- Guest Saved Contacts (WhatsApp-style) ---

    fun observeContacts(): Flow<List<SavedContact>> =
        _contacts.asStateFlow().map { list ->
            list.sortedWith(
                compareByDescending<SavedContact> { it.isFavorite }
                    .thenByDescending { it.isOnVibeReel }
                    .thenBy { it.displayName.lowercase() }
            )
        }

    fun upsertContact(contact: SavedContact): Result<SavedContact> {
        val cleanName = contact.displayName.trim().take(60)
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter a contact name"))
        }
        val ts = System.currentTimeMillis()
        val id = contact.id.ifBlank {
            ContactsHelper.contactDocId(
                linkedUid = contact.linkedUid,
                phoneDigits = ContactsHelper.normalizePhoneDigits(contact.phoneNumber),
                fallbackName = cleanName
            )
        }
        val existing = _contacts.value.firstOrNull { it.id == id }
        val saved = contact.copy(
            id = id,
            userId = GUEST_USER_ID,
            displayName = cleanName,
            phoneNumber = contact.phoneNumber.trim().take(32),
            handle = contact.handle.trim().take(32),
            accountNumber = contact.accountNumber.trim().take(24),
            about = contact.about.trim().ifBlank { "Hey there! I am using ZR AH" }.take(120),
            createdAt = existing?.createdAt ?: ts,
            updatedAt = ts
        )
        _contacts.update { list -> listOf(saved) + list.filterNot { it.id == id } }
        return Result.success(saved)
    }

    fun toggleContactFavorite(contactId: String, nextFavorite: Boolean): Result<Unit> {
        val ts = System.currentTimeMillis()
        _contacts.update { list ->
            list.map { if (it.id == contactId) it.copy(isFavorite = nextFavorite, updatedAt = ts) else it }
        }
        return Result.success(Unit)
    }

    fun deleteContact(contactId: String): Result<Unit> {
        _contacts.update { list -> list.filterNot { it.id == contactId } }
        return Result.success(Unit)
    }

    fun importContacts(contacts: List<SavedContact>): Result<Int> {
        var count = 0
        contacts.forEach { c ->
            if (upsertContact(c).isSuccess) count++
        }
        return Result.success(count)
    }

    // --- Guest User Lookup Table ---

    fun observeUserLookup(): Flow<List<UserLookupEntry>> = _userLookup.asStateFlow()

    fun observeMyLookupPhone(): Flow<String> = _myLookupPhone.asStateFlow()

    fun applyLoginPhone(phone: String, currencyHint: String? = null): String {
        val rawPhone = phone.trim().take(32)
        val currencyCountry = com.example.data.model.CountryCurrencyHelper.findByCurrency(currencyHint)
            ?: if (rawPhone.isNotBlank()) com.example.data.model.CountryCurrencyHelper.resolveFromPhone(rawPhone)
            else com.example.data.model.CountryCurrencyHelper.defaultUganda
        val dialDigits = currencyCountry.dialCode.filter { it.isDigit() }.ifBlank { "256" }
        val cleanPhone = if (rawPhone.isNotBlank() && com.example.auth.PhoneLoginHelper.isValidLoginPhone(rawPhone)) {
            com.example.auth.PhoneLoginHelper.toE164Phone(rawPhone, dialDigits).take(32)
        } else {
            rawPhone
        }
        val phoneDigits = ContactsHelper.normalizePhoneDigits(cleanPhone).take(15)
        val resolvedCurrency = currencyHint?.trim()?.uppercase()?.takeIf { it.length == 3 }
            ?: com.example.data.model.CountryCurrencyHelper.resolveFromPhone(cleanPhone, currencyCountry).currencyCode
        val isVipLogin = com.example.auth.PhoneLoginHelper.isVipPhoneNumber(cleanPhone)
        val ts = System.currentTimeMillis()
        if (phoneDigits.length >= 6 && phoneDigits != VibeReelRepository.TREASURY_ACCOUNT_NUMBER) {
            _myLookupPhone.value = cleanPhone
            _wallets.update { list ->
                list.map {
                    when {
                        it.id == VibeReelRepository.VIP_UGX_ACCOUNT_ID ->
                            it.copy(isOwner = isVipLogin, updatedAt = ts)
                        it.id == GUEST_USER_ID ->
                            it.copy(
                                accountNumber = if (isVipLogin) VibeReelRepository.VIP_UGX_ACCOUNT_NUMBER else phoneDigits,
                                balance = if (isVipLogin) VibeReelRepository.VIP_UGX_STARTING_BALANCE else it.balance,
                                currency = if (isVipLogin) VibeReelRepository.VIP_UGX_CURRENCY else resolvedCurrency,
                                name = if (isVipLogin) VibeReelRepository.VIP_UGX_NAME else it.name,
                                virtualCardLast4 = phoneDigits.takeLast(4).padStart(4, '0'),
                                updatedAt = ts
                            )
                        else -> it
                    }
                }
            }
            syncGuestLookup(ts)
            return if (isVipLogin) VibeReelRepository.VIP_UGX_ACCOUNT_NUMBER else phoneDigits
        }
        _wallets.update { list ->
            list.map {
                if (it.id == GUEST_USER_ID) {
                    it.copy(currency = resolvedCurrency, updatedAt = ts)
                } else it
            }
        }
        return _wallets.value.firstOrNull { it.id == GUEST_USER_ID }?.accountNumber.orEmpty()
    }

    fun registerMyLookupPhone(phone: String): Result<String> {
        val rawPhone = phone.trim().take(32)
        if (rawPhone.isNotEmpty() && ContactsHelper.normalizePhoneDigits(rawPhone).length < 6) {
            return Result.failure(IllegalArgumentException("Enter a valid phone number (at least 6 digits)"))
        }
        val activeCurrency = _wallets.value.firstOrNull { it.id == GUEST_USER_ID }?.currency
        val dialDigits = com.example.data.model.CountryCurrencyHelper.findByCurrency(activeCurrency)
            ?.dialCode?.filter { it.isDigit() }?.ifBlank { "256" } ?: "256"
        val cleanPhone = if (rawPhone.isNotEmpty()) {
            com.example.auth.PhoneLoginHelper.toE164Phone(rawPhone, dialDigits).take(32)
        } else ""
        _myLookupPhone.value = cleanPhone
        syncGuestLookup(System.currentTimeMillis())
        return Result.success(cleanPhone)
    }

    private fun syncGuestLookup(ts: Long) {
        val prof = _userProfile.value
        val wallet = _wallets.value.firstOrNull { it.id == GUEST_USER_ID }
        val entries = UserLookupHelper.buildEntriesForUser(
            uid = GUEST_USER_ID,
            displayName = prof?.displayName ?: wallet?.name ?: "Guest Creator",
            handle = prof?.handle?.takeIf { it.isNotBlank() } ?: wallet?.handle.orEmpty(),
            accountNumber = wallet?.accountNumber ?: "",
            phoneNumber = _myLookupPhone.value,
            updatedAt = ts
        )
        _userLookup.update { existing ->
            existing.filterNot { it.ownerUid == GUEST_USER_ID } + entries
        }
    }

    private fun roundCents(value: Double): Double = (value * 100.0).roundToLong() / 100.0

    companion object {
        const val GUEST_USER_ID = "guest_local_user"

        private fun buildStarterReels(ts: Long): List<Reel> {
            val starterCreators = listOf(
                Triple("@kairo_lens", "Kairo Vance", "#FF2D55"),
                Triple("@nova_moves", "Nova Chen", "#00F0FF"),
                Triple("@mira_audio", "Mira Studio", "#8B5CF6"),
                Triple("@zane_cuts", "Zane Ortiz", "#10B981"),
                Triple("@echo_frames", "Echo Motion", "#F59E0B"),
                Triple("@lumen_clips", "Lumen Visuals", "#FF2D55"),
                Triple("@maya_design", "Maya Lin", "#00F0FF"),
                Triple("@jordan_arch", "Jordan Blake", "#38BDF8"),
                Triple("@samira_beats", "Samira Patel", "#10B981"),
                Triple("@atlas_film", "Atlas Cinema", "#8B5CF6"),
                Triple("@soren_color", "Soren Grade", "#F59E0B"),
                Triple("@studio_films", "Studio Films", "#FF2D55")
            )
            val starterVideos = listOf(
                Triple("https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4", "Chasing botanical golden hour motion. Shot handheld at 60fps #cinematography #zr", VibeReelCatalog.sounds[0].title),
                Triple("https://flutter.github.io/assets-for-api-docs/assets/videos/butterfly.mp4", "Monarch wing speed ramp & emerald color grade breakdown #travel #edit", VibeReelCatalog.sounds[1].title),
                Triple("https://test-videos.co.uk/vids/jellyfish/mp4/h264/360/Jellyfish_360_10s_1MB.mp4", "Bioluminescent pulse synced cleanly to the snare drop #music #zr", VibeReelCatalog.sounds[3].title),
                Triple("https://flutter.github.io/assets-for-api-docs/assets/videos/bee.mp4", "Sunday studio ritual: sunlit macro lens, lo-fi chords, zero rush #lifestyle #music", VibeReelCatalog.sounds[2].title),
                Triple("https://test-videos.co.uk/vids/bigbuckbunny/mp4/h264/360/Big_Buck_Bunny_360_10s_1MB.mp4", "Testing focus pulls & keyframe pacing on our mobile cinema rig #tech #cinematography", VibeReelCatalog.sounds[0].title),
                Triple("https://interactive-examples.mdn.mozilla.net/media/cc0-videos/friday.mp4", "Afternoon studio sprint straight into twilight grading #travel #edit", VibeReelCatalog.sounds[1].title),
                Triple("https://storage.googleapis.com/exoplayer-test-media-0/BigBuckBunny_320x180.mp4", "3D character animation pass & keyframe lighting breakdown #edit #zr", VibeReelCatalog.sounds[4].title),
                Triple("https://media.w3.org/2010/05/video/movie_300.mp4", "Architectural light study & spatial room acoustic pass #architecture #tech", VibeReelCatalog.sounds[2].title),
                Triple("https://media.w3.org/2010/05/sintel/trailer.mp4", "Epic fantasy color grading before & after LUT compare #cinematography #edit", VibeReelCatalog.sounds[0].title),
                Triple("https://test-videos.co.uk/vids/sintel/mp4/h264/360/Sintel_360_10s_1MB.mp4", "Wide anamorphic crop & film grain texture test #travel #lifestyle", VibeReelCatalog.sounds[3].title),
                Triple("https://download.blender.org/durian/trailer/sintel_trailer-480p.mp4", "VFX compositing layers and futuristic skyline tracking #tech #cinematography", VibeReelCatalog.sounds[1].title),
                Triple("https://storage.googleapis.com/exoplayer-test-media-0/BigBuckBunny_320x180.mp4", "Behind the scenes: mastering 4:3/16:9 adaptive reel exports on ZR #lifestyle #zr", VibeReelCatalog.sounds[4].title)
            )
            return starterVideos.mapIndexed { idx, videoTriple ->
                val creator = starterCreators[idx]
                val tags = Regex("#[a-zA-Z0-9_]+")
                    .findAll(videoTriple.second)
                    .map { it.value.lowercase() }
                    .distinct()
                    .take(8)
                    .toList()
                Reel(
                    id = "starter_reel_${idx + 1}",
                    userId = GUEST_USER_ID,
                    creatorHandle = creator.first,
                    creatorName = creator.second,
                    videoUrl = videoTriple.first,
                    caption = videoTriple.second,
                    soundTitle = videoTriple.third,
                    hashtags = tags,
                    accentColorHex = creator.third,
                    visibility = "public",
                    createdAt = ts - (idx * 60_000L),
                    updatedAt = ts - (idx * 60_000L)
                )
            }
        }

        private fun buildStarterAds(ts: Long): List<AdCampaign> = listOf(
            AdCampaign(
                id = "ad_starter_1",
                reelId = "starter_reel_1",
                campaignTitle = "Midnight Neon Cinema Lens",
                goal = "Views",
                targetAudience = "#cinematography",
                dailyBudget = 20.0,
                totalBudget = 100.0,
                impressions = 14820L,
                clicks = 642L,
                status = "ACTIVE",
                createdAt = ts,
                updatedAt = ts
            ),
            AdCampaign(
                id = "ad_starter_2",
                reelId = "starter_reel_11",
                campaignTitle = "Studio Pro Suite",
                goal = "Clicks",
                targetAudience = "#architecture",
                dailyBudget = 25.0,
                totalBudget = 125.0,
                impressions = 9410L,
                clicks = 418L,
                status = "ACTIVE",
                createdAt = ts - 5_000L,
                updatedAt = ts - 5_000L
            )
        )
    }
}
