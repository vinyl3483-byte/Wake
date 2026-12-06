package com.telefam.company.app.data.local

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Base64
import com.telefam.company.app.BuildConfig
import com.telefam.company.app.auth.VerificationChannel
import com.telefam.company.app.media.CropViewportParams
import com.telefam.company.app.media.TelefamImageSanitizer
import com.telefam.company.app.nativecore.TelefamNativeEngine
import com.telefam.company.app.network.RemoteProfileDto
import com.telefam.company.app.network.TelefamAuthApiClient
import com.telefam.company.app.network.UpdateProfilePayload
import com.telefam.company.app.network.UploadMediaPayload
import com.telefam.company.app.security.CountryDeviceDetector
import com.telefam.company.app.sync.ProfileSyncWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class OwnerProfile(
    val userId: String,
    val displayName: String,
    val username: String,
    val bio: String = "",
    val countryCode: String = "KE",
    val countryTrustedByPhone: Boolean = false,
    val gender: String = "UNSPECIFIED",
    val avatarMediaId: String? = null,
    val avatarLocalFile: String = "",
    val backgroundMediaIds: List<String> = emptyList(),
    val backgroundLocalFiles: List<String> = emptyList(),
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val pendingSync: Boolean = false,
    val updatedAtEpochSec: Long = 0L
)

@Serializable
private data class QueuedMediaOpPayload(
    val localFileName: String = "",
    val extension: String = "jpg",
    val fingerprint: String = "",
    val targetMediaId: String = ""
)

