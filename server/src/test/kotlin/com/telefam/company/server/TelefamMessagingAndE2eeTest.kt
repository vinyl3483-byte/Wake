package com.telefam.company.server

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TelefamMessagingAndE2eeTest {

    @Test
    fun signalBundlePreKeyPopAndKeyBackupRoundTrip() = runBlocking {
        val repo = InMemoryEncryptedRepository()
        repo.ensureDefaultProfile("alice", AuthChannel.PHONE, "+254700000001", "KE")
        repo.ensureDefaultProfile("bob", AuthChannel.PHONE, "+254700000002", "KE")

        val uploadedCount = repo.upsertSignalBundleWithRls(
            userId = "bob",
            deviceFpHash = "dev_bob",
            bundle = UploadSignalBundleRequest(
                registrationId = 12345,
                deviceId = 1,
                identityKeyB64 = "id_bob_b64",
                signedPreKeyId = 10,
                signedPreKeyB64 = "spk_bob_b64",
                signedPreKeySignatureB64 = "spksig_bob_b64",
                kyberPreKeyId = 20,
                kyberPreKeyB64 = "kpk_bob_b64",
                kyberPreKeySignatureB64 = "kpksig_bob_b64",
                oneTimePreKeys = listOf(
                    SignalOneTimePreKeyDto(101, "opk_101"),
                    SignalOneTimePreKeyDto(102, "opk_102")
                )
            )
        )
        assertEquals(2, uploadedCount)

        val (bundle1, rem1) = repo.fetchSignalBundleForPeerWithRls("alice", "dev_alice", "bob")
        assertNotNull(bundle1)
        assertEquals(101, bundle1?.oneTimePreKey?.keyId)
        assertEquals(1, rem1)

        val (bundle2, rem2) = repo.fetchSignalBundleForPeerWithRls("alice", "dev_alice", "bob")
        assertNotNull(bundle2)
        assertEquals(102, bundle2?.oneTimePreKey?.keyId)
        assertEquals(0, rem2)

        val emptyBackup = repo.getSignalBackupWithRls("bob", "dev_bob")
        assertFalse(emptyBackup.exists)

        val savedBackup = repo.upsertSignalBackupWithRls("bob", "dev_bob", "sealed_chacha20_blob", 1)
        assertTrue(savedBackup.exists)
        assertEquals("sealed_chacha20_blob", repo.getSignalBackupWithRls("bob", "dev_bob").sealedBackupB64)
    }

    @Test
    fun encryptedMessagesRespectBlocksMessageRequestsDisappearingAndReceipts() = runBlocking {
        val repo = InMemoryEncryptedRepository()
        repo.ensureDefaultProfile("alice", AuthChannel.PHONE, "+254700000010", "KE")
        repo.ensureDefaultProfile("bob", AuthChannel.PHONE, "+254700000020", "KE")
        repo.ensureDefaultProfile("carol", AuthChannel.PHONE, "+254700000030", "KE")

        // Send ciphertext only (no plaintext fields exist in EncryptedMessageDto)
        val msg1 = repo.sendEncryptedMessageWithRls(
            senderUserId = "alice",
            deviceFpHash = "dev_a",
            recipientUserId = "bob",
            req = SendEncryptedMessageRequest(
                clientMsgId = "client-1",
                recipientUserId = "bob",
                ciphertextB64 = "Y2lwaGVydGV4dF9vbmU=",
                ciphertextType = 3
            )
        )
        assertNotNull(msg1)
        assertEquals("SENT", msg1!!.deliveryState)
        assertEquals("Y2lwaGVydGV4dF9vbmU=", msg1.ciphertextB64)

        val (aliceBobPage, hasMore) = repo.listMessagesWithRls("bob", "dev_b", "alice", null, 20)
        assertFalse(hasMore)
        assertEquals(1, aliceBobPage.size)

        val convsBeforeRead = repo.listConversationsWithRls("bob", "dev_b")
        assertEquals(1, convsBeforeRead.size)
        assertEquals(1, convsBeforeRead.first().unreadCount)

        val (delivIds, delivCount) = repo.updateReceiptsWithRls("bob", "dev_b", "alice", listOf(msg1.messageId), "DELIVERED")
        assertEquals(1, delivCount)
        assertEquals(listOf(msg1.messageId), delivIds)

        val (readIds, readCount) = repo.updateReceiptsWithRls("bob", "dev_b", "alice", listOf(msg1.messageId), "READ")
        assertEquals(1, readCount)
        assertEquals(listOf(msg1.messageId), readIds)

        val convsAfterRead = repo.listConversationsWithRls("bob", "dev_b")
        assertEquals(0, convsAfterRead.first().unreadCount)

        // Disappearing settings sanitize to valid enum bucket
        val chatSettings = repo.upsertChatSettingsWithRls("alice", "dev_a", "bob", 0L, 12345L)
        assertNotNull(chatSettings)
        assertEquals(0L, chatSettings!!.disappearingSeconds)
        val chatSettings24h = repo.upsertChatSettingsWithRls("alice", "dev_a", "bob", 0L, 86400L)
        assertEquals(86400L, chatSettings24h!!.disappearingSeconds)

        // Blocking prevents message delivery and bundle retrieval
        assertTrue(repo.blockUserWithRls("bob", "dev_b", "alice"))
        val blockedBundle = repo.fetchSignalBundleForPeerWithRls("alice", "dev_a", "bob").first
        assertNull(blockedBundle)
        val blockedMsg = repo.sendEncryptedMessageWithRls(
            senderUserId = "alice",
            deviceFpHash = "dev_a",
            recipientUserId = "bob",
            req = SendEncryptedMessageRequest("c2", "bob", "Y2lwaGVydGV4dF8y", 2)
        )
        assertNull(blockedMsg)

        // Carol disables messageRequest -> non-follower cannot message until followed
        repo.upsertPrivacySettingsWithRls(
            userId = "carol",
            deviceFpHash = "dev_c",
            settings = PrivacySettingsDto(messageRequest = false)
        )
        val deniedNonFollower = repo.sendEncryptedMessageWithRls(
            senderUserId = "alice",
            deviceFpHash = "dev_a",
            recipientUserId = "carol",
            req = SendEncryptedMessageRequest("c3", "carol", "Y2lwaGVydGV4dF8z", 3)
        )
        assertNull(deniedNonFollower)

        repo.followUserWithRls("carol", "dev_c", "alice")
        val allowedAfterFollow = repo.sendEncryptedMessageWithRls(
            senderUserId = "alice",
            deviceFpHash = "dev_a",
            recipientUserId = "carol",
            req = SendEncryptedMessageRequest("c4", "carol", "Y2lwaGVydGV4dF80", 3)
        )
        assertNotNull(allowedAfterFollow)

        // Peer privacy restrictions propagate to chat settings and conversations
        repo.upsertPrivacySettingsWithRls(
            userId = "carol",
            deviceFpHash = "dev_c",
            settings = PrivacySettingsDto(
                whoCanScreenshot = PrivacyAudience.NOBODY,
                copyMessages = PrivacyAudience.NOBODY,
                forwardMessage = PrivacyAudience.NOBODY
            )
        )
        val aliceCarolSettings = repo.getChatSettingsWithRls("alice", "dev_a", "carol")
        assertFalse(aliceCarolSettings.peerAllowsScreenshot)
        assertFalse(aliceCarolSettings.peerAllowsCopy)
        assertFalse(aliceCarolSettings.peerAllowsForward)

        val aliceConvs = repo.listConversationsWithRls("alice", "dev_a")
        val carolConv = aliceConvs.firstOrNull { it.peerUserId == "carol" }
        assertNotNull(carolConv)
        assertFalse(carolConv!!.peerAllowsScreenshot)
        assertFalse(carolConv.peerAllowsCopy)
        assertFalse(carolConv.peerAllowsForward)

        // Only the sender can delete a message for everyone
        val deletedByRecipient = repo.deleteMessageForEveryoneWithRls(
            senderUserId = "carol",
            deviceFpHash = "dev_c",
            peerUserId = "alice",
            messageId = allowedAfterFollow!!.messageId
        )
        assertFalse(deletedByRecipient)

        val deletedBySender = repo.deleteMessageForEveryoneWithRls(
            senderUserId = "alice",
            deviceFpHash = "dev_a",
            peerUserId = "carol",
            messageId = allowedAfterFollow.messageId
        )
        assertTrue(deletedBySender)

        val (remainingCarolMsgs, _) = repo.listMessagesWithRls("carol", "dev_c", "alice", null, 20)
        assertTrue(remainingCarolMsgs.none { it.messageId == allowedAfterFollow.messageId })
    }

    @Test
    fun chatFoldersMessageRequestsArchiveLockAndResetWorkWithRls() = runBlocking {
        val repo = InMemoryEncryptedRepository()
        repo.ensureDefaultProfile("alice", AuthChannel.PHONE, "+254700000101", "KE")
        repo.ensureDefaultProfile("bob", AuthChannel.PHONE, "+254700000102", "KE")
        repo.ensureDefaultProfile("carol", AuthChannel.PHONE, "+254700000103", "KE")

        // Alice sends message to Bob (Bob does not follow Alice) -> PENDING message request for Bob
        val m1 = repo.sendEncryptedMessageWithRls(
            senderUserId = "alice",
            deviceFpHash = "dev_a",
            recipientUserId = "bob",
            req = SendEncryptedMessageRequest("req-1", "bob", "Y2lwaGVyX3JlcV8x", 3)
        )
        assertNotNull(m1)

        val bobConvsInitial = repo.listConversationsWithRls("bob", "dev_b")
        val aliceRequestForBob = bobConvsInitial.firstOrNull { it.peerUserId == "alice" }
        assertNotNull(aliceRequestForBob)
        assertEquals("PENDING", aliceRequestForBob!!.requestStatus)

        // Carol also messages Bob, then Bob declines Carol
        repo.sendEncryptedMessageWithRls(
            senderUserId = "carol",
            deviceFpHash = "dev_c",
            recipientUserId = "bob",
            req = SendEncryptedMessageRequest("req-2", "bob", "Y2lwaGVyX3JlcV8y", 3)
        )
        val declined = repo.updateChatFolderStateWithRls("bob", "dev_b", "carol", null, null, "DECLINED")
        assertNotNull(declined)
        assertEquals("DECLINED", declined!!.requestStatus)
        assertTrue(repo.listConversationsWithRls("bob", "dev_b").none { it.peerUserId == "carol" })

        // Bob accepts Alice -> moves to ACCEPTED
        val accepted = repo.updateChatFolderStateWithRls("bob", "dev_b", "alice", null, null, "ACCEPTED")
        assertNotNull(accepted)
        assertEquals("ACCEPTED", accepted!!.requestStatus)

        // Bob archives Alice, then unarchives
        val archived = repo.updateChatFolderStateWithRls("bob", "dev_b", "alice", true, null, null)
        assertTrue(archived!!.isArchived)
        assertFalse(archived.isLocked)

        // Locking Alice clears archive and puts in Locked Chats
        val locked = repo.updateChatFolderStateWithRls("bob", "dev_b", "alice", null, true, null)
        assertTrue(locked!!.isLocked)
        assertFalse(locked.isArchived)

        // Resetting locked chats clears Alice's messages from Bob's view while leaving Alice's own outbox intact
        val clearedCount = repo.resetLockedChatsWithRls("bob", "dev_b")
        assertEquals(1, clearedCount)

        val bobSettingsAfterReset = repo.getChatSettingsWithRls("bob", "dev_b", "alice")
        assertFalse(bobSettingsAfterReset.isLocked)
        val (bobMsgsAfterReset, _) = repo.listMessagesWithRls("bob", "dev_b", "alice", null, 20)
        assertTrue(bobMsgsAfterReset.isEmpty())

        val (aliceMsgsAfterBobReset, _) = repo.listMessagesWithRls("alice", "dev_a", "bob", null, 20)
        assertEquals(1, aliceMsgsAfterBobReset.size)
    }
}

