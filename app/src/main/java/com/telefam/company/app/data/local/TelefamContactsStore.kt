package com.telefam.company.app.data.local

import android.content.Context
import android.util.Base64
import com.telefam.company.app.BuildConfig
import com.telefam.company.app.media.TelefamImageSanitizer
import com.telefam.company.app.nativecore.TelefamNativeEngine
import com.telefam.company.app.network.RemoteContactSummaryDto
import com.telefam.company.app.network.RemotePublicUserProfileDto
import com.telefam.company.app.network.TelefamAuthApiClient
import com.telefam.company.app.sync.ProfileSyncWorker
import com.telefam.company.app.ui.auth.DefaultCountries
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class ContactRelationship {
    FOLLOW,
    FOLLOW_BACK,
    FOLLOWING,
    FRIENDS;

    companion object {
        fun fromRaw(raw: String): ContactRelationship =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: FOLLOW

        fun compute(isFollowing: Boolean, followsYou: Boolean): ContactRelationship = when {
            isFollowing && followsYou -> FRIENDS
            isFollowing -> FOLLOWING
            followsYou -> FOLLOW_BACK
            else -> FOLLOW
        }
    }
}

enum class ContactsFilterTab {
    ALL,
    SUGGESTIONS,
    FOLLOWERS,
    FOLLOWING
}

data class TelefamContact(
    val userId: String,
    val displayName: String,
    val nickname: String = "",
    val username: String,
    val bio: String = "",
    val countryCode: String = "KE",
    val gender: String = "UNSPECIFIED",
    val avatarMediaId: String? = null,
    val avatarLocalFile: String = "",
    val backgroundMediaIds: List<String> = emptyList(),
    val backgroundLocalFiles: List<String> = emptyList(),
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val subscribersCount: Long = 0L,
    val relationship: ContactRelationship = ContactRelationship.FOLLOW,
    val isFollowing: Boolean = false,
    val followsYou: Boolean = false,
    val isSubscriber: Boolean = false,
    val avatarTone: Int = 1,
    val debugBackgroundCount: Int = 0,
    val updatedAtEpochSec: Long = 0L
) {
    val effectiveName: String get() = nickname.ifBlank { displayName }

    val avatarInitials: String
        get() {
            val clean = displayName.trim()
            if (clean.isEmpty()) return "TF"
            val letters = buildString {
                var i = 0
                while (i < clean.length && length < 2) {
                    val cp = clean.codePointAt(i)
                    if (Character.isLetterOrDigit(cp)) {
                        appendCodePoint(Character.toUpperCase(cp))
                    }
                    i += Character.charCount(cp)
                }
            }
            return letters.ifEmpty { "TF" }
        }
}

sealed class ContactActionOutcome {
    data class Success(val message: String? = null) : ContactActionOutcome()
    data class Error(val message: String) : ContactActionOutcome()
}

@Serializable
private data class DebugSimContactRow(
    val userId: String,
    val displayName: String,
    val username: String,
    val bio: String = "",
    val countryCode: String = "KE",
    val gender: String = "UNSPECIFIED",
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val subscribersCount: Long = 0L,
    val isFollowing: Boolean = false,
    val followsYou: Boolean = false,
    val isSubscriber: Boolean = false,
    val avatarTone: Int = 1,
    val backgroundCount: Int = 0
)

@Serializable
private data class QueuedContactOpBody(
    val isFollow: Boolean = true,
    val riskHint: Int = 0,
    val nickname: String = "",
    val reason: String = "",
    val details: String = ""
)

