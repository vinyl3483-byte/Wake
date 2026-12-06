package com.telefam.company.server

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import javax.imageio.ImageIO

class TelefamProfileAndMediaTest {

    @Test
    fun sanitizeDisplayNamePreservesEmojisAndStripsMarkup() {
        val clean = TelefamProfileSanitizer.sanitizeDisplayName("  <script>Lavoo</script> \uD83D\uDE80✨  ")
        assertTrue(clean.contains("Lavoo"))
        assertTrue(clean.contains("\uD83D\uDE80"))
        assertFalse(clean.contains("<"))
        assertFalse(clean.contains(">"))
    }

    @Test
    fun phoneAndGoogleAutoGenerateExpectedProfiles() = runBlocking {
        val repo = InMemoryEncryptedRepository()
        val phoneProfile = repo.ensureDefaultProfile(
            userId = "u-phone-1",
            channel = AuthChannel.PHONE,
            plainIdentifier = "+254712345678",
            detectedCountryCode = "US"
        )
        assertTrue(phoneProfile.username.startsWith("@tele"))
        assertEquals("KE", phoneProfile.countryCode)
        assertTrue(phoneProfile.countryTrustedByPhone)

        val googleProfile = repo.ensureDefaultProfile(
            userId = "u-google-1",
            channel = AuthChannel.GOOGLE,
            plainIdentifier = "lavoomaxine@gmail.com",
            detectedCountryCode = "US"
        )
        assertEquals("Lavoomaxine", googleProfile.displayName)
        assertTrue(googleProfile.username.startsWith("@lavoomaxine"))
        assertEquals("US", googleProfile.countryCode)
        assertFalse(googleProfile.countryTrustedByPhone)
    }

    @Test
    fun backgroundMediaCapsAtFiveAndIsolatesPerUser() = runBlocking {
        val repo = InMemoryEncryptedRepository()
        repo.ensureDefaultProfile("user-a", AuthChannel.PHONE, "+254700000001", "KE")
        repo.ensureDefaultProfile("user-b", AuthChannel.PHONE, "+254700000002", "KE")

        var evictedId: String? = null
        repeat(6) { idx ->
            val media = StoredMediaObject(
                mediaId = "tf_0000000000000000000000000000000$idx.jpg",
                userId = "user-a",
                kind = MediaKind.BACKGROUND,
                sha256Fingerprint = "fp$idx",
                mimeType = "image/jpeg",
                byteSize = 1024,
                storageKey = "tf_0000000000000000000000000000000$idx.jpg"
            )
            val (_, ev) = repo.addBackgroundWithRls("user-a", "dev1", media)
            evictedId = ev
        }
        val profile = repo.getProfileWithRls("user-a", "dev1")
        assertNotNull(profile)
        assertEquals(5, profile!!.backgroundMediaIds.size)
        assertEquals("tf_00000000000000000000000000000000.jpg", evictedId)
        assertNull(repo.getMediaObjectWithRls("user-a", "dev1", evictedId!!))
        assertNotNull(repo.getMediaObjectWithRls("user-b", "dev2", profile.backgroundMediaIds.first()))
        assertTrue(repo.blockUserWithRls("user-a", "dev1", "user-b"))
        assertNull(repo.getMediaObjectWithRls("user-b", "dev2", profile.backgroundMediaIds.first()))
    }

    @Test
    fun mediaSanitizerReencodesPngStrippingMetadataAndRejectsInvalidBytes() {
        val tempRoot = Files.createTempDirectory("telefam_media_test")
        val sanitizer = TelefamMediaSanitizer(tempRoot)

        // Valid 64x64 PNG -> re-encoded to compressed JPEG with random ID
        val img = BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB).apply {
            val g = createGraphics()
            g.color = Color.RED
            g.fillRect(0, 0, 64, 64)
            g.dispose()
        }
        val baos = ByteArrayOutputStream()
        ImageIO.write(img, "png", baos)
        val res = sanitizer.sanitizeAndStore(MediaKind.AVATAR, "png", baos.toByteArray())
        assertTrue(res.mediaId.startsWith("tf_"))
        assertTrue(res.mediaId.endsWith(".jpg"))
        assertEquals(64, res.sha256Fingerprint.length)
        assertTrue(res.compressedBytes.size >= 100)

        // Invalid executable disguised as .jpg must throw
        val fakeExe = "MZ\u0090\u0000FAKEEXECUTABLE".toByteArray()
        var rejected = false
        try {
            sanitizer.sanitizeAndStore(MediaKind.AVATAR, "jpg", fakeExe)
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)
    }
}
