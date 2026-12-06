package com.telefam.company.server

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import java.sql.Connection
import java.sql.Timestamp
import java.time.Instant
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class StoredUser(
    val userId: String,
    val identifierBlindIndex: String,
    val googleSubBlindIndex: String?,
    val channel: AuthChannel,
    val encryptedIdentifier: ByteArray,
    val maskedIdentifier: String,
    val isVerified: Boolean
)

data class StoredOtpChallenge(
    val challengeId: String,
    val channel: AuthChannel,
    val accountBlindIndex: String,
    val deviceFpHash: String,
    val ipFpHash: String,
    val otpHmacHash: String,
    val linkTokenHash: String?,
    val encryptedTarget: ByteArray,
    val failedAttempts: Int,
    val expiresAtEpochSec: Long,
    val consumedAtEpochSec: Long?
)

data class StoredSession(
    val sessionId: String,
    val userId: String,
    val deviceFpHash: String,
    val ipFpHash: String,
    val tokenFamilyId: String,
    val refreshTokenHash: String,
    val revoked: Boolean,
    val expiresAtEpochSec: Long
)

data class StoredMediaObject(
    val mediaId: String,
    val userId: String,
    val kind: MediaKind,
    val sha256Fingerprint: String,
    val mimeType: String,
    val byteSize: Int,
    val storageKey: String
)

sealed class ProfileUpdateOutcome {
    data class Success(val profile: ProfileDto) : ProfileUpdateOutcome()
    data object UsernameTaken : ProfileUpdateOutcome()
    data object NotFound : ProfileUpdateOutcome()
}

interface TelefamRlsRepository {
    suspend fun getRateLimits(buckets: List<Pair<RateDimension, String>>): Map<Pair<RateDimension, String>, RateLimitRecord>
    suspend fun upsertRateLimits(records: List<RateLimitRecord>)
    suspend fun createOtpChallenge(challenge: StoredOtpChallenge)
    suspend fun getOtpChallenge(challengeId: String): StoredOtpChallenge?
    suspend fun getOtpChallengeByLinkTokenHash(linkTokenHash: String): StoredOtpChallenge?
    suspend fun incrementOtpFailure(challengeId: String)
    suspend fun markChallengeConsumed(challengeId: String, nowSec: Long)
    suspend fun upsertVerifiedUserAndDevice(
        identifierBlindIndex: String,
        googleSubBlindIndex: String?,
        channel: AuthChannel,
        encryptedIdentifier: ByteArray,
        maskedIdentifier: String,
        deviceFpHash: String,
        ipFpHash: String,
        hardwareDigestHash: String,
        encryptedDeviceMeta: ByteArray
    ): StoredUser
    suspend fun findUserWithRls(userId: String, deviceFpHash: String): StoredUser?
    suspend fun createSession(session: StoredSession)
    suspend fun findSessionByRefreshHash(refreshHash: String): StoredSession?
    suspend fun revokeSessionFamily(tokenFamilyId: String)
    suspend fun revokeSessionById(userId: String, sessionId: String)
    suspend fun recordAuditEvent(
        userId: String?,
        eventType: String,
        deviceFpHash: String,
        ipFpHash: String,
        encryptedContext: ByteArray?
    )
    suspend fun getUserThemePreference(userId: String, deviceFpHash: String): ThemePreferenceMode
    suspend fun upsertUserThemePreference(userId: String, deviceFpHash: String, themeMode: ThemePreferenceMode)
    suspend fun getUserAppearancePreferences(userId: String, deviceFpHash: String): UserPreferencesPayload
    suspend fun upsertUserAppearancePreferences(userId: String, deviceFpHash: String, payload: UserPreferencesPayload)
    suspend fun getPrivacySettingsWithRls(userId: String, deviceFpHash: String): PrivacySettingsDto
    suspend fun upsertPrivacySettingsWithRls(userId: String, deviceFpHash: String, settings: PrivacySettingsDto): PrivacySettingsDto
    suspend fun ensureDefaultProfile(
        userId: String,
        channel: AuthChannel,
        plainIdentifier: String,
        detectedCountryCode: String
    ): ProfileDto
    suspend fun getProfileWithRls(userId: String, deviceFpHash: String): ProfileDto?
    suspend fun updateProfileWithRls(
        userId: String,
        deviceFpHash: String,
        displayName: String,
        username: String,
        bio: String,
        countryCode: String,
        gender: GenderOption
    ): ProfileUpdateOutcome
    suspend fun attachAvatarWithRls(
        userId: String,
        deviceFpHash: String,
        media: StoredMediaObject
    ): ProfileDto?
    suspend fun addBackgroundWithRls(
        userId: String,
        deviceFpHash: String,
        media: StoredMediaObject
    ): Pair<ProfileDto?, String?>
    suspend fun removeBackgroundWithRls(
        userId: String,
        deviceFpHash: String,
        mediaId: String
    ): ProfileDto?
    suspend fun getMediaObjectWithRls(
        userId: String,
        deviceFpHash: String,
        mediaId: String
    ): StoredMediaObject?
    suspend fun listContactsWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        tab: ContactsTab,
        query: String,
        offset: Int,
        limit: Int
    ): Pair<List<ContactSummaryDto>, Boolean>
    suspend fun getPublicProfileWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String
    ): PublicUserProfileDto?
    suspend fun followUserWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String
    ): FollowActionResponse?
    suspend fun unfollowUserWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String
    ): FollowActionResponse?
    suspend fun listFollowersWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String,
        offset: Int,
        limit: Int
    ): Pair<List<ContactSummaryDto>, Boolean>
    suspend fun listFollowingWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String,
        offset: Int,
        limit: Int
    ): Pair<List<ContactSummaryDto>, Boolean>
    suspend fun listSubscribersWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String,
        offset: Int,
        limit: Int
    ): Pair<List<ContactSummaryDto>, Boolean>
    suspend fun setNicknameWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String,
        nickname: String
    ): PublicUserProfileDto?
    suspend fun blockUserWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String
    ): Boolean
    suspend fun unblockUserWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String
    ): Boolean
    suspend fun submitReportWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String,
        reason: String,
        details: String
    ): String?
    suspend fun upsertBotRiskScore(
        userId: String,
        riskScore: Int,
        actionCount1m: Int,
        unfollowChurn1m: Int,
        blockedUntilEpochSec: Long?
    )

    suspend fun upsertSignalBundleWithRls(
        userId: String,
        deviceFpHash: String,
        bundle: UploadSignalBundleRequest
    ): Int

    suspend fun fetchSignalBundleForPeerWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String
    ): Pair<RemoteSignalBundleDto?, Int>

    suspend fun upsertSignalBackupWithRls(
        userId: String,
        deviceFpHash: String,
        sealedBackupB64: String,
        backupVersion: Int
    ): SignalKeyBackupResponse

    suspend fun getSignalBackupWithRls(
        userId: String,
        deviceFpHash: String
    ): SignalKeyBackupResponse

    suspend fun getChatSettingsWithRls(
        ownerUserId: String,
        deviceFpHash: String,
        peerUserId: String
    ): ChatSettingsResponse

    suspend fun upsertChatSettingsWithRls(
        ownerUserId: String,
        deviceFpHash: String,
        peerUserId: String,
        mutedUntilEpochSec: Long,
        disappearingSeconds: Long
    ): ChatSettingsResponse?

    suspend fun sendEncryptedMessageWithRls(
        senderUserId: String,
        deviceFpHash: String,
        recipientUserId: String,
        req: SendEncryptedMessageRequest
    ): EncryptedMessageDto?

    suspend fun listMessagesWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        peerUserId: String,
        beforeEpochSec: Long?,
        limit: Int
    ): Pair<List<EncryptedMessageDto>, Boolean>

    suspend fun updateReceiptsWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        peerUserId: String,
        messageIds: List<String>,
        targetState: String
    ): Pair<List<String>, Int>

    suspend fun listConversationsWithRls(
        viewerUserId: String,
        deviceFpHash: String
    ): List<ChatConversationSummaryDto>

    suspend fun deleteMessageForEveryoneWithRls(
        senderUserId: String,
        deviceFpHash: String,
        peerUserId: String,
        messageId: String
    ): Boolean

    suspend fun updateChatFolderStateWithRls(
        ownerUserId: String,
        deviceFpHash: String,
        peerUserId: String,
        isArchived: Boolean?,
        isLocked: Boolean?,
        requestStatus: String?
    ): ChatSettingsResponse?

    suspend fun resetLockedChatsWithRls(
        ownerUserId: String,
        deviceFpHash: String
    ): Int
}

class InMemoryEncryptedRepository : TelefamRlsRepository {
    private val rateLimits = ConcurrentHashMap<Pair<RateDimension, String>, RateLimitRecord>()
    private val challenges = ConcurrentHashMap<String, StoredOtpChallenge>()
    private val usersByBlind = ConcurrentHashMap<String, StoredUser>()
    private val usersById = ConcurrentHashMap<String, StoredUser>()
    private val sessionsByRefresh = ConcurrentHashMap<String, StoredSession>()
    private val sessionsById = ConcurrentHashMap<String, StoredSession>()
    private val themePreferences = ConcurrentHashMap<String, ThemePreferenceMode>()
    private val appearancePreferences = ConcurrentHashMap<String, UserPreferencesPayload>()
    private val privacySettingsMap = ConcurrentHashMap<String, PrivacySettingsDto>()
    private val profiles = ConcurrentHashMap<String, ProfileDto>()
    private val mediaObjects = ConcurrentHashMap<String, StoredMediaObject>()
    private val follows = ConcurrentHashMap<Pair<String, String>, Long>()
    private val nicknames = ConcurrentHashMap<Pair<String, String>, String>()
    private val blocks = ConcurrentHashMap<Pair<String, String>, Long>()
    private val subscriptions = ConcurrentHashMap<Pair<String, String>, Long>()
    private val reports = ConcurrentHashMap<String, Triple<String, String, String>>()
    private val botRiskScores = ConcurrentHashMap<String, Int>()
    private val signalBundles = ConcurrentHashMap<String, RemoteSignalBundleDto>()
    private val signalPreKeys = ConcurrentHashMap<String, MutableList<SignalOneTimePreKeyDto>>()
    private val signalBackups = ConcurrentHashMap<String, SignalKeyBackupResponse>()
    private val chatSettingsMap = ConcurrentHashMap<Pair<String, String>, ChatSettingsResponse>()
    private val chatClearedBeforeMap = ConcurrentHashMap<Pair<String, String>, Long>()
    private val chatRequestStatusMap = ConcurrentHashMap<Pair<String, String>, String>()
    private val encryptedMessages = ConcurrentHashMap<String, EncryptedMessageDto>()

    override suspend fun getRateLimits(
        buckets: List<Pair<RateDimension, String>>
    ): Map<Pair<RateDimension, String>, RateLimitRecord> =
        buckets.mapNotNull { key -> rateLimits[key]?.let { key to it } }.toMap()

    override suspend fun upsertRateLimits(records: List<RateLimitRecord>) {
        records.forEach { rateLimits[it.dimension to it.bucketHash] = it }
    }

    override suspend fun createOtpChallenge(challenge: StoredOtpChallenge) {
        challenges[challenge.challengeId] = challenge
    }

    override suspend fun getOtpChallenge(challengeId: String): StoredOtpChallenge? =
        challenges[challengeId]

    override suspend fun getOtpChallengeByLinkTokenHash(linkTokenHash: String): StoredOtpChallenge? =
        challenges.values.firstOrNull { it.linkTokenHash == linkTokenHash }

    override suspend fun incrementOtpFailure(challengeId: String) {
        challenges.computeIfPresent(challengeId) { _, c -> c.copy(failedAttempts = c.failedAttempts + 1) }
    }

    override suspend fun markChallengeConsumed(challengeId: String, nowSec: Long) {
        challenges.computeIfPresent(challengeId) { _, c -> c.copy(consumedAtEpochSec = nowSec) }
    }

    override suspend fun upsertVerifiedUserAndDevice(
        identifierBlindIndex: String,
        googleSubBlindIndex: String?,
        channel: AuthChannel,
        encryptedIdentifier: ByteArray,
        maskedIdentifier: String,
        deviceFpHash: String,
        ipFpHash: String,
        hardwareDigestHash: String,
        encryptedDeviceMeta: ByteArray
    ): StoredUser {
        val existing = usersByBlind[identifierBlindIndex]
        val user = if (existing != null) {
            existing.copy(isVerified = true, maskedIdentifier = maskedIdentifier)
        } else {
            StoredUser(
                userId = UUID.randomUUID().toString(),
                identifierBlindIndex = identifierBlindIndex,
                googleSubBlindIndex = googleSubBlindIndex,
                channel = channel,
                encryptedIdentifier = encryptedIdentifier,
                maskedIdentifier = maskedIdentifier,
                isVerified = true
            )
        }
        usersByBlind[identifierBlindIndex] = user
        usersById[user.userId] = user
        return user
    }

    override suspend fun findUserWithRls(userId: String, deviceFpHash: String): StoredUser? {
        // Simulates RLS enforcement: only returns user when authenticated userId matches
        val u = usersById[userId] ?: return null
        return if (u.userId == userId) u else null
    }

    override suspend fun createSession(session: StoredSession) {
        sessionsByRefresh[session.refreshTokenHash] = session
        sessionsById[session.sessionId] = session
    }

    override suspend fun findSessionByRefreshHash(refreshHash: String): StoredSession? =
        sessionsByRefresh[refreshHash]

    override suspend fun revokeSessionFamily(tokenFamilyId: String) {
        sessionsByRefresh.replaceAll { _, s ->
            if (s.tokenFamilyId == tokenFamilyId) s.copy(revoked = true) else s
        }
        sessionsById.replaceAll { _, s ->
            if (s.tokenFamilyId == tokenFamilyId) s.copy(revoked = true) else s
        }
    }

    override suspend fun revokeSessionById(userId: String, sessionId: String) {
        sessionsById.computeIfPresent(sessionId) { _, s ->
            if (s.userId == userId) s.copy(revoked = true) else s
        }
        sessionsByRefresh.replaceAll { _, s ->
            if (s.sessionId == sessionId && s.userId == userId) s.copy(revoked = true) else s
        }
    }

    override suspend fun recordAuditEvent(
        userId: String?,
        eventType: String,
        deviceFpHash: String,
        ipFpHash: String,
        encryptedContext: ByteArray?
    ) {
        // No-op in ephemeral fallback
    }

    override suspend fun getUserThemePreference(userId: String, deviceFpHash: String): ThemePreferenceMode =
        themePreferences[userId] ?: appearancePreferences[userId]?.themeMode ?: ThemePreferenceMode.SYSTEM

    override suspend fun upsertUserThemePreference(
        userId: String,
        deviceFpHash: String,
        themeMode: ThemePreferenceMode
    ) {
        themePreferences[userId] = themeMode
        val prev = appearancePreferences[userId] ?: UserPreferencesPayload()
        appearancePreferences[userId] = prev.copy(themeMode = themeMode)
    }

    override suspend fun getUserAppearancePreferences(userId: String, deviceFpHash: String): UserPreferencesPayload =
        appearancePreferences[userId] ?: UserPreferencesPayload(
            themeMode = themePreferences[userId] ?: ThemePreferenceMode.SYSTEM
        )

    override suspend fun upsertUserAppearancePreferences(
        userId: String,
        deviceFpHash: String,
        payload: UserPreferencesPayload
    ) {
        themePreferences[userId] = payload.themeMode
        appearancePreferences[userId] = payload
    }

    override suspend fun getPrivacySettingsWithRls(userId: String, deviceFpHash: String): PrivacySettingsDto =
        privacySettingsMap[userId] ?: PrivacySettingsDto(updatedAtEpochSec = Instant.now().epochSecond)

    override suspend fun upsertPrivacySettingsWithRls(
        userId: String,
        deviceFpHash: String,
        settings: PrivacySettingsDto
    ): PrivacySettingsDto {
        val saved = settings.copy(updatedAtEpochSec = Instant.now().epochSecond)
        privacySettingsMap[userId] = saved
        return saved
    }

