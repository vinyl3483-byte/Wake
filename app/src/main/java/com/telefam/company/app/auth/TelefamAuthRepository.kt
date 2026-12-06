package com.telefam.company.app.auth

import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import com.telefam.company.app.BuildConfig
import com.telefam.company.app.chat.ChatConversationUi
import com.telefam.company.app.chat.ChatMessageUi
import com.telefam.company.app.chat.TelefamChatRepository
import com.telefam.company.app.data.local.ContactActionOutcome
import com.telefam.company.app.data.local.ContactsFilterTab
import com.telefam.company.app.data.local.OwnerProfile
import com.telefam.company.app.data.local.OwnerProfileStore
import com.telefam.company.app.data.local.PrivacySettingsModel
import com.telefam.company.app.data.local.TelefamContact
import com.telefam.company.app.data.local.TelefamContactsStore
import com.telefam.company.app.data.local.TelefamSettingsStore
import com.telefam.company.app.media.CropViewportParams
import com.telefam.company.app.nativecore.TelefamNativeEngine
import com.telefam.company.app.network.GoogleAuthPayload
import com.telefam.company.app.network.SendOtpPayload
import com.telefam.company.app.network.TelefamAuthApiClient
import com.telefam.company.app.network.VerifyLinkPayload
import com.telefam.company.app.network.VerifyOtpPayload
import com.telefam.company.app.security.DeviceHardwareCollector
import com.telefam.company.app.stickers.StickerAtlasItem
import com.telefam.company.app.stickers.StickerAtlasTab
import com.telefam.company.app.stickers.StickerCategoryChip
import com.telefam.company.app.ui.theme.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class VerificationChannel(val code: Int, val apiName: String) {
    PHONE(0, "PHONE"),
    EMAIL(1, "EMAIL"),
    GOOGLE(2, "GOOGLE")
}

data class AuthSession(
    val isAuthenticated: Boolean,
    val userId: String = "",
    val channel: VerificationChannel = VerificationChannel.PHONE,
    val maskedIdentifier: String = "",
    val expiresAtEpochSec: Long = 0
)

sealed class SendOtpOutcome {
    data class Sent(
        val challengeId: String,
        val normalizedIdentifier: String,
        val maskedIdentifier: String,
        val cooldownSeconds: Long
    ) : SendOtpOutcome()

    data class CooldownBlocked(
        val remainingSeconds: Long,
        val message: String
    ) : SendOtpOutcome()

    data class Failure(val message: String) : SendOtpOutcome()
}

sealed class VerifyOutcome {
    data class Verified(val session: AuthSession) : VerifyOutcome()
    data class Failure(val message: String, val lockoutSeconds: Long = 0) : VerifyOutcome()
}

