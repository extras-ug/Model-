package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserProfileEntity::class,
        ReelEntity::class,
        ReelCommentEntity::class,
        LikedReelEntity::class,
        SavedReelEntity::class,
        FollowingCreatorEntity::class,
        BankAccountEntity::class,
        BankTransactionEntity::class,
        SavingsVaultEntity::class,
        LoanEntity::class,
        AdCampaignEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun vibeReelDao(): VibeReelDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "vibereel_local_db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
