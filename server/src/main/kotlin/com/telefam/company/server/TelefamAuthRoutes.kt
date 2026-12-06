package com.telefam.company.server

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.principal
import io.ktor.server.plugins.origin
import io.ktor.server.plugins.ratelimit.RateLimitName
import io.ktor.server.plugins.ratelimit.rateLimit
import io.ktor.server.request.header
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import io.ktor.server.websocket.DefaultWebSocketServerSession
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.Instant
import java.util.Base64
import java.util.Date
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet

class TelefamAuthService(
    private val config: TelefamServerConfig,
    private val crypto: TelefamServerCrypto,
    private val rateLimiter: TelefamServerRateLimiter,
    private val repository: TelefamRlsRepository,
    private val httpClient: HttpClient = HttpClient(OkHttp),
    private val mediaSanitizer: TelefamMediaSanitizer = TelefamMediaSanitizer(),
    private val botRiskEngine: TelefamBotRiskEngine = TelefamBotRiskEngine(repository)
) {
    private val jwtAlgorithm = Algorithm.HMAC256(config.jwtSecret)
    private val json = Json { ignoreUnknownKeys = true }

    fun issueSessionTokens(
        user: StoredUser,
        deviceFpHash: String,
        ipFpHash: String,
        familyId: String = UUID.randomUUID().toString()
    ): Triple<String, String, Long> {
        val now = Instant.now().epochSecond
        val accessExpiry = now + 900L // 15 min access token
        val sessionId = UUID.randomUUID().toString()

        val accessToken = JWT.create()
            .withIssuer(config.jwtIssuer)
            .withAudience(config.jwtAudience)
            .withSubject(user.userId)
            .withClaim("sid", sessionId)
            .withClaim("dfp", deviceFpHash)
            .withClaim("ch", user.channel.name)
            .withIssuedAt(Date.from(Instant.ofEpochSecond(now)))
            .withExpiresAt(Date.from(Instant.ofEpochSecond(accessExpiry)))
            .sign(jwtAlgorithm)

        val refreshToken = crypto.generateSecureToken(48)
        return Triple(accessToken, refreshToken, accessExpiry)
    }

    suspend fun verifyGoogleIdToken(idToken: String): Pair<String, String>? {
        if (idToken.isBlank() || idToken.length > 4096) return null
        val resp = httpClient.get("https://oauth2.googleapis.com/tokeninfo") {
            url { parameters.append("id_token", idToken) }
        }
        if (resp.status != HttpStatusCode.OK) return null
        val obj = json.parseToJsonElement(resp.bodyAsText()).jsonObject
        val aud = obj["aud"]?.jsonPrimitive?.content ?: return null
        val iss = obj["iss"]?.jsonPrimitive?.content ?: return null
        val sub = obj["sub"]?.jsonPrimitive?.content ?: return null
        val email = obj["email"]?.jsonPrimitive?.content ?: return null
        val emailVerified = obj["email_verified"]?.jsonPrimitive?.content == "true"

        if (!emailVerified) return null
        if (iss != "accounts.google.com" && iss != "https://accounts.google.com") return null
        if (config.googleClientId.isNotBlank() && aud != config.googleClientId) return null
        return sub to email.lowercase()
    }

    fun normalizeIdentifier(channel: AuthChannel, raw: String): String? {
        val trimmed = raw.trim()
        return when (channel) {
            AuthChannel.PHONE -> {
                val digits = trimmed.filter { it.isDigit() }
                if (digits.length in 8..15) "+$digits" else null
            }
            AuthChannel.EMAIL, AuthChannel.GOOGLE -> {
                val lower = trimmed.lowercase()
                val emailRegex = Regex("^[a-z0-9._%+-]+@[a-z0-9.-]+\\.[a-z]{2,}$")
                if (lower.length <= 254 && emailRegex.matches(lower)) lower else null
            }
        }
    }

    fun serverIpFingerprint(call: ApplicationCall, clientIpFp: String): String {
        val remoteIp = call.request.origin.remoteAddress
        return crypto.blindIndex("ip", "$remoteIp|$clientIpFp")
    }

    fun validateEnvelopeHeaders(call: ApplicationCall, nowSec: Long): Boolean {
        val ts = call.request.header("X-Telefam-Timestamp")?.toLongOrNull()
        val nonce = call.request.header("X-Telefam-Nonce")
        if (ts == null || nonce == null) {
            return !config.requireSignedEnvelope
        }
        return crypto.verifyReplayWindow(ts, nonce, nowSec)
    }

    fun getCrypto(): TelefamServerCrypto = crypto
    fun getRateLimiter(): TelefamServerRateLimiter = rateLimiter
    fun getRepository(): TelefamRlsRepository = repository
    fun getConfig(): TelefamServerConfig = config
    fun getMediaSanitizer(): TelefamMediaSanitizer = mediaSanitizer
    fun getBotRiskEngine(): TelefamBotRiskEngine = botRiskEngine
}

class TelefamChatWsHub {
    private val sessionsByUser = ConcurrentHashMap<String, CopyOnWriteArraySet<DefaultWebSocketServerSession>>()
    private val wireJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun register(userId: String, session: DefaultWebSocketServerSession) {
        sessionsByUser.computeIfAbsent(userId) { CopyOnWriteArraySet() }.add(session)
    }

    fun unregister(userId: String, session: DefaultWebSocketServerSession) {
        sessionsByUser[userId]?.remove(session)
    }

    suspend fun sendToUser(userId: String, frame: WsChatFrame) {
        val sockets = sessionsByUser[userId] ?: return
        val payload = wireJson.encodeToString(frame)
        val dead = mutableListOf<DefaultWebSocketServerSession>()
        for (ws in sockets) {
            val sent = runCatching {
                ws.send(Frame.Text(payload))
            }.isSuccess
            if (!sent) dead.add(ws)
        }
        dead.forEach { sockets.remove(it) }
    }
}

