package com.telefam.company.server

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.jwt.jwt
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.plugins.defaultheaders.DefaultHeaders
import io.ktor.server.plugins.forwardedheaders.XForwardedHeaders
import io.ktor.server.plugins.ratelimit.RateLimit
import io.ktor.server.plugins.ratelimit.RateLimitName
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.pingPeriod
import io.ktor.server.websocket.timeout
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

fun main() {
    val config = TelefamServerConfig.fromEnv()
    embeddedServer(Netty, port = config.port, host = "0.0.0.0") {
        configureTelefamServer(config)
    }.start(wait = true)
}

fun Application.configureTelefamServer(config: TelefamServerConfig) {
    val repository: TelefamRlsRepository = if (config.databaseUrl.isNotBlank()) {
        PostgresRlsRepository(config.databaseUrl, config.databaseUser, config.databasePassword)
    } else {
        InMemoryEncryptedRepository()
    }
    val crypto = TelefamServerCrypto(config.hmacPepper, config.masterAtRestKey)
    val rateLimiter = TelefamServerRateLimiter(repository)
    val mediaSanitizer = TelefamMediaSanitizer()
    val authService = TelefamAuthService(config, crypto, rateLimiter, repository, mediaSanitizer = mediaSanitizer)

    install(XForwardedHeaders)

    install(DefaultHeaders) {
        header("X-Content-Type-Options", "nosniff")
        header("X-Frame-Options", "DENY")
        header("Strict-Transport-Security", "max-age=31536000; includeSubDomains")
        header("Cache-Control", "no-store")
        header("Referrer-Policy", "no-referrer")
    }

    install(CORS) {
        config.allowedOrigins.forEach { origin ->
            val host = origin.removePrefix("https://").removePrefix("http://")
            val scheme = if (origin.startsWith("http://")) "http" else "https"
            allowHost(host, schemes = listOf(scheme))
        }
        allowMethod(HttpMethod.Post)
        allowMethod(HttpMethod.Get)
        allowMethod(HttpMethod.Put)
        allowMethod(HttpMethod.Delete)
        allowHeader(HttpHeaders.Authorization)
        allowHeader(HttpHeaders.ContentType)
        allowHeader("X-Telefam-Timestamp")
        allowHeader("X-Telefam-Nonce")
        allowHeader("X-Telefam-Signature")
        allowHeader("X-Telefam-Risk-Hint")
    }

    install(ContentNegotiation) {
        json(Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        })
    }

    install(WebSockets) {
        pingPeriod = 20.seconds
        timeout = 30.seconds
        maxFrameSize = 1024L * 256L
        masking = false
    }

    install(RateLimit) {
        register(RateLimitName("auth-burst")) {
            rateLimiter(limit = 20, refillPeriod = 1.minutes)
        }
    }

    install(StatusPages) {
        exception<Throwable> { call, _ ->
            // Sanitize all unhandled errors: never leak stack traces, DB errors, or internals
            call.respond(
                HttpStatusCode.InternalServerError,
                SanitizedErrorResponse(
                    ok = false,
                    code = "ERR_REQUEST_FAILED",
                    message = "An error has occurred. Please try again."
                )
            )
        }
        status(HttpStatusCode.TooManyRequests) { call, status ->
            call.respond(
                status,
                SanitizedErrorResponse(
                    ok = false,
                    code = "RATE_LIMITED",
                    message = "Please wait before requesting another code."
                )
            )
        }
        status(HttpStatusCode.NotFound, HttpStatusCode.MethodNotAllowed, HttpStatusCode.BadRequest) { call, status ->
            call.respond(
                status,
                SanitizedErrorResponse(
                    ok = false,
                    code = "ERR_REQUEST_FAILED",
                    message = "An error has occurred. Please try again."
                )
            )
        }
    }

    install(Authentication) {
        jwt("telefam-jwt") {
            verifier(
                JWT.require(Algorithm.HMAC256(config.jwtSecret))
                    .withIssuer(config.jwtIssuer)
                    .withAudience(config.jwtAudience)
                    .build()
            )
            validate { credential ->
                if (!credential.payload.subject.isNullOrBlank()) JWTPrincipal(credential.payload) else null
            }
            challenge { _, _ ->
                call.respond(HttpStatusCode.Unauthorized, SanitizedErrorResponse())
            }
        }
    }

    routing {
        get("/healthz") {
            call.respondText("ok")
        }
        registerTelefamAuthRoutes(authService)
    }
}
