package com.telefam.company.app.chat

import android.content.Context
import com.telefam.company.app.BuildConfig
import com.telefam.company.app.data.local.ChatConversationEntity
import com.telefam.company.app.data.local.ChatMessageEntity
import com.telefam.company.app.data.local.PendingChatOpEntity
import com.telefam.company.app.data.local.PrivacySettingsModel
import com.telefam.company.app.data.local.TelefamChatDao
import com.telefam.company.app.data.local.TelefamContact
import com.telefam.company.app.data.local.TelefamDatabase
import com.telefam.company.app.e2ee.EncryptedEnvelope
import com.telefam.company.app.e2ee.TelefamE2eePayload
import com.telefam.company.app.e2ee.TelefamSignalSessionManager
import com.telefam.company.app.nativecore.TelefamNativeEngine
import com.telefam.company.app.network.RemoteEncryptedMessageDto
import com.telefam.company.app.network.SendEncryptedMessagePayload
import com.telefam.company.app.network.TelefamAuthApiClient
import com.telefam.company.app.network.WsChatFrameDto
import com.telefam.company.app.stickers.StickerAtlasItem
import com.telefam.company.app.stickers.TelefamStickerRepository
import com.telefam.company.app.sync.ProfileSyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

data class ChatConversationUi(
    val peerUserId: String,
    val displayName: String,
    val nickname: String = "",
    val username: String = "",
    val avatarMediaId: String? = null,
    val avatarLocalFile: String = "",
    val lastPreview: String = "",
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
    val requestStatus: String = "ACCEPTED"
) {
    val effectiveName: String get() = nickname.ifBlank { displayName }.ifBlank { username }
    val isMuted: Boolean get() = mutedUntilEpochSec > (System.currentTimeMillis() / 1000L)
}

data class ChatMessageUi(
    val messageId: String,
    val clientMsgId: String,
    val peerUserId: String,
    val isOutgoing: Boolean,
    val messageType: String,
    val text: String = "",
    val mediaUrl: String = "",
    val previewUrl: String = "",
    val mediaTitle: String = "",
    val width: Int = 256,
    val height: Int = 256,
    val replyToMessageId: String? = null,
    val replySenderName: String? = null,
    val replyPreview: String? = null,
    val deliveryState: String = "SENT",
    val disappearingSeconds: Long = 0L,
    val expiresAtEpochSec: Long? = null,
    val createdAtEpochSec: Long = 0L,
    val reactions: Map<String, List<String>> = emptyMap(),
    val isEdited: Boolean = false,
    val isPinned: Boolean = false
)

@Serializable
private data class QueuedSendMessageOp(
    val clientMsgId: String,
    val peerUserId: String,
    val payloadJson: String,
    val replyToMessageId: String? = null,
    val disappearingSeconds: Long = 0L
)

@Serializable
private data class QueuedReceiptOp(
    val peerUserId: String,
    val messageIds: List<String>,
    val state: String
)

@Serializable
private data class QueuedChatSettingsOp(
    val peerUserId: String,
    val mutedUntilEpochSec: Long,
    val disappearingSeconds: Long
)

@Serializable
private data class QueuedDeleteMessageOp(
    val peerUserId: String,
    val messageId: String
)

@Serializable
private data class QueuedFolderStateOp(
    val peerUserId: String,
    val isArchived: Boolean? = null,
    val isLocked: Boolean? = null,
    val requestStatus: String? = null
)

