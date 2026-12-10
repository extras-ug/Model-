package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface VibeReelDao {
    @Query("SELECT * FROM user_profiles WHERE userId = :userId LIMIT 1")
    fun observeUserProfile(userId: String): Flow<UserProfileEntity?>

    @Query("SELECT COUNT(*) FROM user_profiles WHERE userId = :userId")
    suspend fun countUserProfile(userId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserProfile(profile: UserProfileEntity)

    @Query("UPDATE user_profiles SET displayName = :displayName, handle = :handle, bio = :bio, updatedAt = :updatedAt WHERE userId = :userId")
    suspend fun updateUserProfile(
        userId: String,
        displayName: String,
        handle: String,
        bio: String,
        updatedAt: Long
    )

    @Query("SELECT * FROM reels WHERE visibility = 'public' ORDER BY createdAt DESC")
    fun observePublicReels(): Flow<List<ReelEntity>>

    @Query("SELECT * FROM reels WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeMyReels(userId: String): Flow<List<ReelEntity>>

    @Query("SELECT COUNT(*) FROM reels")
    suspend fun countReels(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReels(reels: List<ReelEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReel(reel: ReelEntity)

    @Query("DELETE FROM reels WHERE id = :reelId")
    suspend fun deleteReelById(reelId: String)

    @Query("DELETE FROM reel_comments WHERE reelId = :reelId")
    suspend fun deleteCommentsByReelId(reelId: String)

    @Query("DELETE FROM liked_reels WHERE reelId = :reelId")
    suspend fun deleteLikeByReelId(reelId: String)

    @Query("DELETE FROM saved_reels WHERE reelId = :reelId")
    suspend fun deleteSaveByReelId(reelId: String)

    @Transaction
    suspend fun deleteReelCascade(reelId: String) {
        deleteCommentsByReelId(reelId)
        deleteLikeByReelId(reelId)
        deleteSaveByReelId(reelId)
        deleteReelById(reelId)
    }

    @Query("SELECT reelId FROM liked_reels")
    fun observeLikedReelIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLike(like: LikedReelEntity)

    @Query("UPDATE reels SET likesCount = MAX(0, likesCount + :delta), updatedAt = :updatedAt WHERE id = :reelId")
    suspend fun adjustLikesCount(reelId: String, delta: Long, updatedAt: Long)

    @Transaction
    suspend fun toggleLike(reelId: String, currentlyLiked: Boolean, now: Long) {
        if (currentlyLiked) {
            deleteLikeByReelId(reelId)
            adjustLikesCount(reelId, -1L, now)
        } else {
            insertLike(LikedReelEntity(reelId = reelId, createdAt = now))
            adjustLikesCount(reelId, 1L, now)
        }
    }

    @Query("SELECT reelId FROM saved_reels")
    fun observeSavedReelIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSave(save: SavedReelEntity)

    @Query("UPDATE reels SET bookmarksCount = MAX(0, bookmarksCount + :delta), updatedAt = :updatedAt WHERE id = :reelId")
    suspend fun adjustBookmarksCount(reelId: String, delta: Long, updatedAt: Long)

    @Transaction
    suspend fun toggleBookmark(reelId: String, currentlySaved: Boolean, now: Long) {
        if (currentlySaved) {
            deleteSaveByReelId(reelId)
            adjustBookmarksCount(reelId, -1L, now)
        } else {
            insertSave(SavedReelEntity(reelId = reelId, createdAt = now))
            adjustBookmarksCount(reelId, 1L, now)
        }
    }

    @Query("SELECT targetKey FROM following_creators")
    fun observeFollowingIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFollowing(follow: FollowingCreatorEntity)

    @Query("DELETE FROM following_creators WHERE targetKey = :targetKey")
    suspend fun deleteFollowing(targetKey: String)

    @Query("SELECT * FROM reel_comments WHERE reelId = :reelId ORDER BY createdAt DESC")
    fun observeComments(reelId: String): Flow<List<ReelCommentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertComment(comment: ReelCommentEntity)

    @Query("DELETE FROM reel_comments WHERE id = :commentId")
    suspend fun deleteCommentById(commentId: String)

    @Query("UPDATE reels SET commentsCount = MAX(0, commentsCount + :delta), updatedAt = :updatedAt WHERE id = :reelId")
    suspend fun adjustCommentsCount(reelId: String, delta: Long, updatedAt: Long)

    @Transaction
    suspend fun addCommentAndIncrement(comment: ReelCommentEntity, now: Long) {
        insertComment(comment)
        adjustCommentsCount(comment.reelId, 1L, now)
    }

    @Transaction
    suspend fun deleteCommentAndDecrement(reelId: String, commentId: String, now: Long) {
        deleteCommentById(commentId)
        adjustCommentsCount(reelId, -1L, now)
    }

    @Query("UPDATE reels SET sharesCount = sharesCount + 1, updatedAt = :updatedAt WHERE id = :reelId")
    suspend fun incrementSharesCount(reelId: String, updatedAt: Long)

    // --- Banking, Savings, Loans & Ads ---

    @Query("SELECT * FROM bank_accounts WHERE accountId = :accountId LIMIT 1")
    fun observeBankAccount(accountId: String): Flow<BankAccountEntity?>

    @Query("SELECT * FROM bank_accounts WHERE accountId = :accountId LIMIT 1")
    suspend fun getBankAccount(accountId: String): BankAccountEntity?

    @Query("SELECT COUNT(*) FROM bank_accounts")
    suspend fun countBankAccounts(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBankAccount(account: BankAccountEntity)

    @Query("UPDATE bank_accounts SET balance = balance + :delta, updatedAt = :updatedAt WHERE accountId = :accountId")
    suspend fun adjustBankBalance(accountId: String, delta: Double, updatedAt: Long)

    @Query("UPDATE bank_accounts SET cardFrozen = :frozen, updatedAt = :updatedAt WHERE accountId = :accountId")
    suspend fun setCardFrozen(accountId: String, frozen: Boolean, updatedAt: Long)

    @Query("UPDATE bank_accounts SET monthlySpendLimit = :limit, updatedAt = :updatedAt WHERE accountId = :accountId")
    suspend fun setCardSpendLimit(accountId: String, limit: Double, updatedAt: Long)

    @Query("SELECT * FROM bank_transactions ORDER BY createdAt DESC LIMIT 50")
    fun observeTransactions(): Flow<List<BankTransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: BankTransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(transactions: List<BankTransactionEntity>)

    @Transaction
    suspend fun executeBankDeltaAndRecord(
        accountId: String,
        delta: Double,
        transaction: BankTransactionEntity
    ) {
        adjustBankBalance(accountId, delta, transaction.createdAt)
        insertTransaction(transaction)
    }

    @Query("SELECT * FROM savings_vaults ORDER BY updatedAt DESC")
    fun observeSavingsVaults(): Flow<List<SavingsVaultEntity>>

    @Query("SELECT * FROM savings_vaults WHERE id = :vaultId LIMIT 1")
    suspend fun getSavingsVault(vaultId: String): SavingsVaultEntity?

    @Query("SELECT COUNT(*) FROM savings_vaults")
    suspend fun countSavingsVaults(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavingsVault(vault: SavingsVaultEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavingsVaults(vaults: List<SavingsVaultEntity>)

    @Query("UPDATE savings_vaults SET savedAmount = savedAmount + :delta, updatedAt = :updatedAt WHERE id = :vaultId")
    suspend fun adjustVaultBalance(vaultId: String, delta: Double, updatedAt: Long)

    @Transaction
    suspend fun transferBetweenBankAndVault(
        accountId: String,
        vaultId: String,
        vaultDelta: Double,
        transaction: BankTransactionEntity
    ) {
        adjustBankBalance(accountId, -vaultDelta, transaction.createdAt)
        adjustVaultBalance(vaultId, vaultDelta, transaction.createdAt)
        insertTransaction(transaction)
    }

    @Query("SELECT * FROM loans ORDER BY createdAt DESC")
    fun observeLoans(): Flow<List<LoanEntity>>

    @Query("SELECT * FROM loans WHERE id = :loanId LIMIT 1")
    suspend fun getLoan(loanId: String): LoanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLoan(loan: LoanEntity)

    @Transaction
    suspend fun disburseLoan(
        accountId: String,
        loan: LoanEntity,
        transaction: BankTransactionEntity
    ) {
        upsertLoan(loan)
        adjustBankBalance(accountId, loan.principalAmount, transaction.createdAt)
        insertTransaction(transaction)
    }

    @Transaction
    suspend fun repayLoan(
        accountId: String,
        loanId: String,
        paymentAmount: Double,
        newRemaining: Double,
        newStatus: String,
        transaction: BankTransactionEntity
    ) {
        val existing = getLoan(loanId) ?: return
        upsertLoan(
            existing.copy(
                remainingAmount = newRemaining,
                status = newStatus,
                updatedAt = transaction.createdAt
            )
        )
        adjustBankBalance(accountId, -paymentAmount, transaction.createdAt)
        insertTransaction(transaction)
    }

    @Query("SELECT * FROM ad_campaigns ORDER BY createdAt DESC")
    fun observeAdCampaigns(): Flow<List<AdCampaignEntity>>

    @Query("SELECT * FROM ad_campaigns WHERE id = :campaignId LIMIT 1")
    suspend fun getAdCampaign(campaignId: String): AdCampaignEntity?

    @Query("SELECT COUNT(*) FROM ad_campaigns")
    suspend fun countAdCampaigns(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAdCampaign(campaign: AdCampaignEntity)

    @Transaction
    suspend fun launchAdCampaign(
        accountId: String,
        campaign: AdCampaignEntity,
        transaction: BankTransactionEntity
    ) {
        upsertAdCampaign(campaign)
        adjustBankBalance(accountId, -campaign.totalBudget, transaction.createdAt)
        insertTransaction(transaction)
    }
}
