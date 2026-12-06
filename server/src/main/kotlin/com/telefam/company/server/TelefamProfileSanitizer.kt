package com.telefam.company.server

import java.security.SecureRandom

object TelefamProfileSanitizer {

    private val rng = SecureRandom()

    private val phoneFriendlyNames = listOf(
        "Telefam User",
        "Telefam Explorer",
        "Telefam Friend",
        "Telefam Spark",
        "Telefam Star"
    )

    private val usernameForbidden = setOf(
        "admin", "administrator", "root", "support", "telefam", "system", "security", "official"
    )

    fun sanitizeDisplayName(raw: String): String {
        val clean = sanitizeTextCodepoints(raw, allowNewlines = false, maxCodepoints = 40)
        return clean.ifBlank { "Telefam User" }
    }

    fun sanitizeUsername(raw: String): String {
        val cleaned = buildString {
            for (ch in raw.trim()) {
                if (ch == '@' && isEmpty()) continue
                when (ch) {
                    in 'a'..'z', in '0'..'9', '_' -> append(ch)
                    in 'A'..'Z' -> append(ch.lowercaseChar())
                }
                if (length >= 20) break
            }
        }
        if (cleaned.length < 3 || cleaned in usernameForbidden) {
            return generateRandomTeleUsername()
        }
        return "@$cleaned"
    }

    fun isUsernameValidInput(raw: String): Boolean {
        val body = raw.trim().removePrefix("@").lowercase()
        if (body.length !in 3..20) return false
        if (body in usernameForbidden) return false
        return body.all { it in 'a'..'z' || it in '0'..'9' || it == '_' }
    }

    fun sanitizeBio(raw: String): String {
        return sanitizeTextCodepoints(raw, allowNewlines = true, maxCodepoints = 160)
    }

    fun sanitizeCountryCode(raw: String): String {
        val letters = raw.filter { it in 'A'..'Z' || it in 'a'..'z' }.uppercase()
        return if (letters.length == 2) letters else "KE"
    }

    fun countryFromPhoneE164(e164: String): String {
        return when {
            e164.startsWith("+254") -> "KE"
            e164.startsWith("+255") -> "TZ"
            e164.startsWith("+256") -> "UG"
            e164.startsWith("+250") -> "RW"
            e164.startsWith("+234") -> "NG"
            e164.startsWith("+27") -> "ZA"
            e164.startsWith("+44") -> "GB"
            e164.startsWith("+91") -> "IN"
            e164.startsWith("+971") -> "AE"
            e164.startsWith("+49") -> "DE"
            e164.startsWith("+33") -> "FR"
            e164.startsWith("+1") -> "US"
            else -> "KE"
        }
    }

    fun generateRandomTeleUsername(): String {
        val num = rng.nextInt(9000) + 1000
        return "@tele$num"
    }

    fun generatePhoneDisplayName(): String {
        return phoneFriendlyNames[rng.nextInt(phoneFriendlyNames.size)]
    }

    fun extractEmailPrefixDisplayName(email: String): String {
        val prefix = email.substringBefore('@').ifBlank { "Telefam User" }
        val clean = sanitizeTextCodepoints(prefix, allowNewlines = false, maxCodepoints = 30)
            .ifBlank { "Telefam User" }
        return clean.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }

    fun extractEmailPrefixUsername(email: String): String {
        val prefix = email.substringBefore('@')
        val candidate = sanitizeUsername(prefix)
        val suffix = rng.nextInt(90) + 10
        val trimmedBody = candidate.removePrefix("@").take(17)
        return "@$trimmedBody$suffix"
    }

    private fun sanitizeTextCodepoints(
        raw: String,
        allowNewlines: Boolean,
        maxCodepoints: Int
    ): String {
        val sb = StringBuilder()
        var i = 0
        var count = 0
        while (i < raw.length && count < maxCodepoints) {
            val cp = raw.codePointAt(i)
            val charCount = Character.charCount(cp)
            i += charCount

            // Block bidi/invisible spoofing codepoints
            val isSpoofing = (cp in 0x200B..0x200F) ||
                (cp in 0x202A..0x202E) ||
                (cp in 0x2066..0x2069) ||
                cp == 0xFEFF
            if (isSpoofing) continue

            // Block ASCII control chars except optional newline
            if (cp < 0x20 || cp == 0x7F) {
                if (allowNewlines && cp == '\n'.code) {
                    sb.append('\n')
                    count++
                }
                continue
            }

            // Strip HTML tag delimiters to prevent XSS/markup injection
            if (cp == '<'.code || cp == '>'.code) continue

            sb.appendCodePoint(cp)
            count++
        }
        return sb.toString().trim()
    }

