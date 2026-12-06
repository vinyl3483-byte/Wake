package com.telefam.company.app.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "chat_conversations")
data class ChatConversationEntity(
    @PrimaryKey val id: String, // "$ownerUserId|$peerUserId"
    val ownerUserId: String,
    val peerUserId: String,
    val displayName: String,
    val nickname: String = "",
    val username: String,
    val avatarMediaId: String? = null,
    val avatarLocalFile: String = "",
    val encryptedLastPreviewBlob: ByteArray,
    val lastMessageEpochSec: Long = 0L,
    val lastMessageOutgoing: Boolean = false,
    val lastMessageState: String = "SENT",
    val unreadCount: Int = 0,
    val mutedUntilEpochSec: Long = 0L,
    val disappearingSeconds: Long = 0L,
    val lastSeenLabel: String = "last seen recently",
    val safetyNumberDigits: String = "",
    val safetyNumberVerified: Boolean = false,
    val pinnedMessageId: String? = null,
    val pinnedMessagePreview: String = "",
    val peerAllowsScreenshot: Boolean = true,
    val peerAllowsCopy: Boolean = true,
    val peerAllowsForward: Boolean = true,
    val isArchived: Boolean = false,
    val isLocked: Boolean = false,
    val requestStatus: String = "ACCEPTED",
    val clearedBeforeEpochSec: Long = 0L
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey val messageId: String,
    val ownerUserId: String,
    val peerUserId: String,
    val clientMsgId: String,
    val isOutgoing: Boolean,
    val messageType: String, // TEXT, STICKER, GIF, CLIP, EMOJI
    val encryptedPayloadBlob: ByteArray,
    val replyToMessageId: String? = null,
    val deliveryState: String = "SENT", // PENDING_OFFLINE, SENT, DELIVERED, READ
    val disappearingSeconds: Long = 0L,
    val expiresAtEpochSec: Long? = null,
    val createdAtEpochSec: Long,
    val reactionsJson: String = "{}",
    val isEdited: Boolean = false,
    val isPinned: Boolean = false
)

@Entity(tableName = "signal_key_records")
data class SignalKeyRecordEntity(
    @PrimaryKey val recordId: String, // "$ownerUserId|$category|$keyName"
    val ownerUserId: String,
    val category: String, // META, PREKEY, SIGNED_PREKEY, KYBER_PREKEY, SESSION, IDENTITY, SENDER_KEY
    val keyName: String,
    val encryptedBlob: ByteArray,
    val updatedAtEpochSec: Long
)

@Entity(tableName = "cached_stickers")
data class CachedStickerEntity(
    @PrimaryKey val cacheKey: String, // "$stickerType|$stickerId"
    val stickerId: String,
    val stickerType: String, // stickers, gifs, clips, emojis
    val title: String,
    val mediaUrl: String,
    val previewUrl: String,
    val width: Int,
    val height: Int,
    val tagsJoined: String = "",
    val localVaultFile: String = "",
    val cachedAtEpochSec: Long
)

@Entity(tableName = "pending_chat_ops")
data class PendingChatOpEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ownerUserId: String,
    val peerUserId: String,
    val opType: String, // SEND_MESSAGE, SEND_RECEIPT, UPDATE_CHAT_SETTINGS, UPLOAD_KEY_BACKUP, UPLOAD_SIGNAL_BUNDLE
    val encryptedPayload: ByteArray,
    val createdAtEpochSec: Long,
    val retryCount: Int = 0
)

@Dao
interface TelefamChatDao {

    @Query("SELECT * FROM chat_conversations WHERE ownerUserId = :ownerUserId ORDER BY lastMessageEpochSec DESC")
    fun observeConversations(ownerUserId: String): Flow<List<ChatConversationEntity>>

    @Query("SELECT * FROM chat_conversations WHERE id = :id LIMIT 1")
    suspend fun getConversation(id: String): ChatConversationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversation(entity: ChatConversationEntity)

    @Query("UPDATE chat_conversations SET unreadCount = 0 WHERE id = :id")
    suspend fun clearUnreadCount(id: String)

    @Query("UPDATE chat_conversations SET mutedUntilEpochSec = :mutedUntil, disappearingSeconds = :disappearingSec WHERE id = :id")
    suspend fun updateConversationSettings(id: String, mutedUntil: Long, disappearingSec: Long)

    @Query("UPDATE chat_conversations SET safetyNumberDigits = :digits, safetyNumberVerified = :verified WHERE id = :id")
    suspend fun updateSafetyVerification(id: String, digits: String, verified: Boolean)