class TelefamChatRepository(
    context: Context,
    private val apiClient: TelefamAuthApiClient,
    private val db: TelefamDatabase = TelefamDatabase.getInstance(context)
) {
    private val appContext = context.applicationContext
    private val chatDao: TelefamChatDao = db.chatDao()
    val signalManager = TelefamSignalSessionManager(chatDao, apiClient)
    val stickerRepository = TelefamStickerRepository(appContext, chatDao)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val chatScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val wsOutgoing = MutableSharedFlow<WsChatFrameDto>(extraBufferCapacity = 32)
    private var realtimeJob: Job? = null

    @Volatile
    var activeChatPeerId: String? = null

    @Volatile
    var currentPrivacySettings: PrivacySettingsModel = PrivacySettingsModel()

    init {
        signalManager.onPeerIdentityRotated = { ownerId, peerId ->
            chatScope.launch {
                val id = convId(ownerId, peerId)
                val existing = chatDao.getConversation(id)
                if (existing != null) {
                    chatDao.updateSafetyVerification(id, existing.safetyNumberDigits, false)
                }
            }
        }
    }

    fun observeConversations(ownerUserId: String): Flow<List<ChatConversationUi>> =
        chatDao.observeConversations(ownerUserId).map { list ->
            list.filter { !it.requestStatus.equals("DECLINED", ignoreCase = true) }
                .map { entity ->
                    val previewBytes = TelefamNativeEngine.nativeDecryptBlob("conv:${entity.id}", entity.encryptedLastPreviewBlob)
                    val preview = previewBytes?.decodeToString().orEmpty()
                    ChatConversationUi(
                        peerUserId = entity.peerUserId,
                        displayName = entity.displayName,
                        nickname = entity.nickname,
                        username = entity.username,
                        avatarMediaId = entity.avatarMediaId,
                        avatarLocalFile = entity.avatarLocalFile,
                        lastPreview = preview,
                        lastMessageEpochSec = entity.lastMessageEpochSec,
                        lastMessageOutgoing = entity.lastMessageOutgoing,
                        lastMessageState = entity.lastMessageState,
                        unreadCount = entity.unreadCount,
                        mutedUntilEpochSec = entity.mutedUntilEpochSec,
                        disappearingSeconds = entity.disappearingSeconds,
                        lastSeenLabel = entity.lastSeenLabel,
                        safetyNumberDigits = entity.safetyNumberDigits,
                        safetyNumberVerified = entity.safetyNumberVerified,
                        pinnedMessageId = entity.pinnedMessageId,
                        pinnedMessagePreview = entity.pinnedMessagePreview,
                        peerAllowsScreenshot = entity.peerAllowsScreenshot,
                        peerAllowsCopy = entity.peerAllowsCopy,
                        peerAllowsForward = entity.peerAllowsForward,
                        isArchived = entity.isArchived,
                        isLocked = entity.isLocked,
                        requestStatus = entity.requestStatus
                    )
                }
        }

    fun observeMessages(ownerUserId: String, peerUserId: String): Flow<List<ChatMessageUi>> {
        val nowSec = System.currentTimeMillis() / 1000L
        return chatDao.observeMessages(ownerUserId, peerUserId, nowSec).map { list ->
            val currentSec = System.currentTimeMillis() / 1000L
            list.filter { it.expiresAtEpochSec == null || it.expiresAtEpochSec > currentSec }
                .mapNotNull { entity -> entityToUi(entity) }
        }
    }

    suspend fun ensureConversationExists(ownerUserId: String, peer: TelefamContact) = withContext(Dispatchers.IO) {
        val id = convId(ownerUserId, peer.userId)
        val existing = chatDao.getConversation(id)
        if (existing == null) {
            val emptyBlob = TelefamNativeEngine.nativeEncryptBlob("conv:$id", ByteArray(0)) ?: ByteArray(0)
            chatDao.upsertConversation(
                ChatConversationEntity(
                    id = id,
                    ownerUserId = ownerUserId,
                    peerUserId = peer.userId,
                    displayName = peer.displayName,
                    nickname = peer.nickname,
                    username = peer.username,
                    avatarMediaId = peer.avatarMediaId,
                    avatarLocalFile = peer.avatarLocalFile,
                    encryptedLastPreviewBlob = emptyBlob,
                    lastMessageEpochSec = System.currentTimeMillis() / 1000L,
                    lastSeenLabel = "last seen recently"
                )
            )
        } else {
            chatDao.upsertConversation(
                existing.copy(
                    displayName = peer.displayName.ifBlank { existing.displayName },
                    nickname = peer.nickname,
                    username = peer.username.ifBlank { existing.username },
                    avatarMediaId = peer.avatarMediaId ?: existing.avatarMediaId,
                    avatarLocalFile = peer.avatarLocalFile.ifBlank { existing.avatarLocalFile }
                )
            )
        }
    }

    fun startRealtimeSession(ownerUserId: String, accessToken: String) {
        if (ownerUserId.isBlank()) return
        realtimeJob?.cancel()
        realtimeJob = chatScope.launch {
            signalManager.ensureReadyAndSynced(ownerUserId, accessToken)
            launch { stickerRepository.precacheTrendingStickersSilently() }
            if (!apiClient.isConfigured() || accessToken.isBlank()) return@launch

            flushPendingChatOps(ownerUserId, accessToken)
            refreshConversationsFromRemote(ownerUserId, accessToken)

            var backoffMs = 1_500L
            while (isActive) {
                runCatching {
                    apiClient.runChatWebSocketSession(
                        accessToken = accessToken,
                        outgoingFrames = wsOutgoing,
                        onIncomingFrame = { frame ->
                            handleIncomingWsFrame(ownerUserId, accessToken, frame)
                        }
                    )
                }
                delay(backoffMs)
                backoffMs = (backoffMs * 2L).coerceAtMost(30_000L)
            }
        }
    }

    fun stopRealtimeSession() {
        realtimeJob?.cancel()
        realtimeJob = null
        activeChatPeerId = null
    }

    private suspend fun handleIncomingWsFrame(
        ownerUserId: String,
        accessToken: String,
        frame: WsChatFrameDto
    ) {
        when (frame.type) {
            "MESSAGE_NEW" -> {
                val msg = frame.message ?: return
                processRemoteMessageDto(ownerUserId, accessToken, msg, fromRealtime = true)
            }
            "MESSAGE_ACK" -> {
                val msg = frame.message ?: return
                val existingLocal = chatDao.getMessageByClientId(ownerUserId, msg.clientMsgId)
                if (existingLocal != null) {
                    chatDao.deleteDuplicateClientMessage(ownerUserId, msg.clientMsgId, msg.messageId)
                    val updated = existingLocal.copy(
                        messageId = msg.messageId,
                        deliveryState = msg.deliveryState,
                        expiresAtEpochSec = msg.expiresAtEpochSec,
                        createdAtEpochSec = msg.createdAtEpochSec
                    )
                    chatDao.upsertMessage(updated)
                }
            }
            "RECEIPT_UPDATE" -> {
                val ids = frame.messageIds
                val state = frame.deliveryState ?: return
                if (ids.isNotEmpty()) {
                    chatDao.updateMessagesDeliveryState(ids, state)
                    val peerId = frame.peerUserId ?: return
                    val conv = chatDao.getConversation(convId(ownerUserId, peerId))
                    if (conv != null && conv.lastMessageOutgoing) {
                        chatDao.upsertConversation(conv.copy(lastMessageState = state))
                    }
                }
            }
            "PREKEY_LOW" -> {
                signalManager.uploadBundleIfOnline(ownerUserId, accessToken)
            }
            "MESSAGE_DELETED" -> {
                val peerId = frame.peerUserId
                for (delId in frame.messageIds) {
                    val target = chatDao.getMessageByIdOrClientId(ownerUserId, delId)
                    if (target != null) {
                        val effectivePeer = peerId ?: target.peerUserId
                        chatDao.deleteMessageById(target.messageId)
                        val conv = chatDao.getConversation(convId(ownerUserId, effectivePeer))
                        if (conv != null && conv.pinnedMessageId == target.messageId) {
                            chatDao.updateConversationPin(conv.id, null, "")
                        }
                    } else {
                        chatDao.deleteMessageById(delId)
                    }
                }
                if (!peerId.isNullOrBlank()) {
                    recomputeConversationLastPreview(ownerUserId, peerId)
                }
            }
        }
    }

    suspend fun refreshConversationsFromRemote(ownerUserId: String, accessToken: String) = withContext(Dispatchers.IO) {
        chatDao.purgeExpiredMessages(System.currentTimeMillis() / 1000L)
        if (!apiClient.isConfigured() || accessToken.isBlank()) return@withContext
        val resp = apiClient.fetchConversations(accessToken) ?: return@withContext
        for (remote in resp.conversations) {
            val id = convId(ownerUserId, remote.peerUserId)
            val existing = chatDao.getConversation(id)
            var preview = existing?.encryptedLastPreviewBlob?.let {
                TelefamNativeEngine.nativeDecryptBlob("conv:$id", it)?.decodeToString()
            }.orEmpty()
            var lastEpoch = existing?.lastMessageEpochSec ?: 0L
            var lastOutgoing = existing?.lastMessageOutgoing ?: false
            var lastState = existing?.lastMessageState ?: "SENT"

            val lastMsg = remote.lastMessage
            if (lastMsg != null) {
                val decrypted = processRemoteMessageDto(ownerUserId, accessToken, lastMsg, fromRealtime = false)
                if (decrypted != null && decrypted.controlAction.isBlank()) {
                    preview = TelefamNativeEngine.nativeFormatMessagePreview(
                        decrypted.messageType,
                        if (decrypted.messageType == "TEXT") decrypted.text else decrypted.mediaTitle
                    )
                    lastEpoch = lastMsg.createdAtEpochSec
                    lastOutgoing = lastMsg.senderUserId == ownerUserId
                    lastState = lastMsg.deliveryState
                }
            }

            val previewBlob = TelefamNativeEngine.nativeEncryptBlob("conv:$id", preview.encodeToByteArray())
                ?: ByteArray(0)
            chatDao.upsertConversation(
                ChatConversationEntity(
                    id = id,
                    ownerUserId = ownerUserId,
                    peerUserId = remote.peerUserId,
                    displayName = remote.displayName,
                    nickname = remote.nickname,
                    username = remote.username,
                    avatarMediaId = remote.avatarMediaId,
                    avatarLocalFile = existing?.avatarLocalFile.orEmpty(),
                    encryptedLastPreviewBlob = previewBlob,
                    lastMessageEpochSec = lastEpoch,
                    lastMessageOutgoing = lastOutgoing,
                    lastMessageState = lastState,
                    unreadCount = remote.unreadCount,
                    mutedUntilEpochSec = remote.mutedUntilEpochSec,
                    disappearingSeconds = remote.disappearingSeconds,
                    lastSeenLabel = remote.lastSeenLabel,
                    safetyNumberDigits = existing?.safetyNumberDigits.orEmpty(),
                    safetyNumberVerified = existing?.safetyNumberVerified ?: false,
                    pinnedMessageId = existing?.pinnedMessageId,
                    pinnedMessagePreview = existing?.pinnedMessagePreview.orEmpty(),
                    peerAllowsScreenshot = remote.peerAllowsScreenshot,
                    peerAllowsCopy = remote.peerAllowsCopy,
                    peerAllowsForward = remote.peerAllowsForward,
                    isArchived = remote.isArchived,
                    isLocked = remote.isLocked,
                    requestStatus = remote.requestStatus,
                    clearedBeforeEpochSec = existing?.clearedBeforeEpochSec ?: 0L
                )
            )
        }
    }

    suspend fun refreshChatHistory(ownerUserId: String, peerUserId: String, accessToken: String) =
        withContext(Dispatchers.IO) {
            chatDao.purgeExpiredMessages(System.currentTimeMillis() / 1000L)
            if (!apiClient.isConfigured() || accessToken.isBlank()) return@withContext
            val settings = apiClient.fetchChatSettings(accessToken, peerUserId)
            if (settings != null) {
                val id = convId(ownerUserId, peerUserId)
                val existing = chatDao.getConversation(id)
                if (existing != null) {
                    chatDao.upsertConversation(
                        existing.copy(
                            mutedUntilEpochSec = settings.mutedUntilEpochSec,
                            disappearingSeconds = settings.disappearingSeconds,
                            peerAllowsScreenshot = settings.peerAllowsScreenshot,
                            peerAllowsCopy = settings.peerAllowsCopy,
                            peerAllowsForward = settings.peerAllowsForward,
                            isArchived = settings.isArchived,
                            isLocked = settings.isLocked,
                            requestStatus = settings.requestStatus
                        )
                    )
                }
            }
            val paged = apiClient.fetchMessages(accessToken, peerUserId, null, 60) ?: return@withContext
            for (msg in paged.items) {
                processRemoteMessageDto(ownerUserId, accessToken, msg, fromRealtime = false)
            }
        }

    suspend fun sendTextMessage(
        ownerUserId: String,
        peer: TelefamContact,
        accessToken: String,
        rawText: String,
        replyTo: ChatMessageUi? = null,
        disappearingSeconds: Long = 0L
    ): Boolean {
        val cleanText = TelefamNativeEngine.nativeSanitizeMessageText(rawText)
        if (cleanText.isBlank()) return false
        val payload = TelefamE2eePayload(
            messageType = "TEXT",
            text = cleanText,
            replyToMessageId = replyTo?.messageId,
            replySenderName = replyTo?.let { if (it.isOutgoing) "You" else peer.effectiveName },
            replyPreview = replyTo?.let {
                TelefamNativeEngine.nativeFormatMessagePreview(it.messageType, if (it.messageType == "TEXT") it.text else it.mediaTitle)
            },
            sentAtEpochSec = System.currentTimeMillis() / 1000L
        )
        return dispatchOutgoingPayload(ownerUserId, peer, accessToken, payload, disappearingSeconds)
    }

    suspend fun sendStickerItem(
        ownerUserId: String,
        peer: TelefamContact,
        accessToken: String,
        item: StickerAtlasItem,
        replyTo: ChatMessageUi? = null,
        disappearingSeconds: Long = 0L
    ): Boolean {
        val msgType = when (item.type.lowercase()) {
            "gifs" -> "GIF"
            "clips" -> "CLIP"
            "emojis" -> if (item.mediaUrl.isBlank()) "TEXT" else "EMOJI"
            else -> "STICKER"
        }
        val payload = if (msgType == "TEXT") {
            TelefamE2eePayload(
                messageType = "TEXT",
                text = item.emojiChar.ifBlank { item.title },
                replyToMessageId = replyTo?.messageId,
                replySenderName = replyTo?.let { if (it.isOutgoing) "You" else peer.effectiveName },
                replyPreview = replyTo?.text,
                sentAtEpochSec = System.currentTimeMillis() / 1000L
            )
        } else {
            if (!TelefamNativeEngine.nativeValidateStickerMediaUrl(item.mediaUrl)) return false
            chatScope.launch { stickerRepository.cacheStickerBytesEncrypted(item) }
            TelefamE2eePayload(
                messageType = msgType,
                text = "",
                mediaUrl = item.mediaUrl,
                previewUrl = item.previewUrl,
                mediaExt = if (item.mediaUrl.endsWith(".gif", ignoreCase = true)) "gif" else "webp",
                mediaTitle = item.title,
                width = item.width,
                height = item.height,
                replyToMessageId = replyTo?.messageId,
                replySenderName = replyTo?.let { if (it.isOutgoing) "You" else peer.effectiveName },
                replyPreview = replyTo?.let {
                    TelefamNativeEngine.nativeFormatMessagePreview(it.messageType, if (it.messageType == "TEXT") it.text else it.mediaTitle)
                },
                sentAtEpochSec = System.currentTimeMillis() / 1000L
            )
        }
        return dispatchOutgoingPayload(ownerUserId, peer, accessToken, payload, disappearingSeconds)
    }

    private suspend fun dispatchOutgoingPayload(
        ownerUserId: String,
        peer: TelefamContact,
        accessToken: String,
        payload: TelefamE2eePayload,
        disappearingSeconds: Long
    ): Boolean = withContext(Dispatchers.IO) {
        ensureConversationExists(ownerUserId, peer)
        val cleanDisappearing = TelefamNativeEngine.nativeSanitizeDisappearingSeconds(disappearingSeconds)
        val clientMsgId = UUID.randomUUID().toString()
        val nowSec = System.currentTimeMillis() / 1000L
        val expiresAt = if (cleanDisappearing > 0L) nowSec + cleanDisappearing else null

        val plainBytes = json.encodeToString(payload).encodeToByteArray()
        val encBlob = TelefamNativeEngine.nativeEncryptBlob("msg:$ownerUserId:$clientMsgId", plainBytes)
            ?: return@withContext false

        val localEntity = ChatMessageEntity(
            messageId = clientMsgId,
            ownerUserId = ownerUserId,
            peerUserId = peer.userId,
            clientMsgId = clientMsgId,
            isOutgoing = true,
            messageType = payload.messageType,
            encryptedPayloadBlob = encBlob,
            replyToMessageId = payload.replyToMessageId,
            deliveryState = "PENDING_OFFLINE",
            disappearingSeconds = cleanDisappearing,
            expiresAtEpochSec = expiresAt,
            createdAtEpochSec = nowSec
        )
        chatDao.upsertMessage(localEntity)

        val previewStr = TelefamNativeEngine.nativeFormatMessagePreview(
            payload.messageType,
            if (payload.messageType == "TEXT") payload.text else payload.mediaTitle
        )
        updateConversationLastMessage(
            ownerUserId = ownerUserId,
            peerUserId = peer.userId,
            preview = previewStr,
            epochSec = nowSec,
            outgoing = true,
            state = "PENDING_OFFLINE",
            incrementUnread = false
        )

        val envelope = signalManager.encryptForPeer(ownerUserId, peer.userId, accessToken, payload)
        if (envelope == null) {
            enqueueSendMessageOp(ownerUserId, peer.userId, clientMsgId, plainBytes.decodeToString(), payload.replyToMessageId, cleanDisappearing)
            return@withContext true
        }

        if (apiClient.isConfigured() && accessToken.isNotBlank()) {
            val (status, resp) = apiClient.sendEncryptedMessage(
                accessToken = accessToken,
                peerUserId = peer.userId,
                payload = SendEncryptedMessagePayload(
                    clientMsgId = clientMsgId,
                    recipientUserId = peer.userId,
                    ciphertextB64 = envelope.ciphertextB64,
                    ciphertextType = envelope.ciphertextType,
                    senderDeviceId = envelope.senderDeviceId,
                    replyToMessageId = payload.replyToMessageId,
                    disappearingSeconds = cleanDisappearing
                )
            )
            if (status in 200..299 && resp?.ok == true && resp.message != null) {
                val srvMsg = resp.message
                val finalBlob = TelefamNativeEngine.nativeEncryptBlob("msg:$ownerUserId:${srvMsg.messageId}", plainBytes)
                    ?: encBlob
                chatDao.deleteDuplicateClientMessage(ownerUserId, clientMsgId, srvMsg.messageId)
                chatDao.upsertMessage(
                    localEntity.copy(
                        messageId = srvMsg.messageId,
                        encryptedPayloadBlob = finalBlob,
                        deliveryState = srvMsg.deliveryState,
                        expiresAtEpochSec = srvMsg.expiresAtEpochSec,
                        createdAtEpochSec = srvMsg.createdAtEpochSec
                    )
                )
                updateConversationLastMessage(
                    ownerUserId = ownerUserId,
                    peerUserId = peer.userId,
                    preview = previewStr,
                    epochSec = srvMsg.createdAtEpochSec,
                    outgoing = true,
                    state = srvMsg.deliveryState,
                    incrementUnread = false
                )
                return@withContext true
            } else {
                enqueueSendMessageOp(ownerUserId, peer.userId, clientMsgId, plainBytes.decodeToString(), payload.replyToMessageId, cleanDisappearing)
                return@withContext true
            }
        }

        // Debug-only loopback using real second SignalProtocolStore when backend URL is not configured
        if (BuildConfig.DEBUG && TelefamNativeEngine.nativeIsSimulationAvailable()) {
            chatDao.updateMessagesDeliveryState(listOf(clientMsgId), "DELIVERED")
            updateConversationLastMessage(ownerUserId, peer.userId, previewStr, nowSec, true, "DELIVERED", false)

            chatScope.launch {
                delay(650L)
                chatDao.updateMessagesDeliveryState(listOf(clientMsgId), "READ")
                updateConversationLastMessage(ownerUserId, peer.userId, previewStr, nowSec, true, "READ", false)

                val replyEnv = signalManager.debugProcessAndAutoReplyRealSignal(ownerUserId, peer.userId, envelope)
                if (replyEnv != null) {
                    val decReply = signalManager.decryptFromPeer(
                        ownerUserId = ownerUserId,
                        peerUserId = peer.userId,
                        ciphertextType = replyEnv.ciphertextType,
                        ciphertextB64 = replyEnv.ciphertextB64,
                        senderDeviceId = replyEnv.senderDeviceId
                    )
                    if (decReply != null) {
                        storeDecryptedIncomingLocal(
                            ownerUserId = ownerUserId,
                            peerUserId = peer.userId,
                            messageId = UUID.randomUUID().toString(),
                            payload = decReply,
                            disappearingSeconds = cleanDisappearing,
                            createdAtEpochSec = System.currentTimeMillis() / 1000L
                        )
                    }
                }
            }
            return@withContext true
        }

        enqueueSendMessageOp(ownerUserId, peer.userId, clientMsgId, plainBytes.decodeToString(), payload.replyToMessageId, cleanDisappearing)
        true
    }

    private suspend fun storeDecryptedIncomingLocal(
        ownerUserId: String,
        peerUserId: String,
        messageId: String,
        payload: TelefamE2eePayload,
        disappearingSeconds: Long,
        createdAtEpochSec: Long
    ) {
        val plainBytes = json.encodeToString(payload).encodeToByteArray()
        val encBlob = TelefamNativeEngine.nativeEncryptBlob("msg:$ownerUserId:$messageId", plainBytes) ?: return
        val exp = if (disappearingSeconds > 0L) createdAtEpochSec + disappearingSeconds else null
        chatDao.upsertMessage(
            ChatMessageEntity(
                messageId = messageId,
                ownerUserId = ownerUserId,
                peerUserId = peerUserId,
                clientMsgId = messageId,
                isOutgoing = false,
                messageType = payload.messageType,
                encryptedPayloadBlob = encBlob,
                replyToMessageId = payload.replyToMessageId,
                deliveryState = if (activeChatPeerId == peerUserId) "READ" else "DELIVERED",
                disappearingSeconds = disappearingSeconds,
                expiresAtEpochSec = exp,
                createdAtEpochSec = createdAtEpochSec
            )
        )
        ensureConversationForIncomingIfMissing(ownerUserId, peerUserId)
        val preview = TelefamNativeEngine.nativeFormatMessagePreview(
            payload.messageType,
            if (payload.messageType == "TEXT") payload.text else payload.mediaTitle
        )
        updateConversationLastMessage(
            ownerUserId = ownerUserId,
            peerUserId = peerUserId,
            preview = preview,
            epochSec = createdAtEpochSec,
            outgoing = false,
            state = "DELIVERED",
            incrementUnread = activeChatPeerId != peerUserId
        )
    }

    private suspend fun processRemoteMessageDto(
        ownerUserId: String,
        accessToken: String,
        dto: RemoteEncryptedMessageDto,
        fromRealtime: Boolean
    ): TelefamE2eePayload? {
        val existing = chatDao.getMessageById(dto.messageId)
        if (existing != null) {
            if (existing.deliveryState != dto.deliveryState) {
                chatDao.upsertMessage(existing.copy(deliveryState = dto.deliveryState))
            }
            return entityToUi(existing)?.let {
                TelefamE2eePayload(
                    messageType = it.messageType,
                    text = it.text,
                    mediaUrl = it.mediaUrl,
                    previewUrl = it.previewUrl,
                    mediaTitle = it.mediaTitle,
                    width = it.width,
                    height = it.height,
                    replyToMessageId = it.replyToMessageId,
                    replySenderName = it.replySenderName,
                    replyPreview = it.replyPreview,
                    sentAtEpochSec = it.createdAtEpochSec
                )
            }
        }

        val isOutgoing = dto.senderUserId == ownerUserId
        val peerId = if (isOutgoing) dto.recipientUserId else dto.senderUserId

        val localPending = chatDao.getMessageByClientId(ownerUserId, dto.clientMsgId)
        if (localPending != null && isOutgoing) {
            chatDao.deleteDuplicateClientMessage(ownerUserId, dto.clientMsgId, dto.messageId)
            val ui = entityToUi(localPending)
            val plain = json.encodeToString(
                TelefamE2eePayload(
                    messageType = localPending.messageType,
                    text = ui?.text.orEmpty(),
                    mediaUrl = ui?.mediaUrl.orEmpty(),
                    previewUrl = ui?.previewUrl.orEmpty(),
                    mediaTitle = ui?.mediaTitle.orEmpty(),
                    replyToMessageId = localPending.replyToMessageId,
                    sentAtEpochSec = dto.createdAtEpochSec
                )
            ).encodeToByteArray()
            val newBlob = TelefamNativeEngine.nativeEncryptBlob("msg:$ownerUserId:${dto.messageId}", plain)
                ?: localPending.encryptedPayloadBlob
            chatDao.upsertMessage(
                localPending.copy(
                    messageId = dto.messageId,
                    encryptedPayloadBlob = newBlob,
                    deliveryState = dto.deliveryState,
                    expiresAtEpochSec = dto.expiresAtEpochSec,
                    createdAtEpochSec = dto.createdAtEpochSec
                )
            )
            return null
        }

        if (isOutgoing) {
            // Encrypted for recipient on another device; sender cannot decrypt recipient's ciphertext without self-copy
            return null
        }

        val decrypted = signalManager.decryptFromPeer(
            ownerUserId = ownerUserId,
            peerUserId = peerId,
            ciphertextType = dto.ciphertextType,
            ciphertextB64 = dto.ciphertextB64,
            senderDeviceId = dto.senderDeviceId
        ) ?: return null

        if (decrypted.controlAction.isNotBlank()) {
            applyControlPayload(
                ownerUserId = ownerUserId,
                peerUserId = peerId,
                actorUserId = dto.senderUserId,
                payload = decrypted
            )
            return null
        }

        val convEntity = ensureConversationForIncomingIfMissing(ownerUserId, peerId)
        if (convEntity != null && convEntity.clearedBeforeEpochSec > 0L && dto.createdAtEpochSec <= convEntity.clearedBeforeEpochSec) {
            return null
        }

        val plainBytes = json.encodeToString(decrypted).encodeToByteArray()
        val encBlob = TelefamNativeEngine.nativeEncryptBlob("msg:$ownerUserId:${dto.messageId}", plainBytes)
            ?: return decrypted

        chatDao.upsertMessage(
            ChatMessageEntity(
                messageId = dto.messageId,
                ownerUserId = ownerUserId,
                peerUserId = peerId,
                clientMsgId = dto.clientMsgId,
                isOutgoing = false,
                messageType = decrypted.messageType,
                encryptedPayloadBlob = encBlob,
                replyToMessageId = dto.replyToMessageId ?: decrypted.replyToMessageId,
                deliveryState = if (activeChatPeerId == peerId) "READ" else "DELIVERED",
                disappearingSeconds = dto.disappearingSeconds,
                expiresAtEpochSec = dto.expiresAtEpochSec,
                createdAtEpochSec = dto.createdAtEpochSec,
                isEdited = decrypted.isEdited
            )
        )

        if (fromRealtime) {
            val preview = TelefamNativeEngine.nativeFormatMessagePreview(
                decrypted.messageType,
                if (decrypted.messageType == "TEXT") decrypted.text else decrypted.mediaTitle
            )
            updateConversationLastMessage(
                ownerUserId = ownerUserId,
                peerUserId = peerId,
                preview = preview,
                epochSec = dto.createdAtEpochSec,
                outgoing = false,
                state = if (activeChatPeerId == peerId) "READ" else "DELIVERED",
                incrementUnread = activeChatPeerId != peerId
            )

            val wantsRead = activeChatPeerId == peerId && currentPrivacySettings.readReceipt
            val receiptState = when {
                wantsRead -> "READ"
                currentPrivacySettings.deliveryStatus -> "DELIVERED"
                else -> null
            }
            if (receiptState != null) {
                wsOutgoing.tryEmit(
                    WsChatFrameDto(
                        type = "RECEIPT",
                        peerUserId = peerId,
                        messageIds = listOf(dto.messageId),
                        deliveryState = receiptState
                    )
                )
            }
        }
        return decrypted
    }

    suspend fun toggleReaction(
        ownerUserId: String,
        peer: TelefamContact,
        accessToken: String,
        message: ChatMessageUi,
        emoji: String
    ) = withContext(Dispatchers.IO) {
        val cleanEmoji = emoji.trim().take(12)
        if (cleanEmoji.isBlank()) return@withContext
        val payload = TelefamE2eePayload(
            messageType = "TEXT",
            controlAction = "REACT",
            targetMessageId = message.messageId,
            targetClientMsgId = message.clientMsgId,
            reactionEmoji = cleanEmoji,
            sentAtEpochSec = System.currentTimeMillis() / 1000L
        )
        applyControlPayload(ownerUserId, peer.userId, ownerUserId, payload)
        dispatchControlPayload(ownerUserId, peer, accessToken, payload)
    }

    suspend fun editTextMessage(
        ownerUserId: String,
        peer: TelefamContact,
        accessToken: String,
        message: ChatMessageUi,
        newRawText: String
    ): Boolean = withContext(Dispatchers.IO) {
        if (!message.isOutgoing || message.messageType != "TEXT") return@withContext false
        val cleanText = TelefamNativeEngine.nativeSanitizeMessageText(newRawText)
        if (cleanText.isBlank()) return@withContext false
        val payload = TelefamE2eePayload(
            messageType = "TEXT",
            text = cleanText,
            controlAction = "EDIT",
            targetMessageId = message.messageId,
            targetClientMsgId = message.clientMsgId,
            isEdited = true,
            sentAtEpochSec = System.currentTimeMillis() / 1000L
        )
        applyControlPayload(ownerUserId, peer.userId, ownerUserId, payload)
        dispatchControlPayload(ownerUserId, peer, accessToken, payload)
        true
    }

    suspend fun togglePinMessage(
        ownerUserId: String,
        peer: TelefamContact,
        accessToken: String,
        message: ChatMessageUi
    ) = withContext(Dispatchers.IO) {
        val action = if (message.isPinned) "UNPIN" else "PIN"
        val payload = TelefamE2eePayload(
            messageType = "TEXT",
            controlAction = action,
            targetMessageId = message.messageId,
            targetClientMsgId = message.clientMsgId,
            sentAtEpochSec = System.currentTimeMillis() / 1000L
        )
        applyControlPayload(ownerUserId, peer.userId, ownerUserId, payload)
        dispatchControlPayload(ownerUserId, peer, accessToken, payload)
    }

    suspend fun forwardMessage(
        ownerUserId: String,
        sourceMessage: ChatMessageUi,
        targets: List<TelefamContact>,
        accessToken: String
    ): Boolean = withContext(Dispatchers.IO) {
        if (targets.isEmpty()) return@withContext false
        var anySent = false
        for (targetPeer in targets) {
            val conv = chatDao.getConversation(convId(ownerUserId, targetPeer.userId))
            val payload = TelefamE2eePayload(
                messageType = sourceMessage.messageType,
                text = sourceMessage.text,
                mediaUrl = sourceMessage.mediaUrl,
                previewUrl = sourceMessage.previewUrl,
                mediaExt = if (sourceMessage.mediaUrl.endsWith(".gif", ignoreCase = true)) "gif" else "webp",
                mediaTitle = sourceMessage.mediaTitle,
                width = sourceMessage.width,
                height = sourceMessage.height,
                sentAtEpochSec = System.currentTimeMillis() / 1000L
            )
            if (dispatchOutgoingPayload(ownerUserId, targetPeer, accessToken, payload, conv?.disappearingSeconds ?: 0L)) {
                anySent = true
            }
        }
        anySent
    }

    suspend fun deleteMessageForMe(
        ownerUserId: String,
        peerUserId: String,
        message: ChatMessageUi
    ) = withContext(Dispatchers.IO) {
        chatDao.deleteMessageById(message.messageId)
        val conv = chatDao.getConversation(convId(ownerUserId, peerUserId))
        if (conv != null && conv.pinnedMessageId == message.messageId) {
            chatDao.updateConversationPin(conv.id, null, "")
        }
        recomputeConversationLastPreview(ownerUserId, peerUserId)
    }

    suspend fun deleteMessageForEveryone(
        ownerUserId: String,
        peer: TelefamContact,
        accessToken: String,
        message: ChatMessageUi
    ) = withContext(Dispatchers.IO) {
        if (!message.isOutgoing) return@withContext
        chatDao.deleteMessageById(message.messageId)
        val conv = chatDao.getConversation(convId(ownerUserId, peer.userId))
        if (conv != null && conv.pinnedMessageId == message.messageId) {
            chatDao.updateConversationPin(conv.id, null, "")
        }
        recomputeConversationLastPreview(ownerUserId, peer.userId)

        var serverDeleted = false
        if (apiClient.isConfigured() && accessToken.isNotBlank()) {
            serverDeleted = apiClient.deleteEncryptedMessage(accessToken, peer.userId, message.messageId)
        }
        if (!serverDeleted && apiClient.isConfigured()) {
            val opJson = json.encodeToString(QueuedDeleteMessageOp(peer.userId, message.messageId)).encodeToByteArray()
            val enc = TelefamNativeEngine.nativeEncryptBlob("chatop:$ownerUserId:del", opJson)
            if (enc != null) {
                chatDao.enqueuePendingChatOp(
                    PendingChatOpEntity(
                        ownerUserId = ownerUserId,
                        peerUserId = peer.userId,
                        opType = OP_DELETE_MESSAGE,
                        encryptedPayload = enc,
                        createdAtEpochSec = System.currentTimeMillis() / 1000L
                    )
                )
                ProfileSyncWorker.schedule(appContext)
            }
        }

        val controlPayload = TelefamE2eePayload(
            messageType = "TEXT",
            controlAction = "DELETE_ALL",
            targetMessageId = message.messageId,
            targetClientMsgId = message.clientMsgId,
            sentAtEpochSec = System.currentTimeMillis() / 1000L
        )
        dispatchControlPayload(ownerUserId, peer, accessToken, controlPayload)
    }

    private suspend fun dispatchControlPayload(
        ownerUserId: String,
        peer: TelefamContact,
        accessToken: String,
        payload: TelefamE2eePayload
    ) {
        val plainBytes = json.encodeToString(payload).encodeToByteArray()
        val clientMsgId = UUID.randomUUID().toString()
        val envelope = signalManager.encryptForPeer(ownerUserId, peer.userId, accessToken, payload)
        if (envelope == null || !apiClient.isConfigured() || accessToken.isBlank()) {
            if (apiClient.isConfigured()) {
                val opJson = json.encodeToString(
                    QueuedSendMessageOp(clientMsgId, peer.userId, plainBytes.decodeToString(), null, 0L)
                ).encodeToByteArray()
                val enc = TelefamNativeEngine.nativeEncryptBlob("chatop:$ownerUserId:ctrl", opJson) ?: return
                chatDao.enqueuePendingChatOp(
                    PendingChatOpEntity(
                        ownerUserId = ownerUserId,
                        peerUserId = peer.userId,
                        opType = OP_SEND_CONTROL,
                        encryptedPayload = enc,
                        createdAtEpochSec = System.currentTimeMillis() / 1000L
                    )
                )
                ProfileSyncWorker.schedule(appContext)
            }
            return
        }
        val (status, resp) = apiClient.sendEncryptedMessage(
            accessToken = accessToken,
            peerUserId = peer.userId,
            payload = SendEncryptedMessagePayload(
                clientMsgId = clientMsgId,
                recipientUserId = peer.userId,
                ciphertextB64 = envelope.ciphertextB64,
                ciphertextType = envelope.ciphertextType,
                senderDeviceId = envelope.senderDeviceId,
                replyToMessageId = null,
                disappearingSeconds = 0L
            )
        )
        if (status !in 200..299 || resp?.ok != true) {
            val opJson = json.encodeToString(
                QueuedSendMessageOp(clientMsgId, peer.userId, plainBytes.decodeToString(), null, 0L)
            ).encodeToByteArray()
            val enc = TelefamNativeEngine.nativeEncryptBlob("chatop:$ownerUserId:ctrl", opJson) ?: return
            chatDao.enqueuePendingChatOp(
                PendingChatOpEntity(
                    ownerUserId = ownerUserId,
                    peerUserId = peer.userId,
                    opType = OP_SEND_CONTROL,
                    encryptedPayload = enc,
                    createdAtEpochSec = System.currentTimeMillis() / 1000L
                )
            )
            ProfileSyncWorker.schedule(appContext)
        }
    }

    private suspend fun applyControlPayload(
        ownerUserId: String,
        peerUserId: String,
        actorUserId: String,
        payload: TelefamE2eePayload
    ) {
        val targetId = payload.targetMessageId.ifBlank { payload.targetClientMsgId }
        if (targetId.isBlank()) return
        val target = chatDao.getMessageByIdOrClientId(ownerUserId, targetId)
            ?: payload.targetClientMsgId.takeIf { it.isNotBlank() }?.let { chatDao.getMessageByIdOrClientId(ownerUserId, it) }
        val cId = convId(ownerUserId, peerUserId)

        when (payload.controlAction) {
            "REACT" -> {
                if (target == null || payload.reactionEmoji.isBlank()) return
                val currentMap = decodeReactionsMap(target.reactionsJson).toMutableMap()
                val emoji = payload.reactionEmoji.trim().take(12)
                val existingSenders = currentMap[emoji].orEmpty().toMutableList()
                if (existingSenders.contains(actorUserId)) {
                    existingSenders.remove(actorUserId)
                } else {
                    existingSenders.add(actorUserId)
                }
                if (existingSenders.isEmpty()) {
                    currentMap.remove(emoji)
                } else {
                    currentMap[emoji] = existingSenders.distinct()
                }
                chatDao.upsertMessage(target.copy(reactionsJson = json.encodeToString(currentMap)))
            }
            "EDIT" -> {
                if (target == null) return
                val existingUi = entityToUi(target) ?: return
                val cleanText = TelefamNativeEngine.nativeSanitizeMessageText(payload.text)
                if (cleanText.isBlank()) return
                val updatedPayload = TelefamE2eePayload(
                    messageType = existingUi.messageType,
                    text = cleanText,
                    mediaUrl = existingUi.mediaUrl,
                    previewUrl = existingUi.previewUrl,
                    mediaTitle = existingUi.mediaTitle,
                    width = existingUi.width,
                    height = existingUi.height,
                    replyToMessageId = existingUi.replyToMessageId,
                    replySenderName = existingUi.replySenderName,
                    replyPreview = existingUi.replyPreview,
                    sentAtEpochSec = existingUi.createdAtEpochSec,
                    isEdited = true
                )
                val plain = json.encodeToString(updatedPayload).encodeToByteArray()
                val reEnc = TelefamNativeEngine.nativeEncryptBlob("msg:$ownerUserId:${target.messageId}", plain)
                    ?: return
                chatDao.upsertMessage(
                    target.copy(
                        encryptedPayloadBlob = reEnc,
                        isEdited = true
                    )
                )
                val conv = chatDao.getConversation(cId)
                if (conv != null && conv.pinnedMessageId == target.messageId) {
                    val preview = TelefamNativeEngine.nativeFormatMessagePreview("TEXT", cleanText)
                    chatDao.updateConversationPin(cId, target.messageId, preview)
                }
                recomputeConversationLastPreview(ownerUserId, peerUserId)
            }
            "PIN" -> {
                if (target == null) return
                chatDao.clearAllPinsInConversation(ownerUserId, peerUserId)
                chatDao.upsertMessage(target.copy(isPinned = true))
                val ui = entityToUi(target)
                val preview = if (ui != null) {
                    TelefamNativeEngine.nativeFormatMessagePreview(
                        ui.messageType,
                        if (ui.messageType == "TEXT") ui.text else ui.mediaTitle
                    )
                } else {
                    "Pinned message"
                }
                chatDao.updateConversationPin(cId, target.messageId, preview)
            }
            "UNPIN" -> {
                chatDao.clearAllPinsInConversation(ownerUserId, peerUserId)
                chatDao.updateConversationPin(cId, null, "")
            }
            "DELETE_ALL" -> {
                if (target != null) {
                    chatDao.deleteMessageById(target.messageId)
                    val conv = chatDao.getConversation(cId)
                    if (conv != null && conv.pinnedMessageId == target.messageId) {
                        chatDao.updateConversationPin(cId, null, "")
                    }
                    recomputeConversationLastPreview(ownerUserId, peerUserId)
                }
            }
        }
    }

    private suspend fun recomputeConversationLastPreview(ownerUserId: String, peerUserId: String) {
        val cId = convId(ownerUserId, peerUserId)
        val conv = chatDao.getConversation(cId) ?: return
        val latest = chatDao.getLatestMessageForPeer(ownerUserId, peerUserId, System.currentTimeMillis() / 1000L)
        if (latest == null) {
            val emptyBlob = TelefamNativeEngine.nativeEncryptBlob("conv:$cId", ByteArray(0)) ?: ByteArray(0)
            chatDao.upsertConversation(
                conv.copy(
                    encryptedLastPreviewBlob = emptyBlob,
                    lastMessageOutgoing = false,
                    lastMessageState = "SENT"
                )
            )
        } else {
            val ui = entityToUi(latest)
            val preview = if (ui != null) {
                TelefamNativeEngine.nativeFormatMessagePreview(
                    ui.messageType,
                    if (ui.messageType == "TEXT") ui.text else ui.mediaTitle
                )
            } else {
                ""
            }
            val blob = TelefamNativeEngine.nativeEncryptBlob("conv:$cId", preview.encodeToByteArray())
                ?: conv.encryptedLastPreviewBlob
            chatDao.upsertConversation(
                conv.copy(
                    encryptedLastPreviewBlob = blob,
                    lastMessageEpochSec = latest.createdAtEpochSec,
                    lastMessageOutgoing = latest.isOutgoing,
                    lastMessageState = latest.deliveryState
                )
            )
        }
    }

    suspend fun markConversationRead(
        ownerUserId: String,
        peerUserId: String,
        privacySettings: PrivacySettingsModel,
        accessToken: String
    ) = withContext(Dispatchers.IO) {
        val id = convId(ownerUserId, peerUserId)
        chatDao.clearUnreadCount(id)
        val msgs = chatDao.getMessagesList(ownerUserId, peerUserId, System.currentTimeMillis() / 1000L)
        val unreadIncomingIds = msgs.filter { !it.isOutgoing && it.deliveryState != "READ" }.map { it.messageId }
        if (unreadIncomingIds.isEmpty()) return@withContext
        chatDao.updateMessagesDeliveryState(unreadIncomingIds, "READ")
        if (!privacySettings.readReceipt) return@withContext

        if (apiClient.isConfigured() && accessToken.isNotBlank()) {
            val ok = apiClient.sendChatReceipt(accessToken, peerUserId, unreadIncomingIds.take(100), "READ")
            if (!ok) {
                enqueueReceiptOp(ownerUserId, peerUserId, unreadIncomingIds.take(100), "READ")
            }
        }
    }

    suspend fun updateChatSettingsOfflineFirst(
        ownerUserId: String,
        peerUserId: String,
        mutedUntilEpochSec: Long,
        disappearingSeconds: Long,
        accessToken: String
    ) = withContext(Dispatchers.IO) {
        val cleanDis = TelefamNativeEngine.nativeSanitizeDisappearingSeconds(disappearingSeconds)
        val cleanMute = mutedUntilEpochSec.coerceAtLeast(0L)
        val id = convId(ownerUserId, peerUserId)
        chatDao.updateConversationSettings(id, cleanMute, cleanDis)

        if (apiClient.isConfigured() && accessToken.isNotBlank()) {
            val res = apiClient.updateChatSettings(accessToken, peerUserId, cleanMute, cleanDis)
            if (res != null) return@withContext
        }
        val opJson = json.encodeToString(QueuedChatSettingsOp(peerUserId, cleanMute, cleanDis)).encodeToByteArray()
        val enc = TelefamNativeEngine.nativeEncryptBlob("chatop:$ownerUserId:settings", opJson) ?: return@withContext
        chatDao.enqueuePendingChatOp(
            PendingChatOpEntity(
                ownerUserId = ownerUserId,
                peerUserId = peerUserId,
                opType = OP_CHAT_SETTINGS,
                encryptedPayload = enc,
                createdAtEpochSec = System.currentTimeMillis() / 1000L
            )
        )
        ProfileSyncWorker.schedule(appContext)
    }

    suspend fun getOrComputeSafetyNumber(
        ownerUserId: String,
        peerUserId: String,
        accessToken: String
    ): Pair<String, Boolean> = withContext(Dispatchers.IO) {
        val conv = chatDao.getConversation(convId(ownerUserId, peerUserId))
        val pair = signalManager.computeSafetyNumberBlocks(ownerUserId, peerUserId, accessToken)
        if (pair != null) {
            val formatted = pair.second
            val verified = conv?.safetyNumberVerified == true && conv.safetyNumberDigits == pair.first
            if (conv != null) {
                chatDao.updateSafetyVerification(conv.id, pair.first, verified)
            }
            formatted to verified
        } else {
            val cachedDigits = conv?.safetyNumberDigits.orEmpty()
            val formatted = if (cachedDigits.isNotBlank()) {
                TelefamNativeEngine.nativeFormatSafetyNumberBlocks(cachedDigits)
            } else ""
            formatted to (conv?.safetyNumberVerified == true)
        }
    }

    suspend fun markSafetyNumberVerified(ownerUserId: String, peerUserId: String) = withContext(Dispatchers.IO) {
        val id = convId(ownerUserId, peerUserId)
        val conv = chatDao.getConversation(id) ?: return@withContext
        chatDao.updateSafetyVerification(id, conv.safetyNumberDigits, true)
    }

    suspend fun setConversationArchivedOfflineFirst(
        ownerUserId: String,
        peerUserId: String,
        isArchived: Boolean,
        accessToken: String
    ) = withContext(Dispatchers.IO) {
        val id = convId(ownerUserId, peerUserId)
        chatDao.updateConversationArchive(id, isArchived)
        val synced = if (apiClient.isConfigured() && accessToken.isNotBlank()) {
            apiClient.updateChatFolderState(
                accessToken = accessToken,
                peerUserId = peerUserId,
                isArchived = isArchived,
                isLocked = if (isArchived) false else null
            ) != null
        } else false
        if (!synced && apiClient.isConfigured()) {
            enqueueFolderStateOp(
                ownerUserId = ownerUserId,
                peerUserId = peerUserId,
                isArchived = isArchived,
                isLocked = if (isArchived) false else null,
                requestStatus = null
            )
        }
    }

    suspend fun setConversationLockedOfflineFirst(
        ownerUserId: String,
        peerUserId: String,
        isLocked: Boolean,
        accessToken: String
    ) = withContext(Dispatchers.IO) {
        val id = convId(ownerUserId, peerUserId)
        chatDao.updateConversationLock(id, isLocked)
        val synced = if (apiClient.isConfigured() && accessToken.isNotBlank()) {
            apiClient.updateChatFolderState(
                accessToken = accessToken,
                peerUserId = peerUserId,
                isArchived = if (isLocked) false else null,
                isLocked = isLocked
            ) != null
        } else false
        if (!synced && apiClient.isConfigured()) {
            enqueueFolderStateOp(
                ownerUserId = ownerUserId,
                peerUserId = peerUserId,
                isArchived = if (isLocked) false else null,
                isLocked = isLocked,
                requestStatus = null
            )
        }
    }

    suspend fun respondToMessageRequestOfflineFirst(
        ownerUserId: String,
        peerUserId: String,
        accept: Boolean,
        accessToken: String
    ) = withContext(Dispatchers.IO) {
        val id = convId(ownerUserId, peerUserId)
        val status = if (accept) "ACCEPTED" else "DECLINED"
        if (accept) {
            chatDao.updateConversationRequestStatus(id, "ACCEPTED")
        } else {
            chatDao.deleteMessagesForPeer(ownerUserId, peerUserId)
            chatDao.deletePendingChatOpsForPeer(ownerUserId, peerUserId)
            chatDao.deleteConversation(id)
        }
        val synced = if (apiClient.isConfigured() && accessToken.isNotBlank()) {
            apiClient.updateChatFolderState(
                accessToken = accessToken,
                peerUserId = peerUserId,
                requestStatus = status
            ) != null
        } else false
        if (!synced && apiClient.isConfigured()) {
            enqueueFolderStateOp(
                ownerUserId = ownerUserId,
                peerUserId = peerUserId,
                isArchived = null,
                isLocked = null,
                requestStatus = status
            )
        }
    }

    suspend fun resetLockedChatsEverything(
        ownerUserId: String,
        accessToken: String
    ) = withContext(Dispatchers.IO) {
        val locked = chatDao.getLockedConversations(ownerUserId)
        for (conv in locked) {
            if (activeChatPeerId == conv.peerUserId) {
                activeChatPeerId = null
            }
            chatDao.deleteMessagesForPeer(ownerUserId, conv.peerUserId)
            chatDao.deletePendingChatOpsForPeer(ownerUserId, conv.peerUserId)
        }
        chatDao.deleteLockedConversations(ownerUserId)
        TelefamNativeEngine.nativeResetLockedChatsPassword()

        val synced = if (apiClient.isConfigured() && accessToken.isNotBlank()) {
            apiClient.resetLockedChats(accessToken)
        } else false
        if (!synced && apiClient.isConfigured()) {
            val enc = TelefamNativeEngine.nativeEncryptBlob("chatop:$ownerUserId:reset_locked", "{}".encodeToByteArray())
            if (enc != null) {
                chatDao.enqueuePendingChatOp(
                    PendingChatOpEntity(
                        ownerUserId = ownerUserId,
                        peerUserId = "*",
                        opType = OP_RESET_LOCKED,
                        encryptedPayload = enc,
                        createdAtEpochSec = System.currentTimeMillis() / 1000L
                    )
                )
                ProfileSyncWorker.schedule(appContext)
            }
        }
    }

    private suspend fun enqueueFolderStateOp(
        ownerUserId: String,
        peerUserId: String,
        isArchived: Boolean?,
        isLocked: Boolean?,
        requestStatus: String?
    ) {
        val opJson = json.encodeToString(
            QueuedFolderStateOp(
                peerUserId = peerUserId,
                isArchived = isArchived,
                isLocked = isLocked,
                requestStatus = requestStatus
            )
        ).encodeToByteArray()
        val enc = TelefamNativeEngine.nativeEncryptBlob("chatop:$ownerUserId:folder", opJson) ?: return
        chatDao.enqueuePendingChatOp(
            PendingChatOpEntity(
                ownerUserId = ownerUserId,
                peerUserId = peerUserId,
                opType = OP_FOLDER_STATE,
                encryptedPayload = enc,
                createdAtEpochSec = System.currentTimeMillis() / 1000L
            )
        )
        ProfileSyncWorker.schedule(appContext)
    }

    suspend fun flushPendingChatOps(ownerUserId: String, accessToken: String): Boolean = withContext(Dispatchers.IO) {
        if (!apiClient.isConfigured() || accessToken.isBlank()) return@withContext true
        signalManager.ensureReadyAndSynced(ownerUserId, accessToken)
        val ops = chatDao.getPendingChatOps(ownerUserId)
        var allOk = true
        for (op in ops) {
            val ok = when (op.opType) {
                OP_SEND_MESSAGE -> {
                    val plain = TelefamNativeEngine.nativeDecryptBlob("chatop:$ownerUserId:send", op.encryptedPayload)
                        ?.decodeToString()
                    val parsed = plain?.let { runCatching { json.decodeFromString<QueuedSendMessageOp>(it) }.getOrNull() }
                    if (parsed == null) {
                        true
                    } else {
                        val payloadObj = runCatching { json.decodeFromString<TelefamE2eePayload>(parsed.payloadJson) }.getOrNull()
                        if (payloadObj == null) {
                            true
                        } else {
                            val env = signalManager.encryptForPeer(ownerUserId, parsed.peerUserId, accessToken, payloadObj)
                            if (env == null) {
                                false
                            } else {
                                val (status, resp) = apiClient.sendEncryptedMessage(
                                    accessToken,
                                    parsed.peerUserId,
                                    SendEncryptedMessagePayload(
                                        clientMsgId = parsed.clientMsgId,
                                        recipientUserId = parsed.peerUserId,
                                        ciphertextB64 = env.ciphertextB64,
                                        ciphertextType = env.ciphertextType,
                                        senderDeviceId = env.senderDeviceId,
                                        replyToMessageId = parsed.replyToMessageId,
                                        disappearingSeconds = parsed.disappearingSeconds
                                    )
                                )
                                if (status in 200..299 && resp?.ok == true && resp.message != null) {
                                    val local = chatDao.getMessageByClientId(ownerUserId, parsed.clientMsgId)
                                    if (local != null) {
                                        chatDao.deleteDuplicateClientMessage(ownerUserId, parsed.clientMsgId, resp.message.messageId)
                                        val plainMsg = parsed.payloadJson.encodeToByteArray()
                                        val reEnc = TelefamNativeEngine.nativeEncryptBlob("msg:$ownerUserId:${resp.message.messageId}", plainMsg)
                                            ?: local.encryptedPayloadBlob
                                        chatDao.upsertMessage(
                                            local.copy(
                                                messageId = resp.message.messageId,
                                                encryptedPayloadBlob = reEnc,
                                                deliveryState = resp.message.deliveryState,
                                                expiresAtEpochSec = resp.message.expiresAtEpochSec,
                                                createdAtEpochSec = resp.message.createdAtEpochSec
                                            )
                                        )
                                    }
                                    true
                                } else {
                                    status in 400..499 && status != 429
                                }
                            }
                        }
                    }
                }
                OP_SEND_RECEIPT -> {
                    val plain = TelefamNativeEngine.nativeDecryptBlob("chatop:$ownerUserId:receipt", op.encryptedPayload)
                        ?.decodeToString()
                    val parsed = plain?.let { runCatching { json.decodeFromString<QueuedReceiptOp>(it) }.getOrNull() }
                    if (parsed == null) true else apiClient.sendChatReceipt(accessToken, parsed.peerUserId, parsed.messageIds, parsed.state)
                }
                OP_CHAT_SETTINGS -> {
                    val plain = TelefamNativeEngine.nativeDecryptBlob("chatop:$ownerUserId:settings", op.encryptedPayload)
                        ?.decodeToString()
                    val parsed = plain?.let { runCatching { json.decodeFromString<QueuedChatSettingsOp>(it) }.getOrNull() }
                    if (parsed == null) true else apiClient.updateChatSettings(accessToken, parsed.peerUserId, parsed.mutedUntilEpochSec, parsed.disappearingSeconds) != null
                }
                OP_SEND_CONTROL -> {
                    val plain = TelefamNativeEngine.nativeDecryptBlob("chatop:$ownerUserId:ctrl", op.encryptedPayload)
                        ?.decodeToString()
                    val parsed = plain?.let { runCatching { json.decodeFromString<QueuedSendMessageOp>(it) }.getOrNull() }
                    val payloadObj = parsed?.let { runCatching { json.decodeFromString<TelefamE2eePayload>(it.payloadJson) }.getOrNull() }
                    if (parsed == null || payloadObj == null) {
                        true
                    } else {
                        val env = signalManager.encryptForPeer(ownerUserId, parsed.peerUserId, accessToken, payloadObj)
                        if (env == null) {
                            false
                        } else {
                            val (status, resp) = apiClient.sendEncryptedMessage(
                                accessToken,
                                parsed.peerUserId,
                                SendEncryptedMessagePayload(
                                    clientMsgId = parsed.clientMsgId,
                                    recipientUserId = parsed.peerUserId,
                                    ciphertextB64 = env.ciphertextB64,
                                    ciphertextType = env.ciphertextType,
                                    senderDeviceId = env.senderDeviceId,
                                    replyToMessageId = null,
                                    disappearingSeconds = 0L
                                )
                            )
                            (status in 200..299 && resp?.ok == true) || (status in 400..499 && status != 429)
                        }
                    }
                }
                OP_DELETE_MESSAGE -> {
                    val plain = TelefamNativeEngine.nativeDecryptBlob("chatop:$ownerUserId:del", op.encryptedPayload)
                        ?.decodeToString()
                    val parsed = plain?.let { runCatching { json.decodeFromString<QueuedDeleteMessageOp>(it) }.getOrNull() }
                    if (parsed == null) true else apiClient.deleteEncryptedMessage(accessToken, parsed.peerUserId, parsed.messageId)
                }
                OP_FOLDER_STATE -> {
                    val plain = TelefamNativeEngine.nativeDecryptBlob("chatop:$ownerUserId:folder", op.encryptedPayload)
                        ?.decodeToString()
                    val parsed = plain?.let { runCatching { json.decodeFromString<QueuedFolderStateOp>(it) }.getOrNull() }
                    if (parsed == null) true else {
                        apiClient.updateChatFolderState(
                            accessToken = accessToken,
                            peerUserId = parsed.peerUserId,
                            isArchived = parsed.isArchived,
                            isLocked = parsed.isLocked,
                            requestStatus = parsed.requestStatus
                        ) != null
                    }
                }
                OP_RESET_LOCKED -> {
                    apiClient.resetLockedChats(accessToken)
                }
                else -> true
            }
            if (ok) {
                chatDao.deletePendingChatOp(op.id)
            } else {
                chatDao.incrementPendingChatOpRetry(op.id)
                allOk = false
            }
        }
        allOk
    }

    suspend fun clearUserChatCache(ownerUserId: String) = withContext(Dispatchers.IO) {
        stopRealtimeSession()
        chatDao.deleteAllMessagesForOwner(ownerUserId)
        chatDao.deleteAllConversationsForOwner(ownerUserId)
        chatDao.deleteAllPendingChatOps(ownerUserId)
        signalManager.clearOwnerCryptoState(ownerUserId)
    }

    private suspend fun enqueueSendMessageOp(
        ownerUserId: String,
        peerUserId: String,
        clientMsgId: String,
        payloadJson: String,
        replyToMessageId: String?,
        disappearingSeconds: Long
    ) {
        val opJson = json.encodeToString(
            QueuedSendMessageOp(
                clientMsgId = clientMsgId,
                peerUserId = peerUserId,
                payloadJson = payloadJson,
                replyToMessageId = replyToMessageId,
                disappearingSeconds = disappearingSeconds
            )
        ).encodeToByteArray()
        val enc = TelefamNativeEngine.nativeEncryptBlob("chatop:$ownerUserId:send", opJson) ?: return
        chatDao.enqueuePendingChatOp(
            PendingChatOpEntity(
                ownerUserId = ownerUserId,
                peerUserId = peerUserId,
                opType = OP_SEND_MESSAGE,
                encryptedPayload = enc,
                createdAtEpochSec = System.currentTimeMillis() / 1000L
            )
        )
        ProfileSyncWorker.schedule(appContext)
    }

    private suspend fun enqueueReceiptOp(
        ownerUserId: String,
        peerUserId: String,
        messageIds: List<String>,
        state: String
    ) {
        val opJson = json.encodeToString(QueuedReceiptOp(peerUserId, messageIds, state)).encodeToByteArray()
        val enc = TelefamNativeEngine.nativeEncryptBlob("chatop:$ownerUserId:receipt", opJson) ?: return
        chatDao.enqueuePendingChatOp(
            PendingChatOpEntity(
                ownerUserId = ownerUserId,
                peerUserId = peerUserId,
                opType = OP_SEND_RECEIPT,
                encryptedPayload = enc,
                createdAtEpochSec = System.currentTimeMillis() / 1000L
            )
        )
        ProfileSyncWorker.schedule(appContext)
    }

    private suspend fun ensureConversationForIncomingIfMissing(
        ownerUserId: String,
        peerUserId: String
    ): ChatConversationEntity? {
        val id = convId(ownerUserId, peerUserId)
        val existing = chatDao.getConversation(id)
        if (existing != null) return existing

        val contactEntity = db.contactsDao().getContact(ownerUserId, peerUserId)
        val contactPayload = contactEntity?.let { entity ->
            runCatching {
                val enc = android.util.Base64.decode(entity.encryptedJsonPayload, android.util.Base64.NO_WRAP)
                val plain = TelefamNativeEngine.nativeDecryptBlob("contact:$ownerUserId:$peerUserId", enc) ?: return@runCatching null
                json.decodeFromString<com.telefam.company.app.data.local.CachedContactPayload>(String(plain, Charsets.UTF_8))
            }.getOrNull()
        }
        val isFollowing = contactPayload?.isFollowing == true
        val emptyBlob = TelefamNativeEngine.nativeEncryptBlob("conv:$id", ByteArray(0)) ?: ByteArray(0)
        val created = ChatConversationEntity(
            id = id,
            ownerUserId = ownerUserId,
            peerUserId = peerUserId,
            displayName = contactPayload?.displayName ?: "Telefam User",
            nickname = contactPayload?.nickname.orEmpty(),
            username = contactPayload?.username ?: "@telefam",
            avatarMediaId = contactPayload?.avatarMediaId,
            avatarLocalFile = contactEntity?.avatarLocalFile.orEmpty(),
            encryptedLastPreviewBlob = emptyBlob,
            lastMessageEpochSec = System.currentTimeMillis() / 1000L,
            lastSeenLabel = "last seen recently",
            requestStatus = if (isFollowing) "ACCEPTED" else "PENDING"
        )
        chatDao.upsertConversation(created)
        return created
    }

    private suspend fun updateConversationLastMessage(
        ownerUserId: String,
        peerUserId: String,
        preview: String,
        epochSec: Long,
        outgoing: Boolean,
        state: String,
        incrementUnread: Boolean
    ) {
        val id = convId(ownerUserId, peerUserId)
        val existing = chatDao.getConversation(id) ?: return
        val blob = TelefamNativeEngine.nativeEncryptBlob("conv:$id", preview.encodeToByteArray())
            ?: existing.encryptedLastPreviewBlob
        val nextReqStatus = if (outgoing) "ACCEPTED" else existing.requestStatus
        chatDao.upsertConversation(
            existing.copy(
                encryptedLastPreviewBlob = blob,
                lastMessageEpochSec = epochSec,
                lastMessageOutgoing = outgoing,
                lastMessageState = state,
                unreadCount = if (incrementUnread) existing.unreadCount + 1 else existing.unreadCount,
                requestStatus = nextReqStatus
            )
        )
    }

    private fun entityToUi(entity: ChatMessageEntity): ChatMessageUi? {
        val plain = TelefamNativeEngine.nativeDecryptBlob("msg:${entity.ownerUserId}:${entity.messageId}", entity.encryptedPayloadBlob)
            ?: TelefamNativeEngine.nativeDecryptBlob("msg:${entity.ownerUserId}:${entity.clientMsgId}", entity.encryptedPayloadBlob)
            ?: return null
        val payload = runCatching {
            json.decodeFromString<TelefamE2eePayload>(plain.decodeToString())
        }.getOrNull() ?: return null

        return ChatMessageUi(
            messageId = entity.messageId,
            clientMsgId = entity.clientMsgId,
            peerUserId = entity.peerUserId,
            isOutgoing = entity.isOutgoing,
            messageType = payload.messageType,
            text = payload.text,
            mediaUrl = payload.mediaUrl,
            previewUrl = payload.previewUrl,
            mediaTitle = payload.mediaTitle,
            width = payload.width,
            height = payload.height,
            replyToMessageId = entity.replyToMessageId ?: payload.replyToMessageId,
            replySenderName = payload.replySenderName,
            replyPreview = payload.replyPreview,
            deliveryState = entity.deliveryState,
            disappearingSeconds = entity.disappearingSeconds,
            expiresAtEpochSec = entity.expiresAtEpochSec,
            createdAtEpochSec = entity.createdAtEpochSec,
            reactions = decodeReactionsMap(entity.reactionsJson),
            isEdited = entity.isEdited || payload.isEdited,
            isPinned = entity.isPinned
        )
    }

    private fun decodeReactionsMap(rawJson: String): Map<String, List<String>> {
        if (rawJson.isBlank() || rawJson == "{}") return emptyMap()
        return runCatching {
            json.decodeFromString<Map<String, List<String>>>(rawJson)
        }.getOrDefault(emptyMap())
    }

    private fun convId(ownerUserId: String, peerUserId: String): String = "$ownerUserId|$peerUserId"

    companion object {
        private const val OP_SEND_MESSAGE = "SEND_MESSAGE"
        private const val OP_SEND_RECEIPT = "SEND_RECEIPT"
        private const val OP_CHAT_SETTINGS = "CHAT_SETTINGS"
        private const val OP_SEND_CONTROL = "SEND_CONTROL"
        private const val OP_DELETE_MESSAGE = "DELETE_MESSAGE"
        private const val OP_FOLDER_STATE = "FOLDER_STATE"
        private const val OP_RESET_LOCKED = "RESET_LOCKED"
    }
}
