package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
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
import com.example.studio.StudioExportRecord
import com.example.studio.StudioToolId

@Entity(tableName = "user_profiles")
data class UserProfileEntity(
    @PrimaryKey val userId: String,
    val handle: String,
    val displayName: String,
    val bio: String,
    val avatarUrl: String? = null,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val totalLikesCount: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): UserProfile = UserProfile(
        id = userId,
        userId = userId,
        handle = handle,
        displayName = displayName,
        bio = bio,
        avatarUrl = avatarUrl,
        followersCount = followersCount,
        followingCount = followingCount,
        totalLikesCount = totalLikesCount,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

@Entity(tableName = "reels")
data class ReelEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val creatorHandle: String,
    val creatorName: String,
    val creatorAvatarUrl: String? = null,
    val videoUrl: String,
    val caption: String,
    val soundTitle: String,
    val hashtagsSerialized: String,
    val accentColorHex: String,
    val visibility: String,
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val bookmarksCount: Long = 0L,
    val sharesCount: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): Reel = Reel(
        id = id,
        userId = userId,
        creatorHandle = creatorHandle,
        creatorName = creatorName,
        creatorAvatarUrl = creatorAvatarUrl,
        videoUrl = videoUrl,
        caption = caption,
        soundTitle = soundTitle,
        hashtags = hashtagsSerialized
            .split("|")
            .map { it.trim() }
            .filter { it.isNotEmpty() },
        accentColorHex = accentColorHex,
        visibility = visibility,
        likesCount = likesCount,
        commentsCount = commentsCount,
        bookmarksCount = bookmarksCount,
        sharesCount = sharesCount,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

@Entity(tableName = "reel_comments")
data class ReelCommentEntity(
    @PrimaryKey val id: String,
    val reelId: String,
    val userId: String,
    val authorHandle: String,
    val authorAvatarUrl: String? = null,
    val reelVisibility: String = "public",
    val text: String,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): ReelComment = ReelComment(
        id = id,
        userId = userId,
        authorHandle = authorHandle,
        authorAvatarUrl = authorAvatarUrl,
        reelVisibility = reelVisibility,
        text = text,
        createdAt = createdAt
    )
}

@Entity(tableName = "liked_reels")
data class LikedReelEntity(
    @PrimaryKey val reelId: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_reels")
data class SavedReelEntity(
    @PrimaryKey val reelId: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "following_creators")
data class FollowingCreatorEntity(
    @PrimaryKey val targetKey: String,
    val targetHandle: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "bank_accounts")
data class BankAccountEntity(
    @PrimaryKey val accountId: String,
    val accountNumber: String,
    val accountHolder: String,
    val tierLabel: String,
    val balance: Double,
    val currency: String,
    val cardFrozen: Boolean,
    val virtualCardLast4: String,
    val monthlySpendLimit: Double,
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): BankAccount = BankAccount(
        accountId = accountId,
        accountNumber = accountNumber,
        accountHolder = accountHolder,
        tierLabel = tierLabel,
        balance = balance,
        currency = currency,
        cardFrozen = cardFrozen,
        virtualCardLast4 = virtualCardLast4,
        monthlySpendLimit = monthlySpendLimit,
        updatedAt = updatedAt
    )
}

@Entity(tableName = "person_accounts")
data class PersonAccountEntity(
    @PrimaryKey val id: String,
    val name: String,
    val handle: String,
    val accountNumber: String,
    val balance: Double,
    val accentColorHex: String,
    val isOwner: Boolean,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): PersonAccount = PersonAccount(
        id = id,
        name = name,
        handle = handle,
        accountNumber = accountNumber,
        balance = balance,
        accentColorHex = accentColorHex,
        isOwner = isOwner,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

@Entity(tableName = "bank_transactions")
data class BankTransactionEntity(
    @PrimaryKey val id: String,
    val personId: String = "person_owner",
    val counterpartyId: String = "",
    val counterpartyName: String = "",
    val title: String,
    val subtitle: String,
    val category: String,
    val amount: Double,
    val isCredit: Boolean,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): BankTransaction = BankTransaction(
        id = id,
        personId = personId,
        counterpartyId = counterpartyId,
        counterpartyName = counterpartyName,
        title = title,
        subtitle = subtitle,
        category = TransactionCategory.entries.firstOrNull { it.name == category }
            ?: TransactionCategory.TRANSFER,
        amount = amount,
        isCredit = isCredit,
        createdAt = createdAt
    )
}

@Entity(tableName = "savings_vaults")
data class SavingsVaultEntity(
    @PrimaryKey val id: String,
    val name: String,
    val targetAmount: Double,
    val savedAmount: Double,
    val apyPercent: Double,
    val accentColorHex: String,
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): SavingsVault = SavingsVault(
        id = id,
        name = name,
        targetAmount = targetAmount,
        savedAmount = savedAmount,
        apyPercent = apyPercent,
        accentColorHex = accentColorHex,
        updatedAt = updatedAt
    )
}

@Entity(tableName = "loans")
data class LoanEntity(
    @PrimaryKey val id: String,
    val purpose: String,
    val principalAmount: Double,
    val remainingAmount: Double,
    val aprPercent: Double,
    val termMonths: Int,
    val monthlyPayment: Double,
    val status: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): LoanRecord = LoanRecord(
        id = id,
        purpose = purpose,
        principalAmount = principalAmount,
        remainingAmount = remainingAmount,
        aprPercent = aprPercent,
        termMonths = termMonths,
        monthlyPayment = monthlyPayment,
        status = status,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

@Entity(tableName = "ad_campaigns")
data class AdCampaignEntity(
    @PrimaryKey val id: String,
    val reelId: String,
    val campaignTitle: String,
    val goal: String,
    val targetAudience: String,
    val dailyBudget: Double,
    val totalBudget: Double,
    val impressions: Long,
    val clicks: Long,
    val status: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): AdCampaign = AdCampaign(
        id = id,
        reelId = reelId,
        campaignTitle = campaignTitle,
        goal = goal,
        targetAudience = targetAudience,
        dailyBudget = dailyBudget,
        totalBudget = totalBudget,
        impressions = impressions,
        clicks = clicks,
        status = status,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

@Entity(tableName = "studio_exports")
data class StudioExportEntity(
    @PrimaryKey val id: String,
    val toolId: String,
    val fileName: String,
    val filePath: String,
    val summary: String,
    val executedOnServer: Boolean,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): StudioExportRecord = StudioExportRecord(
        id = id,
        toolId = StudioToolId.entries.firstOrNull { it.id == toolId } ?: StudioToolId.PDF,
        fileName = fileName,
        filePath = filePath,
        summary = summary,
        executedOnServer = executedOnServer,
        createdAt = createdAt
    )
}

@Entity(tableName = "architecture_projects")
data class ArchitectureProjectEntity(
    @PrimaryKey val id: String,
    val projectName: String,
    val ceilingHeightMeters: Float,
    val costPerSqMeterUsd: Float,
    val roomsSerialized: String,
    val updatedAt: Long = System.currentTimeMillis()
)
