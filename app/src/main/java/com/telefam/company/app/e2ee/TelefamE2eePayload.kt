package com.telefam.company.app.e2ee

import androidx.annotation.Keep
import kotlinx.serialization.Serializable

@Keep
@Serializable
data class TelefamE2eePayload(
    val messageType: String = "TEXT", // TEXT, STICKER, GIF, CLIP, EMOJI
    val text: String = "",
    val mediaUrl: String = "",
    val previewUrl: String = "",
    val mediaExt: String = "webp",
    val mediaTitle: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val replyToMessageId: String? = null,
    val replySenderName: String? = null,
    val replyPreview: String? = null,
    val sentAtEpochSec: Long = 0L,
    val controlAction: String = "", // "", REACT, EDIT, PIN, UNPIN, DELETE_ALL
    val targetMessageId: String = "",
    val targetClientMsgId: String = "",
    val reactionEmoji: String = "",
    val isEdited: Boolean = false
)

@Keep
@Serializable
data class SignalKeyBackupPayload(
    val version: Int = 1,
    val ownerUserId: String,
    val registrationId: Int,
    val deviceId: Int = 1,
    val identityKeyPairB64: String,
    val nextPreKeyId: Int,
    val nextSignedPreKeyId: Int,
    val nextKyberPreKeyId: Int,
    val createdAtEpochSec: Long
)

@Keep
@Serializable
data class SignalKeyMetaState(
    val registrationId: Int,
    val deviceId: Int = 1,
    val nextPreKeyId: Int = 1,
    val nextSignedPreKeyId: Int = 1,
    val nextKyberPreKeyId: Int = 1,
    val activeSignedPreKeyId: Int = 1,
    val activeKyberPreKeyId: Int = 1,
    val bundleUploadedAtEpochSec: Long = 0L,
    val backupUploadedAtEpochSec: Long = 0L
)
