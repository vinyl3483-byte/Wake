package com.telefam.company.app

import com.telefam.company.app.e2ee.TelefamE2eePayload
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.signal.libsignal.protocol.IdentityKeyPair
import org.signal.libsignal.protocol.SessionBuilder
import org.signal.libsignal.protocol.SessionCipher
import org.signal.libsignal.protocol.SignalProtocolAddress
import org.signal.libsignal.protocol.ecc.ECKeyPair
import org.signal.libsignal.protocol.fingerprint.NumericFingerprintGenerator
import org.signal.libsignal.protocol.kem.KEMKeyPair
import org.signal.libsignal.protocol.kem.KEMKeyType
import org.signal.libsignal.protocol.message.PreKeySignalMessage
import org.signal.libsignal.protocol.message.SignalMessage
import org.signal.libsignal.protocol.state.KyberPreKeyRecord
import org.signal.libsignal.protocol.state.PreKeyBundle
import org.signal.libsignal.protocol.state.PreKeyRecord
import org.signal.libsignal.protocol.state.SignedPreKeyRecord
import org.signal.libsignal.protocol.state.impl.InMemorySignalProtocolStore
import org.signal.libsignal.protocol.util.KeyHelper

class TelefamSignalE2eeUnitTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun buildBundleForStore(
        store: InMemorySignalProtocolStore,
        preKeyId: Int,
        signedPreKeyId: Int,
        kyberPreKeyId: Int
    ): PreKeyBundle {
        val nowMs = System.currentTimeMillis()
        val identity = store.identityKeyPair
        val oneTimeKp = ECKeyPair.generate()
        store.storePreKey(preKeyId, PreKeyRecord(preKeyId, oneTimeKp))

        val signedKp = ECKeyPair.generate()
        val signedSig = identity.privateKey.calculateSignature(signedKp.publicKey.serialize())
        store.storeSignedPreKey(
            signedPreKeyId,
            SignedPreKeyRecord(signedPreKeyId, nowMs, signedKp, signedSig)
        )

        val kyberKp = KEMKeyPair.generate(KEMKeyType.KYBER_1024)
        val kyberSig = identity.privateKey.calculateSignature(kyberKp.publicKey.serialize())
        store.storeKyberPreKey(
            kyberPreKeyId,
            KyberPreKeyRecord(kyberPreKeyId, nowMs, kyberKp, kyberSig)
        )

        return PreKeyBundle(
            store.localRegistrationId,
            1,
            preKeyId,
            oneTimeKp.publicKey,
            signedPreKeyId,
            signedKp.publicKey,
            signedSig,
            identity.publicKey,
            kyberPreKeyId,
            kyberKp.publicKey,
            kyberSig
        )
    }

    @Test
    fun realLibsignalPqxdhHandshakeAndDoubleRatchetPayloadRoundTrip() {
        val aliceAddr = SignalProtocolAddress("user_alice", 1)
        val bobAddr = SignalProtocolAddress("user_bob", 1)

        val aliceStore = InMemorySignalProtocolStore(
            IdentityKeyPair.generate(),
            KeyHelper.generateRegistrationId(false)
        )
        val bobStore = InMemorySignalProtocolStore(
            IdentityKeyPair.generate(),
            KeyHelper.generateRegistrationId(false)
        )

        val bobBundle = buildBundleForStore(bobStore, preKeyId = 10, signedPreKeyId = 20, kyberPreKeyId = 30)
        SessionBuilder(aliceStore, bobAddr).process(bobBundle)

        val outboundPayload = TelefamE2eePayload(
            messageType = "TEXT",
            text = "Habari! End-to-end encrypted via libsignal PQXDH.",
            replyToMessageId = "msg-0999",
            replySenderName = "Alice",
            replyPreview = "Previous quote",
            sentAtEpochSec = 1_765_000_001L
        )
        val aliceCipher = SessionCipher(aliceStore, bobAddr)
        val wireMsg = aliceCipher.encrypt(json.encodeToString(outboundPayload).encodeToByteArray())
        assertEquals(3, wireMsg.type) // PreKeySignalMessage

        val bobCipher = SessionCipher(bobStore, aliceAddr)
        val decryptedBytes = bobCipher.decrypt(PreKeySignalMessage(wireMsg.serialize()))
        val decoded = json.decodeFromString<TelefamE2eePayload>(decryptedBytes.decodeToString())
        assertEquals(outboundPayload, decoded)

        // Reply from Bob back to Alice with Double Ratchet SignalMessage
        val stickerPayload = TelefamE2eePayload(
            messageType = "STICKER",
            mediaUrl = "https://open-mood-sticker-atlas.lovable.app/stickers/fox_wave.webp",
            previewUrl = "https://open-mood-sticker-atlas.lovable.app/stickers/fox_wave.webp",
            mediaExt = "webp",
            mediaTitle = "Fox Wave",
            width = 512,
            height = 512,
            sentAtEpochSec = 1_765_000_002L
        )
        val replyMsg = bobCipher.encrypt(json.encodeToString(stickerPayload).encodeToByteArray())
        assertEquals(2, replyMsg.type) // SignalMessage

        val aliceDecodedSticker = json.decodeFromString<TelefamE2eePayload>(
            aliceCipher.decrypt(SignalMessage(replyMsg.serialize())).decodeToString()
        )
        assertEquals(stickerPayload, aliceDecodedSticker)
    }

    @Test
    fun symmetric60DigitSafetyNumbersMatchOnBothDevices() {
        val aliceId = IdentityKeyPair.generate()
        val bobId = IdentityKeyPair.generate()
        val gen = NumericFingerprintGenerator(5200)

        val aliceFp = gen.createFor(
            2,
            "user_alice".encodeToByteArray(),
            aliceId.publicKey,
            "user_bob".encodeToByteArray(),
            bobId.publicKey
        )
        val bobFp = gen.createFor(
            2,
            "user_bob".encodeToByteArray(),
            bobId.publicKey,
            "user_alice".encodeToByteArray(),
            aliceId.publicKey
        )

        val digitsAlice = aliceFp.displayableFingerprint.displayText
        val digitsBob = bobFp.displayableFingerprint.displayText
        assertEquals(60, digitsAlice.length)
        assertTrue(digitsAlice.all { it.isDigit() })
        assertEquals(digitsAlice, digitsBob)
    }

    @Test
    fun uninstallReinstallOrPhoneSwitchRestoresIdentityAndDecryptsFreshPreKeyMessages() {
        val aliceAddr = SignalProtocolAddress("user_alice", 1)
        val bobAddr = SignalProtocolAddress("user_bob", 1)

        val aliceStore = InMemorySignalProtocolStore(
            IdentityKeyPair.generate(),
            KeyHelper.generateRegistrationId(false)
        )
        val bobOriginalIdentity = IdentityKeyPair.generate()
        val bobRegId = KeyHelper.generateRegistrationId(false)
        val serializedIdentity = bobOriginalIdentity.serialize()

        // Simulate uninstall/reinstall or switching phone: new empty store hydrated with sealed identity backup
        val restoredBobIdentity = IdentityKeyPair(serializedIdentity)
        assertArrayEquals(bobOriginalIdentity.publicKey.serialize(), restoredBobIdentity.publicKey.serialize())

        val bobReinstalledStore = InMemorySignalProtocolStore(restoredBobIdentity, bobRegId)
        val freshBundle = buildBundleForStore(
            bobReinstalledStore,
            preKeyId = 500,
            signedPreKeyId = 600,
            kyberPreKeyId = 700
        )

        // Alice resets or builds session against Bob's freshly published PreKeyBundle on new device
        SessionBuilder(aliceStore, bobAddr).process(freshBundle)
        val aliceCipher = SessionCipher(aliceStore, bobAddr)
        val cipherPacket = aliceCipher.encrypt("Welcome back after reinstalling!".encodeToByteArray())
        assertEquals(3, cipherPacket.type)

        val bobReinstalledCipher = SessionCipher(bobReinstalledStore, aliceAddr)
        val plain = bobReinstalledCipher.decrypt(PreKeySignalMessage(cipherPacket.serialize())).decodeToString()
        assertEquals("Welcome back after reinstalling!", plain)
        assertFalse(plain.isEmpty())
    }

    @Test
    fun encryptedControlActionsRoundTripOverDoubleRatchet() {
        val aliceAddr = SignalProtocolAddress("user_alice", 1)
        val bobAddr = SignalProtocolAddress("user_bob", 1)

        val aliceStore = InMemorySignalProtocolStore(
            IdentityKeyPair.generate(),
            KeyHelper.generateRegistrationId(false)
        )
        val bobStore = InMemorySignalProtocolStore(
            IdentityKeyPair.generate(),
            KeyHelper.generateRegistrationId(false)
        )

        val bobBundle = buildBundleForStore(bobStore, preKeyId = 11, signedPreKeyId = 21, kyberPreKeyId = 31)
        SessionBuilder(aliceStore, bobAddr).process(bobBundle)

        val aliceCipher = SessionCipher(aliceStore, bobAddr)
        val bobCipher = SessionCipher(bobStore, aliceAddr)

        // Initial session bootstrap message from Alice -> Bob (PreKeySignalMessage)
        val initMsg = TelefamE2eePayload(
            messageType = "TEXT",
            text = "Hello Bob!",
            sentAtEpochSec = 1_765_000_010L
        )
        val initWire = aliceCipher.encrypt(json.encodeToString(initMsg).encodeToByteArray())
        assertEquals(3, initWire.type)
        val initDecoded = json.decodeFromString<TelefamE2eePayload>(
            bobCipher.decrypt(PreKeySignalMessage(initWire.serialize())).decodeToString()
        )
        assertEquals("Hello Bob!", initDecoded.text)

        // Bob replies to complete the ratchet turn so Alice sends SignalMessage (type 2)
        val bobAck = TelefamE2eePayload(
            messageType = "TEXT",
            text = "Hi Alice!",
            sentAtEpochSec = 1_765_000_010L
        )
        val bobAckWire = bobCipher.encrypt(json.encodeToString(bobAck).encodeToByteArray())
        assertEquals(2, bobAckWire.type)
        val aliceAckDecoded = json.decodeFromString<TelefamE2eePayload>(
            aliceCipher.decrypt(SignalMessage(bobAckWire.serialize())).decodeToString()
        )
        assertEquals("Hi Alice!", aliceAckDecoded.text)

        val controlActions = listOf(
            TelefamE2eePayload(
                controlAction = "REACT",
                targetMessageId = "msg-101",
                targetClientMsgId = "client-101",
                reactionEmoji = "❤️",
                sentAtEpochSec = 1_765_000_011L
            ),
            TelefamE2eePayload(
                controlAction = "EDIT",
                targetMessageId = "msg-101",
                targetClientMsgId = "client-101",
                text = "Hello Bob (edited)!",
                isEdited = true,
                sentAtEpochSec = 1_765_000_012L
            ),
            TelefamE2eePayload(
                controlAction = "PIN",
                targetMessageId = "msg-101",
                targetClientMsgId = "client-101",
                text = "Hello Bob (edited)!",
                sentAtEpochSec = 1_765_000_013L
            ),
            TelefamE2eePayload(
                controlAction = "UNPIN",
                targetMessageId = "msg-101",
                targetClientMsgId = "client-101",
                sentAtEpochSec = 1_765_000_014L
            ),
            TelefamE2eePayload(
                controlAction = "DELETE_ALL",
                targetMessageId = "msg-101",
                targetClientMsgId = "client-101",
                sentAtEpochSec = 1_765_000_015L
            )
        )

        controlActions.forEach { action ->
            val encrypted = aliceCipher.encrypt(json.encodeToString(action).encodeToByteArray())
            assertEquals(2, encrypted.type) // SignalMessage on established Double Ratchet
            val decrypted = json.decodeFromString<TelefamE2eePayload>(
                bobCipher.decrypt(SignalMessage(encrypted.serialize())).decodeToString()
            )
            assertEquals(action, decrypted)
        }
    }
}

