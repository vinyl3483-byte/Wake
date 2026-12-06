package com.telefam.company.app

import com.telefam.company.app.chat.ChatConversationUi
import com.telefam.company.app.data.local.PrivacySettingsModel
import com.telefam.company.app.media.CropViewportParams
import com.telefam.company.app.ui.auth.DefaultCountries
import com.telefam.company.app.ui.auth.HomeSubDestination
import com.telefam.company.app.ui.auth.HomeTab
import com.telefam.company.app.ui.auth.flagEmojiForIso2
import com.telefam.company.app.ui.settings.TelefamBubblePresets
import com.telefam.company.app.ui.settings.TelefamThemePresets
import com.telefam.company.app.ui.settings.findBubblePreset
import com.telefam.company.app.ui.settings.findThemePreset
import com.telefam.company.app.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TelefamAppUnitTest {
    @Test
    fun defaultCountryIsKenya254MatchingUiSpec() {
        assertEquals("+254", DefaultCountries.first().dialCode)
        assertEquals("KE", DefaultCountries.first().iso2)
        assertTrue(DefaultCountries.size >= 10)
    }

    @Test
    fun themeModeAndHomeTabRoundTripCleanly() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromCode(0))
        assertEquals(ThemeMode.DARK, ThemeMode.fromCode(1))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromCode(2))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromCode(99))

        assertEquals(HomeTab.CHATS, HomeTab.fromIndex(0))
        assertEquals(HomeTab.CONTACTS, HomeTab.fromIndex(1))
        assertEquals(HomeTab.POST, HomeTab.fromIndex(2))
        assertEquals(HomeTab.FEEDS, HomeTab.fromIndex(3))
        assertEquals(HomeTab.PROFILE, HomeTab.fromIndex(4))
        assertEquals(HomeTab.CHATS, HomeTab.fromIndex(42))
    }

    @Test
    fun iso2FlagEmojiAndCropDefaultsWork() {
        assertEquals("\uD83C\uDDF0\uD83C\uDDEA", flagEmojiForIso2("ke"))
        assertEquals("\uD83C\uDDFA\uD83C\uDDF8", flagEmojiForIso2("US"))
        assertEquals("\uD83C\uDDF0\uD83C\uDDEA", flagEmojiForIso2("invalid"))
        val defaults = CropViewportParams()
        assertEquals(1f, defaults.zoom, 0.001f)
    }

    @Test
    fun themesBubblesAndPrivacyDefaultsMatchCatalogContracts() {
        assertEquals(29, TelefamThemePresets.size)
        assertEquals(29, TelefamThemePresets.map { it.id }.toSet().size)
        assertEquals("classic_telefam", findThemePreset("unknown_id").id)

        assertEquals(10, TelefamBubblePresets.size)
        assertEquals(10, TelefamBubblePresets.map { it.id }.toSet().size)
        assertEquals(10, TelefamBubblePresets.map { it.decoration }.toSet().size)
        assertEquals("crimson_classic", findBubblePreset("unknown_bubble").id)

        val privacy = PrivacySettingsModel()
        assertEquals("ANYONE", privacy.whoCanScreenshot)
        assertEquals("ANYONE", privacy.lastSeen)
        assertTrue(privacy.deliveryStatus)
        assertTrue(privacy.readReceipt)
        assertTrue(privacy.messageRequest)
    }

    @Test
    fun chatFoldersPartitionMainArchivedLockedAndRequestsCleanly() {
        val convs = listOf(
            ChatConversationUi(peerUserId = "main_1", displayName = "Alice", requestStatus = "ACCEPTED"),
            ChatConversationUi(peerUserId = "arch_1", displayName = "Bob", isArchived = true, requestStatus = "ACCEPTED"),
            ChatConversationUi(peerUserId = "lock_1", displayName = "Charlie", isLocked = true, requestStatus = "ACCEPTED"),
            ChatConversationUi(peerUserId = "req_1", displayName = "Dana", requestStatus = "PENDING"),
            ChatConversationUi(peerUserId = "dec_1", displayName = "Eve", requestStatus = "DECLINED")
        )
        val main = convs.filter { !it.isArchived && !it.isLocked && it.requestStatus == "ACCEPTED" }
        val archived = convs.filter { it.isArchived && !it.isLocked && it.requestStatus == "ACCEPTED" }
        val locked = convs.filter { it.isLocked && it.requestStatus == "ACCEPTED" }
        val requests = convs.filter { it.requestStatus == "PENDING" }

        assertEquals(listOf("main_1"), main.map { it.peerUserId })
        assertEquals(listOf("arch_1"), archived.map { it.peerUserId })
        assertEquals(listOf("lock_1"), locked.map { it.peerUserId })
        assertEquals(listOf("req_1"), requests.map { it.peerUserId })
        assertTrue(HomeSubDestination.entries.contains(HomeSubDestination.ARCHIVED_CHATS))
        assertTrue(HomeSubDestination.entries.contains(HomeSubDestination.MESSAGE_REQUESTS))
        assertTrue(HomeSubDestination.entries.contains(HomeSubDestination.LOCKED_CHATS))
    }
}
