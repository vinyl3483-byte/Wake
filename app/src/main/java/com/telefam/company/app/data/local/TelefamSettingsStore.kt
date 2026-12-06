package com.telefam.company.app.data.local

import android.content.Context
import android.util.Base64
import com.telefam.company.app.BuildConfig
import com.telefam.company.app.nativecore.TelefamNativeEngine
import com.telefam.company.app.network.RemotePrivacySettingsDto
import com.telefam.company.app.network.TelefamAuthApiClient
import com.telefam.company.app.network.UpdatePrivacyPayload
import com.telefam.company.app.sync.ProfileSyncWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class TelefamSettingsStore(
    context: Context,
    private val apiClient: TelefamAuthApiClient
) {
    private val appContext = context.applicationContext
    private val dao = TelefamDatabase.getInstance(appContext).settingsDao()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun observePrivacySettings(userId: String): Flow<PrivacySettingsModel> {
        return dao.observePrivacySettings(userId).map { entity ->
            entity?.let { decryptEntity(userId, it) } ?: PrivacySettingsModel()
        }
    }

    suspend fun getCachedPrivacySettings(userId: String): PrivacySettingsModel = withContext(Dispatchers.IO) {
        val entity = dao.getPrivacySettings(userId) ?: return@withContext PrivacySettingsModel()
        decryptEntity(userId, entity) ?: PrivacySettingsModel()
    }

    suspend fun updatePrivacyOfflineFirst(
        userId: String,
        requested: PrivacySettingsModel
    ): PrivacySettingsModel = withContext(Dispatchers.IO) {
        val nowSec = System.currentTimeMillis() / 1000L
        val sanitized = sanitizePrivacyModel(requested, pendingSync = true, updatedAtEpochSec = nowSec)
        persistEncryptedPrivacy(userId, sanitized)

        val payloadJson = json.encodeToString(
            UpdatePrivacyPayload(
                whoCanScreenshot = sanitized.whoCanScreenshot,
                lastSeen = sanitized.lastSeen,
                onlineIndicators = sanitized.onlineIndicators,
                typingIndicators = sanitized.typingIndicators,
                deliveryStatus = sanitized.deliveryStatus,
                readReceipt = sanitized.readReceipt,
                forwardMessage = sanitized.forwardMessage,
                copyMessages = sanitized.copyMessages,
                saveMedia = sanitized.saveMedia,
                messageRequest = sanitized.messageRequest,
                callPermission = sanitized.callPermission
            )
        )
        dao.deletePendingOpsByType(userId, OP_PUT_PRIVACY)
        enqueueEncryptedOp(userId, OP_PUT_PRIVACY, payloadJson, nowSec)
        ProfileSyncWorker.schedule(appContext)
        sanitized
    }

    suspend fun enqueueAppearanceSync(
        userId: String,
        themeModeApiName: String,
        themePresetId: String,
        bubbleStyleId: String
    ) = withContext(Dispatchers.IO) {
        val nowSec = System.currentTimeMillis() / 1000L
        val cleanPreset = TelefamNativeEngine.nativeSanitizeThemePreset(themePresetId)
        val cleanBubble = TelefamNativeEngine.nativeSanitizeBubbleStyle(bubbleStyleId)
        val body = json.encodeToString(
            QueuedAppearancePayload(
                themeMode = themeModeApiName,
                themePresetId = cleanPreset,
                bubbleStyleId = cleanBubble
            )
        )
        dao.deletePendingOpsByType(userId, OP_PUT_APPEARANCE)
        enqueueEncryptedOp(userId, OP_PUT_APPEARANCE, body, nowSec)
        ProfileSyncWorker.schedule(appContext)
    }

    suspend fun cacheRemotePrivacyIfIdle(
        userId: String,
        remote: RemotePrivacySettingsDto
    ): PrivacySettingsModel = withContext(Dispatchers.IO) {
        val pendingOps = dao.getPendingSettingsOps(userId)
        if (pendingOps.any { it.opType == OP_PUT_PRIVACY }) {
            return@withContext getCachedPrivacySettings(userId)
        }
        val mapped = sanitizePrivacyModel(
            PrivacySettingsModel(
                whoCanScreenshot = remote.whoCanScreenshot,
                lastSeen = remote.lastSeen,
                onlineIndicators = remote.onlineIndicators,
                typingIndicators = remote.typingIndicators,
                deliveryStatus = remote.deliveryStatus,
                readReceipt = remote.readReceipt,
                forwardMessage = remote.forwardMessage,
                copyMessages = remote.copyMessages,
                saveMedia = remote.saveMedia,
                messageRequest = remote.messageRequest,
                callPermission = remote.callPermission,
                pendingSync = false,
                updatedAtEpochSec = remote.updatedAtEpochSec
            ),
            pendingSync = false,
            updatedAtEpochSec = remote.updatedAtEpochSec
        )
        persistEncryptedPrivacy(userId, mapped)
        mapped
    }

    suspend fun refreshPrivacyFromRemote(userId: String, accessToken: String): PrivacySettingsModel =
        withContext(Dispatchers.IO) {
            if (accessToken.isBlank() || !apiClient.isConfigured()) {
                return@withContext getCachedPrivacySettings(userId)
            }
            flushPendingSync(userId, accessToken)
            val remote = apiClient.fetchPrivacySettings(accessToken)
                ?: return@withContext getCachedPrivacySettings(userId)
            cacheRemotePrivacyIfIdle(userId, remote)
        }

    suspend fun flushPendingSync(userId: String, accessToken: String): Boolean = withContext(Dispatchers.IO) {
        val ops = dao.getPendingSettingsOps(userId)
        if (ops.isEmpty()) {
            val entity = dao.getPrivacySettings(userId)
            if (entity != null && entity.pendingSync) {
                dao.upsertPrivacySettings(entity.copy(pendingSync = false))
            }
            return@withContext true
        }

        if (!apiClient.isConfigured()) {
            if (BuildConfig.DEBUG && TelefamNativeEngine.nativeIsSimulationAvailable()) {
                dao.deleteAllPendingSettingsOps(userId)
                val entity = dao.getPrivacySettings(userId)
                if (entity != null && entity.pendingSync) {
                    val decoded = decryptEntity(userId, entity)
                    if (decoded != null) {
                        persistEncryptedPrivacy(userId, decoded.copy(pendingSync = false))
                    } else {
                        dao.upsertPrivacySettings(entity.copy(pendingSync = false))
                    }
                }
                return@withContext true
            }
            return@withContext false
        }

        if (accessToken.isBlank()) return@withContext false

        var allSucceeded = true
        for (op in ops) {
            val plain = decryptOpPayload(userId, op.opType, op.encryptedPayload)
            if (plain == null) {
                dao.deleteSettingsOp(op.id)
                continue
            }

            val succeeded = when (op.opType) {
                OP_PUT_PRIVACY -> {
                    val req = runCatching { json.decodeFromString<UpdatePrivacyPayload>(plain) }.getOrNull()
                    if (req == null) {
                        true
                    } else {
                        val (status, resp) = apiClient.updatePrivacySettings(accessToken, req)
                        if (status in 200..299 && resp != null) {
                            val synced = sanitizePrivacyModel(
                                PrivacySettingsModel(
                                    whoCanScreenshot = resp.whoCanScreenshot,
                                    lastSeen = resp.lastSeen,
                                    onlineIndicators = resp.onlineIndicators,
                                    typingIndicators = resp.typingIndicators,
                                    deliveryStatus = resp.deliveryStatus,
                                    readReceipt = resp.readReceipt,
                                    forwardMessage = resp.forwardMessage,
                                    copyMessages = resp.copyMessages,
                                    saveMedia = resp.saveMedia,
                                    messageRequest = resp.messageRequest,
                                    callPermission = resp.callPermission,
                                    pendingSync = false,
                                    updatedAtEpochSec = resp.updatedAtEpochSec
                                ),
                                pendingSync = false,
                                updatedAtEpochSec = resp.updatedAtEpochSec
                            )
                            persistEncryptedPrivacy(userId, synced)
                            true
                        } else {
                            status in 400..499 && status != 401 && status != 429
                        }
                    }
                }
                OP_PUT_APPEARANCE -> {
                    val req = runCatching { json.decodeFromString<QueuedAppearancePayload>(plain) }.getOrNull()
                    if (req == null) {
                        true
                    } else {
                        apiClient.syncAppearancePreferences(
                            accessToken = accessToken,
                            themeMode = req.themeMode,
                            themePresetId = req.themePresetId,
                            bubbleStyleId = req.bubbleStyleId
                        )
                    }
                }
                else -> true
            }

            if (succeeded) {
                dao.deleteSettingsOp(op.id)
            } else {
                dao.incrementSettingsRetry(op.id)
                allSucceeded = false
                break
            }
        }

        if (allSucceeded && dao.getPendingSettingsOps(userId).isEmpty()) {
            val entity = dao.getPrivacySettings(userId)
            if (entity != null && entity.pendingSync) {
                val decoded = decryptEntity(userId, entity)
                if (decoded != null) {
                    persistEncryptedPrivacy(userId, decoded.copy(pendingSync = false))
                } else {
                    dao.upsertPrivacySettings(entity.copy(pendingSync = false))
                }
            }
        }
        allSucceeded
    }

    suspend fun clearUserSettingsCache(userId: String) = withContext(Dispatchers.IO) {
        dao.deleteAllPendingSettingsOps(userId)
        dao.deletePrivacySettings(userId)
    }

    private fun sanitizePrivacyModel(
        raw: PrivacySettingsModel,
        pendingSync: Boolean,
        updatedAtEpochSec: Long
    ): PrivacySettingsModel {
        return PrivacySettingsModel(
            whoCanScreenshot = TelefamNativeEngine.nativeSanitizePrivacyAudience(raw.whoCanScreenshot),
            lastSeen = TelefamNativeEngine.nativeSanitizePrivacyAudience(raw.lastSeen),
            onlineIndicators = TelefamNativeEngine.nativeSanitizePrivacyAudience(raw.onlineIndicators),
            typingIndicators = TelefamNativeEngine.nativeSanitizePrivacyAudience(raw.typingIndicators),
            deliveryStatus = raw.deliveryStatus,
            readReceipt = raw.readReceipt,
            forwardMessage = TelefamNativeEngine.nativeSanitizePrivacyAudience(raw.forwardMessage),
            copyMessages = TelefamNativeEngine.nativeSanitizePrivacyAudience(raw.copyMessages),
            saveMedia = TelefamNativeEngine.nativeSanitizePrivacyAudience(raw.saveMedia),
            messageRequest = raw.messageRequest,
            callPermission = TelefamNativeEngine.nativeSanitizePrivacyAudience(raw.callPermission),
            pendingSync = pendingSync,
            updatedAtEpochSec = updatedAtEpochSec
        )
    }

    private suspend fun persistEncryptedPrivacy(userId: String, model: PrivacySettingsModel) {
        val rawJson = json.encodeToString(model).toByteArray(Charsets.UTF_8)
        val encBytes = TelefamNativeEngine.nativeEncryptBlob("privacy:$userId", rawJson) ?: return
        val encB64 = Base64.encodeToString(encBytes, Base64.NO_WRAP)
        dao.upsertPrivacySettings(
            UserPrivacySettingsEntity(
                userId = userId,
                encryptedJsonPayload = encB64,
                pendingSync = model.pendingSync,
                updatedAtEpochSec = model.updatedAtEpochSec
            )
        )
    }

    private fun decryptEntity(userId: String, entity: UserPrivacySettingsEntity): PrivacySettingsModel? {
        val enc = runCatching { Base64.decode(entity.encryptedJsonPayload, Base64.NO_WRAP) }.getOrNull()
            ?: return null
        val plain = TelefamNativeEngine.nativeDecryptBlob("privacy:$userId", enc) ?: return null
        return runCatching {
            json.decodeFromString<PrivacySettingsModel>(String(plain, Charsets.UTF_8))
                .copy(pendingSync = entity.pendingSync)
        }.getOrNull()
    }

    private suspend fun enqueueEncryptedOp(userId: String, opType: String, plainJson: String, nowSec: Long) {
        val enc = TelefamNativeEngine.nativeEncryptBlob(
            "settings_sync:$userId:$opType",
            plainJson.toByteArray(Charsets.UTF_8)
        ) ?: return
        dao.enqueueSettingsOp(
            PendingSettingsOpEntity(
                userId = userId,
                opType = opType,
                encryptedPayload = Base64.encodeToString(enc, Base64.NO_WRAP),
                createdAtEpochSec = nowSec
            )
        )
    }

    private fun decryptOpPayload(userId: String, opType: String, encB64: String): String? {
        val enc = runCatching { Base64.decode(encB64, Base64.NO_WRAP) }.getOrNull() ?: return null
        val plain = TelefamNativeEngine.nativeDecryptBlob("settings_sync:$userId:$opType", enc) ?: return null
        return String(plain, Charsets.UTF_8)
    }

    private companion object {
        const val OP_PUT_PRIVACY = "PUT_PRIVACY"
        const val OP_PUT_APPEARANCE = "PUT_APPEARANCE"
    }
}
