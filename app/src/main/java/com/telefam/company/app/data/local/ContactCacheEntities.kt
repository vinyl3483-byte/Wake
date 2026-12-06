package com.telefam.company.app.data.local

import androidx.annotation.Keep
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

@Keep
@Serializable
data class CachedContactPayload(
    val userId: String,
    val displayName: String,
    val nickname: String = "",
    val username: String,
    val bio: String = "",
    val countryCode: String = "KE",
    val gender: String = "UNSPECIFIED",
    val avatarMediaId: String? = null,
    val backgroundMediaIds: List<String> = emptyList(),
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val subscribersCount: Long = 0L,
    val relationship: String = "FOLLOW",
    val isFollowing: Boolean = false,
    val followsYou: Boolean = false,
    val isBlocked: Boolean = false,
    val updatedAtEpochSec: Long = 0L
)

@Keep
@Entity(
    tableName = "cached_contacts",
    primaryKeys = ["ownerUserId", "targetUserId"]
)
data class CachedContactEntity(
    val ownerUserId: String,
    val targetUserId: String,
    val encryptedJsonPayload: String,
    val avatarLocalFile: String = "",
    val backgroundLocalFilesJson: String = "[]",
    val isBlocked: Boolean = false,
    val updatedAtEpochSec: Long = 0L
)

@Keep
@Entity(tableName = "pending_contact_ops")
data class PendingContactOpEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ownerUserId: String,
    val targetUserId: String,
    val opType: String,
    val encryptedPayload: String,
    val createdAtEpochSec: Long,
    val retryCount: Int = 0
)

@Dao
interface TelefamContactsDao {

    @Query("SELECT * FROM cached_contacts WHERE ownerUserId = :ownerUserId AND isBlocked = 0 ORDER BY targetUserId ASC")
    fun observeActiveContacts(ownerUserId: String): Flow<List<CachedContactEntity>>

    @Query("SELECT * FROM cached_contacts WHERE ownerUserId = :ownerUserId AND isBlocked = 0")
    suspend fun getActiveContacts(ownerUserId: String): List<CachedContactEntity>

    @Query("SELECT * FROM cached_contacts WHERE ownerUserId = :ownerUserId AND targetUserId = :targetUserId LIMIT 1")
    fun observeContact(ownerUserId: String, targetUserId: String): Flow<CachedContactEntity?>

    @Query("SELECT * FROM cached_contacts WHERE ownerUserId = :ownerUserId AND targetUserId = :targetUserId LIMIT 1")
    suspend fun getContact(ownerUserId: String, targetUserId: String): CachedContactEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContact(entity: CachedContactEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContacts(entities: List<CachedContactEntity>)

    @Query("DELETE FROM cached_contacts WHERE ownerUserId = :ownerUserId")
    suspend fun deleteAllContactsForOwner(ownerUserId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueContactOp(op: PendingContactOpEntity): Long

    @Query("SELECT * FROM pending_contact_ops WHERE ownerUserId = :ownerUserId ORDER BY id ASC")
    suspend fun getPendingContactOps(ownerUserId: String): List<PendingContactOpEntity>

    @Query("DELETE FROM pending_contact_ops WHERE id = :id")
    suspend fun deleteContactOp(id: Long)

    @Query("DELETE FROM pending_contact_ops WHERE ownerUserId = :ownerUserId AND targetUserId = :targetUserId AND opType IN (:opTypes)")
    suspend fun deletePendingOpsForTarget(ownerUserId: String, targetUserId: String, opTypes: List<String>)

    @Query("DELETE FROM pending_contact_ops WHERE ownerUserId = :ownerUserId")
    suspend fun deleteAllContactOpsForOwner(ownerUserId: String)

    @Query("UPDATE pending_contact_ops SET retryCount = retryCount + 1 WHERE id = :id")
    suspend fun incrementContactOpRetry(id: Long)
}
