package com.telefam.company.server

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TelefamServerRateLimiterTest {

    @Test
    fun escalatingCooldownFollowsOneMinTwiceThenOneHourThenOneDay() = runBlocking {
        val repo = InMemoryEncryptedRepository()
        val limiter = TelefamServerRateLimiter(repo)
        var now = 1_700_000_000L

        // 1st send -> allowed, 60s cooldown
        val r1 = limiter.evaluateAndConsumeSend("acct1", "dev1", "ip1", now)
        assertTrue(r1.allowed)
        assertEquals(60L, r1.cooldownSeconds)

        // Blocked before 60s elapses
        val blocked1 = limiter.evaluateAndConsumeSend("acct1", "dev1", "ip1", now + 30L)
        assertFalse(blocked1.allowed)
        assertEquals(30L, blocked1.cooldownSeconds)

        // 2nd send after 60s -> allowed, 60s cooldown (2nd time)
        now += 61L
        val r2 = limiter.evaluateAndConsumeSend("acct1", "dev1", "ip1", now)
        assertTrue(r2.allowed)
        assertEquals(60L, r2.cooldownSeconds)

        // 3rd send after 60s -> allowed, 3600s (1 hour) cooldown
        now += 61L
        val r3 = limiter.evaluateAndConsumeSend("acct1", "dev1", "ip1", now)
        assertTrue(r3.allowed)
        assertEquals(3600L, r3.cooldownSeconds)

        // Switching phone number on same device & IP is still blocked for remaining 1h
        val blockedOtherAcct = limiter.evaluateAndConsumeSend("acct2", "dev1", "ip1", now + 100L)
        assertFalse(blockedOtherAcct.allowed)
        assertEquals(3500L, blockedOtherAcct.cooldownSeconds)

        // 4th send after 1 hour -> allowed, 86400s (1 day) cooldown
        now += 3601L
        val r4 = limiter.evaluateAndConsumeSend("acct1", "dev1", "ip1", now)
        assertTrue(r4.allowed)
        assertEquals(86400L, r4.cooldownSeconds)
    }
}
