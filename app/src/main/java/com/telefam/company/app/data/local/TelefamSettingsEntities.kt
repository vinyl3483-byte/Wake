package com.telefam.company.app.data.local

import androidx.annotation.Keep
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

@Keep
@Serializable
data class PrivacySettingsModel(
    val whoCanScreenshot: String = "ANYONE",
    val lastSeen: String = "ANYONE",
    val onlineIndicators: String = "ANYONE",
    val typingIndicators: String = "ANYONE",
    val deliveryStatus: Boolean = true,
    val readReceipt: Boolean = true,
    val forwardMessage: String = "ANYONE",
    val copyMessages: String = "ANYONE",
    val saveMedia: String = "ANYONE",
    val messageRequest: Boolean = true,
    val callPermission: String = "ANYONE",
    val pendingSync: Boolean = false,
    val updatedAtEpochSec: Long = 0L
)

@Keep
@Serializable
data class QueuedAppearancePayload(
    val themeMode: String = "SYSTEM",
    val themePresetId: String = "classic_telefam",
    val bubbleStyleId: String = "crimson_classic"
)

@Entity(tableName = "user_privacy_settings")
data class UserPrivacySettingsEntity(
    @PrimaryKey val userId: String,
    val encryptedJsonPayload: String,
    val pendingSync: Boolean = false,
    val updatedAtEpochSec: Long = 0L
)

@Entity(tableName = "pending_settings_ops")
data class PendingSettingsOpEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val userId: String,
    val opType: String,
    val encryptedPayload: String,
    val createdAtEpochSec: Long,
    val retryCount: Int = 0
)

@Dao
interface TelefamSettingsDao {
    @Query("SELECT * FROM user_privacy_settings WHERE userId = :userId LIMIT 1")
    fun observePrivacySettings(userId: String): Flow<UserPrivacySettingsEntity?>

    @Query("SELECT * FROM user_privacy_settings WHERE userId = :userId LIMIT 1")
    suspend fun getPrivacySettings(userId: String): UserPrivacySettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPrivacySettings(entity: UserPrivacySettingsEntity)

    @Query("DELETE FROM user_privacy_settings WHERE userId = :userId")
    suspend fun deletePrivacySettings(userId: String)

    @Insert
    suspend fun enqueueSettingsOp(op: PendingSettingsOpEntity): Long

    @Query("SELECT * FROM pending_settings_ops WHERE userId = :userId ORDER BY id ASC")
    suspend fun getPendingSettingsOps(userId: String): List<PendingSettingsOpEntity>

    @Query("DELETE FROM pending_settings_ops WHERE id = :id")
    suspend fun deleteSettingsOp(id: Long)

    @Query("DELETE FROM pending_settings_ops WHERE userId = :userId AND opType = :opType")
    suspend fun deletePendingOpsByType(userId: String, opType: String)

    @Query("DELETE FROM pending_settings_ops WHERE userId = :userId")
    suspend fun deleteAllPendingSettingsOps(userId: String)

    @Query("UPDATE pending_settings_ops SET retryCount = retryCount + 1 WHERE id = :id")
    suspend fun incrementSettingsRetry(id: Long)
}
