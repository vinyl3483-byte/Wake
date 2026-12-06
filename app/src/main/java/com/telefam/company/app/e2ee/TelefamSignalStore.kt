package com.telefam.company.app.e2ee

import android.util.Base64
import com.telefam.company.app.data.local.SignalKeyRecordEntity
import com.telefam.company.app.data.local.TelefamChatDao
import com.telefam.company.app.nativecore.TelefamNativeEngine
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.signal.libsignal.protocol.IdentityKey
import org.signal.libsignal.protocol.IdentityKeyPair
import org.signal.libsignal.protocol.InvalidKeyIdException
import org.signal.libsignal.protocol.SignalProtocolAddress
import org.signal.libsignal.protocol.ecc.ECKeyPair
import org.signal.libsignal.protocol.ecc.ECPublicKey
import org.signal.libsignal.protocol.groups.state.SenderKeyRecord
import org.signal.libsignal.protocol.kem.KEMKeyPair
import org.signal.libsignal.protocol.kem.KEMKeyType
import org.signal.libsignal.protocol.state.IdentityKeyStore
import org.signal.libsignal.protocol.state.KyberPreKeyRecord
import org.signal.libsignal.protocol.state.PreKeyRecord
import org.signal.libsignal.protocol.state.SessionRecord
import org.signal.libsignal.protocol.state.SignalProtocolStore
import org.signal.libsignal.protocol.state.SignedPreKeyRecord
import org.signal.libsignal.protocol.util.KeyHelper
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class TelefamPersistentSignalStore(
    val ownerUserId: String,
    private val chatDao: TelefamChatDao
) : SignalProtocolStore {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val lock = Any()
    private val preKeys = ConcurrentHashMap<Int, PreKeyRecord>()
    private val signedPreKeys = ConcurrentHashMap<Int, SignedPreKeyRecord>()
    private val kyberPreKeys = ConcurrentHashMap<Int, KyberPreKeyRecord>()
    private val sessions = ConcurrentHashMap<String, SessionRecord>()
    private val remoteIdentities = ConcurrentHashMap<String, IdentityKey>()
    private val senderKeys = ConcurrentHashMap<String, SenderKeyRecord>()

    @Volatile
    private var cachedIdentityKeyPair: IdentityKeyPair? = null

    @Volatile
    private var cachedMeta: SignalKeyMetaState? = null

    @Volatile
    private var loadedFromRoom = false

    @Volatile
    var onPeerIdentityChanged: ((peerUserId: String) -> Unit)? = null

    fun ensureLoaded(): Boolean = synchronized(lock) {
        if (loadedFromRoom && cachedIdentityKeyPair != null && cachedMeta != null) {
            return@synchronized true
        }
        val rows = runBlocking { chatDao.getAllSignalRecordsForOwner(ownerUserId) }
        for (row in rows) {
            val aad = "sig:$ownerUserId:${row.category}:${row.keyName}"
            val plain = TelefamNativeEngine.nativeDecryptBlob(aad, row.encryptedBlob) ?: continue
            runCatching {
                when (row.category) {
                    CAT_META -> {
                        when (row.keyName) {
                            KEY_IDENTITY_PAIR -> cachedIdentityKeyPair = IdentityKeyPair(plain)
                            KEY_META_STATE -> cachedMeta = json.decodeFromString<SignalKeyMetaState>(plain.decodeToString())
                        }
                    }
                    CAT_PREKEY -> {
                        val id = row.keyName.toIntOrNull() ?: return@runCatching
                        preKeys[id] = PreKeyRecord(plain)
                    }
                    CAT_SIGNED_PREKEY -> {
                        val id = row.keyName.toIntOrNull() ?: return@runCatching
                        signedPreKeys[id] = SignedPreKeyRecord(plain)
                    }
                    CAT_KYBER_PREKEY -> {
                        val id = row.keyName.toIntOrNull() ?: return@runCatching
                        kyberPreKeys[id] = KyberPreKeyRecord(plain)
                    }
                    CAT_SESSION -> {
                        sessions[row.keyName] = SessionRecord(plain)
                    }
                    CAT_IDENTITY -> {
                        remoteIdentities[row.keyName] = IdentityKey(plain, 0)
                    }
                    CAT_SENDER_KEY -> {
                        senderKeys[row.keyName] = SenderKeyRecord(plain)
                    }
                }
            }
        }
        loadedFromRoom = true
        cachedIdentityKeyPair != null && cachedMeta != null
    }

    fun initializeFreshIdentity(): SignalKeyMetaState = synchronized(lock) {
        ensureLoaded()
        val existingPair = cachedIdentityKeyPair
        val existingMeta = cachedMeta
        if (existingPair != null && existingMeta != null) {
            return@synchronized existingMeta
        }
        val pair = IdentityKeyPair.generate()
        val regId = KeyHelper.generateRegistrationId(false)
        val meta = SignalKeyMetaState(
            registrationId = regId,
            deviceId = 1,
            nextPreKeyId = 1,
            nextSignedPreKeyId = 1,
            nextKyberPreKeyId = 1,
            activeSignedPreKeyId = 0,
            activeKyberPreKeyId = 0
        )
        cachedIdentityKeyPair = pair
        cachedMeta = meta
        persistRecordLocked(CAT_META, KEY_IDENTITY_PAIR, pair.serialize())
        persistRecordLocked(CAT_META, KEY_META_STATE, json.encodeToString(meta).encodeToByteArray())
        loadedFromRoom = true
        meta
    }

    fun restoreIdentityFromBackup(backup: SignalKeyBackupPayload): SignalKeyMetaState = synchronized(lock) {
        val rawPair = Base64.decode(backup.identityKeyPairB64, Base64.NO_WRAP)
        val restoredPair = IdentityKeyPair(rawPair)
        val meta = SignalKeyMetaState(
            registrationId = backup.registrationId,
            deviceId = backup.deviceId.coerceAtLeast(1),
            nextPreKeyId = backup.nextPreKeyId.coerceAtLeast(1),
            nextSignedPreKeyId = backup.nextSignedPreKeyId.coerceAtLeast(1),
            nextKyberPreKeyId = backup.nextKyberPreKeyId.coerceAtLeast(1),
            activeSignedPreKeyId = 0,
            activeKyberPreKeyId = 0,
            bundleUploadedAtEpochSec = 0L,
            backupUploadedAtEpochSec = backup.createdAtEpochSec
        )
        cachedIdentityKeyPair = restoredPair
        cachedMeta = meta
        persistRecordLocked(CAT_META, KEY_IDENTITY_PAIR, restoredPair.serialize())
        persistRecordLocked(CAT_META, KEY_META_STATE, json.encodeToString(meta).encodeToByteArray())
        loadedFromRoom = true
        meta
    }

    fun exportBackupPayload(): SignalKeyBackupPayload = synchronized(lock) {
        val meta = currentMetaState()
        val pair = getIdentityKeyPair()
        SignalKeyBackupPayload(
            version = 1,
            ownerUserId = ownerUserId,
            registrationId = meta.registrationId,
            deviceId = meta.deviceId,
            identityKeyPairB64 = Base64.encodeToString(pair.serialize(), Base64.NO_WRAP),
            nextPreKeyId = meta.nextPreKeyId,
            nextSignedPreKeyId = meta.nextSignedPreKeyId,
            nextKyberPreKeyId = meta.nextKyberPreKeyId,
            createdAtEpochSec = System.currentTimeMillis() / 1000L
        )
    }

    fun currentMetaState(): SignalKeyMetaState = synchronized(lock) {
        ensureLoaded()
        cachedMeta ?: initializeFreshIdentity()
    }

    fun updateMetaState(transform: (SignalKeyMetaState) -> SignalKeyMetaState): SignalKeyMetaState = synchronized(lock) {
        val updated = transform(currentMetaState())
        cachedMeta = updated
        persistRecordLocked(CAT_META, KEY_META_STATE, json.encodeToString(updated).encodeToByteArray())
        updated
    }

    fun generateAndStoreBundleRecords(preKeyBatchSize: Int = 40): Triple<SignedPreKeyRecord, KyberPreKeyRecord, List<PreKeyRecord>> =
        synchronized(lock) {
            val pair = getIdentityKeyPair()
            val meta = currentMetaState()
            val nowMs = System.currentTimeMillis()

            val signedId = if (meta.activeSignedPreKeyId > 0 && signedPreKeys.containsKey(meta.activeSignedPreKeyId)) {
                meta.activeSignedPreKeyId
            } else {
                val nextS = meta.nextSignedPreKeyId.coerceAtLeast(1)
                val ecPair = ECKeyPair.generate()
                val sig = pair.privateKey.calculateSignature(ecPair.publicKey.serialize())
                val spk = SignedPreKeyRecord(nextS, nowMs, ecPair, sig)
                storeSignedPreKey(nextS, spk)
                nextS
            }
            val signedRec = signedPreKeys[signedId]!!

            val kyberId = if (meta.activeKyberPreKeyId > 0 && kyberPreKeys.containsKey(meta.activeKyberPreKeyId)) {
                meta.activeKyberPreKeyId
            } else {
                val nextK = meta.nextKyberPreKeyId.coerceAtLeast(1)
                val kemPair = KEMKeyPair.generate(KEMKeyType.KYBER_1024)
                val sig = pair.privateKey.calculateSignature(kemPair.publicKey.serialize())
                val kpk = KyberPreKeyRecord(nextK, nowMs, kemPair, sig)
                storeKyberPreKey(nextK, kpk)
                nextK
            }
            val kyberRec = kyberPreKeys[kyberId]!!

            val newPreKeys = mutableListOf<PreKeyRecord>()
            var nextPkId = meta.nextPreKeyId.coerceAtLeast(1)
            val missingCount = (preKeyBatchSize - preKeys.size).coerceAtLeast(0)
            if (missingCount > 0) {
                for (i in 0 until missingCount) {
                    val pkId = nextPkId++
                    val rec = PreKeyRecord(pkId, ECKeyPair.generate())
                    storePreKey(pkId, rec)
                    newPreKeys.add(rec)
                }
            } else {
                newPreKeys.addAll(preKeys.values.take(preKeyBatchSize))
            }

            updateMetaState { m ->
                m.copy(
                    nextPreKeyId = nextPkId,
                    nextSignedPreKeyId = maxOf(m.nextSignedPreKeyId, signedId + 1),
                    nextKyberPreKeyId = maxOf(m.nextKyberPreKeyId, kyberId + 1),
                    activeSignedPreKeyId = signedId,
                    activeKyberPreKeyId = kyberId
                )
            }
            Triple(signedRec, kyberRec, newPreKeys)
        }

    fun oneTimePreKeyCount(): Int = synchronized(lock) {
        ensureLoaded()
        preKeys.size
    }

    override fun getIdentityKeyPair(): IdentityKeyPair = synchronized(lock) {
        ensureLoaded()
        cachedIdentityKeyPair ?: run {
            initializeFreshIdentity()
            cachedIdentityKeyPair!!
        }
    }

    override fun getLocalRegistrationId(): Int = synchronized(lock) {
        currentMetaState().registrationId
    }

    override fun saveIdentity(
        address: SignalProtocolAddress,
        identityKey: IdentityKey
    ): IdentityKeyStore.IdentityChange = synchronized(lock) {
        val keyName = addressKey(address)
        val existing = remoteIdentities[keyName]
        remoteIdentities[keyName] = identityKey
        persistRecordLocked(CAT_IDENTITY, keyName, identityKey.serialize())
        if (existing != null && existing != identityKey) {
            onPeerIdentityChanged?.invoke(address.name)
            IdentityKeyStore.IdentityChange.REPLACED_EXISTING
        } else {
            IdentityKeyStore.IdentityChange.NEW_OR_UNCHANGED
        }
    }

    override fun isTrustedIdentity(
        address: SignalProtocolAddress,
        identityKey: IdentityKey,
        direction: IdentityKeyStore.Direction
    ): Boolean = synchronized(lock) {
        val existing = remoteIdentities[addressKey(address)]
        // Trust On First Use; allow seamless key updates after reinstall/phone swap while flagging UI unverified
        if (existing == null || existing == identityKey) {
            true
        } else {
            direction == IdentityKeyStore.Direction.RECEIVING || direction == IdentityKeyStore.Direction.SENDING
        }
    }

    override fun getIdentity(address: SignalProtocolAddress): IdentityKey? = synchronized(lock) {
        ensureLoaded()
        remoteIdentities[addressKey(address)]
    }

    override fun loadPreKey(preKeyId: Int): PreKeyRecord = synchronized(lock) {
        ensureLoaded()
        preKeys[preKeyId] ?: throw InvalidKeyIdException("Missing PreKey $preKeyId")
    }

    override fun storePreKey(preKeyId: Int, record: PreKeyRecord) = synchronized(lock) {
        preKeys[preKeyId] = record
        persistRecordLocked(CAT_PREKEY, preKeyId.toString(), record.serialize())
    }

    override fun containsPreKey(preKeyId: Int): Boolean = synchronized(lock) {
        ensureLoaded()
        preKeys.containsKey(preKeyId)
    }

    override fun removePreKey(preKeyId: Int) = synchronized(lock) {
        preKeys.remove(preKeyId)
        deleteRecordLocked(CAT_PREKEY, preKeyId.toString())
    }

    override fun loadSignedPreKey(signedPreKeyId: Int): SignedPreKeyRecord = synchronized(lock) {
        ensureLoaded()
        signedPreKeys[signedPreKeyId] ?: throw InvalidKeyIdException("Missing SignedPreKey $signedPreKeyId")
    }

    override fun loadSignedPreKeys(): List<SignedPreKeyRecord> = synchronized(lock) {
        ensureLoaded()
        signedPreKeys.values.toList()
    }

    override fun storeSignedPreKey(signedPreKeyId: Int, record: SignedPreKeyRecord) = synchronized(lock) {
        signedPreKeys[signedPreKeyId] = record
        persistRecordLocked(CAT_SIGNED_PREKEY, signedPreKeyId.toString(), record.serialize())
    }

    override fun containsSignedPreKey(signedPreKeyId: Int): Boolean = synchronized(lock) {
        ensureLoaded()
        signedPreKeys.containsKey(signedPreKeyId)
    }

    override fun removeSignedPreKey(signedPreKeyId: Int) = synchronized(lock) {
        signedPreKeys.remove(signedPreKeyId)
        deleteRecordLocked(CAT_SIGNED_PREKEY, signedPreKeyId.toString())
    }

    override fun loadKyberPreKey(kyberPreKeyId: Int): KyberPreKeyRecord = synchronized(lock) {
        ensureLoaded()
        kyberPreKeys[kyberPreKeyId] ?: throw InvalidKeyIdException("Missing KyberPreKey $kyberPreKeyId")
    }

    override fun loadKyberPreKeys(): List<KyberPreKeyRecord> = synchronized(lock) {
        ensureLoaded()
        kyberPreKeys.values.toList()
    }

    override fun storeKyberPreKey(kyberPreKeyId: Int, record: KyberPreKeyRecord) = synchronized(lock) {
        kyberPreKeys[kyberPreKeyId] = record
        persistRecordLocked(CAT_KYBER_PREKEY, kyberPreKeyId.toString(), record.serialize())
    }

    override fun containsKyberPreKey(kyberPreKeyId: Int): Boolean = synchronized(lock) {
        ensureLoaded()
        kyberPreKeys.containsKey(kyberPreKeyId)
    }

    override fun markKyberPreKeyUsed(
        kyberPreKeyId: Int,
        signedPreKeyId: Int,
        baseKey: ECPublicKey
    ) {
        // Keep active last-resort KyberPreKey available for concurrent peer handshakes until next rotation
    }

    override fun loadSession(address: SignalProtocolAddress): SessionRecord = synchronized(lock) {
        ensureLoaded()
        sessions[addressKey(address)] ?: SessionRecord()
    }

    override fun loadExistingSessions(addresses: List<SignalProtocolAddress>): List<SessionRecord> = synchronized(lock) {
        ensureLoaded()
        addresses.map { addr -> sessions[addressKey(addr)] ?: throw org.signal.libsignal.protocol.NoSessionException("No session for $addr") }
    }

    override fun getSubDeviceSessions(name: String): List<Int> = synchronized(lock) {
        ensureLoaded()
        sessions.keys
            .filter { it.startsWith("$name:") }
            .mapNotNull { it.substringAfter(':').toIntOrNull() }
            .filter { it != 1 }
    }

    override fun storeSession(address: SignalProtocolAddress, record: SessionRecord) = synchronized(lock) {
        val key = addressKey(address)
        sessions[key] = record
        persistRecordLocked(CAT_SESSION, key, record.serialize())
    }

    override fun containsSession(address: SignalProtocolAddress): Boolean = synchronized(lock) {
        ensureLoaded()
        val rec = sessions[addressKey(address)]
        rec != null && rec.hasSenderChain()
    }

    override fun deleteSession(address: SignalProtocolAddress) = synchronized(lock) {
        val key = addressKey(address)
        sessions.remove(key)
        deleteRecordLocked(CAT_SESSION, key)
    }

    override fun deleteAllSessions(name: String) = synchronized(lock) {
        val prefix = "$name:"
        val keys = sessions.keys.filter { it.startsWith(prefix) }
        keys.forEach { sessions.remove(it) }
        runBlocking { chatDao.deleteSignalRecordsByPrefix(ownerUserId, CAT_SESSION, "$prefix%") }
    }

    override fun storeSenderKey(
        sender: SignalProtocolAddress,
        distributionId: UUID,
        record: SenderKeyRecord
    ) = synchronized(lock) {
        val key = "${addressKey(sender)}:$distributionId"
        senderKeys[key] = record
        persistRecordLocked(CAT_SENDER_KEY, key, record.serialize())
    }

    override fun loadSenderKey(
        sender: SignalProtocolAddress,
        distributionId: UUID
    ): SenderKeyRecord? = synchronized(lock) {
        ensureLoaded()
        senderKeys["${addressKey(sender)}:$distributionId"]
    }

    fun clearAll() = synchronized(lock) {
        preKeys.clear()
        signedPreKeys.clear()
        kyberPreKeys.clear()
        sessions.clear()
        remoteIdentities.clear()
        senderKeys.clear()
        cachedIdentityKeyPair = null
        cachedMeta = null
        loadedFromRoom = false
        runBlocking { chatDao.deleteAllSignalRecordsForOwner(ownerUserId) }
    }

    private fun persistRecordLocked(category: String, keyName: String, plainBytes: ByteArray) {
        val aad = "sig:$ownerUserId:$category:$keyName"
        val encrypted = TelefamNativeEngine.nativeEncryptBlob(aad, plainBytes) ?: return
        val nowSec = System.currentTimeMillis() / 1000L
        val entity = SignalKeyRecordEntity(
            recordId = "$ownerUserId|$category|$keyName",
            ownerUserId = ownerUserId,
            category = category,
            keyName = keyName,
            encryptedBlob = encrypted,
            updatedAtEpochSec = nowSec
        )
        runBlocking { chatDao.upsertSignalRecord(entity) }
    }

    private fun deleteRecordLocked(category: String, keyName: String) {
        runBlocking { chatDao.deleteSignalRecord(ownerUserId, category, keyName) }
    }

    private fun addressKey(address: SignalProtocolAddress): String = "${address.name}:${address.deviceId}"

    companion object {
        private const val CAT_META = "META"
        private const val CAT_PREKEY = "PREKEY"
        private const val CAT_SIGNED_PREKEY = "SIGNED_PREKEY"
        private const val CAT_KYBER_PREKEY = "KYBER_PREKEY"
        private const val CAT_SESSION = "SESSION"
        private const val CAT_IDENTITY = "IDENTITY"
        private const val CAT_SENDER_KEY = "SENDER_KEY"

        private const val KEY_IDENTITY_PAIR = "identity_pair"
        private const val KEY_META_STATE = "meta_state"

        fun deriveBackupKeyMaterial(userId: String): ByteArray {
            val digest = MessageDigest.getInstance("SHA-256")
            return digest.digest("telefam.signal.backup.kdf:$userId:v1".encodeToByteArray())
        }
    }
}