class OwnerProfileStore(
    context: Context,
    private val apiClient: TelefamAuthApiClient
) {
    private val appContext = context.applicationContext
    private val dao = TelefamDatabase.getInstance(appContext).profileDao()
    private val countryDetector = CountryDeviceDetector(appContext)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun observeProfile(userId: String): Flow<OwnerProfile?> {
        return dao.observeProfile(userId).map { entity ->
            entity?.let { decryptEntityToModel(it) }
        }
    }

    suspend fun getCachedProfile(userId: String): OwnerProfile? = withContext(Dispatchers.IO) {
        val entity = dao.getProfile(userId) ?: return@withContext null
        decryptEntityToModel(entity)
    }

    fun detectDeviceCountryIso2(): String = countryDetector.detectCountryIso2()

    suspend fun ensureDefaultProfileForUser(
        userId: String,
        channel: VerificationChannel,
        identifierHint: String
    ): OwnerProfile = withContext(Dispatchers.IO) {
        val existing = dao.getProfile(userId)?.let { decryptEntityToModel(it) }
        if (existing != null) return@withContext existing

        val nowSec = System.currentTimeMillis() / 1000L
        val displayName: String
        val username: String
        val countryCode: String
        val trustedByPhone: Boolean

        if (channel == VerificationChannel.PHONE) {
            displayName = TelefamNativeEngine.nativeGeneratePhoneDisplayName()
            username = TelefamNativeEngine.nativeGenerateRandomUsername()
            countryCode = TelefamNativeEngine.nativeCountryFromPhone(identifierHint)
            trustedByPhone = true
        } else {
            displayName = TelefamNativeEngine.nativeExtractEmailPrefixName(identifierHint)
            val baseUser = TelefamNativeEngine.nativeExtractEmailPrefixUsername(identifierHint).removePrefix("@")
            val randNum = TelefamNativeEngine.nativeGenerateRandomUsername().removePrefix("@tele")
            username = "@${baseUser.take(15)}$randNum"
            countryCode = countryDetector.detectCountryIso2()
            trustedByPhone = false
        }

        val payload = OwnerProfilePayload(
            userId = userId,
            displayName = displayName,
            username = username,
            bio = "",
            countryCode = countryCode,
            countryTrustedByPhone = trustedByPhone,
            gender = "UNSPECIFIED",
            avatarMediaId = null,
            backgroundMediaIds = emptyList(),
            followersCount = 0L,
            followingCount = 0L,
            updatedAtEpochSec = nowSec
        )
        persistEncryptedEntity(
            payload = payload,
            avatarLocalFile = "",
            backgroundLocalFiles = emptyList(),
            pendingSync = false,
            lastSyncedAt = nowSec
        )
        decryptEntityToModel(dao.getProfile(userId)!!)!!
    }

    suspend fun updateProfileOfflineFirst(
        userId: String,
        rawDisplayName: String,
        rawUsername: String,
        rawBio: String,
        rawCountryCode: String,
        rawGender: String
    ): OwnerProfile? = withContext(Dispatchers.IO) {
        val entity = dao.getProfile(userId) ?: return@withContext null
        val current = decryptPayload(entity) ?: return@withContext null
        val nowSec = System.currentTimeMillis() / 1000L

        val cleanName = TelefamNativeEngine.nativeSanitizeDisplayName(rawDisplayName)
        val cleanUsername = TelefamNativeEngine.nativeSanitizeUsername(rawUsername)
        val cleanBio = TelefamNativeEngine.nativeSanitizeBio(rawBio)
        val cleanGender = TelefamNativeEngine.nativeSanitizeGender(rawGender)
        val cleanCountry = if (current.countryTrustedByPhone) {
            current.countryCode
        } else {
            TelefamNativeEngine.nativeSanitizeCountryCode(rawCountryCode)
        }

        val updatedPayload = current.copy(
            displayName = cleanName,
            username = cleanUsername,
            bio = cleanBio,
            countryCode = cleanCountry,
            gender = cleanGender,
            updatedAtEpochSec = nowSec
        )
        val existingBgFiles = decodeLocalList(entity.backgroundLocalFilesJson)
        persistEncryptedEntity(
            payload = updatedPayload,
            avatarLocalFile = entity.avatarLocalFile,
            backgroundLocalFiles = existingBgFiles,
            pendingSync = true,
            lastSyncedAt = entity.lastSyncedAtEpochSec
        )

        val opBody = json.encodeToString(
            UpdateProfilePayload(
                displayName = cleanName,
                username = cleanUsername,
                bio = cleanBio,
                countryCode = cleanCountry,
                gender = cleanGender
            )
        )
        dao.deletePendingByType(userId, "UPDATE_PROFILE")
        enqueueEncryptedOp(userId, "UPDATE_PROFILE", opBody, nowSec)
        ProfileSyncWorker.schedule(appContext)

        decryptEntityToModel(dao.getProfile(userId)!!)
    }

    suspend fun saveAvatarOfflineFirst(
        userId: String,
        sourceBitmap: Bitmap,
        crop: CropViewportParams
    ): OwnerProfile? = withContext(Dispatchers.IO) {
        val entity = dao.getProfile(userId) ?: return@withContext null
        val current = decryptPayload(entity) ?: return@withContext null
        val sanitized = TelefamImageSanitizer.cropAndSanitizeAvatar(appContext, sourceBitmap, crop, userId)
            ?: return@withContext null
        val nowSec = System.currentTimeMillis() / 1000L

        if (entity.avatarLocalFile.isNotBlank() && entity.avatarLocalFile != sanitized.localFileName) {
            TelefamImageSanitizer.deleteLocalMediaFile(appContext, userId, entity.avatarLocalFile)
        }

        val updatedPayload = current.copy(
            avatarMediaId = sanitized.mediaId,
            updatedAtEpochSec = nowSec
        )
        persistEncryptedEntity(
            payload = updatedPayload,
            avatarLocalFile = sanitized.localFileName,
            backgroundLocalFiles = decodeLocalList(entity.backgroundLocalFilesJson),
            pendingSync = true,
            lastSyncedAt = entity.lastSyncedAtEpochSec
        )

        val opBody = json.encodeToString(
            QueuedMediaOpPayload(
                localFileName = sanitized.localFileName,
                extension = sanitized.extension,
                fingerprint = sanitized.sha256Fingerprint,
                targetMediaId = sanitized.mediaId
            )
        )
        dao.deletePendingByType(userId, "UPLOAD_AVATAR")
        enqueueEncryptedOp(userId, "UPLOAD_AVATAR", opBody, nowSec)
        ProfileSyncWorker.schedule(appContext)

        decryptEntityToModel(dao.getProfile(userId)!!)
    }

    suspend fun addBackgroundOfflineFirst(
        userId: String,
        uri: Uri
    ): OwnerProfile? = withContext(Dispatchers.IO) {
        val entity = dao.getProfile(userId) ?: return@withContext null
        val current = decryptPayload(entity) ?: return@withContext null
        val sanitized = TelefamImageSanitizer.sanitizeBackgroundFromUri(appContext, uri, userId)
            ?: return@withContext null
        val nowSec = System.currentTimeMillis() / 1000L

        val bgIds = current.backgroundMediaIds.toMutableList()
        val bgFiles = decodeLocalList(entity.backgroundLocalFilesJson).toMutableList()

        if (bgIds.size >= 5) {
            bgIds.removeAt(0)
        }
        if (bgFiles.size >= 5) {
            val evictedFile = bgFiles.removeAt(0)
            TelefamImageSanitizer.deleteLocalMediaFile(appContext, userId, evictedFile)
        }
        bgIds.add(sanitized.mediaId)
        bgFiles.add(sanitized.localFileName)

        val updatedPayload = current.copy(
            backgroundMediaIds = bgIds,
            updatedAtEpochSec = nowSec
        )
        persistEncryptedEntity(
            payload = updatedPayload,
            avatarLocalFile = entity.avatarLocalFile,
            backgroundLocalFiles = bgFiles,
            pendingSync = true,
            lastSyncedAt = entity.lastSyncedAtEpochSec
        )

        val opBody = json.encodeToString(
            QueuedMediaOpPayload(
                localFileName = sanitized.localFileName,
                extension = sanitized.extension,
                fingerprint = sanitized.sha256Fingerprint,
                targetMediaId = sanitized.mediaId
            )
        )
        enqueueEncryptedOp(userId, "UPLOAD_BACKGROUND", opBody, nowSec)
        ProfileSyncWorker.schedule(appContext)

        decryptEntityToModel(dao.getProfile(userId)!!)
    }

    suspend fun removeBackgroundOfflineFirst(
        userId: String,
        index: Int
    ): OwnerProfile? = withContext(Dispatchers.IO) {
        val entity = dao.getProfile(userId) ?: return@withContext null
        val current = decryptPayload(entity) ?: return@withContext null
        val bgIds = current.backgroundMediaIds.toMutableList()
        val bgFiles = decodeLocalList(entity.backgroundLocalFilesJson).toMutableList()
        if (index !in bgIds.indices) return@withContext null

        val removedId = bgIds.removeAt(index)
        val removedFile = if (index in bgFiles.indices) bgFiles.removeAt(index) else ""
        if (removedFile.isNotBlank()) {
            TelefamImageSanitizer.deleteLocalMediaFile(appContext, userId, removedFile)
        }

        val nowSec = System.currentTimeMillis() / 1000L
        val updatedPayload = current.copy(
            backgroundMediaIds = bgIds,
            updatedAtEpochSec = nowSec
        )
        persistEncryptedEntity(
            payload = updatedPayload,
            avatarLocalFile = entity.avatarLocalFile,
            backgroundLocalFiles = bgFiles,
            pendingSync = true,
            lastSyncedAt = entity.lastSyncedAtEpochSec
        )

        val opBody = json.encodeToString(QueuedMediaOpPayload(targetMediaId = removedId))
        enqueueEncryptedOp(userId, "DELETE_BACKGROUND", opBody, nowSec)
        ProfileSyncWorker.schedule(appContext)

        decryptEntityToModel(dao.getProfile(userId)!!)
    }

    suspend fun refreshFromRemote(userId: String, accessToken: String): OwnerProfile? = withContext(Dispatchers.IO) {
        if (accessToken.isBlank() || !apiClient.isConfigured()) {
            return@withContext getCachedProfile(userId)
        }
        // First push any pending offline edits so refresh never drops local changes
        flushPendingSync(userId, accessToken)

        val remote = apiClient.getProfile(accessToken)?.profile ?: return@withContext getCachedProfile(userId)
        cacheRemoteProfile(userId, accessToken, remote)
    }

    suspend fun flushPendingSync(userId: String, accessToken: String): Boolean = withContext(Dispatchers.IO) {
        val ops = dao.getPendingOps(userId)
        if (ops.isEmpty()) {
            val entity = dao.getProfile(userId)
            if (entity != null && entity.pendingSync) {
                dao.upsertProfile(entity.copy(pendingSync = false))
            }
            return@withContext true
        }

        if (!apiClient.isConfigured()) {
            if (BuildConfig.DEBUG && TelefamNativeEngine.nativeIsSimulationAvailable()) {
                dao.deleteAllPendingForUser(userId)
                val entity = dao.getProfile(userId)
                if (entity != null) {
                    dao.upsertProfile(
                        entity.copy(
                            pendingSync = false,
                            lastSyncedAtEpochSec = System.currentTimeMillis() / 1000L
                        )
                    )
                }
                return@withContext true
            }
            return@withContext false
        }

        if (accessToken.isBlank()) return@withContext false

        var allSucceeded = true
        for (op in ops) {
            val plain = decryptOpPayload(userId, op.encryptedPayload)
            if (plain == null) {
                dao.deleteSyncOp(op.id)
                continue
            }

            val succeeded = when (op.opType) {
                "UPDATE_PROFILE" -> {
                    val req = runCatching { json.decodeFromString<UpdateProfilePayload>(plain) }.getOrNull()
                    if (req == null) {
                        true
                    } else {
                        val (status, resp) = apiClient.updateProfile(accessToken, req)
                        if (status in 200..299 && resp?.profile != null) {
                            cacheRemoteProfile(userId, accessToken, resp.profile)
                            true
                        } else status in 400..499 && status != 401 && status != 429
                    }
                }
                "UPLOAD_AVATAR" -> {
                    val meta = runCatching { json.decodeFromString<QueuedMediaOpPayload>(plain) }.getOrNull()
                    val bytes = meta?.let { TelefamImageSanitizer.readDecryptedMediaBytes(appContext, userId, it.localFileName) }
                    if (meta == null || bytes == null) {
                        true
                    } else {
                        val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                        val (status, resp) = apiClient.uploadAvatar(
                            accessToken,
                            UploadMediaPayload(meta.extension, b64, meta.fingerprint)
                        )
                        if (status in 200..299 && resp?.profile != null) {
                            cacheRemoteProfile(userId, accessToken, resp.profile)
                            true
                        } else status in 400..499 && status != 401 && status != 429
                    }
                }
                "UPLOAD_BACKGROUND" -> {
                    val meta = runCatching { json.decodeFromString<QueuedMediaOpPayload>(plain) }.getOrNull()
                    val bytes = meta?.let { TelefamImageSanitizer.readDecryptedMediaBytes(appContext, userId, it.localFileName) }
                    if (meta == null || bytes == null) {
                        true
                    } else {
                        val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                        val (status, resp) = apiClient.uploadBackground(
                            accessToken,
                            UploadMediaPayload(meta.extension, b64, meta.fingerprint)
                        )
                        if (status in 200..299 && resp?.profile != null) {
                            cacheRemoteProfile(userId, accessToken, resp.profile)
                            true
                        } else status in 400..499 && status != 401 && status != 429
                    }
                }
                "DELETE_BACKGROUND" -> {
                    val meta = runCatching { json.decodeFromString<QueuedMediaOpPayload>(plain) }.getOrNull()
                    if (meta == null || meta.targetMediaId.isBlank()) {
                        true
                    } else {
                        val (status, resp) = apiClient.deleteBackground(accessToken, meta.targetMediaId)
                        if (status in 200..299 && resp?.profile != null) {
                            cacheRemoteProfile(userId, accessToken, resp.profile)
                            true
                        } else status in 400..499 && status != 401 && status != 429
                    }
                }
                else -> true
            }

            if (succeeded) {
                dao.deleteSyncOp(op.id)
            } else {
                dao.incrementRetry(op.id)
                allSucceeded = false
                break
            }
        }

        if (allSucceeded && dao.getPendingOps(userId).isEmpty()) {
            val entity = dao.getProfile(userId)
            if (entity != null && entity.pendingSync) {
                dao.upsertProfile(entity.copy(pendingSync = false))
            }
        }
        allSucceeded
    }

    suspend fun clearUserCache(userId: String) = withContext(Dispatchers.IO) {
        val existing = dao.getProfile(userId)
        if (existing != null) {
            if (existing.avatarLocalFile.isNotBlank()) {
                TelefamImageSanitizer.deleteLocalMediaFile(appContext, userId, existing.avatarLocalFile)
            }
            decodeLocalList(existing.backgroundLocalFilesJson).forEach { file ->
                TelefamImageSanitizer.deleteLocalMediaFile(appContext, userId, file)
            }
        }
        dao.deleteAllPendingForUser(userId)
        dao.deleteProfile(userId)
    }

    private suspend fun cacheRemoteProfile(
        userId: String,
        accessToken: String,
        remote: RemoteProfileDto
    ): OwnerProfile? {
        val currentEntity = dao.getProfile(userId)
        var avatarLocal = currentEntity?.avatarLocalFile.orEmpty()
        val remoteAvatarId = remote.avatarMediaId
        if (!remoteAvatarId.isNullOrBlank() && !avatarLocal.startsWith(remoteAvatarId)) {
            val downloaded = apiClient.downloadMediaBytes(accessToken, remoteAvatarId)
            if (downloaded != null) {
                val savedName = TelefamImageSanitizer.saveRemoteMediaEncrypted(appContext, userId, remoteAvatarId, downloaded)
                if (savedName != null) {
                    if (avatarLocal.isNotBlank()) {
                        TelefamImageSanitizer.deleteLocalMediaFile(appContext, userId, avatarLocal)
                    }
                    avatarLocal = savedName
                }
            }
        } else if (remoteAvatarId.isNullOrBlank()) {
            if (avatarLocal.isNotBlank()) {
                TelefamImageSanitizer.deleteLocalMediaFile(appContext, userId, avatarLocal)
            }
            avatarLocal = ""
        }

        val currentBgFiles = currentEntity?.let { decodeLocalList(it.backgroundLocalFilesJson) } ?: emptyList()
        val nextBgFiles = mutableListOf<String>()
        for (bgId in remote.backgroundMediaIds.take(5)) {
            val existingMatch = currentBgFiles.firstOrNull { it.startsWith(bgId) }
            if (existingMatch != null) {
                nextBgFiles.add(existingMatch)
            } else {
                val downloaded = apiClient.downloadMediaBytes(accessToken, bgId)
                val saved = if (downloaded != null) {
                    TelefamImageSanitizer.saveRemoteMediaEncrypted(appContext, userId, bgId, downloaded)
                } else null
                if (saved != null) nextBgFiles.add(saved)
            }
        }
        currentBgFiles.filterNot { it in nextBgFiles }.forEach { stale ->
            TelefamImageSanitizer.deleteLocalMediaFile(appContext, userId, stale)
        }

        val payload = OwnerProfilePayload(
            userId = remote.userId.ifBlank { userId },
            displayName = TelefamNativeEngine.nativeSanitizeDisplayName(remote.displayName),
            username = TelefamNativeEngine.nativeSanitizeUsername(remote.username),
            bio = TelefamNativeEngine.nativeSanitizeBio(remote.bio),
            countryCode = TelefamNativeEngine.nativeSanitizeCountryCode(remote.countryCode),
            countryTrustedByPhone = remote.countryTrustedByPhone,
            gender = TelefamNativeEngine.nativeSanitizeGender(remote.gender),
            avatarMediaId = remote.avatarMediaId,
            backgroundMediaIds = remote.backgroundMediaIds.take(5),
            followersCount = remote.followersCount,
            followingCount = remote.followingCount,
            updatedAtEpochSec = remote.updatedAtEpochSec
        )
        val hasPending = dao.getPendingOps(userId).isNotEmpty()
        persistEncryptedEntity(
            payload = payload,
            avatarLocalFile = avatarLocal,
            backgroundLocalFiles = nextBgFiles,
            pendingSync = hasPending,
            lastSyncedAt = System.currentTimeMillis() / 1000L
        )
        return dao.getProfile(userId)?.let { decryptEntityToModel(it) }
    }

    private suspend fun persistEncryptedEntity(
        payload: OwnerProfilePayload,
        avatarLocalFile: String,
        backgroundLocalFiles: List<String>,
        pendingSync: Boolean,
        lastSyncedAt: Long
    ) {
        val rawJson = json.encodeToString(payload).toByteArray(Charsets.UTF_8)
        val encBytes = TelefamNativeEngine.nativeEncryptBlob("profile:${payload.userId}", rawJson) ?: return
        val encB64 = Base64.encodeToString(encBytes, Base64.NO_WRAP)
        dao.upsertProfile(
            OwnerProfileEntity(
                userId = payload.userId,
                encryptedJsonPayload = encB64,
                avatarLocalFile = avatarLocalFile,
                backgroundLocalFilesJson = json.encodeToString(backgroundLocalFiles),
                pendingSync = pendingSync,
                updatedAtEpochSec = payload.updatedAtEpochSec,
                lastSyncedAtEpochSec = lastSyncedAt
            )
        )
    }

    private fun decryptPayload(entity: OwnerProfileEntity): OwnerProfilePayload? {
        val enc = runCatching { Base64.decode(entity.encryptedJsonPayload, Base64.NO_WRAP) }.getOrNull() ?: return null
        val plain = TelefamNativeEngine.nativeDecryptBlob("profile:${entity.userId}", enc) ?: return null
        return runCatching { json.decodeFromString<OwnerProfilePayload>(String(plain, Charsets.UTF_8)) }.getOrNull()
    }

    private fun decryptEntityToModel(entity: OwnerProfileEntity): OwnerProfile? {
        val payload = decryptPayload(entity) ?: return null
        return OwnerProfile(
            userId = payload.userId,
            displayName = payload.displayName,
            username = payload.username,
            bio = payload.bio,
            countryCode = payload.countryCode,
            countryTrustedByPhone = payload.countryTrustedByPhone,
            gender = payload.gender,
            avatarMediaId = payload.avatarMediaId,
            avatarLocalFile = entity.avatarLocalFile,
            backgroundMediaIds = payload.backgroundMediaIds,
            backgroundLocalFiles = decodeLocalList(entity.backgroundLocalFilesJson),
            followersCount = payload.followersCount,
            followingCount = payload.followingCount,
            pendingSync = entity.pendingSync,
            updatedAtEpochSec = payload.updatedAtEpochSec
        )
    }

    private suspend fun enqueueEncryptedOp(userId: String, opType: String, plainJson: String, nowSec: Long) {
        val enc = TelefamNativeEngine.nativeEncryptBlob("sync:$userId:$opType", plainJson.toByteArray(Charsets.UTF_8)) ?: return
        dao.enqueueSyncOp(
            PendingSyncEntity(
                userId = userId,
                opType = opType,
                encryptedPayload = Base64.encodeToString(enc, Base64.NO_WRAP),
                createdAtEpochSec = nowSec
            )
        )
    }

    private fun decryptOpPayload(userId: String, encB64: String): String? {
        val enc = runCatching { Base64.decode(encB64, Base64.NO_WRAP) }.getOrNull() ?: return null
        // We try matching op AAD tags cleanly
        for (opType in listOf("UPDATE_PROFILE", "UPLOAD_AVATAR", "UPLOAD_BACKGROUND", "DELETE_BACKGROUND")) {
            val plain = TelefamNativeEngine.nativeDecryptBlob("sync:$userId:$opType", enc)
            if (plain != null) return String(plain, Charsets.UTF_8)
        }
        return null
    }

    private fun decodeLocalList(raw: String): List<String> {
        return runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
    }
}