    fun sanitizeNickname(raw: String): String {
        return sanitizeTextCodepoints(raw, allowNewlines = false, maxCodepoints = 36)
    }

    fun sanitizeSearchQuery(raw: String): String {
        return sanitizeTextCodepoints(raw, allowNewlines = false, maxCodepoints = 64)
    }

    fun sanitizeReportReason(raw: String): String {
        return sanitizeTextCodepoints(raw, allowNewlines = false, maxCodepoints = 64)
    }

    fun sanitizeReportDetails(raw: String): String {
        return sanitizeTextCodepoints(raw, allowNewlines = true, maxCodepoints = 500)
    }

    val ALLOWED_THEME_PRESETS = setOf(
        "classic_telefam",
        "dolomite_peaks",
        "glacier_horizon",
        "autumn_valley",
        "basalt_canyon",
        "antelope_sunbeam",
        "redwood_canopy",
        "pacific_cliffs",
        "emerald_island",
        "meadow_grove",
        "twilight_boat",
        "misty_tundra",
        "golden_macaque",
        "alpine_meadow_horse",
        "soaring_eagle",
        "emerald_duck_pond",
        "barbet_bark",
        "golden_sparrow",
        "flamingo_lagoon",
        "azure_honeybee",
        "golden_spiral",
        "sunlit_monolith",
        "brutalist_rotunda",
        "glass_atrium",
        "serpentine_stone",
        "sculpted_stairwell",
        "diamond_facade",
        "amber_colonnade",
        "sky_lattice"
    )

    val ALLOWED_BUBBLE_STYLES = setOf(
        "crimson_classic",
        "emerald_aurora",
        "ocean_glass",
        "sunset_coral",
        "royal_amethyst",
        "midnight_gold",
        "sakura_blush",
        "cyber_mint",
        "desert_terracotta",
        "arctic_pearl"
    )

    fun isValidThemePreset(raw: String): Boolean {
        return raw.trim().lowercase() in ALLOWED_THEME_PRESETS
    }

    fun sanitizeThemePreset(raw: String): String {
        val clean = raw.trim().lowercase()
        return if (clean in ALLOWED_THEME_PRESETS) clean else "classic_telefam"
    }

    fun isValidBubbleStyle(raw: String): Boolean {
        return raw.trim().lowercase() in ALLOWED_BUBBLE_STYLES
    }

    fun sanitizeBubbleStyle(raw: String): String {
        val clean = raw.trim().lowercase()
        return if (clean in ALLOWED_BUBBLE_STYLES) clean else "crimson_classic"
    }

    fun parsePrivacyAudienceStrict(raw: String): PrivacyAudience? {
        return when (raw.trim().uppercase()) {
            "ANYONE", "EVERYONE" -> PrivacyAudience.ANYONE
            "NOBODY", "NONE" -> PrivacyAudience.NOBODY
            else -> null
        }
    }

    fun validateAndSanitizePrivacyRequest(req: UpdatePrivacySettingsRequest): PrivacySettingsDto? {
        val screenshot = parsePrivacyAudienceStrict(req.whoCanScreenshot) ?: return null
        val lastSeen = parsePrivacyAudienceStrict(req.lastSeen) ?: return null
        val online = parsePrivacyAudienceStrict(req.onlineIndicators) ?: return null
        val typing = parsePrivacyAudienceStrict(req.typingIndicators) ?: return null
        val forward = parsePrivacyAudienceStrict(req.forwardMessage) ?: return null
        val copy = parsePrivacyAudienceStrict(req.copyMessages) ?: return null
        val save = parsePrivacyAudienceStrict(req.saveMedia) ?: return null
        val call = parsePrivacyAudienceStrict(req.callPermission) ?: return null

        return PrivacySettingsDto(
            whoCanScreenshot = screenshot,
            lastSeen = lastSeen,
            onlineIndicators = online,
            typingIndicators = typing,
            deliveryStatus = req.deliveryStatus,
            readReceipt = req.readReceipt,
            forwardMessage = forward,
            copyMessages = copy,
            saveMedia = save,
            messageRequest = req.messageRequest,
            callPermission = call
        )
    }
}
