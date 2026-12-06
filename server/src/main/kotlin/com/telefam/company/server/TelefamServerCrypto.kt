package com.telefam.company.server

import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class TelefamServerCrypto(
    private val hmacPepper: ByteArray,
    private val atRestKey: SecretKey
) {
    private val rng = SecureRandom()
    private val seenNonces = ConcurrentHashMap<String, Long>()

    fun generateOtp6Digits(): String {
        val value = rng.nextInt(900_000) + 100_000
        return value.toString()
    }

    fun generateSecureToken(byteLength: Int = 32): String {
        val bytes = ByteArray(byteLength)
        rng.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun blindIndex(domain: String, value: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(hmacPepper, "HmacSHA256"))
        val raw = mac.doFinal("$domain:${value.trim().lowercase()}".toByteArray(Charsets.UTF_8))
        return raw.joinToString("") { "%02x".format(it) }
    }

    fun sha256Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun constantTimeEquals(a: String, b: String): Boolean {
        return MessageDigest.isEqual(a.toByteArray(Charsets.UTF_8), b.toByteArray(Charsets.UTF_8))
    }

    fun encryptAtRest(plaintext: String, aad: String): ByteArray {
        val iv = ByteArray(12)
        rng.nextBytes(iv)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, atRestKey, GCMParameterSpec(128, iv))
        cipher.updateAAD(aad.toByteArray(Charsets.UTF_8))
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return ByteBuffer.allocate(iv.size + ciphertext.size)
            .put(iv)
            .put(ciphertext)
            .array()
    }

    fun decryptAtRest(blob: ByteArray, aad: String): String {
        if (blob.size < 28) error("Invalid encrypted payload")
        val iv = blob.copyOfRange(0, 12)
        val ct = blob.copyOfRange(12, blob.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, atRestKey, GCMParameterSpec(128, iv))
        cipher.updateAAD(aad.toByteArray(Charsets.UTF_8))
        val plain = cipher.doFinal(ct)
        return String(plain, Charsets.UTF_8)
    }

    fun verifyReplayWindow(timestampSec: Long, nonce: String, nowSec: Long): Boolean {
        if (kotlin.math.abs(nowSec - timestampSec) > 300L) return false
        if (nonce.length !in 16..128) return false
        // Prune expired nonces periodically
        if (seenNonces.size > 50_000) {
            val cutoff = nowSec - 360L
            seenNonces.entries.removeIf { it.value < cutoff }
        }
        return seenNonces.putIfAbsent(nonce, nowSec) == null
    }

    fun maskIdentifier(channel: AuthChannel, normalized: String): String {
        return when (channel) {
            AuthChannel.EMAIL, AuthChannel.GOOGLE -> {
                val at = normalized.indexOf('@')
                if (at < 2) normalized else normalized.take(2) + "***" + normalized.substring(at)
            }
            AuthChannel.PHONE -> {
                if (normalized.length <= 6) normalized else normalized.take(4) + "****" + normalized.takeLast(2)
            }
        }
    }
}