    @Query("UPDATE chat_conversations SET pinnedMessageId = :pinnedMsgId, pinnedMessagePreview = :pinnedPreview WHERE id = :id")
    suspend fun updateConversationPin(id: String, pinnedMsgId: String?, pinnedPreview: String)

    @Query("UPDATE chat_conversations SET peerAllowsScreenshot = :allowScreenshot, peerAllowsCopy = :allowCopy, peerAllowsForward = :allowForward WHERE id = :id")
    suspend fun updateConversationPeerPrivacy(id: String, allowScreenshot: Boolean, allowCopy: Boolean, allowForward: Boolean)

    @Query("SELECT * FROM chat_conversations WHERE ownerUserId = :ownerUserId AND isLocked = 1")
    suspend fun getLockedConversations(ownerUserId: String): List<ChatConversationEntity>

    @Query(
        """
        UPDATE chat_conversations
        SET isArchived = :archived,
            isLocked = CASE WHEN :archived = 1 THEN 0 ELSE isLocked END
        WHERE id = :id
        """
    )
    suspend fun updateConversationArchive(id: String, archived: Boolean)

    @Query(
        """
        UPDATE chat_conversations
        SET isLocked = :locked,
            isArchived = CASE WHEN :locked = 1 THEN 0 ELSE isArchived END
        WHERE id = :id
        """
    )
    suspend fun updateConversationLock(id: String, locked: Boolean)

    @Query("UPDATE chat_conversations SET requestStatus = :requestStatus WHERE id = :id")
    suspend fun updateConversationRequestStatus(id: String, requestStatus: String)

    @Query("DELETE FROM chat_conversations WHERE ownerUserId = :ownerUserId AND isLocked = 1")
    suspend fun deleteLockedConversations(ownerUserId: String)

    @Query("DELETE FROM chat_conversations WHERE id = :id")
    suspend fun deleteConversation(id: String)

    @Query("DELETE FROM chat_conversations WHERE ownerUserId = :ownerUserId")
    suspend fun deleteAllConversationsForOwner(ownerUserId: String)

    @Query(
        """
        SELECT * FROM chat_messages
        WHERE ownerUserId = :ownerUserId AND peerUserId = :peerUserId
          AND (expiresAtEpochSec IS NULL OR expiresAtEpochSec > :nowSec)
        ORDER BY createdAtEpochSec ASC, messageId ASC
        """
    )
    fun observeMessages(ownerUserId: String, peerUserId: String, nowSec: Long): Flow<List<ChatMessageEntity>>

    @Query(
        """
        SELECT * FROM chat_messages
        WHERE ownerUserId = :ownerUserId AND peerUserId = :peerUserId
          AND (expiresAtEpochSec IS NULL OR expiresAtEpochSec > :nowSec)
        ORDER BY createdAtEpochSec ASC, messageId ASC
        """
    )
    suspend fun getMessagesList(ownerUserId: String, peerUserId: String, nowSec: Long): List<ChatMessageEntity>

    @Query("SELECT * FROM chat_messages WHERE ownerUserId = :ownerUserId AND clientMsgId = :clientMsgId LIMIT 1")
    suspend fun getMessageByClientId(ownerUserId: String, clientMsgId: String): ChatMessageEntity?

    @Query("SELECT * FROM chat_messages WHERE messageId = :messageId LIMIT 1")
    suspend fun getMessageById(messageId: String): ChatMessageEntity?

    @Query("SELECT * FROM chat_messages WHERE ownerUserId = :ownerUserId AND (messageId = :idOrClient OR clientMsgId = :idOrClient) LIMIT 1")
    suspend fun getMessageByIdOrClientId(ownerUserId: String, idOrClient: String): ChatMessageEntity?

