package com.telefam.company.server

import kotlinx.serialization.Serializable

@Serializable
enum class AuthChannel {
    PHONE,
    EMAIL,
    GOOGLE
}

@Serializable
data class SendOtpRequest(
    val channel: AuthChannel,
    val identifier: String,
    val deviceFingerprint: String,
    val ipFingerprint: String,
    val hardwareDigest: String,
    val encryptedDeviceMeta: String = ""
)

@Serializable
data class SendOtpResponse(
    val ok: Boolean,
    val challengeId: String? = null,
    val cooldownSeconds: Long = 0,
    val maskedIdentifier: String? = null,
    val message: String
)

@Serializable
data class VerifyOtpRequest(
    val challengeId: String,
    val otp: String,
    val deviceFingerprint: String,
    val ipFingerprint: String
)

@Serializable
data class VerifyLinkRequest(
    val token: String,
    val deviceFingerprint: String,
    val ipFingerprint: String
)

@Serializable
data class GoogleAuthRequest(
    val idToken: String,
    val deviceFingerprint: String,
    val ipFingerprint: String,
    val hardwareDigest: String,
    val encryptedDeviceMeta: String = "",
    val detectedCountryCode: String = ""
)

@Serializable
data class RefreshSessionRequest(
    val refreshToken: String,
    val deviceFingerprint: String,
    val ipFingerprint: String
)

@Serializable
data class AuthSessionResponse(
    val ok: Boolean,
    val userId: String? = null,
    val channel: AuthChannel? = null,
    val maskedIdentifier: String? = null,
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val expiresAtEpochSec: Long = 0,
    val message: String
)

@Serializable
data class UserProfileResponse(
    val ok: Boolean,
    val userId: String,
    val channel: AuthChannel,
    val maskedIdentifier: String,
    val verified: Boolean
)

@Serializable
data class SanitizedErrorResponse(
    val ok: Boolean = false,
    val code: String = "ERR_REQUEST_FAILED",
    val message: String = "An error has occurred. Please try again.",
    val retryAfterSeconds: Long? = null
)

@Serializable
data class HealthResponse(
    val status: String
)

@Serializable
enum class ThemePreferenceMode {
    SYSTEM,
    DARK,
    LIGHT
}

@Serializable
data class UserPreferencesPayload(
    val themeMode: ThemePreferenceMode = ThemePreferenceMode.SYSTEM,
    val themePresetId: String = "classic_telefam",
    val bubbleStyleId: String = "crimson_classic"
)

@Serializable
data class HomeBootstrapResponse(
    val ok: Boolean,
    val userId: String,
    val maskedIdentifier: String,
    val themeMode: ThemePreferenceMode,
    val themePresetId: String = "classic_telefam",
    val bubbleStyleId: String = "crimson_classic",
    val privacySettings: PrivacySettingsDto? = null
)

@Serializable
data class ComingSoonFeatureResponse(
    val ok: Boolean = true,
    val feature: String,
    val status: String = "COMING_SOON",
    val message: String = "Coming soon"
)

@Serializable
enum class GenderOption {
    UNSPECIFIED,
    FEMALE,
    MALE,
    NON_BINARY,
    OTHER
}

@Serializable
data class ProfileDto(
    val userId: String,
    val displayName: String,
    val username: String,
    val bio: String = "",
    val countryCode: String = "KE",
    val countryTrustedByPhone: Boolean = false,
    val gender: GenderOption = GenderOption.UNSPECIFIED,
    val avatarMediaId: String? = null,
    val backgroundMediaIds: List<String> = emptyList(),
    val followersCount: Long = 0,
    val followingCount: Long = 0,
    val updatedAtEpochSec: Long = 0
)

@Serializable
data class ProfileResponse(
    val ok: Boolean = true,
    val profile: ProfileDto
)

@Serializable
data class UpdateProfileRequest(
    val displayName: String,
    val username: String,
    val bio: String = "",
    val countryCode: String = "KE",
    val gender: GenderOption = GenderOption.UNSPECIFIED
)

@Serializable
data class UploadMediaRequest(
    val extension: String,
    val base64Bytes: String,
    val clientFingerprint: String = ""
)

@Serializable
data class UploadMediaResponse(
    val ok: Boolean = true,
    val mediaId: String,
    val sha256Fingerprint: String,
    val profile: ProfileDto
)

@Serializable
enum class RelationshipState {
    FOLLOW,
    FOLLOW_BACK,
    FOLLOWING,
    FRIENDS
}