class TelefamContactsStore(
    context: Context,
    private val apiClient: TelefamAuthApiClient
) {
    private val appContext = context.applicationContext
    private val dao = TelefamDatabase.getInstance(appContext).contactsDao()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val countryNameByIso: Map<String, String> = DefaultCountries.associate {
        it.iso2.uppercase() to it.name.lowercase()
    }

    fun observeActiveContacts(ownerUserId: String): Flow<List<TelefamContact>> {
        return dao.observeActiveContacts(ownerUserId).map { list ->
            list.mapNotNull { decryptEntityToModel(ownerUserId, it) }
                .sortedBy { it.displayName.lowercase() }
        }
    }

    fun observeContact(ownerUserId: String, targetUserId: String): Flow<TelefamContact?> {
        return dao.observeContact(ownerUserId, targetUserId).map { entity ->
            if (entity == null || entity.isBlocked) null
            else decryptEntityToModel(ownerUserId, entity)
        }
    }

    suspend fun getCachedContacts(ownerUserId: String): List<TelefamContact> = withContext(Dispatchers.IO) {
        dao.getActiveContacts(ownerUserId)
            .mapNotNull { decryptEntityToModel(ownerUserId, it) }
            .sortedBy { it.displayName.lowercase() }
    }

    suspend fun seedDebugDirectoryIfNeeded(ownerUserId: String) = withContext(Dispatchers.IO) {
        if (ownerUserId.isBlank() || apiClient.isConfigured()) return@withContext
        if (!BuildConfig.DEBUG || !TelefamNativeEngine.nativeIsSimulationAvailable()) return@withContext
        val existing = dao.getActiveContacts(ownerUserId)
        if (existing.isNotEmpty()) return@withContext

        val rawJson = TelefamNativeEngine.nativeDebugGetSimulatedDirectoryJson()
        val rows = runCatching { json.decodeFromString<List<DebugSimContactRow>>(rawJson) }
            .getOrDefault(emptyList())
        val nowSec = System.currentTimeMillis() / 1000L
        val entities = rows.mapNotNull { row ->
            val rel = ContactRelationship.compute(row.isFollowing, row.followsYou)
            val payload = CachedContactPayload(
                userId = row.userId,
                displayName = row.displayName,
                nickname = "",
                username = row.username,
                bio = row.bio,
                countryCode = row.countryCode,
                gender = row.gender,
                avatarMediaId = null,
                backgroundMediaIds = if (row.backgroundCount > 0) {
                    (1..row.backgroundCount).map { "dbg_bg_${row.userId}_$it" }
                } else emptyList(),
                followersCount = row.followersCount,
                followingCount = row.followingCount,
                subscribersCount = row.subscribersCount,
                relationship = rel.name,
                isFollowing = row.isFollowing,
                followsYou = row.followsYou,
                isBlocked = false,
                updatedAtEpochSec = nowSec
            )
            encryptPayloadToEntity(
                ownerUserId = ownerUserId,
                payload = payload,
                avatarLocalFile = "",
                backgroundLocalFiles = emptyList()
            )
        }
        if (entities.isNotEmpty()) {
            dao.upsertContacts(entities)
        }
    }

    suspend fun fetchContactsPage(
        ownerUserId: String,
        accessToken: String,
        tab: ContactsFilterTab,
        rawQuery: String,
        offset: Int,
        limit: Int
    ): Pair<List<TelefamContact>, Boolean> = withContext(Dispatchers.IO) {
        val cleanQ = TelefamNativeEngine.nativeSanitizeSearchQuery(rawQuery)
        if (apiClient.isConfigured() && accessToken.isNotBlank()) {
            val remote = apiClient.listContacts(
                accessToken = accessToken,
                tab = tab.name,
                query = cleanQ,
                offset = offset,
                limit = limit
            )
            if (remote != null && remote.ok) {
                val cachedList = remote.items.map { dto ->
                    cacheSummaryDto(ownerUserId, accessToken, dto)
                }
                return@withContext cachedList to remote.hasMore
            }
        } else {
            seedDebugDirectoryIfNeeded(ownerUserId)
        }

        val all = getCachedContacts(ownerUserId)
        val filtered = filterContactsLocal(all, tab, cleanQ)
        val safeOffset = offset.coerceAtLeast(0)
        val slice = filtered.drop(safeOffset).take(limit)
        val hasMore = safeOffset + slice.size < filtered.size
        slice to hasMore
    }

    fun filterContactsLocal(
        all: List<TelefamContact>,
        tab: ContactsFilterTab,
        rawQuery: String
    ): List<TelefamContact> {
        val q = TelefamNativeEngine.nativeSanitizeSearchQuery(rawQuery).trim().lowercase()
        val qNoAt = q.removePrefix("@")
        return all
            .asSequence()
            .filter { c ->
                when (tab) {
                    ContactsFilterTab.ALL -> true
                    ContactsFilterTab.SUGGESTIONS -> !c.isFollowing
                    ContactsFilterTab.FOLLOWERS -> c.followsYou
                    ContactsFilterTab.FOLLOWING -> c.isFollowing
                }
            }
            .filter { c ->
                if (q.isEmpty()) true
                else {
                    val countryFull = countryNameByIso[c.countryCode.uppercase()].orEmpty()
                    c.displayName.lowercase().contains(q) ||
                        c.nickname.lowercase().contains(q) ||
                        c.username.lowercase().contains(q) ||
                        c.username.lowercase().removePrefix("@").contains(qNoAt) ||
                        c.countryCode.lowercase().contains(q) ||
                        countryFull.contains(q)
                }
            }
            .sortedBy { it.displayName.lowercase() }
            .toList()
    }

    suspend fun refreshPublicProfile(
        ownerUserId: String,
        targetUserId: String,
        accessToken: String
    ): TelefamContact? = withContext(Dispatchers.IO) {
        if (apiClient.isConfigured() && accessToken.isNotBlank()) {
            val resp = apiClient.getPublicProfile(accessToken, targetUserId)
            if (resp != null && resp.ok && resp.profile != null) {
                return@withContext cachePublicProfileDto(ownerUserId, accessToken, resp.profile)
            }
        }
        dao.getContact(ownerUserId, targetUserId)?.let { entity ->
            if (entity.isBlocked) null else decryptEntityToModel(ownerUserId, entity)
        }
    }

    suspend fun toggleFollowOfflineFirst(
        ownerUserId: String,
        targetUserId: String,
        shouldFollow: Boolean,
        accessToken: String
    ): ContactActionOutcome = withContext(Dispatchers.IO) {
        val nowSec = System.currentTimeMillis() / 1000L
        val retryWait = TelefamNativeEngine.nativeCheckAndRecordFollowAction(targetUserId, shouldFollow, nowSec)
        if (retryWait > 0L) {
            return@withContext ContactActionOutcome.Error(
                TelefamNativeEngine.nativeSanitizeContactError(429, "RATE_LIMITED")
            )
        }

        val entity = dao.getContact(ownerUserId, targetUserId)
            ?: return@withContext ContactActionOutcome.Error(TelefamNativeEngine.nativeSanitizeContactError(404, ""))
        val current = decryptPayload(ownerUserId, entity)
            ?: return@withContext ContactActionOutcome.Error(TelefamNativeEngine.nativeSanitizeContactError(500, ""))

        if (current.isFollowing == shouldFollow) {
            return@withContext ContactActionOutcome.Success()
        }

        val delta = if (shouldFollow) 1L else -1L
        val nextRel = ContactRelationship.compute(shouldFollow, current.followsYou)
        val optimistic = current.copy(
            isFollowing = shouldFollow,
            relationship = nextRel.name,
            followersCount = (current.followersCount + delta).coerceAtLeast(0L),
            updatedAtEpochSec = nowSec
        )
        persistContact(
            ownerUserId = ownerUserId,
            payload = optimistic,
            avatarLocalFile = entity.avatarLocalFile,
            backgroundLocalFiles = decodeList(entity.backgroundLocalFilesJson)
        )

        val riskHint = TelefamNativeEngine.nativeGetClientBotRiskSignal(nowSec)
        val opBody = json.encodeToString(QueuedContactOpBody(isFollow = shouldFollow, riskHint = riskHint))
        dao.deletePendingOpsForTarget(ownerUserId, targetUserId, listOf("FOLLOW", "UNFOLLOW"))
        val opId = enqueueEncryptedOp(
            ownerUserId = ownerUserId,
            targetUserId = targetUserId,
            opType = if (shouldFollow) "FOLLOW" else "UNFOLLOW",
            plainJson = opBody,
            nowSec = nowSec
        )

        if (apiClient.isConfigured() && accessToken.isNotBlank()) {
            val (status, resp) = if (shouldFollow) {
                apiClient.followUser(accessToken, targetUserId, riskHint)
            } else {
                apiClient.unfollowUser(accessToken, targetUserId, riskHint)
            }
            if (status in 200..299 && resp != null && resp.ok) {
                if (opId > 0L) dao.deleteContactOp(opId)
                val synced = optimistic.copy(
                    isFollowing = resp.isFollowing,
                    followsYou = resp.followsYou,
                    relationship = resp.relationship,
                    followersCount = resp.followersCount,
                    followingCount = resp.followingCount,
                    updatedAtEpochSec = System.currentTimeMillis() / 1000L
                )
                persistContact(
                    ownerUserId = ownerUserId,
                    payload = synced,
                    avatarLocalFile = entity.avatarLocalFile,
                    backgroundLocalFiles = decodeList(entity.backgroundLocalFilesJson)
                )
                return@withContext ContactActionOutcome.Success()
            } else if (status == 429) {
                // Server rate limit / bot detection blocked the action: revert optimistic state cleanly
                if (opId > 0L) dao.deleteContactOp(opId)
                persistContact(
                    ownerUserId = ownerUserId,
                    payload = current,
                    avatarLocalFile = entity.avatarLocalFile,
                    backgroundLocalFiles = decodeList(entity.backgroundLocalFilesJson)
                )
                return@withContext ContactActionOutcome.Error(
                    TelefamNativeEngine.nativeSanitizeContactError(429, "RATE_LIMITED")
                )
            } else {
                // Offline / transient network failure: stay optimistic offline & retry via WorkManager
                ProfileSyncWorker.schedule(appContext)
                return@withContext ContactActionOutcome.Success()
            }
        } else {
            // Debug offline simulation or disconnected state
            if (!BuildConfig.DEBUG) {
                ProfileSyncWorker.schedule(appContext)
            } else {
                if (opId > 0L) dao.deleteContactOp(opId)
            }
            return@withContext ContactActionOutcome.Success()
        }
    }

    suspend fun setNicknameOfflineFirst(
        ownerUserId: String,
        targetUserId: String,
        rawNickname: String,
        accessToken: String
    ): ContactActionOutcome = withContext(Dispatchers.IO) {
        val cleanNick = TelefamNativeEngine.nativeSanitizeNickname(rawNickname)
        val entity = dao.getContact(ownerUserId, targetUserId)
            ?: return@withContext ContactActionOutcome.Error(TelefamNativeEngine.nativeSanitizeContactError(404, ""))
        val current = decryptPayload(ownerUserId, entity)
            ?: return@withContext ContactActionOutcome.Error(TelefamNativeEngine.nativeSanitizeContactError(500, ""))
        val nowSec = System.currentTimeMillis() / 1000L

        val updated = current.copy(nickname = cleanNick, updatedAtEpochSec = nowSec)
        persistContact(
            ownerUserId = ownerUserId,
            payload = updated,
            avatarLocalFile = entity.avatarLocalFile,
            backgroundLocalFiles = decodeList(entity.backgroundLocalFilesJson)
        )

        val opBody = json.encodeToString(QueuedContactOpBody(nickname = cleanNick))
        dao.deletePendingOpsForTarget(ownerUserId, targetUserId, listOf("SET_NICKNAME"))
        enqueueEncryptedOp(ownerUserId, targetUserId, "SET_NICKNAME", opBody, nowSec)
        ProfileSyncWorker.schedule(appContext)
        flushPendingContactOps(ownerUserId, accessToken)
        ContactActionOutcome.Success()
    }

    suspend fun blockUserOfflineFirst(
        ownerUserId: String,
        targetUserId: String,
        accessToken: String
    ): ContactActionOutcome = withContext(Dispatchers.IO) {
        val entity = dao.getContact(ownerUserId, targetUserId) ?: return@withContext ContactActionOutcome.Success()
        val current = decryptPayload(ownerUserId, entity) ?: return@withContext ContactActionOutcome.Success()
        val nowSec = System.currentTimeMillis() / 1000L

        val updated = current.copy(
            isBlocked = true,
            isFollowing = false,
            followsYou = false,
            relationship = ContactRelationship.FOLLOW.name,
            updatedAtEpochSec = nowSec
        )
        persistContact(
            ownerUserId = ownerUserId,
            payload = updated,
            avatarLocalFile = entity.avatarLocalFile,
            backgroundLocalFiles = decodeList(entity.backgroundLocalFilesJson)
        )

        dao.deletePendingOpsForTarget(ownerUserId, targetUserId, listOf("FOLLOW", "UNFOLLOW", "BLOCK"))
        enqueueEncryptedOp(ownerUserId, targetUserId, "BLOCK", json.encodeToString(QueuedContactOpBody()), nowSec)
        ProfileSyncWorker.schedule(appContext)
        flushPendingContactOps(ownerUserId, accessToken)
        ContactActionOutcome.Success()
    }

    suspend fun submitReportOfflineFirst(
        ownerUserId: String,
        targetUserId: String,
        rawReason: String,
        rawDetails: String,
        accessToken: String
    ): ContactActionOutcome = withContext(Dispatchers.IO) {
        val cleanReason = TelefamNativeEngine.nativeSanitizeReportReason(rawReason)
        val cleanDetails = TelefamNativeEngine.nativeSanitizeReportDetails(rawDetails)
        val nowSec = System.currentTimeMillis() / 1000L

        val opBody = json.encodeToString(QueuedContactOpBody(reason = cleanReason, details = cleanDetails))
        enqueueEncryptedOp(ownerUserId, targetUserId, "REPORT", opBody, nowSec)
        ProfileSyncWorker.schedule(appContext)
        flushPendingContactOps(ownerUserId, accessToken)
        ContactActionOutcome.Success()
    }

    suspend fun fetchContactEdgeList(
        ownerUserId: String,
        targetUserId: String,
        edgePath: String,
        accessToken: String
    ): List<TelefamContact> = withContext(Dispatchers.IO) {
        if (apiClient.isConfigured() && accessToken.isNotBlank()) {
            val resp = apiClient.listContactEdge(accessToken, targetUserId, edgePath)
            if (resp != null && resp.ok) {
                return@withContext resp.items.map { cacheSummaryDto(ownerUserId, accessToken, it) }
            }
        }
        val cachedAll = getCachedContacts(ownerUserId)
        val target = cachedAll.firstOrNull { it.userId == targetUserId }
        when (edgePath) {
            "followers" -> cachedAll.filter { it.isFollowing }.take((target?.followersCount ?: 0L).toInt().coerceAtLeast(0))
            "following" -> cachedAll.filter { it.followsYou }.take((target?.followingCount ?: 0L).toInt().coerceAtLeast(0))
            "subscribers" -> cachedAll.filter { it.isSubscriber }.take((target?.subscribersCount ?: 0L).toInt().coerceAtLeast(0))
            else -> emptyList()
        }
    }

    suspend fun flushPendingContactOps(ownerUserId: String, accessToken: String): Boolean = withContext(Dispatchers.IO) {
        val ops = dao.getPendingContactOps(ownerUserId)
        if (ops.isEmpty()) return@withContext true

        if (!apiClient.isConfigured()) {
            if (BuildConfig.DEBUG && TelefamNativeEngine.nativeIsSimulationAvailable()) {
                dao.deleteAllContactOpsForOwner(ownerUserId)
                return@withContext true
            }
            return@withContext false
        }
        if (accessToken.isBlank()) return@withContext false

        var allOk = true
        for (op in ops) {
            val plain = decryptOpPayload(ownerUserId, op.opType, op.encryptedPayload)
            if (plain == null) {
                dao.deleteContactOp(op.id)
                continue
            }
            val body = runCatching { json.decodeFromString<QueuedContactOpBody>(plain) }.getOrNull()
            if (body == null) {
                dao.deleteContactOp(op.id)
                continue
            }

            val (status, shouldDrop) = when (op.opType) {
                "FOLLOW" -> {
                    val (s, resp) = apiClient.followUser(accessToken, op.targetUserId, body.riskHint)
                    if (s in 200..299 && resp != null && resp.ok) {
                        applyRemoteFollowUpdate(ownerUserId, op.targetUserId, resp.isFollowing, resp.followsYou, resp.relationship, resp.followersCount, resp.followingCount)
                        s to true
                    } else s to (s == 429 || (s in 400..499 && s != 401))
                }
                "UNFOLLOW" -> {
                    val (s, resp) = apiClient.unfollowUser(accessToken, op.targetUserId, body.riskHint)
                    if (s in 200..299 && resp != null && resp.ok) {
                        applyRemoteFollowUpdate(ownerUserId, op.targetUserId, resp.isFollowing, resp.followsYou, resp.relationship, resp.followersCount, resp.followingCount)
                        s to true
                    } else s to (s == 429 || (s in 400..499 && s != 401))
                }
                "SET_NICKNAME" -> {
                    val (s, resp) = apiClient.setNickname(accessToken, op.targetUserId, body.nickname)
                    if (s in 200..299 && resp?.profile != null) {
                        cachePublicProfileDto(ownerUserId, accessToken, resp.profile)
                        s to true
                    } else s to (s in 400..499 && s != 401 && s != 429)
                }
                "BLOCK" -> {
                    val (s, _) = apiClient.blockUser(accessToken, op.targetUserId)
                    s to (s in 200..299 || (s in 400..499 && s != 401 && s != 429))
                }
                "REPORT" -> {
                    val (s, _) = apiClient.submitReport(accessToken, op.targetUserId, body.reason, body.details)
                    s to (s in 200..299 || (s in 400..499 && s != 401 && s != 429))
                }
                else -> 200 to true
            }

            if (shouldDrop || status in 200..299) {
                dao.deleteContactOp(op.id)
            } else {
                dao.incrementContactOpRetry(op.id)
                allOk = false
                break
            }
        }
        allOk
    }

    suspend fun clearOwnerContactsCache(ownerUserId: String) = withContext(Dispatchers.IO) {
        dao.deleteAllContactOpsForOwner(ownerUserId)
        dao.deleteAllContactsForOwner(ownerUserId)
    }

    private suspend fun applyRemoteFollowUpdate(
        ownerUserId: String,
        targetUserId: String,
        isFollowing: Boolean,
        followsYou: Boolean,
        relationship: String,
        followersCount: Long,
        followingCount: Long
    ) {
        val entity = dao.getContact(ownerUserId, targetUserId) ?: return
        val current = decryptPayload(ownerUserId, entity) ?: return
        val updated = current.copy(
            isFollowing = isFollowing,
            followsYou = followsYou,
            relationship = relationship,
            followersCount = followersCount,
            followingCount = followingCount,
            updatedAtEpochSec = System.currentTimeMillis() / 1000L
        )
        persistContact(
            ownerUserId = ownerUserId,
            payload = updated,
            avatarLocalFile = entity.avatarLocalFile,
            backgroundLocalFiles = decodeList(entity.backgroundLocalFilesJson)
        )
    }

    private suspend fun cacheSummaryDto(
        ownerUserId: String,
        accessToken: String,
        dto: RemoteContactSummaryDto
    ): TelefamContact {
        val existing = dao.getContact(ownerUserId, dto.userId)
        val existingPayload = existing?.let { decryptPayload(ownerUserId, it) }
        val avatarLocal = resolveRemoteAvatarFile(ownerUserId, accessToken, dto.avatarMediaId, existing?.avatarLocalFile.orEmpty())
        val existingBgFiles = existing?.let { decodeList(it.backgroundLocalFilesJson) } ?: emptyList()

        val payload = CachedContactPayload(
            userId = dto.userId,
            displayName = TelefamNativeEngine.nativeSanitizeDisplayName(dto.displayName),
            nickname = TelefamNativeEngine.nativeSanitizeNickname(dto.nickname),
            username = TelefamNativeEngine.nativeSanitizeUsername(dto.username),
            bio = existingPayload?.bio.orEmpty(),
            countryCode = TelefamNativeEngine.nativeSanitizeCountryCode(dto.countryCode),
            gender = existingPayload?.gender ?: "UNSPECIFIED",
            avatarMediaId = dto.avatarMediaId,
            backgroundMediaIds = existingPayload?.backgroundMediaIds ?: emptyList(),
            followersCount = dto.followersCount,
            followingCount = dto.followingCount,
            subscribersCount = dto.subscribersCount,
            relationship = dto.relationship,
            isFollowing = dto.isFollowing,
            followsYou = dto.followsYou,
            isBlocked = false,
            updatedAtEpochSec = System.currentTimeMillis() / 1000L
        )
        persistContact(ownerUserId, payload, avatarLocal, existingBgFiles)
        return payloadToModel(payload, avatarLocal, existingBgFiles)
    }

    private suspend fun cachePublicProfileDto(
        ownerUserId: String,
        accessToken: String,
        dto: RemotePublicUserProfileDto
    ): TelefamContact {
        val existing = dao.getContact(ownerUserId, dto.userId)
        val avatarLocal = resolveRemoteAvatarFile(ownerUserId, accessToken, dto.avatarMediaId, existing?.avatarLocalFile.orEmpty())
        val currentBgFiles = existing?.let { decodeList(it.backgroundLocalFilesJson) } ?: emptyList()
        val nextBgFiles = mutableListOf<String>()
        for (bgId in dto.backgroundMediaIds.take(5)) {
            val match = currentBgFiles.firstOrNull { it.startsWith(bgId) }
            if (match != null) {
                nextBgFiles.add(match)
            } else {
                val downloaded = apiClient.downloadMediaBytes(accessToken, bgId)
                val saved = if (downloaded != null) {
                    TelefamImageSanitizer.saveRemoteMediaEncrypted(appContext, ownerUserId, bgId, downloaded)
                } else null
                if (saved != null) nextBgFiles.add(saved)
            }
        }

        val payload = CachedContactPayload(
            userId = dto.userId,
            displayName = TelefamNativeEngine.nativeSanitizeDisplayName(dto.displayName),
            nickname = TelefamNativeEngine.nativeSanitizeNickname(dto.nickname),
            username = TelefamNativeEngine.nativeSanitizeUsername(dto.username),
            bio = TelefamNativeEngine.nativeSanitizeBio(dto.bio),
            countryCode = TelefamNativeEngine.nativeSanitizeCountryCode(dto.countryCode),
            gender = TelefamNativeEngine.nativeSanitizeGender(dto.gender),
            avatarMediaId = dto.avatarMediaId,
            backgroundMediaIds = dto.backgroundMediaIds.take(5),
            followersCount = dto.followersCount,
            followingCount = dto.followingCount,
            subscribersCount = dto.subscribersCount,
            relationship = dto.relationship,
            isFollowing = dto.isFollowing,
            followsYou = dto.followsYou,
            isBlocked = dto.isBlocked,
            updatedAtEpochSec = System.currentTimeMillis() / 1000L
        )
        persistContact(ownerUserId, payload, avatarLocal, nextBgFiles)
        return payloadToModel(payload, avatarLocal, nextBgFiles)
    }

    private suspend fun resolveRemoteAvatarFile(
        ownerUserId: String,
        accessToken: String,
        remoteAvatarId: String?,
        existingLocal: String
    ): String {
        if (remoteAvatarId.isNullOrBlank()) return ""
        if (existingLocal.startsWith(remoteAvatarId)) return existingLocal
        val downloaded = apiClient.downloadMediaBytes(accessToken, remoteAvatarId) ?: return existingLocal
        return TelefamImageSanitizer.saveRemoteMediaEncrypted(appContext, ownerUserId, remoteAvatarId, downloaded)
            ?: existingLocal
    }

    private suspend fun persistContact(
        ownerUserId: String,
        payload: CachedContactPayload,
        avatarLocalFile: String,
        backgroundLocalFiles: List<String>
    ) {
        val entity = encryptPayloadToEntity(ownerUserId, payload, avatarLocalFile, backgroundLocalFiles) ?: return
        dao.upsertContact(entity)
    }

    private fun encryptPayloadToEntity(
        ownerUserId: String,
        payload: CachedContactPayload,
        avatarLocalFile: String,
        backgroundLocalFiles: List<String>
    ): CachedContactEntity? {
        val raw = json.encodeToString(payload).toByteArray(Charsets.UTF_8)
        val enc = TelefamNativeEngine.nativeEncryptBlob("contact:$ownerUserId:${payload.userId}", raw) ?: return null
        return CachedContactEntity(
            ownerUserId = ownerUserId,
            targetUserId = payload.userId,
            encryptedJsonPayload = Base64.encodeToString(enc, Base64.NO_WRAP),
            avatarLocalFile = avatarLocalFile,
            backgroundLocalFilesJson = json.encodeToString(backgroundLocalFiles),
            isBlocked = payload.isBlocked,
            updatedAtEpochSec = payload.updatedAtEpochSec
        )
    }

    private fun decryptPayload(ownerUserId: String, entity: CachedContactEntity): CachedContactPayload? {
        val enc = runCatching { Base64.decode(entity.encryptedJsonPayload, Base64.NO_WRAP) }.getOrNull() ?: return null
        val plain = TelefamNativeEngine.nativeDecryptBlob("contact:$ownerUserId:${entity.targetUserId}", enc) ?: return null
        return runCatching { json.decodeFromString<CachedContactPayload>(String(plain, Charsets.UTF_8)) }.getOrNull()
    }

    private fun decryptEntityToModel(ownerUserId: String, entity: CachedContactEntity): TelefamContact? {
        val p = decryptPayload(ownerUserId, entity) ?: return null
        return payloadToModel(p, entity.avatarLocalFile, decodeList(entity.backgroundLocalFilesJson))
    }

    private fun payloadToModel(
        p: CachedContactPayload,
        avatarLocalFile: String,
        backgroundLocalFiles: List<String>
    ): TelefamContact {
        val tone = ((p.userId.hashCode() and 0x7FFFFFFF) % 4) + 1
        return TelefamContact(
            userId = p.userId,
            displayName = p.displayName,
            nickname = p.nickname,
            username = p.username,
            bio = p.bio,
            countryCode = p.countryCode,
            gender = p.gender,
            avatarMediaId = p.avatarMediaId,
            avatarLocalFile = avatarLocalFile,
            backgroundMediaIds = p.backgroundMediaIds,
            backgroundLocalFiles = backgroundLocalFiles,
            followersCount = p.followersCount,
            followingCount = p.followingCount,
            subscribersCount = p.subscribersCount,
            relationship = ContactRelationship.fromRaw(p.relationship),
            isFollowing = p.isFollowing,
            followsYou = p.followsYou,
            isSubscriber = p.subscribersCount > 0L,
            avatarTone = tone,
            debugBackgroundCount = p.backgroundMediaIds.size,
            updatedAtEpochSec = p.updatedAtEpochSec
        )
    }

    private suspend fun enqueueEncryptedOp(
        ownerUserId: String,
        targetUserId: String,
        opType: String,
        plainJson: String,
        nowSec: Long
    ): Long {
        val enc = TelefamNativeEngine.nativeEncryptBlob("contact_op:$ownerUserId:$opType", plainJson.toByteArray(Charsets.UTF_8))
            ?: return -1L
        return dao.enqueueContactOp(
            PendingContactOpEntity(
                ownerUserId = ownerUserId,
                targetUserId = targetUserId,
                opType = opType,
                encryptedPayload = Base64.encodeToString(enc, Base64.NO_WRAP),
                createdAtEpochSec = nowSec
            )
        )
    }

    private fun decryptOpPayload(ownerUserId: String, opType: String, encB64: String): String? {
        val enc = runCatching { Base64.decode(encB64, Base64.NO_WRAP) }.getOrNull() ?: return null
        val plain = TelefamNativeEngine.nativeDecryptBlob("contact_op:$ownerUserId:$opType", enc) ?: return null
        return String(plain, Charsets.UTF_8)
    }

    private fun decodeList(raw: String): List<String> =
        runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
}
