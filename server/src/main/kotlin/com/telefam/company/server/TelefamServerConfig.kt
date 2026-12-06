package com.telefam.company.server

import java.security.SecureRandom
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

data class TelefamServerConfig(
    val port: Int,
    val jwtSecret: String,
    val jwtIssuer: String,
    val jwtAudience: String,
    val hmacPepper: ByteArray,
    val masterAtRestKey: SecretKey,
    val googleClientId: String,
    val databaseUrl: String,
    val databaseUser: String,
    val databasePassword: String,
    val allowedOrigins: Set<String>,
    val publicBaseUrl: String,
    val requireSignedEnvelope: Boolean
) {
    companion object {
        private fun randomBytes(size: Int): ByteArray {
            val out = ByteArray(size)
            SecureRandom().nextBytes(out)
            return out
        }

        private fun hexToBytes(hex: String): ByteArray {
            val clean = hex.trim()
            if (clean.length % 2 != 0) return ByteArray(0)
            return ByteArray(clean.length / 2) { i ->
                clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        }

        fun fromEnv(): TelefamServerConfig {
            val jwtSecretEnv = System.getenv("TELEFAM_JWT_SECRET")?.takeIf { it.length >= 32 }
            val jwtSecret = jwtSecretEnv ?: randomBytes(32).joinToString("") { "%02x".format(it) }

            val pepperEnv = System.getenv("TELEFAM_HMAC_PEPPER")?.takeIf { it.length >= 32 }
            val pepper = pepperEnv?.toByteArray(Charsets.UTF_8) ?: randomBytes(32)

            val masterKeyHex = System.getenv("TELEFAM_AT_REST_MASTER_KEY_HEX")?.takeIf { it.length == 64 }
            val masterKeyBytes = if (masterKeyHex != null) hexToBytes(masterKeyHex) else randomBytes(32)

            val origins = (System.getenv("TELEFAM_ALLOWED_ORIGINS") ?: "https://telefam.company")
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()

            return TelefamServerConfig(
                port = System.getenv("PORT")?.toIntOrNull() ?: 8080,
                jwtSecret = jwtSecret,
                jwtIssuer = System.getenv("TELEFAM_JWT_ISSUER") ?: "https://auth.telefam.company",
                jwtAudience = System.getenv("TELEFAM_JWT_AUDIENCE") ?: "telefam-mobile-client",
                hmacPepper = pepper,
                masterAtRestKey = SecretKeySpec(masterKeyBytes, "AES"),
                googleClientId = System.getenv("TELEFAM_GOOGLE_CLIENT_ID") ?: "",
                databaseUrl = System.getenv("DATABASE_URL") ?: "",
                databaseUser = System.getenv("DATABASE_USER") ?: "",
                databasePassword = System.getenv("DATABASE_PASSWORD") ?: "",
                allowedOrigins = origins,
                publicBaseUrl = System.getenv("TELEFAM_PUBLIC_BASE_URL") ?: "https://telefam.company",
                requireSignedEnvelope = System.getenv("TELEFAM_REQUIRE_SIGNATURE")?.toBooleanStrictOrNull() ?: false
            )
        }
    }
}
