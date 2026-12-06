package com.telefam.company.app.network

import com.telefam.company.app.BuildConfig
import com.telefam.company.app.nativecore.TelefamNativeEngine
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.readRawBytes
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.CertificatePinner
import java.net.URI

@Serializable
data class SendOtpPayload(
    val channel: String,
    val identifier: String,
    val deviceFingerprint: String,
    val ipFingerprint: String,
    val hardwareDigest: String,
    val encryptedDeviceMeta: String = ""
)

@Serializable
data class VerifyOtpPayload(
    val challengeId: String,
    val otp: String,
    val deviceFingerprint: String,
    val ipFingerprint: String
)

@Serializable
data class VerifyLinkPayload(
    val token: String,
    val deviceFingerprint: String,
    val ipFingerprint: String
)

@Serializable
data class GoogleAuthPayload(
    val idToken: String,
    val deviceFingerprint: String,
    val ipFingerprint: String,
    val hardwareDigest: String,
    val encryptedDeviceMeta: String = "",
    val detectedCountryCode: String = ""
)

@Serializable
data class SendOtpApiResponse(
    val ok: Boolean = false,
    val challengeId: String? = null,
    val cooldownSeconds: Long = 0,
    val maskedIdentifier: String? = null,
    val message: String = "",
    val code: String? = null,
    val retryAfterSeconds: Long? = null
)

@Serializable
data class AuthSessionApiResponse(
    val ok: Boolean = false,
    val userId: String? = null,
    val channel: String? = null,
    val maskedIdentifier: String? = null,
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val expiresAtEpochSec: Long = 0,
    val message: String = "",
    val code: String? = null
)

@Serializable
data class UserPreferencesPayload(
    val themeMode: String,
    val themePresetId: String = "classic_telefam",
    val bubbleStyleId: String = "crimson_classic"
)

@Serializable
data class RemotePrivacySettingsDto(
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
    val updatedAtEpochSec: Long = 0L
)

