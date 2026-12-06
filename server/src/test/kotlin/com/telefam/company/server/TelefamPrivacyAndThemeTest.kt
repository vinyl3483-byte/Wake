package com.telefam.company.server

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TelefamPrivacyAndThemeTest {

    @Test
    fun privacyValidationNormalizesEveryoneAndRejectsInvalidValues() {
        val valid = TelefamProfileSanitizer.validateAndSanitizePrivacyRequest(
            UpdatePrivacySettingsRequest(
                whoCanScreenshot = "NOBODY",
                lastSeen = "EVERYONE",
                onlineIndicators = "anyone",
                typingIndicators = "Nobody",
                deliveryStatus = false,
                readReceipt = true,
                forwardMessage = "NOBODY",
                copyMessages = "ANYONE",
                saveMedia = "NOBODY",
                messageRequest = false,
                callPermission = "NOBODY"
            )
        )
        assertNotNull(valid)
        assertEquals(PrivacyAudience.NOBODY, valid!!.whoCanScreenshot)
        assertEquals(PrivacyAudience.ANYONE, valid.lastSeen)
        assertEquals(PrivacyAudience.ANYONE, valid.onlineIndicators)
        assertEquals(PrivacyAudience.NOBODY, valid.typingIndicators)
        assertFalse(valid.deliveryStatus)
        assertTrue(valid.readReceipt)
        assertEquals(PrivacyAudience.NOBODY, valid.callPermission)

        val invalid = TelefamProfileSanitizer.validateAndSanitizePrivacyRequest(
            UpdatePrivacySettingsRequest(whoCanScreenshot = "<script>alert(1)</script>")
        )
        assertNull(invalid)
    }

    @Test
    fun themeAndBubbleAllowlistValidationWorks() {
        assertTrue(TelefamProfileSanitizer.isValidThemePreset("antelope_sunbeam"))
        assertTrue(TelefamProfileSanitizer.isValidThemePreset("golden_spiral"))
        assertFalse(TelefamProfileSanitizer.isValidThemePreset("../../etc/passwd"))
        assertEquals("classic_telefam", TelefamProfileSanitizer.sanitizeThemePreset("bad_theme"))

        assertEquals(10, TelefamProfileSanitizer.ALLOWED_BUBBLE_STYLES.size)
        assertTrue(TelefamProfileSanitizer.isValidBubbleStyle("emerald_aurora"))
        assertFalse(TelefamProfileSanitizer.isValidBubbleStyle("malicious_bubble"))
        assertEquals("crimson_classic", TelefamProfileSanitizer.sanitizeBubbleStyle("unknown"))
    }

    @Test
    fun privacyAndAppearanceIsolatePerUserInRepository() = runBlocking {
        val repo = InMemoryEncryptedRepository()
        val u1Saved = repo.upsertPrivacySettingsWithRls(
            userId = "user-1",
            deviceFpHash = "dev-1",
            settings = PrivacySettingsDto(
                whoCanScreenshot = PrivacyAudience.NOBODY,
                lastSeen = PrivacyAudience.NOBODY,
                deliveryStatus = false,
                readReceipt = false,
                messageRequest = false
            )
        )
        assertEquals(PrivacyAudience.NOBODY, u1Saved.whoCanScreenshot)
        assertFalse(u1Saved.deliveryStatus)

        // Different user retains isolated defaults
        val u2Default = repo.getPrivacySettingsWithRls("user-2", "dev-2")
        assertEquals(PrivacyAudience.ANYONE, u2Default.whoCanScreenshot)
        assertTrue(u2Default.deliveryStatus)

        repo.upsertUserAppearancePreferences(
            "user-1",
            "dev-1",
            UserPreferencesPayload(
                themeMode = ThemePreferenceMode.DARK,
                themePresetId = "emerald_island",
                bubbleStyleId = "royal_amethyst"
            )
        )
        val u1Prefs = repo.getUserAppearancePreferences("user-1", "dev-1")
        assertEquals("emerald_island", u1Prefs.themePresetId)
        assertEquals("royal_amethyst", u1Prefs.bubbleStyleId)
        assertEquals("classic_telefam", repo.getUserAppearancePreferences("user-2", "dev-2").themePresetId)
    }
}