@Serializable
enum class ContactsTab {
    ALL,
    SUGGESTIONS,
    FOLLOWERS,
    FOLLOWING
}

@Serializable
data class ContactSummaryDto(
    val userId: String,
    val displayName: String,
    val nickname: String = "",
    val username: String,
    val countryCode: String = "KE",
    val avatarMediaId: String? = null,
    val relationship: RelationshipState = RelationshipState.FOLLOW,
    val isFollowing: Boolean = false,
    val followsYou: Boolean = false,
    val followersCount: Long = 0,
    val followingCount: Long = 0,
    val subscribersCount: Long = 0
)

@Serializable
data class PagedContactsResponse(
    val ok: Boolean = true,
    val items: List<ContactSummaryDto>,
    val nextOffset: Int? = null,
    val hasMore: Boolean = false
)

@Serializable
data class PublicUserProfileDto(
    val userId: String,
    val displayName: String,
    val nickname: String = "",
    val username: String,
    val bio: String = "",
    val countryCode: String = "KE",
    val gender: GenderOption = GenderOption.UNSPECIFIED,
    val avatarMediaId: String? = null,
    val backgroundMediaIds: List<String> = emptyList(),
    val followersCount: Long = 0,
    val followingCount: Long = 0,
    val subscribersCount: Long = 0,
    val relationship: RelationshipState = RelationshipState.FOLLOW,
    val isFollowing: Boolean = false,
    val followsYou: Boolean = false,
    val isBlocked: Boolean = false
)

@Serializable
data class PublicUserProfileResponse(
    val ok: Boolean = true,
    val profile: PublicUserProfileDto
)

@Serializable
data class FollowActionResponse(
    val ok: Boolean = true,
    val targetUserId: String,
    val relationship: RelationshipState,
    val isFollowing: Boolean,
    val followsYou: Boolean,
    val followersCount: Long,
    val followingCount: Long
)

@Serializable
data class NicknameRequest(
    val nickname: String
)

@Serializable
data class ReportRequest(
    val reason: String,
    val details: String = ""
)

@Serializable
data class ReportResponse(
    val ok: Boolean = true,
    val reportId: String,
    val message: String = "Report submitted."
)

@Serializable
data class BlockResponse(
    val ok: Boolean = true,
    val targetUserId: String,
    val blocked: Boolean
)

@Serializable
enum class PrivacyAudience {
    ANYONE,
    NOBODY
}

@Serializable
data class PrivacySettingsDto(
    val whoCanScreenshot: PrivacyAudience = PrivacyAudience.ANYONE,
    val lastSeen: PrivacyAudience = PrivacyAudience.ANYONE,
    val onlineIndicators: PrivacyAudience = PrivacyAudience.ANYONE,
    val typingIndicators: PrivacyAudience = PrivacyAudience.ANYONE,
    val deliveryStatus: Boolean = true,
    val readReceipt: Boolean = true,
    val forwardMessage: PrivacyAudience = PrivacyAudience.ANYONE,
    val copyMessages: PrivacyAudience = PrivacyAudience.ANYONE,
    val saveMedia: PrivacyAudience = PrivacyAudience.ANYONE,
    val messageRequest: Boolean = true,
    val callPermission: PrivacyAudience = PrivacyAudience.ANYONE,
    val updatedAtEpochSec: Long = 0L
)

@Serializable
data class UpdatePrivacySettingsRequest(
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
    val callPermission: String = "ANYONE"
)

@Serializable
data class PrivacySettingsResponse(
    val ok: Boolean = true,
    val privacy: PrivacySettingsDto
)

@Serializable
data class SignalOneTimePreKeyDto(
    val keyId: Int,
    val publicKeyB64: String
)

@Serializable
data class UploadSignalBundleRequest(
    val registrationId: Int,
    val deviceId: Int = 1,
    val identityKeyB64: String,
    val signedPreKeyId: Int,
    val signedPreKeyB64: String,
    val signedPreKeySignatureB64: String,
    val kyberPreKeyId: Int,
    val kyberPreKeyB64: String,
    val kyberPreKeySignatureB64: String,
    val oneTimePreKeys: List<SignalOneTimePreKeyDto> = emptyList()
)