    @Query(
        """
        SELECT * FROM chat_messages
        WHERE ownerUserId = :ownerUserId AND peerUserId = :peerUserId
          AND (expiresAtEpochSec IS NULL OR expiresAtEpochSec > :nowSec)
        ORDER BY createdAtEpochSec DESC, messageId DESC
        LIMIT 1
        """
    )
    suspend fun getLatestMessageForPeer(ownerUserId: String, peerUserId: String, nowSec: Long): ChatMessageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(entity: ChatMessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessages(entities: List<ChatMessageEntity>)

    @Query("UPDATE chat_messages SET isPinned = 0 WHERE ownerUserId = :ownerUserId AND peerUserId = :peerUserId")
    suspend fun clearAllPinsInConversation(ownerUserId: String, peerUserId: String)

    @Query("DELETE FROM chat_messages WHERE messageId = :messageId")
    suspend fun deleteMessageById(messageId: String)

    @Query("DELETE FROM chat_messages WHERE ownerUserId = :ownerUserId AND clientMsgId = :clientMsgId AND messageId != :canonicalMessageId")
    suspend fun deleteDuplicateClientMessage(ownerUserId: String, clientMsgId: String, canonicalMessageId: String)

    @Query("UPDATE chat_messages SET deliveryState = :state WHERE messageId IN (:messageIds)")
    suspend fun updateMessagesDeliveryState(messageIds: List<String>, state: String)

    @Query("DELETE FROM chat_messages WHERE expiresAtEpochSec IS NOT NULL AND expiresAtEpochSec <= :nowSec")
    suspend fun purgeExpiredMessages(nowSec: Long)

    @Query("DELETE FROM chat_messages WHERE ownerUserId = :ownerUserId AND peerUserId = :peerUserId")
    suspend fun deleteMessagesForPeer(ownerUserId: String, peerUserId: String)

    @Query("DELETE FROM chat_messages WHERE ownerUserId = :ownerUserId")
    suspend fun deleteAllMessagesForOwner(ownerUserId: String)

    // Signal Protocol encrypted record store
    @Query("SELECT * FROM signal_key_records WHERE ownerUserId = :ownerUserId AND category = :category AND keyName = :keyName LIMIT 1")
    suspend fun getSignalRecord(ownerUserId: String, category: String, keyName: String): SignalKeyRecordEntity?

    @Query("SELECT * FROM signal_key_records WHERE ownerUserId = :ownerUserId AND category = :category")
    suspend fun getSignalRecordsByCategory(ownerUserId: String, category: String): List<SignalKeyRecordEntity>

    @Query("SELECT * FROM signal_key_records WHERE ownerUserId = :ownerUserId")
    suspend fun getAllSignalRecordsForOwner(ownerUserId: String): List<SignalKeyRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSignalRecord(entity: SignalKeyRecordEntity)

    @Query("DELETE FROM signal_key_records WHERE ownerUserId = :ownerUserId AND category = :category AND keyName = :keyName")
    suspend fun deleteSignalRecord(ownerUserId: String, category: String, keyName: String)

    @Query("DELETE FROM signal_key_records WHERE ownerUserId = :ownerUserId AND category = :category AND keyName LIKE :prefix")
    suspend fun deleteSignalRecordsByPrefix(ownerUserId: String, category: String, prefix: String)

    @Query("DELETE FROM signal_key_records WHERE ownerUserId = :ownerUserId")
    suspend fun deleteAllSignalRecordsForOwner(ownerUserId: String)

    // Sticker cache
    @Query("SELECT * FROM cached_stickers WHERE stickerType = :stickerType ORDER BY cachedAtEpochSec DESC LIMIT :limit")
    suspend fun getCachedStickers(stickerType: String, limit: Int): List<CachedStickerEntity>

    @Query(
        """
        SELECT * FROM cached_stickers
        WHERE stickerType = :stickerType
          AND (LOWER(title) LIKE '%' || LOWER(:query) || '%' OR LOWER(tagsJoined) LIKE '%' || LOWER(:query) || '%')
        ORDER BY cachedAtEpochSec DESC
        LIMIT :limit
        """
    )
    suspend fun searchCachedStickers(stickerType: String, query: String, limit: Int): List<CachedStickerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedStickers(items: List<CachedStickerEntity>)

    // Pending offline ops
    @Insert
    suspend fun enqueuePendingChatOp(op: PendingChatOpEntity): Long

    @Query("SELECT * FROM pending_chat_ops WHERE ownerUserId = :ownerUserId ORDER BY id ASC")
    suspend fun getPendingChatOps(ownerUserId: String): List<PendingChatOpEntity>

    @Query("DELETE FROM pending_chat_ops WHERE id = :id")
    suspend fun deletePendingChatOp(id: Long)

    @Query("UPDATE pending_chat_ops SET retryCount = retryCount + 1 WHERE id = :id")
    suspend fun incrementPendingChatOpRetry(id: Long)

    @Query("DELETE FROM pending_chat_ops WHERE ownerUserId = :ownerUserId AND peerUserId = :peerUserId")
    suspend fun deletePendingChatOpsForPeer(ownerUserId: String, peerUserId: String)

    @Query("DELETE FROM pending_chat_ops WHERE ownerUserId = :ownerUserId")
    suspend fun deleteAllPendingChatOps(ownerUserId: String)
}
