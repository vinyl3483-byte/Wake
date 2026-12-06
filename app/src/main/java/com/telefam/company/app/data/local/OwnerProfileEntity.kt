package com.telefam.company.app.data.local

import androidx.annotation.Keep
import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Keep
@Serializable
data class OwnerProfilePayload(
    val userId: String,
    val displayName: String,
    val username: String,
    val bio: String = "",
    val countryCode: String = "KE",
    val countryTrustedByPhone: Boolean = false,
    val gender: String = "UNSPECIFIED",
    val avatarMediaId: String? = null,
    val backgroundMediaIds: List<String> = emptyList(),
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val updatedAtEpochSec: Long = 0L
)

@Keep
@Entity(tableName = "owner_profiles")
data class OwnerProfileEntity(
    @PrimaryKey val userId: String,
    val encryptedJsonPayload: String,
    val avatarLocalFile: String = "",
    val backgroundLocalFilesJson: String = "[]",
    val pendingSync: Boolean = false,
    val updatedAtEpochSec: Long = 0L,
    val lastSyncedAtEpochSec: Long = 0L
)

@Keep
@Entity(tableName = "pending_sync_ops")
data class PendingSyncEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val userId: String,
    val opType: String,
    val encryptedPayload: String,
    val createdAtEpochSec: Long,
    val retryCount: Int = 0
)