    override suspend fun ensureDefaultProfile(
        userId: String,
        channel: AuthChannel,
        plainIdentifier: String,
        detectedCountryCode: String
    ): ProfileDto {
        return profiles.computeIfAbsent(userId) {
            val now = Instant.now().epochSecond
            val displayName: String
            var username: String
            val countryCode: String
            val countryTrustedByPhone: Boolean

            if (channel == AuthChannel.PHONE) {
                displayName = TelefamProfileSanitizer.generatePhoneDisplayName()
                username = TelefamProfileSanitizer.generateRandomTeleUsername()
                countryCode = TelefamProfileSanitizer.countryFromPhoneE164(plainIdentifier)
                countryTrustedByPhone = true
            } else {
                displayName = TelefamProfileSanitizer.extractEmailPrefixDisplayName(plainIdentifier)
                username = TelefamProfileSanitizer.extractEmailPrefixUsername(plainIdentifier)
                countryCode = TelefamProfileSanitizer.sanitizeCountryCode(detectedCountryCode)
                countryTrustedByPhone = false
            }

            while (profiles.values.any { it.username == username }) {
                username = TelefamProfileSanitizer.generateRandomTeleUsername()
            }

            ProfileDto(
                userId = userId,
                displayName = displayName,
                username = username,
                bio = "",
                countryCode = countryCode,
                countryTrustedByPhone = countryTrustedByPhone,
                gender = GenderOption.UNSPECIFIED,
                avatarMediaId = null,
                backgroundMediaIds = emptyList(),
                followersCount = 0L,
                followingCount = 0L,
                updatedAtEpochSec = now
            )
        }
    }

    override suspend fun getProfileWithRls(userId: String, deviceFpHash: String): ProfileDto? =
        profiles[userId]

    override suspend fun updateProfileWithRls(
        userId: String,
        deviceFpHash: String,
        displayName: String,
        username: String,
        bio: String,
        countryCode: String,
        gender: GenderOption
    ): ProfileUpdateOutcome {
        val current = profiles[userId] ?: return ProfileUpdateOutcome.NotFound
        val cleanUsername = username.lowercase()
        val collision = profiles.values.any { it.userId != userId && it.username.equals(cleanUsername, ignoreCase = true) }
        if (collision) return ProfileUpdateOutcome.UsernameTaken

        val updated = current.copy(
            displayName = displayName,
            username = cleanUsername,
            bio = bio,
            countryCode = if (current.countryTrustedByPhone) current.countryCode else countryCode,
            gender = gender,
            updatedAtEpochSec = Instant.now().epochSecond
        )
        profiles[userId] = updated
        return ProfileUpdateOutcome.Success(updated)
    }

    override suspend fun attachAvatarWithRls(
        userId: String,
        deviceFpHash: String,
        media: StoredMediaObject
    ): ProfileDto? {
        val current = profiles[userId] ?: return null
        mediaObjects[media.mediaId] = media
        val updated = current.copy(
            avatarMediaId = media.mediaId,
            updatedAtEpochSec = Instant.now().epochSecond
        )
        profiles[userId] = updated
        return updated
    }

    override suspend fun addBackgroundWithRls(
        userId: String,
        deviceFpHash: String,
        media: StoredMediaObject
    ): Pair<ProfileDto?, String?> {
        val current = profiles[userId] ?: return null to null
        mediaObjects[media.mediaId] = media
        val existingList = current.backgroundMediaIds.toMutableList()
        var evicted: String? = null
        if (existingList.size >= 5) {
            evicted = existingList.removeAt(0)
            mediaObjects.remove(evicted)
        }
        existingList.add(media.mediaId)
        val updated = current.copy(
            backgroundMediaIds = existingList,
            updatedAtEpochSec = Instant.now().epochSecond
        )
        profiles[userId] = updated
        return updated to evicted
    }

    override suspend fun removeBackgroundWithRls(
        userId: String,
        deviceFpHash: String,
        mediaId: String
    ): ProfileDto? {
        val current = profiles[userId] ?: return null
        val filtered = current.backgroundMediaIds.filterNot { it == mediaId }
        mediaObjects.remove(mediaId)
        val updated = current.copy(
            backgroundMediaIds = filtered,
            updatedAtEpochSec = Instant.now().epochSecond
        )
        profiles[userId] = updated
        return updated
    }

    override suspend fun getMediaObjectWithRls(
        userId: String,
        deviceFpHash: String,
        mediaId: String
    ): StoredMediaObject? {
        val item = mediaObjects[mediaId] ?: return null
        if (item.userId == userId) return item
        if ((item.kind == MediaKind.AVATAR || item.kind == MediaKind.BACKGROUND) && !isBlockedEitherWay(userId, item.userId)) {
            return item
        }
        return null
    }

    private fun isBlockedEitherWay(a: String, b: String): Boolean =
        blocks.containsKey(a to b) || blocks.containsKey(b to a)

    private fun relationshipFor(isFollowing: Boolean, followsYou: Boolean): RelationshipState = when {
        isFollowing && followsYou -> RelationshipState.FRIENDS
        isFollowing -> RelationshipState.FOLLOWING
        followsYou -> RelationshipState.FOLLOW_BACK
        else -> RelationshipState.FOLLOW
    }

    private fun refreshCountsFor(targetId: String) {
        val fCount = follows.keys.count { it.second == targetId }.toLong()
        val gCount = follows.keys.count { it.first == targetId }.toLong()
        profiles.computeIfPresent(targetId) { _, p ->
            p.copy(followersCount = fCount, followingCount = gCount)
        }
    }

    private fun toSummary(viewerId: String, profile: ProfileDto): ContactSummaryDto {
        val isFollowing = follows.containsKey(viewerId to profile.userId)
        val followsYou = follows.containsKey(profile.userId to viewerId)
        val subsCount = subscriptions.keys.count { it.second == profile.userId }.toLong()
        return ContactSummaryDto(
            userId = profile.userId,
            displayName = profile.displayName,
            nickname = nicknames[viewerId to profile.userId] ?: "",
            username = profile.username,
            countryCode = profile.countryCode,
            avatarMediaId = profile.avatarMediaId,
            relationship = relationshipFor(isFollowing, followsYou),
            isFollowing = isFollowing,
            followsYou = followsYou,
            followersCount = follows.keys.count { it.second == profile.userId }.toLong(),
            followingCount = follows.keys.count { it.first == profile.userId }.toLong(),
            subscribersCount = subsCount
        )
    }

