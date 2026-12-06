package com.telefam.company.app.e2ee

import android.util.Base64
import com.telefam.company.app.BuildConfig
import com.telefam.company.app.data.local.TelefamChatDao
import com.telefam.company.app.nativecore.TelefamNativeEngine
import com.telefam.company.app.network.RemoteSignalBundleDto
import com.telefam.company.app.network.SignalOneTimePreKeyDto
import com.telefam.company.app.network.TelefamAuthApiClient
import com.telefam.company.app.network.UploadSignalBundlePayload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.signal.libsignal.protocol.DuplicateMessageException
import org.signal.libsignal.protocol.IdentityKey
import org.signal.libsignal.protocol.IdentityKeyPair
import org.signal.libsignal.protocol.SessionBuilder
import org.signal.libsignal.protocol.SessionCipher
import org.signal.libsignal.protocol.SignalProtocolAddress
import org.signal.libsignal.protocol.ecc.ECKeyPair
import org.signal.libsignal.protocol.ecc.ECPublicKey
import org.signal.libsignal.protocol.fingerprint.NumericFingerprintGenerator
import org.signal.libsignal.protocol.kem.KEMKeyPair
import org.signal.libsignal.protocol.kem.KEMKeyType
import org.signal.libsignal.protocol.kem.KEMPublicKey
import org.signal.libsignal.protocol.message.PreKeySignalMessage
import org.signal.libsignal.protocol.message.SignalMessage
import org.signal.libsignal.protocol.state.KyberPreKeyRecord
import org.signal.libsignal.protocol.state.PreKeyBundle
import org.signal.libsignal.protocol.state.PreKeyRecord
import org.signal.libsignal.protocol.state.SignedPreKeyRecord
import org.signal.libsignal.protocol.state.impl.InMemorySignalProtocolStore
import org.signal.libsignal.protocol.util.KeyHelper
import java.util.concurrent.ConcurrentHashMap

data class EncryptedEnvelope(
    val ciphertextType: Int,
    val ciphertextB64: String,
    val senderDeviceId: Int = 1
)

