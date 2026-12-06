package com.telefam.company.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        OwnerProfileEntity::class,
        PendingSyncEntity::class,
        CachedContactEntity::class,
        PendingContactOpEntity::class,
        UserPrivacySettingsEntity::class,
        PendingSettingsOpEntity::class,
        ChatConversationEntity::class,
        ChatMessageEntity::class,
        SignalKeyRecordEntity::class,
        CachedStickerEntity::class,
        PendingChatOpEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class TelefamDatabase : RoomDatabase() {

    abstract fun profileDao(): TelefamProfileDao
    abstract fun contactsDao(): TelefamContactsDao
    abstract fun settingsDao(): TelefamSettingsDao
    abstract fun chatDao(): TelefamChatDao

    companion object {
        @Volatile
        private var INSTANCE: TelefamDatabase? = null

        fun getInstance(context: Context): TelefamDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TelefamDatabase::class.java,
                    "telefam_offline_cache.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