    override suspend fun listContactsWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        tab: ContactsTab,
        query: String,
        offset: Int,
        limit: Int
    ): Pair<List<ContactSummaryDto>, Boolean> {
        val q = query.trim().lowercase()
        val safeOffset = offset.coerceAtLeast(0)
        val safeLimit = limit.coerceIn(1, 50)
        val all = profiles.values
            .asSequence()
            .filter { it.userId != viewerUserId && !isBlockedEitherWay(viewerUserId, it.userId) }
            .map { toSummary(viewerUserId, it) }
            .filter { c ->
                when (tab) {
                    ContactsTab.ALL -> true
                    ContactsTab.SUGGESTIONS -> !c.isFollowing
                    ContactsTab.FOLLOWERS -> c.followsYou
                    ContactsTab.FOLLOWING -> c.isFollowing
                }
            }
            .filter { c ->
                if (q.isBlank()) true
                else {
                    c.displayName.lowercase().contains(q) ||
                        c.nickname.lowercase().contains(q) ||
                        c.username.lowercase().contains(q) ||
                        c.countryCode.lowercase().contains(q)
                }
            }
            .sortedBy { it.displayName.lowercase() }
            .toList()
        val slice = all.drop(safeOffset).take(safeLimit)
        val hasMore = safeOffset + slice.size < all.size
        return slice to hasMore
    }

    override suspend fun getPublicProfileWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String
    ): PublicUserProfileDto? {
        if (isBlockedEitherWay(viewerUserId, targetUserId)) return null
        val p = profiles[targetUserId] ?: return null
        val isFollowing = follows.containsKey(viewerUserId to targetUserId)
        val followsYou = follows.containsKey(targetUserId to viewerUserId)
        return PublicUserProfileDto(
            userId = p.userId,
            displayName = p.displayName,
            nickname = nicknames[viewerUserId to targetUserId] ?: "",
            username = p.username,
            bio = p.bio,
            countryCode = p.countryCode,
            gender = p.gender,
            avatarMediaId = p.avatarMediaId,
            backgroundMediaIds = p.backgroundMediaIds,
            followersCount = follows.keys.count { it.second == targetUserId }.toLong(),
            followingCount = follows.keys.count { it.first == targetUserId }.toLong(),
            subscribersCount = subscriptions.keys.count { it.second == targetUserId }.toLong(),
            relationship = relationshipFor(isFollowing, followsYou),
            isFollowing = isFollowing,
            followsYou = followsYou,
            isBlocked = false
        )
    }

    override suspend fun followUserWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String
    ): FollowActionResponse? {
        if (viewerUserId == targetUserId || isBlockedEitherWay(viewerUserId, targetUserId)) return null
        if (!profiles.containsKey(targetUserId)) return null
        follows[viewerUserId to targetUserId] = Instant.now().epochSecond
        refreshCountsFor(viewerUserId)
        refreshCountsFor(targetUserId)
        val followsYou = follows.containsKey(targetUserId to viewerUserId)
        return FollowActionResponse(
            ok = true,
            targetUserId = targetUserId,
            relationship = relationshipFor(true, followsYou),
            isFollowing = true,
            followsYou = followsYou,
            followersCount = follows.keys.count { it.second == targetUserId }.toLong(),
            followingCount = follows.keys.count { it.first == targetUserId }.toLong()
        )
    }

    override suspend fun unfollowUserWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String
    ): FollowActionResponse? {
        if (viewerUserId == targetUserId) return null
        if (!profiles.containsKey(targetUserId)) return null
        follows.remove(viewerUserId to targetUserId)
        refreshCountsFor(viewerUserId)
        refreshCountsFor(targetUserId)
        val followsYou = follows.containsKey(targetUserId to viewerUserId)
        return FollowActionResponse(
            ok = true,
            targetUserId = targetUserId,
            relationship = relationshipFor(false, followsYou),
            isFollowing = false,
            followsYou = followsYou,
            followersCount = follows.keys.count { it.second == targetUserId }.toLong(),
            followingCount = follows.keys.count { it.first == targetUserId }.toLong()
        )
    }

    override suspend fun listFollowersWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String,
        offset: Int,
        limit: Int
    ): Pair<List<ContactSummaryDto>, Boolean> {
        if (isBlockedEitherWay(viewerUserId, targetUserId)) return emptyList<ContactSummaryDto>() to false
        val safeOffset = offset.coerceAtLeast(0)
        val safeLimit = limit.coerceIn(1, 50)
        val all = follows.keys
            .filter { it.second == targetUserId }
            .mapNotNull { (followerId, _) ->
                if (isBlockedEitherWay(viewerUserId, followerId)) null
                else profiles[followerId]?.let { toSummary(viewerUserId, it) }
            }
            .sortedBy { it.displayName.lowercase() }
        val slice = all.drop(safeOffset).take(safeLimit)
        return slice to (safeOffset + slice.size < all.size)
    }

    override suspend fun listFollowingWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String,
        offset: Int,
        limit: Int
    ): Pair<List<ContactSummaryDto>, Boolean> {
        if (isBlockedEitherWay(viewerUserId, targetUserId)) return emptyList<ContactSummaryDto>() to false
        val safeOffset = offset.coerceAtLeast(0)
        val safeLimit = limit.coerceIn(1, 50)
        val all = follows.keys
            .filter { it.first == targetUserId }
            .mapNotNull { (_, followedId) ->
                if (isBlockedEitherWay(viewerUserId, followedId)) null
                else profiles[followedId]?.let { toSummary(viewerUserId, it) }
            }
            .sortedBy { it.displayName.lowercase() }
        val slice = all.drop(safeOffset).take(safeLimit)
        return slice to (safeOffset + slice.size < all.size)
    }

    override suspend fun listSubscribersWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String,
        offset: Int,
        limit: Int
    ): Pair<List<ContactSummaryDto>, Boolean> {
        if (isBlockedEitherWay(viewerUserId, targetUserId)) return emptyList<ContactSummaryDto>() to false
        val safeOffset = offset.coerceAtLeast(0)
        val safeLimit = limit.coerceIn(1, 50)
        val all = subscriptions.keys
            .filter { it.second == targetUserId }
            .mapNotNull { (subId, _) ->
                if (isBlockedEitherWay(viewerUserId, subId)) null
                else profiles[subId]?.let { toSummary(viewerUserId, it) }
            }
            .sortedBy { it.displayName.lowercase() }
        val slice = all.drop(safeOffset).take(safeLimit)
        return slice to (safeOffset + slice.size < all.size)
    }

    override suspend fun setNicknameWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String,
        nickname: String
    ): PublicUserProfileDto? {
        if (viewerUserId == targetUserId || !profiles.containsKey(targetUserId)) return null
        if (nickname.isBlank()) {
            nicknames.remove(viewerUserId to targetUserId)
        } else {
            nicknames[viewerUserId to targetUserId] = nickname
        }
        return getPublicProfileWithRls(viewerUserId, deviceFpHash, targetUserId)
    }

    override suspend fun blockUserWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String
    ): Boolean {
        if (viewerUserId == targetUserId || !profiles.containsKey(targetUserId)) return false
        blocks[viewerUserId to targetUserId] = Instant.now().epochSecond
        follows.remove(viewerUserId to targetUserId)
        follows.remove(targetUserId to viewerUserId)
        refreshCountsFor(viewerUserId)
        refreshCountsFor(targetUserId)
        return true
    }

    override suspend fun unblockUserWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String
    ): Boolean {
        blocks.remove(viewerUserId to targetUserId)
        return true
    }

    override suspend fun submitReportWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String,
        reason: String,
        details: String
    ): String? {
        if (viewerUserId == targetUserId || !profiles.containsKey(targetUserId)) return null
        val reportId = UUID.randomUUID().toString()
        reports[reportId] = Triple(viewerUserId, targetUserId, "$reason|$details")
        return reportId
    }

    override suspend fun upsertBotRiskScore(
        userId: String,
        riskScore: Int,
        actionCount1m: Int,
        unfollowChurn1m: Int,
        blockedUntilEpochSec: Long?
    ) {
        botRiskScores[userId] = riskScore
    }

    override suspend fun upsertSignalBundleWithRls(
        userId: String,
        deviceFpHash: String,
        bundle: UploadSignalBundleRequest
    ): Int {
        signalBundles[userId] = RemoteSignalBundleDto(
            userId = userId,
            registrationId = bundle.registrationId,
            deviceId = bundle.deviceId,
            identityKeyB64 = bundle.identityKeyB64,
            signedPreKeyId = bundle.signedPreKeyId,
            signedPreKeyB64 = bundle.signedPreKeyB64,
            signedPreKeySignatureB64 = bundle.signedPreKeySignatureB64,
            kyberPreKeyId = bundle.kyberPreKeyId,
            kyberPreKeyB64 = bundle.kyberPreKeyB64,
            kyberPreKeySignatureB64 = bundle.kyberPreKeySignatureB64,
            oneTimePreKey = null
        )
        val queue = signalPreKeys.computeIfAbsent(userId) { mutableListOf() }
        synchronized(queue) {
            val existingIds = queue.map { it.keyId }.toHashSet()
            for (pk in bundle.oneTimePreKeys) {
                if (pk.keyId !in existingIds) {
                    queue.add(pk)
                }
            }
            return queue.size
        }
    }

    override suspend fun fetchSignalBundleForPeerWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String
    ): Pair<RemoteSignalBundleDto?, Int> {
        if (blocks.containsKey(targetUserId to viewerUserId) || blocks.containsKey(viewerUserId to targetUserId)) {
            return null to 0
        }
        val base = signalBundles[targetUserId] ?: return null to 0
        val queue = signalPreKeys[targetUserId]
        var popped: SignalOneTimePreKeyDto? = null
        var remaining = 0
        if (queue != null) {
            synchronized(queue) {
                if (queue.isNotEmpty()) {
                    popped = queue.removeAt(0)
                }
                remaining = queue.size
            }
        }
        return base.copy(oneTimePreKey = popped) to remaining
    }

    override suspend fun upsertSignalBackupWithRls(
        userId: String,
        deviceFpHash: String,
        sealedBackupB64: String,
        backupVersion: Int
    ): SignalKeyBackupResponse {
        val now = Instant.now().epochSecond
        val saved = SignalKeyBackupResponse(
            ok = true,
            exists = true,
            sealedBackupB64 = sealedBackupB64,
            backupVersion = backupVersion,
            updatedAtEpochSec = now
        )
        signalBackups[userId] = saved
        return saved
    }

    override suspend fun getSignalBackupWithRls(
        userId: String,
        deviceFpHash: String
    ): SignalKeyBackupResponse {
        return signalBackups[userId] ?: SignalKeyBackupResponse(ok = true, exists = false)
    }

    private fun resolveEffectiveRequestStatus(
        viewerUserId: String,
        peerUserId: String,
        viewerSentAnyMessage: Boolean
    ): String {
        val explicit = chatRequestStatusMap[viewerUserId to peerUserId] ?: "NONE"
        if (explicit == "DECLINED") return "DECLINED"
        if (explicit == "ACCEPTED" || viewerSentAnyMessage || follows.containsKey(viewerUserId to peerUserId)) {
            return "ACCEPTED"
        }
        return "PENDING"
    }

    override suspend fun getChatSettingsWithRls(
        ownerUserId: String,
        deviceFpHash: String,
        peerUserId: String
    ): ChatSettingsResponse {
        val base = chatSettingsMap[ownerUserId to peerUserId]
            ?: ChatSettingsResponse(ok = true, peerUserId = peerUserId)
        val peerPrivacy = privacySettingsMap[peerUserId] ?: PrivacySettingsDto()
        val clearedBefore = chatClearedBeforeMap[ownerUserId to peerUserId] ?: 0L
        val viewerSentAny = encryptedMessages.values.any {
            it.senderUserId == ownerUserId && it.recipientUserId == peerUserId && it.createdAtEpochSec > clearedBefore
        }
        val reqStatus = resolveEffectiveRequestStatus(ownerUserId, peerUserId, viewerSentAny)
        return base.copy(
            peerAllowsScreenshot = peerPrivacy.whoCanScreenshot != PrivacyAudience.NOBODY,
            peerAllowsCopy = peerPrivacy.copyMessages != PrivacyAudience.NOBODY,
            peerAllowsForward = peerPrivacy.forwardMessage != PrivacyAudience.NOBODY,
            requestStatus = reqStatus
        )
    }

    override suspend fun upsertChatSettingsWithRls(
        ownerUserId: String,
        deviceFpHash: String,
        peerUserId: String,
        mutedUntilEpochSec: Long,
        disappearingSeconds: Long
    ): ChatSettingsResponse? {
        if (ownerUserId == peerUserId || !profiles.containsKey(peerUserId)) return null
        val peerPrivacy = privacySettingsMap[peerUserId] ?: PrivacySettingsDto()
        val existing = chatSettingsMap[ownerUserId to peerUserId]
        val clearedBefore = chatClearedBeforeMap[ownerUserId to peerUserId] ?: 0L
        val viewerSentAny = encryptedMessages.values.any {
            it.senderUserId == ownerUserId && it.recipientUserId == peerUserId && it.createdAtEpochSec > clearedBefore
        }
        val saved = ChatSettingsResponse(
            ok = true,
            peerUserId = peerUserId,
            mutedUntilEpochSec = mutedUntilEpochSec.coerceAtLeast(0L),
            disappearingSeconds = sanitizeDisappearingSecondsServer(disappearingSeconds),
            peerAllowsScreenshot = peerPrivacy.whoCanScreenshot != PrivacyAudience.NOBODY,
            peerAllowsCopy = peerPrivacy.copyMessages != PrivacyAudience.NOBODY,
            peerAllowsForward = peerPrivacy.forwardMessage != PrivacyAudience.NOBODY,
            isArchived = existing?.isArchived ?: false,
            isLocked = existing?.isLocked ?: false,
            requestStatus = resolveEffectiveRequestStatus(ownerUserId, peerUserId, viewerSentAny)
        )
        chatSettingsMap[ownerUserId to peerUserId] = saved
        return saved
    }

    override suspend fun sendEncryptedMessageWithRls(
        senderUserId: String,
        deviceFpHash: String,
        recipientUserId: String,
        req: SendEncryptedMessageRequest
    ): EncryptedMessageDto? {
        if (senderUserId == recipientUserId || !profiles.containsKey(recipientUserId)) return null
        if (blocks.containsKey(recipientUserId to senderUserId) || blocks.containsKey(senderUserId to recipientUserId)) {
            return null
        }
        val recipientPrivacy = privacySettingsMap[recipientUserId] ?: PrivacySettingsDto()
        if (!recipientPrivacy.messageRequest) {
            val follows = follows.containsKey(recipientUserId to senderUserId)
            if (!follows) return null
        }
        val now = Instant.now().epochSecond
        val disSec = sanitizeDisappearingSecondsServer(req.disappearingSeconds)
        val exp = if (disSec > 0L) now + disSec else null
        val msgId = UUID.randomUUID().toString()
        val stored = EncryptedMessageDto(
            messageId = msgId,
            clientMsgId = req.clientMsgId.ifBlank { msgId },
            senderUserId = senderUserId,
            recipientUserId = recipientUserId,
            ciphertextB64 = req.ciphertextB64,
            ciphertextType = req.ciphertextType,
            senderDeviceId = req.senderDeviceId,
            replyToMessageId = req.replyToMessageId,
            disappearingSeconds = disSec,
            expiresAtEpochSec = exp,
            deliveryState = "SENT",
            createdAtEpochSec = now
        )
        encryptedMessages[msgId] = stored
        return stored
    }

    override suspend fun listMessagesWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        peerUserId: String,
        beforeEpochSec: Long?,
        limit: Int
    ): Pair<List<EncryptedMessageDto>, Boolean> {
        val now = Instant.now().epochSecond
        val clearedBefore = chatClearedBeforeMap[viewerUserId to peerUserId] ?: 0L
        val safeLimit = limit.coerceIn(1, 100)
        val matching = encryptedMessages.values
            .filter { msg ->
                ((msg.senderUserId == viewerUserId && msg.recipientUserId == peerUserId) ||
                    (msg.senderUserId == peerUserId && msg.recipientUserId == viewerUserId)) &&
                    msg.createdAtEpochSec > clearedBefore &&
                    (msg.expiresAtEpochSec == null || msg.expiresAtEpochSec > now) &&
                    (beforeEpochSec == null || msg.createdAtEpochSec < beforeEpochSec)
            }
            .sortedByDescending { it.createdAtEpochSec }
        val hasMore = matching.size > safeLimit
        val page = matching.take(safeLimit).reversed()
        return page to hasMore
    }

    override suspend fun updateReceiptsWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        peerUserId: String,
        messageIds: List<String>,
        targetState: String
    ): Pair<List<String>, Int> {
        val cleanState = if (targetState == "READ") "READ" else "DELIVERED"
        val updatedIds = mutableListOf<String>()
        for (id in messageIds) {
            encryptedMessages.computeIfPresent(id) { _, existing ->
                if (existing.recipientUserId == viewerUserId && existing.senderUserId == peerUserId) {
                    val allowed = (cleanState == "DELIVERED" && existing.deliveryState == "SENT") ||
                        (cleanState == "READ" && existing.deliveryState != "READ")
                    if (allowed) {
                        updatedIds.add(id)
                        existing.copy(deliveryState = cleanState)
                    } else existing
                } else existing
            }
        }
        return updatedIds to updatedIds.size
    }

    override suspend fun listConversationsWithRls(
        viewerUserId: String,
        deviceFpHash: String
    ): List<ChatConversationSummaryDto> {
        val now = Instant.now().epochSecond
        val byPeer = mutableMapOf<String, MutableList<EncryptedMessageDto>>()
        for (m in encryptedMessages.values) {
            if (m.expiresAtEpochSec != null && m.expiresAtEpochSec <= now) continue
            val peer = when {
                m.senderUserId == viewerUserId -> m.recipientUserId
                m.recipientUserId == viewerUserId -> m.senderUserId
                else -> null
            } ?: continue
            val clearedBefore = chatClearedBeforeMap[viewerUserId to peer] ?: 0L
            if (m.createdAtEpochSec <= clearedBefore) continue
            if (blocks.containsKey(viewerUserId to peer) || blocks.containsKey(peer to viewerUserId)) continue
            byPeer.computeIfAbsent(peer) { mutableListOf() }.add(m)
        }
        return byPeer.entries.mapNotNull { (peerId, msgs) ->
            val profile = profiles[peerId] ?: return@mapNotNull null
            val viewerSentAny = msgs.any { it.senderUserId == viewerUserId }
            val reqStatus = resolveEffectiveRequestStatus(viewerUserId, peerId, viewerSentAny)
            if (reqStatus == "DECLINED") return@mapNotNull null
            val sorted = msgs.sortedByDescending { it.createdAtEpochSec }
            val unread = msgs.count { it.recipientUserId == viewerUserId && it.deliveryState != "READ" }
            val settings = chatSettingsMap[viewerUserId to peerId]
            val peerPrivacy = privacySettingsMap[peerId] ?: PrivacySettingsDto()
            val lastSeenLabel = if (peerPrivacy.lastSeen == PrivacyAudience.NOBODY) {
                "last seen recently"
            } else {
                "last seen recently"
            }
            ChatConversationSummaryDto(
                peerUserId = peerId,
                displayName = profile.displayName,
                nickname = nicknames[viewerUserId to peerId].orEmpty(),
                username = profile.username,
                avatarMediaId = profile.avatarMediaId,
                unreadCount = unread,
                mutedUntilEpochSec = settings?.mutedUntilEpochSec ?: 0L,
                disappearingSeconds = settings?.disappearingSeconds ?: 0L,
                lastSeenLabel = lastSeenLabel,
                peerAllowsScreenshot = peerPrivacy.whoCanScreenshot != PrivacyAudience.NOBODY,
                peerAllowsCopy = peerPrivacy.copyMessages != PrivacyAudience.NOBODY,
                peerAllowsForward = peerPrivacy.forwardMessage != PrivacyAudience.NOBODY,
                isArchived = settings?.isArchived ?: false,
                isLocked = settings?.isLocked ?: false,
                requestStatus = reqStatus,
                lastMessage = sorted.firstOrNull()
            )
        }.sortedByDescending { it.lastMessage?.createdAtEpochSec ?: 0L }
    }

    override suspend fun deleteMessageForEveryoneWithRls(
        senderUserId: String,
        deviceFpHash: String,
        peerUserId: String,
        messageId: String
    ): Boolean {
        val existing = encryptedMessages[messageId] ?: return false
        if (existing.senderUserId != senderUserId || existing.recipientUserId != peerUserId) return false
        return encryptedMessages.remove(messageId, existing)
    }

    override suspend fun updateChatFolderStateWithRls(
        ownerUserId: String,
        deviceFpHash: String,
        peerUserId: String,
        isArchived: Boolean?,
        isLocked: Boolean?,
        requestStatus: String?
    ): ChatSettingsResponse? {
        if (ownerUserId == peerUserId || !profiles.containsKey(peerUserId)) return null
        val existing = chatSettingsMap[ownerUserId to peerUserId]
            ?: ChatSettingsResponse(ok = true, peerUserId = peerUserId)
        val cleanReq = when (requestStatus?.uppercase()) {
            "ACCEPTED" -> "ACCEPTED"
            "DECLINED" -> "DECLINED"
            "NONE" -> "NONE"
            else -> null
        }
        if (cleanReq != null) {
            chatRequestStatusMap[ownerUserId to peerUserId] = cleanReq
            if (cleanReq == "DECLINED") {
                chatClearedBeforeMap[ownerUserId to peerUserId] = Instant.now().epochSecond
            }
        }
        val nextLocked = isLocked ?: existing.isLocked
        val nextArchived = if (nextLocked) false else (isArchived ?: existing.isArchived)
        val peerPrivacy = privacySettingsMap[peerUserId] ?: PrivacySettingsDto()
        val viewerSentAny = encryptedMessages.values.any {
            it.senderUserId == ownerUserId && it.recipientUserId == peerUserId
        }
        val updated = existing.copy(
            isArchived = nextArchived,
            isLocked = nextLocked,
            peerAllowsScreenshot = peerPrivacy.whoCanScreenshot != PrivacyAudience.NOBODY,
            peerAllowsCopy = peerPrivacy.copyMessages != PrivacyAudience.NOBODY,
            peerAllowsForward = peerPrivacy.forwardMessage != PrivacyAudience.NOBODY,
            requestStatus = resolveEffectiveRequestStatus(ownerUserId, peerUserId, viewerSentAny)
        )
        chatSettingsMap[ownerUserId to peerUserId] = updated
        return updated
    }

    override suspend fun resetLockedChatsWithRls(
        ownerUserId: String,
        deviceFpHash: String
    ): Int {
        val now = Instant.now().epochSecond
        val lockedPeers = chatSettingsMap.entries
            .filter { (k, v) -> k.first == ownerUserId && v.isLocked }
            .map { it.key.second }
        for (peerId in lockedPeers) {
            val key = ownerUserId to peerId
            chatClearedBeforeMap[key] = now
            chatSettingsMap[key]?.let { prev ->
                chatSettingsMap[key] = prev.copy(isLocked = false, isArchived = false)
            }
            encryptedMessages.entries.removeIf { (_, m) ->
                m.senderUserId == ownerUserId && m.recipientUserId == peerId
            }
        }
        return lockedPeers.size
    }
}