@Serializable
data class RemoteSignalBundleDto(
    val userId: String,
    val registrationId: Int,
    val deviceId: Int = 1,
    val identityKeyB64: String,
    val signedPreKeyId: Int,
    val signedPreKeyB64: String,
    val signedPreKeySignatureB64: String,
    val kyberPreKeyId: Int,
    val kyberPreKeyB64: String,
    val kyberPreKeySignatureB64: String,
    val oneTimePreKey: SignalOneTimePreKeyDto? = null
)

@Serializable
data class SignalBundleResponse(
    val ok: Boolean = true,
    val targetUserId: String = "",
    val remainingPreKeys: Int = 0,
    val bundle: RemoteSignalBundleDto? = null
)

@Serializable
data class SignalKeyBackupRequest(
    val sealedBackupB64: String,
    val backupVersion: Int = 1
)

@Serializable
data class SignalKeyBackupResponse(
    val ok: Boolean = true,
    val exists: Boolean = false,
    val sealedBackupB64: String = "",
    val backupVersion: Int = 1,
    val updatedAtEpochSec: Long = 0L
)

@Serializable
data class SendEncryptedMessageRequest(
    val clientMsgId: String,
    val recipientUserId: String = "",
    val ciphertextB64: String,
    val ciphertextType: Int,
    val senderDeviceId: Int = 1,
    val replyToMessageId: String? = null,
    val disappearingSeconds: Long = 0L
)

@Serializable
data class EncryptedMessageDto(
    val messageId: String,
    val clientMsgId: String,
    val senderUserId: String,
    val recipientUserId: String,
    val ciphertextB64: String,
    val ciphertextType: Int,
    val senderDeviceId: Int = 1,
    val replyToMessageId: String? = null,
    val disappearingSeconds: Long = 0L,
    val expiresAtEpochSec: Long? = null,
    val deliveryState: String = "SENT",
    val createdAtEpochSec: Long
)

@Serializable
data class SendEncryptedMessageResponse(
    val ok: Boolean = true,
    val message: EncryptedMessageDto
)

@Serializable
data class PagedEncryptedMessagesResponse(
    val ok: Boolean = true,
    val items: List<EncryptedMessageDto>,
    val hasMore: Boolean = false
)

@Serializable
data class ChatConversationSummaryDto(
    val peerUserId: String,
    val displayName: String,
    val nickname: String = "",
    val username: String,
    val avatarMediaId: String? = null,
    val unreadCount: Int = 0,
    val mutedUntilEpochSec: Long = 0L,
    val disappearingSeconds: Long = 0L,
    val lastSeenLabel: String = "last seen recently",
    val peerAllowsScreenshot: Boolean = true,
    val peerAllowsCopy: Boolean = true,
    val peerAllowsForward: Boolean = true,
    val isArchived: Boolean = false,
    val isLocked: Boolean = false,
    val requestStatus: String = "ACCEPTED",
    val lastMessage: EncryptedMessageDto? = null
)

@Serializable
data class ChatConversationsResponse(
    val ok: Boolean = true,
    val conversations: List<ChatConversationSummaryDto>
)

@Serializable
data class ChatReceiptRequest(
    val messageIds: List<String>,
    val state: String
)

@Serializable
data class ChatReceiptResponse(
    val ok: Boolean = true,
    val updatedCount: Int = 0
)

@Serializable
data class ChatSettingsRequest(
    val mutedUntilEpochSec: Long = 0L,
    val disappearingSeconds: Long = 0L
)

@Serializable
data class ChatSettingsResponse(
    val ok: Boolean = true,
    val peerUserId: String,
    val mutedUntilEpochSec: Long = 0L,
    val disappearingSeconds: Long = 0L,
    val peerAllowsScreenshot: Boolean = true,
    val peerAllowsCopy: Boolean = true,
    val peerAllowsForward: Boolean = true,
    val isArchived: Boolean = false,
    val isLocked: Boolean = false,
    val requestStatus: String = "ACCEPTED"
)

@Serializable
data class ChatFolderStateRequest(
    val isArchived: Boolean? = null,
    val isLocked: Boolean? = null,
    val requestStatus: String? = null
)

@Serializable
data class ResetLockedChatsResponse(
    val ok: Boolean = true,
    val clearedPeersCount: Int = 0
)

@Serializable
data class DeleteMessageResponse(
    val ok: Boolean = true,
    val messageId: String = ""
)

@Serializable
data class WsChatFrame(
    val type: String,
    val message: EncryptedMessageDto? = null,
    val peerUserId: String? = null,
    val messageIds: List<String> = emptyList(),
    val deliveryState: String? = null,
    val remainingPreKeys: Int? = null
)



