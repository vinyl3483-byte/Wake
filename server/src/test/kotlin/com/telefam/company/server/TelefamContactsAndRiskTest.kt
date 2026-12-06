package com.telefam.company.server

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TelefamContactsAndRiskTest {

    @Test
    fun followRateLimitAllows20PerMinuteAndBlocks21st() = runBlocking {
        val repo = InMemoryEncryptedRepository()
        val riskEngine = TelefamBotRiskEngine(repo)
        val baseTime = 1_750_000_000L

        // Spread 20 actions across 55 seconds so 10s burst & unfollow churn don't trip bot score early
        for (i in 0 until 20) {
            val res = riskEngine.evaluateAndConsumeFollowAction(
                userId = "user-viewer",
                targetUserId = "target-$i",
                isFollow = true,
                deviceFpHash = "dev_fp_1",
                ipFpHash = "ip_fp_1",
                clientRiskHint = 0,
                nowSec = baseTime + (i * 2L)
            )
            assertTrue("Action $i should be allowed", res.allowed)
        }

        val blocked = riskEngine.evaluateAndConsumeFollowAction(
            userId = "user-viewer",
            targetUserId = "target-20",
            isFollow = true,
            deviceFpHash = "dev_fp_1",
            ipFpHash = "ip_fp_1",
            clientRiskHint = 0,
            nowSec = baseTime + 45L
        )
        assertFalse(blocked.allowed)
        assertTrue(blocked.retryAfterSeconds >= 1L)
    }

    @Test
    fun botChurnAndBurstTriggersRiskBlock() = runBlocking {
        val repo = InMemoryEncryptedRepository()
        val riskEngine = TelefamBotRiskEngine(repo)
        val t = 1_750_001_000L

        // Toggle follow/unfollow on same target rapidly in 1 second
        var blocked = false
        for (i in 0 until 8) {
            val res = riskEngine.evaluateAndConsumeFollowAction(
                userId = "bot-user",
                targetUserId = "victim-1",
                isFollow = (i % 2 == 0),
                deviceFpHash = "bot_dev",
                ipFpHash = "bot_ip",
                clientRiskHint = 50,
                nowSec = t
            )
            if (!res.allowed) {
                blocked = true
                assertTrue(res.riskScore >= TelefamBotRiskEngine.BLOCK_THRESHOLD_RISK)
                break
            }
        }
        assertTrue("Rapid toggle churn should trigger bot risk block", blocked)
    }

    @Test
    fun mutualFollowAndBlockStateTransitions() = runBlocking {
        val repo = InMemoryEncryptedRepository()
        repo.ensureDefaultProfile("u1", AuthChannel.PHONE, "+254700000011", "KE")
        repo.ensureDefaultProfile("u2", AuthChannel.GOOGLE, "kerinaog26@gmail.com", "KE")

        val u1ViewBefore = repo.getPublicProfileWithRls("u1", "d1", "u2")!!
        assertEquals(RelationshipState.FOLLOW, u1ViewBefore.relationship)

        val u2FollowsU1 = repo.followUserWithRls("u2", "d2", "u1")!!
        assertEquals(RelationshipState.FOLLOWING, u2FollowsU1.relationship)

        val u1ViewFollowBack = repo.getPublicProfileWithRls("u1", "d1", "u2")!!
        assertEquals(RelationshipState.FOLLOW_BACK, u1ViewFollowBack.relationship)

        val u1FollowsBack = repo.followUserWithRls("u1", "d1", "u2")!!
        assertEquals(RelationshipState.FRIENDS, u1FollowsBack.relationship)
        assertEquals(1L, u1FollowsBack.followersCount)

        // Block removes mutual edges and hides profile
        assertTrue(repo.blockUserWithRls("u1", "d1", "u2"))
        assertNull(repo.getPublicProfileWithRls("u1", "d1", "u2"))
        val (u1Followers, _) = repo.listFollowersWithRls("u1", "d1", "u1", 0, 20)
        assertTrue(u1Followers.isEmpty())
    }

    @Test
    fun nicknameAndReportInputsAreSanitized() {
        val nick = TelefamProfileSanitizer.sanitizeNickname("  <img src=x>Bestie \u202E🌟 ")
        assertFalse(nick.contains("<"))
        assertFalse(nick.contains("\u202E"))
        assertTrue(nick.contains("Bestie"))
        assertTrue(nick.contains("🌟"))

        val reason = TelefamProfileSanitizer.sanitizeReportReason("Spam <b>bot</b>")
        assertEquals("Spam bbot/b", reason)

        val details = TelefamProfileSanitizer.sanitizeReportDetails("Line1\nLine2<script>")
        assertTrue(details.contains("Line1\nLine2"))
        assertFalse(details.contains("<"))
    }
}