@Serializable
data class UpdatePrivacyPayload(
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
data class RemotePrivacySettingsResponse(
    val ok: Boolean = false,
    val privacy: RemotePrivacySettingsDto? = null
)

@Serializable
data class HomeBootstrapApiResponse(
    val ok: Boolean = false,
    val userId: String = "",
    val maskedIdentifier: String = "",
    val themeMode: String = "SYSTEM",
    val themePresetId: String = "classic_telefam",
    val bubbleStyleId: String = "crimson_classic",
    val privacySettings: RemotePrivacySettingsDto? = null
)

@Serializable
data class ComingSoonApiResponse(
    val ok: Boolean = false,
    val feature: String = "",
    val status: String = "COMING_SOON",
    val message: String = "Coming soon"
)

@Serializable
data class RemoteProfileDto(
    val userId: String = "",
    val displayName: String = "Telefam User",
    val username: String = "@tele1000",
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

@Serializable
data class RemoteProfileResponse(
    val ok: Boolean = false,
    val profile: RemoteProfileDto? = null,
    val code: String? = null,
    val message: String = ""
)

@Serializable
data class UpdateProfilePayload(
    val displayName: String,
    val username: String,
    val bio: String,
    val countryCode: String,
    val gender: String
)

@Serializable
data class UploadMediaPayload(
    val extension: String,
    val base64Bytes: String,
    val clientFingerprint: String
)

@Serializable
data class UploadMediaApiResponse(
    val ok: Boolean = false,
    val mediaId: String = "",
    val sha256Fingerprint: String = "",
    val profile: RemoteProfileDto? = null,
    val code: String? = null
)

@Serializable
data class RemoteContactSummaryDto(
    val userId: String = "",
    val displayName: String = "",
    val nickname: String = "",
    val username: String = "",
    val countryCode: String = "KE",
    val avatarMediaId: String? = null,
    val relationship: String = "FOLLOW",
    val isFollowing: Boolean = false,
    val followsYou: Boolean = false,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val subscribersCount: Long = 0L
)

@Serializable
data class RemotePagedContactsResponse(
    val ok: Boolean = false,
    val items: List<RemoteContactSummaryDto> = emptyList(),
    val nextOffset: Int? = null,
    val hasMore: Boolean = false
)

@Serializable
data class RemotePublicUserProfileDto(
    val userId: String = "",
    val displayName: String = "",
    val nickname: String = "",
    val username: String = "",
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
    val isBlocked: Boolean = false
)

@Serializable
data class RemotePublicUserProfileResponse(
    val ok: Boolean = false,
    val profile: RemotePublicUserProfileDto? = null,
    val code: String? = null,
    val message: String = ""
)

@Serializable
data class RemoteFollowActionResponse(
    val ok: Boolean = false,
    val targetUserId: String = "",
    val relationship: String = "FOLLOW",
    val isFollowing: Boolean = false,
    val followsYou: Boolean = false,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val code: String? = null,
    val message: String = ""
)

@Serializable
data class NicknamePayload(
    val nickname: String
)

@Serializable
data class ReportPayload(
    val reason: String,
    val details: String
)

@Serializable
data class RemoteReportResponse(
    val ok: Boolean = false,
    val reportId: String = "",
    val message: String = ""
)

@Serializable
data class RemoteBlockResponse(
    val ok: Boolean = false,
    val targetUserId: String = "",
    val blocked: Boolean = false
)

@Serializable
data class SignalOneTimePreKeyDto(
    val keyId: Int,
    val publicKeyB64: String
)

@Serializable
data class UploadSignalBundlePayload(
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
    val userId: String = "",
    val registrationId: Int = 0,
    val deviceId: Int = 1,
    val identityKeyB64: String = "",
    val signedPreKeyId: Int = 0,
    val signedPreKeyB64: String = "",
    val signedPreKeySignatureB64: String = "",
    val kyberPreKeyId: Int = 0,
    val kyberPreKeyB64: String = "",
    val kyberPreKeySignatureB64: String = "",
    val oneTimePreKey: SignalOneTimePreKeyDto? = null
)

@Serializable
data class RemoteSignalBundleResponse(
    val ok: Boolean = false,
    val targetUserId: String = "",
    val remainingPreKeys: Int = 0,
    val bundle: RemoteSignalBundleDto? = null
)

@Serializable
data class SignalKeyBackupPayloadDto(
    val sealedBackupB64: String,
    val backupVersion: Int = 1
)

@Serializable
data class RemoteSignalKeyBackupResponse(
    val ok: Boolean = false,
    val exists: Boolean = false,
    val sealedBackupB64: String = "",
    val backupVersion: Int = 1,
    val updatedAtEpochSec: Long = 0L
)

@Serializable
data class SendEncryptedMessagePayload(
    val clientMsgId: String,
    val recipientUserId: String = "",
    val ciphertextB64: String,
    val ciphertextType: Int,
    val senderDeviceId: Int = 1,
    val replyToMessageId: String? = null,
    val disappearingSeconds: Long = 0L
)

@Serializable
data class RemoteEncryptedMessageDto(
    val messageId: String = "",
    val clientMsgId: String = "",
    val senderUserId: String = "",
    val recipientUserId: String = "",
    val ciphertextB64: String = "",
    val ciphertextType: Int = 3,
    val senderDeviceId: Int = 1,
    val replyToMessageId: String? = null,
    val disappearingSeconds: Long = 0L,
    val expiresAtEpochSec: Long? = null,
    val deliveryState: String = "SENT",
    val createdAtEpochSec: Long = 0L
)

@Serializable
data class RemoteSendMessageResponse(
    val ok: Boolean = false,
    val message: RemoteEncryptedMessageDto? = null
)

@Serializable
data class RemotePagedMessagesResponse(
    val ok: Boolean = false,
    val items: List<RemoteEncryptedMessageDto> = emptyList(),
    val hasMore: Boolean = false
)

@Serializable
data class RemoteConversationSummaryDto(
    val peerUserId: String = "",
    val displayName: String = "",
    val nickname: String = "",
    val username: String = "",
    val avatarMediaId: String? = null,
    val unreadCount: Int = 0,
    val mutedUntilEpochSec: Long = 0L,
    val disappearingSeconds: Long = 0L,
    val lastSeenLabel: String = "last seen recently",
    val lastMessage: RemoteEncryptedMessageDto? = null,
    val peerAllowsScreenshot: Boolean = true,
    val peerAllowsCopy: Boolean = true,
    val peerAllowsForward: Boolean = true,
    val isArchived: Boolean = false,
    val isLocked: Boolean = false,
    val requestStatus: String = "ACCEPTED"
)

@Serializable
data class RemoteConversationsResponse(
    val ok: Boolean = false,
    val conversations: List<RemoteConversationSummaryDto> = emptyList()
)

@Serializable
data class ChatReceiptPayload(
    val messageIds: List<String>,
    val state: String
)

@Serializable
data class RemoteChatReceiptResponse(
    val ok: Boolean = false,
    val updatedCount: Int = 0
)

@Serializable
data class ChatSettingsPayload(
    val mutedUntilEpochSec: Long = 0L,
    val disappearingSeconds: Long = 0L
)

@Serializable
data class RemoteChatSettingsResponse(
    val ok: Boolean = false,
    val peerUserId: String = "",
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
data class ChatFolderStatePayload(
    val isArchived: Boolean? = null,
    val isLocked: Boolean? = null,
    val requestStatus: String? = null
)

@Serializable
data class RemoteResetLockedChatsResponse(
    val ok: Boolean = false,
    val clearedPeersCount: Int = 0
)

@Serializable
data class WsChatFrameDto(
    val type: String = "",
    val message: RemoteEncryptedMessageDto? = null,
    val peerUserId: String? = null,
    val messageIds: List<String> = emptyList(),
    val deliveryState: String? = null,
    val remainingPreKeys: Int? = null
)

class TelefamAuthApiClient {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val baseUrl: String = BuildConfig.TELEFAM_API_BASE_URL.trim().trimEnd('/')

    private val client: HttpClient by lazy {
        HttpClient(OkHttp) {
            install(ContentNegotiation) {
                json(this@TelefamAuthApiClient.json)
            }
            install(WebSockets) {
                pingIntervalMillis = 25_000
            }
            install(HttpTimeout) {
                requestTimeoutMillis = 15_000
                connectTimeoutMillis = 10_000
                socketTimeoutMillis = 15_000
            }
            engine {
                config {
                    val pin = BuildConfig.TELEFAM_CERT_PIN_SHA256.trim()
                    if (pin.isNotEmpty() && baseUrl.startsWith("https://")) {
                        val host = runCatching { URI(baseUrl).host }.getOrNull()
                        if (!host.isNullOrBlank()) {
                            certificatePinner(
                                CertificatePinner.Builder()
                                    .add(host, pin)
                                    .build()
                            )
                        }
                    }
                }
            }
        }
    }

    fun isConfigured(): Boolean = baseUrl.startsWith("https://")

    suspend fun sendOtp(payload: SendOtpPayload): Pair<Int, SendOtpApiResponse> {
        val path = "/api/v1/auth/otp/send"
        val rawBody = json.encodeToString(payload)
        val resp = postSigned(path, rawBody)
        return resp.status.value to resp.body<SendOtpApiResponse>()
    }

    suspend fun verifyOtp(payload: VerifyOtpPayload): Pair<Int, AuthSessionApiResponse> {
        val path = "/api/v1/auth/otp/verify"
        val rawBody = json.encodeToString(payload)
        val resp = postSigned(path, rawBody)
        return resp.status.value to resp.body<AuthSessionApiResponse>()
    }

    suspend fun verifyLink(payload: VerifyLinkPayload): Pair<Int, AuthSessionApiResponse> {
        val path = "/api/v1/auth/verify-link"
        val rawBody = json.encodeToString(payload)
        val resp = postSigned(path, rawBody)
        return resp.status.value to resp.body<AuthSessionApiResponse>()
    }

    suspend fun authenticateGoogle(payload: GoogleAuthPayload): Pair<Int, AuthSessionApiResponse> {
        val path = "/api/v1/auth/google"
        val rawBody = json.encodeToString(payload)
        val resp = postSigned(path, rawBody)
        return resp.status.value to resp.body<AuthSessionApiResponse>()
    }

    suspend fun fetchHomeBootstrap(accessToken: String): HomeBootstrapApiResponse? {
        if (!isConfigured() || accessToken.isBlank()) return null
        return runCatching {
            val resp = client.get("$baseUrl/api/v1/home/bootstrap") {
                header("Authorization", "Bearer $accessToken")
            }
            if (resp.status.value in 200..299) resp.body<HomeBootstrapApiResponse>() else null
        }.getOrNull()
    }

    suspend fun syncThemePreference(accessToken: String, themeMode: String) {
        if (!isConfigured() || accessToken.isBlank()) return
        val preset = TelefamNativeEngine.nativeGetThemePreset().ifBlank { "classic_telefam" }
        val bubble = TelefamNativeEngine.nativeGetBubbleStyle().ifBlank { "crimson_classic" }
        syncAppearancePreferences(accessToken, themeMode, preset, bubble)
    }

    suspend fun syncAppearancePreferences(
        accessToken: String,
        themeMode: String,
        themePresetId: String,
        bubbleStyleId: String
    ): Boolean {
        if (!isConfigured() || accessToken.isBlank()) return false
        return runCatching {
            val bodyJson = json.encodeToString(
                UserPreferencesPayload(
                    themeMode = themeMode,
                    themePresetId = themePresetId,
                    bubbleStyleId = bubbleStyleId
                )
            )
            val resp = client.put("$baseUrl/api/v1/user/preferences") {
                header("Authorization", "Bearer $accessToken")
                contentType(ContentType.Application.Json)
                setBody(bodyJson)
            }
            resp.status.value in 200..299
        }.getOrDefault(false)
    }

    suspend fun fetchPrivacySettings(accessToken: String): RemotePrivacySettingsDto? {
        if (!isConfigured() || accessToken.isBlank()) return null
        return runCatching {
            val resp = client.get("$baseUrl/api/v1/privacy") {
                header("Authorization", "Bearer $accessToken")
            }
            if (resp.status.value in 200..299) resp.body<RemotePrivacySettingsResponse>().privacy else null
        }.getOrNull()
    }

    suspend fun updatePrivacySettings(
        accessToken: String,
        payload: UpdatePrivacyPayload
    ): Pair<Int, RemotePrivacySettingsDto?> {
        if (!isConfigured() || accessToken.isBlank()) return 0 to null
        return runCatching {
            val resp = client.put("$baseUrl/api/v1/privacy") {
                header("Authorization", "Bearer $accessToken")
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(payload))
            }
            val parsed = runCatching { resp.body<RemotePrivacySettingsResponse>().privacy }.getOrNull()
            resp.status.value to parsed
        }.getOrDefault(500 to null)
    }

    suspend fun fetchComingSoonFeature(path: String, accessToken: String): ComingSoonApiResponse? {
        if (!isConfigured() || accessToken.isBlank()) return null
        return runCatching {
            val resp = client.get("$baseUrl$path") {
                header("Authorization", "Bearer $accessToken")
            }
            if (resp.status.value in 200..299) resp.body<ComingSoonApiResponse>() else null
        }.getOrNull()
    }

    suspend fun getProfile(accessToken: String): RemoteProfileResponse? {
        if (!isConfigured() || accessToken.isBlank()) return null
        return runCatching {
            val resp = client.get("$baseUrl/api/v1/profile") {
                header("Authorization", "Bearer $accessToken")
            }
            if (resp.status.value in 200..299) resp.body<RemoteProfileResponse>() else null
        }.getOrNull()
    }

    suspend fun updateProfile(accessToken: String, payload: UpdateProfilePayload): Pair<Int, RemoteProfileResponse?> {
        if (!isConfigured() || accessToken.isBlank()) return 0 to null
        return runCatching {
            val resp = client.put("$baseUrl/api/v1/profile") {
                header("Authorization", "Bearer $accessToken")
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(payload))
            }
            val parsed = runCatching { resp.body<RemoteProfileResponse>() }.getOrNull()
            resp.status.value to parsed
        }.getOrDefault(500 to null)
    }

    suspend fun uploadAvatar(accessToken: String, payload: UploadMediaPayload): Pair<Int, UploadMediaApiResponse?> {
        if (!isConfigured() || accessToken.isBlank()) return 0 to null
        return runCatching {
            val resp = client.post("$baseUrl/api/v1/profile/avatar") {
                header("Authorization", "Bearer $accessToken")
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(payload))
            }
            val parsed = runCatching { resp.body<UploadMediaApiResponse>() }.getOrNull()
            resp.status.value to parsed
        }.getOrDefault(500 to null)
    }

    suspend fun uploadBackground(accessToken: String, payload: UploadMediaPayload): Pair<Int, UploadMediaApiResponse?> {
        if (!isConfigured() || accessToken.isBlank()) return 0 to null
        return runCatching {
            val resp = client.post("$baseUrl/api/v1/profile/backgrounds") {
                header("Authorization", "Bearer $accessToken")
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(payload))
            }
            val parsed = runCatching { resp.body<UploadMediaApiResponse>() }.getOrNull()
            resp.status.value to parsed
        }.getOrDefault(500 to null)
    }

    suspend fun deleteBackground(accessToken: String, mediaId: String): Pair<Int, RemoteProfileResponse?> {
        if (!isConfigured() || accessToken.isBlank()) return 0 to null
        return runCatching {
            val resp = client.delete("$baseUrl/api/v1/profile/backgrounds/$mediaId") {
                header("Authorization", "Bearer $accessToken")
            }
            val parsed = runCatching { resp.body<RemoteProfileResponse>() }.getOrNull()
            resp.status.value to parsed
        }.getOrDefault(500 to null)
    }

    suspend fun downloadMediaBytes(accessToken: String, mediaId: String): ByteArray? {
        if (!isConfigured() || accessToken.isBlank() || mediaId.isBlank()) return null
        return runCatching {
            val resp = client.get("$baseUrl/api/v1/media/$mediaId") {
                header("Authorization", "Bearer $accessToken")
            }
            if (resp.status.value in 200..299) resp.readRawBytes() else null
        }.getOrNull()
    }

    suspend fun listContacts(
        accessToken: String,
        tab: String,
        query: String,
        offset: Int,
        limit: Int
    ): RemotePagedContactsResponse? {
        if (!isConfigured() || accessToken.isBlank()) return null
        return runCatching {
            val resp = client.get("$baseUrl/api/v1/contacts") {
                header("Authorization", "Bearer $accessToken")
                url {
                    parameters.append("tab", tab)
                    if (query.isNotBlank()) parameters.append("q", query)
                    parameters.append("offset", offset.toString())
                    parameters.append("limit", limit.toString())
                }
            }
            if (resp.status.value in 200..299) resp.body<RemotePagedContactsResponse>() else null
        }.getOrNull()
    }

    suspend fun getPublicProfile(accessToken: String, targetUserId: String): RemotePublicUserProfileResponse? {
        if (!isConfigured() || accessToken.isBlank() || targetUserId.isBlank()) return null
        return runCatching {
            val resp = client.get("$baseUrl/api/v1/contacts/$targetUserId") {
                header("Authorization", "Bearer $accessToken")
            }
            if (resp.status.value in 200..299) resp.body<RemotePublicUserProfileResponse>() else null
        }.getOrNull()
    }

    suspend fun followUser(
        accessToken: String,
        targetUserId: String,
        clientRiskHint: Int
    ): Pair<Int, RemoteFollowActionResponse?> {
        if (!isConfigured() || accessToken.isBlank()) return 0 to null
        return runCatching {
            val resp = client.post("$baseUrl/api/v1/contacts/$targetUserId/follow") {
                header("Authorization", "Bearer $accessToken")
                header("X-Telefam-Risk-Hint", clientRiskHint.toString())
            }
            val parsed = runCatching { resp.body<RemoteFollowActionResponse>() }.getOrNull()
            resp.status.value to parsed
        }.getOrDefault(500 to null)
    }

    suspend fun unfollowUser(
        accessToken: String,
        targetUserId: String,
        clientRiskHint: Int
    ): Pair<Int, RemoteFollowActionResponse?> {
        if (!isConfigured() || accessToken.isBlank()) return 0 to null
        return runCatching {
            val resp = client.delete("$baseUrl/api/v1/contacts/$targetUserId/follow") {
                header("Authorization", "Bearer $accessToken")
                header("X-Telefam-Risk-Hint", clientRiskHint.toString())
            }
            val parsed = runCatching { resp.body<RemoteFollowActionResponse>() }.getOrNull()
            resp.status.value to parsed
        }.getOrDefault(500 to null)
    }

    suspend fun listContactEdge(
        accessToken: String,
        targetUserId: String,
        edgePath: String,
        offset: Int = 0,
        limit: Int = 30
    ): RemotePagedContactsResponse? {
        if (!isConfigured() || accessToken.isBlank() || targetUserId.isBlank()) return null
        return runCatching {
            val resp = client.get("$baseUrl/api/v1/contacts/$targetUserId/$edgePath") {
                header("Authorization", "Bearer $accessToken")
                url {
                    parameters.append("offset", offset.toString())
                    parameters.append("limit", limit.toString())
                }
            }
            if (resp.status.value in 200..299) resp.body<RemotePagedContactsResponse>() else null
        }.getOrNull()
    }

    suspend fun setNickname(
        accessToken: String,
        targetUserId: String,
        nickname: String
    ): Pair<Int, RemotePublicUserProfileResponse?> {
        if (!isConfigured() || accessToken.isBlank()) return 0 to null
        return runCatching {
            val resp = client.put("$baseUrl/api/v1/contacts/$targetUserId/nickname") {
                header("Authorization", "Bearer $accessToken")
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(NicknamePayload(nickname)))
            }
            val parsed = runCatching { resp.body<RemotePublicUserProfileResponse>() }.getOrNull()
            resp.status.value to parsed
        }.getOrDefault(500 to null)
    }

    suspend fun blockUser(accessToken: String, targetUserId: String): Pair<Int, RemoteBlockResponse?> {
        if (!isConfigured() || accessToken.isBlank()) return 0 to null
        return runCatching {
            val resp = client.post("$baseUrl/api/v1/contacts/$targetUserId/block") {
                header("Authorization", "Bearer $accessToken")
            }
            val parsed = runCatching { resp.body<RemoteBlockResponse>() }.getOrNull()
            resp.status.value to parsed
        }.getOrDefault(500 to null)
    }

    suspend fun submitReport(
        accessToken: String,
        targetUserId: String,
        reason: String,
        details: String
    ): Pair<Int, RemoteReportResponse?> {
        if (!isConfigured() || accessToken.isBlank()) return 0 to null
        return runCatching {
            val resp = client.post("$baseUrl/api/v1/contacts/$targetUserId/report") {
                header("Authorization", "Bearer $accessToken")
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(ReportPayload(reason, details)))
            }
            val parsed = runCatching { resp.body<RemoteReportResponse>() }.getOrNull()
            resp.status.value to parsed
        }.getOrDefault(500 to null)
    }

    suspend fun uploadSignalBundle(accessToken: String, payload: UploadSignalBundlePayload): Boolean {
        if (!isConfigured() || accessToken.isBlank()) return false
        return runCatching {
            val resp = client.post("$baseUrl/api/v1/keys/bundle") {
                header("Authorization", "Bearer $accessToken")
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(payload))
            }
            resp.status.value in 200..299
        }.getOrDefault(false)
    }

    suspend fun fetchSignalBundleForPeer(accessToken: String, targetUserId: String): RemoteSignalBundleResponse? {
        if (!isConfigured() || accessToken.isBlank() || targetUserId.isBlank()) return null
        return runCatching {
            val resp = client.get("$baseUrl/api/v1/keys/bundle/$targetUserId") {
                header("Authorization", "Bearer $accessToken")
            }
            if (resp.status.value in 200..299) resp.body<RemoteSignalBundleResponse>() else null
        }.getOrNull()
    }

    suspend fun uploadSignalKeyBackup(accessToken: String, sealedBackupB64: String, version: Int = 1): Boolean {
        if (!isConfigured() || accessToken.isBlank() || sealedBackupB64.isBlank()) return false
        return runCatching {
            val resp = client.put("$baseUrl/api/v1/keys/backup") {
                header("Authorization", "Bearer $accessToken")
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(SignalKeyBackupPayloadDto(sealedBackupB64, version)))
            }
            resp.status.value in 200..299
        }.getOrDefault(false)
    }

    suspend fun fetchSignalKeyBackup(accessToken: String): RemoteSignalKeyBackupResponse? {
        if (!isConfigured() || accessToken.isBlank()) return null
        return runCatching {
            val resp = client.get("$baseUrl/api/v1/keys/backup") {
                header("Authorization", "Bearer $accessToken")
            }
            if (resp.status.value in 200..299) resp.body<RemoteSignalKeyBackupResponse>() else null
        }.getOrNull()
    }

    suspend fun fetchConversations(accessToken: String): RemoteConversationsResponse? {
        if (!isConfigured() || accessToken.isBlank()) return null
        return runCatching {
            val resp = client.get("$baseUrl/api/v1/chats/conversations") {
                header("Authorization", "Bearer $accessToken")
            }
            if (resp.status.value in 200..299) resp.body<RemoteConversationsResponse>() else null
        }.getOrNull()
    }

    suspend fun fetchMessages(
        accessToken: String,
        peerUserId: String,
        beforeEpochSec: Long? = null,
        limit: Int = 40
    ): RemotePagedMessagesResponse? {
        if (!isConfigured() || accessToken.isBlank() || peerUserId.isBlank()) return null
        return runCatching {
            val resp = client.get("$baseUrl/api/v1/chats/$peerUserId/messages") {
                header("Authorization", "Bearer $accessToken")
                url {
                    if (beforeEpochSec != null) parameters.append("before", beforeEpochSec.toString())
                    parameters.append("limit", limit.toString())
                }
            }
            if (resp.status.value in 200..299) resp.body<RemotePagedMessagesResponse>() else null
        }.getOrNull()
    }

    suspend fun sendEncryptedMessage(
        accessToken: String,
        peerUserId: String,
        payload: SendEncryptedMessagePayload
    ): Pair<Int, RemoteSendMessageResponse?> {
        if (!isConfigured() || accessToken.isBlank() || peerUserId.isBlank()) return 0 to null
        return runCatching {
            val resp = client.post("$baseUrl/api/v1/chats/$peerUserId/messages") {
                header("Authorization", "Bearer $accessToken")
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(payload))
            }
            val parsed = runCatching { resp.body<RemoteSendMessageResponse>() }.getOrNull()
            resp.status.value to parsed
        }.getOrDefault(500 to null)
    }

    suspend fun sendChatReceipt(
        accessToken: String,
        peerUserId: String,
        messageIds: List<String>,
        state: String
    ): Boolean {
        if (!isConfigured() || accessToken.isBlank() || peerUserId.isBlank() || messageIds.isEmpty()) return false
        return runCatching {
            val resp = client.post("$baseUrl/api/v1/chats/$peerUserId/receipt") {
                header("Authorization", "Bearer $accessToken")
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(ChatReceiptPayload(messageIds, state)))
            }
            resp.status.value in 200..299
        }.getOrDefault(false)
    }

    suspend fun fetchChatSettings(accessToken: String, peerUserId: String): RemoteChatSettingsResponse? {
        if (!isConfigured() || accessToken.isBlank() || peerUserId.isBlank()) return null
        return runCatching {
            val resp = client.get("$baseUrl/api/v1/chats/$peerUserId/settings") {
                header("Authorization", "Bearer $accessToken")
            }
            if (resp.status.value in 200..299) resp.body<RemoteChatSettingsResponse>() else null
        }.getOrNull()
    }

    suspend fun updateChatSettings(
        accessToken: String,
        peerUserId: String,
        mutedUntilEpochSec: Long,
        disappearingSeconds: Long
    ): RemoteChatSettingsResponse? {
        if (!isConfigured() || accessToken.isBlank() || peerUserId.isBlank()) return null
        return runCatching {
            val resp = client.put("$baseUrl/api/v1/chats/$peerUserId/settings") {
                header("Authorization", "Bearer $accessToken")
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(ChatSettingsPayload(mutedUntilEpochSec, disappearingSeconds)))
            }
            if (resp.status.value in 200..299) resp.body<RemoteChatSettingsResponse>() else null
        }.getOrNull()
    }

    suspend fun updateChatFolderState(
        accessToken: String,
        peerUserId: String,
        isArchived: Boolean? = null,
        isLocked: Boolean? = null,
        requestStatus: String? = null
    ): RemoteChatSettingsResponse? {
        if (!isConfigured() || accessToken.isBlank() || peerUserId.isBlank()) return null
        return runCatching {
            val resp = client.put("$baseUrl/api/v1/chats/$peerUserId/folder") {
                header("Authorization", "Bearer $accessToken")
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(ChatFolderStatePayload(isArchived, isLocked, requestStatus)))
            }
            if (resp.status.value in 200..299) resp.body<RemoteChatSettingsResponse>() else null
        }.getOrNull()
    }

    suspend fun resetLockedChats(accessToken: String): Boolean {
        if (!isConfigured() || accessToken.isBlank()) return false
        return runCatching {
            val resp = client.post("$baseUrl/api/v1/chats/locked/reset") {
                header("Authorization", "Bearer $accessToken")
            }
            resp.status.value in 200..299
        }.getOrDefault(false)
    }

    suspend fun deleteEncryptedMessage(
        accessToken: String,
        peerUserId: String,
        messageId: String
    ): Boolean {
        if (!isConfigured() || accessToken.isBlank() || peerUserId.isBlank() || messageId.isBlank()) return false
        return runCatching {
            val resp = client.delete("$baseUrl/api/v1/chats/$peerUserId/messages/$messageId") {
                header("Authorization", "Bearer $accessToken")
            }
            resp.status.value in 200..299
        }.getOrDefault(false)
    }

    suspend fun runChatWebSocketSession(
        accessToken: String,
        outgoingFrames: kotlinx.coroutines.flow.Flow<WsChatFrameDto>,
        onIncomingFrame: suspend (WsChatFrameDto) -> Unit
    ) {
        if (!isConfigured() || accessToken.isBlank()) return
        val wsUrl = baseUrl.replaceFirst("https://", "wss://").replaceFirst("http://", "ws://") + "/api/v1/ws/chat"
        client.webSocket(
            urlString = wsUrl,
            request = {
                header("Authorization", "Bearer $accessToken")
            }
        ) {
            coroutineScope {
                val senderJob = launch {
                    outgoingFrames.collect { frame ->
                        send(Frame.Text(json.encodeToString(frame)))
                    }
                }
                try {
                    for (frame in incoming) {
                        val text = (frame as? Frame.Text)?.readText() ?: continue
                        val parsed = runCatching { json.decodeFromString<WsChatFrameDto>(text) }.getOrNull() ?: continue
                        onIncomingFrame(parsed)
                    }
                } finally {
                    senderJob.cancel()
                }
            }
        }
    }

    suspend fun logout(accessToken: String) {
        if (!isConfigured() || accessToken.isBlank()) return
        runCatching {
            client.post("$baseUrl/api/v1/auth/logout") {
                header("Authorization", "Bearer $accessToken")
            }
        }
    }

    private suspend fun postSigned(path: String, bodyJson: String): HttpResponse {
        val nowSec = System.currentTimeMillis() / 1000L
        val envelope = TelefamNativeEngine.nativeBuildSignedEnvelope("POST", path, bodyJson, nowSec)
        val parts = envelope.split('|')
        return client.post("$baseUrl$path") {
            contentType(ContentType.Application.Json)
            if (parts.size == 3) {
                header("X-Telefam-Timestamp", parts[0])
                header("X-Telefam-Nonce", parts[1])
                header("X-Telefam-Signature", parts[2])
            }
            setBody(bodyJson)
        }
    }
}