class TelefamSignalSessionManager(
    private val chatDao: TelefamChatDao,
    private val apiClient: TelefamAuthApiClient
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val stores = ConcurrentHashMap<String, TelefamPersistentSignalStore>()
    private val debugPeerStores = ConcurrentHashMap<String, InMemorySignalProtocolStore>()
    private val debugPeerBundles = ConcurrentHashMap<String, RemoteSignalBundleDto>()
    private val sessionMutex = Mutex()
    private val initMutex = Mutex()

    @Volatile
    var onPeerIdentityRotated: ((ownerUserId: String, peerUserId: String) -> Unit)? = null

    fun getStore(ownerUserId: String): TelefamPersistentSignalStore {
        return stores.getOrPut(ownerUserId) {
            TelefamPersistentSignalStore(ownerUserId, chatDao).apply {
                onPeerIdentityChanged = { peerId ->
                    onPeerIdentityRotated?.invoke(ownerUserId, peerId)
                }
            }
        }
    }

    suspend fun ensureReadyAndSynced(ownerUserId: String, accessToken: String) = withContext(Dispatchers.IO) {
        if (ownerUserId.isBlank()) return@withContext
        initMutex.withLock {
            val store = getStore(ownerUserId)
            val alreadyLocal = store.ensureLoaded()
            var needsBackupUpload = false
            var needsBundleUpload = !alreadyLocal

            if (!alreadyLocal) {
                if (apiClient.isConfigured() && accessToken.isNotBlank()) {
                    val remoteBackup = apiClient.fetchSignalKeyBackup(accessToken)
                    if (remoteBackup != null && remoteBackup.ok && remoteBackup.exists && remoteBackup.sealedBackupB64.isNotBlank()) {
                        val restored = restoreBackupBlob(ownerUserId, store, remoteBackup.sealedBackupB64)
                        if (restored) {
                            needsBundleUpload = true
                        } else {
                            store.initializeFreshIdentity()
                            needsBackupUpload = true
                            needsBundleUpload = true
                        }
                    } else {
                        store.initializeFreshIdentity()
                        needsBackupUpload = true
                        needsBundleUpload = true
                    }
                } else {
                    store.initializeFreshIdentity()
                    needsBackupUpload = true
                    needsBundleUpload = true
                }
            }

            if (store.oneTimePreKeyCount() < 12) {
                needsBundleUpload = true
            }

            if (needsBundleUpload || store.currentMetaState().bundleUploadedAtEpochSec == 0L) {
                uploadBundleIfOnline(ownerUserId, accessToken, store)
            }

            if (needsBackupUpload || store.currentMetaState().backupUploadedAtEpochSec == 0L) {
                uploadBackupIfOnline(ownerUserId, accessToken, store)
            }
        }
    }

    private fun restoreBackupBlob(
        ownerUserId: String,
        store: TelefamPersistentSignalStore,
        sealedBackupB64: String
    ): Boolean {
        val sealedBytes = runCatching { Base64.decode(sealedBackupB64, Base64.NO_WRAP) }.getOrNull() ?: return false
        val keyMaterial = TelefamPersistentSignalStore.deriveBackupKeyMaterial(ownerUserId)
        val plainBytes = TelefamNativeEngine.nativeOpenSignalBackup(ownerUserId, keyMaterial, sealedBytes) ?: return false
        val payload = runCatching {
            json.decodeFromString<SignalKeyBackupPayload>(plainBytes.decodeToString())
        }.getOrNull() ?: return false
        if (payload.ownerUserId != ownerUserId) return false
        store.restoreIdentityFromBackup(payload)
        return true
    }

    suspend fun uploadBundleIfOnline(
        ownerUserId: String,
        accessToken: String,
        store: TelefamPersistentSignalStore = getStore(ownerUserId)
    ): Boolean {
        val (signedRec, kyberRec, oneTimePreKeys) = store.generateAndStoreBundleRecords(40)
        if (!apiClient.isConfigured() || accessToken.isBlank()) {
            store.updateMetaState { it.copy(bundleUploadedAtEpochSec = System.currentTimeMillis() / 1000L) }
            return true
        }
        val payload = UploadSignalBundlePayload(
            registrationId = store.getLocalRegistrationId(),
            deviceId = 1,
            identityKeyB64 = Base64.encodeToString(store.getIdentityKeyPair().publicKey.serialize(), Base64.NO_WRAP),
            signedPreKeyId = signedRec.id,
            signedPreKeyB64 = Base64.encodeToString(signedRec.keyPair.publicKey.serialize(), Base64.NO_WRAP),
            signedPreKeySignatureB64 = Base64.encodeToString(signedRec.signature, Base64.NO_WRAP),
            kyberPreKeyId = kyberRec.id,
            kyberPreKeyB64 = Base64.encodeToString(kyberRec.keyPair.publicKey.serialize(), Base64.NO_WRAP),
            kyberPreKeySignatureB64 = Base64.encodeToString(kyberRec.signature, Base64.NO_WRAP),
            oneTimePreKeys = oneTimePreKeys.map { pk ->
                SignalOneTimePreKeyDto(
                    keyId = pk.id,
                    publicKeyB64 = Base64.encodeToString(pk.keyPair.publicKey.serialize(), Base64.NO_WRAP)
                )
            }
        )
        val ok = apiClient.uploadSignalBundle(accessToken, payload)
        if (ok) {
            store.updateMetaState { it.copy(bundleUploadedAtEpochSec = System.currentTimeMillis() / 1000L) }
        }
        return ok
    }

    suspend fun uploadBackupIfOnline(
        ownerUserId: String,
        accessToken: String,
        store: TelefamPersistentSignalStore = getStore(ownerUserId)
    ): Boolean {
        val backupPayload = store.exportBackupPayload()
        val plainBytes = json.encodeToString(backupPayload).encodeToByteArray()
        val keyMaterial = TelefamPersistentSignalStore.deriveBackupKeyMaterial(ownerUserId)
        val sealedBytes = TelefamNativeEngine.nativeSealSignalBackup(ownerUserId, keyMaterial, plainBytes) ?: return false
        val sealedB64 = Base64.encodeToString(sealedBytes, Base64.NO_WRAP)
        if (!apiClient.isConfigured() || accessToken.isBlank()) {
            store.updateMetaState { it.copy(backupUploadedAtEpochSec = System.currentTimeMillis() / 1000L) }
            return true
        }
        val ok = apiClient.uploadSignalKeyBackup(accessToken, sealedB64, backupPayload.version)
        if (ok) {
            store.updateMetaState { it.copy(backupUploadedAtEpochSec = System.currentTimeMillis() / 1000L) }
        }
        return ok
    }

    suspend fun encryptForPeer(
        ownerUserId: String,
        peerUserId: String,
        accessToken: String,
        payload: TelefamE2eePayload
    ): EncryptedEnvelope? = withContext(Dispatchers.IO) {
        if (ownerUserId.isBlank() || peerUserId.isBlank()) return@withContext null
        sessionMutex.withLock {
            val store = getStore(ownerUserId)
            if (!store.ensureLoaded()) store.initializeFreshIdentity()
            val peerAddr = SignalProtocolAddress(peerUserId, 1)

            if (!store.containsSession(peerAddr)) {
                val bundleDto = fetchOrDebugBundle(peerUserId, accessToken) ?: return@withLock null
                val preKeyBundle = parseRemoteBundle(bundleDto) ?: return@withLock null
                SessionBuilder(store, peerAddr).process(preKeyBundle)
            }

            val cipher = SessionCipher(store, peerAddr)
            val plainBytes = json.encodeToString(payload).encodeToByteArray()
            val encrypted = cipher.encrypt(plainBytes)
            EncryptedEnvelope(
                ciphertextType = encrypted.type,
                ciphertextB64 = Base64.encodeToString(encrypted.serialize(), Base64.NO_WRAP),
                senderDeviceId = 1
            )
        }
    }

    suspend fun decryptFromPeer(
        ownerUserId: String,
        peerUserId: String,
        ciphertextType: Int,
        ciphertextB64: String,
        senderDeviceId: Int = 1
    ): TelefamE2eePayload? = withContext(Dispatchers.IO) {
        if (ownerUserId.isBlank() || peerUserId.isBlank() || ciphertextB64.isBlank()) return@withContext null
        sessionMutex.withLock {
            val store = getStore(ownerUserId)
            if (!store.ensureLoaded()) store.initializeFreshIdentity()
            val peerAddr = SignalProtocolAddress(peerUserId, senderDeviceId.coerceAtLeast(1))
            val rawCipher = runCatching { Base64.decode(ciphertextB64, Base64.NO_WRAP) }.getOrNull() ?: return@withLock null

            val plainBytes = runCatching {
                val cipher = SessionCipher(store, peerAddr)
                when (ciphertextType) {
                    3 -> cipher.decrypt(PreKeySignalMessage(rawCipher))
                    else -> cipher.decrypt(SignalMessage(rawCipher))
                }
            }.getOrElse { err ->
                if (err is DuplicateMessageException) {
                    return@withLock null
                }
                return@withLock null
            }

            runCatching {
                json.decodeFromString<TelefamE2eePayload>(plainBytes.decodeToString())
            }.getOrNull()
        }
    }

    /**
     * Debug-only real Signal Protocol peer simulator: uses an authentic second SignalProtocolStore
     * executing real PQXDH key agreement & Double Ratchet decryption/reply encryption so debug
     * offline tests exercise genuine libsignal cryptography end-to-end. Disabled in Release builds.
     */
    suspend fun debugProcessAndAutoReplyRealSignal(
        ownerUserId: String,
        peerUserId: String,
        outgoingEnvelope: EncryptedEnvelope
    ): EncryptedEnvelope? = withContext(Dispatchers.IO) {
        if (!BuildConfig.DEBUG || !TelefamNativeEngine.nativeIsSimulationAvailable()) return@withContext null
        sessionMutex.withLock {
            val peerStore = getOrCreateDebugPeerStore(peerUserId)
            val ownerAddr = SignalProtocolAddress(ownerUserId, 1)
            val raw = Base64.decode(outgoingEnvelope.ciphertextB64, Base64.NO_WRAP)
            val peerCipher = SessionCipher(peerStore, ownerAddr)
            val decryptedBytes = runCatching {
                if (outgoingEnvelope.ciphertextType == 3) {
                    peerCipher.decrypt(PreKeySignalMessage(raw))
                } else {
                    peerCipher.decrypt(SignalMessage(raw))
                }
            }.getOrNull() ?: return@withLock null

            val incomingPayload = runCatching {
                json.decodeFromString<TelefamE2eePayload>(decryptedBytes.decodeToString())
            }.getOrNull() ?: return@withLock null

            if (incomingPayload.controlAction.isNotBlank()) {
                return@withLock null
            }

            val replyText = when (incomingPayload.messageType) {
                "STICKER", "GIF", "CLIP" -> "Love that ${incomingPayload.messageType.lowercase()}!"
                else -> "Received encrypted: ${incomingPayload.text.take(40)}"
            }
            val replyPayload = TelefamE2eePayload(
                messageType = "TEXT",
                text = replyText,
                replyToMessageId = null,
                sentAtEpochSec = System.currentTimeMillis() / 1000L
            )
            val replyCipher = SessionCipher(peerStore, ownerAddr)
            val encryptedReply = replyCipher.encrypt(json.encodeToString(replyPayload).encodeToByteArray())
            EncryptedEnvelope(
                ciphertextType = encryptedReply.type,
                ciphertextB64 = Base64.encodeToString(encryptedReply.serialize(), Base64.NO_WRAP),
                senderDeviceId = 1
            )
        }
    }

    suspend fun computeSafetyNumberBlocks(
        ownerUserId: String,
        peerUserId: String,
        accessToken: String
    ): Pair<String, String>? = withContext(Dispatchers.IO) {
        val store = getStore(ownerUserId)
        if (!store.ensureLoaded()) store.initializeFreshIdentity()
        val peerAddr = SignalProtocolAddress(peerUserId, 1)
        var remoteIdentity = store.getIdentity(peerAddr)
        if (remoteIdentity == null) {
            val bundleDto = fetchOrDebugBundle(peerUserId, accessToken) ?: return@withContext null
            val preKeyBundle = parseRemoteBundle(bundleDto) ?: return@withContext null
            sessionMutex.withLock {
                if (!store.containsSession(peerAddr)) {
                    SessionBuilder(store, peerAddr).process(preKeyBundle)
                }
            }
            remoteIdentity = preKeyBundle.identityKey
        }

        val localIdentity = store.getIdentityKeyPair().publicKey
        val fingerprint = NumericFingerprintGenerator(5200).createFor(
            2,
            ownerUserId.encodeToByteArray(),
            localIdentity,
            peerUserId.encodeToByteArray(),
            remoteIdentity
        )
        val rawDigits = fingerprint.displayableFingerprint.displayText
        val formatted = TelefamNativeEngine.nativeFormatSafetyNumberBlocks(rawDigits)
        rawDigits to formatted
    }

    suspend fun resetPeerSession(ownerUserId: String, peerUserId: String) = withContext(Dispatchers.IO) {
        sessionMutex.withLock {
            getStore(ownerUserId).deleteAllSessions(peerUserId)
        }
    }

    fun clearOwnerCryptoState(ownerUserId: String) {
        stores.remove(ownerUserId)?.clearAll()
        if (BuildConfig.DEBUG) {
            debugPeerStores.clear()
            debugPeerBundles.clear()
        }
    }

    private suspend fun fetchOrDebugBundle(peerUserId: String, accessToken: String): RemoteSignalBundleDto? {
        if (apiClient.isConfigured() && accessToken.isNotBlank()) {
            return apiClient.fetchSignalBundleForPeer(accessToken, peerUserId)?.bundle
        }
        if (BuildConfig.DEBUG && TelefamNativeEngine.nativeIsSimulationAvailable()) {
            getOrCreateDebugPeerStore(peerUserId)
            return debugPeerBundles[peerUserId]
        }
        return null
    }

    private fun getOrCreateDebugPeerStore(peerUserId: String): InMemorySignalProtocolStore {
        debugPeerStores[peerUserId]?.let { return it }
        val pair = IdentityKeyPair.generate()
        val regId = KeyHelper.generateRegistrationId(false)
        val store = InMemorySignalProtocolStore(pair, regId)
        val now = System.currentTimeMillis()
        val ecSigned = ECKeyPair.generate()
        val spkSig = pair.privateKey.calculateSignature(ecSigned.publicKey.serialize())
        val spk = SignedPreKeyRecord(1, now, ecSigned, spkSig)
        store.storeSignedPreKey(1, spk)

        val kemPair = KEMKeyPair.generate(KEMKeyType.KYBER_1024)
        val kpkSig = pair.privateKey.calculateSignature(kemPair.publicKey.serialize())
        val kpk = KyberPreKeyRecord(1, now, kemPair, kpkSig)
        store.storeKyberPreKey(1, kpk)

        val pk1 = PreKeyRecord(1, ECKeyPair.generate())
        store.storePreKey(1, pk1)

        debugPeerStores[peerUserId] = store
        debugPeerBundles[peerUserId] = RemoteSignalBundleDto(
            userId = peerUserId,
            registrationId = regId,
            deviceId = 1,
            identityKeyB64 = Base64.encodeToString(pair.publicKey.serialize(), Base64.NO_WRAP),
            signedPreKeyId = 1,
            signedPreKeyB64 = Base64.encodeToString(ecSigned.publicKey.serialize(), Base64.NO_WRAP),
            signedPreKeySignatureB64 = Base64.encodeToString(spkSig, Base64.NO_WRAP),
            kyberPreKeyId = 1,
            kyberPreKeyB64 = Base64.encodeToString(kemPair.publicKey.serialize(), Base64.NO_WRAP),
            kyberPreKeySignatureB64 = Base64.encodeToString(kpkSig, Base64.NO_WRAP),
            oneTimePreKey = SignalOneTimePreKeyDto(
                keyId = 1,
                publicKeyB64 = Base64.encodeToString(pk1.keyPair.publicKey.serialize(), Base64.NO_WRAP)
            )
        )
        return store
    }

    private fun parseRemoteBundle(dto: RemoteSignalBundleDto): PreKeyBundle? = runCatching {
        val identityKey = IdentityKey(Base64.decode(dto.identityKeyB64, Base64.NO_WRAP), 0)
        val signedPreKey = ECPublicKey(Base64.decode(dto.signedPreKeyB64, Base64.NO_WRAP))
        val signedPreKeySig = Base64.decode(dto.signedPreKeySignatureB64, Base64.NO_WRAP)
        val kyberPreKey = KEMPublicKey(Base64.decode(dto.kyberPreKeyB64, Base64.NO_WRAP))
        val kyberPreKeySig = Base64.decode(dto.kyberPreKeySignatureB64, Base64.NO_WRAP)
        val preKeyId = dto.oneTimePreKey?.keyId ?: PreKeyBundle.NULL_PRE_KEY_ID
        val preKeyPub = dto.oneTimePreKey?.publicKeyB64?.let { b64 ->
            ECPublicKey(Base64.decode(b64, Base64.NO_WRAP))
        }
        PreKeyBundle(
            dto.registrationId,
            dto.deviceId.coerceAtLeast(1),
            preKeyId,
            preKeyPub,
            dto.signedPreKeyId,
            signedPreKey,
            signedPreKeySig,
            identityKey,
            dto.kyberPreKeyId,
            kyberPreKey,
            kyberPreKeySig
        )
    }.getOrNull()
}