class PostgresRlsRepository(
    jdbcUrl: String,
    username: String,
    password: String
) : TelefamRlsRepository {

    private val sourceJdbcUrl = jdbcUrl
    private val sourceUsername = username
    private val sourcePassword = password

    private data class DatabaseConnection(val jdbcUrl: String, val username: String, val password: String)

    private fun parseDatabaseConnection(): DatabaseConnection {
        if (sourceJdbcUrl.startsWith("jdbc:postgresql://")) {
            return DatabaseConnection(sourceJdbcUrl, sourceUsername, sourcePassword)
        }
        require(sourceJdbcUrl.startsWith("postgres://") || sourceJdbcUrl.startsWith("postgresql://")) {
            "DATABASE_URL must be a PostgreSQL URL"
        }
        val uri = URI(sourceJdbcUrl)
        val userInfo = uri.rawUserInfo.orEmpty().split(':', limit = 2)
        fun decode(value: String): String = URLDecoder.decode(value, StandardCharsets.UTF_8)
        val urlUser = userInfo.getOrNull(0)?.takeIf { it.isNotEmpty() }?.let(::decode).orEmpty()
        val urlPassword = userInfo.getOrNull(1)?.let(::decode).orEmpty()
        val authority = uri.rawAuthority.substringAfterLast('@')
        val query = uri.rawQuery?.let { "?$it" }.orEmpty()
        val jdbc = "jdbc:postgresql://$authority${uri.rawPath.orEmpty()}$query"
        return DatabaseConnection(jdbc, sourceUsername.ifBlank { urlUser }, sourcePassword.ifBlank { urlPassword })
    }

    private val dataSource: HikariDataSource = HikariDataSource(
        HikariConfig().apply {
            val connection = parseDatabaseConnection()
            this.jdbcUrl = connection.jdbcUrl
            this.username = connection.username
            this.password = connection.password
            maximumPoolSize = 10
            isAutoCommit = false
        }
    )

    private inline fun <T> withServiceRole(block: (Connection) -> T): T {
        return dataSource.connection.use { conn ->
            try {
                conn.prepareStatement("SET LOCAL ROLE telefam_auth_service").use { it.execute() }
                val res = block(conn)
                conn.commit()
                res
            } catch (t: Throwable) {
                conn.rollback()
                throw t
            }
        }
    }

    private inline fun <T> withUserRls(userId: String, deviceFpHash: String, block: (Connection) -> T): T {
        return dataSource.connection.use { conn ->
            try {
                conn.prepareStatement("SET LOCAL ROLE telefam_app_user").use { it.execute() }
                conn.prepareStatement("SELECT set_config('app.current_user_id', ?, true)").use {
                    it.setString(1, userId)
                    it.execute()
                }
                conn.prepareStatement("SELECT set_config('app.current_device_fp', ?, true)").use {
                    it.setString(1, deviceFpHash)
                    it.execute()
                }
                val res = block(conn)
                conn.commit()
                res
            } catch (t: Throwable) {
                conn.rollback()
                throw t
            }
        }
    }

    override suspend fun getRateLimits(
        buckets: List<Pair<RateDimension, String>>
    ): Map<Pair<RateDimension, String>, RateLimitRecord> = withServiceRole { conn ->
        val out = mutableMapOf<Pair<RateDimension, String>, RateLimitRecord>()
        val sql = "SELECT attempt_count, last_attempt_at, cooldown_until FROM telefam_rate_limits WHERE dimension = ? AND bucket_hash = ?"
        conn.prepareStatement(sql).use { ps ->
            for ((dim, hash) in buckets) {
                ps.setString(1, dim.name)
                ps.setString(2, hash)
                ps.executeQuery().use { rs ->
                    if (rs.next()) {
                        out[dim to hash] = RateLimitRecord(
                            dimension = dim,
                            bucketHash = hash,
                            attemptCount = rs.getInt("attempt_count"),
                            lastAttemptEpochSec = rs.getTimestamp("last_attempt_at").toInstant().epochSecond,
                            cooldownUntilEpochSec = rs.getTimestamp("cooldown_until").toInstant().epochSecond
                        )
                    }
                }
            }
        }
        out
    }

    override suspend fun upsertRateLimits(records: List<RateLimitRecord>) = withServiceRole { conn ->
        val sql = """
            INSERT INTO telefam_rate_limits (dimension, bucket_hash, attempt_count, last_attempt_at, cooldown_until)
            VALUES (?, ?, ?, ?, ?)
            ON CONFLICT (dimension, bucket_hash) DO UPDATE SET
                attempt_count = EXCLUDED.attempt_count,
                last_attempt_at = EXCLUDED.last_attempt_at,
                cooldown_until = GREATEST(telefam_rate_limits.cooldown_until, EXCLUDED.cooldown_until)
        """.trimIndent()
        conn.prepareStatement(sql).use { ps ->
            for (r in records) {
                ps.setString(1, r.dimension.name)
                ps.setString(2, r.bucketHash)
                ps.setInt(3, r.attemptCount)
                ps.setTimestamp(4, Timestamp.from(Instant.ofEpochSecond(r.lastAttemptEpochSec)))
                ps.setTimestamp(5, Timestamp.from(Instant.ofEpochSecond(r.cooldownUntilEpochSec)))
                ps.addBatch()
            }
            ps.executeBatch()
        }
        Unit
    }

    override suspend fun createOtpChallenge(challenge: StoredOtpChallenge) = withServiceRole { conn ->
        val sql = """
            INSERT INTO telefam_otp_challenges
            (challenge_id, channel, account_blind_index, device_fp_hash, ip_fp_hash, otp_hmac_hash, link_token_hash, encrypted_target, failed_attempts, expires_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """.trimIndent()
        conn.prepareStatement(sql).use { ps ->
            ps.setString(1, challenge.challengeId)
            ps.setString(2, challenge.channel.name)
            ps.setString(3, challenge.accountBlindIndex)
            ps.setString(4, challenge.deviceFpHash)
            ps.setString(5, challenge.ipFpHash)
            ps.setString(6, challenge.otpHmacHash)
            ps.setString(7, challenge.linkTokenHash)
            ps.setBytes(8, challenge.encryptedTarget)
            ps.setInt(9, challenge.failedAttempts)
            ps.setTimestamp(10, Timestamp.from(Instant.ofEpochSecond(challenge.expiresAtEpochSec)))
            ps.executeUpdate()
        }
        Unit
    }

    override suspend fun getOtpChallenge(challengeId: String): StoredOtpChallenge? = withServiceRole { conn ->
        val sql = "SELECT * FROM telefam_otp_challenges WHERE challenge_id = ?"
        conn.prepareStatement(sql).use { ps ->
            ps.setString(1, challengeId)
            ps.executeQuery().use { rs ->
                if (!rs.next()) return@withServiceRole null
                StoredOtpChallenge(
                    challengeId = rs.getString("challenge_id"),
                    channel = AuthChannel.valueOf(rs.getString("channel")),
                    accountBlindIndex = rs.getString("account_blind_index"),
                    deviceFpHash = rs.getString("device_fp_hash"),
                    ipFpHash = rs.getString("ip_fp_hash"),
                    otpHmacHash = rs.getString("otp_hmac_hash"),
                    linkTokenHash = rs.getString("link_token_hash"),
                    encryptedTarget = rs.getBytes("encrypted_target"),
                    failedAttempts = rs.getInt("failed_attempts"),
                    expiresAtEpochSec = rs.getTimestamp("expires_at").toInstant().epochSecond,
                    consumedAtEpochSec = rs.getTimestamp("consumed_at")?.toInstant()?.epochSecond
                )
            }
        }
    }

    override suspend fun getOtpChallengeByLinkTokenHash(linkTokenHash: String): StoredOtpChallenge? = withServiceRole { conn ->
        val sql = "SELECT * FROM telefam_otp_challenges WHERE link_token_hash = ?"
        conn.prepareStatement(sql).use { ps ->
            ps.setString(1, linkTokenHash)
            ps.executeQuery().use { rs ->
                if (!rs.next()) return@withServiceRole null
                StoredOtpChallenge(
                    challengeId = rs.getString("challenge_id"),
                    channel = AuthChannel.valueOf(rs.getString("channel")),
                    accountBlindIndex = rs.getString("account_blind_index"),
                    deviceFpHash = rs.getString("device_fp_hash"),
                    ipFpHash = rs.getString("ip_fp_hash"),
                    otpHmacHash = rs.getString("otp_hmac_hash"),
                    linkTokenHash = rs.getString("link_token_hash"),
                    encryptedTarget = rs.getBytes("encrypted_target"),
                    failedAttempts = rs.getInt("failed_attempts"),
                    expiresAtEpochSec = rs.getTimestamp("expires_at").toInstant().epochSecond,
                    consumedAtEpochSec = rs.getTimestamp("consumed_at")?.toInstant()?.epochSecond
                )
            }
        }
    }

    override suspend fun incrementOtpFailure(challengeId: String) = withServiceRole { conn ->
        conn.prepareStatement("UPDATE telefam_otp_challenges SET failed_attempts = failed_attempts + 1 WHERE challenge_id = ?").use { ps ->
            ps.setString(1, challengeId)
            ps.executeUpdate()
        }
        Unit
    }

    override suspend fun markChallengeConsumed(challengeId: String, nowSec: Long) = withServiceRole { conn ->
        conn.prepareStatement("UPDATE telefam_otp_challenges SET consumed_at = ? WHERE challenge_id = ?").use { ps ->
            ps.setTimestamp(1, Timestamp.from(Instant.ofEpochSecond(nowSec)))
            ps.setString(2, challengeId)
            ps.executeUpdate()
        }
        Unit
    }

    override suspend fun upsertVerifiedUserAndDevice(
        identifierBlindIndex: String,
        googleSubBlindIndex: String?,
        channel: AuthChannel,
        encryptedIdentifier: ByteArray,
        maskedIdentifier: String,
        deviceFpHash: String,
        ipFpHash: String,
        hardwareDigestHash: String,
        encryptedDeviceMeta: ByteArray
    ): StoredUser = withServiceRole { conn ->
        val upsertUserSql = """
            INSERT INTO telefam_users (identifier_blind_index, google_sub_blind_index, channel, encrypted_identifier, masked_identifier, is_verified)
            VALUES (?, ?, ?, ?, ?, TRUE)
            ON CONFLICT (identifier_blind_index) DO UPDATE SET
                is_verified = TRUE,
                masked_identifier = EXCLUDED.masked_identifier,
                updated_at = NOW()
            RETURNING user_id, identifier_blind_index, google_sub_blind_index, channel, encrypted_identifier, masked_identifier, is_verified
        """.trimIndent()

        val user = conn.prepareStatement(upsertUserSql).use { ps ->
            ps.setString(1, identifierBlindIndex)
            ps.setString(2, googleSubBlindIndex)
            ps.setString(3, channel.name)
            ps.setBytes(4, encryptedIdentifier)
            ps.setString(5, maskedIdentifier)
            ps.executeQuery().use { rs ->
                rs.next()
                StoredUser(
                    userId = rs.getObject("user_id").toString(),
                    identifierBlindIndex = rs.getString("identifier_blind_index"),
                    googleSubBlindIndex = rs.getString("google_sub_blind_index"),
                    channel = AuthChannel.valueOf(rs.getString("channel")),
                    encryptedIdentifier = rs.getBytes("encrypted_identifier"),
                    maskedIdentifier = rs.getString("masked_identifier"),
                    isVerified = rs.getBoolean("is_verified")
                )
            }
        }

        val upsertDeviceSql = """
            INSERT INTO telefam_devices (user_id, device_fp_hash, ip_fp_hash, hardware_digest_hash, encrypted_device_metadata)
            VALUES (?::uuid, ?, ?, ?, ?)
            ON CONFLICT (user_id, device_fp_hash) DO UPDATE SET
                ip_fp_hash = EXCLUDED.ip_fp_hash,
                hardware_digest_hash = EXCLUDED.hardware_digest_hash,
                encrypted_device_metadata = EXCLUDED.encrypted_device_metadata,
                last_seen_at = NOW()
        """.trimIndent()
        conn.prepareStatement(upsertDeviceSql).use { ps ->
            ps.setString(1, user.userId)
            ps.setString(2, deviceFpHash)
            ps.setString(3, ipFpHash)
            ps.setString(4, hardwareDigestHash)
            ps.setBytes(5, encryptedDeviceMeta)
            ps.executeUpdate()
        }
        user
    }

    override suspend fun findUserWithRls(userId: String, deviceFpHash: String): StoredUser? =
        withUserRls(userId, deviceFpHash) { conn ->
            conn.prepareStatement("SELECT * FROM telefam_users WHERE user_id = ?::uuid").use { ps ->
                ps.setString(1, userId)
                ps.executeQuery().use { rs ->
                    if (!rs.next()) return@withUserRls null
                    StoredUser(
                        userId = rs.getObject("user_id").toString(),
                        identifierBlindIndex = rs.getString("identifier_blind_index"),
                        googleSubBlindIndex = rs.getString("google_sub_blind_index"),
                        channel = AuthChannel.valueOf(rs.getString("channel")),
                        encryptedIdentifier = rs.getBytes("encrypted_identifier"),
                        maskedIdentifier = rs.getString("masked_identifier"),
                        isVerified = rs.getBoolean("is_verified")
                    )
                }
            }
        }

    override suspend fun createSession(session: StoredSession) = withServiceRole { conn ->
        val sql = """
            INSERT INTO telefam_sessions (session_id, user_id, device_fp_hash, ip_fp_hash, token_family_id, refresh_token_hash, revoked, expires_at)
            VALUES (?::uuid, ?::uuid, ?, ?, ?::uuid, ?, ?, ?)
        """.trimIndent()
        conn.prepareStatement(sql).use { ps ->
            ps.setString(1, session.sessionId)
            ps.setString(2, session.userId)
            ps.setString(3, session.deviceFpHash)
            ps.setString(4, session.ipFpHash)
            ps.setString(5, session.tokenFamilyId)
            ps.setString(6, session.refreshTokenHash)
            ps.setBoolean(7, session.revoked)
            ps.setTimestamp(8, Timestamp.from(Instant.ofEpochSecond(session.expiresAtEpochSec)))
            ps.executeUpdate()
        }
        Unit
    }

    override suspend fun findSessionByRefreshHash(refreshHash: String): StoredSession? = withServiceRole { conn ->
        conn.prepareStatement("SELECT * FROM telefam_sessions WHERE refresh_token_hash = ?").use { ps ->
            ps.setString(1, refreshHash)
            ps.executeQuery().use { rs ->
                if (!rs.next()) return@withServiceRole null
                StoredSession(
                    sessionId = rs.getObject("session_id").toString(),
                    userId = rs.getObject("user_id").toString(),
                    deviceFpHash = rs.getString("device_fp_hash"),
                    ipFpHash = rs.getString("ip_fp_hash"),
                    tokenFamilyId = rs.getObject("token_family_id").toString(),
                    refreshTokenHash = rs.getString("refresh_token_hash"),
                    revoked = rs.getBoolean("revoked"),
                    expiresAtEpochSec = rs.getTimestamp("expires_at").toInstant().epochSecond
                )
            }
        }
    }

    override suspend fun revokeSessionFamily(tokenFamilyId: String) = withServiceRole { conn ->
        conn.prepareStatement("UPDATE telefam_sessions SET revoked = TRUE WHERE token_family_id = ?::uuid").use { ps ->
            ps.setString(1, tokenFamilyId)
            ps.executeUpdate()
        }
        Unit
    }

    override suspend fun revokeSessionById(userId: String, sessionId: String) =
        withUserRls(userId, "") { conn ->
            conn.prepareStatement("UPDATE telefam_sessions SET revoked = TRUE WHERE session_id = ?::uuid AND user_id = ?::uuid").use { ps ->
                ps.setString(1, sessionId)
                ps.setString(2, userId)
                ps.executeUpdate()
            }
            Unit
        }

    override suspend fun recordAuditEvent(
        userId: String?,
        eventType: String,
        deviceFpHash: String,
        ipFpHash: String,
        encryptedContext: ByteArray?
    ) = withServiceRole { conn ->
        val sql = "INSERT INTO telefam_audit_events (user_id, event_type, device_fp_hash, ip_fp_hash, encrypted_context) VALUES (?::uuid, ?, ?, ?, ?)"
        conn.prepareStatement(sql).use { ps ->
            ps.setString(1, userId)
            ps.setString(2, eventType)
            ps.setString(3, deviceFpHash)
            ps.setString(4, ipFpHash)
            ps.setBytes(5, encryptedContext)
            ps.executeUpdate()
        }
        Unit
    }

    override suspend fun getUserThemePreference(userId: String, deviceFpHash: String): ThemePreferenceMode =
        getUserAppearancePreferences(userId, deviceFpHash).themeMode

    override suspend fun upsertUserThemePreference(
        userId: String,
        deviceFpHash: String,
        themeMode: ThemePreferenceMode
    ) {
        val current = getUserAppearancePreferences(userId, deviceFpHash)
        upsertUserAppearancePreferences(userId, deviceFpHash, current.copy(themeMode = themeMode))
    }

    override suspend fun getUserAppearancePreferences(userId: String, deviceFpHash: String): UserPreferencesPayload =
        withUserRls(userId, deviceFpHash) { conn ->
            val sql = "SELECT theme_mode, theme_preset_id, bubble_style_id FROM telefam_user_preferences WHERE user_id = ?::uuid"
            conn.prepareStatement(sql).use { ps ->
                ps.setString(1, userId)
                ps.executeQuery().use { rs ->
                    if (rs.next()) {
                        UserPreferencesPayload(
                            themeMode = runCatching { ThemePreferenceMode.valueOf(rs.getString("theme_mode")) }
                                .getOrDefault(ThemePreferenceMode.SYSTEM),
                            themePresetId = TelefamProfileSanitizer.sanitizeThemePreset(rs.getString("theme_preset_id") ?: "classic_telefam"),
                            bubbleStyleId = TelefamProfileSanitizer.sanitizeBubbleStyle(rs.getString("bubble_style_id") ?: "crimson_classic")
                        )
                    } else {
                        UserPreferencesPayload()
                    }
                }
            }
        }

    override suspend fun upsertUserAppearancePreferences(
        userId: String,
        deviceFpHash: String,
        payload: UserPreferencesPayload
    ) = withUserRls(userId, deviceFpHash) { conn ->
        val cleanTheme = TelefamProfileSanitizer.sanitizeThemePreset(payload.themePresetId)
        val cleanBubble = TelefamProfileSanitizer.sanitizeBubbleStyle(payload.bubbleStyleId)
        val sql = """
            INSERT INTO telefam_user_preferences (user_id, theme_mode, theme_preset_id, bubble_style_id, updated_at)
            VALUES (?::uuid, ?, ?, ?, NOW())
            ON CONFLICT (user_id) DO UPDATE SET
                theme_mode = EXCLUDED.theme_mode,
                theme_preset_id = EXCLUDED.theme_preset_id,
                bubble_style_id = EXCLUDED.bubble_style_id,
                updated_at = NOW()
        """.trimIndent()
        conn.prepareStatement(sql).use { ps ->
            ps.setString(1, userId)
            ps.setString(2, payload.themeMode.name)
            ps.setString(3, cleanTheme)
            ps.setString(4, cleanBubble)
            ps.executeUpdate()
        }
        Unit
    }

    override suspend fun getPrivacySettingsWithRls(userId: String, deviceFpHash: String): PrivacySettingsDto =
        withUserRls(userId, deviceFpHash) { conn ->
            conn.prepareStatement("SELECT * FROM telefam_privacy_settings WHERE user_id = ?::uuid").use { ps ->
                ps.setString(1, userId)
                ps.executeQuery().use { rs ->
                    if (rs.next()) mapPrivacyRow(rs) else PrivacySettingsDto(updatedAtEpochSec = Instant.now().epochSecond)
                }
            }
        }

    override suspend fun upsertPrivacySettingsWithRls(
        userId: String,
        deviceFpHash: String,
        settings: PrivacySettingsDto
    ): PrivacySettingsDto = withUserRls(userId, deviceFpHash) { conn ->
        val sql = """
            INSERT INTO telefam_privacy_settings (
                user_id, who_can_screenshot, last_seen, online_indicators, typing_indicators,
                delivery_status, read_receipt, forward_message, copy_messages, save_media,
                message_request, call_permission, updated_at
            )
            VALUES (?::uuid, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NOW())
            ON CONFLICT (user_id) DO UPDATE SET
                who_can_screenshot = EXCLUDED.who_can_screenshot,
                last_seen = EXCLUDED.last_seen,
                online_indicators = EXCLUDED.online_indicators,
                typing_indicators = EXCLUDED.typing_indicators,
                delivery_status = EXCLUDED.delivery_status,
                read_receipt = EXCLUDED.read_receipt,
                forward_message = EXCLUDED.forward_message,
                copy_messages = EXCLUDED.copy_messages,
                save_media = EXCLUDED.save_media,
                message_request = EXCLUDED.message_request,
                call_permission = EXCLUDED.call_permission,
                updated_at = NOW()
            RETURNING *
        """.trimIndent()
        conn.prepareStatement(sql).use { ps ->
            ps.setString(1, userId)
            ps.setString(2, settings.whoCanScreenshot.name)
            ps.setString(3, settings.lastSeen.name)
            ps.setString(4, settings.onlineIndicators.name)
            ps.setString(5, settings.typingIndicators.name)
            ps.setBoolean(6, settings.deliveryStatus)
            ps.setBoolean(7, settings.readReceipt)
            ps.setString(8, settings.forwardMessage.name)
            ps.setString(9, settings.copyMessages.name)
            ps.setString(10, settings.saveMedia.name)
            ps.setBoolean(11, settings.messageRequest)
            ps.setString(12, settings.callPermission.name)
            ps.executeQuery().use { rs ->
                if (rs.next()) mapPrivacyRow(rs) else settings.copy(updatedAtEpochSec = Instant.now().epochSecond)
            }
        }
    }

    private fun mapPrivacyRow(rs: java.sql.ResultSet): PrivacySettingsDto {
        fun aud(col: String): PrivacyAudience =
            runCatching { PrivacyAudience.valueOf(rs.getString(col)) }.getOrDefault(PrivacyAudience.ANYONE)
        return PrivacySettingsDto(
            whoCanScreenshot = aud("who_can_screenshot"),
            lastSeen = aud("last_seen"),
            onlineIndicators = aud("online_indicators"),
            typingIndicators = aud("typing_indicators"),
            deliveryStatus = rs.getBoolean("delivery_status"),
            readReceipt = rs.getBoolean("read_receipt"),
            forwardMessage = aud("forward_message"),
            copyMessages = aud("copy_messages"),
            saveMedia = aud("save_media"),
            messageRequest = rs.getBoolean("message_request"),
            callPermission = aud("call_permission"),
            updatedAtEpochSec = rs.getTimestamp("updated_at").toInstant().epochSecond
        )
    }

    override suspend fun ensureDefaultProfile(
        userId: String,
        channel: AuthChannel,
        plainIdentifier: String,
        detectedCountryCode: String
    ): ProfileDto = withServiceRole { conn ->
        conn.prepareStatement("SELECT * FROM telefam_profiles WHERE user_id = ?::uuid").use { ps ->
            ps.setString(1, userId)
            ps.executeQuery().use { rs ->
                if (rs.next()) {
                    return@withServiceRole mapProfileRow(rs)
                }
            }
        }

        val displayName: String
        var username: String
        val countryCode: String
        val trusted: Boolean
        if (channel == AuthChannel.PHONE) {
            displayName = TelefamProfileSanitizer.generatePhoneDisplayName()
            username = TelefamProfileSanitizer.generateRandomTeleUsername()
            countryCode = TelefamProfileSanitizer.countryFromPhoneE164(plainIdentifier)
            trusted = true
        } else {
            displayName = TelefamProfileSanitizer.extractEmailPrefixDisplayName(plainIdentifier)
            username = TelefamProfileSanitizer.extractEmailPrefixUsername(plainIdentifier)
            countryCode = TelefamProfileSanitizer.sanitizeCountryCode(detectedCountryCode)
            trusted = false
        }

        val insertSql = """
            INSERT INTO telefam_profiles
            (user_id, display_name, username, bio, country_code, country_trusted_by_phone, gender)
            VALUES (?::uuid, ?, ?, '', ?, ?, 'UNSPECIFIED')
            ON CONFLICT (user_id) DO NOTHING
            RETURNING *
        """.trimIndent()

        for (attempt in 0 until 5) {
            try {
                conn.prepareStatement(insertSql).use { ps ->
                    ps.setString(1, userId)
                    ps.setString(2, displayName)
                    ps.setString(3, username)
                    ps.setString(4, countryCode)
                    ps.setBoolean(5, trusted)
                    ps.executeQuery().use { rs ->
                        if (rs.next()) return@withServiceRole mapProfileRow(rs)
                    }
                }
                break
            } catch (e: java.sql.SQLException) {
                if (attempt == 4) throw e
                username = TelefamProfileSanitizer.generateRandomTeleUsername()
            }
        }

        conn.prepareStatement("SELECT * FROM telefam_profiles WHERE user_id = ?::uuid").use { ps ->
            ps.setString(1, userId)
            ps.executeQuery().use { rs ->
                rs.next()
                mapProfileRow(rs)
            }
        }
    }

    override suspend fun getProfileWithRls(userId: String, deviceFpHash: String): ProfileDto? =
        withUserRls(userId, deviceFpHash) { conn ->
            conn.prepareStatement("SELECT * FROM telefam_profiles WHERE user_id = ?::uuid").use { ps ->
                ps.setString(1, userId)
                ps.executeQuery().use { rs ->
                    if (!rs.next()) null else mapProfileRow(rs)
                }
            }
        }

    override suspend fun updateProfileWithRls(
        userId: String,
        deviceFpHash: String,
        displayName: String,
        username: String,
        bio: String,
        countryCode: String,
        gender: GenderOption
    ): ProfileUpdateOutcome = withUserRls(userId, deviceFpHash) { conn ->
        try {
            val sql = """
                UPDATE telefam_profiles
                SET display_name = ?,
                    username = ?,
                    bio = ?,
                    country_code = CASE WHEN country_trusted_by_phone THEN country_code ELSE ? END,
                    gender = ?,
                    updated_at = NOW()
                WHERE user_id = ?::uuid
                RETURNING *
            """.trimIndent()
            conn.prepareStatement(sql).use { ps ->
                ps.setString(1, displayName)
                ps.setString(2, username.lowercase())
                ps.setString(3, bio)
                ps.setString(4, countryCode)
                ps.setString(5, gender.name)
                ps.setString(6, userId)
                ps.executeQuery().use { rs ->
                    if (!rs.next()) ProfileUpdateOutcome.NotFound else ProfileUpdateOutcome.Success(mapProfileRow(rs))
                }
            }
        } catch (e: java.sql.SQLException) {
            if (e.sqlState == "23505") ProfileUpdateOutcome.UsernameTaken else throw e
        }
    }

    override suspend fun attachAvatarWithRls(
        userId: String,
        deviceFpHash: String,
        media: StoredMediaObject
    ): ProfileDto? = withUserRls(userId, deviceFpHash) { conn ->
        insertMediaRow(conn, media)
        val sql = "UPDATE telefam_profiles SET avatar_media_id = ?, updated_at = NOW() WHERE user_id = ?::uuid RETURNING *"
        conn.prepareStatement(sql).use { ps ->
            ps.setString(1, media.mediaId)
            ps.setString(2, userId)
            ps.executeQuery().use { rs ->
                if (!rs.next()) null else mapProfileRow(rs)
            }
        }
    }

    override suspend fun addBackgroundWithRls(
        userId: String,
        deviceFpHash: String,
        media: StoredMediaObject
    ): Pair<ProfileDto?, String?> = withUserRls(userId, deviceFpHash) { conn ->
        insertMediaRow(conn, media)
        val current = conn.prepareStatement("SELECT background_media_ids FROM telefam_profiles WHERE user_id = ?::uuid").use { ps ->
            ps.setString(1, userId)
            ps.executeQuery().use { rs ->
                if (!rs.next()) return@withUserRls null to null
                extractTextArray(rs.getArray("background_media_ids"))
            }
        }.toMutableList()

        var evicted: String? = null
        if (current.size >= 5) {
            evicted = current.removeAt(0)
            conn.prepareStatement("DELETE FROM telefam_media_objects WHERE media_id = ? AND user_id = ?::uuid").use { ps ->
                ps.setString(1, evicted)
                ps.setString(2, userId)
                ps.executeUpdate()
            }
        }
        current.add(media.mediaId)
        val arr = conn.createArrayOf("text", current.toTypedArray())
        val sql = "UPDATE telefam_profiles SET background_media_ids = ?, updated_at = NOW() WHERE user_id = ?::uuid RETURNING *"
        val updated = conn.prepareStatement(sql).use { ps ->
            ps.setArray(1, arr)
            ps.setString(2, userId)
            ps.executeQuery().use { rs ->
                if (!rs.next()) null else mapProfileRow(rs)
            }
        }
        updated to evicted
    }

    override suspend fun removeBackgroundWithRls(
        userId: String,
        deviceFpHash: String,
        mediaId: String
    ): ProfileDto? = withUserRls(userId, deviceFpHash) { conn ->
        val sql = """
            UPDATE telefam_profiles
            SET background_media_ids = array_remove(background_media_ids, ?), updated_at = NOW()
            WHERE user_id = ?::uuid
            RETURNING *
        """.trimIndent()
        val updated = conn.prepareStatement(sql).use { ps ->
            ps.setString(1, mediaId)
            ps.setString(2, userId)
            ps.executeQuery().use { rs ->
                if (!rs.next()) null else mapProfileRow(rs)
            }
        }
        conn.prepareStatement("DELETE FROM telefam_media_objects WHERE media_id = ? AND user_id = ?::uuid").use { ps ->
            ps.setString(1, mediaId)
            ps.setString(2, userId)
            ps.executeUpdate()
        }
        updated
    }

    override suspend fun getMediaObjectWithRls(
        userId: String,
        deviceFpHash: String,
        mediaId: String
    ): StoredMediaObject? = withUserRls(userId, deviceFpHash) { conn ->
        conn.prepareStatement("SELECT * FROM telefam_media_objects WHERE media_id = ?").use { ps ->
            ps.setString(1, mediaId)
            ps.executeQuery().use { rs ->
                if (!rs.next()) null else StoredMediaObject(
                    mediaId = rs.getString("media_id"),
                    userId = rs.getObject("user_id").toString(),
                    kind = MediaKind.valueOf(rs.getString("kind")),
                    sha256Fingerprint = rs.getString("sha256_fingerprint"),
                    mimeType = rs.getString("mime_type"),
                    byteSize = rs.getInt("byte_size"),
                    storageKey = rs.getString("storage_key")
                )
            }
        }
    }

    override suspend fun listContactsWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        tab: ContactsTab,
        query: String,
        offset: Int,
        limit: Int
    ): Pair<List<ContactSummaryDto>, Boolean> = withUserRls(viewerUserId, deviceFpHash) { conn ->
        val safeOffset = offset.coerceAtLeast(0)
        val safeLimit = limit.coerceIn(1, 50)
        val qPattern = "%${query.trim().lowercase()}%"
        val tabFilterSql = when (tab) {
            ContactsTab.ALL -> "TRUE"
            ContactsTab.SUGGESTIONS -> "NOT EXISTS (SELECT 1 FROM telefam_follows f WHERE f.follower_id = ?::uuid AND f.target_id = p.user_id)"
            ContactsTab.FOLLOWERS -> "EXISTS (SELECT 1 FROM telefam_follows f WHERE f.follower_id = p.user_id AND f.target_id = ?::uuid)"
            ContactsTab.FOLLOWING -> "EXISTS (SELECT 1 FROM telefam_follows f WHERE f.follower_id = ?::uuid AND f.target_id = p.user_id)"
        }
        val sql = """
            SELECT
                p.user_id,
                p.display_name,
                COALESCE(n.nickname, '') AS nickname,
                p.username,
                p.country_code,
                p.avatar_media_id,
                EXISTS (SELECT 1 FROM telefam_follows f1 WHERE f1.follower_id = ?::uuid AND f1.target_id = p.user_id) AS is_following,
                EXISTS (SELECT 1 FROM telefam_follows f2 WHERE f2.follower_id = p.user_id AND f2.target_id = ?::uuid) AS follows_you,
                (SELECT COUNT(*) FROM telefam_follows f3 WHERE f3.target_id = p.user_id) AS followers_count,
                (SELECT COUNT(*) FROM telefam_follows f4 WHERE f4.follower_id = p.user_id) AS following_count,
                (SELECT COUNT(*) FROM telefam_subscriptions s WHERE s.creator_id = p.user_id) AS subscribers_count
            FROM telefam_profiles p
            LEFT JOIN telefam_nicknames n ON n.owner_id = ?::uuid AND n.target_id = p.user_id
            WHERE p.user_id <> ?::uuid
              AND ($tabFilterSql)
              AND (
                  ? = ''
                  OR LOWER(p.display_name) LIKE ?
                  OR LOWER(COALESCE(n.nickname, '')) LIKE ?
                  OR LOWER(p.username) LIKE ?
                  OR LOWER(p.country_code) LIKE ?
              )
            ORDER BY LOWER(p.display_name) ASC
            LIMIT ? OFFSET ?
        """.trimIndent()
        val items = mutableListOf<ContactSummaryDto>()
        conn.prepareStatement(sql).use { ps ->
            var idx = 1
            ps.setString(idx++, viewerUserId)
            ps.setString(idx++, viewerUserId)
            ps.setString(idx++, viewerUserId)
            ps.setString(idx++, viewerUserId)
            if (tab != ContactsTab.ALL) {
                ps.setString(idx++, viewerUserId)
            }
            val cleanQ = query.trim().lowercase()
            ps.setString(idx++, cleanQ)
            ps.setString(idx++, qPattern)
            ps.setString(idx++, qPattern)
            ps.setString(idx++, qPattern)
            ps.setString(idx++, qPattern)
            ps.setInt(idx++, safeLimit + 1)
            ps.setInt(idx, safeOffset)
            ps.executeQuery().use { rs ->
                while (rs.next()) {
                    items.add(mapContactSummaryRow(rs))
                }
            }
        }
        val hasMore = items.size > safeLimit
        items.take(safeLimit) to hasMore
    }

    override suspend fun getPublicProfileWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String
    ): PublicUserProfileDto? = withUserRls(viewerUserId, deviceFpHash) { conn ->
        val sql = """
            SELECT
                p.user_id,
                p.display_name,
                COALESCE(n.nickname, '') AS nickname,
                p.username,
                p.bio,
                p.country_code,
                p.gender,
                p.avatar_media_id,
                p.background_media_ids,
                EXISTS (SELECT 1 FROM telefam_follows f1 WHERE f1.follower_id = ?::uuid AND f1.target_id = p.user_id) AS is_following,
                EXISTS (SELECT 1 FROM telefam_follows f2 WHERE f2.follower_id = p.user_id AND f2.target_id = ?::uuid) AS follows_you,
                (SELECT COUNT(*) FROM telefam_follows f3 WHERE f3.target_id = p.user_id) AS followers_count,
                (SELECT COUNT(*) FROM telefam_follows f4 WHERE f4.follower_id = p.user_id) AS following_count,
                (SELECT COUNT(*) FROM telefam_subscriptions s WHERE s.creator_id = p.user_id) AS subscribers_count
            FROM telefam_profiles p
            LEFT JOIN telefam_nicknames n ON n.owner_id = ?::uuid AND n.target_id = p.user_id
            WHERE p.user_id = ?::uuid
        """.trimIndent()
        conn.prepareStatement(sql).use { ps ->
            ps.setString(1, viewerUserId)
            ps.setString(2, viewerUserId)
            ps.setString(3, viewerUserId)
            ps.setString(4, targetUserId)
            ps.executeQuery().use { rs ->
                if (!rs.next()) return@withUserRls null
                val isFollowing = rs.getBoolean("is_following")
                val followsYou = rs.getBoolean("follows_you")
                PublicUserProfileDto(
                    userId = rs.getObject("user_id").toString(),
                    displayName = rs.getString("display_name"),
                    nickname = rs.getString("nickname"),
                    username = rs.getString("username"),
                    bio = rs.getString("bio"),
                    countryCode = rs.getString("country_code").trim(),
                    gender = runCatching { GenderOption.valueOf(rs.getString("gender")) }.getOrDefault(GenderOption.UNSPECIFIED),
                    avatarMediaId = rs.getString("avatar_media_id"),
                    backgroundMediaIds = extractTextArray(rs.getArray("background_media_ids")),
                    followersCount = rs.getLong("followers_count"),
                    followingCount = rs.getLong("following_count"),
                    subscribersCount = rs.getLong("subscribers_count"),
                    relationship = computeRelationshipState(isFollowing, followsYou),
                    isFollowing = isFollowing,
                    followsYou = followsYou,
                    isBlocked = false
                )
            }
        }
    }

    override suspend fun followUserWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String
    ): FollowActionResponse? = withUserRls(viewerUserId, deviceFpHash) { conn ->
        if (viewerUserId == targetUserId) return@withUserRls null
        conn.prepareStatement(
            "INSERT INTO telefam_follows (follower_id, target_id) VALUES (?::uuid, ?::uuid) ON CONFLICT DO NOTHING"
        ).use { ps ->
            ps.setString(1, viewerUserId)
            ps.setString(2, targetUserId)
            ps.executeUpdate()
        }
        syncFollowCounters(conn, viewerUserId, targetUserId)
        buildFollowResponse(conn, viewerUserId, targetUserId)
    }

    override suspend fun unfollowUserWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String
    ): FollowActionResponse? = withUserRls(viewerUserId, deviceFpHash) { conn ->
        if (viewerUserId == targetUserId) return@withUserRls null
        conn.prepareStatement(
            "DELETE FROM telefam_follows WHERE follower_id = ?::uuid AND target_id = ?::uuid"
        ).use { ps ->
            ps.setString(1, viewerUserId)
            ps.setString(2, targetUserId)
            ps.executeUpdate()
        }
        syncFollowCounters(conn, viewerUserId, targetUserId)
        buildFollowResponse(conn, viewerUserId, targetUserId)
    }

    override suspend fun listFollowersWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String,
        offset: Int,
        limit: Int
    ): Pair<List<ContactSummaryDto>, Boolean> = querySocialEdgeContacts(
        viewerUserId = viewerUserId,
        deviceFpHash = deviceFpHash,
        targetUserId = targetUserId,
        edgeJoinSql = "INNER JOIN telefam_follows edge ON edge.follower_id = p.user_id AND edge.target_id = ?::uuid",
        offset = offset,
        limit = limit
    )

    override suspend fun listFollowingWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String,
        offset: Int,
        limit: Int
    ): Pair<List<ContactSummaryDto>, Boolean> = querySocialEdgeContacts(
        viewerUserId = viewerUserId,
        deviceFpHash = deviceFpHash,
        targetUserId = targetUserId,
        edgeJoinSql = "INNER JOIN telefam_follows edge ON edge.target_id = p.user_id AND edge.follower_id = ?::uuid",
        offset = offset,
        limit = limit
    )

    override suspend fun listSubscribersWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String,
        offset: Int,
        limit: Int
    ): Pair<List<ContactSummaryDto>, Boolean> = querySocialEdgeContacts(
        viewerUserId = viewerUserId,
        deviceFpHash = deviceFpHash,
        targetUserId = targetUserId,
        edgeJoinSql = "INNER JOIN telefam_subscriptions edge ON edge.subscriber_id = p.user_id AND edge.creator_id = ?::uuid",
        offset = offset,
        limit = limit
    )

    override suspend fun setNicknameWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String,
        nickname: String
    ): PublicUserProfileDto? {
        withUserRls(viewerUserId, deviceFpHash) { conn ->
            if (nickname.isBlank()) {
                conn.prepareStatement("DELETE FROM telefam_nicknames WHERE owner_id = ?::uuid AND target_id = ?::uuid").use { ps ->
                    ps.setString(1, viewerUserId)
                    ps.setString(2, targetUserId)
                    ps.executeUpdate()
                }
            } else {
                val sql = """
                    INSERT INTO telefam_nicknames (owner_id, target_id, nickname, updated_at)
                    VALUES (?::uuid, ?::uuid, ?, NOW())
                    ON CONFLICT (owner_id, target_id) DO UPDATE SET nickname = EXCLUDED.nickname, updated_at = NOW()
                """.trimIndent()
                conn.prepareStatement(sql).use { ps ->
                    ps.setString(1, viewerUserId)
                    ps.setString(2, targetUserId)
                    ps.setString(3, nickname)
                    ps.executeUpdate()
                }
            }
        }
        return getPublicProfileWithRls(viewerUserId, deviceFpHash, targetUserId)
    }

    override suspend fun blockUserWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String
    ): Boolean = withServiceRole { conn ->
        if (viewerUserId == targetUserId) return@withServiceRole false
        conn.prepareStatement(
            "INSERT INTO telefam_blocks (blocker_id, blocked_id) VALUES (?::uuid, ?::uuid) ON CONFLICT DO NOTHING"
        ).use { ps ->
            ps.setString(1, viewerUserId)
            ps.setString(2, targetUserId)
            ps.executeUpdate()
        }
        conn.prepareStatement(
            "DELETE FROM telefam_follows WHERE (follower_id = ?::uuid AND target_id = ?::uuid) OR (follower_id = ?::uuid AND target_id = ?::uuid)"
        ).use { ps ->
            ps.setString(1, viewerUserId)
            ps.setString(2, targetUserId)
            ps.setString(3, targetUserId)
            ps.setString(4, viewerUserId)
            ps.executeUpdate()
        }
        syncFollowCounters(conn, viewerUserId, targetUserId)
        true
    }

    override suspend fun unblockUserWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String
    ): Boolean = withUserRls(viewerUserId, deviceFpHash) { conn ->
        conn.prepareStatement("DELETE FROM telefam_blocks WHERE blocker_id = ?::uuid AND blocked_id = ?::uuid").use { ps ->
            ps.setString(1, viewerUserId)
            ps.setString(2, targetUserId)
            ps.executeUpdate()
        }
        true
    }

    override suspend fun submitReportWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String,
        reason: String,
        details: String
    ): String? = withUserRls(viewerUserId, deviceFpHash) { conn ->
        if (viewerUserId == targetUserId) return@withUserRls null
        val sql = """
            INSERT INTO telefam_reports (reporter_id, target_id, reason, details)
            VALUES (?::uuid, ?::uuid, ?, ?)
            RETURNING report_id
        """.trimIndent()
        conn.prepareStatement(sql).use { ps ->
            ps.setString(1, viewerUserId)
            ps.setString(2, targetUserId)
            ps.setString(3, reason)
            ps.setString(4, details)
            ps.executeQuery().use { rs ->
                if (rs.next()) rs.getObject("report_id").toString() else null
            }
        }
    }

    override suspend fun upsertBotRiskScore(
        userId: String,
        riskScore: Int,
        actionCount1m: Int,
        unfollowChurn1m: Int,
        blockedUntilEpochSec: Long?
    ) = withServiceRole { conn ->
        val sql = """
            INSERT INTO telefam_bot_risk_scores (user_id, risk_score, action_count_1m, unfollow_churn_1m, blocked_until, updated_at)
            VALUES (?::uuid, ?, ?, ?, ?, NOW())
            ON CONFLICT (user_id) DO UPDATE SET
                risk_score = EXCLUDED.risk_score,
                action_count_1m = EXCLUDED.action_count_1m,
                unfollow_churn_1m = EXCLUDED.unfollow_churn_1m,
                blocked_until = EXCLUDED.blocked_until,
                updated_at = NOW()
        """.trimIndent()
        conn.prepareStatement(sql).use { ps ->
            ps.setString(1, userId)
            ps.setInt(2, riskScore)
            ps.setInt(3, actionCount1m)
            ps.setInt(4, unfollowChurn1m)
            if (blockedUntilEpochSec != null) {
                ps.setTimestamp(5, Timestamp.from(Instant.ofEpochSecond(blockedUntilEpochSec)))
            } else {
                ps.setTimestamp(5, null)
            }
            ps.executeUpdate()
        }
        Unit
    }

    private fun querySocialEdgeContacts(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String,
        edgeJoinSql: String,
        offset: Int,
        limit: Int
    ): Pair<List<ContactSummaryDto>, Boolean> = withUserRls(viewerUserId, deviceFpHash) { conn ->
        val safeOffset = offset.coerceAtLeast(0)
        val safeLimit = limit.coerceIn(1, 50)
        val sql = """
            SELECT
                p.user_id,
                p.display_name,
                COALESCE(n.nickname, '') AS nickname,
                p.username,
                p.country_code,
                p.avatar_media_id,
                EXISTS (SELECT 1 FROM telefam_follows f1 WHERE f1.follower_id = ?::uuid AND f1.target_id = p.user_id) AS is_following,
                EXISTS (SELECT 1 FROM telefam_follows f2 WHERE f2.follower_id = p.user_id AND f2.target_id = ?::uuid) AS follows_you,
                (SELECT COUNT(*) FROM telefam_follows f3 WHERE f3.target_id = p.user_id) AS followers_count,
                (SELECT COUNT(*) FROM telefam_follows f4 WHERE f4.follower_id = p.user_id) AS following_count,
                (SELECT COUNT(*) FROM telefam_subscriptions s WHERE s.creator_id = p.user_id) AS subscribers_count
            FROM telefam_profiles p
            $edgeJoinSql
            LEFT JOIN telefam_nicknames n ON n.owner_id = ?::uuid AND n.target_id = p.user_id
            ORDER BY LOWER(p.display_name) ASC
            LIMIT ? OFFSET ?
        """.trimIndent()
        val items = mutableListOf<ContactSummaryDto>()
        conn.prepareStatement(sql).use { ps ->
            ps.setString(1, viewerUserId)
            ps.setString(2, viewerUserId)
            ps.setString(3, targetUserId)
            ps.setString(4, viewerUserId)
            ps.setInt(5, safeLimit + 1)
            ps.setInt(6, safeOffset)
            ps.executeQuery().use { rs ->
                while (rs.next()) {
                    items.add(mapContactSummaryRow(rs))
                }
            }
        }
        val hasMore = items.size > safeLimit
        items.take(safeLimit) to hasMore
    }

    private fun syncFollowCounters(conn: Connection, userA: String, userB: String) {
        val sql = """
            UPDATE telefam_profiles
            SET followers_count = (SELECT COUNT(*) FROM telefam_follows f WHERE f.target_id = user_id),
                following_count = (SELECT COUNT(*) FROM telefam_follows f WHERE f.follower_id = user_id),
                updated_at = NOW()
            WHERE user_id IN (?::uuid, ?::uuid)
        """.trimIndent()
        conn.prepareStatement(sql).use { ps ->
            ps.setString(1, userA)
            ps.setString(2, userB)
            ps.executeUpdate()
        }
    }

    private fun buildFollowResponse(conn: Connection, viewerUserId: String, targetUserId: String): FollowActionResponse? {
        val sql = """
            SELECT
                EXISTS (SELECT 1 FROM telefam_follows f1 WHERE f1.follower_id = ?::uuid AND f1.target_id = p.user_id) AS is_following,
                EXISTS (SELECT 1 FROM telefam_follows f2 WHERE f2.follower_id = p.user_id AND f2.target_id = ?::uuid) AS follows_you,
                (SELECT COUNT(*) FROM telefam_follows f3 WHERE f3.target_id = p.user_id) AS followers_count,
                (SELECT COUNT(*) FROM telefam_follows f4 WHERE f4.follower_id = p.user_id) AS following_count
            FROM telefam_profiles p
            WHERE p.user_id = ?::uuid
        """.trimIndent()
        conn.prepareStatement(sql).use { ps ->
            ps.setString(1, viewerUserId)
            ps.setString(2, viewerUserId)
            ps.setString(3, targetUserId)
            ps.executeQuery().use { rs ->
                if (!rs.next()) return null
                val isFollowing = rs.getBoolean("is_following")
                val followsYou = rs.getBoolean("follows_you")
                return FollowActionResponse(
                    ok = true,
                    targetUserId = targetUserId,
                    relationship = computeRelationshipState(isFollowing, followsYou),
                    isFollowing = isFollowing,
                    followsYou = followsYou,
                    followersCount = rs.getLong("followers_count"),
                    followingCount = rs.getLong("following_count")
                )
            }
        }
    }

    private fun mapContactSummaryRow(rs: java.sql.ResultSet): ContactSummaryDto {
        val isFollowing = rs.getBoolean("is_following")
        val followsYou = rs.getBoolean("follows_you")
        return ContactSummaryDto(
            userId = rs.getObject("user_id").toString(),
            displayName = rs.getString("display_name"),
            nickname = rs.getString("nickname"),
            username = rs.getString("username"),
            countryCode = rs.getString("country_code").trim(),
            avatarMediaId = rs.getString("avatar_media_id"),
            relationship = computeRelationshipState(isFollowing, followsYou),
            isFollowing = isFollowing,
            followsYou = followsYou,
            followersCount = rs.getLong("followers_count"),
            followingCount = rs.getLong("following_count"),
            subscribersCount = rs.getLong("subscribers_count")
        )
    }

    private fun computeRelationshipState(isFollowing: Boolean, followsYou: Boolean): RelationshipState = when {
        isFollowing && followsYou -> RelationshipState.FRIENDS
        isFollowing -> RelationshipState.FOLLOWING
        followsYou -> RelationshipState.FOLLOW_BACK
        else -> RelationshipState.FOLLOW
    }

    private fun insertMediaRow(conn: Connection, media: StoredMediaObject) {
        val sql = """
            INSERT INTO telefam_media_objects (media_id, user_id, kind, sha256_fingerprint, mime_type, byte_size, storage_key)
            VALUES (?, ?::uuid, ?, ?, ?, ?, ?)
        """.trimIndent()
        conn.prepareStatement(sql).use { ps ->
            ps.setString(1, media.mediaId)
            ps.setString(2, media.userId)
            ps.setString(3, media.kind.name)
            ps.setString(4, media.sha256Fingerprint)
            ps.setString(5, media.mimeType)
            ps.setInt(6, media.byteSize)
            ps.setString(7, media.storageKey)
            ps.executeUpdate()
        }
    }

    private fun mapProfileRow(rs: java.sql.ResultSet): ProfileDto {
        return ProfileDto(
            userId = rs.getObject("user_id").toString(),
            displayName = rs.getString("display_name"),
            username = rs.getString("username"),
            bio = rs.getString("bio"),
            countryCode = rs.getString("country_code").trim(),
            countryTrustedByPhone = rs.getBoolean("country_trusted_by_phone"),
            gender = runCatching { GenderOption.valueOf(rs.getString("gender")) }.getOrDefault(GenderOption.UNSPECIFIED),
            avatarMediaId = rs.getString("avatar_media_id"),
            backgroundMediaIds = extractTextArray(rs.getArray("background_media_ids")),
            followersCount = rs.getLong("followers_count"),
            followingCount = rs.getLong("following_count"),
            updatedAtEpochSec = rs.getTimestamp("updated_at").toInstant().epochSecond
        )
    }

    private fun extractTextArray(sqlArray: java.sql.Array?): List<String> {
        val raw = sqlArray?.array as? Array<*> ?: return emptyList()
        return raw.mapNotNull { it?.toString()?.takeIf(String::isNotBlank) }
    }

    override suspend fun upsertSignalBundleWithRls(
        userId: String,
        deviceFpHash: String,
        bundle: UploadSignalBundleRequest
    ): Int = withUserRls(userId, deviceFpHash) { conn ->
        val sql = """
            INSERT INTO telefam_signal_key_bundles (
                user_id, registration_id, device_id, identity_key_b64,
                signed_prekey_id, signed_prekey_b64, signed_prekey_sig_b64,
                kyber_prekey_id, kyber_prekey_b64, kyber_prekey_sig_b64, updated_at
            ) VALUES (?::uuid, ?, ?, ?, ?, ?, ?, ?, ?, ?, NOW())
            ON CONFLICT (user_id) DO UPDATE SET
                registration_id = EXCLUDED.registration_id,
                device_id = EXCLUDED.device_id,
                identity_key_b64 = EXCLUDED.identity_key_b64,
                signed_prekey_id = EXCLUDED.signed_prekey_id,
                signed_prekey_b64 = EXCLUDED.signed_prekey_b64,
                signed_prekey_sig_b64 = EXCLUDED.signed_prekey_sig_b64,
                kyber_prekey_id = EXCLUDED.kyber_prekey_id,
                kyber_prekey_b64 = EXCLUDED.kyber_prekey_b64,
                kyber_prekey_sig_b64 = EXCLUDED.kyber_prekey_sig_b64,
                updated_at = NOW()
        """.trimIndent()
        conn.prepareStatement(sql).use { ps ->
            ps.setString(1, userId)
            ps.setInt(2, bundle.registrationId)
            ps.setInt(3, bundle.deviceId)
            ps.setString(4, bundle.identityKeyB64)
            ps.setInt(5, bundle.signedPreKeyId)
            ps.setString(6, bundle.signedPreKeyB64)
            ps.setString(7, bundle.signedPreKeySignatureB64)
            ps.setInt(8, bundle.kyberPreKeyId)
            ps.setString(9, bundle.kyberPreKeyB64)
            ps.setString(10, bundle.kyberPreKeySignatureB64)
            ps.executeUpdate()
        }
        withServiceRole { svcConn ->
            val insPk = """
                INSERT INTO telefam_signal_prekeys (user_id, prekey_id, prekey_b64, consumed)
                VALUES (?::uuid, ?, ?, FALSE)
                ON CONFLICT (user_id, prekey_id) DO NOTHING
            """.trimIndent()
            svcConn.prepareStatement(insPk).use { ps ->
                for (pk in bundle.oneTimePreKeys) {
                    ps.setString(1, userId)
                    ps.setInt(2, pk.keyId)
                    ps.setString(3, pk.publicKeyB64)
                    ps.addBatch()
                }
                ps.executeBatch()
            }
            svcConn.prepareStatement(
                "SELECT COUNT(*) FROM telefam_signal_prekeys WHERE user_id = ?::uuid AND consumed = FALSE"
            ).use { ps ->
                ps.setString(1, userId)
                ps.executeQuery().use { rs -> if (rs.next()) rs.getInt(1) else 0 }
            }
        }
    }

    override suspend fun fetchSignalBundleForPeerWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        targetUserId: String
    ): Pair<RemoteSignalBundleDto?, Int> {
        val base = withUserRls(viewerUserId, deviceFpHash) { conn ->
            conn.prepareStatement("SELECT * FROM telefam_signal_key_bundles WHERE user_id = ?::uuid").use { ps ->
                ps.setString(1, targetUserId)
                ps.executeQuery().use { rs ->
                    if (!rs.next()) return@withUserRls null
                    RemoteSignalBundleDto(
                        userId = targetUserId,
                        registrationId = rs.getInt("registration_id"),
                        deviceId = rs.getInt("device_id"),
                        identityKeyB64 = rs.getString("identity_key_b64"),
                        signedPreKeyId = rs.getInt("signed_prekey_id"),
                        signedPreKeyB64 = rs.getString("signed_prekey_b64"),
                        signedPreKeySignatureB64 = rs.getString("signed_prekey_sig_b64"),
                        kyberPreKeyId = rs.getInt("kyber_prekey_id"),
                        kyberPreKeyB64 = rs.getString("kyber_prekey_b64"),
                        kyberPreKeySignatureB64 = rs.getString("kyber_prekey_sig_b64"),
                        oneTimePreKey = null
                    )
                }
            }
        } ?: return null to 0

        return withServiceRole { conn ->
            val popSql = """
                UPDATE telefam_signal_prekeys
                SET consumed = TRUE
                WHERE ctid = (
                    SELECT ctid FROM telefam_signal_prekeys
                    WHERE user_id = ?::uuid AND consumed = FALSE
                    ORDER BY prekey_id ASC
                    LIMIT 1
                    FOR UPDATE SKIP LOCKED
                )
                RETURNING prekey_id, prekey_b64
            """.trimIndent()
            val popped = conn.prepareStatement(popSql).use { ps ->
                ps.setString(1, targetUserId)
                ps.executeQuery().use { rs ->
                    if (rs.next()) {
                        SignalOneTimePreKeyDto(rs.getInt("prekey_id"), rs.getString("prekey_b64"))
                    } else null
                }
            }
            val remaining = conn.prepareStatement(
                "SELECT COUNT(*) FROM telefam_signal_prekeys WHERE user_id = ?::uuid AND consumed = FALSE"
            ).use { ps ->
                ps.setString(1, targetUserId)
                ps.executeQuery().use { rs -> if (rs.next()) rs.getInt(1) else 0 }
            }
            base.copy(oneTimePreKey = popped) to remaining
        }
    }

    override suspend fun upsertSignalBackupWithRls(
        userId: String,
        deviceFpHash: String,
        sealedBackupB64: String,
        backupVersion: Int
    ): SignalKeyBackupResponse = withUserRls(userId, deviceFpHash) { conn ->
        val sql = """
            INSERT INTO telefam_signal_backups (user_id, sealed_backup_b64, backup_version, updated_at)
            VALUES (?::uuid, ?, ?, NOW())
            ON CONFLICT (user_id) DO UPDATE SET
                sealed_backup_b64 = EXCLUDED.sealed_backup_b64,
                backup_version = EXCLUDED.backup_version,
                updated_at = NOW()
            RETURNING updated_at
        """.trimIndent()
        val updated = conn.prepareStatement(sql).use { ps ->
            ps.setString(1, userId)
            ps.setString(2, sealedBackupB64)
            ps.setInt(3, backupVersion)
            ps.executeQuery().use { rs ->
                if (rs.next()) rs.getTimestamp("updated_at").toInstant().epochSecond else Instant.now().epochSecond
            }
        }
        SignalKeyBackupResponse(
            ok = true,
            exists = true,
            sealedBackupB64 = sealedBackupB64,
            backupVersion = backupVersion,
            updatedAtEpochSec = updated
        )
    }

    override suspend fun getSignalBackupWithRls(
        userId: String,
        deviceFpHash: String
    ): SignalKeyBackupResponse = withUserRls(userId, deviceFpHash) { conn ->
        conn.prepareStatement(
            "SELECT sealed_backup_b64, backup_version, updated_at FROM telefam_signal_backups WHERE user_id = ?::uuid"
        ).use { ps ->
            ps.setString(1, userId)
            ps.executeQuery().use { rs ->
                if (!rs.next()) return@withUserRls SignalKeyBackupResponse(ok = true, exists = false)
                SignalKeyBackupResponse(
                    ok = true,
                    exists = true,
                    sealedBackupB64 = rs.getString("sealed_backup_b64"),
                    backupVersion = rs.getInt("backup_version"),
                    updatedAtEpochSec = rs.getTimestamp("updated_at").toInstant().epochSecond
                )
            }
        }
    }

    private fun fetchPeerChatPrivacyFlags(peerUserId: String): Triple<Boolean, Boolean, Boolean> =
        withServiceRole { conn ->
            conn.prepareStatement(
                "SELECT who_can_screenshot, copy_messages, forward_message FROM telefam_privacy_settings WHERE user_id = ?::uuid"
            ).use { ps ->
                ps.setString(1, peerUserId)
                ps.executeQuery().use { rs ->
                    if (!rs.next()) {
                        Triple(true, true, true)
                    } else {
                        Triple(
                            rs.getString("who_can_screenshot") != PrivacyAudience.NOBODY.name,
                            rs.getString("copy_messages") != PrivacyAudience.NOBODY.name,
                            rs.getString("forward_message") != PrivacyAudience.NOBODY.name
                        )
                    }
                }
            }
        }

    override suspend fun getChatSettingsWithRls(
        ownerUserId: String,
        deviceFpHash: String,
        peerUserId: String
    ): ChatSettingsResponse {
        val (allowShot, allowCopy, allowForward) = fetchPeerChatPrivacyFlags(peerUserId)
        return withUserRls(ownerUserId, deviceFpHash) { conn ->
            val sql = """
                SELECT cs.muted_until_epoch_sec, cs.disappearing_seconds, cs.is_archived, cs.is_locked, cs.request_status,
                       EXISTS(SELECT 1 FROM telefam_follows f WHERE f.follower_id = ?::uuid AND f.target_id = ?::uuid) AS viewer_follows,
                       EXISTS(SELECT 1 FROM telefam_messages m WHERE m.sender_id = ?::uuid AND m.recipient_id = ?::uuid AND EXTRACT(EPOCH FROM m.created_at) > cs.cleared_before_epoch_sec) AS viewer_sent
                FROM telefam_chat_settings cs
                WHERE cs.owner_id = ?::uuid AND cs.peer_id = ?::uuid
            """.trimIndent()
            conn.prepareStatement(sql).use { ps ->
                ps.setString(1, ownerUserId)
                ps.setString(2, peerUserId)
                ps.setString(3, ownerUserId)
                ps.setString(4, peerUserId)
                ps.setString(5, ownerUserId)
                ps.setString(6, peerUserId)
                ps.executeQuery().use { rs ->
                    if (!rs.next()) {
                        return@withUserRls ChatSettingsResponse(
                            ok = true,
                            peerUserId = peerUserId,
                            peerAllowsScreenshot = allowShot,
                            peerAllowsCopy = allowCopy,
                            peerAllowsForward = allowForward
                        )
                    }
                    val explicit = rs.getString("request_status") ?: "NONE"
                    val effectiveReq = when {
                        explicit == "DECLINED" -> "DECLINED"
                        explicit == "ACCEPTED" || rs.getBoolean("viewer_follows") || rs.getBoolean("viewer_sent") -> "ACCEPTED"
                        else -> "PENDING"
                    }
                    ChatSettingsResponse(
                        ok = true,
                        peerUserId = peerUserId,
                        mutedUntilEpochSec = rs.getLong("muted_until_epoch_sec"),
                        disappearingSeconds = rs.getLong("disappearing_seconds"),
                        peerAllowsScreenshot = allowShot,
                        peerAllowsCopy = allowCopy,
                        peerAllowsForward = allowForward,
                        isArchived = rs.getBoolean("is_archived"),
                        isLocked = rs.getBoolean("is_locked"),
                        requestStatus = effectiveReq
                    )
                }
            }
        }
    }

    override suspend fun upsertChatSettingsWithRls(
        ownerUserId: String,
        deviceFpHash: String,
        peerUserId: String,
        mutedUntilEpochSec: Long,
        disappearingSeconds: Long
    ): ChatSettingsResponse? {
        if (ownerUserId == peerUserId) return null
        val (allowShot, allowCopy, allowForward) = fetchPeerChatPrivacyFlags(peerUserId)
        return withUserRls(ownerUserId, deviceFpHash) { conn ->
            val disSec = sanitizeDisappearingSecondsServer(disappearingSeconds)
            val sql = """
                INSERT INTO telefam_chat_settings (owner_id, peer_id, muted_until_epoch_sec, disappearing_seconds, updated_at)
                VALUES (?::uuid, ?::uuid, ?, ?, NOW())
                ON CONFLICT (owner_id, peer_id) DO UPDATE SET
                    muted_until_epoch_sec = EXCLUDED.muted_until_epoch_sec,
                    disappearing_seconds = EXCLUDED.disappearing_seconds,
                    updated_at = NOW()
                RETURNING is_archived, is_locked, request_status
            """.trimIndent()
            var archived = false
            var locked = false
            var reqStatus = "ACCEPTED"
            conn.prepareStatement(sql).use { ps ->
                ps.setString(1, ownerUserId)
                ps.setString(2, peerUserId)
                ps.setLong(3, mutedUntilEpochSec.coerceAtLeast(0L))
                ps.setLong(4, disSec)
                ps.executeQuery().use { rs ->
                    if (rs.next()) {
                        archived = rs.getBoolean("is_archived")
                        locked = rs.getBoolean("is_locked")
                        reqStatus = if (rs.getString("request_status") == "DECLINED") "DECLINED" else "ACCEPTED"
                    }
                }
            }
            ChatSettingsResponse(
                ok = true,
                peerUserId = peerUserId,
                mutedUntilEpochSec = mutedUntilEpochSec.coerceAtLeast(0L),
                disappearingSeconds = disSec,
                peerAllowsScreenshot = allowShot,
                peerAllowsCopy = allowCopy,
                peerAllowsForward = allowForward,
                isArchived = archived,
                isLocked = locked,
                requestStatus = reqStatus
            )
        }
    }

    override suspend fun sendEncryptedMessageWithRls(
        senderUserId: String,
        deviceFpHash: String,
        recipientUserId: String,
        req: SendEncryptedMessageRequest
    ): EncryptedMessageDto? = withUserRls(senderUserId, deviceFpHash) { conn ->
        if (senderUserId == recipientUserId) return@withUserRls null
        val blocked = conn.prepareStatement(
            "SELECT 1 FROM telefam_blocks WHERE (blocker_id = ?::uuid AND blocked_id = ?::uuid) OR (blocker_id = ?::uuid AND blocked_id = ?::uuid)"
        ).use { ps ->
            ps.setString(1, senderUserId)
            ps.setString(2, recipientUserId)
            ps.setString(3, recipientUserId)
            ps.setString(4, senderUserId)
            ps.executeQuery().use { it.next() }
        }
        if (blocked) return@withUserRls null

        val msgId = UUID.randomUUID().toString()
        val disSec = sanitizeDisappearingSecondsServer(req.disappearingSeconds)
        val now = Instant.now().epochSecond
        val exp = if (disSec > 0L) now + disSec else null
        val sql = """
            INSERT INTO telefam_messages (
                message_id, client_msg_id, sender_id, recipient_id,
                ciphertext_b64, ciphertext_type, sender_device_id,
                reply_to_message_id, disappearing_seconds, expires_at, delivery_state
            ) VALUES (?, ?, ?::uuid, ?::uuid, ?, ?, ?, ?, ?, ?, 'SENT')
            RETURNING created_at
        """.trimIndent()
        val createdSec = conn.prepareStatement(sql).use { ps ->
            ps.setString(1, msgId)
            ps.setString(2, req.clientMsgId.ifBlank { msgId })
            ps.setString(3, senderUserId)
            ps.setString(4, recipientUserId)
            ps.setString(5, req.ciphertextB64)
            ps.setInt(6, req.ciphertextType)
            ps.setInt(7, req.senderDeviceId)
            ps.setString(8, req.replyToMessageId)
            ps.setLong(9, disSec)
            ps.setTimestamp(10, exp?.let { Timestamp.from(Instant.ofEpochSecond(it)) })
            ps.executeQuery().use { rs ->
                if (rs.next()) rs.getTimestamp("created_at").toInstant().epochSecond else now
            }
        }
        EncryptedMessageDto(
            messageId = msgId,
            clientMsgId = req.clientMsgId.ifBlank { msgId },
            senderUserId = senderUserId,
            recipientUserId = recipientUserId,
            ciphertextB64 = req.ciphertextB64,
            ciphertextType = req.ciphertextType,
            senderDeviceId = req.senderDeviceId,
            replyToMessageId = req.replyToMessageId,
            disappearingSeconds = disSec,
            expiresAtEpochSec = exp,
            deliveryState = "SENT",
            createdAtEpochSec = createdSec
        )
    }

    override suspend fun listMessagesWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        peerUserId: String,
        beforeEpochSec: Long?,
        limit: Int
    ): Pair<List<EncryptedMessageDto>, Boolean> = withUserRls(viewerUserId, deviceFpHash) { conn ->
        val safeLimit = limit.coerceIn(1, 100)
        val sql = """
            SELECT m.message_id, m.client_msg_id, m.sender_id, m.recipient_id, m.ciphertext_b64, m.ciphertext_type,
                   m.sender_device_id, m.reply_to_message_id, m.disappearing_seconds, m.expires_at, m.delivery_state, m.created_at
            FROM telefam_messages m
            LEFT JOIN telefam_chat_settings cs ON cs.owner_id = ?::uuid AND cs.peer_id = ?::uuid
            WHERE ((m.sender_id = ?::uuid AND m.recipient_id = ?::uuid) OR (m.sender_id = ?::uuid AND m.recipient_id = ?::uuid))
              AND EXTRACT(EPOCH FROM m.created_at) > COALESCE(cs.cleared_before_epoch_sec, 0)
              AND (m.expires_at IS NULL OR m.expires_at > NOW())
              AND (? IS NULL OR m.created_at < ?)
            ORDER BY m.created_at DESC
            LIMIT ?
        """.trimIndent()
        val list = mutableListOf<EncryptedMessageDto>()
        conn.prepareStatement(sql).use { ps ->
            ps.setString(1, viewerUserId)
            ps.setString(2, peerUserId)
            ps.setString(3, viewerUserId)
            ps.setString(4, peerUserId)
            ps.setString(5, peerUserId)
            ps.setString(6, viewerUserId)
            val ts = beforeEpochSec?.let { Timestamp.from(Instant.ofEpochSecond(it)) }
            ps.setTimestamp(7, ts)
            ps.setTimestamp(8, ts)
            ps.setInt(9, safeLimit + 1)
            ps.executeQuery().use { rs ->
                while (rs.next()) {
                    list.add(
                        EncryptedMessageDto(
                            messageId = rs.getString("message_id"),
                            clientMsgId = rs.getString("client_msg_id"),
                            senderUserId = rs.getObject("sender_id").toString(),
                            recipientUserId = rs.getObject("recipient_id").toString(),
                            ciphertextB64 = rs.getString("ciphertext_b64"),
                            ciphertextType = rs.getInt("ciphertext_type"),
                            senderDeviceId = rs.getInt("sender_device_id"),
                            replyToMessageId = rs.getString("reply_to_message_id"),
                            disappearingSeconds = rs.getLong("disappearing_seconds"),
                            expiresAtEpochSec = rs.getTimestamp("expires_at")?.toInstant()?.epochSecond,
                            deliveryState = rs.getString("delivery_state"),
                            createdAtEpochSec = rs.getTimestamp("created_at").toInstant().epochSecond
                        )
                    )
                }
            }
        }
        val hasMore = list.size > safeLimit
        list.take(safeLimit).reversed() to hasMore
    }

    override suspend fun updateReceiptsWithRls(
        viewerUserId: String,
        deviceFpHash: String,
        peerUserId: String,
        messageIds: List<String>,
        targetState: String
    ): Pair<List<String>, Int> = withUserRls(viewerUserId, deviceFpHash) { conn ->
        if (messageIds.isEmpty()) return@withUserRls emptyList<String>() to 0
        val cleanState = if (targetState == "READ") "READ" else "DELIVERED"
        val sql = """
            UPDATE telefam_messages
            SET delivery_state = ?
            WHERE message_id = ANY (?)
              AND recipient_id = ?::uuid
              AND sender_id = ?::uuid
              AND delivery_state <> 'READ'
            RETURNING message_id
        """.trimIndent()
        val updated = mutableListOf<String>()
        conn.prepareStatement(sql).use { ps ->
            ps.setString(1, cleanState)
            ps.setArray(2, conn.createArrayOf("text", messageIds.toTypedArray()))
            ps.setString(3, viewerUserId)
            ps.setString(4, peerUserId)
            ps.executeQuery().use { rs ->
                while (rs.next()) updated.add(rs.getString("message_id"))
            }
        }
        updated to updated.size
    }

    override suspend fun listConversationsWithRls(
        viewerUserId: String,
        deviceFpHash: String
    ): List<ChatConversationSummaryDto> = withUserRls(viewerUserId, deviceFpHash) { conn ->
        val sql = """
            WITH visible_msgs AS (
                SELECT
                    CASE WHEN m.sender_id = ?::uuid THEN m.recipient_id ELSE m.sender_id END AS peer_id,
                    m.message_id, m.client_msg_id, m.sender_id, m.recipient_id, m.ciphertext_b64, m.ciphertext_type,
                    m.sender_device_id, m.reply_to_message_id, m.disappearing_seconds, m.expires_at, m.delivery_state, m.created_at
                FROM telefam_messages m
                LEFT JOIN telefam_chat_settings cs ON cs.owner_id = ?::uuid
                    AND cs.peer_id = (CASE WHEN m.sender_id = ?::uuid THEN m.recipient_id ELSE m.sender_id END)
                WHERE (m.sender_id = ?::uuid OR m.recipient_id = ?::uuid)
                  AND EXTRACT(EPOCH FROM m.created_at) > COALESCE(cs.cleared_before_epoch_sec, 0)
                  AND (m.expires_at IS NULL OR m.expires_at > NOW())
            ),
            latest_per_peer AS (
                SELECT DISTINCT ON (peer_id) *
                FROM visible_msgs
                ORDER BY peer_id, created_at DESC
            )
            SELECT l.*, p.display_name, COALESCE(n.nickname, '') AS nickname, p.username, p.avatar_media_id,
                   COALESCE(cs.muted_until_epoch_sec, 0) AS muted_until_epoch_sec,
                   COALESCE(cs.disappearing_seconds, 0) AS chat_disappear_sec,
                   COALESCE(cs.is_archived, FALSE) AS is_archived,
                   COALESCE(cs.is_locked, FALSE) AS is_locked,
                   COALESCE(cs.request_status, 'NONE') AS request_status,
                   EXISTS(SELECT 1 FROM telefam_follows f WHERE f.follower_id = ?::uuid AND f.target_id = l.peer_id) AS viewer_follows,
                   EXISTS(SELECT 1 FROM visible_msgs vm WHERE vm.peer_id = l.peer_id AND vm.sender_id = ?::uuid) AS viewer_sent,
                   (SELECT COUNT(*) FROM visible_msgs m2 WHERE m2.sender_id = l.peer_id AND m2.recipient_id = ?::uuid AND m2.delivery_state <> 'READ') AS unread_count
            FROM latest_per_peer l
            JOIN telefam_profiles p ON p.user_id = l.peer_id
            LEFT JOIN telefam_nicknames n ON n.owner_id = ?::uuid AND n.target_id = l.peer_id
            LEFT JOIN telefam_chat_settings cs ON cs.owner_id = ?::uuid AND cs.peer_id = l.peer_id
            ORDER BY l.created_at DESC
        """.trimIndent()
        val items = mutableListOf<ChatConversationSummaryDto>()
        conn.prepareStatement(sql).use { ps ->
            for (i in 1..10) ps.setString(i, viewerUserId)
            ps.executeQuery().use { rs ->
                while (rs.next()) {
                    val explicitReq = rs.getString("request_status") ?: "NONE"
                    if (explicitReq == "DECLINED") continue
                    val effectiveReq = when {
                        explicitReq == "ACCEPTED" || rs.getBoolean("viewer_follows") || rs.getBoolean("viewer_sent") -> "ACCEPTED"
                        else -> "PENDING"
                    }
                    val lastMsg = EncryptedMessageDto(
                        messageId = rs.getString("message_id"),
                        clientMsgId = rs.getString("client_msg_id"),
                        senderUserId = rs.getObject("sender_id").toString(),
                        recipientUserId = rs.getObject("recipient_id").toString(),
                        ciphertextB64 = rs.getString("ciphertext_b64"),
                        ciphertextType = rs.getInt("ciphertext_type"),
                        senderDeviceId = rs.getInt("sender_device_id"),
                        replyToMessageId = rs.getString("reply_to_message_id"),
                        disappearingSeconds = rs.getLong("disappearing_seconds"),
                        expiresAtEpochSec = rs.getTimestamp("expires_at")?.toInstant()?.epochSecond,
                        deliveryState = rs.getString("delivery_state"),
                        createdAtEpochSec = rs.getTimestamp("created_at").toInstant().epochSecond
                    )
                    val peerIdStr = rs.getObject("peer_id").toString()
                    val (allowShot, allowCopy, allowForward) = fetchPeerChatPrivacyFlags(peerIdStr)
                    items.add(
                        ChatConversationSummaryDto(
                            peerUserId = peerIdStr,
                            displayName = rs.getString("display_name"),
                            nickname = rs.getString("nickname"),
                            username = rs.getString("username"),
                            avatarMediaId = rs.getString("avatar_media_id"),
                            unreadCount = rs.getInt("unread_count"),
                            mutedUntilEpochSec = rs.getLong("muted_until_epoch_sec"),
                            disappearingSeconds = rs.getLong("chat_disappear_sec"),
                            lastSeenLabel = "last seen recently",
                            peerAllowsScreenshot = allowShot,
                            peerAllowsCopy = allowCopy,
                            peerAllowsForward = allowForward,
                            isArchived = rs.getBoolean("is_archived"),
                            isLocked = rs.getBoolean("is_locked"),
                            requestStatus = effectiveReq,
                            lastMessage = lastMsg
                        )
                    )
                }
            }
        }
        items
    }

    override suspend fun deleteMessageForEveryoneWithRls(
        senderUserId: String,
        deviceFpHash: String,
        peerUserId: String,
        messageId: String
    ): Boolean = withUserRls(senderUserId, deviceFpHash) { conn ->
        val sql = """
            DELETE FROM telefam_messages
            WHERE message_id = ?
              AND sender_id = ?::uuid
              AND recipient_id = ?::uuid
        """.trimIndent()
        conn.prepareStatement(sql).use { ps ->
            ps.setString(1, messageId)
            ps.setString(2, senderUserId)
            ps.setString(3, peerUserId)
            ps.executeUpdate() > 0
        }
    }

    override suspend fun updateChatFolderStateWithRls(
        ownerUserId: String,
        deviceFpHash: String,
        peerUserId: String,
        isArchived: Boolean?,
        isLocked: Boolean?,
        requestStatus: String?
    ): ChatSettingsResponse? {
        if (ownerUserId == peerUserId) return null
        val (allowShot, allowCopy, allowForward) = fetchPeerChatPrivacyFlags(peerUserId)
        val cleanReq = when (requestStatus?.uppercase()) {
            "ACCEPTED" -> "ACCEPTED"
            "DECLINED" -> "DECLINED"
            "NONE" -> "NONE"
            else -> null
        }
        val now = Instant.now().epochSecond
        return withUserRls(ownerUserId, deviceFpHash) { conn ->
            val upsertSql = """
                INSERT INTO telefam_chat_settings (owner_id, peer_id, is_archived, is_locked, request_status, cleared_before_epoch_sec, updated_at)
                VALUES (
                    ?::uuid,
                    ?::uuid,
                    COALESCE(?, FALSE),
                    COALESCE(?, FALSE),
                    COALESCE(?, 'NONE'),
                    CASE WHEN ? = 'DECLINED' THEN ? ELSE 0 END,
                    NOW()
                )
                ON CONFLICT (owner_id, peer_id) DO UPDATE SET
                    is_locked = COALESCE(?, telefam_chat_settings.is_locked),
                    is_archived = CASE
                        WHEN COALESCE(?, telefam_chat_settings.is_locked) = TRUE THEN FALSE
                        ELSE COALESCE(?, telefam_chat_settings.is_archived)
                    END,
                    request_status = COALESCE(?, telefam_chat_settings.request_status),
                    cleared_before_epoch_sec = CASE
                        WHEN ? = 'DECLINED' THEN GREATEST(telefam_chat_settings.cleared_before_epoch_sec, ?)
                        ELSE telefam_chat_settings.cleared_before_epoch_sec
                    END,
                    updated_at = NOW()
                RETURNING muted_until_epoch_sec, disappearing_seconds, is_archived, is_locked, request_status
            """.trimIndent()
            var muted = 0L
            var disappear = 0L
            var archived = false
            var locked = false
            var reqOut = "ACCEPTED"
            conn.prepareStatement(upsertSql).use { ps ->
                ps.setString(1, ownerUserId)
                ps.setString(2, peerUserId)
                if (isArchived != null) ps.setBoolean(3, isArchived) else ps.setNull(3, java.sql.Types.BOOLEAN)
                if (isLocked != null) ps.setBoolean(4, isLocked) else ps.setNull(4, java.sql.Types.BOOLEAN)
                if (cleanReq != null) ps.setString(5, cleanReq) else ps.setNull(5, java.sql.Types.VARCHAR)
                if (cleanReq != null) ps.setString(6, cleanReq) else ps.setNull(6, java.sql.Types.VARCHAR)
                ps.setLong(7, now)
                if (isLocked != null) ps.setBoolean(8, isLocked) else ps.setNull(8, java.sql.Types.BOOLEAN)
                if (isLocked != null) ps.setBoolean(9, isLocked) else ps.setNull(9, java.sql.Types.BOOLEAN)
                if (isArchived != null) ps.setBoolean(10, isArchived) else ps.setNull(10, java.sql.Types.BOOLEAN)
                if (cleanReq != null) ps.setString(11, cleanReq) else ps.setNull(11, java.sql.Types.VARCHAR)
                if (cleanReq != null) ps.setString(12, cleanReq) else ps.setNull(12, java.sql.Types.VARCHAR)
                ps.setLong(13, now)
                ps.executeQuery().use { rs ->
                    if (rs.next()) {
                        muted = rs.getLong("muted_until_epoch_sec")
                        disappear = rs.getLong("disappearing_seconds")
                        archived = rs.getBoolean("is_archived")
                        locked = rs.getBoolean("is_locked")
                        reqOut = if (rs.getString("request_status") == "DECLINED") "DECLINED" else "ACCEPTED"
                    }
                }
            }
            ChatSettingsResponse(
                ok = true,
                peerUserId = peerUserId,
                mutedUntilEpochSec = muted,
                disappearingSeconds = disappear,
                peerAllowsScreenshot = allowShot,
                peerAllowsCopy = allowCopy,
                peerAllowsForward = allowForward,
                isArchived = archived,
                isLocked = locked,
                requestStatus = reqOut
            )
        }
    }

    override suspend fun resetLockedChatsWithRls(
        ownerUserId: String,
        deviceFpHash: String
    ): Int = withUserRls(ownerUserId, deviceFpHash) { conn ->
        val now = Instant.now().epochSecond
        val clearedCount = conn.prepareStatement(
            """
            UPDATE telefam_chat_settings
            SET is_locked = FALSE,
                is_archived = FALSE,
                cleared_before_epoch_sec = GREATEST(cleared_before_epoch_sec, ?),
                updated_at = NOW()
            WHERE owner_id = ?::uuid AND is_locked = TRUE
            """.trimIndent()
        ).use { ps ->
            ps.setLong(1, now)
            ps.setString(2, ownerUserId)
            ps.executeUpdate()
        }
        clearedCount
    }
}

private fun sanitizeDisappearingSecondsServer(raw: Long): Long = when (raw) {
    86400L, 604800L, 2592000L -> raw
    else -> 0L
}
