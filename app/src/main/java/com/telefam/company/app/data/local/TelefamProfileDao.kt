package com.telefam.company.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TelefamProfileDao {

    @Query("SELECT * FROM owner_profiles WHERE userId = :userId LIMIT 1")
    fun observeProfile(userId: String): Flow<OwnerProfileEntity?>

    @Query("SELECT * FROM owner_profiles WHERE userId = :userId LIMIT 1")
    suspend fun getProfile(userId: String): OwnerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(entity: OwnerProfileEntity)

    @Query("DELETE FROM owner_profiles WHERE userId = :userId")
    suspend fun deleteProfile(userId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueSyncOp(op: PendingSyncEntity): Long

    @Query("SELECT * FROM pending_sync_ops WHERE userId = :userId ORDER BY id ASC")
    suspend fun getPendingOps(userId: String): List<PendingSyncEntity>

    @Query("DELETE FROM pending_sync_ops WHERE id = :id")
    suspend fun deleteSyncOp(id: Long)

    @Query("DELETE FROM pending_sync_ops WHERE userId = :userId AND opType = :opType")
    suspend fun deletePendingByType(userId: String, opType: String)

    @Query("DELETE FROM pending_sync_ops WHERE userId = :userId")
    suspend fun deleteAllPendingForUser(userId: String)

    @Query("UPDATE pending_sync_ops SET retryCount = retryCount + 1 WHERE id = :id")
    suspend fun incrementRetry(id: Long)
}