fun Route.registerTelefamAuthRoutes(service: TelefamAuthService) {
    val crypto = service.getCrypto()
    val repo = service.getRepository()
    val limiter = service.getRateLimiter()
    val mediaSanitizer = service.getMediaSanitizer()
    val botRiskEngine = service.getBotRiskEngine()
    val wsHub = TelefamChatWsHub()
    val wsJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    get("/health") {
        call.respond(HttpStatusCode.OK, HealthResponse("ok"))
    }

    route("/api/v1/auth") {
        rateLimit(RateLimitName("auth-burst")) {
            post("/otp/send") {
                val nowSec = Instant.now().epochSecond
                if (!service.validateEnvelopeHeaders(call, nowSec)) {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@post
                }
                val req = call.receive<SendOtpRequest>()
                if (req.channel == AuthChannel.GOOGLE) {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@post
                }
                val normalized = service.normalizeIdentifier(req.channel, req.identifier)
                if (normalized == null || req.deviceFingerprint.length < 32) {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@post
                }

                val acctBlind = crypto.blindIndex("acct", normalized)
                val ipBlind = service.serverIpFingerprint(call, req.ipFingerprint)
                val limitOutcome = limiter.evaluateAndConsumeSend(
                    accountHash = acctBlind,
                    deviceFpHash = req.deviceFingerprint,
                    ipFpHash = ipBlind,
                    nowSec = nowSec
                )
                if (!limitOutcome.allowed) {
                    call.respond(
                        HttpStatusCode.TooManyRequests,
                        SanitizedErrorResponse(
                            code = "RATE_LIMITED",
                            message = "Please wait before requesting another code.",
                            retryAfterSeconds = limitOutcome.cooldownSeconds
                        )
                    )
                    return@post
                }

                val otp = crypto.generateOtp6Digits()
                val challengeId = crypto.generateSecureToken(18)
                val linkToken = if (req.channel == AuthChannel.EMAIL) crypto.generateSecureToken(32) else null
                val linkTokenHash = linkToken?.let { crypto.blindIndex("link", it) }
                val otpHash = crypto.blindIndex("otp:$challengeId", otp)
                val encryptedTarget = crypto.encryptAtRest(normalized, "otp:$challengeId")

                repo.createOtpChallenge(
                    StoredOtpChallenge(
                        challengeId = challengeId,
                        channel = req.channel,
                        accountBlindIndex = acctBlind,
                        deviceFpHash = req.deviceFingerprint,
                        ipFpHash = ipBlind,
                        otpHmacHash = otpHash,
                        linkTokenHash = linkTokenHash,
                        encryptedTarget = encryptedTarget,
                        failedAttempts = 0,
                        expiresAtEpochSec = nowSec + 300L,
                        consumedAtEpochSec = null
                    )
                )
                repo.recordAuditEvent(
                    userId = null,
                    eventType = "OTP_DISPATCHED_${req.channel.name}",
                    deviceFpHash = req.deviceFingerprint,
                    ipFpHash = ipBlind,
                    encryptedContext = null
                )

                // Note: In production, dispatch OTP via SMS/Email provider (with ${service.getConfig().publicBaseUrl}/verify?token=$linkToken).
                // Never return the raw OTP or internal delivery state in the HTTP response.
                call.respond(
                    HttpStatusCode.OK,
                    SendOtpResponse(
                        ok = true,
                        challengeId = challengeId,
                        cooldownSeconds = limitOutcome.cooldownSeconds,
                        maskedIdentifier = crypto.maskIdentifier(req.channel, normalized),
                        message = "Verification code sent."
                    )
                )
            }

            post("/otp/verify") {
                val nowSec = Instant.now().epochSecond
                if (!service.validateEnvelopeHeaders(call, nowSec)) {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@post
                }
                val req = call.receive<VerifyOtpRequest>()
                if (!Regex("^\\d{6}$").matches(req.otp) || req.challengeId.isBlank()) {
                    call.respond(
                        HttpStatusCode.Unauthorized,
                        SanitizedErrorResponse(code = "INVALID_OTP", message = "Invalid or expired verification code.")
                    )
                    return@post
                }

                val challenge = repo.getOtpChallenge(req.challengeId)
                if (challenge == null ||
                    challenge.consumedAtEpochSec != null ||
                    nowSec > challenge.expiresAtEpochSec ||
                    challenge.failedAttempts >= 5 ||
                    challenge.deviceFpHash != req.deviceFingerprint
                ) {
                    call.respond(
                        HttpStatusCode.Unauthorized,
                        SanitizedErrorResponse(code = "INVALID_OTP", message = "Invalid or expired verification code.")
                    )
                    return@post
                }

                val expectedHash = challenge.otpHmacHash
                val providedHash = crypto.blindIndex("otp:${challenge.challengeId}", req.otp)
                if (!crypto.constantTimeEquals(expectedHash, providedHash)) {
                    repo.incrementOtpFailure(challenge.challengeId)
                    call.respond(
                        HttpStatusCode.Unauthorized,
                        SanitizedErrorResponse(code = "INVALID_OTP", message = "Invalid or expired verification code.")
                    )
                    return@post
                }

                repo.markChallengeConsumed(challenge.challengeId, nowSec)
                val targetPlain = crypto.decryptAtRest(challenge.encryptedTarget, "otp:${challenge.challengeId}")
                val ipBlind = service.serverIpFingerprint(call, req.ipFingerprint)
                val user = repo.upsertVerifiedUserAndDevice(
                    identifierBlindIndex = challenge.accountBlindIndex,
                    googleSubBlindIndex = null,
                    channel = challenge.channel,
                    encryptedIdentifier = crypto.encryptAtRest(targetPlain, "user:${challenge.accountBlindIndex}"),
                    maskedIdentifier = crypto.maskIdentifier(challenge.channel, targetPlain),
                    deviceFpHash = req.deviceFingerprint,
                    ipFpHash = ipBlind,
                    hardwareDigestHash = req.deviceFingerprint,
                    encryptedDeviceMeta = crypto.encryptAtRest("verified", "dev:${req.deviceFingerprint}")
                )
                repo.ensureDefaultProfile(
                    userId = user.userId,
                    channel = user.channel,
                    plainIdentifier = targetPlain,
                    detectedCountryCode = "KE"
                )

                val familyId = UUID.randomUUID().toString()
                val (access, refresh, accessExp) = service.issueSessionTokens(user, req.deviceFingerprint, ipBlind, familyId)
                repo.createSession(
                    StoredSession(
                        sessionId = UUID.randomUUID().toString(),
                        userId = user.userId,
                        deviceFpHash = req.deviceFingerprint,
                        ipFpHash = ipBlind,
                        tokenFamilyId = familyId,
                        refreshTokenHash = crypto.blindIndex("refresh", refresh),
                        revoked = false,
                        expiresAtEpochSec = nowSec + 30L * 86400L
                    )
                )

                call.respond(
                    HttpStatusCode.OK,
                    AuthSessionResponse(
                        ok = true,
                        userId = user.userId,
                        channel = user.channel,
                        maskedIdentifier = user.maskedIdentifier,
                        accessToken = access,
                        refreshToken = refresh,
                        expiresAtEpochSec = accessExp,
                        message = "Verified."
                    )
                )
            }

            post("/verify-link") {
                val nowSec = Instant.now().epochSecond
                val req = call.receive<VerifyLinkRequest>()
                if (req.token.length !in 16..256) {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse(code = "INVALID_OTP", message = "Invalid or expired verification link."))
                    return@post
                }
                val linkHash = crypto.blindIndex("link", req.token)
                val challenge = repo.getOtpChallengeByLinkTokenHash(linkHash)
                if (challenge == null || challenge.consumedAtEpochSec != null || nowSec > challenge.expiresAtEpochSec) {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse(code = "INVALID_OTP", message = "Invalid or expired verification link."))
                    return@post
                }
                repo.markChallengeConsumed(challenge.challengeId, nowSec)
                val targetPlain = crypto.decryptAtRest(challenge.encryptedTarget, "otp:${challenge.challengeId}")
                val ipBlind = service.serverIpFingerprint(call, req.ipFingerprint)
                val user = repo.upsertVerifiedUserAndDevice(
                    identifierBlindIndex = challenge.accountBlindIndex,
                    googleSubBlindIndex = null,
                    channel = AuthChannel.EMAIL,
                    encryptedIdentifier = crypto.encryptAtRest(targetPlain, "user:${challenge.accountBlindIndex}"),
                    maskedIdentifier = crypto.maskIdentifier(AuthChannel.EMAIL, targetPlain),
                    deviceFpHash = req.deviceFingerprint,
                    ipFpHash = ipBlind,
                    hardwareDigestHash = req.deviceFingerprint,
                    encryptedDeviceMeta = crypto.encryptAtRest("verified", "dev:${req.deviceFingerprint}")
                )
                repo.ensureDefaultProfile(
                    userId = user.userId,
                    channel = AuthChannel.EMAIL,
                    plainIdentifier = targetPlain,
                    detectedCountryCode = "KE"
                )
                val familyId = UUID.randomUUID().toString()
                val (access, refresh, accessExp) = service.issueSessionTokens(user, req.deviceFingerprint, ipBlind, familyId)
                repo.createSession(
                    StoredSession(
                        sessionId = UUID.randomUUID().toString(),
                        userId = user.userId,
                        deviceFpHash = req.deviceFingerprint,
                        ipFpHash = ipBlind,
                        tokenFamilyId = familyId,
                        refreshTokenHash = crypto.blindIndex("refresh", refresh),
                        revoked = false,
                        expiresAtEpochSec = nowSec + 30L * 86400L
                    )
                )
                call.respond(
                    HttpStatusCode.OK,
                    AuthSessionResponse(
                        ok = true,
                        userId = user.userId,
                        channel = AuthChannel.EMAIL,
                        maskedIdentifier = user.maskedIdentifier,
                        accessToken = access,
                        refreshToken = refresh,
                        expiresAtEpochSec = accessExp,
                        message = "Verified."
                    )
                )
            }

            post("/google") {
                val nowSec = Instant.now().epochSecond
                val req = call.receive<GoogleAuthRequest>()
                val verified = service.verifyGoogleIdToken(req.idToken)
                if (verified == null || req.deviceFingerprint.length < 32) {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@post
                }
                val (googleSub, email) = verified
                val acctBlind = crypto.blindIndex("acct", email)
                val subBlind = crypto.blindIndex("google_sub", googleSub)
                val ipBlind = service.serverIpFingerprint(call, req.ipFingerprint)

                val user = repo.upsertVerifiedUserAndDevice(
                    identifierBlindIndex = acctBlind,
                    googleSubBlindIndex = subBlind,
                    channel = AuthChannel.GOOGLE,
                    encryptedIdentifier = crypto.encryptAtRest(email, "user:$acctBlind"),
                    maskedIdentifier = crypto.maskIdentifier(AuthChannel.GOOGLE, email),
                    deviceFpHash = req.deviceFingerprint,
                    ipFpHash = ipBlind,
                    hardwareDigestHash = req.hardwareDigest,
                    encryptedDeviceMeta = crypto.encryptAtRest(req.encryptedDeviceMeta, "dev:${req.deviceFingerprint}")
                )
                repo.ensureDefaultProfile(
                    userId = user.userId,
                    channel = AuthChannel.GOOGLE,
                    plainIdentifier = email,
                    detectedCountryCode = req.detectedCountryCode
                )

                val familyId = UUID.randomUUID().toString()
                val (access, refresh, accessExp) = service.issueSessionTokens(user, req.deviceFingerprint, ipBlind, familyId)
                repo.createSession(
                    StoredSession(
                        sessionId = UUID.randomUUID().toString(),
                        userId = user.userId,
                        deviceFpHash = req.deviceFingerprint,
                        ipFpHash = ipBlind,
                        tokenFamilyId = familyId,
                        refreshTokenHash = crypto.blindIndex("refresh", refresh),
                        revoked = false,
                        expiresAtEpochSec = nowSec + 30L * 86400L
                    )
                )

                call.respond(
                    HttpStatusCode.OK,
                    AuthSessionResponse(
                        ok = true,
                        userId = user.userId,
                        channel = AuthChannel.GOOGLE,
                        maskedIdentifier = user.maskedIdentifier,
                        accessToken = access,
                        refreshToken = refresh,
                        expiresAtEpochSec = accessExp,
                        message = "Verified."
                    )
                )
            }

            post("/session/refresh") {
                val nowSec = Instant.now().epochSecond
                val req = call.receive<RefreshSessionRequest>()
                val refreshHash = crypto.blindIndex("refresh", req.refreshToken)
                val existing = repo.findSessionByRefreshHash(refreshHash)
                if (existing == null || existing.revoked || nowSec > existing.expiresAtEpochSec ||
                    existing.deviceFpHash != req.deviceFingerprint
                ) {
                    if (existing != null && existing.revoked) {
                        // Reuse detected: revoke entire family
                        repo.revokeSessionFamily(existing.tokenFamilyId)
                    }
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@post
                }
                val user = repo.findUserWithRls(existing.userId, req.deviceFingerprint)
                if (user == null) {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@post
                }
                repo.revokeSessionById(existing.userId, existing.sessionId)
                val ipBlind = service.serverIpFingerprint(call, req.ipFingerprint)
                val (access, newRefresh, accessExp) = service.issueSessionTokens(
                    user, req.deviceFingerprint, ipBlind, existing.tokenFamilyId
                )
                repo.createSession(
                    StoredSession(
                        sessionId = UUID.randomUUID().toString(),
                        userId = user.userId,
                        deviceFpHash = req.deviceFingerprint,
                        ipFpHash = ipBlind,
                        tokenFamilyId = existing.tokenFamilyId,
                        refreshTokenHash = crypto.blindIndex("refresh", newRefresh),
                        revoked = false,
                        expiresAtEpochSec = nowSec + 30L * 86400L
                    )
                )
                call.respond(
                    HttpStatusCode.OK,
                    AuthSessionResponse(
                        ok = true,
                        userId = user.userId,
                        channel = user.channel,
                        maskedIdentifier = user.maskedIdentifier,
                        accessToken = access,
                        refreshToken = newRefresh,
                        expiresAtEpochSec = accessExp,
                        message = "Session refreshed."
                    )
                )
            }
        }

        authenticate("telefam-jwt") {
            get("/session/me") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@get
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val user = repo.findUserWithRls(userId, dfp) ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@get
                }
                call.respond(
                    HttpStatusCode.OK,
                    UserProfileResponse(
                        ok = true,
                        userId = user.userId,
                        channel = user.channel,
                        maskedIdentifier = user.maskedIdentifier,
                        verified = user.isVerified
                    )
                )
            }

            post("/logout") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject
                val sid = principal?.getClaim("sid", String::class)
                if (userId != null && sid != null) {
                    repo.revokeSessionById(userId, sid)
                }
                call.respond(HttpStatusCode.OK, AuthSessionResponse(ok = true, message = "Signed out."))
            }
        }
    }

    authenticate("telefam-jwt") {
        route("/api/v1") {
            get("/home/bootstrap") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@get
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val user = repo.findUserWithRls(userId, dfp) ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@get
                }
                val prefs = repo.getUserAppearancePreferences(userId, dfp)
                val privacy = repo.getPrivacySettingsWithRls(userId, dfp)
                call.respond(
                    HttpStatusCode.OK,
                    HomeBootstrapResponse(
                        ok = true,
                        userId = user.userId,
                        maskedIdentifier = user.maskedIdentifier,
                        themeMode = prefs.themeMode,
                        themePresetId = prefs.themePresetId,
                        bubbleStyleId = prefs.bubbleStyleId,
                        privacySettings = privacy
                    )
                )
            }

            put("/user/preferences") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@put
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val payload = call.receive<UserPreferencesPayload>()
                if (!TelefamProfileSanitizer.isValidThemePreset(payload.themePresetId) ||
                    !TelefamProfileSanitizer.isValidBubbleStyle(payload.bubbleStyleId)
                ) {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@put
                }
                val clean = UserPreferencesPayload(
                    themeMode = payload.themeMode,
                    themePresetId = TelefamProfileSanitizer.sanitizeThemePreset(payload.themePresetId),
                    bubbleStyleId = TelefamProfileSanitizer.sanitizeBubbleStyle(payload.bubbleStyleId)
                )
                repo.upsertUserAppearancePreferences(userId, dfp, clean)
                call.respond(HttpStatusCode.OK, clean)
            }

            get("/privacy") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@get
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val privacy = repo.getPrivacySettingsWithRls(userId, dfp)
                call.respond(HttpStatusCode.OK, PrivacySettingsResponse(ok = true, privacy = privacy))
            }

            put("/privacy") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@put
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val req = call.receive<UpdatePrivacySettingsRequest>()
                val validated = TelefamProfileSanitizer.validateAndSanitizePrivacyRequest(req) ?: run {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@put
                }
                val saved = repo.upsertPrivacySettingsWithRls(userId, dfp, validated)
                call.respond(HttpStatusCode.OK, PrivacySettingsResponse(ok = true, privacy = saved))
            }

            get("/chats") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@get
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val items = repo.listConversationsWithRls(userId, dfp)
                    .filter { !it.isArchived && !it.isLocked && it.requestStatus == "ACCEPTED" }
                call.respond(HttpStatusCode.OK, ChatConversationsResponse(ok = true, conversations = items))
            }
            get("/chats/archived") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@get
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val items = repo.listConversationsWithRls(userId, dfp)
                    .filter { it.isArchived && !it.isLocked && it.requestStatus == "ACCEPTED" }
                call.respond(HttpStatusCode.OK, ChatConversationsResponse(ok = true, conversations = items))
            }
            get("/chats/requests") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@get
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val items = repo.listConversationsWithRls(userId, dfp)
                    .filter { it.requestStatus == "PENDING" }
                call.respond(HttpStatusCode.OK, ChatConversationsResponse(ok = true, conversations = items))
            }
            get("/chats/locked") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@get
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val items = repo.listConversationsWithRls(userId, dfp)
                    .filter { it.isLocked && it.requestStatus == "ACCEPTED" }
                call.respond(HttpStatusCode.OK, ChatConversationsResponse(ok = true, conversations = items))
            }
            get("/contacts") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@get
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val tab = runCatching {
                    ContactsTab.valueOf((call.request.queryParameters["tab"] ?: "ALL").uppercase())
                }.getOrDefault(ContactsTab.ALL)
                val q = TelefamProfileSanitizer.sanitizeSearchQuery(call.request.queryParameters["q"] ?: "")
                val offset = (call.request.queryParameters["offset"]?.toIntOrNull() ?: 0).coerceAtLeast(0)
                val limit = (call.request.queryParameters["limit"]?.toIntOrNull() ?: 20).coerceIn(1, 50)
                val (items, hasMore) = repo.listContactsWithRls(userId, dfp, tab, q, offset, limit)
                call.respond(
                    HttpStatusCode.OK,
                    PagedContactsResponse(
                        ok = true,
                        items = items,
                        nextOffset = if (hasMore) offset + items.size else null,
                        hasMore = hasMore
                    )
                )
            }
            get("/contacts/{targetId}") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@get
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val targetId = call.parameters["targetId"] ?: run {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@get
                }
                val profile = repo.getPublicProfileWithRls(userId, dfp, targetId) ?: run {
                    call.respond(HttpStatusCode.NotFound, SanitizedErrorResponse())
                    return@get
                }
                call.respond(HttpStatusCode.OK, PublicUserProfileResponse(ok = true, profile = profile))
            }
            post("/contacts/{targetId}/follow") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@post
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val targetId = call.parameters["targetId"] ?: run {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@post
                }
                val ipBlind = service.serverIpFingerprint(call, "")
                val riskHint = call.request.header("X-Telefam-Risk-Hint")?.toIntOrNull() ?: 0
                val nowSec = Instant.now().epochSecond
                val risk = botRiskEngine.evaluateAndConsumeFollowAction(
                    userId = userId,
                    targetUserId = targetId,
                    isFollow = true,
                    deviceFpHash = dfp,
                    ipFpHash = ipBlind,
                    clientRiskHint = riskHint,
                    nowSec = nowSec
                )
                if (!risk.allowed) {
                    call.respond(
                        HttpStatusCode.TooManyRequests,
                        SanitizedErrorResponse(
                            ok = false,
                            code = "ERR_RATE_LIMIT",
                            message = "An error has occurred. Try again later.",
                            retryAfterSeconds = risk.retryAfterSeconds
                        )
                    )
                    return@post
                }
                val result = repo.followUserWithRls(userId, dfp, targetId) ?: run {
                    call.respond(HttpStatusCode.NotFound, SanitizedErrorResponse())
                    return@post
                }
                call.respond(HttpStatusCode.OK, result)
            }
            delete("/contacts/{targetId}/follow") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@delete
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val targetId = call.parameters["targetId"] ?: run {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@delete
                }
                val ipBlind = service.serverIpFingerprint(call, "")
                val riskHint = call.request.header("X-Telefam-Risk-Hint")?.toIntOrNull() ?: 0
                val nowSec = Instant.now().epochSecond
                val risk = botRiskEngine.evaluateAndConsumeFollowAction(
                    userId = userId,
                    targetUserId = targetId,
                    isFollow = false,
                    deviceFpHash = dfp,
                    ipFpHash = ipBlind,
                    clientRiskHint = riskHint,
                    nowSec = nowSec
                )
                if (!risk.allowed) {
                    call.respond(
                        HttpStatusCode.TooManyRequests,
                        SanitizedErrorResponse(
                            ok = false,
                            code = "ERR_RATE_LIMIT",
                            message = "An error has occurred. Try again later.",
                            retryAfterSeconds = risk.retryAfterSeconds
                        )
                    )
                    return@delete
                }
                val result = repo.unfollowUserWithRls(userId, dfp, targetId) ?: run {
                    call.respond(HttpStatusCode.NotFound, SanitizedErrorResponse())
                    return@delete
                }
                call.respond(HttpStatusCode.OK, result)
            }
            get("/contacts/{targetId}/followers") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@get
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val targetId = call.parameters["targetId"] ?: run {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@get
                }
                val offset = (call.request.queryParameters["offset"]?.toIntOrNull() ?: 0).coerceAtLeast(0)
                val limit = (call.request.queryParameters["limit"]?.toIntOrNull() ?: 25).coerceIn(1, 50)
                val (items, hasMore) = repo.listFollowersWithRls(userId, dfp, targetId, offset, limit)
                call.respond(HttpStatusCode.OK, PagedContactsResponse(true, items, if (hasMore) offset + items.size else null, hasMore))
            }
            get("/contacts/{targetId}/following") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@get
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val targetId = call.parameters["targetId"] ?: run {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@get
                }
                val offset = (call.request.queryParameters["offset"]?.toIntOrNull() ?: 0).coerceAtLeast(0)
                val limit = (call.request.queryParameters["limit"]?.toIntOrNull() ?: 25).coerceIn(1, 50)
                val (items, hasMore) = repo.listFollowingWithRls(userId, dfp, targetId, offset, limit)
                call.respond(HttpStatusCode.OK, PagedContactsResponse(true, items, if (hasMore) offset + items.size else null, hasMore))
            }
            get("/contacts/{targetId}/subscribers") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@get
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val targetId = call.parameters["targetId"] ?: run {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@get
                }
                val offset = (call.request.queryParameters["offset"]?.toIntOrNull() ?: 0).coerceAtLeast(0)
                val limit = (call.request.queryParameters["limit"]?.toIntOrNull() ?: 25).coerceIn(1, 50)
                val (items, hasMore) = repo.listSubscribersWithRls(userId, dfp, targetId, offset, limit)
                call.respond(HttpStatusCode.OK, PagedContactsResponse(true, items, if (hasMore) offset + items.size else null, hasMore))
            }
            put("/contacts/{targetId}/nickname") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@put
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val targetId = call.parameters["targetId"] ?: run {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@put
                }
                val req = call.receive<NicknameRequest>()
                val cleanNick = TelefamProfileSanitizer.sanitizeNickname(req.nickname)
                val updated = repo.setNicknameWithRls(userId, dfp, targetId, cleanNick) ?: run {
                    call.respond(HttpStatusCode.NotFound, SanitizedErrorResponse())
                    return@put
                }
                call.respond(HttpStatusCode.OK, PublicUserProfileResponse(ok = true, profile = updated))
            }
            post("/contacts/{targetId}/block") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@post
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val targetId = call.parameters["targetId"] ?: run {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@post
                }
                val ok = repo.blockUserWithRls(userId, dfp, targetId)
                if (!ok) {
                    call.respond(HttpStatusCode.NotFound, SanitizedErrorResponse())
                    return@post
                }
                call.respond(HttpStatusCode.OK, BlockResponse(ok = true, targetUserId = targetId, blocked = true))
            }
            delete("/contacts/{targetId}/block") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@delete
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val targetId = call.parameters["targetId"] ?: run {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@delete
                }
                repo.unblockUserWithRls(userId, dfp, targetId)
                call.respond(HttpStatusCode.OK, BlockResponse(ok = true, targetUserId = targetId, blocked = false))
            }
            post("/contacts/{targetId}/report") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@post
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val targetId = call.parameters["targetId"] ?: run {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@post
                }
                val req = call.receive<ReportRequest>()
                val cleanReason = TelefamProfileSanitizer.sanitizeReportReason(req.reason)
                val cleanDetails = TelefamProfileSanitizer.sanitizeReportDetails(req.details)
                if (cleanReason.isBlank()) {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@post
                }
                val reportId = repo.submitReportWithRls(userId, dfp, targetId, cleanReason, cleanDetails) ?: run {
                    call.respond(HttpStatusCode.NotFound, SanitizedErrorResponse())
                    return@post
                }
                call.respond(HttpStatusCode.OK, ReportResponse(ok = true, reportId = reportId))
            }
            post("/contacts/{targetId}/subscribe") {
                call.respond(HttpStatusCode.OK, ComingSoonFeatureResponse(feature = "SUBSCRIBE"))
            }
            post("/posts") {
                call.respond(HttpStatusCode.OK, ComingSoonFeatureResponse(feature = "POST"))
            }
            get("/feeds") {
                call.respond(HttpStatusCode.OK, ComingSoonFeatureResponse(feature = "FEEDS"))
            }
            get("/profile") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@get
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val profile = repo.getProfileWithRls(userId, dfp) ?: run {
                    call.respond(HttpStatusCode.NotFound, SanitizedErrorResponse())
                    return@get
                }
                call.respond(HttpStatusCode.OK, ProfileResponse(ok = true, profile = profile))
            }

            put("/profile") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@put
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val req = call.receive<UpdateProfileRequest>()
                if (!TelefamProfileSanitizer.isUsernameValidInput(req.username)) {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@put
                }
                val cleanDisplayName = TelefamProfileSanitizer.sanitizeDisplayName(req.displayName)
                val cleanUsername = TelefamProfileSanitizer.sanitizeUsername(req.username)
                val cleanBio = TelefamProfileSanitizer.sanitizeBio(req.bio)
                val cleanCountry = TelefamProfileSanitizer.sanitizeCountryCode(req.countryCode)

                when (val outcome = repo.updateProfileWithRls(
                    userId = userId,
                    deviceFpHash = dfp,
                    displayName = cleanDisplayName,
                    username = cleanUsername,
                    bio = cleanBio,
                    countryCode = cleanCountry,
                    gender = req.gender
                )) {
                    is ProfileUpdateOutcome.Success -> {
                        call.respond(HttpStatusCode.OK, ProfileResponse(ok = true, profile = outcome.profile))
                    }
                    ProfileUpdateOutcome.UsernameTaken -> {
                        call.respond(
                            HttpStatusCode.Conflict,
                            SanitizedErrorResponse(code = "ERR_USERNAME_TAKEN", message = "An error has occurred. Please try another username.")
                        )
                    }
                    ProfileUpdateOutcome.NotFound -> {
                        call.respond(HttpStatusCode.NotFound, SanitizedErrorResponse())
                    }
                }
            }

            post("/profile/avatar") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@post
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val req = call.receive<UploadMediaRequest>()
                val rawBytes = runCatching { Base64.getDecoder().decode(req.base64Bytes) }.getOrNull()
                if (rawBytes == null || rawBytes.size > TelefamMediaSanitizer.MAX_AVATAR_BYTES) {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@post
                }
                val sanitized = runCatching {
                    mediaSanitizer.sanitizeAndStore(MediaKind.AVATAR, req.extension, rawBytes)
                }.getOrNull() ?: run {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@post
                }
                val storedMedia = StoredMediaObject(
                    mediaId = sanitized.mediaId,
                    userId = userId,
                    kind = MediaKind.AVATAR,
                    sha256Fingerprint = sanitized.sha256Fingerprint,
                    mimeType = sanitized.mimeType,
                    byteSize = sanitized.compressedBytes.size,
                    storageKey = sanitized.mediaId
                )
                val updated = repo.attachAvatarWithRls(userId, dfp, storedMedia) ?: run {
                    call.respond(HttpStatusCode.NotFound, SanitizedErrorResponse())
                    return@post
                }
                call.respond(
                    HttpStatusCode.OK,
                    UploadMediaResponse(
                        ok = true,
                        mediaId = sanitized.mediaId,
                        sha256Fingerprint = sanitized.sha256Fingerprint,
                        profile = updated
                    )
                )
            }

            post("/profile/backgrounds") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@post
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val req = call.receive<UploadMediaRequest>()
                val rawBytes = runCatching { Base64.getDecoder().decode(req.base64Bytes) }.getOrNull()
                if (rawBytes == null || rawBytes.size > TelefamMediaSanitizer.MAX_BACKGROUND_BYTES) {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@post
                }
                val sanitized = runCatching {
                    mediaSanitizer.sanitizeAndStore(MediaKind.BACKGROUND, req.extension, rawBytes)
                }.getOrNull() ?: run {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@post
                }
                val storedMedia = StoredMediaObject(
                    mediaId = sanitized.mediaId,
                    userId = userId,
                    kind = MediaKind.BACKGROUND,
                    sha256Fingerprint = sanitized.sha256Fingerprint,
                    mimeType = sanitized.mimeType,
                    byteSize = sanitized.compressedBytes.size,
                    storageKey = sanitized.mediaId
                )
                val (updated, evictedId) = repo.addBackgroundWithRls(userId, dfp, storedMedia)
                if (updated == null) {
                    call.respond(HttpStatusCode.NotFound, SanitizedErrorResponse())
                    return@post
                }
                if (!evictedId.isNullOrBlank()) {
                    mediaSanitizer.deleteStoredMedia(evictedId)
                }
                call.respond(
                    HttpStatusCode.OK,
                    UploadMediaResponse(
                        ok = true,
                        mediaId = sanitized.mediaId,
                        sha256Fingerprint = sanitized.sha256Fingerprint,
                        profile = updated
                    )
                )
            }

            delete("/profile/backgrounds/{mediaId}") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@delete
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val mediaId = call.parameters["mediaId"] ?: run {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@delete
                }
                val updated = repo.removeBackgroundWithRls(userId, dfp, mediaId) ?: run {
                    call.respond(HttpStatusCode.NotFound, SanitizedErrorResponse())
                    return@delete
                }
                mediaSanitizer.deleteStoredMedia(mediaId)
                call.respond(HttpStatusCode.OK, ProfileResponse(ok = true, profile = updated))
            }

            get("/media/{mediaId}") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@get
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val mediaId = call.parameters["mediaId"] ?: run {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@get
                }
                val meta = repo.getMediaObjectWithRls(userId, dfp, mediaId) ?: run {
                    call.respond(HttpStatusCode.NotFound, SanitizedErrorResponse())
                    return@get
                }
                val bytes = mediaSanitizer.readStoredMedia(meta.storageKey) ?: run {
                    call.respond(HttpStatusCode.NotFound, SanitizedErrorResponse())
                    return@get
                }
                call.respondBytes(bytes, ContentType.Image.JPEG)
            }

            get("/notifications") {
                call.respond(HttpStatusCode.OK, ComingSoonFeatureResponse(feature = "NOTIFICATIONS"))
            }
            get("/search") {
                call.respond(HttpStatusCode.OK, ComingSoonFeatureResponse(feature = "SEARCH"))
            }

            post("/keys/bundle") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@post
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val req = call.receive<UploadSignalBundleRequest>()
                if (req.identityKeyB64.isBlank() || req.signedPreKeyB64.isBlank() || req.kyberPreKeyB64.isBlank()) {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@post
                }
                val remaining = repo.upsertSignalBundleWithRls(userId, dfp, req)
                call.respond(HttpStatusCode.OK, SignalBundleResponse(ok = true, targetUserId = userId, remainingPreKeys = remaining))
            }

            get("/keys/bundle/{targetId}") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@get
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val targetId = call.parameters["targetId"] ?: run {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@get
                }
                val (bundle, remaining) = repo.fetchSignalBundleForPeerWithRls(userId, dfp, targetId)
                if (bundle == null) {
                    call.respond(HttpStatusCode.NotFound, SanitizedErrorResponse())
                    return@get
                }
                if (remaining < 10) {
                    wsHub.sendToUser(
                        targetId,
                        WsChatFrame(type = "PREKEY_LOW", remainingPreKeys = remaining)
                    )
                }
                call.respond(
                    HttpStatusCode.OK,
                    SignalBundleResponse(
                        ok = true,
                        targetUserId = targetId,
                        remainingPreKeys = remaining,
                        bundle = bundle
                    )
                )
            }

            put("/keys/backup") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@put
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val req = call.receive<SignalKeyBackupRequest>()
                if (req.sealedBackupB64.isBlank() || req.sealedBackupB64.length > 65536) {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@put
                }
                val saved = repo.upsertSignalBackupWithRls(userId, dfp, req.sealedBackupB64, req.backupVersion)
                call.respond(HttpStatusCode.OK, saved)
            }

            get("/keys/backup") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@get
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val backup = repo.getSignalBackupWithRls(userId, dfp)
                call.respond(HttpStatusCode.OK, backup)
            }

            get("/chats/conversations") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@get
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val items = repo.listConversationsWithRls(userId, dfp)
                call.respond(HttpStatusCode.OK, ChatConversationsResponse(ok = true, conversations = items))
            }

            get("/chats/{peerId}/messages") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@get
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val peerId = call.parameters["peerId"] ?: run {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@get
                }
                val before = call.request.queryParameters["before"]?.toLongOrNull()
                val limit = (call.request.queryParameters["limit"]?.toIntOrNull() ?: 40).coerceIn(1, 100)
                val (msgs, hasMore) = repo.listMessagesWithRls(userId, dfp, peerId, before, limit)
                call.respond(HttpStatusCode.OK, PagedEncryptedMessagesResponse(ok = true, items = msgs, hasMore = hasMore))
            }

            post("/chats/{peerId}/messages") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@post
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val peerId = call.parameters["peerId"] ?: run {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@post
                }
                val req = call.receive<SendEncryptedMessageRequest>()
                if (req.ciphertextB64.isBlank() || req.ciphertextB64.length > 32768 || (req.ciphertextType != 2 && req.ciphertextType != 3)) {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@post
                }
                val saved = repo.sendEncryptedMessageWithRls(userId, dfp, peerId, req) ?: run {
                    call.respond(HttpStatusCode.Forbidden, SanitizedErrorResponse())
                    return@post
                }
                wsHub.sendToUser(peerId, WsChatFrame(type = "MESSAGE_NEW", message = saved))
                wsHub.sendToUser(userId, WsChatFrame(type = "MESSAGE_ACK", message = saved))
                call.respond(HttpStatusCode.OK, SendEncryptedMessageResponse(ok = true, message = saved))
            }

            delete("/chats/{peerId}/messages/{messageId}") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@delete
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val peerId = call.parameters["peerId"] ?: run {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@delete
                }
                val messageId = call.parameters["messageId"] ?: run {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@delete
                }
                val deleted = repo.deleteMessageForEveryoneWithRls(userId, dfp, peerId, messageId)
                if (!deleted) {
                    call.respond(HttpStatusCode.NotFound, SanitizedErrorResponse())
                    return@delete
                }
                wsHub.sendToUser(
                    peerId,
                    WsChatFrame(type = "MESSAGE_DELETED", peerUserId = userId, messageIds = listOf(messageId))
                )
                wsHub.sendToUser(
                    userId,
                    WsChatFrame(type = "MESSAGE_DELETED", peerUserId = peerId, messageIds = listOf(messageId))
                )
                call.respond(HttpStatusCode.OK, DeleteMessageResponse(ok = true, messageId = messageId))
            }

            post("/chats/{peerId}/receipt") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@post
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val peerId = call.parameters["peerId"] ?: run {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@post
                }
                val req = call.receive<ChatReceiptRequest>()
                val cleanState = when (req.state.uppercase()) {
                    "READ" -> "READ"
                    "DELIVERED" -> "DELIVERED"
                    else -> {
                        call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                        return@post
                    }
                }
                val (updatedIds, count) = repo.updateReceiptsWithRls(userId, dfp, peerId, req.messageIds.take(100), cleanState)
                if (updatedIds.isNotEmpty()) {
                    wsHub.sendToUser(
                        peerId,
                        WsChatFrame(
                            type = "RECEIPT_UPDATE",
                            peerUserId = userId,
                            messageIds = updatedIds,
                            deliveryState = cleanState
                        )
                    )
                }
                call.respond(HttpStatusCode.OK, ChatReceiptResponse(ok = true, updatedCount = count))
            }

            get("/chats/{peerId}/settings") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@get
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val peerId = call.parameters["peerId"] ?: run {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@get
                }
                val res = repo.getChatSettingsWithRls(userId, dfp, peerId)
                call.respond(HttpStatusCode.OK, res)
            }

            put("/chats/{peerId}/settings") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@put
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val peerId = call.parameters["peerId"] ?: run {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@put
                }
                val req = call.receive<ChatSettingsRequest>()
                val res = repo.upsertChatSettingsWithRls(
                    userId,
                    dfp,
                    peerId,
                    req.mutedUntilEpochSec,
                    req.disappearingSeconds
                ) ?: run {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@put
                }
                call.respond(HttpStatusCode.OK, res)
            }

            put("/chats/{peerId}/folder") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@put
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val peerId = call.parameters["peerId"] ?: run {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@put
                }
                val req = call.receive<ChatFolderStateRequest>()
                val res = repo.updateChatFolderStateWithRls(
                    ownerUserId = userId,
                    deviceFpHash = dfp,
                    peerUserId = peerId,
                    isArchived = req.isArchived,
                    isLocked = req.isLocked,
                    requestStatus = req.requestStatus
                ) ?: run {
                    call.respond(HttpStatusCode.BadRequest, SanitizedErrorResponse())
                    return@put
                }
                call.respond(HttpStatusCode.OK, res)
            }

            post("/chats/locked/reset") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject ?: run {
                    call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
                    return@post
                }
                val dfp = principal.getClaim("dfp", String::class) ?: ""
                val clearedCount = repo.resetLockedChatsWithRls(userId, dfp)
                call.respond(HttpStatusCode.OK, ResetLockedChatsResponse(ok = true, clearedPeersCount = clearedCount))
            }

            webSocket("/ws/chat") {
                val principal = call.principal<JWTPrincipal>()
                val userId = principal?.subject
                val dfp = principal?.getClaim("dfp", String::class) ?: ""
                if (userId.isNullOrBlank()) {
                    close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "Unauthorized"))
                    return@webSocket
                }
                wsHub.register(userId, this)
                try {
                    for (frame in incoming) {
                        val text = (frame as? Frame.Text)?.readText() ?: continue
                        val reqFrame = runCatching { wsJson.decodeFromString<WsChatFrame>(text) }.getOrNull() ?: continue
                        when (reqFrame.type) {
                            "SEND_MESSAGE" -> {
                                val msg = reqFrame.message ?: continue
                                val recipient = msg.recipientUserId
                                if (msg.ciphertextB64.isBlank() || (msg.ciphertextType != 2 && msg.ciphertextType != 3)) continue
                                val saved = repo.sendEncryptedMessageWithRls(
                                    senderUserId = userId,
                                    deviceFpHash = dfp,
                                    recipientUserId = recipient,
                                    req = SendEncryptedMessageRequest(
                                        clientMsgId = msg.clientMsgId,
                                        recipientUserId = recipient,
                                        ciphertextB64 = msg.ciphertextB64,
                                        ciphertextType = msg.ciphertextType,
                                        senderDeviceId = msg.senderDeviceId,
                                        replyToMessageId = msg.replyToMessageId,
                                        disappearingSeconds = msg.disappearingSeconds
                                    )
                                ) ?: continue
                                wsHub.sendToUser(recipient, WsChatFrame(type = "MESSAGE_NEW", message = saved))
                                wsHub.sendToUser(userId, WsChatFrame(type = "MESSAGE_ACK", message = saved))
                            }
                            "RECEIPT" -> {
                                val senderId = reqFrame.peerUserId ?: continue
                                val state = if (reqFrame.deliveryState == "READ") "READ" else "DELIVERED"
                                val (updatedIds, _) = repo.updateReceiptsWithRls(
                                    viewerUserId = userId,
                                    deviceFpHash = dfp,
                                    peerUserId = senderId,
                                    messageIds = reqFrame.messageIds.take(100),
                                    targetState = state
                                )
                                if (updatedIds.isNotEmpty()) {
                                    wsHub.sendToUser(
                                        senderId,
                                        WsChatFrame(
                                            type = "RECEIPT_UPDATE",
                                            peerUserId = userId,
                                            messageIds = updatedIds,
                                            deliveryState = state
                                        )
                                    )
                                }
                            }
                        }
                    }
                } finally {
                    wsHub.unregister(userId, this)
                }
            }
        }
    }
}
