#include "telefam_settings.hpp"

#include <algorithm>
#include <cctype>
#include <unordered_set>

namespace telefam::settings {

namespace {

std::string normalize_token(const std::string& raw) {
    std::string out;
    out.reserve(raw.size());
    for (unsigned char c : raw) {
        if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_') {
            out.push_back(static_cast<char>(c));
        } else if (c >= 'A' && c <= 'Z') {
            out.push_back(static_cast<char>(std::tolower(c)));
        }
        if (out.size() >= 48) break;
    }
    return out;
}

const std::unordered_set<std::string>& allowed_themes() {
    static const std::unordered_set<std::string> kThemes = {
        "classic_telefam",
        // Landscapes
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
        // Wildlife
        "golden_macaque",
        "alpine_meadow_horse",
        "soaring_eagle",
        "emerald_duck_pond",
        "barbet_bark",
        "golden_sparrow",
        "flamingo_lagoon",
        "azure_honeybee",
        // Architecture
        "golden_spiral",
        "sunlit_monolith",
        "brutalist_rotunda",
        "glass_atrium",
        "serpentine_stone",
        "sculpted_stairwell",
        "diamond_facade",
        "amber_colonnade",
        "sky_lattice"
    };
    return kThemes;
}

const std::unordered_set<std::string>& allowed_bubbles() {
    static const std::unordered_set<std::string> kBubbles = {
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
    };
    return kBubbles;
}

} // namespace

std::string sanitize_privacy_audience(const std::string& raw) {
    std::string upper;
    upper.reserve(raw.size());
    for (unsigned char c : raw) {
        if (!std::isspace(c)) {
            upper.push_back(static_cast<char>(std::toupper(c)));
        }
    }
    if (upper == "NOBODY" || upper == "NONE" || upper == "OFF") {
        return "NOBODY";
    }
    return "ANYONE";
}

std::string sanitize_theme_preset(const std::string& raw) {
    std::string token = normalize_token(raw);
    const auto& themes = allowed_themes();
    if (themes.find(token) != themes.end()) {
        return token;
    }
    return "classic_telefam";
}

std::string sanitize_bubble_style(const std::string& raw) {
    std::string token = normalize_token(raw);
    const auto& bubbles = allowed_bubbles();
    if (bubbles.find(token) != bubbles.end()) {
        return token;
    }
    return "crimson_classic";
}

std::string sanitize_settings_error(int http_status, const std::string& /*internal_code*/) {
    if (http_status == 429) {
        return "An error has occurred. Try again later.";
    }
    return "An error has occurred. Please try again.";
}

} // namespace telefam::settings