class TelefamAuthRepository(
    context: Context,
    private val apiClient: TelefamAuthApiClient = TelefamAuthApiClient()
) {
    private val appContext = context.applicationContext
    private val hardwareCollector = DeviceHardwareCollector(appContext)
    private val googleSignInHelper = GoogleSignInHelper(appContext)
    private val profileStore = OwnerProfileStore(appContext, apiClient)
    private val contactsStore = TelefamContactsStore(appContext, apiClient)
    private val settingsStore = TelefamSettingsStore(appContext, apiClient)
    private val chatRepository = TelefamChatRepository(appContext, apiClient)
    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val initMutex = Mutex()
    private val syncMutex = Mutex()
    @Volatile
    private var initialized = false
    @Volatile
    private var networkCallbackRegistered = false

    suspend fun ensureInitialized() = withContext(Dispatchers.IO) {
        if (initialized) return@withContext
        initMutex.withLock {
            if (initialized) return@withLock
            val masterKey = hardwareCollector.getOrCreateVaultMasterKey()
            try {
                val hwFields = hardwareCollector.collectHardwareFields()
                val vaultPath = hardwareCollector.getVaultFilePath()
                val nowSec = System.currentTimeMillis() / 1000L
                TelefamNativeEngine.nativeInit(vaultPath, masterKey, hwFields, nowSec)
                initialized = true
                registerConnectivityObserver()
            } finally {
                masterKey.fill(0)
            }
        }
    }

    private fun registerConnectivityObserver() {
        if (networkCallbackRegistered) return
        networkCallbackRegistered = true
        runCatching {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    val caps = cm.getNetworkCapabilities(network)
                    if (caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                        repoScope.launch {
                            flushPendingProfileSync()
                        }
                    }
                }
            })
        }
    }

    suspend fun getSavedSession(): AuthSession = withContext(Dispatchers.IO) {
        ensureInitialized()
        val raw = TelefamNativeEngine.nativeGetSession()
        if (raw.size >= 6 && raw[0] == "1") {
            val ch = when (raw[2]) {
                "EMAIL" -> VerificationChannel.EMAIL
                "GOOGLE" -> VerificationChannel.GOOGLE
                else -> VerificationChannel.PHONE
            }
            AuthSession(
                isAuthenticated = true,
                userId = raw[1],
                channel = ch,
                maskedIdentifier = raw[3],
                expiresAtEpochSec = raw[5].toLongOrNull() ?: 0L
            )
        } else {
            AuthSession(isAuthenticated = false)
        }
    }

    suspend fun sendOtp(
        channel: VerificationChannel,
        dialCode: String,
        rawInput: String
    ): SendOtpOutcome = withContext(Dispatchers.IO) {
        ensureInitialized()
        val nowSec = System.currentTimeMillis() / 1000L
        val normalized = when (channel) {
            VerificationChannel.PHONE -> TelefamNativeEngine.nativeNormalizePhone(dialCode, rawInput)
            VerificationChannel.EMAIL -> TelefamNativeEngine.nativeNormalizeEmail(rawInput)
            VerificationChannel.GOOGLE -> ""
        }
        if (normalized.isEmpty()) {
            return@withContext SendOtpOutcome.Failure(
                if (channel == VerificationChannel.PHONE) {
                    "Please enter a valid phone number."
                } else {
                    "Please enter a valid email address."
                }
            )
        }

        val cooldownRemaining = TelefamNativeEngine.nativeCheckSendCooldown(channel.code, normalized, nowSec)
        if (cooldownRemaining > 0L) {
            return@withContext SendOtpOutcome.CooldownBlocked(
                remainingSeconds = cooldownRemaining,
                message = TelefamNativeEngine.nativeSanitizeError(429, "RATE_LIMITED")
            )
        }

        // Release builds strictly forbid simulation and always hit the Ktor backend
        if (!apiClient.isConfigured()) {
            if (BuildConfig.DEBUG && TelefamNativeEngine.nativeIsSimulationAvailable()) {
                val res = TelefamNativeEngine.nativeDebugSimulateSendOtp(channel.code, normalized, nowSec)
                return@withContext if (res.size >= 6 && res[0] == "1") {
                    SendOtpOutcome.Sent(
                        challengeId = res[5],
                        normalizedIdentifier = res[3],
                        maskedIdentifier = res[4],
                        cooldownSeconds = res[2].toLongOrNull() ?: 60L
                    )
                } else {
                    val rem = res.getOrNull(2)?.toLongOrNull() ?: 0L
                    if (rem > 0L) {
                        SendOtpOutcome.CooldownBlocked(rem, res.getOrNull(1).orEmpty())
                    } else {
                        SendOtpOutcome.Failure(TelefamNativeEngine.nativeSanitizeError(500, ""))
                    }
                }
            }
            return@withContext SendOtpOutcome.Failure(TelefamNativeEngine.nativeSanitizeError(500, ""))
        }

        return@withContext runCatching {
            val deviceFp = TelefamNativeEngine.nativeGetDeviceFingerprint()
            val ipFp = TelefamNativeEngine.nativeGetIpFingerprint()
            val (status, resp) = apiClient.sendOtp(
                SendOtpPayload(
                    channel = channel.apiName,
                    identifier = normalized,
                    deviceFingerprint = deviceFp,
                    ipFingerprint = ipFp,
                    hardwareDigest = deviceFp
                )
            )
            if (status in 200..299 && resp.ok && !resp.challengeId.isNullOrBlank()) {
                val localCooldown = TelefamNativeEngine.nativeRecordSendSuccess(channel.code, normalized, nowSec)
                val effectiveCooldown = maxOf(localCooldown, resp.cooldownSeconds)
                SendOtpOutcome.Sent(
                    challengeId = resp.challengeId,
                    normalizedIdentifier = normalized,
                    maskedIdentifier = resp.maskedIdentifier ?: normalized,
                    cooldownSeconds = effectiveCooldown
                )
            } else if (status == 429) {
                val retryAfter = resp.retryAfterSeconds ?: 60L
                TelefamNativeEngine.nativeApplyServerCooldown(channel.code, normalized, retryAfter, nowSec)
                SendOtpOutcome.CooldownBlocked(
                    remainingSeconds = retryAfter,
                    message = TelefamNativeEngine.nativeSanitizeError(429, "RATE_LIMITED")
                )
            } else {
                SendOtpOutcome.Failure(TelefamNativeEngine.nativeSanitizeError(status, resp.code.orEmpty()))
            }
        }.getOrElse {
            SendOtpOutcome.Failure(TelefamNativeEngine.nativeSanitizeError(500, ""))
        }
    }

    suspend fun verifyOtp(challengeId: String, otp: String): VerifyOutcome = withContext(Dispatchers.IO) {
        ensureInitialized()
        if (!TelefamNativeEngine.nativeValidateOtp(otp)) {
            return@withContext VerifyOutcome.Failure("Please enter the 6-digit verification code.")
        }
        val nowSec = System.currentTimeMillis() / 1000L
        val lockRem = TelefamNativeEngine.nativeCheckVerifyAllowed(challengeId, nowSec)
        if (lockRem > 0L) {
            return@withContext VerifyOutcome.Failure(
                message = TelefamNativeEngine.nativeSanitizeError(429, "RATE_LIMITED"),
                lockoutSeconds = lockRem
            )
        }

        if (!apiClient.isConfigured()) {
            if (BuildConfig.DEBUG && TelefamNativeEngine.nativeIsSimulationAvailable()) {
                val res = TelefamNativeEngine.nativeDebugSimulateVerifyOtp(challengeId, otp, nowSec)
                return@withContext if (res.size >= 6 && res[0] == "1") {
                    val session = getSavedSession()
                    val identifierHint = res.getOrNull(6).orEmpty().ifBlank { session.maskedIdentifier }
                    profileStore.ensureDefaultProfileForUser(session.userId, session.channel, identifierHint)
                    VerifyOutcome.Verified(session)
                } else {
                    VerifyOutcome.Failure(
                        message = res.getOrNull(1).orEmpty().ifBlank {
                            TelefamNativeEngine.nativeSanitizeError(401, "INVALID_OTP")
                        },
                        lockoutSeconds = res.getOrNull(2)?.toLongOrNull() ?: 0L
                    )
                }
            }
            return@withContext VerifyOutcome.Failure(TelefamNativeEngine.nativeSanitizeError(500, ""))
        }

        return@withContext runCatching {
            val (status, resp) = apiClient.verifyOtp(
                VerifyOtpPayload(
                    challengeId = challengeId,
                    otp = otp,
                    deviceFingerprint = TelefamNativeEngine.nativeGetDeviceFingerprint(),
                    ipFingerprint = TelefamNativeEngine.nativeGetIpFingerprint()
                )
            )
            if (status in 200..299 && resp.ok && !resp.accessToken.isNullOrBlank()) {
                TelefamNativeEngine.nativeClearVerifyFailures(challengeId)
                val ch = if (resp.channel == "EMAIL") VerificationChannel.EMAIL else VerificationChannel.PHONE
                TelefamNativeEngine.nativeSaveSession(
                    userId = resp.userId.orEmpty(),
                    channel = ch.code,
                    maskedId = resp.maskedIdentifier.orEmpty(),
                    accessToken = resp.accessToken,
                    refreshToken = resp.refreshToken.orEmpty(),
                    expiresAtSec = resp.expiresAtEpochSec
                )
                val session = getSavedSession()
                profileStore.ensureDefaultProfileForUser(session.userId, session.channel, session.maskedIdentifier)
                profileStore.refreshFromRemote(session.userId, resp.accessToken)
                VerifyOutcome.Verified(session)
            } else {
                TelefamNativeEngine.nativeRecordVerifyFailure(challengeId, nowSec)
                VerifyOutcome.Failure(TelefamNativeEngine.nativeSanitizeError(status, resp.code.orEmpty()))
            }
        }.getOrElse {
            VerifyOutcome.Failure(TelefamNativeEngine.nativeSanitizeError(500, ""))
        }
    }

    suspend fun verifyEmailLinkUri(uriString: String): VerifyOutcome = withContext(Dispatchers.IO) {
        ensureInitialized()
        val token = TelefamNativeEngine.nativeExtractVerificationToken(uriString)
        if (token.isEmpty()) {
            return@withContext VerifyOutcome.Failure(TelefamNativeEngine.nativeSanitizeError(401, "INVALID_OTP"))
        }
        val nowSec = System.currentTimeMillis() / 1000L

        if (!apiClient.isConfigured()) {
            if (BuildConfig.DEBUG && TelefamNativeEngine.nativeIsSimulationAvailable()) {
                val res = TelefamNativeEngine.nativeDebugSimulateVerifyLink(token, nowSec)
                return@withContext if (res.isNotEmpty() && res[0] == "1") {
                    val session = getSavedSession()
                    val identifierHint = res.getOrNull(6).orEmpty().ifBlank { session.maskedIdentifier }
                    profileStore.ensureDefaultProfileForUser(session.userId, session.channel, identifierHint)
                    VerifyOutcome.Verified(session)
                } else {
                    VerifyOutcome.Failure(TelefamNativeEngine.nativeSanitizeError(401, "INVALID_OTP"))
                }
            }
            return@withContext VerifyOutcome.Failure(TelefamNativeEngine.nativeSanitizeError(500, ""))
        }

        return@withContext runCatching {
            val (status, resp) = apiClient.verifyLink(
                VerifyLinkPayload(
                    token = token,
                    deviceFingerprint = TelefamNativeEngine.nativeGetDeviceFingerprint(),
                    ipFingerprint = TelefamNativeEngine.nativeGetIpFingerprint()
                )
            )
            if (status in 200..299 && resp.ok && !resp.accessToken.isNullOrBlank()) {
                TelefamNativeEngine.nativeSaveSession(
                    userId = resp.userId.orEmpty(),
                    channel = VerificationChannel.EMAIL.code,
                    maskedId = resp.maskedIdentifier.orEmpty(),
                    accessToken = resp.accessToken,
                    refreshToken = resp.refreshToken.orEmpty(),
                    expiresAtSec = resp.expiresAtEpochSec
                )
                val session = getSavedSession()
                profileStore.ensureDefaultProfileForUser(session.userId, session.channel, session.maskedIdentifier)
                profileStore.refreshFromRemote(session.userId, resp.accessToken)
                VerifyOutcome.Verified(session)
            } else {
                VerifyOutcome.Failure(TelefamNativeEngine.nativeSanitizeError(status, resp.code.orEmpty()))
            }
        }.getOrElse {
            VerifyOutcome.Failure(TelefamNativeEngine.nativeSanitizeError(500, ""))
        }
    }

    suspend fun signInWithGoogle(activityContext: Context): VerifyOutcome {
        ensureInitialized()
        val credOutcome = googleSignInHelper.signIn(activityContext)
        val nowSec = System.currentTimeMillis() / 1000L

        return when (credOutcome) {
            is GoogleCredentialOutcome.Success -> {
                if (!apiClient.isConfigured()) {
                    if (BuildConfig.DEBUG && TelefamNativeEngine.nativeIsSimulationAvailable()) {
                        val res = withContext(Dispatchers.IO) {
                            TelefamNativeEngine.nativeDebugSimulateGoogleAuth(credOutcome.emailHint, nowSec)
                        }
                        if (res.isNotEmpty() && res[0] == "1") {
                            val session = getSavedSession()
                            profileStore.ensureDefaultProfileForUser(session.userId, session.channel, credOutcome.emailHint)
                            return VerifyOutcome.Verified(session)
                        }
                    }
                    return VerifyOutcome.Failure(TelefamNativeEngine.nativeSanitizeError(500, ""))
                }
                withContext(Dispatchers.IO) {
                    runCatching {
                        val deviceFp = TelefamNativeEngine.nativeGetDeviceFingerprint()
                        val detectedCountry = profileStore.detectDeviceCountryIso2()
                        val (status, resp) = apiClient.authenticateGoogle(
                            GoogleAuthPayload(
                                idToken = credOutcome.idToken,
                                deviceFingerprint = deviceFp,
                                ipFingerprint = TelefamNativeEngine.nativeGetIpFingerprint(),
                                hardwareDigest = deviceFp,
                                detectedCountryCode = detectedCountry
                            )
                        )
                        if (status in 200..299 && resp.ok && !resp.accessToken.isNullOrBlank()) {
                            TelefamNativeEngine.nativeSaveSession(
                                userId = resp.userId.orEmpty(),
                                channel = VerificationChannel.GOOGLE.code,
                                maskedId = resp.maskedIdentifier.orEmpty(),
                                accessToken = resp.accessToken,
                                refreshToken = resp.refreshToken.orEmpty(),
                                expiresAtSec = resp.expiresAtEpochSec
                            )
                            val session = getSavedSession()
                            profileStore.ensureDefaultProfileForUser(session.userId, session.channel, credOutcome.emailHint)
                            profileStore.refreshFromRemote(session.userId, resp.accessToken)
                            VerifyOutcome.Verified(session)
                        } else {
                            VerifyOutcome.Failure(TelefamNativeEngine.nativeSanitizeError(status, resp.code.orEmpty()))
                        }
                    }.getOrElse {
                        VerifyOutcome.Failure(TelefamNativeEngine.nativeSanitizeError(500, ""))
                    }
                }
            }
            GoogleCredentialOutcome.CancelledOrUnavailable -> {
                if (BuildConfig.DEBUG && !apiClient.isConfigured() && TelefamNativeEngine.nativeIsSimulationAvailable()) {
                    val res = withContext(Dispatchers.IO) {
                        TelefamNativeEngine.nativeDebugSimulateGoogleAuth("telefam.debug@gmail.com", nowSec)
                    }
                    if (res.isNotEmpty() && res[0] == "1") {
                        val session = getSavedSession()
                        profileStore.ensureDefaultProfileForUser(session.userId, session.channel, "telefam.debug@gmail.com")
                        return VerifyOutcome.Verified(session)
                    }
                }
                VerifyOutcome.Failure(TelefamNativeEngine.nativeSanitizeError(401, ""))
            }
            GoogleCredentialOutcome.Error -> {
                VerifyOutcome.Failure(TelefamNativeEngine.nativeSanitizeError(500, ""))
            }
        }
    }

    suspend fun signOut() = withContext(Dispatchers.IO) {
        ensureInitialized()
        val raw = TelefamNativeEngine.nativeGetSession()
        val userId = if (raw.size >= 2) raw[1] else ""
        val access = if (raw.size >= 5) raw[4] else ""
        if (access.isNotBlank()) {
            apiClient.logout(access)
        }
        if (userId.isNotBlank()) {
            profileStore.clearUserCache(userId)
            contactsStore.clearOwnerContactsCache(userId)
            settingsStore.clearUserSettingsCache(userId)
            chatRepository.clearUserChatCache(userId)
        }
        TelefamNativeEngine.nativeResetLockedChatsPassword()
        TelefamNativeEngine.nativeClearSession()
    }

    fun formatCountdown(seconds: Long): String = TelefamNativeEngine.nativeFormatCountdown(seconds)

    fun activeCooldownSeconds(channel: VerificationChannel, dialCode: String, rawInput: String): Long {
        if (!initialized) return 0L
        val normalized = when (channel) {
            VerificationChannel.PHONE -> TelefamNativeEngine.nativeNormalizePhone(dialCode, rawInput)
            VerificationChannel.EMAIL -> TelefamNativeEngine.nativeNormalizeEmail(rawInput)
            VerificationChannel.GOOGLE -> ""
        }
        if (normalized.isEmpty()) return 0L
        val nowSec = System.currentTimeMillis() / 1000L
        return TelefamNativeEngine.nativeCheckSendCooldown(channel.code, normalized, nowSec)
    }

    suspend fun getSavedThemeMode(): ThemeMode = withContext(Dispatchers.IO) {
        ensureInitialized()
        ThemeMode.fromCode(TelefamNativeEngine.nativeGetThemeMode())
    }

    suspend fun getSavedThemePreset(): String = withContext(Dispatchers.IO) {
        ensureInitialized()
        TelefamNativeEngine.nativeGetThemePreset().ifBlank { "classic_telefam" }
    }

    suspend fun getSavedBubbleStyle(): String = withContext(Dispatchers.IO) {
        ensureInitialized()
        TelefamNativeEngine.nativeGetBubbleStyle().ifBlank { "crimson_classic" }
    }

    suspend fun saveThemeMode(mode: ThemeMode) = withContext(Dispatchers.IO) {
        ensureInitialized()
        TelefamNativeEngine.nativeSetThemeMode(mode.nativeCode)
        val raw = TelefamNativeEngine.nativeGetSession()
        val userId = if (raw.size >= 2) raw[1] else ""
        val preset = getSavedThemePreset()
        val bubble = getSavedBubbleStyle()
        if (userId.isNotBlank()) {
            settingsStore.enqueueAppearanceSync(userId, mode.apiName, preset, bubble)
        }
        flushPendingProfileSync()
    }

    suspend fun saveAppearanceOfflineFirst(
        mode: ThemeMode,
        themePresetId: String,
        bubbleStyleId: String
    ): Pair<String, String> = withContext(Dispatchers.IO) {
        ensureInitialized()
        val cleanPreset = TelefamNativeEngine.nativeSanitizeThemePreset(themePresetId)
        val cleanBubble = TelefamNativeEngine.nativeSanitizeBubbleStyle(bubbleStyleId)
        TelefamNativeEngine.nativeSetThemeMode(mode.nativeCode)
        TelefamNativeEngine.nativeSetThemePreset(cleanPreset)
        TelefamNativeEngine.nativeSetBubbleStyle(cleanBubble)
        val raw = TelefamNativeEngine.nativeGetSession()
        val userId = if (raw.size >= 2) raw[1] else ""
        if (userId.isNotBlank()) {
            settingsStore.enqueueAppearanceSync(userId, mode.apiName, cleanPreset, cleanBubble)
            flushPendingProfileSync()
        }
        cleanPreset to cleanBubble
    }

    suspend fun getSavedLastTab(): Int = withContext(Dispatchers.IO) {
        ensureInitialized()
        TelefamNativeEngine.nativeGetLastTab().coerceIn(0, 4)
    }

    suspend fun saveLastTab(tabIndex: Int) = withContext(Dispatchers.IO) {
        ensureInitialized()
        TelefamNativeEngine.nativeSetLastTab(tabIndex.coerceIn(0, 4))
    }

    suspend fun syncHomeBootstrapIfOnline(): Triple<ThemeMode, String, String>? = withContext(Dispatchers.IO) {
        ensureInitialized()
        val raw = TelefamNativeEngine.nativeGetSession()
        val userId = if (raw.size >= 2) raw[1] else ""
        val access = if (raw.size >= 5) raw[4] else ""
        if (access.isBlank()) return@withContext null
        val resp = apiClient.fetchHomeBootstrap(access) ?: return@withContext null
        val mode = ThemeMode.fromApi(resp.themeMode)
        val preset = TelefamNativeEngine.nativeSanitizeThemePreset(resp.themePresetId)
        val bubble = TelefamNativeEngine.nativeSanitizeBubbleStyle(resp.bubbleStyleId)
        TelefamNativeEngine.nativeSetThemeMode(mode.nativeCode)
        TelefamNativeEngine.nativeSetThemePreset(preset)
        TelefamNativeEngine.nativeSetBubbleStyle(bubble)
        if (userId.isNotBlank() && resp.privacySettings != null) {
            settingsStore.cacheRemotePrivacyIfIdle(userId, resp.privacySettings)
        }
        Triple(mode, preset, bubble)
    }

    fun observePrivacySettings(userId: String): Flow<PrivacySettingsModel> =
        settingsStore.observePrivacySettings(userId)

    suspend fun updatePrivacyOfflineFirst(model: PrivacySettingsModel): PrivacySettingsModel =
        withContext(Dispatchers.IO) {
            ensureInitialized()
            val raw = TelefamNativeEngine.nativeGetSession()
            val userId = if (raw.size >= 2) raw[1] else ""
            if (userId.isBlank()) return@withContext model
            val saved = settingsStore.updatePrivacyOfflineFirst(userId, model)
            flushPendingProfileSync()
            saved
        }

    suspend fun refreshPrivacySettings(): PrivacySettingsModel = withContext(Dispatchers.IO) {
        ensureInitialized()
        val raw = TelefamNativeEngine.nativeGetSession()
        if (raw.size < 6 || raw[0] != "1") return@withContext PrivacySettingsModel()
        settingsStore.refreshPrivacyFromRemote(raw[1], raw[4])
    }

    fun observeOwnerProfile(userId: String): Flow<OwnerProfile?> = profileStore.observeProfile(userId)

    suspend fun ensureCachedOwnerProfile(session: AuthSession): OwnerProfile = withContext(Dispatchers.IO) {
        ensureInitialized()
        profileStore.ensureDefaultProfileForUser(
            userId = session.userId,
            channel = session.channel,
            identifierHint = session.maskedIdentifier
        )
    }

    suspend fun updateProfileOfflineFirst(
        displayName: String,
        username: String,
        bio: String,
        countryCode: String,
        gender: String
    ): OwnerProfile? = withContext(Dispatchers.IO) {
        ensureInitialized()
        val session = getSavedSession()
        if (!session.isAuthenticated) return@withContext null
        val updated = profileStore.updateProfileOfflineFirst(
            userId = session.userId,
            rawDisplayName = displayName,
            rawUsername = username,
            rawBio = bio,
            rawCountryCode = countryCode,
            rawGender = gender
        )
        flushPendingProfileSync()
        updated
    }

    suspend fun updateAvatarOfflineFirst(
        sourceBitmap: Bitmap,
        crop: CropViewportParams
    ): OwnerProfile? = withContext(Dispatchers.IO) {
        ensureInitialized()
        val session = getSavedSession()
        if (!session.isAuthenticated) return@withContext null
        val updated = profileStore.saveAvatarOfflineFirst(session.userId, sourceBitmap, crop)
        flushPendingProfileSync()
        updated
    }

    suspend fun addBackgroundOfflineFirst(uri: Uri): OwnerProfile? = withContext(Dispatchers.IO) {
        ensureInitialized()
        val session = getSavedSession()
        if (!session.isAuthenticated) return@withContext null
        val updated = profileStore.addBackgroundOfflineFirst(session.userId, uri)
        flushPendingProfileSync()
        updated
    }

    suspend fun removeBackgroundOfflineFirst(index: Int): OwnerProfile? = withContext(Dispatchers.IO) {
        ensureInitialized()
        val session = getSavedSession()
        if (!session.isAuthenticated) return@withContext null
        val updated = profileStore.removeBackgroundOfflineFirst(session.userId, index)
        flushPendingProfileSync()
        updated
    }

    suspend fun refreshOwnerProfile(): OwnerProfile? = withContext(Dispatchers.IO) {
        ensureInitialized()
        val raw = TelefamNativeEngine.nativeGetSession()
        if (raw.size < 6 || raw[0] != "1") return@withContext null
        val userId = raw[1]
        val access = raw[4]
        profileStore.refreshFromRemote(userId, access)
    }

    suspend fun flushPendingProfileSync(): Boolean = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            ensureInitialized()
            val raw = TelefamNativeEngine.nativeGetSession()
            if (raw.size < 6 || raw[0] != "1") return@withLock true
            val userId = raw[1]
            val access = raw[4]
            val profileOk = profileStore.flushPendingSync(userId, access)
            val contactsOk = contactsStore.flushPendingContactOps(userId, access)
            val settingsOk = settingsStore.flushPendingSync(userId, access)
            val chatOk = chatRepository.flushPendingChatOps(userId, access)
            profileOk && contactsOk && settingsOk && chatOk
        }
    }

    fun observeActiveContacts(ownerUserId: String): Flow<List<TelefamContact>> =
        contactsStore.observeActiveContacts(ownerUserId)

    fun observeContact(ownerUserId: String, targetUserId: String): Flow<TelefamContact?> =
        contactsStore.observeContact(ownerUserId, targetUserId)

    suspend fun fetchContactsPage(
        tab: ContactsFilterTab,
        query: String,
        offset: Int,
        limit: Int
    ): Pair<List<TelefamContact>, Boolean> = withContext(Dispatchers.IO) {
        ensureInitialized()
        val raw = TelefamNativeEngine.nativeGetSession()
        if (raw.size < 6 || raw[0] != "1") return@withContext emptyList<TelefamContact>() to false
        contactsStore.fetchContactsPage(raw[1], raw[4], tab, query, offset, limit)
    }

    fun filterContactsLocal(
        all: List<TelefamContact>,
        tab: ContactsFilterTab,
        query: String
    ): List<TelefamContact> = contactsStore.filterContactsLocal(all, tab, query)

    suspend fun refreshPublicProfile(targetUserId: String): TelefamContact? = withContext(Dispatchers.IO) {
        ensureInitialized()
        val raw = TelefamNativeEngine.nativeGetSession()
        if (raw.size < 6 || raw[0] != "1") return@withContext null
        contactsStore.refreshPublicProfile(raw[1], targetUserId, raw[4])
    }

    suspend fun toggleFollowOfflineFirst(targetUserId: String, shouldFollow: Boolean): ContactActionOutcome =
        withContext(Dispatchers.IO) {
            ensureInitialized()
            val raw = TelefamNativeEngine.nativeGetSession()
            if (raw.size < 6 || raw[0] != "1") {
                return@withContext ContactActionOutcome.Error(TelefamNativeEngine.nativeSanitizeContactError(401, ""))
            }
            contactsStore.toggleFollowOfflineFirst(raw[1], targetUserId, shouldFollow, raw[4])
        }

    suspend fun setContactNicknameOfflineFirst(targetUserId: String, nickname: String): ContactActionOutcome =
        withContext(Dispatchers.IO) {
            ensureInitialized()
            val raw = TelefamNativeEngine.nativeGetSession()
            if (raw.size < 6 || raw[0] != "1") {
                return@withContext ContactActionOutcome.Error(TelefamNativeEngine.nativeSanitizeContactError(401, ""))
            }
            contactsStore.setNicknameOfflineFirst(raw[1], targetUserId, nickname, raw[4])
        }

    suspend fun blockContactOfflineFirst(targetUserId: String): ContactActionOutcome =
        withContext(Dispatchers.IO) {
            ensureInitialized()
            val raw = TelefamNativeEngine.nativeGetSession()
            if (raw.size < 6 || raw[0] != "1") {
                return@withContext ContactActionOutcome.Error(TelefamNativeEngine.nativeSanitizeContactError(401, ""))
            }
            contactsStore.blockUserOfflineFirst(raw[1], targetUserId, raw[4])
        }

    suspend fun submitReportOfflineFirst(
        targetUserId: String,
        reason: String,
        details: String
    ): ContactActionOutcome = withContext(Dispatchers.IO) {
        ensureInitialized()
        val raw = TelefamNativeEngine.nativeGetSession()
        if (raw.size < 6 || raw[0] != "1") {
            return@withContext ContactActionOutcome.Error(TelefamNativeEngine.nativeSanitizeContactError(401, ""))
        }
        contactsStore.submitReportOfflineFirst(raw[1], targetUserId, reason, details, raw[4])
    }

    suspend fun fetchContactEdgeList(targetUserId: String, edgePath: String): List<TelefamContact> =
        withContext(Dispatchers.IO) {
            ensureInitialized()
            val raw = TelefamNativeEngine.nativeGetSession()
            if (raw.size < 6 || raw[0] != "1") return@withContext emptyList()
            contactsStore.fetchContactEdgeList(raw[1], targetUserId, edgePath, raw[4])
        }

    fun buildProfileShareLink(username: String): String =
        TelefamNativeEngine.nativeBuildProfileShareLink(username)

    suspend fun startChatRealtime() = withContext(Dispatchers.IO) {
        ensureInitialized()
        val raw = TelefamNativeEngine.nativeGetSession()
        if (raw.size >= 6 && raw[0] == "1") {
            chatRepository.startRealtimeSession(raw[1], raw[4])
        }
    }

    fun updateChatPrivacySnapshot(privacy: PrivacySettingsModel) {
        chatRepository.currentPrivacySettings = privacy
    }

    fun observeConversations(ownerUserId: String): Flow<List<ChatConversationUi>> =
        chatRepository.observeConversations(ownerUserId)

    fun observeMessages(ownerUserId: String, peerUserId: String): Flow<List<ChatMessageUi>> =
        chatRepository.observeMessages(ownerUserId, peerUserId)

    suspend fun refreshConversations() = withContext(Dispatchers.IO) {
        ensureInitialized()
        val raw = TelefamNativeEngine.nativeGetSession()
        if (raw.size >= 6 && raw[0] == "1") {
            chatRepository.refreshConversationsFromRemote(raw[1], raw[4])
        }
    }

    suspend fun openChatWithPeer(peer: TelefamContact) = withContext(Dispatchers.IO) {
        ensureInitialized()
        val raw = TelefamNativeEngine.nativeGetSession()
        if (raw.size >= 6 && raw[0] == "1") {
            chatRepository.activeChatPeerId = peer.userId
            chatRepository.ensureConversationExists(raw[1], peer)
            chatRepository.signalManager.ensureReadyAndSynced(raw[1], raw[4])
            chatRepository.refreshChatHistory(raw[1], peer.userId, raw[4])
        }
    }

    fun closeActiveChat() {
        chatRepository.activeChatPeerId = null
    }

    suspend fun sendChatTextMessage(
        peer: TelefamContact,
        text: String,
        replyTo: ChatMessageUi?,
        disappearingSeconds: Long
    ): Boolean = withContext(Dispatchers.IO) {
        ensureInitialized()
        val raw = TelefamNativeEngine.nativeGetSession()
        if (raw.size < 6 || raw[0] != "1") return@withContext false
        chatRepository.sendTextMessage(raw[1], peer, raw[4], text, replyTo, disappearingSeconds)
    }

    suspend fun sendChatStickerItem(
        peer: TelefamContact,
        item: StickerAtlasItem,
        replyTo: ChatMessageUi?,
        disappearingSeconds: Long
    ): Boolean = withContext(Dispatchers.IO) {
        ensureInitialized()
        val raw = TelefamNativeEngine.nativeGetSession()
        if (raw.size < 6 || raw[0] != "1") return@withContext false
        chatRepository.sendStickerItem(raw[1], peer, raw[4], item, replyTo, disappearingSeconds)
    }

    suspend fun markChatRead(peerUserId: String, privacy: PrivacySettingsModel) = withContext(Dispatchers.IO) {
        ensureInitialized()
        val raw = TelefamNativeEngine.nativeGetSession()
        if (raw.size >= 6 && raw[0] == "1") {
            chatRepository.markConversationRead(raw[1], peerUserId, privacy, raw[4])
        }
    }

    suspend fun updateChatSettingsOfflineFirst(
        peerUserId: String,
        mutedUntilEpochSec: Long,
        disappearingSeconds: Long
    ) = withContext(Dispatchers.IO) {
        ensureInitialized()
        val raw = TelefamNativeEngine.nativeGetSession()
        if (raw.size >= 6 && raw[0] == "1") {
            chatRepository.updateChatSettingsOfflineFirst(raw[1], peerUserId, mutedUntilEpochSec, disappearingSeconds, raw[4])
        }
    }

    suspend fun loadSafetyNumber(peerUserId: String): Pair<String, Boolean> = withContext(Dispatchers.IO) {
        ensureInitialized()
        val raw = TelefamNativeEngine.nativeGetSession()
        if (raw.size < 6 || raw[0] != "1") return@withContext "" to false
        chatRepository.getOrComputeSafetyNumber(raw[1], peerUserId, raw[4])
    }

    suspend fun markSafetyNumberVerified(peerUserId: String) = withContext(Dispatchers.IO) {
        ensureInitialized()
        val raw = TelefamNativeEngine.nativeGetSession()
        if (raw.size >= 6 && raw[0] == "1") {
            chatRepository.markSafetyNumberVerified(raw[1], peerUserId)
        }
    }

    suspend fun fetchStickerCategories(): List<StickerCategoryChip> =
        chatRepository.stickerRepository.fetchCategories()

    suspend fun searchStickers(tab: StickerAtlasTab, query: String, page: Int): Pair<List<StickerAtlasItem>, Boolean> =
        chatRepository.stickerRepository.searchStickers(tab, query, page, 30)

    suspend fun fetchGreetingSticker(): StickerAtlasItem? =
        chatRepository.stickerRepository.fetchGreetingSticker()

    suspend fun loadReactionEmojiPool(): List<String> =
        chatRepository.stickerRepository.loadReactionEmojiPool()

    suspend fun toggleMessageReaction(peer: TelefamContact, message: ChatMessageUi, emoji: String) =
        withContext(Dispatchers.IO) {
            ensureInitialized()
            val raw = TelefamNativeEngine.nativeGetSession()
            if (raw.size >= 6 && raw[0] == "1") {
                chatRepository.toggleReaction(raw[1], peer, raw[4], message, emoji)
            }
        }

    suspend fun editChatTextMessage(peer: TelefamContact, message: ChatMessageUi, newText: String): Boolean =
        withContext(Dispatchers.IO) {
            ensureInitialized()
            val raw = TelefamNativeEngine.nativeGetSession()
            if (raw.size < 6 || raw[0] != "1") return@withContext false
            chatRepository.editTextMessage(raw[1], peer, raw[4], message, newText)
        }

    suspend fun togglePinChatMessage(peer: TelefamContact, message: ChatMessageUi) =
        withContext(Dispatchers.IO) {
            ensureInitialized()
            val raw = TelefamNativeEngine.nativeGetSession()
            if (raw.size >= 6 && raw[0] == "1") {
                chatRepository.togglePinMessage(raw[1], peer, raw[4], message)
            }
        }

    suspend fun forwardChatMessage(sourceMessage: ChatMessageUi, targets: List<TelefamContact>): Boolean =
        withContext(Dispatchers.IO) {
            ensureInitialized()
            val raw = TelefamNativeEngine.nativeGetSession()
            if (raw.size < 6 || raw[0] != "1") return@withContext false
            chatRepository.forwardMessage(raw[1], sourceMessage, targets, raw[4])
        }

    suspend fun deleteChatMessageForMe(peerUserId: String, message: ChatMessageUi) =
        withContext(Dispatchers.IO) {
            ensureInitialized()
            val raw = TelefamNativeEngine.nativeGetSession()
            if (raw.size >= 6 && raw[0] == "1") {
                chatRepository.deleteMessageForMe(raw[1], peerUserId, message)
            }
        }

    suspend fun deleteChatMessageForEveryone(peer: TelefamContact, message: ChatMessageUi) =
        withContext(Dispatchers.IO) {
            ensureInitialized()
            val raw = TelefamNativeEngine.nativeGetSession()
            if (raw.size >= 6 && raw[0] == "1") {
                chatRepository.deleteMessageForEveryone(raw[1], peer, raw[4], message)
            }
        }

    suspend fun hasLockedChatsPassword(): Boolean = withContext(Dispatchers.IO) {
        ensureInitialized()
        TelefamNativeEngine.nativeHasLockedChatsPassword()
    }

    suspend fun createLockedChatsPassword(passcode: String, confirmPasscode: String): Pair<Boolean, String> =
        withContext(Dispatchers.IO) {
            ensureInitialized()
            val res = TelefamNativeEngine.nativeCreateLockedChatsPassword(passcode, confirmPasscode)
            val ok = res.getOrNull(0) == "1"
            val msg = res.getOrNull(1).orEmpty()
            ok to msg
        }

    suspend fun verifyLockedChatsPassword(passcode: String): Triple<Boolean, String, Long> =
        withContext(Dispatchers.IO) {
            ensureInitialized()
            val nowSec = System.currentTimeMillis() / 1000L
            val res = TelefamNativeEngine.nativeVerifyLockedChatsPassword(passcode, nowSec)
            val ok = res.getOrNull(0) == "1"
            val msg = res.getOrNull(1).orEmpty()
            val cooldown = res.getOrNull(2)?.toLongOrNull() ?: 0L
            Triple(ok, msg, cooldown)
        }

    suspend fun changeLockedChatsPassword(
        currentPasscode: String,
        newPasscode: String,
        confirmPasscode: String
    ): Triple<Boolean, String, Long> = withContext(Dispatchers.IO) {
        ensureInitialized()
        val nowSec = System.currentTimeMillis() / 1000L
        val res = TelefamNativeEngine.nativeChangeLockedChatsPassword(
            currentPasscode,
            newPasscode,
            confirmPasscode,
            nowSec
        )
        val ok = res.getOrNull(0) == "1"
        val msg = res.getOrNull(1).orEmpty()
        val cooldown = res.getOrNull(2)?.toLongOrNull() ?: 0L
        Triple(ok, msg, cooldown)
    }

    suspend fun setConversationArchived(peerUserId: String, isArchived: Boolean) =
        withContext(Dispatchers.IO) {
            ensureInitialized()
            val raw = TelefamNativeEngine.nativeGetSession()
            if (raw.size >= 6 && raw[0] == "1") {
                chatRepository.setConversationArchivedOfflineFirst(raw[1], peerUserId, isArchived, raw[4])
            }
        }

    suspend fun setConversationLocked(peerUserId: String, isLocked: Boolean) =
        withContext(Dispatchers.IO) {
            ensureInitialized()
            val raw = TelefamNativeEngine.nativeGetSession()
            if (raw.size >= 6 && raw[0] == "1") {
                chatRepository.setConversationLockedOfflineFirst(raw[1], peerUserId, isLocked, raw[4])
            }
        }

    suspend fun respondToMessageRequest(peerUserId: String, accept: Boolean) =
        withContext(Dispatchers.IO) {
            ensureInitialized()
            val raw = TelefamNativeEngine.nativeGetSession()
            if (raw.size >= 6 && raw[0] == "1") {
                chatRepository.respondToMessageRequestOfflineFirst(raw[1], peerUserId, accept, raw[4])
            }
        }

    suspend fun resetLockedChatsEverything() = withContext(Dispatchers.IO) {
        ensureInitialized()
        val raw = TelefamNativeEngine.nativeGetSession()
        if (raw.size >= 6 && raw[0] == "1") {
            chatRepository.resetLockedChatsEverything(raw[1], raw[4])
        } else {
            TelefamNativeEngine.nativeResetLockedChatsPassword()
        }
    }
}
