package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.AdCampaignEntity
import com.example.data.local.AppDatabase
import com.example.data.local.ArchitectureProjectEntity
import com.example.data.local.BankAccountEntity
import com.example.data.local.BankTransactionEntity
import com.example.data.local.FollowingCreatorEntity
import com.example.data.local.LoanEntity
import com.example.data.local.PersonAccountEntity
import com.example.data.local.ReelCommentEntity
import com.example.data.local.ReelEntity
import com.example.data.local.SavingsVaultEntity
import com.example.data.local.StudioExportEntity
import com.example.data.local.UserProfileEntity
import com.example.data.local.VibeReelDao
import com.example.data.model.AdCampaign
import com.example.data.model.BankAccount
import com.example.data.model.BankTransaction
import com.example.data.model.LoanRecord
import com.example.data.model.PersonAccount
import com.example.data.model.Reel
import com.example.data.model.ReelComment
import com.example.data.model.SavingsVault
import com.example.data.model.TransactionCategory
import com.example.data.model.UserProfile
import com.example.data.model.VibeReelCatalog
import com.example.studio.ArchitectureRoom
import com.example.studio.StudioExportRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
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

    fun observePeople(): Flow<List<PersonAccount>> =
        dao.observePeople().map { entities -> entities.map { it.toDomain() } }

    fun observeTransactions(): Flow<List<BankTransaction>> =
        dao.observeAllTransactions().map { entities -> entities.map { it.toDomain() } }

    fun observeTransactionsForPerson(personId: String): Flow<List<BankTransaction>> =
        dao.observeTransactionsForPerson(personId).map { entities -> entities.map { it.toDomain() } }

    fun observeSavingsVaults(): Flow<List<SavingsVault>> =
        dao.observeSavingsVaults().map { entities -> entities.map { it.toDomain() } }

    fun observeLoans(): Flow<List<LoanRecord>> =
        dao.observeLoans().map { entities -> entities.map { it.toDomain() } }

    fun observeAdCampaigns(): Flow<List<AdCampaign>> =
        dao.observeAdCampaigns().map { entities -> entities.map { it.toDomain() } }

    fun observeStudioExports(): Flow<List<StudioExportRecord>> =
        dao.observeStudioExports().map { entities -> entities.map { it.toDomain() } }

    fun observeArchitectureProject(): Flow<Triple<String, Float, Pair<Float, List<ArchitectureRoom>>>?> =
        dao.observeArchitectureProject().map { entity ->
            if (entity == null) return@map null
            val rooms = runCatching {
                val arr = JSONArray(entity.roomsSerialized)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        add(
                            ArchitectureRoom(
                                id = o.optString("id", UUID.randomUUID().toString()),
                                name = o.optString("name", "Room ${i + 1}"),
                                widthMeters = o.optDouble("widthMeters", 4.0).toFloat(),
                                lengthMeters = o.optDouble("lengthMeters", 3.5).toFloat(),
                                doors = o.optInt("doors", 1),
                                windows = o.optInt("windows", 1),
                                accentHex = o.optString("accentHex", "#00F0FF")
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
            Triple(
                entity.projectName,
                entity.ceilingHeightMeters,
                entity.costPerSqMeterUsd to rooms
            )
        }

    suspend fun ensureInitialData(): Result<Unit> {
        return try {
            val now = System.currentTimeMillis()
            if (dao.countUserProfile(LOCAL_USER_ID) == 0) {
                dao.upsertUserProfile(
                    UserProfileEntity(
                        userId = LOCAL_USER_ID,
                        handle = "@elijah_creator",
                        displayName = "Elijah Creator",
                        bio = "Creating reels, studio mixes & CAD designs on Elijah",
                        avatarUrl = null,
                        followersCount = 0L,
                        followingCount = 0L,
                        totalLikesCount = 0L,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }

            if (dao.countReels() < 12) {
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
                    Triple(
                        "https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4",
                        "Chasing botanical golden hour motion. Shot handheld at 60fps #cinematography #elijah",
                        VibeReelCatalog.sounds[0].title
                    ),
                    Triple(
                        "https://flutter.github.io/assets-for-api-docs/assets/videos/butterfly.mp4",
                        "Monarch wing speed ramp & emerald color grade breakdown #travel #edit",
                        VibeReelCatalog.sounds[1].title
                    ),
                    Triple(
                        "https://test-videos.co.uk/vids/jellyfish/mp4/h264/360/Jellyfish_360_10s_1MB.mp4",
                        "Bioluminescent pulse synced cleanly to the snare drop #music #elijah",
                        VibeReelCatalog.sounds[3].title
                    ),
                    Triple(
                        "https://flutter.github.io/assets-for-api-docs/assets/videos/bee.mp4",
                        "Sunday studio ritual: sunlit macro lens, lo-fi chords, zero rush #lifestyle #music",
                        VibeReelCatalog.sounds[2].title
                    ),
                    Triple(
                        "https://test-videos.co.uk/vids/bigbuckbunny/mp4/h264/360/Big_Buck_Bunny_360_10s_1MB.mp4",
                        "Testing focus pulls & keyframe pacing on our mobile cinema rig #tech #cinematography",
                        VibeReelCatalog.sounds[0].title
                    ),
                    Triple(
                        "https://interactive-examples.mdn.mozilla.net/media/cc0-videos/friday.mp4",
                        "Afternoon studio sprint straight into twilight grading #travel #edit",
                        VibeReelCatalog.sounds[1].title
                    ),
                    Triple(
                        "https://media.w3.org/2010/05/bunny/trailer.mp4",
                        "3D character animation pass & keyframe lighting breakdown #edit #elijah",
                        VibeReelCatalog.sounds[4].title
                    ),
                    Triple(
                        "https://media.w3.org/2010/05/video/movie_300.mp4",
                        "Architectural light study & spatial room acoustic pass #architecture #tech",
                        VibeReelCatalog.sounds[2].title
                    ),
                    Triple(
                        "https://media.w3.org/2010/05/sintel/trailer.mp4",
                        "Epic fantasy color grading before & after LUT compare #cinematography #edit",
                        VibeReelCatalog.sounds[0].title
                    ),
                    Triple(
                        "https://test-videos.co.uk/vids/sintel/mp4/h264/360/Sintel_360_10s_1MB.mp4",
                        "Wide anamorphic crop & film grain texture test #travel #lifestyle",
                        VibeReelCatalog.sounds[3].title
                    ),
                    Triple(
                        "https://download.blender.org/durian/trailer/sintel_trailer-480p.mp4",
                        "VFX compositing layers and futuristic skyline tracking #tech #cinematography",
                        VibeReelCatalog.sounds[1].title
                    ),
                    Triple(
                        "https://storage.googleapis.com/exoplayer-test-media-0/BigBuckBunny_320x180.mp4",
                        "Behind the scenes: mastering 4:3/16:9 adaptive reel exports on Elijah #lifestyle #elijah",
                        VibeReelCatalog.sounds[4].title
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
                        likesCount = (180L - idx * 11L).coerceAtLeast(18L),
                        commentsCount = 0L,
                        bookmarksCount = (34L - idx * 2L).coerceAtLeast(4L),
                        sharesCount = (14L - idx).coerceAtLeast(2L),
                        createdAt = timestamp,
                        updatedAt = timestamp
                    )
                }
                dao.insertReelsIfAbsent(starterEntities)
            }

            // Migrate any previously seeded dead HTTP-403 bucket URLs in persisted Room rows
            val existingReels = dao.getAllReelsSnapshot()
            existingReels.forEach { reel ->
                val resolved = VibeReelCatalog.resolvePlayableVideoUrl(reel.videoUrl)
                if (resolved != reel.videoUrl) {
                    dao.updateReelVideoUrl(reel.id, resolved, now)
                }
            }

            if (dao.countBankAccounts() == 0) {
                dao.upsertBankAccount(
                    BankAccountEntity(
                        accountId = PRIMARY_BANK_ACCOUNT_ID,
                        accountNumber = "0710482914",
                        accountHolder = "Elijah Creator",
                        tierLabel = "Elijah Checking • Zero Fee",
                        balance = 2450.0,
                        currency = "USD",
                        cardFrozen = false,
                        virtualCardLast4 = "8419",
                        monthlySpendLimit = 5000.0,
                        updatedAt = now
                    )
                )
            }

            if (dao.countPeople() == 0) {
                val seededPeople = listOf(
                    PersonAccountEntity(
                        id = OWNER_PERSON_ID,
                        name = "Elijah (You)",
                        handle = "@elijah_creator",
                        accountNumber = "0710482914",
                        balance = 2450.0,
                        accentColorHex = "#FF2D55",
                        isOwner = true,
                        createdAt = now - 10_800_000L,
                        updatedAt = now
                    ),
                    PersonAccountEntity(
                        id = "person_maya",
                        name = "Maya Lin",
                        handle = "@maya_design",
                        accountNumber = "0732884216",
                        balance = 920.0,
                        accentColorHex = "#00F0FF",
                        isOwner = false,
                        createdAt = now - 9_000_000L,
                        updatedAt = now - 3_600_000L
                    ),
                    PersonAccountEntity(
                        id = "person_kairo",
                        name = "Kairo Vance",
                        handle = "@kairo_lens",
                        accountNumber = "0741902834",
                        balance = 1380.0,
                        accentColorHex = "#8B5CF6",
                        isOwner = false,
                        createdAt = now - 8_000_000L,
                        updatedAt = now - 3_600_000L
                    ),
                    PersonAccountEntity(
                        id = "person_jordan",
                        name = "Jordan Blake",
                        handle = "@jordan_arch",
                        accountNumber = "0758204190",
                        balance = 640.0,
                        accentColorHex = "#38BDF8",
                        isOwner = false,
                        createdAt = now - 7_000_000L,
                        updatedAt = now - 3_600_000L
                    ),
                    PersonAccountEntity(
                        id = "person_samira",
                        name = "Samira Patel",
                        handle = "@samira_beats",
                        accountNumber = "0764193025",
                        balance = 1150.0,
                        accentColorHex = "#10B981",
                        isOwner = false,
                        createdAt = now - 6_000_000L,
                        updatedAt = now - 3_600_000L
                    )
                )
                dao.insertPeople(seededPeople)

                dao.insertTransactions(
                    listOf(
                        BankTransactionEntity(
                            id = "tx_welcome_owner",
                            personId = OWNER_PERSON_ID,
                            counterpartyId = "bank_treasury",
                            counterpartyName = "Elijah Bank",
                            title = "Elijah Checking Opening",
                            subtitle = "Zero-fee checking account credit",
                            category = TransactionCategory.DEPOSIT.name,
                            amount = 2000.0,
                            isCredit = true,
                            createdAt = now - 7_200_000L
                        ),
                        BankTransactionEntity(
                            id = "tx_creator_payout_owner",
                            personId = OWNER_PERSON_ID,
                            counterpartyId = "creator_fund",
                            counterpartyName = "Elijah Creator Fund",
                            title = "Reel Engagement Royalty",
                            subtitle = "Creator Fund payout",
                            category = TransactionCategory.REWARD.name,
                            amount = 450.0,
                            isCredit = true,
                            createdAt = now - 3_600_000L
                        ),
                        BankTransactionEntity(
                            id = "tx_maya_seed",
                            personId = "person_maya",
                            counterpartyId = "bank_treasury",
                            counterpartyName = "Elijah Bank",
                            title = "Studio Retainer Deposit",
                            subtitle = "Graphic & CAD branding work",
                            category = TransactionCategory.DEPOSIT.name,
                            amount = 920.0,
                            isCredit = true,
                            createdAt = now - 5_400_000L
                        ),
                        BankTransactionEntity(
                            id = "tx_kairo_seed",
                            personId = "person_kairo",
                            counterpartyId = "bank_treasury",
                            counterpartyName = "Elijah Bank",
                            title = "Camera Rental Settlement",
                            subtitle = "Night shoot package",
                            category = TransactionCategory.DEPOSIT.name,
                            amount = 1380.0,
                            isCredit = true,
                            createdAt = now - 5_000_000L
                        ),
                        BankTransactionEntity(
                            id = "tx_jordan_seed",
                            personId = "person_jordan",
                            counterpartyId = "bank_treasury",
                            counterpartyName = "Elijah Bank",
                            title = "Architecture CAD Retainer",
                            subtitle = "Floor plan & BIM fee",
                            category = TransactionCategory.DEPOSIT.name,
                            amount = 640.0,
                            isCredit = true,
                            createdAt = now - 4_600_000L
                        ),
                        BankTransactionEntity(
                            id = "tx_samira_seed",
                            personId = "person_samira",
                            counterpartyId = "bank_treasury",
                            counterpartyName = "Elijah Bank",
                            title = "Audio Stem Licensing",
                            subtitle = "Royalty payout",
                            category = TransactionCategory.DEPOSIT.name,
                            amount = 1150.0,
                            isCredit = true,
                            createdAt = now - 4_200_000L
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
                dao.insertAdCampaignsIfAbsent(
                    listOf(
                        AdCampaignEntity(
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
                            createdAt = now - 5_400_000L,
                            updatedAt = now - 5_400_000L
                        ),
                        AdCampaignEntity(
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
                            createdAt = now - 3_600_000L,
                            updatedAt = now - 3_600_000L
                        )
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
            val handle = profile?.handle?.takeIf { it.length >= 2 } ?: "@elijah_creator"
            val name = profile?.displayName?.takeIf { it.isNotBlank() } ?: "Elijah Creator"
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
            val handle = profile?.handle?.takeIf { it.length >= 2 } ?: "@elijah_creator"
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

    // --- Banking & People P2P Transfers ---

    suspend fun addPerson(
        name: String,
        handle: String,
        initialBalance: Double,
        customAccountId: String = ""
    ): Result<PersonAccount> {
        return try {
            val cleanName = name.trim().take(48)
            require(cleanName.isNotEmpty()) { "Enter person's name" }
            val formattedHandle = handle.trim()
                .ifBlank { "@${cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_")}" }
                .let { if (it.startsWith("@")) it else "@$it" }
                .take(32)
            val normalizedCustomId = customAccountId.trim().replace(Regex("\\s+"), "").take(24)
            if (normalizedCustomId.isNotEmpty()) {
                require(dao.findPersonByAccountId(normalizedCustomId) == null) {
                    "Elijah ID $normalizedCustomId is already assigned"
                }
            }
            val roundedBalance = roundCents(initialBalance.coerceAtLeast(0.0))
            val now = System.currentTimeMillis()
            val palette = listOf("#00F0FF", "#FF2D55", "#10B981", "#8B5CF6", "#F59E0B")
            val accent = palette[dao.countPeople() % palette.size]
            val acctId = normalizedCustomId.ifBlank {
                "07${(10000000..99999999).random()}"
            }
            val person = PersonAccountEntity(
                id = "person_${UUID.randomUUID()}",
                name = cleanName,
                handle = formattedHandle,
                accountNumber = acctId,
                balance = roundedBalance,
                accentColorHex = accent,
                isOwner = false,
                createdAt = now,
                updatedAt = now
            )
            dao.upsertPerson(person)
            if (roundedBalance > 0.0) {
                dao.insertTransaction(
                    BankTransactionEntity(
                        id = "tx_${UUID.randomUUID()}",
                        personId = person.id,
                        counterpartyId = "bank_treasury",
                        counterpartyName = "Opening Deposit",
                        title = "Account Funded",
                        subtitle = "ID $acctId initial balance for $cleanName",
                        category = TransactionCategory.DEPOSIT.name,
                        amount = roundedBalance,
                        isCredit = true,
                        createdAt = now
                    )
                )
            }
            Result.success(person.toDomain())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun depositToPerson(personId: String, amount: Double, sourceLabel: String): Result<Unit> {
        return try {
            require(amount > 0.0) { "Amount must be greater than zero" }
            val person = dao.getPerson(personId)
                ?: return Result.failure(IllegalStateException("Person account not found"))
            val rounded = roundCents(amount)
            val now = System.currentTimeMillis()
            dao.depositToPersonAndSync(
                primaryAccountId = PRIMARY_BANK_ACCOUNT_ID,
                person = person,
                amount = rounded,
                transaction = BankTransactionEntity(
                    id = "tx_${UUID.randomUUID()}",
                    personId = person.id,
                    counterpartyId = "external_funding",
                    counterpartyName = sourceLabel.trim().ifBlank { "Instant Deposit" }.take(60),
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

    suspend fun transferBetweenPeople(
        fromPersonId: String,
        toPersonId: String,
        amount: Double,
        note: String
    ): Result<Unit> {
        return try {
            require(fromPersonId != toPersonId) { "Choose two different people for transfer" }
            require(amount > 0.0) { "Amount must be greater than zero" }
            val fromPerson = dao.getPerson(fromPersonId)
                ?: return Result.failure(IllegalStateException("Sender not found"))
            val toPerson = dao.getPerson(toPersonId)
                ?: return Result.failure(IllegalStateException("Recipient not found"))
            val rounded = roundCents(amount)
            require(fromPerson.balance >= rounded) {
                "${fromPerson.name} has insufficient funds ($${"%,.2f".format(fromPerson.balance)})"
            }
            val cleanNote = note.trim().ifBlank { "Elijah P2P Transfer" }.take(80)
            val now = System.currentTimeMillis()

            dao.transferBetweenPeople(
                primaryAccountId = PRIMARY_BANK_ACCOUNT_ID,
                fromPerson = fromPerson,
                toPerson = toPerson,
                amount = rounded,
                senderTransaction = BankTransactionEntity(
                    id = "tx_${UUID.randomUUID()}",
                    personId = fromPerson.id,
                    counterpartyId = toPerson.id,
                    counterpartyName = toPerson.name,
                    title = "Sent to ${toPerson.name} (ID ${toPerson.accountNumber})",
                    subtitle = cleanNote,
                    category = TransactionCategory.TRANSFER.name,
                    amount = rounded,
                    isCredit = false,
                    createdAt = now
                ),
                receiverTransaction = BankTransactionEntity(
                    id = "tx_${UUID.randomUUID()}",
                    personId = toPerson.id,
                    counterpartyId = fromPerson.id,
                    counterpartyName = fromPerson.name,
                    title = "Received from ${fromPerson.name} (ID ${fromPerson.accountNumber})",
                    subtitle = cleanNote,
                    category = TransactionCategory.TRANSFER.name,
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

    suspend fun transferByAccountId(
        fromPersonId: String,
        recipientAccountId: String,
        recipientNameIfNew: String,
        amount: Double,
        note: String
    ): Result<PersonAccount> {
        return try {
            val cleanAccountId = recipientAccountId.trim().replace(Regex("\\s+"), "").take(24)
            require(cleanAccountId.isNotEmpty()) { "Enter an Elijah Account ID (e.g. 0732884216)" }
            require(amount > 0.0) { "Amount must be greater than zero" }
            val fromPerson = dao.getPerson(fromPersonId)
                ?: return Result.failure(IllegalStateException("Sender not found"))
            require(!fromPerson.accountNumber.equals(cleanAccountId, ignoreCase = true)) {
                "Recipient ID must be different from sender ID"
            }

            val now = System.currentTimeMillis()
            val existingRecipient = dao.findPersonByAccountId(cleanAccountId)
            val toPerson = if (existingRecipient != null) {
                existingRecipient
            } else {
                val palette = listOf("#00F0FF", "#FF2D55", "#10B981", "#8B5CF6", "#F59E0B")
                val accent = palette[dao.countPeople() % palette.size]
                val resolvedName = recipientNameIfNew.trim().ifBlank { "ID $cleanAccountId" }.take(48)
                val suffix = cleanAccountId.takeLast(6).lowercase()
                val created = PersonAccountEntity(
                    id = "person_${UUID.randomUUID()}",
                    name = resolvedName,
                    handle = "@id_$suffix",
                    accountNumber = cleanAccountId,
                    balance = 0.0,
                    accentColorHex = accent,
                    isOwner = false,
                    createdAt = now,
                    updatedAt = now
                )
                dao.upsertPerson(created)
                created
            }

            require(fromPerson.id != toPerson.id) { "Choose a different recipient ID" }
            val rounded = roundCents(amount)
            require(fromPerson.balance >= rounded) {
                "${fromPerson.name} has insufficient funds ($${"%,.2f".format(fromPerson.balance)})"
            }
            val cleanNote = note.trim().ifBlank { "Elijah ID Transfer -> $cleanAccountId" }.take(80)

            dao.transferBetweenPeople(
                primaryAccountId = PRIMARY_BANK_ACCOUNT_ID,
                fromPerson = fromPerson,
                toPerson = toPerson,
                amount = rounded,
                senderTransaction = BankTransactionEntity(
                    id = "tx_${UUID.randomUUID()}",
                    personId = fromPerson.id,
                    counterpartyId = toPerson.id,
                    counterpartyName = toPerson.name,
                    title = "Sent to ID ${toPerson.accountNumber} (${toPerson.name})",
                    subtitle = cleanNote,
                    category = TransactionCategory.TRANSFER.name,
                    amount = rounded,
                    isCredit = false,
                    createdAt = now
                ),
                receiverTransaction = BankTransactionEntity(
                    id = "tx_${UUID.randomUUID()}",
                    personId = toPerson.id,
                    counterpartyId = fromPerson.id,
                    counterpartyName = fromPerson.name,
                    title = "Received from ID ${fromPerson.accountNumber} (${fromPerson.name})",
                    subtitle = cleanNote,
                    category = TransactionCategory.TRANSFER.name,
                    amount = rounded,
                    isCredit = true,
                    createdAt = now
                )
            )
            Result.success(toPerson.copy(balance = roundCents(toPerson.balance + rounded)).toDomain())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun depositToBank(amount: Double, sourceLabel: String): Result<Unit> =
        depositToPerson(OWNER_PERSON_ID, amount, sourceLabel)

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
            dao.executeOwnerWalletDeltaAndRecord(
                accountId = PRIMARY_BANK_ACCOUNT_ID,
                ownerPersonId = OWNER_PERSON_ID,
                delta = -rounded,
                transaction = BankTransactionEntity(
                    id = "tx_${UUID.randomUUID()}",
                    personId = OWNER_PERSON_ID,
                    counterpartyId = "utility_biller",
                    counterpartyName = cleanService,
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
            dao.executeOwnerWalletDeltaAndRecord(
                accountId = PRIMARY_BANK_ACCOUNT_ID,
                ownerPersonId = OWNER_PERSON_ID,
                delta = bonus,
                transaction = BankTransactionEntity(
                    id = "tx_${UUID.randomUUID()}",
                    personId = OWNER_PERSON_ID,
                    counterpartyId = "creator_fund",
                    counterpartyName = "Elijah Creator Fund",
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
                    ownerPersonId = OWNER_PERSON_ID,
                    vaultId = vaultId,
                    vaultDelta = roundedDeposit,
                    transaction = BankTransactionEntity(
                        id = "tx_${UUID.randomUUID()}",
                        personId = OWNER_PERSON_ID,
                        counterpartyId = vaultId,
                        counterpartyName = cleanName,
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
                ownerPersonId = OWNER_PERSON_ID,
                vaultId = vault.id,
                vaultDelta = rounded,
                transaction = BankTransactionEntity(
                    id = "tx_${UUID.randomUUID()}",
                    personId = OWNER_PERSON_ID,
                    counterpartyId = vault.id,
                    counterpartyName = vault.name,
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
                ownerPersonId = OWNER_PERSON_ID,
                vaultId = vault.id,
                vaultDelta = -rounded,
                transaction = BankTransactionEntity(
                    id = "tx_${UUID.randomUUID()}",
                    personId = OWNER_PERSON_ID,
                    counterpartyId = vault.id,
                    counterpartyName = vault.name,
                    title = "Withdrew from ${vault.name}",
                    subtitle = "Transferred back to Elijah Checking",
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
                    personId = OWNER_PERSON_ID,
                    counterpartyId = vault.id,
                    counterpartyName = vault.name,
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
                ownerPersonId = OWNER_PERSON_ID,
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
                    personId = OWNER_PERSON_ID,
                    counterpartyId = "elijah_credit",
                    counterpartyName = "Elijah Credit",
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
                ownerPersonId = OWNER_PERSON_ID,
                loanId = loan.id,
                paymentAmount = payment,
                newRemaining = if (newStatus == "PAID") 0.0 else newRemaining,
                newStatus = newStatus,
                transaction = BankTransactionEntity(
                    id = "tx_${UUID.randomUUID()}",
                    personId = OWNER_PERSON_ID,
                    counterpartyId = loan.id,
                    counterpartyName = "Elijah Credit",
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
            dao.launchAdCampaign(
                accountId = PRIMARY_BANK_ACCOUNT_ID,
                ownerPersonId = OWNER_PERSON_ID,
                campaign = AdCampaignEntity(
                    id = "ad_${UUID.randomUUID()}",
                    reelId = reelId,
                    campaignTitle = cleanTitle,
                    goal = goal,
                    targetAudience = targetAudience.trim().ifBlank { "#elijah" },
                    dailyBudget = roundCents(dailyBudget),
                    totalBudget = totalBudget,
                    impressions = 0L,
                    clicks = 0L,
                    status = "ACTIVE",
                    createdAt = now,
                    updatedAt = now
                ),
                transaction = BankTransactionEntity(
                    id = "tx_${UUID.randomUUID()}",
                    personId = OWNER_PERSON_ID,
                    counterpartyId = "elijah_ads",
                    counterpartyName = "Elijah Ads",
                    title = "Ad Boost: $cleanTitle",
                    subtitle = "$durationDays days • $goal • ${targetAudience.ifBlank { "#elijah" }}",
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

    suspend fun recordAdImpression(campaignId: String) {
        runCatching {
            dao.incrementAdImpression(campaignId, System.currentTimeMillis())
        }
    }

    suspend fun recordAdClick(campaignId: String) {
        runCatching {
            dao.incrementAdClick(campaignId, System.currentTimeMillis())
        }
    }

    // --- Studio & Architecture Persistence ---

    suspend fun saveStudioExport(record: StudioExportRecord) {
        dao.insertStudioExport(
            StudioExportEntity(
                id = record.id,
                toolId = record.toolId.id,
                fileName = record.fileName,
                filePath = record.filePath,
                summary = record.summary,
                executedOnServer = record.executedOnServer,
                createdAt = record.createdAt
            )
        )
    }

    suspend fun deleteStudioExport(record: StudioExportRecord) {
        dao.deleteStudioExportById(record.id)
        if (!record.executedOnServer && record.filePath.isNotBlank()) {
            runCatching { File(record.filePath).delete() }
        }
    }

    suspend fun saveArchitectureProject(
        projectName: String,
        ceilingHeightMeters: Float,
        costPerSqMeterUsd: Float,
        rooms: List<ArchitectureRoom>
    ) {
        val arr = JSONArray()
        for (room in rooms) {
            arr.put(
                JSONObject().apply {
                    put("id", room.id)
                    put("name", room.name)
                    put("widthMeters", room.widthMeters.toDouble())
                    put("lengthMeters", room.lengthMeters.toDouble())
                    put("doors", room.doors)
                    put("windows", room.windows)
                    put("accentHex", room.accentHex)
                }
            )
        }
        dao.upsertArchitectureProject(
            ArchitectureProjectEntity(
                id = "default_arch_project",
                projectName = projectName,
                ceilingHeightMeters = ceilingHeightMeters,
                costPerSqMeterUsd = costPerSqMeterUsd,
                roomsSerialized = arr.toString(),
                updatedAt = System.currentTimeMillis()
            )
        )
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
        const val OWNER_PERSON_ID = "person_owner"
    }
}
