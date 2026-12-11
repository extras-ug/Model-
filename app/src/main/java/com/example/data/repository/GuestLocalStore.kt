package com.example.data.repository

import com.example.data.model.AdCampaign
import com.example.data.model.BankAccount
import com.example.data.model.BankTransaction
import com.example.data.model.LoanRecord
import com.example.data.model.PersonAccount
import com.example.data.model.Reel
import com.example.data.model.ReelComment
import com.example.data.model.SavedMoleculeRecord
import com.example.data.model.SavingsVault
import com.example.data.model.TechProjectRecord
import com.example.data.model.TechProjectType
import com.example.data.model.TransactionCategory
import com.example.data.model.UserProfile
import com.example.data.model.VibeReelCatalog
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
 */
class GuestLocalStore {
    private val now = System.currentTimeMillis()

    private val _userProfile = MutableStateFlow<UserProfile?>(
        UserProfile(
            userId = GUEST_USER_ID,
            handle = "@elijah_guest",
            displayName = "Guest Creator",
            bio = "Using Elijah locally without login • Sign in with Google anytime to sync",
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

    private val _bankAccount = MutableStateFlow<BankAccount?>(
        BankAccount(
            accountId = VibeReelRepository.PRIMARY_BANK_ACCOUNT_ID,
            accountNumber = "0710884216",
            accountHolder = "Guest Creator",
            tierLabel = "Elijah Checking • Guest Mode",
            balance = 2450.0,
            currency = "USD",
            cardFrozen = false,
            virtualCardLast4 = "8419",
            monthlySpendLimit = 5000.0,
            updatedAt = now
        )
    )

    private val _people = MutableStateFlow(buildStarterPeople(now))
    private val _transactions = MutableStateFlow(buildStarterTransactions(now))
    private val _vaults = MutableStateFlow(buildStarterVaults(now))
    private val _loans = MutableStateFlow<List<LoanRecord>>(emptyList())
    private val _adCampaigns = MutableStateFlow(buildStarterAds(now))
    private val _studioExports = MutableStateFlow<List<StudioExportRecord>>(emptyList())
    private val _archProject = MutableStateFlow<Triple<String, Float, Pair<Float, List<ArchitectureRoom>>>?>(null)
    private val _savedMolecules = MutableStateFlow<List<SavedMoleculeRecord>>(emptyList())
    private val _techProjects = MutableStateFlow<List<TechProjectRecord>>(emptyList())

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

    fun observeBankAccount(): Flow<BankAccount?> = _bankAccount.asStateFlow()
    fun observePeople(): Flow<List<PersonAccount>> = _people.map { list ->
        list.sortedWith(compareByDescending<PersonAccount> { it.isOwner }.thenBy { it.createdAt })
    }

    fun observeTransactions(): Flow<List<BankTransaction>> = _transactions.map { list ->
        list.sortedByDescending { it.createdAt }
    }

    fun observeTransactionsForPerson(personId: String): Flow<List<BankTransaction>> = _transactions.map { list ->
        list.filter { it.personId == personId }.sortedByDescending { it.createdAt }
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
        return Result.success(Unit)
    }

    fun publishReel(
        videoUrl: String,
        caption: String,
        soundTitle: String,
        hashtags: List<String>,
        accentColorHex: String,
        visibility: String,
        profile: UserProfile?
    ): Result<String> {
        val cleanUrl = videoUrl.trim().take(1000)
        if (cleanUrl.isEmpty()) return Result.failure(IllegalArgumentException("Please choose a video first."))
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
            creatorHandle = profile?.handle?.takeIf { it.length in 2..32 } ?: "@elijah_guest",
            creatorName = profile?.displayName?.takeIf { it.isNotBlank() }?.take(50) ?: "Guest Creator",
            creatorAvatarUrl = profile?.avatarUrl,
            videoUrl = cleanUrl,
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
            authorHandle = profile?.handle?.takeIf { it.length in 2..32 } ?: "@elijah_guest",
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

    fun addPerson(
        name: String,
        handle: String,
        initialBalance: Double,
        customAccountId: String = ""
    ): Result<PersonAccount> {
        val cleanName = name.trim().take(48)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Enter person's name"))
        val formattedHandle = handle.trim()
            .ifBlank { "@${cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_")}" }
            .let { if (it.startsWith("@")) it else "@$it" }
            .take(32)
            .let { if (it.length >= 2) it else "@user" }
        val normalizedCustomId = customAccountId.trim().replace(Regex("\\s+"), "").take(24)
        if (normalizedCustomId.isNotEmpty() && _people.value.any { it.accountNumber == normalizedCustomId }) {
            return Result.failure(IllegalArgumentException("Elijah ID $normalizedCustomId is already assigned"))
        }
        val roundedBalance = roundCents(initialBalance.coerceAtLeast(0.0))
        val palette = listOf("#00F0FF", "#FF2D55", "#10B981", "#8B5CF6", "#F59E0B")
        val accent = palette[_people.value.size % palette.size]
        val acctId = normalizedCustomId.ifBlank { "07${(10000000..99999999).random()}" }
        val ts = System.currentTimeMillis()
        val person = PersonAccount(
            id = "person_${UUID.randomUUID()}",
            name = cleanName,
            handle = formattedHandle,
            accountNumber = acctId,
            balance = roundedBalance,
            accentColorHex = accent,
            isOwner = false,
            createdAt = ts,
            updatedAt = ts
        )
        _people.update { it + person }
        if (roundedBalance > 0.0) {
            appendTx(
                personId = person.id,
                counterpartyId = "bank_treasury",
                counterpartyName = "Opening Deposit",
                title = "Account Funded",
                subtitle = "ID $acctId initial balance for $cleanName".take(160),
                category = TransactionCategory.DEPOSIT,
                amount = roundedBalance,
                isCredit = true
            )
        }
        return Result.success(person)
    }

    fun depositToPerson(personId: String, amount: Double, sourceLabel: String): Result<Unit> {
        if (amount <= 0.0) return Result.failure(IllegalArgumentException("Amount must be greater than zero"))
        val rounded = roundCents(amount)
        val target = _people.value.firstOrNull { it.id == personId }
            ?: return Result.failure(IllegalStateException("Person account not found"))
        val cleanSource = sourceLabel.trim().ifBlank { "Instant Deposit" }.take(60)
        val ts = System.currentTimeMillis()
        _people.update { list ->
            list.map { if (it.id == personId) it.copy(balance = roundCents(it.balance + rounded), updatedAt = ts) else it }
        }
        if (target.isOwner) {
            updateOwnerBankBalance(roundCents((_bankAccount.value?.balance ?: 0.0) + rounded))
        }
        appendTx(
            personId = personId,
            counterpartyId = "external_funding",
            counterpartyName = cleanSource,
            title = "Deposit Added",
            subtitle = cleanSource,
            category = TransactionCategory.DEPOSIT,
            amount = rounded,
            isCredit = true
        )
        return Result.success(Unit)
    }

    fun transferBetweenPeople(
        fromPersonId: String,
        toPersonId: String,
        amount: Double,
        note: String
    ): Result<Unit> {
        if (fromPersonId == toPersonId) return Result.failure(IllegalArgumentException("Choose two different people for transfer"))
        if (amount <= 0.0) return Result.failure(IllegalArgumentException("Amount must be greater than zero"))
        val rounded = roundCents(amount)
        val cleanNote = note.trim().ifBlank { "Elijah P2P Transfer" }.take(80)
        val from = _people.value.firstOrNull { it.id == fromPersonId }
            ?: return Result.failure(IllegalStateException("Sender not found"))
        val to = _people.value.firstOrNull { it.id == toPersonId }
            ?: return Result.failure(IllegalStateException("Recipient not found"))
        if (from.balance < rounded) {
            return Result.failure(IllegalArgumentException("${from.name} has insufficient funds ($${"%,.2f".format(from.balance)})"))
        }
        val ts = System.currentTimeMillis()
        _people.update { list ->
            list.map {
                when (it.id) {
                    fromPersonId -> it.copy(balance = roundCents(it.balance - rounded), updatedAt = ts)
                    toPersonId -> it.copy(balance = roundCents(it.balance + rounded), updatedAt = ts)
                    else -> it
                }
            }
        }
        if (from.isOwner || to.isOwner) {
            val delta = if (from.isOwner) -rounded else rounded
            updateOwnerBankBalance(roundCents(((_bankAccount.value?.balance ?: 0.0) + delta).coerceAtLeast(0.0)))
        }
        appendTx(
            personId = fromPersonId,
            counterpartyId = toPersonId,
            counterpartyName = to.name.take(80),
            title = "Sent to ${to.name} (ID ${to.accountNumber})".take(120),
            subtitle = cleanNote,
            category = TransactionCategory.TRANSFER,
            amount = rounded,
            isCredit = false
        )
        appendTx(
            personId = toPersonId,
            counterpartyId = fromPersonId,
            counterpartyName = from.name.take(80),
            title = "Received from ${from.name} (ID ${from.accountNumber})".take(120),
            subtitle = cleanNote,
            category = TransactionCategory.TRANSFER,
            amount = rounded,
            isCredit = true
        )
        return Result.success(Unit)
    }

    fun transferByAccountId(
        fromPersonId: String,
        recipientAccountId: String,
        recipientNameIfNew: String,
        amount: Double,
        note: String
    ): Result<PersonAccount> {
        val cleanId = recipientAccountId.trim().replace(Regex("\\s+"), "").take(24)
        if (cleanId.isEmpty()) return Result.failure(IllegalArgumentException("Enter an Elijah Account ID (e.g. 0732884216)"))
        if (amount <= 0.0) return Result.failure(IllegalArgumentException("Amount must be greater than zero"))
        val from = _people.value.firstOrNull { it.id == fromPersonId }
            ?: return Result.failure(IllegalStateException("Sender not found"))
        if (from.accountNumber.equals(cleanId, ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Recipient ID must be different from sender ID"))
        }
        val toPerson = _people.value.firstOrNull { it.accountNumber == cleanId } ?: run {
            val resolvedName = recipientNameIfNew.trim().ifBlank { "ID $cleanId" }.take(48)
            addPerson(
                name = resolvedName,
                handle = "@id_${cleanId.takeLast(6).lowercase()}",
                initialBalance = 0.0,
                customAccountId = cleanId
            ).getOrElse { return Result.failure(it) }
        }
        val cleanNote = note.trim().ifBlank { "Elijah ID Transfer -> $cleanId" }.take(80)
        transferBetweenPeople(fromPersonId, toPerson.id, roundCents(amount), cleanNote)
            .onFailure { return Result.failure(it) }
        val updatedRecipient = _people.value.firstOrNull { it.id == toPerson.id } ?: toPerson
        return Result.success(updatedRecipient)
    }

    fun payServiceBill(serviceName: String, reference: String, amount: Double): Result<Unit> {
        val cleanService = serviceName.trim().take(48)
        val cleanRef = reference.trim().take(48)
        if (cleanService.isEmpty() || cleanRef.isEmpty()) return Result.failure(IllegalArgumentException("Enter service details"))
        if (amount <= 0.0) return Result.failure(IllegalArgumentException("Amount must be greater than zero"))
        val bank = _bankAccount.value ?: return Result.failure(IllegalStateException("Bank account unavailable"))
        if (bank.cardFrozen) return Result.failure(IllegalStateException("Your card & payments are frozen. Unfreeze card first."))
        val rounded = roundCents(amount)
        if (bank.balance < rounded) return Result.failure(IllegalArgumentException("Insufficient bank balance"))
        updateOwnerBalances(roundCents(bank.balance - rounded))
        appendTx(
            personId = VibeReelRepository.OWNER_PERSON_ID,
            counterpartyId = "utility_biller",
            counterpartyName = cleanService,
            title = cleanService,
            subtitle = "Ref: $cleanRef",
            category = TransactionCategory.UTILITY,
            amount = rounded,
            isCredit = false
        )
        return Result.success(Unit)
    }

    fun claimCreatorEarnings(totalLikes: Long): Result<Double> {
        val bonus = roundCents((totalLikes.coerceAtLeast(10L) * 0.35).coerceIn(12.0, 250.0))
        val bal = _bankAccount.value?.balance ?: 0.0
        updateOwnerBalances(roundCents(bal + bonus))
        appendTx(
            personId = VibeReelRepository.OWNER_PERSON_ID,
            counterpartyId = "creator_fund",
            counterpartyName = "Elijah Creator Fund",
            title = "Creator Rewards Claimed",
            subtitle = "Monetization payout from reel engagement",
            category = TransactionCategory.REWARD,
            amount = bonus,
            isCredit = true
        )
        return Result.success(bonus)
    }

    fun toggleCardFrozen(): Result<Boolean> {
        val bank = _bankAccount.value ?: return Result.failure(IllegalStateException("Account not found"))
        val next = !bank.cardFrozen
        _bankAccount.value = bank.copy(cardFrozen = next, updatedAt = System.currentTimeMillis())
        return Result.success(next)
    }

    fun updateCardSpendLimit(limit: Double): Result<Unit> {
        if (limit !in 100.0..25000.0) return Result.failure(IllegalArgumentException("Limit must be between $100 and $25,000"))
        _bankAccount.update { it?.copy(monthlySpendLimit = roundCents(limit), updatedAt = System.currentTimeMillis()) }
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
        val bank = _bankAccount.value ?: return Result.failure(IllegalStateException("Bank account unavailable"))
        if (bank.balance < roundedDeposit) return Result.failure(IllegalArgumentException("Insufficient bank balance for initial deposit"))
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
            updateOwnerBalances(roundCents(bank.balance - roundedDeposit))
            appendTx(
                personId = VibeReelRepository.OWNER_PERSON_ID,
                counterpartyId = vault.id,
                counterpartyName = cleanName,
                title = "Saved to $cleanName",
                subtitle = "Initial vault deposit (${apyPercent}% APY)",
                category = TransactionCategory.SAVINGS,
                amount = roundedDeposit,
                isCredit = false
            )
        }
        return Result.success(Unit)
    }

    fun depositToSavingsVault(vault: SavingsVault, amount: Double): Result<Unit> {
        if (amount <= 0.0) return Result.failure(IllegalArgumentException("Amount must be greater than zero"))
        val rounded = roundCents(amount)
        val bank = _bankAccount.value ?: return Result.failure(IllegalStateException("Bank account unavailable"))
        if (bank.balance < rounded) return Result.failure(IllegalArgumentException("Insufficient bank balance"))
        val ts = System.currentTimeMillis()
        updateOwnerBalances(roundCents(bank.balance - rounded))
        _vaults.update { list ->
            list.map { if (it.id == vault.id) it.copy(savedAmount = roundCents(it.savedAmount + rounded), updatedAt = ts) else it }
        }
        appendTx(
            personId = VibeReelRepository.OWNER_PERSON_ID,
            counterpartyId = vault.id,
            counterpartyName = vault.name.take(80),
            title = "Saved to ${vault.name}".take(120),
            subtitle = "${vault.apyPercent}% APY Vault transfer",
            category = TransactionCategory.SAVINGS,
            amount = rounded,
            isCredit = false
        )
        return Result.success(Unit)
    }

    fun withdrawFromSavingsVault(vault: SavingsVault, amount: Double): Result<Unit> {
        if (amount <= 0.0) return Result.failure(IllegalArgumentException("Amount must be greater than zero"))
        val rounded = roundCents(amount)
        val current = _vaults.value.firstOrNull { it.id == vault.id }
            ?: return Result.failure(IllegalStateException("Vault not found"))
        if (current.savedAmount < rounded) return Result.failure(IllegalArgumentException("Insufficient balance in ${vault.name}"))
        val bank = _bankAccount.value ?: return Result.failure(IllegalStateException("Bank account unavailable"))
        val ts = System.currentTimeMillis()
        updateOwnerBalances(roundCents(bank.balance + rounded))
        _vaults.update { list ->
            list.map { if (it.id == vault.id) it.copy(savedAmount = roundCents(it.savedAmount - rounded), updatedAt = ts) else it }
        }
        appendTx(
            personId = VibeReelRepository.OWNER_PERSON_ID,
            counterpartyId = vault.id,
            counterpartyName = vault.name.take(80),
            title = "Withdrew from ${vault.name}".take(120),
            subtitle = "Transferred back to Elijah Checking",
            category = TransactionCategory.SAVINGS,
            amount = rounded,
            isCredit = true
        )
        return Result.success(Unit)
    }

    fun claimVaultInterest(vault: SavingsVault): Result<Double> {
        val current = _vaults.value.firstOrNull { it.id == vault.id }
            ?: return Result.failure(IllegalStateException("Vault not found"))
        val interest = roundCents((current.savedAmount * (current.apyPercent / 100.0) / 12.0).coerceAtLeast(1.25))
        val ts = System.currentTimeMillis()
        _vaults.update { list ->
            list.map { if (it.id == vault.id) it.copy(savedAmount = roundCents(it.savedAmount + interest), updatedAt = ts) else it }
        }
        appendTx(
            personId = VibeReelRepository.OWNER_PERSON_ID,
            counterpartyId = vault.id,
            counterpartyName = vault.name.take(80),
            title = "Interest Earned: ${vault.name}".take(120),
            subtitle = "${vault.apyPercent}% APY monthly yield",
            category = TransactionCategory.REWARD,
            amount = interest,
            isCredit = true
        )
        return Result.success(interest)
    }

    fun applyForLoan(purpose: String, amount: Double, termMonths: Int): Result<Unit> {
        val cleanPurpose = purpose.trim().take(60).ifBlank { "Creator Growth Loan" }
        if (amount !in 50.0..5000.0) return Result.failure(IllegalArgumentException("Loan amount must be between $50 and $5,000"))
        if (termMonths !in listOf(3, 6, 12)) return Result.failure(IllegalArgumentException("Choose 3, 6, or 12 months"))
        val bank = _bankAccount.value ?: return Result.failure(IllegalStateException("Bank account unavailable"))
        val roundedPrincipal = roundCents(amount)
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
        updateOwnerBalances(roundCents(bank.balance + roundedPrincipal))
        _loans.update { listOf(loan) + it }
        appendTx(
            personId = VibeReelRepository.OWNER_PERSON_ID,
            counterpartyId = "elijah_credit",
            counterpartyName = "Elijah Credit",
            title = "Loan Disbursed: $cleanPurpose".take(120),
            subtitle = "$termMonths mo @ $apr% APR • Credited to Bank",
            category = TransactionCategory.LOAN,
            amount = roundedPrincipal,
            isCredit = true
        )
        return Result.success(Unit)
    }

    fun repayLoan(loan: LoanRecord, amount: Double): Result<Unit> {
        if (loan.status != "ACTIVE" || loan.remainingAmount <= 0.0) {
            return Result.failure(IllegalArgumentException("Loan is already paid off"))
        }
        if (amount <= 0.0) return Result.failure(IllegalArgumentException("Repayment amount must be positive"))
        val bank = _bankAccount.value ?: return Result.failure(IllegalStateException("Bank account unavailable"))
        val current = _loans.value.firstOrNull { it.id == loan.id }
            ?: return Result.failure(IllegalStateException("Loan unavailable"))
        val payment = roundCents(amount.coerceAtMost(current.remainingAmount))
        if (bank.balance < payment) return Result.failure(IllegalArgumentException("Insufficient bank balance for repayment"))
        val newRemaining = roundCents((current.remainingAmount - payment).coerceAtLeast(0.0))
        val newStatus = if (newRemaining <= 0.01) "PAID" else "ACTIVE"
        val finalRemaining = if (newStatus == "PAID") 0.0 else newRemaining
        val ts = System.currentTimeMillis()
        updateOwnerBalances(roundCents(bank.balance - payment))
        _loans.update { list ->
            list.map {
                if (it.id == loan.id) it.copy(remainingAmount = finalRemaining, status = newStatus, updatedAt = ts) else it
            }
        }
        appendTx(
            personId = VibeReelRepository.OWNER_PERSON_ID,
            counterpartyId = loan.id,
            counterpartyName = "Elijah Credit",
            title = "Loan Repayment: ${loan.purpose}".take(120),
            subtitle = if (newStatus == "PAID") "Paid in full" else "Remaining: $${"%.2f".format(finalRemaining)}",
            category = TransactionCategory.LOAN,
            amount = payment,
            isCredit = false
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
        val bank = _bankAccount.value ?: return Result.failure(IllegalStateException("Bank account unavailable"))
        if (bank.balance < totalBudget) return Result.failure(IllegalArgumentException("Insufficient bank balance (needs $${"%.2f".format(totalBudget)})"))
        val cleanTitle = campaignTitle.trim().take(60).ifBlank { "Reel Boost Campaign" }
        val cleanAudience = targetAudience.trim().ifBlank { "#elijah" }.take(64)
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
        updateOwnerBalances(roundCents(bank.balance - totalBudget))
        _adCampaigns.update { listOf(campaign) + it }
        appendTx(
            personId = VibeReelRepository.OWNER_PERSON_ID,
            counterpartyId = "elijah_ads",
            counterpartyName = "Elijah Ads",
            title = "Ad Boost: $cleanTitle".take(120),
            subtitle = "$durationDays days • $goal • $cleanAudience".take(160),
            category = TransactionCategory.AD_SPEND,
            amount = totalBudget,
            isCredit = false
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
            projectName.trim().ifBlank { "Elijah Studio Loft" }.take(80),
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

    private fun updateOwnerBalances(nextBalance: Double) {
        updateOwnerBankBalance(nextBalance)
        val ts = System.currentTimeMillis()
        _people.update { list ->
            list.map { if (it.isOwner) it.copy(balance = nextBalance, updatedAt = ts) else it }
        }
    }

    private fun updateOwnerBankBalance(nextBalance: Double) {
        val ts = System.currentTimeMillis()
        _bankAccount.update { it?.copy(balance = nextBalance, updatedAt = ts) }
    }

    private fun appendTx(
        personId: String,
        counterpartyId: String,
        counterpartyName: String,
        title: String,
        subtitle: String,
        category: TransactionCategory,
        amount: Double,
        isCredit: Boolean
    ) {
        val tx = BankTransaction(
            id = "tx_${UUID.randomUUID()}",
            personId = personId,
            counterpartyId = counterpartyId,
            counterpartyName = counterpartyName,
            title = title,
            subtitle = subtitle,
            category = category,
            amount = amount,
            isCredit = isCredit,
            createdAt = System.currentTimeMillis()
        )
        _transactions.update { listOf(tx) + it }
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
                Triple("@elijah_studio", "Elijah Films", "#FF2D55")
            )
            val starterVideos = listOf(
                Triple("https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4", "Chasing botanical golden hour motion. Shot handheld at 60fps #cinematography #elijah", VibeReelCatalog.sounds[0].title),
                Triple("https://flutter.github.io/assets-for-api-docs/assets/videos/butterfly.mp4", "Monarch wing speed ramp & emerald color grade breakdown #travel #edit", VibeReelCatalog.sounds[1].title),
                Triple("https://test-videos.co.uk/vids/jellyfish/mp4/h264/360/Jellyfish_360_10s_1MB.mp4", "Bioluminescent pulse synced cleanly to the snare drop #music #elijah", VibeReelCatalog.sounds[3].title),
                Triple("https://flutter.github.io/assets-for-api-docs/assets/videos/bee.mp4", "Sunday studio ritual: sunlit macro lens, lo-fi chords, zero rush #lifestyle #music", VibeReelCatalog.sounds[2].title),
                Triple("https://test-videos.co.uk/vids/bigbuckbunny/mp4/h264/360/Big_Buck_Bunny_360_10s_1MB.mp4", "Testing focus pulls & keyframe pacing on our mobile cinema rig #tech #cinematography", VibeReelCatalog.sounds[0].title),
                Triple("https://interactive-examples.mdn.mozilla.net/media/cc0-videos/friday.mp4", "Afternoon studio sprint straight into twilight grading #travel #edit", VibeReelCatalog.sounds[1].title),
                Triple("https://media.w3.org/2010/05/bunny/trailer.mp4", "3D character animation pass & keyframe lighting breakdown #edit #elijah", VibeReelCatalog.sounds[4].title),
                Triple("https://media.w3.org/2010/05/video/movie_300.mp4", "Architectural light study & spatial room acoustic pass #architecture #tech", VibeReelCatalog.sounds[2].title),
                Triple("https://media.w3.org/2010/05/sintel/trailer.mp4", "Epic fantasy color grading before & after LUT compare #cinematography #edit", VibeReelCatalog.sounds[0].title),
                Triple("https://test-videos.co.uk/vids/sintel/mp4/h264/360/Sintel_360_10s_1MB.mp4", "Wide anamorphic crop & film grain texture test #travel #lifestyle", VibeReelCatalog.sounds[3].title),
                Triple("https://download.blender.org/durian/trailer/sintel_trailer-480p.mp4", "VFX compositing layers and futuristic skyline tracking #tech #cinematography", VibeReelCatalog.sounds[1].title),
                Triple("https://storage.googleapis.com/exoplayer-test-media-0/BigBuckBunny_320x180.mp4", "Behind the scenes: mastering 4:3/16:9 adaptive reel exports on Elijah #lifestyle #elijah", VibeReelCatalog.sounds[4].title)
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

        private fun buildStarterPeople(ts: Long): List<PersonAccount> = listOf(
            PersonAccount(
                id = VibeReelRepository.OWNER_PERSON_ID,
                name = "Guest Creator",
                handle = "@elijah_guest",
                accountNumber = "0710884216",
                balance = 2450.0,
                accentColorHex = "#FF2D55",
                isOwner = true,
                createdAt = ts,
                updatedAt = ts
            ),
            PersonAccount(
                id = "person_maya",
                name = "Maya Lin",
                handle = "@maya_design",
                accountNumber = "0732884216",
                balance = 920.0,
                accentColorHex = "#00F0FF",
                isOwner = false,
                createdAt = ts + 1,
                updatedAt = ts + 1
            ),
            PersonAccount(
                id = "person_kairo",
                name = "Kairo Vance",
                handle = "@kairo_lens",
                accountNumber = "0741902834",
                balance = 1380.0,
                accentColorHex = "#8B5CF6",
                isOwner = false,
                createdAt = ts + 2,
                updatedAt = ts + 2
            ),
            PersonAccount(
                id = "person_jordan",
                name = "Jordan Blake",
                handle = "@jordan_arch",
                accountNumber = "0758204190",
                balance = 640.0,
                accentColorHex = "#38BDF8",
                isOwner = false,
                createdAt = ts + 3,
                updatedAt = ts + 3
            ),
            PersonAccount(
                id = "person_samira",
                name = "Samira Patel",
                handle = "@samira_beats",
                accountNumber = "0764193025",
                balance = 1150.0,
                accentColorHex = "#10B981",
                isOwner = false,
                createdAt = ts + 4,
                updatedAt = ts + 4
            )
        )

        private fun buildStarterTransactions(ts: Long): List<BankTransaction> = listOf(
            BankTransaction(
                id = "tx_welcome_owner",
                personId = VibeReelRepository.OWNER_PERSON_ID,
                counterpartyId = "bank_treasury",
                counterpartyName = "Elijah Bank",
                title = "Elijah Checking Opening",
                subtitle = "Zero-fee checking credit",
                category = TransactionCategory.DEPOSIT,
                amount = 2000.0,
                isCredit = true,
                createdAt = ts
            ),
            BankTransaction(
                id = "tx_creator_payout_owner",
                personId = VibeReelRepository.OWNER_PERSON_ID,
                counterpartyId = "creator_fund",
                counterpartyName = "Elijah Creator Fund",
                title = "Reel Engagement Royalty",
                subtitle = "Creator Fund payout",
                category = TransactionCategory.REWARD,
                amount = 450.0,
                isCredit = true,
                createdAt = ts - 10_000L
            ),
            BankTransaction(
                id = "tx_maya_seed",
                personId = "person_maya",
                counterpartyId = "bank_treasury",
                counterpartyName = "Elijah Bank",
                title = "Studio Retainer Deposit",
                subtitle = "Graphic & CAD branding work",
                category = TransactionCategory.DEPOSIT,
                amount = 920.0,
                isCredit = true,
                createdAt = ts - 20_000L
            ),
            BankTransaction(
                id = "tx_kairo_seed",
                personId = "person_kairo",
                counterpartyId = "bank_treasury",
                counterpartyName = "Elijah Bank",
                title = "Camera Rental Settlement",
                subtitle = "Night shoot package",
                category = TransactionCategory.DEPOSIT,
                amount = 1380.0,
                isCredit = true,
                createdAt = ts - 30_000L
            ),
            BankTransaction(
                id = "tx_jordan_seed",
                personId = "person_jordan",
                counterpartyId = "bank_treasury",
                counterpartyName = "Elijah Bank",
                title = "Architecture CAD Retainer",
                subtitle = "Floor plan & BIM fee",
                category = TransactionCategory.DEPOSIT,
                amount = 640.0,
                isCredit = true,
                createdAt = ts - 40_000L
            ),
            BankTransaction(
                id = "tx_samira_seed",
                personId = "person_samira",
                counterpartyId = "bank_treasury",
                counterpartyName = "Elijah Bank",
                title = "Audio Stem Licensing",
                subtitle = "Royalty payout",
                category = TransactionCategory.DEPOSIT,
                amount = 1150.0,
                isCredit = true,
                createdAt = ts - 50_000L
            )
        )

        private fun buildStarterVaults(ts: Long): List<SavingsVault> = listOf(
            SavingsVault(
                id = "vault_studio_gear",
                name = "Studio Camera & Audio",
                targetAmount = 1500.0,
                savedAmount = 640.0,
                apyPercent = 6.5,
                accentColorHex = "#00F0FF",
                updatedAt = ts
            ),
            SavingsVault(
                id = "vault_emergency",
                name = "Emergency Reserve",
                targetAmount = 3000.0,
                savedAmount = 1120.0,
                apyPercent = 7.2,
                accentColorHex = "#10B981",
                updatedAt = ts
            )
        )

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
                campaignTitle = "Elijah Studio Pro Suite",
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
