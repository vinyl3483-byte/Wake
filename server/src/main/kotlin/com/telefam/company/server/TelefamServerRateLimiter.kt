package com.telefam.company.server

enum class RateDimension {
    ACCOUNT,
    DEVICE,
    IP
}

data class RateLimitRecord(
    val dimension: RateDimension,
    val bucketHash: String,
    val attemptCount: Int,
    val lastAttemptEpochSec: Long,
    val cooldownUntilEpochSec: Long
)

data class RateLimitOutcome(
    val allowed: Boolean,
    val cooldownSeconds: Long
)

class TelefamServerRateLimiter(
    private val repository: TelefamRlsRepository
) {
    companion object {
        const val ONE_MINUTE_SEC = 60L
        const val ONE_HOUR_SEC = 3600L
        const val ONE_DAY_SEC = 86400L

        fun cooldownForAttempt(attemptNumber: Int): Long = when {
            attemptNumber <= 2 -> ONE_MINUTE_SEC
            attemptNumber == 3 -> ONE_HOUR_SEC
            else -> ONE_DAY_SEC
        }
    }

    suspend fun evaluateAndConsumeSend(
        accountHash: String,
        deviceFpHash: String,
        ipFpHash: String,
        nowSec: Long
    ): RateLimitOutcome {
        val buckets = listOf(
            RateDimension.ACCOUNT to accountHash,
            RateDimension.DEVICE to deviceFpHash,
            RateDimension.IP to ipFpHash
        )

        val currentRecords = repository.getRateLimits(buckets)
        var maxWait = 0L
        var maxAttempts = 0

        for ((dim, hash) in buckets) {
            val rec = currentRecords[dim to hash]
            if (rec != null) {
                val windowExpired = (nowSec - rec.lastAttemptEpochSec) >= ONE_DAY_SEC &&
                    nowSec >= rec.cooldownUntilEpochSec
                val effectiveCount = if (windowExpired) 0 else rec.attemptCount
                maxAttempts = maxOf(maxAttempts, effectiveCount)
                if (rec.cooldownUntilEpochSec > nowSec) {
                    maxWait = maxOf(maxWait, rec.cooldownUntilEpochSec - nowSec)
                }
            }
        }

        if (maxWait > 0L) {
            return RateLimitOutcome(allowed = false, cooldownSeconds = maxWait)
        }

        val nextAttempt = maxAttempts + 1
        val cooldownDuration = cooldownForAttempt(nextAttempt)
        val cooldownUntil = nowSec + cooldownDuration

        val updated = buckets.map { (dim, hash) ->
            RateLimitRecord(
                dimension = dim,
                bucketHash = hash,
                attemptCount = nextAttempt,
                lastAttemptEpochSec = nowSec,
                cooldownUntilEpochSec = cooldownUntil
            )
        }
        repository.upsertRateLimits(updated)

        return RateLimitOutcome(allowed = true, cooldownSeconds = cooldownDuration)
    }
}
