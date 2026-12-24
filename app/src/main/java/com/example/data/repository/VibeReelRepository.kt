package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.R
import com.example.data.model.AdCampaign
import com.example.data.model.AppNotification
import com.example.data.model.BankAccount
import com.example.data.model.BankTransaction
import com.example.data.model.CallAudioClip
import com.example.data.model.CallSession
import com.example.data.model.ChatConversation
import com.example.data.model.ChatMessage
import com.example.data.model.CountryCurrencyHelper
import com.example.data.model.LabServiceTier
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
import com.example.studio.CreativeStudioCatalog
import com.example.studio.StudioExportRecord
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToLong

class VibeReelRepository(
    private val db: FirebaseFirestore?,
    private val userId: String,
    val isGuestMode: Boolean = false
) {
    constructor(context: Context, userId: String, isGuestMode: Boolean = false) : this(
        db = if (isGuestMode) null else FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id)),
        userId = userId,
        isGuestMode = isGuestMode
    )

    private val guestStore: GuestLocalStore? = if (isGuestMode) GuestLocalStore() else null

    fun guestLocalStore(): GuestLocalStore? = guestStore

    private fun firestoreDb(): FirebaseFirestore =
        requireNotNull(db) { "Cloud Firestore requires signing in with Google." }

    private fun userDoc() = firestoreDb().collection("users").document(requireUid())
    private fun reelsCol() = firestoreDb().collection("reels")

    // Authoritative platform-wide wallets & single Treasury disburser + shared ledger
    private fun walletAccountsCol() = firestoreDb().collection("wallet_accounts")
    private fun treasuryRef() = walletAccountsCol().document(TREASURY_ACCOUNT_ID)
    private fun vipUgxRef() = walletAccountsCol().document(VIP_UGX_ACCOUNT_ID)
    private fun myWalletRef() = walletAccountsCol().document(requireUid())
    private fun ledgerTxCol() = firestoreDb().collection("ledger_transactions")

    // Per-user subcollections
    private fun vaultsCol() = userDoc().collection("savings_vaults")
    private fun loansCol() = userDoc().collection("loans")
    private fun adsCol() = userDoc().collection("ad_campaigns")
    private fun exportsCol() = userDoc().collection("studio_exports")
    private fun archRef() = userDoc().collection("architecture_projects").document(DEFAULT_ARCH_PROJECT_ID)
    private fun moleculesCol() = userDoc().collection("molecules")
    private fun techProjectsCol() = userDoc().collection("tech_projects")
    private fun notificationsCol(targetUid: String = requireUid()) =
        firestoreDb().collection("users").document(targetUid).collection("notifications")
    private fun contactsCol() = userDoc().collection("contacts")
    private fun conversationsCol() = firestoreDb().collection("conversations")
    private fun callsCol() = firestoreDb().collection("calls")
    private fun userLookupCol() = firestoreDb().collection("user_lookup")

    // Database-backed catalogs
    private fun soundsCol() = firestoreDb().collection("app_sounds")
    private fun libraryClipsCol() = firestoreDb().collection("app_library_clips")
    private fun hashtagsCol() = firestoreDb().collection("app_hashtags")
    private fun scienceElementsCol() = firestoreDb().collection("science_elements")
    private fun sciencePresetsCol() = firestoreDb().collection("science_presets")
    private fun studioPresetsCol() = firestoreDb().collection("studio_presets")

    private fun requireUid(): String {
        val current = Firebase.auth.currentUser?.uid ?: userId
        require(current.isNotBlank() && isValidDocId(current)) { "User must be signed in." }
        return current
    }

    private fun isValidDocId(id: String): Boolean =
        id.length in 1..128 && id.matches(Regex("^[a-zA-Z0-9_\\-]+$"))

    // --- Real-Time Observers (.snapshots()) ---

    fun observeUserProfile(targetUid: String = userId): Flow<UserProfile?> =
        guestStore?.observeUserProfile() ?: firestoreDb().collection("users").document(targetUid)
            .snapshots()
            .map { FirestoreMapper.toUserProfile(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as Exception, OperationType.GET, "users/$targetUid")
            }

    fun observePublicReels(): Flow<List<Reel>> =
        guestStore?.observePublicReels() ?: reelsCol()
            .whereEqualTo("visibility", "public")
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { FirestoreMapper.toReel(it) }
                    .sortedByDescending { it.createdAt }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as Exception, OperationType.LIST, "reels?visibility=public")
            }

    fun observeMyReels(targetUid: String = userId): Flow<List<Reel>> =
        guestStore?.observeMyReels() ?: reelsCol()
            .whereEqualTo("userId", targetUid)
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { FirestoreMapper.toReel(it) }
                    .filterNot { it.id.startsWith("starter_reel_") }
                    .sortedByDescending { it.createdAt }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as Exception, OperationType.LIST, "reels?userId=$targetUid")
            }

    fun observeLikedReelIds(): Flow<Set<String>> =
        guestStore?.observeLikedReelIds() ?: userDoc().collection("liked_reels")
            .snapshots()
            .map { snap -> snap.documents.map { it.id }.toSet() }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as Exception, OperationType.LIST, "users/$userId/liked_reels")
            }

    fun observeSavedReelIds(): Flow<Set<String>> =
        guestStore?.observeSavedReelIds() ?: userDoc().collection("saved_reels")
            .snapshots()
            .map { snap -> snap.documents.map { it.id }.toSet() }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as Exception, OperationType.LIST, "users/$userId/saved_reels")
            }

    fun observeFollowingIds(): Flow<Set<String>> =
        guestStore?.observeFollowingIds() ?: userDoc().collection("following")
            .snapshots()
            .map { snap -> snap.documents.map { it.id }.toSet() }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as Exception, OperationType.LIST, "users/$userId/following")
            }

    fun observeComments(reelId: String, isPrivateOwnerOnly: Boolean = false): Flow<List<ReelComment>> {
        guestStore?.let { return it.observeComments(reelId) }
        val base = reelsCol().document(reelId).collection("comments")
        val query = if (isPrivateOwnerOnly) {
            base.whereEqualTo("userId", requireUid())
        } else {
            base.whereEqualTo("reelVisibility", "public")
        }
        return query.snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { FirestoreMapper.toReelComment(it) }
                    .sortedBy { it.createdAt }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as Exception, OperationType.LIST, "reels/$reelId/comments")
            }
    }

    fun observeBankAccount(): Flow<BankAccount?> =
        guestStore?.observeBankAccount() ?: myWalletRef()
            .snapshots()
            .map { FirestoreMapper.toBankAccountFromWallet(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as Exception, OperationType.GET, "wallet_accounts/$userId")
            }

    fun observePeople(): Flow<List<PersonAccount>> {
        guestStore?.let { return it.observePeople() }
        val currentUser = Firebase.auth.currentUser
        val uid = currentUser?.uid ?: userId
        val phone = currentUser?.phoneNumber
        val email = currentUser?.email
        val isOwnerViewer = isVipUgxOwner(phone, email)
        val query = if (isOwnerViewer) {
            walletAccountsCol()
        } else {
            // Non-owners only ever query their own wallet so VIP accounts are never listed or exposed
            walletAccountsCol().whereEqualTo("ownerUid", uid)
        }
        return query
            .snapshots()
            .map { snap ->
                val activeUser = Firebase.auth.currentUser
                val activeUid = activeUser?.uid ?: uid
                val activePhone = activeUser?.phoneNumber ?: phone
                val activeEmail = activeUser?.email ?: email
                snap.documents
                    .mapNotNull { FirestoreMapper.toWalletPersonAccount(it, activeUid, activePhone, activeEmail) }
                    .filter { !it.isTreasury && it.isOwner }
                    .sortedWith(
                        compareByDescending<PersonAccount> { it.id == activeUid }
                            .thenByDescending { it.id == VIP_UGX_ACCOUNT_ID }
                            .thenBy { it.createdAt }
                    )
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as Exception, OperationType.LIST, "wallet_accounts")
            }
    }

    fun observeTransactions(): Flow<List<BankTransaction>> {
        guestStore?.let { return it.observeTransactions() }
        val uid = Firebase.auth.currentUser?.uid ?: userId
        return ledgerTxCol()
            .whereArrayContains("participantUids", uid)
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { FirestoreMapper.toLedgerTransaction(it, uid) }
                    .sortedByDescending { it.createdAt }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as Exception, OperationType.LIST, "ledger_transactions?uid=$uid")
            }
    }

    fun observeTransactionsForPerson(accountId: String): Flow<List<BankTransaction>> {
        guestStore?.let { return it.observeTransactionsForPerson(accountId) }
        val uid = Firebase.auth.currentUser?.uid ?: userId
        return ledgerTxCol()
            .whereArrayContains("participantUids", uid)
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { FirestoreMapper.toLedgerTransaction(it, accountId) }
                    .filter {
                        it.fromAccountId == accountId ||
                            it.toAccountId == accountId ||
                            (accountId == uid && (it.fromAccountId.startsWith("vault_") || it.toAccountId.startsWith("vault_")))
                    }
                    .sortedByDescending { it.createdAt }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as Exception, OperationType.LIST, "ledger_transactions?accountId=$accountId")
            }
    }

    fun observeSavingsVaults(): Flow<List<SavingsVault>> =
        guestStore?.observeSavingsVaults() ?: vaultsCol()
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { FirestoreMapper.toSavingsVault(it) }
                    .sortedByDescending { it.updatedAt }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as Exception, OperationType.LIST, "users/$userId/savings_vaults")
            }

    fun observeLoans(): Flow<List<LoanRecord>> =
        guestStore?.observeLoans() ?: loansCol()
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { FirestoreMapper.toLoanRecord(it) }
                    .sortedByDescending { it.createdAt }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as Exception, OperationType.LIST, "users/$userId/loans")
            }

    fun observeAdCampaigns(): Flow<List<AdCampaign>> =
        guestStore?.observeAdCampaigns() ?: adsCol()
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { FirestoreMapper.toAdCampaign(it) }
                    .sortedByDescending { it.createdAt }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as Exception, OperationType.LIST, "users/$userId/ad_campaigns")
            }

    fun observeStudioExports(): Flow<List<StudioExportRecord>> =
        guestStore?.observeStudioExports() ?: exportsCol()
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { FirestoreMapper.toStudioExport(it) }
                    .sortedByDescending { it.createdAt }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as Exception, OperationType.LIST, "users/$userId/studio_exports")
            }

    fun observeArchitectureProject(): Flow<Triple<String, Float, Pair<Float, List<ArchitectureRoom>>>?> =
        guestStore?.observeArchitectureProject() ?: archRef()
            .snapshots()
            .map { FirestoreMapper.toArchitectureProject(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as Exception, OperationType.GET, "users/$userId/architecture_projects/$DEFAULT_ARCH_PROJECT_ID")
            }

    fun observeSavedMolecules(): Flow<List<SavedMoleculeRecord>> =
        guestStore?.observeSavedMolecules() ?: moleculesCol()
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { FirestoreMapper.toSavedMolecule(it) }
                    .sortedByDescending { it.updatedAt }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as Exception, OperationType.LIST, "users/$userId/molecules")
            }

    fun observeTechProjects(): Flow<List<TechProjectRecord>> =
        guestStore?.observeTechProjects() ?: techProjectsCol()
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { FirestoreMapper.toTechProject(it) }
                    .sortedByDescending { it.updatedAt }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as Exception, OperationType.LIST, "users/$userId/tech_projects")
            }

    // --- Catalog Real-Time Observers ---

    fun observeSounds(): Flow<List<SoundTrack>> =
        guestStore?.observeSounds() ?: soundsCol()
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { FirestoreMapper.toSoundTrack(it) }
                    .sortedBy { it.first }
                    .map { it.second }
                    .ifEmpty { VibeReelCatalog.sounds }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "observeSounds fallback", error)
                emit(VibeReelCatalog.sounds)
            }

    fun observeLibraryClips(): Flow<List<LibraryVideoClip>> =
        guestStore?.observeLibraryClips() ?: libraryClipsCol()
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { FirestoreMapper.toLibraryVideoClip(it) }
                    .sortedBy { it.first }
                    .map { it.second }
                    .ifEmpty { VibeReelCatalog.libraryVideoClips }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "observeLibraryClips fallback", error)
                emit(VibeReelCatalog.libraryVideoClips)
            }

    fun observeTrendingHashtags(): Flow<List<String>> =
        guestStore?.observeTrendingHashtags() ?: hashtagsCol()
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { FirestoreMapper.toHashtag(it) }
                    .sortedBy { it.first }
                    .map { it.second }
                    .ifEmpty { VibeReelCatalog.trendingHashtags }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "observeTrendingHashtags fallback", error)
                emit(VibeReelCatalog.trendingHashtags)
            }

    fun observeScienceElements(): Flow<List<ChemElementSpec>> =
        guestStore?.observeScienceElements() ?: scienceElementsCol()
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { FirestoreMapper.toChemElement(it) }
                    .sortedBy { it.first }
                    .map { it.second }
                    .ifEmpty { ElijahScienceClient.defaultElements }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "observeScienceElements fallback", error)
                emit(ElijahScienceClient.defaultElements)
            }

    fun observeSciencePresets(): Flow<List<MoleculeGraph>> =
        guestStore?.observeSciencePresets() ?: sciencePresetsCol()
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { FirestoreMapper.toMoleculePreset(it) }
                    .sortedBy { it.first }
                    .map { it.second }
                    .ifEmpty { ElijahScienceClient.defaultPresets }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "observeSciencePresets fallback", error)
                emit(ElijahScienceClient.defaultPresets)
            }

    fun observeStudioPresets(): Flow<StudioCatalogConfig> =
        guestStore?.observeStudioPresets() ?: studioPresetsCol().document("default")
            .snapshots()
            .map { doc ->
                FirestoreMapper.toStudioCatalogConfig(doc) ?: StudioCatalogConfig()
            }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "observeStudioPresets fallback", error)
                emit(StudioCatalogConfig())
            }

    // --- Seeding & Initialization ---

    suspend fun ensureInitialData(
        displayNameHint: String? = null,
        avatarUrlHint: String? = null,
        emailHint: String? = null,
        phoneHint: String? = null,
        currencyHint: String? = null
    ): Result<String> {
        val rawPhone = phoneHint?.trim()?.take(32).orEmpty()
        val currencyCountry = CountryCurrencyHelper.findByCurrency(currencyHint)
            ?: if (rawPhone.isNotBlank()) CountryCurrencyHelper.resolveFromPhone(rawPhone) else CountryCurrencyHelper.defaultUganda
        val dialDigits = currencyCountry.dialCode.filter { it.isDigit() }.ifBlank { "256" }
        val cleanPhone = if (rawPhone.isNotBlank() && com.example.auth.PhoneLoginHelper.isValidLoginPhone(rawPhone)) {
            com.example.auth.PhoneLoginHelper.toE164Phone(rawPhone, dialDigits).take(32)
        } else {
            rawPhone
        }
        val resolvedCurrency = currencyHint?.trim()?.uppercase()?.takeIf { it.length == 3 }
            ?: CountryCurrencyHelper.resolveFromPhone(cleanPhone, currencyCountry).currencyCode
        if (guestStore != null) {
            val id = guestStore.applyLoginPhone(cleanPhone, resolvedCurrency)
            return Result.success(id)
        }
        return try {
            val uid = requireUid()
            val resolvedEmail = emailHint ?: Firebase.auth.currentUser?.email
            val cleanName = displayNameHint?.trim()?.takeIf { it.isNotEmpty() }?.take(50) ?: "Creator"
            val isVip = isVipElijah(email = resolvedEmail, displayName = cleanName)
            val handleSlug = cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "zr_creator" }
            val defaultHandle = "@$handleSlug".take(32)
            val phoneDigitsId = ContactsHelper.normalizePhoneDigits(cleanPhone).take(15)
                .takeIf { it.length >= 6 && it != TREASURY_ACCOUNT_NUMBER && it != VIP_UGX_ACCOUNT_NUMBER }

            // 1. Ensure user profile
            val profileSnap = userDoc().get().await()
            if (!profileSnap.exists()) {
                val profileMap = mapOf(
                    "userId" to uid,
                    "handle" to defaultHandle,
                    "displayName" to cleanName,
                    "bio" to "Creating reels, studio mixes & lab prototypes on ZR",
                    "avatarUrl" to avatarUrlHint?.take(500),
                    "lookupPhone" to cleanPhone.takeIf { it.isNotBlank() },
                    "followersCount" to 0L,
                    "followingCount" to 0L,
                    "totalLikesCount" to 0L,
                    "labAccessTier" to "NONE",
                    "labAccessExpiresAt" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                userDoc().set(profileMap).await()
            } else if (cleanPhone.isNotBlank() && profileSnap.getString("lookupPhone") != cleanPhone) {
                userDoc().update(
                    mapOf(
                        "lookupPhone" to cleanPhone,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // 2. Ensure single authoritative platform Treasury account exists ($1,000,000.00 reserve)
            val treasurySnap = treasuryRef().get().await()
            if (!treasurySnap.exists()) {
                treasuryRef().set(
                    mapOf(
                        "ownerUid" to TREASURY_UID,
                        "accountNumber" to TREASURY_ACCOUNT_NUMBER,
                        "name" to "Central Treasury",
                        "handle" to "@central_treasury",
                        "tierLabel" to "Platform Disburser Reserve",
                        "balance" to TREASURY_INITIAL_RESERVE,
                        "currency" to "USD",
                        "isTreasury" to true,
                        "cardFrozen" to false,
                        "virtualCardLast4" to "0001",
                        "monthlySpendLimit" to 25000.0,
                        "accentColorHex" to "#F59E0B",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // 2b. Preserve the dedicated private VIP UGX account strictly when the verified owner signs in
            if (isVipUgxOwner(cleanPhone, resolvedEmail)) {
                runCatching {
                    val vipUgxSnap = vipUgxRef().get().await()
                    if (!vipUgxSnap.exists()) {
                        vipUgxRef().set(
                            mapOf(
                                "ownerUid" to VIP_UGX_OWNER_UID,
                                "accountNumber" to VIP_UGX_ACCOUNT_NUMBER,
                                "name" to VIP_UGX_NAME,
                                "handle" to "@vip_ugx",
                                "tierLabel" to VIP_UGX_TIER_LABEL,
                                "balance" to VIP_UGX_STARTING_BALANCE,
                                "currency" to VIP_UGX_CURRENCY,
                                "isTreasury" to false,
                                "cardFrozen" to false,
                                "virtualCardLast4" to "4216",
                                "monthlySpendLimit" to 100_000_000.0,
                                "accentColorHex" to "#F59E0B",
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }.onFailure { err ->
                    Log.w(TAG, "VIP UGX account preservation check skipped", err)
                }
            }

            // 3. Ensure every wallet starts strictly at 0; only VIP Founder receives the USD VIP starting disbursement from Treasury
            val myWalletSnap = myWalletRef().get().await()
            val walletWasAbsent = !myWalletSnap.exists()
            val expectedTierLabel = if (isVip) VIP_TIER_LABEL else "Checking • Real Wallet"
            val claimedPhoneAccountId: String? = if (phoneDigitsId != null) {
                val existingOwner = runCatching {
                    walletAccountsCol().whereEqualTo("accountNumber", phoneDigitsId).limit(1).get().await()
                }.getOrNull()
                val takenByOther = existingOwner != null && !existingOwner.isEmpty && existingOwner.documents.first().id != uid
                if (takenByOther) null else phoneDigitsId
            } else null

            if (walletWasAbsent) {
                val acctNum = claimedPhoneAccountId ?: "0710${abs(uid.hashCode()) % 900000 + 100000}".take(24)
                val last4 = acctNum.takeLast(4).padStart(4, '0')
                val walletCurrency = if (isVip) "USD" else resolvedCurrency
                myWalletRef().set(
                    mapOf(
                        "ownerUid" to uid,
                        "accountNumber" to acctNum,
                        "name" to (if (isVip) VIP_FULL_NAME else cleanName).take(60),
                        "handle" to defaultHandle,
                        "tierLabel" to expectedTierLabel,
                        "balance" to 0.0,
                        "currency" to walletCurrency,
                        "isTreasury" to false,
                        "cardFrozen" to false,
                        "virtualCardLast4" to last4,
                        "monthlySpendLimit" to if (isVip) 25000.0 else 5000.0,
                        "accentColorHex" to if (isVip) "#F59E0B" else "#FF2D55",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val currentAcctNum = myWalletSnap.getString("accountNumber").orEmpty()
                val currentBal = (myWalletSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                val currentCurrency = myWalletSnap.getString("currency").orEmpty()
                val walletUpdates = mutableMapOf<String, Any>()
                if (isVip && myWalletSnap.getString("tierLabel") != VIP_TIER_LABEL) {
                    walletUpdates["tierLabel"] = VIP_TIER_LABEL
                }
                if (!isVip && currentBal == 0.0 && currentCurrency != resolvedCurrency) {
                    walletUpdates["currency"] = resolvedCurrency
                }
                if (claimedPhoneAccountId != null && (currentAcctNum.isBlank() || currentAcctNum.startsWith("0710"))) {
                    walletUpdates["accountNumber"] = claimedPhoneAccountId
                    walletUpdates["virtualCardLast4"] = claimedPhoneAccountId.takeLast(4).padStart(4, '0')
                }
                if (walletUpdates.isNotEmpty()) {
                    walletUpdates["updatedAt"] = FieldValue.serverTimestamp()
                    myWalletRef().update(walletUpdates).await()
                }
            }

            // Disburse starting balance strictly to VIP VIP Member once (all other users stay at $0.00)
            val currentBal = (myWalletSnap.get("balance") as? Number)?.toDouble() ?: 0.0
            if (isVip && (walletWasAbsent || (currentBal == 0.0 && ledgerTxCol().whereArrayContains("participantUids", uid).limit(1).get().await().isEmpty))) {
                val vipGrant = VIP_STARTING_BALANCE_USD
                val vipTxId = "vip_welcome_$uid"
                firestoreDb().runTransaction { tx ->
                    val tSnap = tx.get(treasuryRef())
                    val uSnap = tx.get(myWalletRef())
                    require(tSnap.exists() && uSnap.exists()) { "Wallets unavailable" }
                    val tBal = (tSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                    val uBal = (uSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                    if (tBal >= vipGrant && uBal == 0.0) {
                        val uAcct = uSnap.getString("accountNumber") ?: "0710000000"
                        val uName = uSnap.getString("name") ?: VIP_FULL_NAME
                        val tAcct = tSnap.getString("accountNumber") ?: TREASURY_ACCOUNT_NUMBER
                        val tName = tSnap.getString("name") ?: "Central Treasury"
                        tx.update(treasuryRef(), mapOf("balance" to roundCents(tBal - vipGrant), "updatedAt" to FieldValue.serverTimestamp()))
                        tx.update(myWalletRef(), mapOf("balance" to roundCents(uBal + vipGrant), "updatedAt" to FieldValue.serverTimestamp()))
                        tx.set(
                            ledgerTxCol().document(vipTxId),
                            mapOf(
                                "fromAccountId" to TREASURY_ACCOUNT_ID,
                                "toAccountId" to uid,
                                "fromAccountNumber" to tAcct,
                                "toAccountNumber" to uAcct,
                                "fromName" to tName.take(80),
                                "toName" to uName.take(80),
                                "participantUids" to listOf(uid, TREASURY_UID),
                                "title" to "VIP Founder Starting Balance",
                                "subtitle" to "Exclusive VIP starting balance".take(160),
                                "category" to TransactionCategory.DISBURSEMENT.name,
                                "amount" to vipGrant,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }.await()
            }

            // 4. Seed catalog collections if empty (every catalog comes from Firestore)
            seedCatalogsIfEmpty()

            // 5. Seed starter public reels if /reels currently has none
            val publicSnap = reelsCol().whereEqualTo("visibility", "public").limit(1).get().await()
            if (publicSnap.isEmpty) {
                seedStarterReels(uid)
            }

            // 6. Seed starter active ad campaigns (does not print wallet money)
            if (adsCol().limit(1).get().await().isEmpty) {
                val batch = firestoreDb().batch()
                batch.set(
                    adsCol().document("ad_starter_1"),
                    mapOf(
                        "userId" to uid,
                        "reelId" to "starter_reel_1",
                        "campaignTitle" to "Midnight Neon Cinema Lens",
                        "goal" to "Views",
                        "targetAudience" to "#cinematography",
                        "dailyBudget" to 20.0,
                        "totalBudget" to 100.0,
                        "impressions" to 14820L,
                        "clicks" to 642L,
                        "status" to "ACTIVE",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    adsCol().document("ad_starter_2"),
                    mapOf(
                        "userId" to uid,
                        "reelId" to "starter_reel_11",
                        "campaignTitle" to "Studio Pro Suite",
                        "goal" to "Clicks",
                        "targetAudience" to "#architecture",
                        "dailyBudget" to 25.0,
                        "totalBudget" to 125.0,
                        "impressions" to 9410L,
                        "clicks" to 418L,
                        "status" to "ACTIVE",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
            }

            // 7. Keep the normalized user_lookup table synchronized for green/red tick verification
            var assignedAccountId = claimedPhoneAccountId.orEmpty()
            runCatching {
                val pSnap = userDoc().get().await()
                val wSnap = myWalletRef().get().await()
                assignedAccountId = wSnap.getString("accountNumber") ?: assignedAccountId
                syncMyUserLookupEntries(
                    displayName = pSnap.getString("displayName") ?: cleanName,
                    handle = pSnap.getString("handle") ?: defaultHandle,
                    accountNumber = assignedAccountId,
                    phoneNumber = pSnap.getString("lookupPhone") ?: cleanPhone
                )
            }

            Result.success(assignedAccountId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "ensureInitialData failed", e)
            Result.failure(e)
        }
    }

    private suspend fun seedCatalogsIfEmpty() {
        if (soundsCol().limit(1).get().await().isEmpty) {
            val batch = firestoreDb().batch()
            VibeReelCatalog.sounds.forEachIndexed { idx, s ->
                batch.set(
                    soundsCol().document("sound_$idx"),
                    mapOf(
                        "title" to s.title,
                        "artist" to s.artist,
                        "bpm" to s.bpm,
                        "accentHex" to s.accentHex,
                        "order" to idx
                    )
                )
            }
            batch.commit().await()
        }

        if (libraryClipsCol().limit(1).get().await().isEmpty) {
            val batch = firestoreDb().batch()
            VibeReelCatalog.libraryVideoClips.forEachIndexed { idx, c ->
                val safeId = c.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                batch.set(
                    libraryClipsCol().document(safeId),
                    mapOf(
                        "label" to c.label,
                        "videoUrl" to c.videoUrl,
                        "defaultSound" to c.defaultSound,
                        "defaultCaption" to c.defaultCaption,
                        "defaultHashtags" to c.defaultHashtags,
                        "accentHex" to c.accentHex,
                        "order" to idx
                    )
                )
            }
            batch.commit().await()
        }

        if (hashtagsCol().limit(1).get().await().isEmpty) {
            val batch = firestoreDb().batch()
            VibeReelCatalog.trendingHashtags.forEachIndexed { idx, tag ->
                batch.set(
                    hashtagsCol().document("tag_$idx"),
                    mapOf("tag" to tag, "order" to idx)
                )
            }
            batch.commit().await()
        }

        if (scienceElementsCol().limit(1).get().await().isEmpty) {
            val batch = firestoreDb().batch()
            ElijahScienceClient.defaultElements.forEachIndexed { idx, el ->
                batch.set(
                    scienceElementsCol().document(el.symbol),
                    mapOf(
                        "symbol" to el.symbol,
                        "name" to el.name,
                        "atomicNumber" to el.atomicNumber,
                        "atomicMass" to el.atomicMass,
                        "maxValence" to el.maxValence,
                        "electronegativity" to el.electronegativity,
                        "colorHex" to el.colorHex,
                        "category" to el.category,
                        "order" to idx
                    )
                )
            }
            batch.commit().await()
        }

        if (sciencePresetsCol().limit(1).get().await().isEmpty) {
            val batch = firestoreDb().batch()
            ElijahScienceClient.defaultPresets.forEachIndexed { idx, mol ->
                val safeId = mol.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                batch.set(
                    sciencePresetsCol().document(safeId),
                    mapOf(
                        "name" to mol.name,
                        "iupac" to mol.iupac,
                        "description" to mol.description,
                        "atoms" to mol.atoms.map { a ->
                            mapOf("id" to a.id, "element" to a.element, "x" to a.x.toDouble(), "y" to a.y.toDouble())
                        },
                        "bonds" to mol.bonds.map { b ->
                            mapOf("id" to b.id, "fromId" to b.fromId, "toId" to b.toId, "order" to b.order)
                        },
                        "order" to idx
                    )
                )
            }
            batch.commit().await()
        }

        val studioDoc = studioPresetsCol().document("default").get().await()
        if (!studioDoc.exists()) {
            studioPresetsCol().document("default").set(
                mapOf(
                    "psPresets" to CreativeStudioCatalog.psPresets,
                    "premiereAspectRatios" to CreativeStudioCatalog.premiereAspectRatios,
                    "premiereLuts" to CreativeStudioCatalog.premiereLuts,
                    "auditionEqPresets" to CreativeStudioCatalog.auditionEqPresets,
                    "defaultArchitectureRooms" to CreativeStudioCatalog.defaultArchitectureRooms.map { r ->
                        mapOf(
                            "id" to r.id,
                            "name" to r.name,
                            "widthMeters" to r.widthMeters.toDouble(),
                            "lengthMeters" to r.lengthMeters.toDouble(),
                            "doors" to r.doors,
                            "windows" to r.windows,
                            "accentHex" to r.accentHex
                        )
                    }
                )
            ).await()
        }
    }

    private suspend fun seedStarterReels(uid: String) {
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
        val batch = firestoreDb().batch()
        starterVideos.forEachIndexed { idx, videoTriple ->
            val creator = starterCreators[idx]
            val tags = Regex("#[a-zA-Z0-9_]+")
                .findAll(videoTriple.second)
                .map { it.value.lowercase() }
                .distinct()
                .take(8)
                .toList()
            batch.set(
                reelsCol().document("starter_reel_${idx + 1}"),
                mapOf(
                    "userId" to uid,
                    "creatorHandle" to creator.first,
                    "creatorName" to creator.second,
                    "videoUrl" to videoTriple.first,
                    "caption" to videoTriple.second,
                    "soundTitle" to videoTriple.third,
                    "hashtags" to tags,
                    "accentColorHex" to creator.third,
                    "visibility" to "public",
                    "likesCount" to 0L,
                    "commentsCount" to 0L,
                    "bookmarksCount" to 0L,
                    "sharesCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
    }

    // --- Profile, Reels, Likes, Saves, Follows, Comments & Shares ---

    suspend fun updateUserProfile(
        targetUid: String,
        displayName: String,
        handle: String,
        bio: String
    ): Result<Unit> {
        guestStore?.let { return it.updateUserProfile(displayName, handle, bio) }
        return try {
            val uid = requireUid()
            require(targetUid == uid) { "Cannot edit another user's profile." }
            val cleanName = displayName.trim().take(50)
            require(cleanName.isNotEmpty()) { "Display name cannot be empty" }
            val formattedHandle = handle.trim().let {
                if (it.startsWith("@")) it else "@$it"
            }.take(32)
            require(formattedHandle.length >= 2) { "Handle must be at least 2 characters" }
            val cleanBio = bio.trim().take(160)

            userDoc().update(
                mapOf(
                    "displayName" to cleanName,
                    "handle" to formattedHandle,
                    "bio" to cleanBio,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            runCatching {
                myWalletRef().update(
                    mapOf(
                        "name" to cleanName,
                        "handle" to formattedHandle,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            runCatching {
                val pSnap = userDoc().get().await()
                val wSnap = myWalletRef().get().await()
                syncMyUserLookupEntries(
                    displayName = cleanName,
                    handle = formattedHandle,
                    accountNumber = wSnap.getString("accountNumber") ?: "",
                    phoneNumber = pSnap.getString("lookupPhone") ?: ""
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateUserAvatar(
        targetUid: String,
        avatarDataUrl: String
    ): Result<Unit> {
        guestStore?.let { return it.updateUserAvatar(avatarDataUrl) }
        return try {
            val uid = requireUid()
            require(targetUid == uid) { "Cannot edit another user's profile." }
            val clean = avatarDataUrl.trim()
            require(
                clean.isEmpty() ||
                    ImageUploadHelper.isRemoteHttpsUrl(clean) ||
                    (ImageUploadHelper.isDataImageUrl(clean) && clean.length <= ImageUploadHelper.AVATAR_MAX_BASE64_CHARS + 64)
            ) { "Selected profile photo is too large. Please pick a smaller image." }
            userDoc().update(
                mapOf(
                    "avatarUrl" to clean.ifBlank { null },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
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
        profile: UserProfile?,
        mediaType: String = "VIDEO",
        imageDataBase64: String = ""
    ): Result<String> {
        guestStore?.let {
            return it.publishReel(videoUrl, caption, soundTitle, hashtags, accentColorHex, visibility, profile, mediaType, imageDataBase64)
        }
        return try {
            val uid = requireUid()
            val isImage = mediaType.equals("IMAGE", ignoreCase = true) || imageDataBase64.isNotBlank()
            val cleanUrl = if (isImage) "" else videoUrl.trim().take(1000)
            val cleanImage = if (isImage) imageDataBase64.trim() else ""
            if (!isImage) {
                require(cleanUrl.isNotEmpty()) { "Please choose a video first." }
            } else {
                require(cleanImage.isNotEmpty()) { "Please choose an image first." }
                require(cleanImage.length <= ImageUploadHelper.POST_IMAGE_MAX_BASE64_CHARS + 64) {
                    "Image is too large. Please choose a smaller photo."
                }
            }
            val cleanCaption = caption.trim().take(300)
            val cleanSound = soundTitle.trim().ifBlank { "Original Sound" }.take(100)
            val cleanTags = hashtags
                .map { tag ->
                    val trimmed = tag.trim().lowercase()
                    if (trimmed.startsWith("#")) trimmed else "#$trimmed"
                }
                .filter { it.length in 2..32 }
                .distinct()
                .take(8)
            val safeVisibility = if (visibility == "private") "private" else "public"
            val handle = profile?.handle?.takeIf { it.length in 2..32 } ?: "@zr_creator"
            val name = profile?.displayName?.takeIf { it.isNotBlank() }?.take(50) ?: "Creator"
            val reelId = "reel_${UUID.randomUUID()}"

            val payload = mapOf(
                "userId" to uid,
                "creatorHandle" to handle.take(32),
                "creatorName" to name.take(50),
                "creatorAvatarUrl" to ImageUploadHelper.sanitizeEmbeddedAvatar(profile?.avatarUrl),
                "videoUrl" to cleanUrl,
                "mediaType" to if (isImage) "IMAGE" else "VIDEO",
                "imageDataBase64" to cleanImage,
                "caption" to cleanCaption,
                "soundTitle" to cleanSound,
                "hashtags" to cleanTags,
                "accentColorHex" to accentColorHex.take(16).ifBlank { "#FF2D55" },
                "visibility" to safeVisibility,
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "bookmarksCount" to 0L,
                "sharesCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            reelsCol().document(reelId).set(payload).await()
            Result.success(reelId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteReel(reelId: String): Result<Unit> {
        guestStore?.let { return it.deleteReel(reelId) }
        return try {
            requireUid()
            require(isValidDocId(reelId)) { "Invalid reel ID" }
            reelsCol().document(reelId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleLike(reel: Reel, currentlyLiked: Boolean): Result<Unit> {
        guestStore?.let { return it.toggleLike(reel) }
        return try {
            val uid = requireUid()
            require(isValidDocId(reel.id)) { "Invalid reel ID" }
            val likeRef = userDoc().collection("liked_reels").document(reel.id)
            val reelRef = reelsCol().document(reel.id)
            firestoreDb().runTransaction { tx ->
                val likeSnap = tx.get(likeRef)
                val reelSnap = tx.get(reelRef)
                val currentLikes = (reelSnap.get("likesCount") as? Number)?.toLong() ?: 0L
                if (likeSnap.exists()) {
                    tx.delete(likeRef)
                    if (reelSnap.exists() && currentLikes > 0L) {
                        tx.update(
                            reelRef,
                            mapOf(
                                "likesCount" to (currentLikes - 1L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                } else {
                    tx.set(
                        likeRef,
                        mapOf(
                            "userId" to uid,
                            "targetId" to reel.id,
                            "targetHandle" to reel.creatorHandle.take(32),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    if (reelSnap.exists()) {
                        tx.update(
                            reelRef,
                            mapOf(
                                "likesCount" to (currentLikes + 1L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }.await()
            if (!currentlyLiked && reel.userId.isNotBlank() && reel.userId != uid) {
                pushNotificationBestEffort(
                    recipientUid = reel.userId,
                    type = NotificationType.LIKE,
                    title = "New like on your reel",
                    body = "Someone liked \"${reel.caption.take(60)}\"",
                    targetId = reel.id
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleBookmark(reel: Reel, currentlySaved: Boolean): Result<Unit> {
        guestStore?.let { return it.toggleBookmark(reel) }
        return try {
            val uid = requireUid()
            require(isValidDocId(reel.id)) { "Invalid reel ID" }
            val savedRef = userDoc().collection("saved_reels").document(reel.id)
            val reelRef = reelsCol().document(reel.id)
            firestoreDb().runTransaction { tx ->
                val savedSnap = tx.get(savedRef)
                val reelSnap = tx.get(reelRef)
                val currentCount = (reelSnap.get("bookmarksCount") as? Number)?.toLong() ?: 0L
                if (savedSnap.exists()) {
                    tx.delete(savedRef)
                    if (reelSnap.exists() && currentCount > 0L) {
                        tx.update(
                            reelRef,
                            mapOf(
                                "bookmarksCount" to (currentCount - 1L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                } else {
                    tx.set(
                        savedRef,
                        mapOf(
                            "userId" to uid,
                            "targetId" to reel.id,
                            "targetHandle" to reel.creatorHandle.take(32),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    if (reelSnap.exists()) {
                        tx.update(
                            reelRef,
                            mapOf(
                                "bookmarksCount" to (currentCount + 1L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }.await()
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
        guestStore?.let { return it.toggleFollow(targetKey, currentlyFollowing) }
        return try {
            val uid = requireUid()
            val safeKey = targetKey.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
            require(isValidDocId(safeKey)) { "Invalid creator key" }
            val followRef = userDoc().collection("following").document(safeKey)
            if (currentlyFollowing) {
                followRef.delete().await()
            } else {
                followRef.set(
                    mapOf(
                        "userId" to uid,
                        "targetId" to safeKey,
                        "targetHandle" to creatorHandle.take(32),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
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
        guestStore?.let { return it.addComment(reel, text, profile) }
        return try {
            val uid = requireUid()
            require(isValidDocId(reel.id)) { "Invalid reel ID" }
            val cleanText = text.trim().take(280)
            require(cleanText.isNotEmpty()) { "Comment cannot be empty" }
            val handle = profile?.handle?.takeIf { it.length in 2..32 } ?: "@zr_creator"
            val commentId = "comment_${UUID.randomUUID()}"
            val reelRef = reelsCol().document(reel.id)
            val commentRef = reelRef.collection("comments").document(commentId)

            firestoreDb().runTransaction { tx ->
                val reelSnap = tx.get(reelRef)
                require(reelSnap.exists()) { "Reel no longer exists" }
                val currentComments = (reelSnap.get("commentsCount") as? Number)?.toLong() ?: 0L
                val vis = reelSnap.getString("visibility") ?: reel.visibility
                val payload = mapOf(
                    "userId" to uid,
                    "authorHandle" to handle.take(32),
                    "authorAvatarUrl" to ImageUploadHelper.sanitizeEmbeddedAvatar(profile?.avatarUrl),
                    "reelVisibility" to vis,
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                tx.set(commentRef, payload)
                tx.update(
                    reelRef,
                    mapOf(
                        "commentsCount" to (currentComments + 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            if (reel.userId.isNotBlank() && reel.userId != uid) {
                pushNotificationBestEffort(
                    recipientUid = reel.userId,
                    type = NotificationType.COMMENT,
                    title = "$handle commented",
                    body = cleanText.take(120),
                    targetId = reel.id,
                    senderName = profile?.displayName ?: handle,
                    senderHandle = handle
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteComment(reel: Reel, commentId: String): Result<Unit> {
        guestStore?.let { return it.deleteComment(reel, commentId) }
        return try {
            requireUid()
            require(isValidDocId(reel.id) && isValidDocId(commentId)) { "Invalid IDs" }
            val reelRef = reelsCol().document(reel.id)
            val commentRef = reelRef.collection("comments").document(commentId)
            firestoreDb().runTransaction { tx ->
                val reelSnap = tx.get(reelRef)
                val commentSnap = tx.get(commentRef)
                if (commentSnap.exists()) {
                    tx.delete(commentRef)
                    val cur = (reelSnap.get("commentsCount") as? Number)?.toLong() ?: 0L
                    if (reelSnap.exists() && cur > 0L) {
                        tx.update(
                            reelRef,
                            mapOf(
                                "commentsCount" to (cur - 1L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordShare(reelId: String, targetChannel: String = "android_share_sheet"): Result<Unit> {
        guestStore?.let { return it.recordShare(reelId) }
        return try {
            val uid = requireUid()
            require(isValidDocId(reelId)) { "Invalid reel ID" }
            val reelRef = reelsCol().document(reelId)
            val shareRef = userDoc().collection("shared_reels").document("share_${UUID.randomUUID()}")
            firestoreDb().runTransaction { tx ->
                val reelSnap = tx.get(reelRef)
                require(reelSnap.exists()) { "Reel not found" }
                val cur = (reelSnap.get("sharesCount") as? Number)?.toLong() ?: 0L
                tx.set(
                    shareRef,
                    mapOf(
                        "userId" to uid,
                        "reelId" to reelId,
                        "targetChannel" to targetChannel.take(40).ifBlank { "share_sheet" },
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    reelRef,
                    mapOf(
                        "sharesCount" to (cur + 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Real Treasury & Cross-User P2P Economy ---

    suspend fun updateMyAccountId(newAccountId: String): Result<String> {
        guestStore?.let { return it.updateMyAccountId(newAccountId) }
        return try {
            val uid = requireUid()
            val cleanId = newAccountId.trim().replace(Regex("[^a-zA-Z0-9_-]"), "").take(24)
            require(cleanId.length >= 4) { "Account ID must be at least 4 characters" }
            require(cleanId != TREASURY_ACCOUNT_NUMBER) { "That Account ID is reserved" }
            require(cleanId != VIP_UGX_ACCOUNT_NUMBER) { "That Account ID is reserved" }

            val existing = runCatching {
                walletAccountsCol().whereEqualTo("accountNumber", cleanId).limit(1).get().await()
            }.getOrNull()
            if (existing != null && !existing.isEmpty && existing.documents.first().id != uid) {
                return Result.failure(IllegalArgumentException("Account ID $cleanId is already claimed by another user"))
            }
            myWalletRef().update(
                mapOf(
                    "accountNumber" to cleanId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            runCatching {
                val pSnap = userDoc().get().await()
                syncMyUserLookupEntries(
                    displayName = pSnap.getString("displayName") ?: "Creator",
                    handle = pSnap.getString("handle") ?: "",
                    accountNumber = cleanId,
                    phoneNumber = pSnap.getString("lookupPhone") ?: ""
                )
            }
            Result.success(cleanId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun requestTreasuryDisbursement(
        targetAccountId: String,
        amount: Double,
        reason: String
    ): Result<Unit> {
        guestStore?.let { return it.requestTreasuryDisbursement(targetAccountId, amount, reason) }
        return try {
            val uid = requireUid()
            require(targetAccountId != TREASURY_ACCOUNT_ID) { "Invalid recipient" }
            require(isValidDocId(targetAccountId)) { "Invalid wallet ID" }
            require(amount in 1.0..10000.0) { "Disbursement must be between $1 and $10,000" }
            val rounded = roundCents(amount)
            val cleanReason = reason.trim().ifBlank { "Account Credit" }.take(120)

            val targetRef = walletAccountsCol().document(targetAccountId)
            val txRef = ledgerTxCol().document("tx_${UUID.randomUUID()}")

            firestoreDb().runTransaction { tx ->
                val tSnap = tx.get(treasuryRef())
                val uSnap = tx.get(targetRef)
                require(tSnap.exists() && uSnap.exists()) { "Recipient wallet not found" }
                val targetOwnerUid = uSnap.getString("ownerUid") ?: targetAccountId
                require(targetOwnerUid == uid || uSnap.getBoolean("isTreasury") == false) { "Invalid recipient" }
                val tBal = (tSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                val uBal = (uSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                require(tBal >= rounded) { "Service temporarily unavailable" }

                val tAcct = tSnap.getString("accountNumber") ?: TREASURY_ACCOUNT_NUMBER
                val tName = "Platform Settlement"
                val uAcct = uSnap.getString("accountNumber") ?: ""
                val uName = uSnap.getString("name") ?: "Member"

                val participants = listOf(uid, targetOwnerUid).distinct().take(2)
                tx.update(treasuryRef(), mapOf("balance" to roundCents(tBal - rounded), "updatedAt" to FieldValue.serverTimestamp()))
                tx.update(targetRef, mapOf("balance" to roundCents(uBal + rounded), "updatedAt" to FieldValue.serverTimestamp()))
                tx.set(
                    txRef,
                    mapOf(
                        "fromAccountId" to TREASURY_ACCOUNT_ID,
                        "toAccountId" to targetAccountId,
                        "fromAccountNumber" to tAcct,
                        "toAccountNumber" to uAcct.ifBlank { targetAccountId.take(12) },
                        "fromName" to tName.take(80),
                        "toName" to uName.take(80),
                        "participantUids" to participants,
                        "title" to cleanReason,
                        "subtitle" to "Credited to ID $uAcct".take(160),
                        "category" to TransactionCategory.DISBURSEMENT.name,
                        "amount" to rounded,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordObPayCollection(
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
        val cleanCurrency = currency.trim().uppercase().ifBlank { "UGX" }
        guestStore?.let {
            return it.recordObPayCollection(
                phone = phone,
                amount = amount,
                reference = reference,
                gatewayStatus = gatewayStatus,
                gatewayMessage = gatewayMessage,
                isConfirmedSettled = isConfirmedSettled,
                purpose = purpose,
                targetId = targetId,
                targetLabel = targetLabel,
                currency = cleanCurrency
            )
        }
        return try {
            val uid = requireUid()
            require(amount > 0.0 && !amount.isNaN() && !amount.isInfinite()) { "Invalid payment amount" }
            val roundedInput = roundCents(amount)
            val roundedUgx = CountryCurrencyHelper.convertAmount(roundedInput, cleanCurrency, "UGX")
            val displayPhone = ObPayClient.formatPhoneForDisplay(phone).take(24)
            val cleanTargetId = targetId.trim().take(80)
            val cleanTargetLabel = targetLabel.trim().take(60)
            val txRef = ledgerTxCol().document("tx_${UUID.randomUUID()}")

            val txCategory = when (purpose) {
                ObPayPurpose.WALLET_TOPUP -> TransactionCategory.DEPOSIT
                ObPayPurpose.SAVINGS_DEPOSIT -> TransactionCategory.SAVINGS
                ObPayPurpose.LOAN_REPAYMENT -> TransactionCategory.LOAN
                ObPayPurpose.BILL_PAYMENT -> TransactionCategory.UTILITY
                ObPayPurpose.AD_BOOST -> TransactionCategory.AD_SPEND
                ObPayPurpose.LAB_SERVICE -> TransactionCategory.UTILITY
            }

            firestoreDb().runTransaction { tx ->
                val uSnap = tx.get(myWalletRef())
                val pSnap = if (isConfirmedSettled && purpose == ObPayPurpose.LAB_SERVICE) {
                    tx.get(userDoc())
                } else null
                val vaultRef = if (isConfirmedSettled && purpose == ObPayPurpose.SAVINGS_DEPOSIT && isValidDocId(cleanTargetId)) {
                    vaultsCol().document(cleanTargetId)
                } else null
                val loanRef = if (isConfirmedSettled && purpose == ObPayPurpose.LOAN_REPAYMENT && isValidDocId(cleanTargetId)) {
                    loansCol().document(cleanTargetId)
                } else null

                val vaultSnap = vaultRef?.let { tx.get(it) }
                val loanSnap = loanRef?.let { tx.get(it) }

                val uAcct = uSnap.getString("accountNumber") ?: uid.take(12)
                val uName = uSnap.getString("name") ?: "Member"
                val uCurrency = uSnap.getString("currency") ?: "USD"
                val uBal = (uSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                val walletAmount = roundCents(
                    CountryCurrencyHelper.convertAmount(
                        amount = roundedInput,
                        fromCurrency = cleanCurrency,
                        toCurrency = uCurrency
                    )
                )

                var toAccountId = uid
                var toAccountNumber = uAcct
                var toName = uName.take(80)

                if (isConfirmedSettled && uSnap.exists()) {
                    when (purpose) {
                        ObPayPurpose.WALLET_TOPUP -> {
                            tx.update(
                                myWalletRef(),
                                mapOf(
                                    "balance" to roundCents(uBal + walletAmount),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }

                        ObPayPurpose.SAVINGS_DEPOSIT -> {
                            if (vaultRef != null && vaultSnap != null && vaultSnap.exists()) {
                                val curSaved = (vaultSnap.get("savedAmount") as? Number)?.toDouble() ?: 0.0
                                tx.update(
                                    vaultRef,
                                    mapOf(
                                        "savedAmount" to roundCents(curSaved + walletAmount),
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                )
                                toAccountId = cleanTargetId
                                toAccountNumber = "VAULT"
                                toName = (vaultSnap.getString("name") ?: cleanTargetLabel.ifBlank { "Savings Vault" }).take(80)
                            } else {
                                tx.update(
                                    myWalletRef(),
                                    mapOf(
                                        "balance" to roundCents(uBal + walletAmount),
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                )
                            }
                        }

                        ObPayPurpose.LOAN_REPAYMENT -> {
                            if (loanRef != null && loanSnap != null && loanSnap.exists()) {
                                val rem = (loanSnap.get("remainingAmount") as? Number)?.toDouble() ?: 0.0
                                val applied = roundCents(walletAmount.coerceAtMost(rem))
                                val newRemaining = roundCents((rem - applied).coerceAtLeast(0.0))
                                val newStatus = if (newRemaining <= 0.01) "PAID" else "ACTIVE"
                                val finalRemaining = if (newStatus == "PAID") 0.0 else newRemaining
                                tx.update(
                                    loanRef,
                                    mapOf(
                                        "remainingAmount" to finalRemaining,
                                        "status" to newStatus,
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                )
                                val excess = roundCents((walletAmount - applied).coerceAtLeast(0.0))
                                if (excess > 0.0) {
                                    tx.update(
                                        myWalletRef(),
                                        mapOf(
                                            "balance" to roundCents(uBal + excess),
                                            "updatedAt" to FieldValue.serverTimestamp()
                                        )
                                    )
                                }
                                toAccountId = cleanTargetId
                                toAccountNumber = "CREDIT"
                                toName = (loanSnap.getString("purpose") ?: cleanTargetLabel.ifBlank { "ZR Credit" }).take(80)
                            } else {
                                tx.update(
                                    myWalletRef(),
                                    mapOf(
                                        "balance" to roundCents(uBal + walletAmount),
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                )
                            }
                        }

                        ObPayPurpose.BILL_PAYMENT -> {
                            toAccountId = "bill_settlement"
                            toAccountNumber = "BILL"
                            toName = cleanTargetLabel.ifBlank { "Utility Service" }.take(80)
                        }

                        ObPayPurpose.AD_BOOST -> {
                            toAccountId = "ad_settlement"
                            toAccountNumber = "ADS"
                            toName = cleanTargetLabel.ifBlank { "ZR Ads" }.take(80)
                        }

                        ObPayPurpose.LAB_SERVICE -> {
                            val tier = LabServiceTier.fromNameOrAmount(cleanTargetId, roundedUgx)
                            val nowMs = System.currentTimeMillis()
                            val curTier = pSnap?.getString("labAccessTier") ?: "NONE"
                            val curExpiry = (pSnap?.get("labAccessExpiresAt") as? Number)?.toLong() ?: 0L
                            val hasCurActive = curTier == LabServiceTier.UNLIMITED.name ||
                                ((curTier == LabServiceTier.DAY_PASS.name || curTier == LabServiceTier.MONTHLY_PRO.name) && curExpiry > nowMs)
                            val baseExpiry = if (hasCurActive) curExpiry else nowMs
                            val nextExpiry = if (tier == LabServiceTier.UNLIMITED) {
                                0L
                            } else {
                                maxOf(nowMs, baseExpiry) + tier.durationMillis
                            }
                            if (pSnap != null && pSnap.exists()) {
                                tx.update(
                                    userDoc(),
                                    mapOf(
                                        "labAccessTier" to tier.name,
                                        "labAccessExpiresAt" to nextExpiry,
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                )
                            }
                            toAccountId = "lab_service_settlement"
                            toAccountNumber = "LAB"
                            toName = "ZR AH Lab (${tier.label})".take(80)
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

                tx.set(
                    txRef,
                    mapOf(
                        "fromAccountId" to "mobile_money_obpay",
                        "toAccountId" to toAccountId,
                        "fromAccountNumber" to displayPhone,
                        "toAccountNumber" to toAccountNumber,
                        "fromName" to "ST",
                        "toName" to toName,
                        "participantUids" to listOf(uid),
                        "title" to fullTitle.take(120),
                        "subtitle" to cleanSubtitle.take(160),
                        "category" to txCategory.name,
                        "amount" to walletAmount,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun transferBetweenPeople(
        fromAccountId: String,
        toAccountId: String,
        amount: Double,
        note: String
    ): Result<Unit> {
        guestStore?.let { return it.transferBetweenPeople(fromAccountId, toAccountId, amount, note) }
        return try {
            val uid = requireUid()
            require(fromAccountId != toAccountId) { "Choose two different wallets" }
            require(isValidDocId(fromAccountId) && isValidDocId(toAccountId)) { "Invalid wallet IDs" }
            require(amount > 0.0) { "Amount must be greater than zero" }

            if (fromAccountId == TREASURY_ACCOUNT_ID) {
                return requestTreasuryDisbursement(
                    targetAccountId = toAccountId,
                    amount = amount,
                    reason = note.ifBlank { "Account Credit" }
                )
            }

            val currentUser = Firebase.auth.currentUser
            val canSpendFromVipUgx = fromAccountId == VIP_UGX_ACCOUNT_ID &&
                isVipUgxOwner(currentUser?.phoneNumber, currentUser?.email)
            require(fromAccountId == uid || canSpendFromVipUgx) {
                "You can only transfer funds from your own wallet"
            }

            val rounded = roundCents(amount)
            val cleanNote = note.trim().ifBlank { "Peer-to-Peer Transfer" }.take(140)
            val fromRef = walletAccountsCol().document(fromAccountId)
            val toRef = walletAccountsCol().document(toAccountId)
            val txRef = ledgerTxCol().document("tx_${UUID.randomUUID()}")

            firestoreDb().runTransaction { tx ->
                val fromSnap = tx.get(fromRef)
                val toSnap = tx.get(toRef)
                require(fromSnap.exists()) { "Sender wallet not found" }
                require(toSnap.exists()) { "Recipient wallet not found" }
                val frozen = fromSnap.getBoolean("cardFrozen") ?: false
                require(!frozen) { "Your wallet card is frozen. Unfreeze before sending." }

                val fromCurrency = fromSnap.getString("currency") ?: "USD"
                val toCurrency = toSnap.getString("currency") ?: "USD"
                require(fromCurrency.equals(toCurrency, ignoreCase = true)) {
                    "Cannot transfer directly between $fromCurrency and $toCurrency wallets"
                }

                val fromBal = (fromSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                val toBal = (toSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                val fromName = fromSnap.getString("name") ?: "Sender"
                val toName = toSnap.getString("name") ?: "Recipient"
                val fromAcct = fromSnap.getString("accountNumber") ?: ""
                val toAcct = toSnap.getString("accountNumber") ?: ""
                val toOwnerUid = toSnap.getString("ownerUid") ?: toAccountId

                val availableLabel = if (fromCurrency.equals("UGX", ignoreCase = true)) {
                    "UGX ${"%,.0f".format(fromBal)}"
                } else {
                    "$${"%,.2f".format(fromBal)}"
                }
                require(fromBal >= rounded) { "Insufficient funds ($availableLabel available)" }

                val participants = listOf(uid, toOwnerUid).distinct()

                tx.update(fromRef, mapOf("balance" to roundCents(fromBal - rounded), "updatedAt" to FieldValue.serverTimestamp()))
                tx.update(toRef, mapOf("balance" to roundCents(toBal + rounded), "updatedAt" to FieldValue.serverTimestamp()))
                tx.set(
                    txRef,
                    mapOf(
                        "fromAccountId" to fromAccountId,
                        "toAccountId" to toAccountId,
                        "fromAccountNumber" to fromAcct.ifBlank { fromAccountId.take(12) },
                        "toAccountNumber" to toAcct.ifBlank { toAccountId.take(12) },
                        "fromName" to fromName.take(80),
                        "toName" to toName.take(80),
                        "participantUids" to participants,
                        "title" to "$fromName -> $toName (ID $toAcct)".take(120),
                        "subtitle" to cleanNote,
                        "category" to TransactionCategory.TRANSFER.name,
                        "amount" to rounded,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun transferByAccountId(
        fromAccountId: String,
        recipientAccountId: String,
        amount: Double,
        note: String
    ): Result<PersonAccount> {
        guestStore?.let {
            return it.transferByAccountId(fromAccountId, recipientAccountId, amount, note)
        }
        return try {
            val uid = requireUid()
            val rawRecipient = recipientAccountId.trim()
            val cleanAccountId = rawRecipient.replace(Regex("[^a-zA-Z0-9_-]"), "").take(24)
            val rawDigits = com.example.auth.PhoneLoginHelper.normalizePhoneDigits(rawRecipient)
            val isPhoneLike = rawDigits.length >= 6 && rawRecipient.none { it.isLetter() }
            require(cleanAccountId.isNotEmpty() || isPhoneLike) {
                "Enter a formatted phone number (e.g. +256 732 884 216) or Account ID"
            }
            require(amount > 0.0) { "Amount must be greater than zero" }

            val senderSnap = runCatching { walletAccountsCol().document(fromAccountId).get().await() }.getOrNull()
            val senderDialDigits = CountryCurrencyHelper.findByCurrency(senderSnap?.getString("currency"))
                ?.dialCode?.filter { it.isDigit() }?.ifBlank { "256" } ?: "256"
            val formattedPhone = if (isPhoneLike) {
                com.example.auth.PhoneLoginHelper.toE164Phone(rawRecipient, senderDialDigits)
            } else ""
            val displayTarget = if (formattedPhone.isNotBlank()) {
                com.example.auth.PhoneLoginHelper.formatPhoneDisplay(formattedPhone, senderDialDigits)
            } else cleanAccountId

            val currentUser = Firebase.auth.currentUser
            val viewerIsVipOwner = isVipUgxOwner(currentUser?.phoneNumber, currentUser?.email)
            val targetsVipNumber = cleanAccountId == VIP_UGX_ACCOUNT_NUMBER ||
                (isPhoneLike && com.example.auth.PhoneLoginHelper.isVipPhoneNumber(rawRecipient))
            if (targetsVipNumber && !viewerIsVipOwner) {
                return Result.failure(
                    IllegalStateException("No registered user holds $displayTarget. Have the recipient sign in with that phone number.")
                )
            }

            var recipientDoc = if (cleanAccountId.isNotEmpty()) {
                runCatching {
                    walletAccountsCol().whereEqualTo("accountNumber", cleanAccountId).limit(1).get().await()
                        .documents.firstOrNull()
                }.getOrNull()
            } else null

            if (recipientDoc == null && isPhoneLike) {
                // 1. Canonical phone lookup directory match
                val pKey = UserLookupHelper.phoneKey(formattedPhone.ifBlank { rawRecipient })
                if (isValidDocId(pKey)) {
                    val lookupDoc = runCatching { userLookupCol().document(pKey).get().await() }.getOrNull()
                    val ownerUid = lookupDoc?.getString("ownerUid").orEmpty()
                    if (ownerUid.isNotBlank() && ownerUid != TREASURY_UID) {
                        val byId = runCatching { walletAccountsCol().document(ownerUid).get().await() }.getOrNull()
                        recipientDoc = if (byId != null && byId.exists()) {
                            byId
                        } else {
                            runCatching {
                                walletAccountsCol().whereEqualTo("ownerUid", ownerUid).limit(1).get().await()
                                    .documents.firstOrNull()
                            }.getOrNull()
                        }
                    }
                }
                // 2. Fallback: alternate canonical phone formats directly against wallet accountNumber
                if (recipientDoc == null) {
                    val e164NoPlus = formattedPhone.removePrefix("+")
                    val localWithZero = if (rawDigits.length >= 9) "0${rawDigits.takeLast(9)}" else ""
                    val candidates = linkedSetOf(e164NoPlus, rawDigits, formattedPhone, localWithZero)
                        .filter { it.isNotBlank() && it != cleanAccountId }
                    for (alt in candidates) {
                        val snap = runCatching {
                            walletAccountsCol().whereEqualTo("accountNumber", alt).limit(1).get().await()
                        }.getOrNull()
                        if (snap != null && !snap.isEmpty) {
                            recipientDoc = snap.documents.first()
                            break
                        }
                    }
                }
            }

            if (recipientDoc == null) {
                return Result.failure(
                    IllegalStateException("No registered user holds $displayTarget. Have the recipient sign in with that phone number.")
                )
            }
            val recipient = FirestoreMapper.toWalletPersonAccount(
                recipientDoc,
                uid,
                currentUser?.phoneNumber,
                currentUser?.email
            ) ?: return Result.failure(
                IllegalStateException("No registered user holds $displayTarget. Have the recipient sign in with that phone number.")
            )
            require(recipient.id != fromAccountId) { "Recipient ID must be different from sender" }

            transferBetweenPeople(
                fromAccountId = fromAccountId,
                toAccountId = recipient.id,
                amount = roundCents(amount),
                note = note.ifBlank { "Transfer to $displayTarget" }
            ).getOrThrow()

            if (recipient.ownerUid.isNotBlank() && recipient.ownerUid != uid && !recipient.isTreasury) {
                pushNotificationBestEffort(
                    recipientUid = recipient.ownerUid,
                    type = NotificationType.PAYMENT,
                    title = "Money received: $${"%,.2f".format(roundCents(amount))}",
                    body = note.ifBlank { "Transfer to $displayTarget" },
                    targetId = recipient.id
                )
            }
            Result.success(recipient.copy(balance = roundCents(recipient.balance + roundCents(amount))))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun payServiceBill(serviceName: String, reference: String, amount: Double): Result<Unit> {
        guestStore?.let { return it.payServiceBill(serviceName, reference, amount) }
        return try {
            val uid = requireUid()
            val cleanService = serviceName.trim().take(48)
            val cleanRef = reference.trim().take(48)
            require(cleanService.isNotEmpty() && cleanRef.isNotEmpty()) { "Enter service details" }
            require(amount > 0.0) { "Amount must be greater than zero" }
            val rounded = roundCents(amount)

            val txRef = ledgerTxCol().document("tx_${UUID.randomUUID()}")

            firestoreDb().runTransaction { tx ->
                val tSnap = tx.get(treasuryRef())
                val uSnap = tx.get(myWalletRef())
                require(tSnap.exists() && uSnap.exists()) { "Payment service unavailable" }
                val frozen = uSnap.getBoolean("cardFrozen") ?: false
                require(!frozen) { "Your card & payments are frozen. Unfreeze card first." }
                val uBal = (uSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                val tBal = (tSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                require(uBal >= rounded) { "Insufficient wallet balance" }

                val uAcct = uSnap.getString("accountNumber") ?: ""
                val uName = uSnap.getString("name") ?: "Member"
                val tAcct = tSnap.getString("accountNumber") ?: TREASURY_ACCOUNT_NUMBER

                tx.update(myWalletRef(), mapOf("balance" to roundCents(uBal - rounded), "updatedAt" to FieldValue.serverTimestamp()))
                tx.update(treasuryRef(), mapOf("balance" to roundCents(tBal + rounded), "updatedAt" to FieldValue.serverTimestamp()))
                tx.set(
                    txRef,
                    mapOf(
                        "fromAccountId" to uid,
                        "toAccountId" to TREASURY_ACCOUNT_ID,
                        "fromAccountNumber" to uAcct.ifBlank { uid.take(12) },
                        "toAccountNumber" to tAcct,
                        "fromName" to uName.take(80),
                        "toName" to cleanService,
                        "participantUids" to listOf(uid, TREASURY_UID),
                        "title" to cleanService,
                        "subtitle" to "Ref: $cleanRef • Service settlement",
                        "category" to TransactionCategory.UTILITY.name,
                        "amount" to rounded,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun purchaseLabPassWithWallet(
        tier: LabServiceTier,
        buyerWalletDocId: String = ""
    ): Result<UserProfile> {
        guestStore?.let { return it.purchaseLabPassWithWallet(tier, buyerWalletDocId) }
        return try {
            val uid = requireUid()
            val walletDocId = buyerWalletDocId.trim().ifBlank { uid }
            require(isValidDocId(walletDocId)) { "Invalid wallet ID" }
            val currentUser = Firebase.auth.currentUser
            val canSpendFromVipUgx = walletDocId == VIP_UGX_ACCOUNT_ID &&
                isVipUgxOwner(currentUser?.phoneNumber, currentUser?.email)
            require(walletDocId == uid || canSpendFromVipUgx) {
                "You can only pay from your own wallet"
            }

            val walletRef = walletAccountsCol().document(walletDocId)
            val txRef = ledgerTxCol().document("tx_lab_${UUID.randomUUID().toString().replace("-", "").take(12)}")
            val nowMs = System.currentTimeMillis()
            var updatedProfile: UserProfile? = null

            firestoreDb().runTransaction { tx ->
                val wSnap = tx.get(walletRef)
                val tSnap = tx.get(treasuryRef())
                val pSnap = tx.get(userDoc())
                require(wSnap.exists() && tSnap.exists() && pSnap.exists()) { "Lab payment service unavailable" }
                val frozen = wSnap.getBoolean("cardFrozen") ?: false
                require(!frozen) { "Your wallet card is frozen. Unfreeze card first." }

                val wCurrency = wSnap.getString("currency").orEmpty().ifBlank { "USD" }
                val wBal = (wSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                val walletCost = roundCents(
                    CountryCurrencyHelper.convertAmount(tier.priceUgx, "UGX", wCurrency)
                ).coerceAtLeast(0.01)
                require(wBal >= walletCost) {
                    "Insufficient wallet balance (need ${CountryCurrencyHelper.formatAmount(walletCost, wCurrency)})"
                }

                val tBal = (tSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                val usdCredit = roundCents(CountryCurrencyHelper.convertAmount(tier.priceUgx, "UGX", "USD"))
                val wAcct = wSnap.getString("accountNumber") ?: uid.take(12)
                val wName = wSnap.getString("name") ?: "Member"
                val tAcct = tSnap.getString("accountNumber") ?: TREASURY_ACCOUNT_NUMBER

                val curTier = pSnap.getString("labAccessTier") ?: "NONE"
                val curExpiry = (pSnap.get("labAccessExpiresAt") as? Number)?.toLong() ?: 0L
                val hasCurActive = curTier == LabServiceTier.UNLIMITED.name ||
                    ((curTier == LabServiceTier.DAY_PASS.name || curTier == LabServiceTier.MONTHLY_PRO.name) && curExpiry > nowMs)
                val baseExpiry = if (hasCurActive) curExpiry else nowMs
                val nextExpiry = if (tier == LabServiceTier.UNLIMITED) {
                    0L
                } else {
                    maxOf(nowMs, baseExpiry) + tier.durationMillis
                }

                tx.update(
                    walletRef,
                    mapOf(
                        "balance" to roundCents(wBal - walletCost),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    treasuryRef(),
                    mapOf(
                        "balance" to roundCents(tBal + usdCredit),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    userDoc(),
                    mapOf(
                        "labAccessTier" to tier.name,
                        "labAccessExpiresAt" to nextExpiry,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    txRef,
                    mapOf(
                        "fromAccountId" to walletDocId,
                        "toAccountId" to TREASURY_ACCOUNT_ID,
                        "fromAccountNumber" to wAcct,
                        "toAccountNumber" to "LAB",
                        "fromName" to wName.take(80),
                        "toName" to "ZR Science & Tech Lab",
                        "participantUids" to listOf(uid, TREASURY_UID),
                        "title" to "ZR Lab Pass: ${tier.label}".take(120),
                        "subtitle" to "${tier.durationLabel} • Chemistry, Tech & AI Lab".take(160),
                        "category" to TransactionCategory.UTILITY.name,
                        "amount" to walletCost,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                val parsed = FirestoreMapper.toUserProfile(pSnap) ?: UserProfile(id = uid, userId = uid)
                updatedProfile = parsed.copy(
                    labAccessTier = tier.name,
                    labAccessExpiresAt = nextExpiry,
                    updatedAt = nowMs
                )
            }.await()

            Result.success(updatedProfile ?: UserProfile(id = uid, userId = uid, labAccessTier = tier.name))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun claimCreatorEarnings(totalLikes: Long): Result<Double> {
        guestStore?.let { return it.claimCreatorEarnings(totalLikes) }
        return try {
            val uid = requireUid()
            val bonus = roundCents((totalLikes.coerceAtLeast(10L) * 0.35).coerceIn(12.0, 250.0))
            val txRef = ledgerTxCol().document("tx_${UUID.randomUUID()}")

            firestoreDb().runTransaction { tx ->
                val tSnap = tx.get(treasuryRef())
                val uSnap = tx.get(myWalletRef())
                require(tSnap.exists() && uSnap.exists()) { "Payout service unavailable" }
                val tBal = (tSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                val uBal = (uSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                require(tBal >= bonus) { "Payout service temporarily unavailable" }

                val tAcct = tSnap.getString("accountNumber") ?: TREASURY_ACCOUNT_NUMBER
                val uAcct = uSnap.getString("accountNumber") ?: ""
                val uName = uSnap.getString("name") ?: "Creator"

                tx.update(treasuryRef(), mapOf("balance" to roundCents(tBal - bonus), "updatedAt" to FieldValue.serverTimestamp()))
                tx.update(myWalletRef(), mapOf("balance" to roundCents(uBal + bonus), "updatedAt" to FieldValue.serverTimestamp()))
                tx.set(
                    txRef,
                    mapOf(
                        "fromAccountId" to TREASURY_ACCOUNT_ID,
                        "toAccountId" to uid,
                        "fromAccountNumber" to tAcct,
                        "toAccountNumber" to uAcct.ifBlank { uid.take(12) },
                        "fromName" to "Creator Fund",
                        "toName" to uName.take(80),
                        "participantUids" to listOf(uid, TREASURY_UID),
                        "title" to "Creator Rewards Disbursed",
                        "subtitle" to "Engagement royalty payout",
                        "category" to TransactionCategory.REWARD.name,
                        "amount" to bonus,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(bonus)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleCardFrozen(): Result<Boolean> {
        guestStore?.let { return it.toggleCardFrozen() }
        return try {
            requireUid()
            val nextFrozen = firestoreDb().runTransaction { tx ->
                val snap = tx.get(myWalletRef())
                require(snap.exists()) { "Wallet not found" }
                val next = !(snap.getBoolean("cardFrozen") ?: false)
                tx.update(myWalletRef(), mapOf("cardFrozen" to next, "updatedAt" to FieldValue.serverTimestamp()))
                next
            }.await()
            Result.success(nextFrozen)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateCardSpendLimit(limit: Double): Result<Unit> {
        guestStore?.let { return it.updateCardSpendLimit(limit) }
        return try {
            requireUid()
            require(limit in 100.0..25000.0) { "Limit must be between $100 and $25,000" }
            myWalletRef().update(
                mapOf(
                    "monthlySpendLimit" to roundCents(limit),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Savings Vault Operations (Atomic Wallet <-> Vault) ---

    suspend fun createSavingsVault(
        name: String,
        targetAmount: Double,
        initialDeposit: Double,
        apyPercent: Double,
        accentColorHex: String
    ): Result<Unit> {
        guestStore?.let { return it.createSavingsVault(name, targetAmount, initialDeposit, apyPercent, accentColorHex) }
        return try {
            val uid = requireUid()
            val cleanName = name.trim().take(48)
            require(cleanName.isNotEmpty()) { "Enter a savings goal name" }
            require(targetAmount > 0.0) { "Target amount must be greater than zero" }
            val roundedDeposit = roundCents(initialDeposit.coerceAtLeast(0.0))
            val vaultId = "vault_${UUID.randomUUID()}"
            val vaultRef = vaultsCol().document(vaultId)
            val txRef = ledgerTxCol().document("tx_${UUID.randomUUID()}")

            firestoreDb().runTransaction { tx ->
                val uSnap = tx.get(myWalletRef())
                require(uSnap.exists()) { "Wallet unavailable" }
                val bal = (uSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                require(bal >= roundedDeposit) { "Insufficient wallet balance for initial deposit" }
                val uAcct = uSnap.getString("accountNumber") ?: ""
                val uName = uSnap.getString("name") ?: "Member"

                tx.set(
                    vaultRef,
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "targetAmount" to roundCents(targetAmount),
                        "savedAmount" to roundedDeposit,
                        "apyPercent" to apyPercent.coerceIn(0.0, 50.0),
                        "accentColorHex" to accentColorHex.take(16).ifBlank { "#00F0FF" },
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (roundedDeposit > 0.0) {
                    tx.update(myWalletRef(), mapOf("balance" to roundCents(bal - roundedDeposit), "updatedAt" to FieldValue.serverTimestamp()))
                    tx.set(
                        txRef,
                        mapOf(
                            "fromAccountId" to uid,
                            "toAccountId" to vaultId,
                            "fromAccountNumber" to uAcct.ifBlank { uid.take(12) },
                            "toAccountNumber" to "VAULT",
                            "fromName" to uName.take(80),
                            "toName" to cleanName,
                            "participantUids" to listOf(uid),
                            "title" to "Saved to $cleanName",
                            "subtitle" to "Initial vault transfer (${apyPercent}% APY)",
                            "category" to TransactionCategory.SAVINGS.name,
                            "amount" to roundedDeposit,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun depositToSavingsVault(vault: SavingsVault, amount: Double): Result<Unit> {
        guestStore?.let { return it.depositToSavingsVault(vault, amount) }
        return try {
            val uid = requireUid()
            require(amount > 0.0) { "Amount must be greater than zero" }
            val rounded = roundCents(amount)
            val vaultRef = vaultsCol().document(vault.id)
            val txRef = ledgerTxCol().document("tx_${UUID.randomUUID()}")

            firestoreDb().runTransaction { tx ->
                val uSnap = tx.get(myWalletRef())
                val vaultSnap = tx.get(vaultRef)
                require(uSnap.exists() && vaultSnap.exists()) { "Wallet or vault unavailable" }
                val bal = (uSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                require(bal >= rounded) { "Insufficient wallet balance" }
                val curSaved = (vaultSnap.get("savedAmount") as? Number)?.toDouble() ?: 0.0
                val uAcct = uSnap.getString("accountNumber") ?: ""
                val uName = uSnap.getString("name") ?: "Member"

                tx.update(myWalletRef(), mapOf("balance" to roundCents(bal - rounded), "updatedAt" to FieldValue.serverTimestamp()))
                tx.update(vaultRef, mapOf("savedAmount" to roundCents(curSaved + rounded), "updatedAt" to FieldValue.serverTimestamp()))
                tx.set(
                    txRef,
                    mapOf(
                        "fromAccountId" to uid,
                        "toAccountId" to vault.id,
                        "fromAccountNumber" to uAcct.ifBlank { uid.take(12) },
                        "toAccountNumber" to "VAULT",
                        "fromName" to uName.take(80),
                        "toName" to vault.name.take(80),
                        "participantUids" to listOf(uid),
                        "title" to "Saved to ${vault.name}".take(120),
                        "subtitle" to "${vault.apyPercent}% APY Vault transfer",
                        "category" to TransactionCategory.SAVINGS.name,
                        "amount" to rounded,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun withdrawFromSavingsVault(vault: SavingsVault, amount: Double): Result<Unit> {
        guestStore?.let { return it.withdrawFromSavingsVault(vault, amount) }
        return try {
            val uid = requireUid()
            require(amount > 0.0) { "Amount must be greater than zero" }
            val rounded = roundCents(amount)
            val vaultRef = vaultsCol().document(vault.id)
            val txRef = ledgerTxCol().document("tx_${UUID.randomUUID()}")

            firestoreDb().runTransaction { tx ->
                val uSnap = tx.get(myWalletRef())
                val vaultSnap = tx.get(vaultRef)
                require(uSnap.exists() && vaultSnap.exists()) { "Vault not found" }
                val curSaved = (vaultSnap.get("savedAmount") as? Number)?.toDouble() ?: 0.0
                require(curSaved >= rounded) { "Insufficient balance in ${vault.name}" }
                val bal = (uSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                val uAcct = uSnap.getString("accountNumber") ?: ""
                val uName = uSnap.getString("name") ?: "Member"

                tx.update(myWalletRef(), mapOf("balance" to roundCents(bal + rounded), "updatedAt" to FieldValue.serverTimestamp()))
                tx.update(vaultRef, mapOf("savedAmount" to roundCents(curSaved - rounded), "updatedAt" to FieldValue.serverTimestamp()))
                tx.set(
                    txRef,
                    mapOf(
                        "fromAccountId" to vault.id,
                        "toAccountId" to uid,
                        "fromAccountNumber" to "VAULT",
                        "toAccountNumber" to uAcct.ifBlank { uid.take(12) },
                        "fromName" to vault.name.take(80),
                        "toName" to uName.take(80),
                        "participantUids" to listOf(uid),
                        "title" to "Withdrew from ${vault.name}".take(120),
                        "subtitle" to "Transferred back to ZR Wallet",
                        "category" to TransactionCategory.SAVINGS.name,
                        "amount" to rounded,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun claimVaultInterest(vault: SavingsVault): Result<Double> {
        guestStore?.let { return it.claimVaultInterest(vault) }
        return try {
            val uid = requireUid()
            val interest = roundCents((vault.savedAmount * (vault.apyPercent / 100.0) / 12.0).coerceAtLeast(1.25))
            val vaultRef = vaultsCol().document(vault.id)
            val txRef = ledgerTxCol().document("tx_${UUID.randomUUID()}")
            firestoreDb().runTransaction { tx ->
                val tSnap = tx.get(treasuryRef())
                val uSnap = tx.get(myWalletRef())
                val vSnap = tx.get(vaultRef)
                require(tSnap.exists() && vSnap.exists()) { "Vault unavailable" }
                val tBal = (tSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                require(tBal >= interest) { "Yield payout temporarily unavailable" }
                val cur = (vSnap.get("savedAmount") as? Number)?.toDouble() ?: 0.0
                val tAcct = tSnap.getString("accountNumber") ?: TREASURY_ACCOUNT_NUMBER
                val uAcct = uSnap.getString("accountNumber") ?: "VAULT"

                tx.update(treasuryRef(), mapOf("balance" to roundCents(tBal - interest), "updatedAt" to FieldValue.serverTimestamp()))
                tx.update(vaultRef, mapOf("savedAmount" to roundCents(cur + interest), "updatedAt" to FieldValue.serverTimestamp()))
                tx.set(
                    txRef,
                    mapOf(
                        "fromAccountId" to TREASURY_ACCOUNT_ID,
                        "toAccountId" to uid,
                        "fromAccountNumber" to tAcct,
                        "toAccountNumber" to uAcct,
                        "fromName" to "ZR Savings",
                        "toName" to "${vault.name} Vault".take(80),
                        "participantUids" to listOf(uid, TREASURY_UID),
                        "title" to "Interest Earned: ${vault.name}".take(120),
                        "subtitle" to "${vault.apyPercent}% APY yield credited",
                        "category" to TransactionCategory.REWARD.name,
                        "amount" to interest,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(interest)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Loan Operations (Funded from & Repaid to Treasury) ---

    suspend fun applyForLoan(purpose: String, amount: Double, termMonths: Int): Result<Unit> {
        guestStore?.let { return it.applyForLoan(purpose, amount, termMonths) }
        return try {
            val uid = requireUid()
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
            val loanId = "loan_${UUID.randomUUID()}"

            val loanRef = loansCol().document(loanId)
            val txRef = ledgerTxCol().document("tx_${UUID.randomUUID()}")

            firestoreDb().runTransaction { tx ->
                val tSnap = tx.get(treasuryRef())
                val uSnap = tx.get(myWalletRef())
                require(tSnap.exists() && uSnap.exists()) { "Credit service unavailable" }
                val tBal = (tSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                val uBal = (uSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                require(tBal >= roundedPrincipal) { "Credit service temporarily unavailable" }

                val tAcct = tSnap.getString("accountNumber") ?: TREASURY_ACCOUNT_NUMBER
                val uAcct = uSnap.getString("accountNumber") ?: ""
                val uName = uSnap.getString("name") ?: "Member"

                tx.update(treasuryRef(), mapOf("balance" to roundCents(tBal - roundedPrincipal), "updatedAt" to FieldValue.serverTimestamp()))
                tx.update(myWalletRef(), mapOf("balance" to roundCents(uBal + roundedPrincipal), "updatedAt" to FieldValue.serverTimestamp()))
                tx.set(
                    loanRef,
                    mapOf(
                        "userId" to uid,
                        "purpose" to cleanPurpose,
                        "principalAmount" to roundedPrincipal,
                        "remainingAmount" to totalRepayable,
                        "aprPercent" to apr,
                        "termMonths" to termMonths,
                        "monthlyPayment" to monthlyPayment,
                        "status" to "ACTIVE",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    txRef,
                    mapOf(
                        "fromAccountId" to TREASURY_ACCOUNT_ID,
                        "toAccountId" to uid,
                        "fromAccountNumber" to tAcct,
                        "toAccountNumber" to uAcct.ifBlank { uid.take(12) },
                        "fromName" to "ZR Credit",
                        "toName" to uName.take(80),
                        "participantUids" to listOf(uid, TREASURY_UID),
                        "title" to "Loan Disbursed: $cleanPurpose".take(120),
                        "subtitle" to "$termMonths mo @ $apr% APR • ZR Credit",
                        "category" to TransactionCategory.LOAN.name,
                        "amount" to roundedPrincipal,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun repayLoan(loan: LoanRecord, amount: Double): Result<Unit> {
        guestStore?.let { return it.repayLoan(loan, amount) }
        return try {
            val uid = requireUid()
            require(loan.status == "ACTIVE" && loan.remainingAmount > 0.0) { "Loan is already paid off" }
            require(amount > 0.0) { "Repayment amount must be positive" }
            val payment = roundCents(amount.coerceAtMost(loan.remainingAmount))

            val loanRef = loansCol().document(loan.id)
            val txRef = ledgerTxCol().document("tx_${UUID.randomUUID()}")

            firestoreDb().runTransaction { tx ->
                val tSnap = tx.get(treasuryRef())
                val uSnap = tx.get(myWalletRef())
                val loanSnap = tx.get(loanRef)
                require(tSnap.exists() && uSnap.exists() && loanSnap.exists()) { "Wallet or loan unavailable" }
                val uBal = (uSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                val tBal = (tSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                require(uBal >= payment) { "Insufficient wallet balance for repayment" }
                val rem = (loanSnap.get("remainingAmount") as? Number)?.toDouble() ?: loan.remainingAmount
                val clampedPay = roundCents(payment.coerceAtMost(rem))
                val newRemaining = roundCents((rem - clampedPay).coerceAtLeast(0.0))
                val newStatus = if (newRemaining <= 0.01) "PAID" else "ACTIVE"
                val finalRemaining = if (newStatus == "PAID") 0.0 else newRemaining

                val uAcct = uSnap.getString("accountNumber") ?: ""
                val uName = uSnap.getString("name") ?: "Member"
                val tAcct = tSnap.getString("accountNumber") ?: TREASURY_ACCOUNT_NUMBER

                tx.update(myWalletRef(), mapOf("balance" to roundCents(uBal - clampedPay), "updatedAt" to FieldValue.serverTimestamp()))
                tx.update(treasuryRef(), mapOf("balance" to roundCents(tBal + clampedPay), "updatedAt" to FieldValue.serverTimestamp()))
                tx.update(
                    loanRef,
                    mapOf(
                        "remainingAmount" to finalRemaining,
                        "status" to newStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    txRef,
                    mapOf(
                        "fromAccountId" to uid,
                        "toAccountId" to TREASURY_ACCOUNT_ID,
                        "fromAccountNumber" to uAcct.ifBlank { uid.take(12) },
                        "toAccountNumber" to tAcct,
                        "fromName" to uName.take(80),
                        "toName" to "ZR Credit",
                        "participantUids" to listOf(uid, TREASURY_UID),
                        "title" to "Loan Repayment: ${loan.purpose}".take(120),
                        "subtitle" to if (newStatus == "PAID") "Paid in full" else "Remaining: $${"%.2f".format(finalRemaining)}",
                        "category" to TransactionCategory.LOAN.name,
                        "amount" to clampedPay,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Ad Campaign Operations (Paid to Treasury) ---

    suspend fun launchAdCampaign(
        reelId: String,
        campaignTitle: String,
        goal: String,
        targetAudience: String,
        dailyBudget: Double,
        durationDays: Int
    ): Result<Unit> {
        guestStore?.let { return it.launchAdCampaign(reelId, campaignTitle, goal, targetAudience, dailyBudget, durationDays) }
        return try {
            val uid = requireUid()
            require(reelId.isNotBlank()) { "Select a reel to promote" }
            val cleanTitle = campaignTitle.trim().take(60).ifBlank { "Reel Boost Campaign" }
            require(dailyBudget in 5.0..500.0) { "Daily budget must be between $5 and $500" }
            require(durationDays in 1..30) { "Duration must be between 1 and 30 days" }
            val totalBudget = roundCents(dailyBudget * durationDays)
            val cleanAudience = targetAudience.trim().ifBlank { "#zr" }.take(64)

            val adRef = adsCol().document("ad_${UUID.randomUUID()}")
            val txRef = ledgerTxCol().document("tx_${UUID.randomUUID()}")

            firestoreDb().runTransaction { tx ->
                val tSnap = tx.get(treasuryRef())
                val uSnap = tx.get(myWalletRef())
                require(tSnap.exists() && uSnap.exists()) { "Wallet or Treasury unavailable" }
                val uBal = (uSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                val tBal = (tSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                require(uBal >= totalBudget) { "Insufficient wallet balance (needs $${"%.2f".format(totalBudget)})" }

                val uAcct = uSnap.getString("accountNumber") ?: ""
                val uName = uSnap.getString("name") ?: "Member"
                val tAcct = tSnap.getString("accountNumber") ?: TREASURY_ACCOUNT_NUMBER

                tx.update(myWalletRef(), mapOf("balance" to roundCents(uBal - totalBudget), "updatedAt" to FieldValue.serverTimestamp()))
                tx.update(treasuryRef(), mapOf("balance" to roundCents(tBal + totalBudget), "updatedAt" to FieldValue.serverTimestamp()))
                tx.set(
                    adRef,
                    mapOf(
                        "userId" to uid,
                        "reelId" to reelId.take(128),
                        "campaignTitle" to cleanTitle,
                        "goal" to goal.take(32).ifBlank { "Views" },
                        "targetAudience" to cleanAudience,
                        "dailyBudget" to roundCents(dailyBudget),
                        "totalBudget" to totalBudget,
                        "impressions" to 0L,
                        "clicks" to 0L,
                        "status" to "ACTIVE",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    txRef,
                    mapOf(
                        "fromAccountId" to uid,
                        "toAccountId" to TREASURY_ACCOUNT_ID,
                        "fromAccountNumber" to uAcct.ifBlank { uid.take(12) },
                        "toAccountNumber" to tAcct,
                        "fromName" to uName.take(80),
                        "toName" to "ZR Ads",
                        "participantUids" to listOf(uid, TREASURY_UID),
                        "title" to "Ad Boost: $cleanTitle".take(120),
                        "subtitle" to "$durationDays days • $goal • $cleanAudience".take(160),
                        "category" to TransactionCategory.AD_SPEND.name,
                        "amount" to totalBudget,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleAdCampaignStatus(campaign: AdCampaign): Result<Unit> {
        guestStore?.let { return it.toggleAdCampaignStatus(campaign) }
        return try {
            requireUid()
            val ref = adsCol().document(campaign.id)
            val snap = ref.get().await()
            require(snap.exists()) { "Campaign not found" }
            val nextStatus = if (snap.getString("status") == "ACTIVE") "PAUSED" else "ACTIVE"
            ref.update(
                mapOf(
                    "status" to nextStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordAdImpression(campaignId: String) {
        if (guestStore != null) {
            guestStore.recordAdImpression(campaignId)
            return
        }
        if (!isValidDocId(campaignId)) return
        runCatching {
            requireUid()
            adsCol().document(campaignId).update(
                mapOf(
                    "impressions" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun recordAdClick(campaignId: String) {
        if (guestStore != null) {
            guestStore.recordAdClick(campaignId)
            return
        }
        if (!isValidDocId(campaignId)) return
        runCatching {
            requireUid()
            adsCol().document(campaignId).update(
                mapOf(
                    "clicks" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    // --- Studio, Architecture, Science Molecules & Tech Projects ---

    suspend fun saveStudioExport(record: StudioExportRecord): Result<Unit> {
        guestStore?.let { return it.saveStudioExport(record) }
        return try {
            val uid = requireUid()
            val docId = record.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { UUID.randomUUID().toString() }
            exportsCol().document(docId).set(
                mapOf(
                    "userId" to uid,
                    "toolId" to record.toolId.id,
                    "fileName" to record.fileName.take(120).ifBlank { "export.dat" },
                    "filePath" to record.filePath.take(500).ifBlank { "memory://export" },
                    "summary" to record.summary.take(300),
                    "executedOnServer" to record.executedOnServer,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteStudioExport(record: StudioExportRecord) {
        if (guestStore != null) {
            guestStore.deleteStudioExport(record)
            return
        }
        runCatching {
            requireUid()
            val docId = record.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            exportsCol().document(docId).delete().await()
        }
        if (!record.executedOnServer && record.filePath.isNotBlank()) {
            runCatching { File(record.filePath).delete() }
        }
    }

    suspend fun saveArchitectureProject(
        projectName: String,
        ceilingHeightMeters: Float,
        costPerSqMeterUsd: Float,
        rooms: List<ArchitectureRoom>
    ): Result<Unit> {
        guestStore?.let { return it.saveArchitectureProject(projectName, ceilingHeightMeters, costPerSqMeterUsd, rooms) }
        return try {
            val uid = requireUid()
            val nativeRooms = rooms.take(30).map { r ->
                mapOf(
                    "id" to r.id,
                    "name" to r.name.take(40),
                    "widthMeters" to r.widthMeters.toDouble(),
                    "lengthMeters" to r.lengthMeters.toDouble(),
                    "doors" to r.doors,
                    "windows" to r.windows,
                    "accentHex" to r.accentHex
                )
            }
            val ref = archRef()
            val existingSnap = ref.get().await()
            val editablePayload = mapOf<String, Any>(
                "projectName" to projectName.trim().ifBlank { "Studio Loft" }.take(80),
                "ceilingHeightMeters" to ceilingHeightMeters.coerceIn(1.5f, 20f).toDouble(),
                "costPerSqMeterUsd" to costPerSqMeterUsd.coerceIn(0f, 50000f).toDouble(),
                "rooms" to nativeRooms,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existingSnap.exists()) {
                ref.update(editablePayload).await()
            } else {
                val createPayload = editablePayload + mapOf(
                    "userId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                ref.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveMoleculeGraph(graph: MoleculeGraph, analysis: MoleculeAnalysis): Result<SavedMoleculeRecord> {
        guestStore?.let { return it.saveMoleculeGraph(graph, analysis) }
        return try {
            val uid = requireUid()
            val docId = "mol_${UUID.randomUUID()}"
            val cleanName = graph.name.trim().ifBlank { "Custom Molecule" }.take(60)
            val atomMaps = graph.atoms.take(100).map { a ->
                mapOf("id" to a.id, "element" to a.element, "x" to a.x.toDouble(), "y" to a.y.toDouble())
            }
            val bondMaps = graph.bonds.take(150).map { b ->
                mapOf("id" to b.id, "fromId" to b.fromId, "toId" to b.toId, "order" to b.order)
            }
            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "iupac" to graph.iupac.take(120).ifBlank { null },
                "description" to graph.description.take(240).ifBlank { null },
                "formula" to analysis.formula.ifBlank { "Empty" }.take(64),
                "molarMass" to analysis.molarMass.coerceAtLeast(0.0),
                "atoms" to atomMaps,
                "bonds" to bondMaps,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            moleculesCol().document(docId).set(payload).await()
            val now = System.currentTimeMillis()
            Result.success(
                SavedMoleculeRecord(
                    id = docId,
                    name = cleanName,
                    iupac = graph.iupac,
                    description = graph.description,
                    formula = analysis.formula,
                    molarMass = analysis.molarMass,
                    atoms = graph.atoms,
                    bonds = graph.bonds,
                    createdAt = now,
                    updatedAt = now
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteSavedMolecule(moleculeId: String): Result<Unit> {
        guestStore?.let { return it.deleteSavedMolecule(moleculeId) }
        return try {
            requireUid()
            require(isValidDocId(moleculeId)) { "Invalid molecule ID" }
            moleculesCol().document(moleculeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveTechProject(
        name: String,
        toolType: TechProjectType,
        summary: String,
        configData: Map<String, String>,
        generatedArtifact: String
    ): Result<TechProjectRecord> {
        guestStore?.let { return it.saveTechProject(name, toolType, summary, configData, generatedArtifact) }
        return try {
            val uid = requireUid()
            val docId = "tech_${UUID.randomUUID()}"
            val cleanName = name.trim().ifBlank { toolType.label }.take(80)
            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "toolType" to toolType.name,
                "summary" to summary.trim().take(300),
                "configData" to configData,
                "generatedArtifact" to generatedArtifact.take(4000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            techProjectsCol().document(docId).set(payload).await()
            val now = System.currentTimeMillis()
            Result.success(
                TechProjectRecord(
                    id = docId,
                    name = cleanName,
                    toolType = toolType,
                    summary = summary,
                    configData = configData,
                    generatedArtifact = generatedArtifact,
                    createdAt = now,
                    updatedAt = now
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteTechProject(projectId: String): Result<Unit> {
        guestStore?.let { return it.deleteTechProject(projectId) }
        return try {
            requireUid()
            require(isValidDocId(projectId)) { "Invalid project ID" }
            techProjectsCol().document(projectId).delete().await()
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

    // --- Real-Time Notifications ---

    fun observeNotifications(): Flow<List<AppNotification>> =
        guestStore?.observeNotifications() ?: notificationsCol()
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { FirestoreMapper.toAppNotification(it) }
                    .sortedByDescending { it.createdAt }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing notifications", error)
                emit(emptyList())
            }

    suspend fun markNotificationRead(notifId: String): Result<Unit> {
        guestStore?.let { return it.markNotificationRead(notifId) }
        return try {
            requireUid()
            require(isValidDocId(notifId)) { "Invalid notification ID" }
            notificationsCol().document(notifId).update("isRead", true).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(current: List<AppNotification>): Result<Unit> {
        guestStore?.let { return it.markAllNotificationsRead() }
        return try {
            requireUid()
            val unread = current.filter { !it.isRead }
            if (unread.isEmpty()) return Result.success(Unit)
            val batch = firestoreDb().batch()
            unread.take(400).forEach { n ->
                if (isValidDocId(n.id)) {
                    batch.update(notificationsCol().document(n.id), "isRead", true)
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteNotification(notifId: String): Result<Unit> {
        guestStore?.let { return it.deleteNotification(notifId) }
        return try {
            requireUid()
            require(isValidDocId(notifId)) { "Invalid notification ID" }
            notificationsCol().document(notifId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun pushNotificationBestEffort(
        recipientUid: String,
        type: NotificationType,
        title: String,
        body: String,
        targetId: String = "",
        senderName: String? = null,
        senderHandle: String? = null
    ) {
        if (recipientUid.isBlank() || !isValidDocId(recipientUid) || recipientUid == TREASURY_UID) return
        try {
            val uid = requireUid()
            val profileSnap = userDoc().get().await()
            val sName = senderName?.ifBlank { null }
                ?: profileSnap.getString("displayName")?.ifBlank { null }
                ?: "Member"
            val sHandle = senderHandle?.ifBlank { null }
                ?: profileSnap.getString("handle")?.ifBlank { null }
                ?: "@zr"
            val docId = "notif_${UUID.randomUUID()}"
            val payload = mapOf(
                "userId" to recipientUid,
                "senderId" to uid,
                "senderName" to sName.take(60),
                "senderHandle" to sHandle.take(32),
                "type" to type.name,
                "title" to title.take(80),
                "body" to body.take(240),
                "targetId" to targetId.take(128),
                "isRead" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
            notificationsCol(recipientUid).document(docId).set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Best-effort notification failed", e)
        }
    }

    // --- Real-Time WhatsApp-Style Messaging ---

    fun deterministicConversationId(uidA: String, uidB: String): String =
        listOf(uidA, uidB).sorted().joinToString("_").take(128)

    fun observeConversations(): Flow<List<ChatConversation>> =
        guestStore?.observeConversations() ?: conversationsCol()
            .whereArrayContains("participantUids", userId)
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { FirestoreMapper.toChatConversation(it) }
                    .sortedByDescending { it.lastMessageAt }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing conversations", error)
                emit(emptyList())
            }

    fun observePublicChannels(): Flow<List<ChatConversation>> =
        guestStore?.observePublicChannels() ?: conversationsCol()
            .whereEqualTo("conversationType", "CHANNEL")
            .whereEqualTo("isPublic", true)
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { FirestoreMapper.toChatConversation(it) }
                    .sortedByDescending { it.lastMessageAt }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing public channels", error)
                emit(emptyList())
            }

    suspend fun createGroup(
        title: String,
        description: String,
        members: List<PersonAccount>,
        myName: String,
        myHandle: String
    ): Result<ChatConversation> {
        guestStore?.let { return it.createGroup(title, description, members, myName, myHandle) }
        return try {
            val uid = requireUid()
            val cleanTitle = title.trim().take(60)
            require(cleanTitle.isNotEmpty()) { "Enter a group name" }
            val cleanDesc = description.trim().take(200)
            val groupId = "grp_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val cleanMembers = members.filter { it.ownerUid.isNotBlank() && it.ownerUid != uid && isValidDocId(it.ownerUid) }.distinctBy { it.ownerUid }
            val participants = (listOf(uid) + cleanMembers.map { it.ownerUid }).distinct().take(100)
            val names = buildMap {
                put(uid, myName.ifBlank { "Member" }.take(60))
                cleanMembers.forEach { put(it.ownerUid, it.name.ifBlank { "Member" }.take(60)) }
            }
            val handles = buildMap {
                put(uid, myHandle.ifBlank { "@zr" }.take(32))
                cleanMembers.forEach { put(it.ownerUid, it.handle.ifBlank { "@zr" }.take(32)) }
            }
            val unread = participants.associateWith { 0L }
            val admins = listOf(uid)
            val payload = mapOf(
                "conversationType" to "GROUP",
                "title" to cleanTitle,
                "description" to cleanDesc,
                "adminUids" to admins,
                "isPublic" to false,
                "participantUids" to participants,
                "participantNames" to names,
                "participantHandles" to handles,
                "lastMessage" to "Group created",
                "lastMessageSenderId" to uid,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "unreadCounts" to unread,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            conversationsCol().document(groupId).set(payload).await()
            val now = System.currentTimeMillis()
            Result.success(
                ChatConversation(
                    id = groupId,
                    conversationType = "GROUP",
                    title = cleanTitle,
                    description = cleanDesc,
                    adminUids = admins,
                    isPublic = false,
                    participantUids = participants,
                    participantNames = names,
                    participantHandles = handles,
                    lastMessage = "Group created",
                    lastMessageSenderId = uid,
                    lastMessageAt = now,
                    unreadCounts = unread,
                    createdAt = now,
                    updatedAt = now
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createChannel(
        title: String,
        description: String,
        isPublic: Boolean,
        myName: String,
        myHandle: String
    ): Result<ChatConversation> {
        guestStore?.let { return it.createChannel(title, description, isPublic, myName, myHandle) }
        return try {
            val uid = requireUid()
            val cleanTitle = title.trim().take(60)
            require(cleanTitle.isNotEmpty()) { "Enter a channel name" }
            val cleanDesc = description.trim().take(240)
            val channelId = "chn_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val cleanMyName = myName.ifBlank { "Member" }.take(60)
            val cleanMyHandle = myHandle.ifBlank { "@zr" }.take(32)
            val participants = listOf(uid)
            val names = mapOf(uid to cleanMyName)
            val handles = mapOf(uid to cleanMyHandle)
            val unread = mapOf(uid to 0L)
            val admins = listOf(uid)
            val payload = mapOf(
                "conversationType" to "CHANNEL",
                "title" to cleanTitle,
                "description" to cleanDesc,
                "adminUids" to admins,
                "isPublic" to isPublic,
                "participantUids" to participants,
                "participantNames" to names,
                "participantHandles" to handles,
                "lastMessage" to "Channel created",
                "lastMessageSenderId" to uid,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "unreadCounts" to unread,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            conversationsCol().document(channelId).set(payload).await()
            val now = System.currentTimeMillis()
            Result.success(
                ChatConversation(
                    id = channelId,
                    conversationType = "CHANNEL",
                    title = cleanTitle,
                    description = cleanDesc,
                    adminUids = admins,
                    isPublic = isPublic,
                    participantUids = participants,
                    participantNames = names,
                    participantHandles = handles,
                    lastMessage = "Channel created",
                    lastMessageSenderId = uid,
                    lastMessageAt = now,
                    unreadCounts = unread,
                    createdAt = now,
                    updatedAt = now
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun joinChannel(
        channel: ChatConversation,
        myName: String,
        myHandle: String
    ): Result<ChatConversation> {
        guestStore?.let { return it.joinChannel(channel, myName, myHandle) }
        return try {
            val uid = requireUid()
            if (channel.participantUids.contains(uid)) return Result.success(channel)
            val convRef = conversationsCol().document(channel.id)
            val nextParticipants = (channel.participantUids + uid).distinct()
            val nextNames = channel.participantNames + (uid to myName.ifBlank { "Member" }.take(60))
            val nextHandles = channel.participantHandles + (uid to myHandle.ifBlank { "@zr" }.take(32))
            val nextUnread = channel.unreadCounts + (uid to 0L)
            convRef.update(
                mapOf(
                    "participantUids" to nextParticipants,
                    "participantNames" to nextNames,
                    "participantHandles" to nextHandles,
                    "unreadCounts" to nextUnread,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(
                channel.copy(
                    participantUids = nextParticipants,
                    participantNames = nextNames,
                    participantHandles = nextHandles,
                    unreadCounts = nextUnread,
                    updatedAt = System.currentTimeMillis()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeMessages(conversationId: String): Flow<List<ChatMessage>> =
        guestStore?.observeMessages(conversationId) ?: conversationsCol()
            .document(conversationId)
            .collection("messages")
            .whereArrayContains("participantUids", userId)
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { FirestoreMapper.toChatMessage(it) }
                    .sortedBy { it.createdAt }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing messages for $conversationId", error)
                emit(emptyList())
            }

    suspend fun getOrCreateConversation(
        otherUid: String,
        otherName: String,
        otherHandle: String,
        myName: String,
        myHandle: String
    ): Result<ChatConversation> {
        guestStore?.let {
            return it.getOrCreateConversation(otherUid, otherName, otherHandle, myName, myHandle)
        }
        return try {
            val uid = requireUid()
            require(otherUid.isNotBlank() && otherUid != uid && isValidDocId(otherUid)) {
                "Select a valid user to chat with"
            }
            val convId = deterministicConversationId(uid, otherUid)
            val convRef = conversationsCol().document(convId)
            // Query with participant filter instead of direct .get() so non-existent docs never trigger PERMISSION_DENIED
            val existing = conversationsCol()
                .whereArrayContains("participantUids", uid)
                .get()
                .await()
                .documents
                .firstOrNull { it.id == convId }
            if (existing != null && existing.exists()) {
                val parsed = FirestoreMapper.toChatConversation(existing)
                if (parsed != null) return Result.success(parsed)
            }
            val participants = listOf(uid, otherUid).sorted()
            val cleanMyName = myName.ifBlank { "Member" }.take(60)
            val cleanOtherName = otherName.ifBlank { "Member" }.take(60)
            val cleanMyHandle = myHandle.ifBlank { "@zr" }.take(32)
            val cleanOtherHandle = otherHandle.ifBlank { "@zr" }.take(32)
            val names = mapOf(uid to cleanMyName, otherUid to cleanOtherName)
            val handles = mapOf(uid to cleanMyHandle, otherUid to cleanOtherHandle)
            val unread = mapOf(uid to 0L, otherUid to 0L)
            val payload = mapOf(
                "participantUids" to participants,
                "participantNames" to names,
                "participantHandles" to handles,
                "lastMessage" to "",
                "lastMessageSenderId" to uid,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "unreadCounts" to unread,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            convRef.set(payload).await()
            val now = System.currentTimeMillis()
            Result.success(
                ChatConversation(
                    id = convId,
                    participantUids = participants,
                    participantNames = names,
                    participantHandles = handles,
                    lastMessage = "",
                    lastMessageSenderId = uid,
                    lastMessageAt = now,
                    unreadCounts = unread,
                    createdAt = now,
                    updatedAt = now
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        conversation: ChatConversation,
        text: String,
        senderName: String,
        senderHandle: String,
        replyToText: String = ""
    ): Result<Unit> {
        guestStore?.let { return it.sendMessage(conversation.id, text, senderName, replyToText) }
        return try {
            val uid = requireUid()
            val cleanText = text.trim().take(1000)
            require(cleanText.isNotEmpty()) { "Message cannot be empty" }
            require(isValidDocId(conversation.id)) { "Invalid conversation ID" }
            require(conversation.canSendMessage(uid)) { "Only channel admins can post in this channel" }
            val otherUid = conversation.otherUid(uid)
            val msgId = "msg_${UUID.randomUUID()}"
            val convRef = conversationsCol().document(conversation.id)
            val msgRef = convRef.collection("messages").document(msgId)
            val cleanSenderName = senderName.ifBlank { "Member" }.take(60)
            val participants = conversation.participantUids.ifEmpty { listOf(uid, otherUid).sorted() }

            firestoreDb().runTransaction { tx ->
                val convSnap = tx.get(convRef)
                val unreadRaw = (convSnap.get("unreadCounts") as? Map<*, *>)
                val nextUnread = buildMap {
                    put(uid, 0L)
                    for (pUid in participants) {
                        if (pUid != uid) {
                            val current = (unreadRaw?.get(pUid) as? Number)?.toLong() ?: 0L
                            put(pUid, current + 1L)
                        }
                    }
                }
                val msgPayload = mapOf(
                    "conversationId" to conversation.id,
                    "participantUids" to participants,
                    "senderId" to uid,
                    "senderName" to cleanSenderName,
                    "text" to cleanText,
                    "messageType" to "TEXT",
                    "replyToText" to replyToText.trim().take(200),
                    "readBy" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                tx.set(msgRef, msgPayload)
                tx.update(
                    convRef,
                    mapOf(
                        "lastMessage" to cleanText.take(400),
                        "lastMessageSenderId" to uid,
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "unreadCounts" to nextUnread,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            if (!conversation.isGroup && !conversation.isChannel && otherUid != uid) {
                pushNotificationBestEffort(
                    recipientUid = otherUid,
                    type = NotificationType.MESSAGE,
                    title = cleanSenderName,
                    body = cleanText.take(120),
                    targetId = conversation.id,
                    senderName = cleanSenderName,
                    senderHandle = senderHandle
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendMediaMessage(
        context: Context,
        conversation: ChatConversation,
        media: PickedChatMedia,
        caption: String,
        senderName: String,
        senderHandle: String,
        replyToText: String = "",
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<Unit> {
        guestStore?.let {
            return it.sendMediaMessage(
                context = context,
                conversationId = conversation.id,
                media = media,
                caption = caption,
                senderName = senderName,
                replyToText = replyToText,
                onProgress = onProgress
            )
        }
        return try {
            val uid = requireUid()
            require(isValidDocId(conversation.id)) { "Invalid conversation ID" }
            require(media.bytes.isNotEmpty()) { "Attachment is empty" }
            require(media.sizeBytes <= ChatMediaHelper.MAX_MEDIA_BYTES) {
                "Attachment exceeds ${ChatMediaHelper.formatFileSize(ChatMediaHelper.MAX_MEDIA_BYTES)} limit"
            }

            val otherUid = conversation.otherUid(uid)
            val msgId = "msg_${UUID.randomUUID()}"
            val convRef = conversationsCol().document(conversation.id)
            val msgRef = convRef.collection("messages").document(msgId)
            val cleanSenderName = senderName.ifBlank { "Member" }.take(60)
            val participants = conversation.participantUids.ifEmpty { listOf(uid, otherUid).sorted() }
            val cleanText = ChatMediaHelper.previewLabelFor(
                messageType = media.messageType,
                mediaName = media.fileName,
                durationMs = media.durationMs,
                caption = caption
            )

            // Cache immediately on sender device so playback/preview is instant
            runCatching {
                ChatMediaHelper.cacheMediaBytes(context, msgId, media.fileName, media.bytes)
            }

            // Encode and upload chunks to Firestore (each <= 478 KB Base64, safely below 1 MiB doc limit)
            val chunks = ChatMediaHelper.encodeChunksToBase64(media.bytes)
            val totalChunks = chunks.size
            for ((index, chunkData) in chunks.withIndex()) {
                val pct = (index.toFloat() / totalChunks.coerceAtLeast(1).toFloat()).coerceIn(0f, 0.95f)
                onProgress(pct, "Sending ${media.fileName} (${index + 1}/$totalChunks)…")
                val chunkDocId = "${msgId}_$index"
                val chunkPayload = mapOf(
                    "messageId" to msgId,
                    "chunkIndex" to index,
                    "participantUids" to participants,
                    "senderId" to uid,
                    "data" to chunkData,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                convRef.collection("media_chunks").document(chunkDocId).set(chunkPayload).await()
            }

            onProgress(0.96f, "Finalizing message…")
            firestoreDb().runTransaction { tx ->
                val convSnap = tx.get(convRef)
                val unreadRaw = (convSnap.get("unreadCounts") as? Map<*, *>)
                val currentOtherUnread = (unreadRaw?.get(otherUid) as? Number)?.toLong() ?: 0L
                val nextUnread = mapOf(
                    uid to 0L,
                    otherUid to (currentOtherUnread + 1L)
                )
                val msgPayload = mapOf(
                    "conversationId" to conversation.id,
                    "participantUids" to participants,
                    "senderId" to uid,
                    "senderName" to cleanSenderName,
                    "text" to cleanText,
                    "messageType" to media.messageType,
                    "mediaName" to media.fileName.take(120),
                    "mediaMimeType" to media.mimeType.take(120),
                    "mediaSizeBytes" to media.sizeBytes,
                    "mediaDurationMs" to media.durationMs,
                    "mediaUrl" to "",
                    "mediaChunkCount" to totalChunks,
                    "replyToText" to replyToText.trim().take(200),
                    "readBy" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                tx.set(msgRef, msgPayload)
                tx.update(
                    convRef,
                    mapOf(
                        "lastMessage" to cleanText.take(400),
                        "lastMessageSenderId" to uid,
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "unreadCounts" to nextUnread,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            onProgress(1f, "Sent")
            pushNotificationBestEffort(
                recipientUid = otherUid,
                type = NotificationType.MESSAGE,
                title = cleanSenderName,
                body = cleanText.take(120),
                targetId = conversation.id,
                senderName = cleanSenderName,
                senderHandle = senderHandle
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendVideoLinkMessage(
        conversation: ChatConversation,
        videoUrl: String,
        caption: String,
        senderName: String,
        senderHandle: String,
        replyToText: String = ""
    ): Result<Unit> {
        val cleanUrl = videoUrl.trim()
        require(cleanUrl.startsWith("https://") || cleanUrl.startsWith("http://")) {
            "Enter a valid http:// or https:// video link"
        }
        val titleName = cleanUrl.substringAfterLast('/').substringBefore('?').ifBlank { "shared_video.mp4" }.take(64)
        guestStore?.let {
            return it.sendVideoLinkMessage(
                conversationId = conversation.id,
                videoUrl = cleanUrl,
                mediaName = titleName,
                caption = caption,
                senderName = senderName,
                replyToText = replyToText
            )
        }
        return try {
            val uid = requireUid()
            require(isValidDocId(conversation.id)) { "Invalid conversation ID" }
            val otherUid = conversation.otherUid(uid)
            val msgId = "msg_${UUID.randomUUID()}"
            val convRef = conversationsCol().document(conversation.id)
            val msgRef = convRef.collection("messages").document(msgId)
            val cleanSenderName = senderName.ifBlank { "Member" }.take(60)
            val participants = conversation.participantUids.ifEmpty { listOf(uid, otherUid).sorted() }
            val cleanText = ChatMediaHelper.previewLabelFor("VIDEO", titleName, 0L, caption)

            firestoreDb().runTransaction { tx ->
                val convSnap = tx.get(convRef)
                val unreadRaw = (convSnap.get("unreadCounts") as? Map<*, *>)
                val currentOtherUnread = (unreadRaw?.get(otherUid) as? Number)?.toLong() ?: 0L
                val nextUnread = mapOf(
                    uid to 0L,
                    otherUid to (currentOtherUnread + 1L)
                )
                val msgPayload = mapOf(
                    "conversationId" to conversation.id,
                    "participantUids" to participants,
                    "senderId" to uid,
                    "senderName" to cleanSenderName,
                    "text" to cleanText,
                    "messageType" to "VIDEO",
                    "mediaName" to titleName,
                    "mediaMimeType" to "video/mp4",
                    "mediaSizeBytes" to 0L,
                    "mediaDurationMs" to 0L,
                    "mediaUrl" to cleanUrl.take(1000),
                    "mediaChunkCount" to 0,
                    "replyToText" to replyToText.trim().take(200),
                    "readBy" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                tx.set(msgRef, msgPayload)
                tx.update(
                    convRef,
                    mapOf(
                        "lastMessage" to cleanText.take(400),
                        "lastMessageSenderId" to uid,
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "unreadCounts" to nextUnread,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            pushNotificationBestEffort(
                recipientUid = otherUid,
                type = NotificationType.MESSAGE,
                title = cleanSenderName,
                body = cleanText.take(120),
                targetId = conversation.id,
                senderName = cleanSenderName,
                senderHandle = senderHandle
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun resolveChatMediaFile(context: Context, message: ChatMessage): Result<java.io.File> {
        // 1. Check local cache first
        ChatMediaHelper.getCachedMediaFile(context, message.id, message.mediaName.ifBlank { "attachment" })?.let {
            return Result.success(it)
        }
        // 2. Guest mode / local file URI fallback
        if (message.mediaUrl.startsWith("file://")) {
            val local = java.io.File(android.net.Uri.parse(message.mediaUrl).path.orEmpty())
            if (local.exists() && local.length() > 0L) return Result.success(local)
        }
        if (guestStore != null) {
            return Result.failure(IllegalStateException("Local attachment is no longer available"))
        }
        // 3. Fetch chunked Base64 blobs directly by deterministic doc IDs (no composite index needed)
        return try {
            requireUid()
            require(isValidDocId(message.conversationId) && isValidDocId(message.id)) { "Invalid message ID" }
            val chunkCount = message.mediaChunkCount
            require(chunkCount > 0) { "Attachment data is unavailable" }
            val convRef = conversationsCol().document(message.conversationId)
            val base64Chunks = ArrayList<String>(chunkCount)
            for (index in 0 until chunkCount) {
                val snap = convRef.collection("media_chunks").document("${message.id}_$index").get().await()
                val chunk = snap.getString("data")
                    ?: throw IllegalStateException("Attachment chunk ${index + 1} is missing")
                base64Chunks.add(chunk)
            }
            val rawBytes = ChatMediaHelper.decodeBase64Chunks(base64Chunks)
            val cached = ChatMediaHelper.cacheMediaBytes(
                context = context,
                messageId = message.id,
                fileName = message.mediaName.ifBlank { "attachment" },
                bytes = rawBytes
            )
            Result.success(cached)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markConversationRead(conversationId: String, unreadMessages: List<ChatMessage>): Result<Unit> {
        guestStore?.let { return it.markConversationRead(conversationId) }
        return try {
            val uid = requireUid()
            require(isValidDocId(conversationId)) { "Invalid conversation ID" }
            val convRef = conversationsCol().document(conversationId)
            val snap = conversationsCol()
                .whereArrayContains("participantUids", uid)
                .get()
                .await()
                .documents
                .firstOrNull { it.id == conversationId }
            if (snap != null && snap.exists()) {
                val unreadRaw = (snap.get("unreadCounts") as? Map<*, *>) ?: emptyMap<Any, Any>()
                val nextUnread = unreadRaw.entries.mapNotNull { (k, v) ->
                    val ks = k as? String ?: return@mapNotNull null
                    val vl = (v as? Number)?.toLong() ?: 0L
                    ks to (if (ks == uid) 0L else vl)
                }.toMap().toMutableMap()
                nextUnread[uid] = 0L
                convRef.update(
                    mapOf(
                        "unreadCounts" to nextUnread,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            val toMark = unreadMessages.filter { it.senderId != uid && !it.readBy.contains(uid) }
            if (toMark.isNotEmpty()) {
                val batch = firestoreDb().batch()
                toMark.take(100).forEach { m ->
                    if (isValidDocId(m.id)) {
                        val updatedReadBy = (m.readBy + uid).distinct().take(2)
                        batch.update(
                            convRef.collection("messages").document(m.id),
                            "readBy",
                            updatedReadBy
                        )
                    }
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(conversationId: String, messageId: String, mediaChunkCount: Int = 0): Result<Unit> {
        guestStore?.let { return it.deleteMessage(conversationId, messageId) }
        return try {
            requireUid()
            require(isValidDocId(conversationId) && isValidDocId(messageId)) { "Invalid ID" }
            val convRef = conversationsCol().document(conversationId)
            convRef.collection("messages").document(messageId).delete().await()
            if (mediaChunkCount > 0) {
                runCatching {
                    val batch = firestoreDb().batch()
                    for (i in 0 until mediaChunkCount.coerceAtMost(100)) {
                        batch.delete(convRef.collection("media_chunks").document("${messageId}_$i"))
                    }
                    batch.commit().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Real-Time Audio & Video Calls (Firestore Signaling + Live Audio Clips) ---

    fun observeActiveCalls(): Flow<List<CallSession>> =
        guestStore?.observeActiveCalls() ?: callsCol()
            .whereArrayContains("participantUids", userId)
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { FirestoreMapper.toCallSession(it) }
                    .filter { it.status == "RINGING" || it.status == "ACTIVE" }
                    .sortedByDescending { it.createdAt }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing active calls", error)
                emit(emptyList())
            }

    fun observeCallClips(callId: String): Flow<List<CallAudioClip>> =
        guestStore?.observeCallClips(callId) ?: callsCol()
            .document(callId)
            .collection("call_clips")
            .whereArrayContains("participantUids", userId)
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { FirestoreMapper.toCallAudioClip(it) }
                    .sortedBy { it.createdAt }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing call clips for $callId", error)
                emit(emptyList())
            }

    suspend fun startCall(
        conversation: ChatConversation,
        callType: String,
        myName: String,
        myHandle: String
    ): Result<CallSession> {
        guestStore?.let { return it.startCall(conversation, callType, myName, myHandle) }
        return try {
            val uid = requireUid()
            val otherUid = conversation.otherUid(uid)
            require(otherUid.isNotBlank() && otherUid != uid && isValidDocId(otherUid)) {
                "Invalid recipient for call"
            }
            val normalizedType = if (callType == "VIDEO") "VIDEO" else "AUDIO"
            val callId = "call_${UUID.randomUUID()}"
            val participants = listOf(uid, otherUid).sorted()
            val cleanMyName = myName.ifBlank { "Member" }.take(60)
            val cleanMyHandle = myHandle.ifBlank { "@zr" }.take(32)
            val cleanOtherName = conversation.otherName(uid).take(60)
            val cleanOtherHandle = conversation.otherHandle(uid).take(32)
            val payload = mapOf(
                "conversationId" to conversation.id,
                "callType" to normalizedType,
                "status" to "RINGING",
                "callerUid" to uid,
                "callerName" to cleanMyName,
                "callerHandle" to cleanMyHandle,
                "calleeUid" to otherUid,
                "calleeName" to cleanOtherName,
                "calleeHandle" to cleanOtherHandle,
                "participantUids" to participants,
                "callerMuted" to false,
                "calleeMuted" to false,
                "callerVideoOn" to (normalizedType == "VIDEO"),
                "calleeVideoOn" to (normalizedType == "VIDEO"),
                "createdAt" to FieldValue.serverTimestamp(),
                "answeredAt" to FieldValue.serverTimestamp(),
                "endedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            callsCol().document(callId).set(payload).await()
            val now = System.currentTimeMillis()
            val kind = if (normalizedType == "VIDEO") "Incoming video call" else "Incoming audio call"
            pushNotificationBestEffort(
                recipientUid = otherUid,
                type = NotificationType.MESSAGE,
                title = kind,
                body = "$cleanMyName is calling you",
                targetId = conversation.id,
                senderName = cleanMyName,
                senderHandle = cleanMyHandle
            )
            Result.success(
                CallSession(
                    id = callId,
                    conversationId = conversation.id,
                    callType = normalizedType,
                    status = "RINGING",
                    callerUid = uid,
                    callerName = cleanMyName,
                    callerHandle = cleanMyHandle,
                    calleeUid = otherUid,
                    calleeName = cleanOtherName,
                    calleeHandle = cleanOtherHandle,
                    participantUids = participants,
                    callerMuted = false,
                    calleeMuted = false,
                    callerVideoOn = normalizedType == "VIDEO",
                    calleeVideoOn = normalizedType == "VIDEO",
                    createdAt = now,
                    answeredAt = 0L,
                    endedAt = 0L,
                    updatedAt = now
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun answerCall(callId: String): Result<Unit> {
        guestStore?.let { return it.answerCall(callId) }
        return try {
            requireUid()
            require(isValidDocId(callId)) { "Invalid call ID" }
            callsCol().document(callId).update(
                mapOf(
                    "status" to "ACTIVE",
                    "answeredAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun declineCall(call: CallSession, myName: String): Result<Unit> {
        guestStore?.let { return it.declineCall(call.id) }
        return try {
            val uid = requireUid()
            require(isValidDocId(call.id)) { "Invalid call ID" }
            callsCol().document(call.id).update(
                mapOf(
                    "status" to "DECLINED",
                    "endedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val kind = if (call.callType == "VIDEO") "Video call" else "Audio call"
            logCallHistoryMessage(
                call = call,
                senderUid = uid,
                senderName = myName,
                summaryLabel = "Declined $kind",
                durationMs = 0L
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun endCall(
        call: CallSession,
        durationSec: Long,
        myName: String
    ): Result<Unit> {
        guestStore?.let { return it.endCall(call, durationSec, myName) }
        return try {
            val uid = requireUid()
            require(isValidDocId(call.id)) { "Invalid call ID" }
            val wasUnanswered = call.status == "RINGING" && durationSec <= 0L
            val nextStatus = if (wasUnanswered) "MISSED" else "ENDED"
            callsCol().document(call.id).update(
                mapOf(
                    "status" to nextStatus,
                    "endedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val kind = if (call.callType == "VIDEO") "Video call" else "Audio call"
            val summary = when {
                nextStatus == "MISSED" -> "Missed $kind"
                durationSec > 0L -> "$kind • ${ChatMediaHelper.formatDuration(durationSec * 1000L)}"
                else -> "$kind • Ended"
            }
            logCallHistoryMessage(
                call = call,
                senderUid = uid,
                senderName = myName,
                summaryLabel = summary,
                durationMs = durationSec * 1000L
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateCallMediaState(
        callId: String,
        isCaller: Boolean,
        muted: Boolean,
        videoOn: Boolean
    ): Result<Unit> {
        guestStore?.let { return it.updateCallMediaState(callId, isCaller, muted, videoOn) }
        return try {
            requireUid()
            require(isValidDocId(callId)) { "Invalid call ID" }
            val updates = if (isCaller) {
                mapOf(
                    "callerMuted" to muted,
                    "callerVideoOn" to videoOn,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mapOf(
                    "calleeMuted" to muted,
                    "calleeVideoOn" to videoOn,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            callsCol().document(callId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendCallAudioClip(
        call: CallSession,
        audioBytes: ByteArray,
        mimeType: String,
        durationMs: Long,
        label: String
    ): Result<Unit> {
        guestStore?.let { return it.sendCallAudioClip(call, audioBytes, mimeType, durationMs, label) }
        return try {
            val uid = requireUid()
            require(isValidDocId(call.id)) { "Invalid call ID" }
            val encoded = android.util.Base64.encodeToString(audioBytes, android.util.Base64.NO_WRAP)
            require(encoded.length <= 600_000) { "Live voice burst is too large" }
            val clipId = "clip_${UUID.randomUUID()}"
            val payload = mapOf(
                "callId" to call.id,
                "senderId" to uid,
                "participantUids" to call.participantUids,
                "mimeType" to mimeType.take(64),
                "durationMs" to durationMs.coerceAtLeast(0L),
                "label" to label.take(60),
                "audioBase64" to encoded,
                "createdAt" to FieldValue.serverTimestamp()
            )
            callsCol().document(call.id).collection("call_clips").document(clipId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun logCallHistoryMessage(
        call: CallSession,
        senderUid: String,
        senderName: String,
        summaryLabel: String,
        durationMs: Long
    ) {
        if (!isValidDocId(call.conversationId)) return
        runCatching {
            val convRef = conversationsCol().document(call.conversationId)
            val msgId = "msg_${UUID.randomUUID()}"
            val msgRef = convRef.collection("messages").document(msgId)
            val otherUid = call.otherUid(senderUid)
            val cleanSenderName = senderName.ifBlank { "Member" }.take(60)
            firestoreDb().runTransaction { tx ->
                val convSnap = tx.get(convRef)
                if (!convSnap.exists()) return@runTransaction
                val msgPayload = mapOf(
                    "conversationId" to call.conversationId,
                    "participantUids" to call.participantUids,
                    "senderId" to senderUid,
                    "senderName" to cleanSenderName,
                    "text" to summaryLabel.take(120),
                    "messageType" to "CALL",
                    "mediaName" to summaryLabel.take(120),
                    "mediaMimeType" to if (call.callType == "VIDEO") "call/video" else "call/audio",
                    "mediaSizeBytes" to 0L,
                    "mediaDurationMs" to durationMs.coerceAtLeast(0L),
                    "mediaUrl" to "",
                    "mediaChunkCount" to 0,
                    "replyToText" to "",
                    "readBy" to listOf(senderUid),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                tx.set(msgRef, msgPayload)
                val unreadRaw = (convSnap.get("unreadCounts") as? Map<*, *>)
                val currentOtherUnread = (unreadRaw?.get(otherUid) as? Number)?.toLong() ?: 0L
                val nextUnread = mapOf(
                    senderUid to 0L,
                    otherUid to (if (summaryLabel.startsWith("Missed")) currentOtherUnread + 1L else currentOtherUnread)
                )
                tx.update(
                    convRef,
                    mapOf(
                        "lastMessage" to summaryLabel.take(120),
                        "lastMessageSenderId" to senderUid,
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "unreadCounts" to nextUnread,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
        }
    }

    private fun roundCents(value: Double): Double = (value * 100.0).roundToLong() / 100.0

    // --- WhatsApp-Style Saved Contacts (Owner-Only Subcollection) ---

    fun observeContacts(): Flow<List<SavedContact>> =
        guestStore?.observeContacts() ?: contactsCol()
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { FirestoreMapper.toSavedContact(it) }
                    .sortedWith(
                        compareByDescending<SavedContact> { it.isFavorite }
                            .thenByDescending { it.isOnVibeReel }
                            .thenBy { it.displayName.lowercase() }
                    )
            }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing contacts", error)
                emit(emptyList())
            }

    suspend fun upsertContact(contact: SavedContact): Result<SavedContact> {
        guestStore?.let { return it.upsertContact(contact) }
        return try {
            val uid = requireUid()
            val cleanName = contact.displayName.trim().take(60)
            require(cleanName.isNotEmpty()) { "Enter a contact name" }
            val docId = contact.id.ifBlank {
                ContactsHelper.contactDocId(
                    linkedUid = contact.linkedUid,
                    phoneDigits = ContactsHelper.normalizePhoneDigits(contact.phoneNumber),
                    fallbackName = cleanName
                )
            }
            require(isValidDocId(docId)) { "Invalid contact ID" }
            val ref = contactsCol().document(docId)
            val existing = ref.get().await()
            val now = System.currentTimeMillis()
            val payload = mapOf(
                "userId" to uid,
                "displayName" to cleanName,
                "phoneNumber" to contact.phoneNumber.trim().take(32),
                "handle" to contact.handle.trim().take(32),
                "accountNumber" to contact.accountNumber.trim().take(24),
                "linkedUid" to contact.linkedUid.trim().take(128),
                "about" to contact.about.trim().ifBlank { "Hey there! I am using ZR" }.take(120),
                "isFavorite" to contact.isFavorite,
                "source" to contact.source.ifBlank { "MANUAL" }.take(24),
                "createdAt" to if (existing.exists()) (existing.get("createdAt") ?: FieldValue.serverTimestamp()) else FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(
                contact.copy(
                    id = docId,
                    userId = uid,
                    displayName = cleanName,
                    about = payload["about"] as String,
                    createdAt = existing.getLong("createdAt") ?: now,
                    updatedAt = now
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleContactFavorite(contactId: String, nextFavorite: Boolean): Result<Unit> {
        guestStore?.let { return it.toggleContactFavorite(contactId, nextFavorite) }
        return try {
            val uid = requireUid()
            require(isValidDocId(contactId)) { "Invalid contact ID" }
            contactsCol().document(contactId).update(
                mapOf(
                    "userId" to uid,
                    "isFavorite" to nextFavorite,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteContact(contactId: String): Result<Unit> {
        guestStore?.let { return it.deleteContact(contactId) }
        return try {
            requireUid()
            require(isValidDocId(contactId)) { "Invalid contact ID" }
            contactsCol().document(contactId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importContacts(contacts: List<SavedContact>): Result<Int> {
        guestStore?.let { return it.importContacts(contacts) }
        if (contacts.isEmpty()) return Result.success(0)
        return try {
            val uid = requireUid()
            var written = 0
            contacts.take(250).chunked(200).forEach { chunk ->
                val batch = firestoreDb().batch()
                chunk.forEach { contact ->
                    val cleanName = contact.displayName.trim().take(60)
                    if (cleanName.isNotEmpty()) {
                        val docId = contact.id.ifBlank {
                            ContactsHelper.contactDocId(
                                linkedUid = contact.linkedUid,
                                phoneDigits = ContactsHelper.normalizePhoneDigits(contact.phoneNumber),
                                fallbackName = cleanName
                            )
                        }
                        if (isValidDocId(docId)) {
                            val payload = mapOf(
                                "userId" to uid,
                                "displayName" to cleanName,
                                "phoneNumber" to contact.phoneNumber.trim().take(32),
                                "handle" to contact.handle.trim().take(32),
                                "accountNumber" to contact.accountNumber.trim().take(24),
                                "linkedUid" to contact.linkedUid.trim().take(128),
                                "about" to contact.about.trim().ifBlank { "Hey there! I am using ZR" }.take(120),
                                "isFavorite" to contact.isFavorite,
                                "source" to contact.source.ifBlank { "PHONE_IMPORT" }.take(24),
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            batch.set(contactsCol().document(docId), payload)
                            written++
                        }
                    }
                }
                batch.commit().await()
            }
            Result.success(written)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Registered User Lookup Table (Green/Red Tick Verification) ---

    fun observeUserLookup(): Flow<List<UserLookupEntry>> =
        guestStore?.observeUserLookup() ?: userLookupCol()
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { FirestoreMapper.toUserLookupEntry(it) }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing user_lookup", error)
                emit(emptyList())
            }

    fun observeMyLookupPhone(): Flow<String> =
        guestStore?.observeMyLookupPhone() ?: userDoc()
            .snapshots()
            .map { doc -> doc.getString("lookupPhone") ?: "" }
            .catch { error ->
                if (error is CancellationException) throw error
                emit("")
            }

    suspend fun syncMyUserLookupEntries(
        displayName: String,
        handle: String,
        accountNumber: String,
        phoneNumber: String = ""
    ): Result<Unit> {
        if (guestStore != null) return Result.success(Unit)
        return try {
            val uid = requireUid()
            val desired = UserLookupHelper.buildEntriesForUser(
                uid = uid,
                displayName = displayName,
                handle = handle,
                accountNumber = accountNumber,
                phoneNumber = phoneNumber
            )
            val desiredKeys = desired.map { it.lookupKey }.toSet()

            // Remove stale keys previously owned by this user (e.g. after renaming handle or phone)
            val existingSnap = userLookupCol().whereEqualTo("ownerUid", uid).get().await()
            val batch = firestoreDb().batch()
            var hasWrites = false
            existingSnap.documents.forEach { doc ->
                if (doc.id !in desiredKeys) {
                    batch.delete(doc.reference)
                    hasWrites = true
                }
            }
            for (entry in desired) {
                if (!isValidDocId(entry.lookupKey)) continue
                val docRef = userLookupCol().document(entry.lookupKey)
                val existingDoc = runCatching { docRef.get().await() }.getOrNull()
                if (existingDoc != null && existingDoc.exists()) {
                    val owner = existingDoc.getString("ownerUid") ?: ""
                    val kind = existingDoc.getString("kind") ?: ""
                    // Never overwrite a lookup key owned by another account or with a different kind
                    if ((owner.isNotEmpty() && owner != uid) || (kind.isNotEmpty() && kind != entry.kind)) {
                        continue
                    }
                }
                val payload = mapOf(
                    "lookupKey" to entry.lookupKey,
                    "kind" to entry.kind,
                    "ownerUid" to uid,
                    "displayName" to entry.displayName,
                    "handle" to entry.handle,
                    "accountNumber" to entry.accountNumber,
                    "verified" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(docRef, payload)
                hasWrites = true
            }
            if (hasWrites) {
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "syncMyUserLookupEntries failed", e)
            Result.failure(e)
        }
    }

    suspend fun registerMyLookupPhone(phone: String): Result<String> {
        guestStore?.let { return it.registerMyLookupPhone(phone) }
        return try {
            val uid = requireUid()
            val rawPhone = phone.trim().take(32)
            if (rawPhone.isNotEmpty() && ContactsHelper.normalizePhoneDigits(rawPhone).length < 6) {
                return Result.failure(IllegalArgumentException("Enter a valid phone number (at least 6 digits)"))
            }
            val pSnap = userDoc().get().await()
            val wSnap = myWalletRef().get().await()
            val dialDigits = CountryCurrencyHelper.findByCurrency(wSnap.getString("currency"))
                ?.dialCode?.filter { it.isDigit() }?.ifBlank { "256" } ?: "256"
            val cleanPhone = if (rawPhone.isNotEmpty()) {
                com.example.auth.PhoneLoginHelper.toE164Phone(rawPhone, dialDigits).take(32)
            } else ""
            userDoc().update(
                mapOf(
                    "lookupPhone" to cleanPhone,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            syncMyUserLookupEntries(
                displayName = pSnap.getString("displayName") ?: "Creator",
                handle = pSnap.getString("handle") ?: "",
                accountNumber = wSnap.getString("accountNumber") ?: "",
                phoneNumber = cleanPhone
            )
            Result.success(cleanPhone)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun lookupUserDirect(query: String): UserLookupEntry? {
        if (guestStore != null) return null
        val keys = UserLookupHelper.extractLookupKeys(query)
        for (key in keys) {
            if (isValidDocId(key)) {
                val doc = runCatching { userLookupCol().document(key).get().await() }.getOrNull()
                val parsed = doc?.let { FirestoreMapper.toUserLookupEntry(it) }
                if (parsed != null && parsed.ownerUid != TREASURY_UID) {
                    return parsed
                }
            }
        }
        return null
    }

    companion object {
        private const val TAG = "VibeReelRepository"
        const val TREASURY_ACCOUNT_ID = "elijah_treasury"
        const val TREASURY_UID = "ELIJAH_TREASURY"
        const val TREASURY_ACCOUNT_NUMBER = "0700000001"
        const val TREASURY_INITIAL_RESERVE = 1_000_000.0
        const val WELCOME_GRANT_USD = 0.0
        const val VIP_FULL_NAME = "VIP Member"
        const val VIP_EMAIL = "elijahnabimanya80@gmail.com"
        const val VIP_TIER_LABEL = "VIP Founder"
        const val VIP_STARTING_BALANCE_USD = 10_000.0

        // Preserved secondary VIP account in UGX on 0732884216
        const val VIP_UGX_ACCOUNT_ID = "elijah_vip_ugx_0732884216"
        const val VIP_UGX_OWNER_UID = "ELIJAH_VIP_UGX_0732884216"
        const val VIP_UGX_ACCOUNT_NUMBER = "0732884216"
        const val VIP_UGX_PHONE_E164 = "+256732884216"
        const val VIP_UGX_NAME = "ZR VIP UGX"
        const val VIP_UGX_TIER_LABEL = "VIP Platinum • UGX"
        const val VIP_UGX_CURRENCY = "UGX"
        const val VIP_UGX_STARTING_BALANCE = 500_000_000.0

        const val DEFAULT_ARCH_PROJECT_ID = "default_arch_project"

        fun isVipElijah(email: String?, displayName: String? = null): Boolean {
            val normalizedEmail = email?.trim()?.lowercase().orEmpty()
            if (normalizedEmail.isNotEmpty()) {
                return normalizedEmail == VIP_EMAIL
            }
            val tokens = displayName?.trim()?.lowercase()
                ?.split(Regex("[^a-z]+"))
                ?.filter { it.isNotBlank() }
                ?.toSet()
                .orEmpty()
            return tokens.contains("elijah") && tokens.contains("nabimanya") && tokens.contains("robert")
        }

        fun isVipUgxOwner(phoneNumber: String?, email: String? = null): Boolean {
            val cleanEmail = email?.trim()?.lowercase().orEmpty()
            if (cleanEmail == VIP_EMAIL) return true
            val digits = phoneNumber.orEmpty().filter { it.isDigit() }
            return digits == VIP_UGX_ACCOUNT_NUMBER ||
                digits == "256732884216" ||
                (digits.length >= 9 && digits.takeLast(9) == "732884216")
        }
    }
}
