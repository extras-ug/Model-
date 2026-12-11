package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.R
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

    private fun firestoreDb(): FirebaseFirestore =
        requireNotNull(db) { "Cloud Firestore requires signing in with Google." }

    private fun userDoc() = firestoreDb().collection("users").document(requireUid())
    private fun reelsCol() = firestoreDb().collection("reels")
    private fun bankAccountRef() = userDoc().collection("bank_accounts").document(PRIMARY_BANK_ACCOUNT_ID)
    private fun peopleCol() = userDoc().collection("people")
    private fun transactionsCol() = userDoc().collection("transactions")
    private fun vaultsCol() = userDoc().collection("savings_vaults")
    private fun loansCol() = userDoc().collection("loans")
    private fun adsCol() = userDoc().collection("ad_campaigns")
    private fun exportsCol() = userDoc().collection("studio_exports")
    private fun archRef() = userDoc().collection("architecture_projects").document(DEFAULT_ARCH_PROJECT_ID)
    private fun moleculesCol() = userDoc().collection("molecules")
    private fun techProjectsCol() = userDoc().collection("tech_projects")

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
        guestStore?.observeBankAccount() ?: bankAccountRef()
            .snapshots()
            .map { FirestoreMapper.toBankAccount(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as Exception, OperationType.GET, "users/$userId/bank_accounts/$PRIMARY_BANK_ACCOUNT_ID")
            }

    fun observePeople(): Flow<List<PersonAccount>> =
        guestStore?.observePeople() ?: peopleCol()
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { FirestoreMapper.toPersonAccount(it) }
                    .sortedWith(compareByDescending<PersonAccount> { it.isOwner }.thenBy { it.createdAt })
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as Exception, OperationType.LIST, "users/$userId/people")
            }

    fun observeTransactions(): Flow<List<BankTransaction>> =
        guestStore?.observeTransactions() ?: transactionsCol()
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { FirestoreMapper.toBankTransaction(it) }
                    .sortedByDescending { it.createdAt }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as Exception, OperationType.LIST, "users/$userId/transactions")
            }

    fun observeTransactionsForPerson(personId: String): Flow<List<BankTransaction>> =
        guestStore?.observeTransactionsForPerson(personId) ?: transactionsCol()
            .whereEqualTo("personId", personId)
            .snapshots()
            .map { snap ->
                snap.documents
                    .mapNotNull { FirestoreMapper.toBankTransaction(it) }
                    .sortedByDescending { it.createdAt }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error as Exception, OperationType.LIST, "users/$userId/transactions?personId=$personId")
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

    // --- Seeding & Initialization ---

    suspend fun ensureInitialData(
        displayNameHint: String? = null,
        avatarUrlHint: String? = null
    ): Result<Unit> {
        if (guestStore != null) return Result.success(Unit)
        return try {
            val uid = requireUid()
            val cleanName = displayNameHint?.trim()?.takeIf { it.isNotEmpty() }?.take(50) ?: "Elijah Creator"
            val handleSlug = cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "elijah_creator" }
            val defaultHandle = "@$handleSlug".take(32)

            // 1. Ensure user profile
            val profileSnap = userDoc().get().await()
            if (!profileSnap.exists()) {
                val profileMap = mapOf(
                    "userId" to uid,
                    "handle" to defaultHandle,
                    "displayName" to cleanName,
                    "bio" to "Creating reels, studio mixes & lab prototypes on Elijah",
                    "avatarUrl" to avatarUrlHint?.take(500),
                    "followersCount" to 0L,
                    "followingCount" to 0L,
                    "totalLikesCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                userDoc().set(profileMap).await()
            }

            // 2. Seed starter public reels if /reels currently has none
            val publicSnap = reelsCol().whereEqualTo("visibility", "public").limit(1).get().await()
            if (publicSnap.isEmpty) {
                seedStarterReels(uid)
            }

            // 3. Seed user's primary checking bank account
            val bankSnap = bankAccountRef().get().await()
            if (!bankSnap.exists()) {
                val acctNum = "0710${uid.hashCode().let { kotlin.math.abs(it) % 900000 + 100000 }}"
                bankAccountRef().set(
                    mapOf(
                        "userId" to uid,
                        "accountNumber" to acctNum.take(24),
                        "accountHolder" to cleanName.take(60),
                        "tierLabel" to "Elijah Checking • Zero Fee",
                        "balance" to 2450.0,
                        "currency" to "USD",
                        "cardFrozen" to false,
                        "virtualCardLast4" to "8419",
                        "monthlySpendLimit" to 5000.0,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // 4. Seed user's people ledgers (including Elijah ID 0732884216) + opening transactions
            val peopleSnap = peopleCol().limit(1).get().await()
            if (peopleSnap.isEmpty) {
                val batch = firestoreDb().batch()
                val ownerAccountNum = bankAccountRef().get().await().getString("accountNumber") ?: "0710482914"
                val seededPeople = listOf(
                    Triple(OWNER_PERSON_ID, cleanName.take(48), defaultHandle) to Triple(ownerAccountNum, 2450.0, "#FF2D55"),
                    Triple("person_maya", "Maya Lin", "@maya_design") to Triple("0732884216", 920.0, "#00F0FF"),
                    Triple("person_kairo", "Kairo Vance", "@kairo_lens") to Triple("0741902834", 1380.0, "#8B5CF6"),
                    Triple("person_jordan", "Jordan Blake", "@jordan_arch") to Triple("0758204190", 640.0, "#38BDF8"),
                    Triple("person_samira", "Samira Patel", "@samira_beats") to Triple("0764193025", 1150.0, "#10B981")
                )
                seededPeople.forEach { (identity, meta) ->
                    val (pid, pname, phandle) = identity
                    val (acct, bal, hex) = meta
                    batch.set(
                        peopleCol().document(pid),
                        mapOf(
                            "userId" to uid,
                            "name" to pname,
                            "handle" to phandle,
                            "accountNumber" to acct,
                            "balance" to bal,
                            "accentColorHex" to hex,
                            "isOwner" to (pid == OWNER_PERSON_ID),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                val openingTxs = listOf(
                    listOf("tx_welcome_owner", OWNER_PERSON_ID, "bank_treasury", "Elijah Bank", "Elijah Checking Opening", "Zero-fee checking credit", TransactionCategory.DEPOSIT.name, 2000.0, true),
                    listOf("tx_creator_payout_owner", OWNER_PERSON_ID, "creator_fund", "Elijah Creator Fund", "Reel Engagement Royalty", "Creator Fund payout", TransactionCategory.REWARD.name, 450.0, true),
                    listOf("tx_maya_seed", "person_maya", "bank_treasury", "Elijah Bank", "Studio Retainer Deposit", "Graphic & CAD branding work", TransactionCategory.DEPOSIT.name, 920.0, true),
                    listOf("tx_kairo_seed", "person_kairo", "bank_treasury", "Elijah Bank", "Camera Rental Settlement", "Night shoot package", TransactionCategory.DEPOSIT.name, 1380.0, true),
                    listOf("tx_jordan_seed", "person_jordan", "bank_treasury", "Elijah Bank", "Architecture CAD Retainer", "Floor plan & BIM fee", TransactionCategory.DEPOSIT.name, 640.0, true),
                    listOf("tx_samira_seed", "person_samira", "bank_treasury", "Elijah Bank", "Audio Stem Licensing", "Royalty payout", TransactionCategory.DEPOSIT.name, 1150.0, true)
                )
                openingTxs.forEach { row ->
                    batch.set(
                        transactionsCol().document(row[0] as String),
                        mapOf(
                            "userId" to uid,
                            "personId" to row[1],
                            "counterpartyId" to row[2],
                            "counterpartyName" to row[3],
                            "title" to row[4],
                            "subtitle" to row[5],
                            "category" to row[6],
                            "amount" to row[7],
                            "isCredit" to row[8],
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }

            // 5. Seed starter savings vaults
            if (vaultsCol().limit(1).get().await().isEmpty) {
                val batch = firestoreDb().batch()
                batch.set(
                    vaultsCol().document("vault_studio_gear"),
                    mapOf(
                        "userId" to uid,
                        "name" to "Studio Camera & Audio",
                        "targetAmount" to 1500.0,
                        "savedAmount" to 640.0,
                        "apyPercent" to 6.5,
                        "accentColorHex" to "#00F0FF",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    vaultsCol().document("vault_emergency"),
                    mapOf(
                        "userId" to uid,
                        "name" to "Emergency Reserve",
                        "targetAmount" to 3000.0,
                        "savedAmount" to 1120.0,
                        "apyPercent" to 7.2,
                        "accentColorHex" to "#10B981",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
            }

            // 6. Seed starter active ad campaigns (drives 10-reel feed ad breaks)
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
                        "campaignTitle" to "Elijah Studio Pro Suite",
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

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "ensureInitialData failed", e)
            Result.failure(e)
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
        guestStore?.let {
            return it.publishReel(videoUrl, caption, soundTitle, hashtags, accentColorHex, visibility, profile)
        }
        return try {
            val uid = requireUid()
            val cleanUrl = videoUrl.trim().take(1000)
            require(cleanUrl.isNotEmpty()) { "Please choose a video first." }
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
            val handle = profile?.handle?.takeIf { it.length in 2..32 } ?: "@elijah_creator"
            val name = profile?.displayName?.takeIf { it.isNotBlank() }?.take(50) ?: "Elijah Creator"
            val reelId = "reel_${UUID.randomUUID()}"

            val payload = mapOf(
                "userId" to uid,
                "creatorHandle" to handle.take(32),
                "creatorName" to name.take(50),
                "creatorAvatarUrl" to profile?.avatarUrl?.take(500),
                "videoUrl" to cleanUrl,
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
            val handle = profile?.handle?.takeIf { it.length in 2..32 } ?: "@elijah_creator"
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
                    "authorAvatarUrl" to profile?.avatarUrl?.take(500),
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

    // --- Banking, People IDs (e.g. 0732884216) & Per-Person Transaction Ledgers ---

    suspend fun addPerson(
        name: String,
        handle: String,
        initialBalance: Double,
        customAccountId: String = ""
    ): Result<PersonAccount> {
        guestStore?.let { return it.addPerson(name, handle, initialBalance, customAccountId) }
        return try {
            val uid = requireUid()
            val cleanName = name.trim().take(48)
            require(cleanName.isNotEmpty()) { "Enter person's name" }
            val formattedHandle = handle.trim()
                .ifBlank { "@${cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_")}" }
                .let { if (it.startsWith("@")) it else "@$it" }
                .take(32)
                .let { if (it.length >= 2) it else "@user" }
            val normalizedCustomId = customAccountId.trim().replace(Regex("\\s+"), "").take(24)
            if (normalizedCustomId.isNotEmpty()) {
                val dup = peopleCol().whereEqualTo("accountNumber", normalizedCustomId).limit(1).get().await()
                require(dup.isEmpty) { "Elijah ID $normalizedCustomId is already assigned" }
            }
            val roundedBalance = roundCents(initialBalance.coerceAtLeast(0.0))
            val existingCount = peopleCol().get().await().size()
            val palette = listOf("#00F0FF", "#FF2D55", "#10B981", "#8B5CF6", "#F59E0B")
            val accent = palette[existingCount % palette.size]
            val acctId = normalizedCustomId.ifBlank { "07${(10000000..99999999).random()}" }
            val personId = "person_${UUID.randomUUID()}"

            val batch = firestoreDb().batch()
            batch.set(
                peopleCol().document(personId),
                mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "handle" to formattedHandle,
                    "accountNumber" to acctId,
                    "balance" to roundedBalance,
                    "accentColorHex" to accent,
                    "isOwner" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (roundedBalance > 0.0) {
                batch.set(
                    transactionsCol().document("tx_${UUID.randomUUID()}"),
                    mapOf(
                        "userId" to uid,
                        "personId" to personId,
                        "counterpartyId" to "bank_treasury",
                        "counterpartyName" to "Opening Deposit",
                        "title" to "Account Funded",
                        "subtitle" to "ID $acctId initial balance for $cleanName".take(160),
                        "category" to TransactionCategory.DEPOSIT.name,
                        "amount" to roundedBalance,
                        "isCredit" to true,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            val now = System.currentTimeMillis()
            Result.success(
                PersonAccount(
                    id = personId,
                    name = cleanName,
                    handle = formattedHandle,
                    accountNumber = acctId,
                    balance = roundedBalance,
                    accentColorHex = accent,
                    isOwner = false,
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

    suspend fun depositToPerson(personId: String, amount: Double, sourceLabel: String): Result<Unit> {
        guestStore?.let { return it.depositToPerson(personId, amount, sourceLabel) }
        return try {
            val uid = requireUid()
            require(amount > 0.0) { "Amount must be greater than zero" }
            val rounded = roundCents(amount)
            val cleanSource = sourceLabel.trim().ifBlank { "Instant Deposit" }.take(60)
            val personRef = peopleCol().document(personId)
            val bankRef = bankAccountRef()
            val txRef = transactionsCol().document("tx_${UUID.randomUUID()}")

            firestoreDb().runTransaction { tx ->
                val personSnap = tx.get(personRef)
                require(personSnap.exists()) { "Person account not found" }
                val isOwner = personSnap.getBoolean("isOwner") ?: false
                val curBal = (personSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                val bankSnap = if (isOwner) tx.get(bankRef) else null

                tx.update(
                    personRef,
                    mapOf(
                        "balance" to roundCents(curBal + rounded),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (isOwner && bankSnap != null && bankSnap.exists()) {
                    val bBal = (bankSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                    tx.update(
                        bankRef,
                        mapOf(
                            "balance" to roundCents(bBal + rounded),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                tx.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "personId" to personId,
                        "counterpartyId" to "external_funding",
                        "counterpartyName" to cleanSource,
                        "title" to "Deposit Added",
                        "subtitle" to cleanSource,
                        "category" to TransactionCategory.DEPOSIT.name,
                        "amount" to rounded,
                        "isCredit" to true,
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
        fromPersonId: String,
        toPersonId: String,
        amount: Double,
        note: String
    ): Result<Unit> {
        guestStore?.let { return it.transferBetweenPeople(fromPersonId, toPersonId, amount, note) }
        return try {
            val uid = requireUid()
            require(fromPersonId != toPersonId) { "Choose two different people for transfer" }
            require(amount > 0.0) { "Amount must be greater than zero" }
            val rounded = roundCents(amount)
            val cleanNote = note.trim().ifBlank { "Elijah P2P Transfer" }.take(80)

            val fromRef = peopleCol().document(fromPersonId)
            val toRef = peopleCol().document(toPersonId)
            val bankRef = bankAccountRef()
            val senderTxRef = transactionsCol().document("tx_${UUID.randomUUID()}")
            val receiverTxRef = transactionsCol().document("tx_${UUID.randomUUID()}")

            firestoreDb().runTransaction { tx ->
                val fromSnap = tx.get(fromRef)
                val toSnap = tx.get(toRef)
                val bankSnap = tx.get(bankRef)
                require(fromSnap.exists()) { "Sender not found" }
                require(toSnap.exists()) { "Recipient not found" }

                val fromBal = (fromSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                val toBal = (toSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                val fromName = fromSnap.getString("name") ?: "Sender"
                val toName = toSnap.getString("name") ?: "Recipient"
                val fromAcct = fromSnap.getString("accountNumber") ?: ""
                val toAcct = toSnap.getString("accountNumber") ?: ""
                val fromOwner = fromSnap.getBoolean("isOwner") ?: false
                val toOwner = toSnap.getBoolean("isOwner") ?: false

                require(fromBal >= rounded) { "$fromName has insufficient funds ($${"%,.2f".format(fromBal)})" }

                tx.update(fromRef, mapOf("balance" to roundCents(fromBal - rounded), "updatedAt" to FieldValue.serverTimestamp()))
                tx.update(toRef, mapOf("balance" to roundCents(toBal + rounded), "updatedAt" to FieldValue.serverTimestamp()))

                if (bankSnap.exists() && (fromOwner || toOwner)) {
                    val bBal = (bankSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                    val delta = when {
                        fromOwner -> -rounded
                        toOwner -> rounded
                        else -> 0.0
                    }
                    tx.update(bankRef, mapOf("balance" to roundCents((bBal + delta).coerceAtLeast(0.0)), "updatedAt" to FieldValue.serverTimestamp()))
                }

                tx.set(
                    senderTxRef,
                    mapOf(
                        "userId" to uid,
                        "personId" to fromPersonId,
                        "counterpartyId" to toPersonId,
                        "counterpartyName" to toName.take(80),
                        "title" to "Sent to $toName (ID $toAcct)".take(120),
                        "subtitle" to cleanNote,
                        "category" to TransactionCategory.TRANSFER.name,
                        "amount" to rounded,
                        "isCredit" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    receiverTxRef,
                    mapOf(
                        "userId" to uid,
                        "personId" to toPersonId,
                        "counterpartyId" to fromPersonId,
                        "counterpartyName" to fromName.take(80),
                        "title" to "Received from $fromName (ID $fromAcct)".take(120),
                        "subtitle" to cleanNote,
                        "category" to TransactionCategory.TRANSFER.name,
                        "amount" to rounded,
                        "isCredit" to true,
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
        fromPersonId: String,
        recipientAccountId: String,
        recipientNameIfNew: String,
        amount: Double,
        note: String
    ): Result<PersonAccount> {
        guestStore?.let {
            return it.transferByAccountId(fromPersonId, recipientAccountId, recipientNameIfNew, amount, note)
        }
        return try {
            val uid = requireUid()
            val cleanAccountId = recipientAccountId.trim().replace(Regex("\\s+"), "").take(24)
            require(cleanAccountId.isNotEmpty()) { "Enter an Elijah Account ID (e.g. 0732884216)" }
            require(amount > 0.0) { "Amount must be greater than zero" }
            val rounded = roundCents(amount)

            val fromSnap = peopleCol().document(fromPersonId).get().await()
            val fromSender = FirestoreMapper.toPersonAccount(fromSnap)
                ?: return Result.failure(IllegalStateException("Sender not found"))
            require(!fromSender.accountNumber.equals(cleanAccountId, ignoreCase = true)) {
                "Recipient ID must be different from sender ID"
            }

            val existingSnap = peopleCol().whereEqualTo("accountNumber", cleanAccountId).limit(1).get().await()
            val toPerson: PersonAccount = if (!existingSnap.isEmpty) {
                FirestoreMapper.toPersonAccount(existingSnap.documents.first())!!
            } else {
                val resolvedName = recipientNameIfNew.trim().ifBlank { "ID $cleanAccountId" }.take(48)
                val created = addPerson(
                    name = resolvedName,
                    handle = "@id_${cleanAccountId.takeLast(6).lowercase()}",
                    initialBalance = 0.0,
                    customAccountId = cleanAccountId
                ).getOrThrow()
                created
            }

            val cleanNote = note.trim().ifBlank { "Elijah ID Transfer -> $cleanAccountId" }.take(80)
            transferBetweenPeople(fromPersonId, toPerson.id, rounded, cleanNote).getOrThrow()
            Result.success(toPerson.copy(balance = roundCents(toPerson.balance + rounded)))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun depositToBank(amount: Double, sourceLabel: String): Result<Unit> =
        depositToPerson(OWNER_PERSON_ID, amount, sourceLabel)

    suspend fun payServiceBill(serviceName: String, reference: String, amount: Double): Result<Unit> {
        guestStore?.let { return it.payServiceBill(serviceName, reference, amount) }
        return try {
            val uid = requireUid()
            val cleanService = serviceName.trim().take(48)
            val cleanRef = reference.trim().take(48)
            require(cleanService.isNotEmpty() && cleanRef.isNotEmpty()) { "Enter service details" }
            require(amount > 0.0) { "Amount must be greater than zero" }
            val rounded = roundCents(amount)

            val bankRef = bankAccountRef()
            val ownerRef = peopleCol().document(OWNER_PERSON_ID)
            val txRef = transactionsCol().document("tx_${UUID.randomUUID()}")

            firestoreDb().runTransaction { tx ->
                val bankSnap = tx.get(bankRef)
                val ownerSnap = tx.get(ownerRef)
                require(bankSnap.exists()) { "Bank account unavailable" }
                val frozen = bankSnap.getBoolean("cardFrozen") ?: false
                require(!frozen) { "Your card & payments are frozen. Unfreeze card first." }
                val bal = (bankSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                require(bal >= rounded) { "Insufficient bank balance" }

                val nextBal = roundCents(bal - rounded)
                tx.update(bankRef, mapOf("balance" to nextBal, "updatedAt" to FieldValue.serverTimestamp()))
                if (ownerSnap.exists()) {
                    tx.update(ownerRef, mapOf("balance" to nextBal, "updatedAt" to FieldValue.serverTimestamp()))
                }
                tx.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "personId" to OWNER_PERSON_ID,
                        "counterpartyId" to "utility_biller",
                        "counterpartyName" to cleanService,
                        "title" to cleanService,
                        "subtitle" to "Ref: $cleanRef",
                        "category" to TransactionCategory.UTILITY.name,
                        "amount" to rounded,
                        "isCredit" to false,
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

    suspend fun claimCreatorEarnings(totalLikes: Long): Result<Double> {
        guestStore?.let { return it.claimCreatorEarnings(totalLikes) }
        return try {
            val uid = requireUid()
            val bonus = roundCents((totalLikes.coerceAtLeast(10L) * 0.35).coerceIn(12.0, 250.0))
            val bankRef = bankAccountRef()
            val ownerRef = peopleCol().document(OWNER_PERSON_ID)
            val txRef = transactionsCol().document("tx_${UUID.randomUUID()}")

            firestoreDb().runTransaction { tx ->
                val bankSnap = tx.get(bankRef)
                val ownerSnap = tx.get(ownerRef)
                val bal = (bankSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                val nextBal = roundCents(bal + bonus)
                if (bankSnap.exists()) {
                    tx.update(bankRef, mapOf("balance" to nextBal, "updatedAt" to FieldValue.serverTimestamp()))
                }
                if (ownerSnap.exists()) {
                    tx.update(ownerRef, mapOf("balance" to nextBal, "updatedAt" to FieldValue.serverTimestamp()))
                }
                tx.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "personId" to OWNER_PERSON_ID,
                        "counterpartyId" to "creator_fund",
                        "counterpartyName" to "Elijah Creator Fund",
                        "title" to "Creator Rewards Claimed",
                        "subtitle" to "Monetization payout from reel engagement",
                        "category" to TransactionCategory.REWARD.name,
                        "amount" to bonus,
                        "isCredit" to true,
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
            val bankRef = bankAccountRef()
            val nextFrozen = firestoreDb().runTransaction { tx ->
                val snap = tx.get(bankRef)
                require(snap.exists()) { "Account not found" }
                val next = !(snap.getBoolean("cardFrozen") ?: false)
                tx.update(bankRef, mapOf("cardFrozen" to next, "updatedAt" to FieldValue.serverTimestamp()))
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
            bankAccountRef().update(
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

    // --- Savings Vault Operations ---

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
            val bankRef = bankAccountRef()
            val ownerRef = peopleCol().document(OWNER_PERSON_ID)
            val txRef = transactionsCol().document("tx_${UUID.randomUUID()}")

            firestoreDb().runTransaction { tx ->
                val bankSnap = tx.get(bankRef)
                val ownerSnap = tx.get(ownerRef)
                require(bankSnap.exists()) { "Bank account unavailable" }
                val bal = (bankSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                require(bal >= roundedDeposit) { "Insufficient bank balance for initial deposit" }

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
                    val nextBal = roundCents(bal - roundedDeposit)
                    tx.update(bankRef, mapOf("balance" to nextBal, "updatedAt" to FieldValue.serverTimestamp()))
                    if (ownerSnap.exists()) {
                        tx.update(ownerRef, mapOf("balance" to nextBal, "updatedAt" to FieldValue.serverTimestamp()))
                    }
                    tx.set(
                        txRef,
                        mapOf(
                            "userId" to uid,
                            "personId" to OWNER_PERSON_ID,
                            "counterpartyId" to vaultId,
                            "counterpartyName" to cleanName,
                            "title" to "Saved to $cleanName",
                            "subtitle" to "Initial vault deposit (${apyPercent}% APY)",
                            "category" to TransactionCategory.SAVINGS.name,
                            "amount" to roundedDeposit,
                            "isCredit" to false,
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
            val bankRef = bankAccountRef()
            val ownerRef = peopleCol().document(OWNER_PERSON_ID)
            val vaultRef = vaultsCol().document(vault.id)
            val txRef = transactionsCol().document("tx_${UUID.randomUUID()}")

            firestoreDb().runTransaction { tx ->
                val bankSnap = tx.get(bankRef)
                val ownerSnap = tx.get(ownerRef)
                val vaultSnap = tx.get(vaultRef)
                require(bankSnap.exists() && vaultSnap.exists()) { "Account or vault unavailable" }
                val bal = (bankSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                require(bal >= rounded) { "Insufficient bank balance" }
                val curSaved = (vaultSnap.get("savedAmount") as? Number)?.toDouble() ?: 0.0

                val nextBal = roundCents(bal - rounded)
                tx.update(bankRef, mapOf("balance" to nextBal, "updatedAt" to FieldValue.serverTimestamp()))
                if (ownerSnap.exists()) {
                    tx.update(ownerRef, mapOf("balance" to nextBal, "updatedAt" to FieldValue.serverTimestamp()))
                }
                tx.update(vaultRef, mapOf("savedAmount" to roundCents(curSaved + rounded), "updatedAt" to FieldValue.serverTimestamp()))
                tx.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "personId" to OWNER_PERSON_ID,
                        "counterpartyId" to vault.id,
                        "counterpartyName" to vault.name.take(80),
                        "title" to "Saved to ${vault.name}".take(120),
                        "subtitle" to "${vault.apyPercent}% APY Vault transfer",
                        "category" to TransactionCategory.SAVINGS.name,
                        "amount" to rounded,
                        "isCredit" to false,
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
            val bankRef = bankAccountRef()
            val ownerRef = peopleCol().document(OWNER_PERSON_ID)
            val vaultRef = vaultsCol().document(vault.id)
            val txRef = transactionsCol().document("tx_${UUID.randomUUID()}")

            firestoreDb().runTransaction { tx ->
                val bankSnap = tx.get(bankRef)
                val ownerSnap = tx.get(ownerRef)
                val vaultSnap = tx.get(vaultRef)
                require(bankSnap.exists() && vaultSnap.exists()) { "Vault not found" }
                val curSaved = (vaultSnap.get("savedAmount") as? Number)?.toDouble() ?: 0.0
                require(curSaved >= rounded) { "Insufficient balance in ${vault.name}" }
                val bal = (bankSnap.get("balance") as? Number)?.toDouble() ?: 0.0

                val nextBal = roundCents(bal + rounded)
                tx.update(bankRef, mapOf("balance" to nextBal, "updatedAt" to FieldValue.serverTimestamp()))
                if (ownerSnap.exists()) {
                    tx.update(ownerRef, mapOf("balance" to nextBal, "updatedAt" to FieldValue.serverTimestamp()))
                }
                tx.update(vaultRef, mapOf("savedAmount" to roundCents(curSaved - rounded), "updatedAt" to FieldValue.serverTimestamp()))
                tx.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "personId" to OWNER_PERSON_ID,
                        "counterpartyId" to vault.id,
                        "counterpartyName" to vault.name.take(80),
                        "title" to "Withdrew from ${vault.name}".take(120),
                        "subtitle" to "Transferred back to Elijah Checking",
                        "category" to TransactionCategory.SAVINGS.name,
                        "amount" to rounded,
                        "isCredit" to true,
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
            val txRef = transactionsCol().document("tx_${UUID.randomUUID()}")
            firestoreDb().runTransaction { tx ->
                val snap = tx.get(vaultRef)
                require(snap.exists()) { "Vault not found" }
                val cur = (snap.get("savedAmount") as? Number)?.toDouble() ?: 0.0
                tx.update(vaultRef, mapOf("savedAmount" to roundCents(cur + interest), "updatedAt" to FieldValue.serverTimestamp()))
                tx.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "personId" to OWNER_PERSON_ID,
                        "counterpartyId" to vault.id,
                        "counterpartyName" to vault.name.take(80),
                        "title" to "Interest Earned: ${vault.name}".take(120),
                        "subtitle" to "${vault.apyPercent}% APY monthly yield",
                        "category" to TransactionCategory.REWARD.name,
                        "amount" to interest,
                        "isCredit" to true,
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

    // --- Loan Operations ---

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

            val bankRef = bankAccountRef()
            val ownerRef = peopleCol().document(OWNER_PERSON_ID)
            val loanRef = loansCol().document(loanId)
            val txRef = transactionsCol().document("tx_${UUID.randomUUID()}")

            firestoreDb().runTransaction { tx ->
                val bankSnap = tx.get(bankRef)
                val ownerSnap = tx.get(ownerRef)
                require(bankSnap.exists()) { "Bank account unavailable" }
                val bal = (bankSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                val nextBal = roundCents(bal + roundedPrincipal)

                tx.update(bankRef, mapOf("balance" to nextBal, "updatedAt" to FieldValue.serverTimestamp()))
                if (ownerSnap.exists()) {
                    tx.update(ownerRef, mapOf("balance" to nextBal, "updatedAt" to FieldValue.serverTimestamp()))
                }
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
                        "userId" to uid,
                        "personId" to OWNER_PERSON_ID,
                        "counterpartyId" to "elijah_credit",
                        "counterpartyName" to "Elijah Credit",
                        "title" to "Loan Disbursed: $cleanPurpose".take(120),
                        "subtitle" to "$termMonths mo @ $apr% APR • Credited to Bank",
                        "category" to TransactionCategory.LOAN.name,
                        "amount" to roundedPrincipal,
                        "isCredit" to true,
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

            val bankRef = bankAccountRef()
            val ownerRef = peopleCol().document(OWNER_PERSON_ID)
            val loanRef = loansCol().document(loan.id)
            val txRef = transactionsCol().document("tx_${UUID.randomUUID()}")

            firestoreDb().runTransaction { tx ->
                val bankSnap = tx.get(bankRef)
                val ownerSnap = tx.get(ownerRef)
                val loanSnap = tx.get(loanRef)
                require(bankSnap.exists() && loanSnap.exists()) { "Bank or loan unavailable" }
                val bal = (bankSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                require(bal >= payment) { "Insufficient bank balance for repayment" }
                val rem = (loanSnap.get("remainingAmount") as? Number)?.toDouble() ?: loan.remainingAmount
                val clampedPay = roundCents(payment.coerceAtMost(rem))
                val newRemaining = roundCents((rem - clampedPay).coerceAtLeast(0.0))
                val newStatus = if (newRemaining <= 0.01) "PAID" else "ACTIVE"
                val finalRemaining = if (newStatus == "PAID") 0.0 else newRemaining

                val nextBal = roundCents(bal - clampedPay)
                tx.update(bankRef, mapOf("balance" to nextBal, "updatedAt" to FieldValue.serverTimestamp()))
                if (ownerSnap.exists()) {
                    tx.update(ownerRef, mapOf("balance" to nextBal, "updatedAt" to FieldValue.serverTimestamp()))
                }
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
                        "userId" to uid,
                        "personId" to OWNER_PERSON_ID,
                        "counterpartyId" to loan.id,
                        "counterpartyName" to "Elijah Credit",
                        "title" to "Loan Repayment: ${loan.purpose}".take(120),
                        "subtitle" to if (newStatus == "PAID") "Paid in full" else "Remaining: $${"%.2f".format(finalRemaining)}",
                        "category" to TransactionCategory.LOAN.name,
                        "amount" to clampedPay,
                        "isCredit" to false,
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

    // --- Ad Campaign Operations ---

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
            val cleanAudience = targetAudience.trim().ifBlank { "#elijah" }.take(64)

            val bankRef = bankAccountRef()
            val ownerRef = peopleCol().document(OWNER_PERSON_ID)
            val adRef = adsCol().document("ad_${UUID.randomUUID()}")
            val txRef = transactionsCol().document("tx_${UUID.randomUUID()}")

            firestoreDb().runTransaction { tx ->
                val bankSnap = tx.get(bankRef)
                val ownerSnap = tx.get(ownerRef)
                require(bankSnap.exists()) { "Bank account unavailable" }
                val bal = (bankSnap.get("balance") as? Number)?.toDouble() ?: 0.0
                require(bal >= totalBudget) { "Insufficient bank balance (needs $${"%.2f".format(totalBudget)})" }

                val nextBal = roundCents(bal - totalBudget)
                tx.update(bankRef, mapOf("balance" to nextBal, "updatedAt" to FieldValue.serverTimestamp()))
                if (ownerSnap.exists()) {
                    tx.update(ownerRef, mapOf("balance" to nextBal, "updatedAt" to FieldValue.serverTimestamp()))
                }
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
                        "userId" to uid,
                        "personId" to OWNER_PERSON_ID,
                        "counterpartyId" to "elijah_ads",
                        "counterpartyName" to "Elijah Ads",
                        "title" to "Ad Boost: $cleanTitle".take(120),
                        "subtitle" to "$durationDays days • $goal • $cleanAudience".take(160),
                        "category" to TransactionCategory.AD_SPEND.name,
                        "amount" to totalBudget,
                        "isCredit" to false,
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
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "projectName" to projectName.trim().ifBlank { "Elijah Studio Loft" }.take(80),
                "ceilingHeightMeters" to ceilingHeightMeters.coerceIn(1.5f, 20f).toDouble(),
                "costPerSqMeterUsd" to costPerSqMeterUsd.coerceIn(0f, 50000f).toDouble(),
                "rooms" to nativeRooms,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existingSnap.exists()) {
                ref.update(payload).await()
            } else {
                payload["createdAt"] = FieldValue.serverTimestamp()
                ref.set(payload).await()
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

    private fun roundCents(value: Double): Double = (value * 100.0).roundToLong() / 100.0

    companion object {
        private const val TAG = "VibeReelRepository"
        const val PRIMARY_BANK_ACCOUNT_ID = "primary_wallet"
        const val OWNER_PERSON_ID = "person_owner"
        const val DEFAULT_ARCH_PROJECT_ID = "default_arch_project"
    }
}
