package com.telefam.company.server

import java.util.ArrayDeque
import java.util.concurrent.ConcurrentHashMap

data class FollowRiskDecision(
    val allowed: Boolean,
    val riskScore: Int,
    val actionCount1m: Int,
    val unfollowChurn1m: Int,
    val retryAfterSeconds: Long = 0L
)

class TelefamBotRiskEngine(
    private val repository: TelefamRlsRepository
) {
    companion object {
        const val MAX_FOLLOW_ACTIONS_PER_MINUTE = 20
        const val BLOCK_THRESHOLD_RISK = 75
    }

    private data class ActionEvent(
        val timestampSec: Long,
        val targetUserId: String,
        val isFollow: Boolean
    )

    private class UserWindow {
        val events = ArrayDeque<ActionEvent>()
        var blockedUntilSec: Long = 0L
    }

    private val userWindows = ConcurrentHashMap<String, UserWindow>()
    private val deviceTimestamps = ConcurrentHashMap<String, ArrayDeque<Long>>()
    private val ipTimestamps = ConcurrentHashMap<String, ArrayDeque<Long>>()

    suspend fun evaluateAndConsumeFollowAction(
        userId: String,
        targetUserId: String,
        isFollow: Boolean,
        deviceFpHash: String,
        ipFpHash: String,
        clientRiskHint: Int,
        nowSec: Long
    ): FollowRiskDecision {
        val window = userWindows.computeIfAbsent(userId) { UserWindow() }
        val decision: FollowRiskDecision

        synchronized(window) {
            if (nowSec < window.blockedUntilSec) {
                return FollowRiskDecision(
                    allowed = false,
                    riskScore = 90,
                    actionCount1m = window.events.size,
                    unfollowChurn1m = window.events.count { !it.isFollow },
                    retryAfterSeconds = (window.blockedUntilSec - nowSec).coerceAtLeast(1L)
                )
            }

            while (window.events.isNotEmpty() && nowSec - window.events.peekFirst().timestampSec >= 60L) {
                window.events.removeFirst()
            }

            val count60s = window.events.size
            val count10s = window.events.count { nowSec - it.timestampSec < 10L }
            val unfollowCount60s = window.events.count { !it.isFollow } + if (!isFollow) 1 else 0
            val sameTargetCount60s = window.events.count { it.targetUserId == targetUserId } + 1

            val deviceCount60s = recordDimensionEvent(deviceTimestamps, deviceFpHash, nowSec)
            val ipCount60s = recordDimensionEvent(ipTimestamps, ipFpHash, nowSec)

            var score = 0
            val nextCount60s = count60s + 1
            if (nextCount60s >= MAX_FOLLOW_ACTIONS_PER_MINUTE) {
                score += 45
            } else if (nextCount60s >= 15) {
                score += 25
            } else if (nextCount60s >= 10) {
                score += 12
            }

            val nextCount10s = count10s + 1
            if (nextCount10s >= 6) {
                score += 30
            } else if (nextCount10s >= 4) {
                score += 15
            }

            if (unfollowCount60s >= 6) {
                score += 25
            } else if (unfollowCount60s >= 3) {
                score += 10
            }

            if (sameTargetCount60s >= 3) {
                score += 25
            }

            if (deviceCount60s > 25 || ipCount60s > 40) {
                score += 25
            }

            score += (clientRiskHint.coerceIn(0, 100) / 4)
            score = score.coerceIn(0, 100)

            if (count60s >= MAX_FOLLOW_ACTIONS_PER_MINUTE || score >= BLOCK_THRESHOLD_RISK) {
                val oldestSec = window.events.peekFirst()?.timestampSec ?: nowSec
                val limitWait = (60L - (nowSec - oldestSec)).coerceAtLeast(30L)
                val penaltySec = if (score >= 90) 300L else limitWait.coerceAtLeast(60L)
                window.blockedUntilSec = nowSec + penaltySec
                decision = FollowRiskDecision(
                    allowed = false,
                    riskScore = score,
                    actionCount1m = count60s,
                    unfollowChurn1m = unfollowCount60s,
                    retryAfterSeconds = penaltySec
                )
            } else {
                window.events.addLast(ActionEvent(nowSec, targetUserId, isFollow))
                decision = FollowRiskDecision(
                    allowed = true,
                    riskScore = score,
                    actionCount1m = window.events.size,
                    unfollowChurn1m = window.events.count { !it.isFollow },
                    retryAfterSeconds = 0L
                )
            }
        }

        repository.upsertBotRiskScore(
            userId = userId,
            riskScore = decision.riskScore,
            actionCount1m = decision.actionCount1m,
            unfollowChurn1m = decision.unfollowChurn1m,
            blockedUntilEpochSec = if (decision.allowed) null else nowSec + decision.retryAfterSeconds
        )

        if (!decision.allowed) {
            repository.recordAuditEvent(
                userId = userId,
                eventType = "BOT_RISK_FOLLOW_BLOCK",
                deviceFpHash = deviceFpHash,
                ipFpHash = ipFpHash,
                encryptedContext = null
            )
        }

        return decision
    }

    private fun recordDimensionEvent(
        map: ConcurrentHashMap<String, ArrayDeque<Long>>,
        key: String,
        nowSec: Long
    ): Int {
        if (key.isBlank()) return 0
        val dq = map.computeIfAbsent(key) { ArrayDeque() }
        synchronized(dq) {
            while (dq.isNotEmpty() && nowSec - dq.peekFirst() >= 60L) {
                dq.removeFirst()
            }
            dq.addLast(nowSec)
            return dq.size
        }
    }
}
