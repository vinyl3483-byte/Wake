#include "telefam_profile.hpp"
#include "telefam_crypto.hpp"

#include <algorithm>
#include <cctype>
#include <cstdio>
#include <cstring>

namespace telefam::profile {

namespace {

// Strips ASCII control chars, HTML tag delimiters, and directional spoofing codepoints while preserving UTF-8 emojis.
std::string sanitize_utf8_text(const std::string& raw, bool allow_newline, size_t max_codepoints) {
    std::string out;
    out.reserve(raw.size());
    size_t i = 0;
    size_t cp_count = 0;

    while (i < raw.size() && cp_count < max_codepoints) {
        uint8_t b0 = static_cast<uint8_t>(raw[i]);
        if (b0 < 0x80u) {
            char c = static_cast<char>(b0);
            ++i;
            if (b0 < 0x20u || b0 == 0x7Fu) {
                if (allow_newline && c == '\n') {
                    out.push_back('\n');
                    ++cp_count;
                }
                continue;
            }
            if (c == '<' || c == '>') {
                continue;
            }
            out.push_back(c);
            ++cp_count;
        } else if ((b0 & 0xE0u) == 0xC0u && i + 1 < raw.size()) {
            uint8_t b1 = static_cast<uint8_t>(raw[i + 1]);
            if ((b1 & 0xC0u) == 0x80u) {
                out.push_back(static_cast<char>(b0));
                out.push_back(static_cast<char>(b1));
                ++cp_count;
            }
            i += 2;
        } else if ((b0 & 0xF0u) == 0xE0u && i + 2 < raw.size()) {
            uint8_t b1 = static_cast<uint8_t>(raw[i + 1]);
            uint8_t b2 = static_cast<uint8_t>(raw[i + 2]);
            if ((b1 & 0xC0u) == 0x80u && (b2 & 0xC0u) == 0x80u) {
                uint32_t cp = ((b0 & 0x0Fu) << 12) | ((b1 & 0x3Fu) << 6) | (b2 & 0x3Fu);
                // Block bidi/invisible spoofing controls (U+200B..U+200F, U+202A..U+202E, U+2066..U+2069)
                bool is_spoof = (cp >= 0x200Bu && cp <= 0x200Fu) ||
                                (cp >= 0x202Au && cp <= 0x202Eu) ||
                                (cp >= 0x2066u && cp <= 0x2069u);
                if (!is_spoof) {
                    out.push_back(static_cast<char>(b0));
                    out.push_back(static_cast<char>(b1));
                    out.push_back(static_cast<char>(b2));
                    ++cp_count;
                }
            }
            i += 3;
        } else if ((b0 & 0xF8u) == 0xF0u && i + 3 < raw.size()) {
            uint8_t b1 = static_cast<uint8_t>(raw[i + 1]);
            uint8_t b2 = static_cast<uint8_t>(raw[i + 2]);
            uint8_t b3 = static_cast<uint8_t>(raw[i + 3]);
            if ((b1 & 0xC0u) == 0x80u && (b2 & 0xC0u) == 0x80u && (b3 & 0xC0u) == 0x80u) {
                out.push_back(static_cast<char>(b0));
                out.push_back(static_cast<char>(b1));
                out.push_back(static_cast<char>(b2));
                out.push_back(static_cast<char>(b3));
                ++cp_count;
            }
            i += 4;
        } else {
            ++i;
        }
    }

    // Trim leading/trailing ASCII whitespace
    size_t start = 0;
    while (start < out.size() && std::isspace(static_cast<unsigned char>(out[start]))) ++start;
    size_t end = out.size();
    while (end > start && std::isspace(static_cast<unsigned char>(out[end - 1]))) --end;
    return out.substr(start, end - start);
}

std::string upper_iso2(const std::string& raw) {
    std::string out;
    for (unsigned char c : raw) {
        if (std::isalpha(c)) {
            out.push_back(static_cast<char>(std::toupper(c)));
        }
    }
    return (out.size() == 2) ? out : "";
}

} // namespace

std::string sanitize_display_name(const std::string& raw) {
    std::string clean = sanitize_utf8_text(raw, false, 40);
    return clean.empty() ? "Telefam User" : clean;
}

std::string sanitize_username(const std::string& raw) {
    std::string clean;
    clean.reserve(21);
    for (unsigned char c : raw) {
        if (c == '@' && clean.empty()) continue;
        if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_') {
            clean.push_back(static_cast<char>(c));
        } else if (c >= 'A' && c <= 'Z') {
            clean.push_back(static_cast<char>(std::tolower(c)));
        }
        if (clean.size() >= 20) break;
    }
    if (clean.size() < 3) {
        return generate_random_tele_username();
    }
    return "@" + clean;
}

std::string sanitize_bio(const std::string& raw) {
    return sanitize_utf8_text(raw, true, 160);
}

std::string sanitize_gender(const std::string& raw) {
    std::string upper;
    for (unsigned char c : raw) {
        if (!std::isspace(c)) upper.push_back(static_cast<char>(std::toupper(c)));
    }
    if (upper == "FEMALE" || upper == "MALE" || upper == "NON_BINARY" || upper == "OTHER") {
        return upper;
    }
    return "UNSPECIFIED";
}

std::string sanitize_country_code(const std::string& raw) {
    std::string iso = upper_iso2(raw);
    return iso.empty() ? "KE" : iso;
}

std::string detect_country_from_signals(
    const std::string& sim_iso,
    const std::string& network_iso,
    const std::string& locale_iso,
    const std::string& timezone_id
) {
    std::string sim = upper_iso2(sim_iso);
    if (!sim.empty()) return sim;
    std::string net = upper_iso2(network_iso);
    if (!net.empty()) return net;

    if (timezone_id.find("Nairobi") != std::string::npos) return "KE";
    if (timezone_id.find("Kampala") != std::string::npos) return "UG";
    if (timezone_id.find("Dar_es_Salaam") != std::string::npos) return "TZ";
    if (timezone_id.find("Kigali") != std::string::npos) return "RW";
    if (timezone_id.find("Lagos") != std::string::npos) return "NG";
    if (timezone_id.find("Johannesburg") != std::string::npos) return "ZA";
    if (timezone_id.find("London") != std::string::npos) return "GB";
    if (timezone_id.find("Dubai") != std::string::npos) return "AE";
    if (timezone_id.find("Kolkata") != std::string::npos || timezone_id.find("Calcutta") != std::string::npos) return "IN";
    if (timezone_id.find("New_York") != std::string::npos || timezone_id.find("Los_Angeles") != std::string::npos ||
        timezone_id.find("Chicago") != std::string::npos) return "US";

    std::string loc = upper_iso2(locale_iso);
    if (!loc.empty()) return loc;
    return "KE";
}

std::string country_from_phone_e164(const std::string& e164) {
    if (e164.rfind("+254", 0) == 0) return "KE";
    if (e164.rfind("+255", 0) == 0) return "TZ";
    if (e164.rfind("+256", 0) == 0) return "UG";
    if (e164.rfind("+250", 0) == 0) return "RW";
    if (e164.rfind("+234", 0) == 0) return "NG";
    if (e164.rfind("+27", 0) == 0) return "ZA";
    if (e164.rfind("+44", 0) == 0) return "GB";
    if (e164.rfind("+91", 0) == 0) return "IN";
    if (e164.rfind("+971", 0) == 0) return "AE";
    if (e164.rfind("+49", 0) == 0) return "DE";
    if (e164.rfind("+33", 0) == 0) return "FR";
    if (e164.rfind("+1", 0) == 0) return "US";
    return "KE";
}

std::string generate_random_tele_username() {
    uint8_t rnd[4]{};
    crypto::random_bytes(rnd, sizeof(rnd));
    uint32_t num = ((static_cast<uint32_t>(rnd[0]) << 8) | rnd[1]) % 9000u + 1000u;
    char buf[16];
    std::snprintf(buf, sizeof(buf), "@tele%04u", num);
    return std::string(buf);
}

std::string generate_phone_display_name() {
    static const char* kNames[] = {
        "Telefam Explorer",
        "Telefam User",
        "Telefam Friend",
        "Telefam Spark",
        "Telefam Star"
    };
    uint8_t b = 0;
    crypto::random_bytes(&b, 1);
    return kNames[b % 5];
}

std::string extract_email_prefix_display_name(const std::string& email) {
    size_t at = email.find('@');
    std::string prefix = (at == std::string::npos) ? email : email.substr(0, at);
    std::string clean = sanitize_utf8_text(prefix, false, 30);
    if (clean.empty()) return "Telefam User";
    if (clean[0] >= 'a' && clean[0] <= 'z') {
        clean[0] = static_cast<char>(std::toupper(static_cast<unsigned char>(clean[0])));
    }
    return clean;
}

std::string extract_email_prefix_username(const std::string& email) {
    size_t at = email.find('@');
    std::string prefix = (at == std::string::npos) ? email : email.substr(0, at);
    return sanitize_username(prefix);
}

bool validate_image_magic_and_extension(
    const std::string& extension,
    const uint8_t* bytes,
    size_t len,
    size_t max_bytes
) {
    if (!bytes || len < 12 || len > max_bytes) return false;
    std::string ext;
    for (unsigned char c : extension) {
        ext.push_back(static_cast<char>(std::tolower(c)));
    }
    if (ext != "jpg" && ext != "jpeg" && ext != "png" && ext != "webp") {
        return false;
    }

    bool is_jpeg = (bytes[0] == 0xFFu && bytes[1] == 0xD8u && bytes[2] == 0xFFu);
    bool is_png = (bytes[0] == 0x89u && bytes[1] == 0x50u && bytes[2] == 0x4Eu && bytes[3] == 0x47u &&
                   bytes[4] == 0x0Du && bytes[5] == 0x0Au && bytes[6] == 0x1Au && bytes[7] == 0x0Au);
    bool is_webp = (bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F' &&
                    bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P');

    if ((ext == "jpg" || ext == "jpeg") && is_jpeg) return true;
    if (ext == "png" && is_png) return true;
    if (ext == "webp" && is_webp) return true;
    return false;
}

std::string compute_media_fingerprint(const uint8_t* bytes, size_t len) {
    if (!bytes || len == 0) return "";
    auto digest = crypto::sha256(bytes, len);
    return crypto::to_hex(digest.data(), digest.size());
}

std::string generate_random_media_id(const std::string& ext) {
    uint8_t rnd[16]{};
    crypto::random_bytes(rnd, sizeof(rnd));
    std::string clean_ext;
    for (unsigned char c : ext) {
        if (std::isalnum(c)) clean_ext.push_back(static_cast<char>(std::tolower(c)));
    }
    if (clean_ext != "jpg" && clean_ext != "jpeg" && clean_ext != "png" && clean_ext != "webp") {
        clean_ext = "jpg";
    }
    return "tf_" + crypto::to_hex(rnd, sizeof(rnd)) + "." + clean_ext;
}

bool encrypt_blob(
    const std::array<uint8_t, 32>& master_key,
    const std::string& aad,
    const std::vector<uint8_t>& plaintext,
    std::vector<uint8_t>& out_encrypted
) {
    std::array<uint8_t, crypto::kChaChaNonceSize> nonce{};
    if (!crypto::random_bytes(nonce.data(), nonce.size())) return false;
    std::vector<uint8_t> aad_bytes(aad.begin(), aad.end());
    std::vector<uint8_t> ct;
    if (!crypto::chacha20_poly1305_encrypt(master_key, nonce, aad_bytes, plaintext, ct)) {
        return false;
    }
    out_encrypted.clear();
    out_encrypted.reserve(nonce.size() + ct.size());
    out_encrypted.insert(out_encrypted.end(), nonce.begin(), nonce.end());
    out_encrypted.insert(out_encrypted.end(), ct.begin(), ct.end());
    crypto::secure_wipe(ct);
    return true;
}

bool decrypt_blob(
    const std::array<uint8_t, 32>& master_key,
    const std::string& aad,
    const std::vector<uint8_t>& encrypted,
    std::vector<uint8_t>& out_plaintext
) {
    if (encrypted.size() < crypto::kChaChaNonceSize + crypto::kPoly1305TagSize) return false;
    std::array<uint8_t, crypto::kChaChaNonceSize> nonce{};
    std::memcpy(nonce.data(), encrypted.data(), crypto::kChaChaNonceSize);
    std::vector<uint8_t> ct(encrypted.begin() + crypto::kChaChaNonceSize, encrypted.end());
    std::vector<uint8_t> aad_bytes(aad.begin(), aad.end());
    bool ok = crypto::chacha20_poly1305_decrypt(master_key, nonce, aad_bytes, ct, out_plaintext);
    crypto::secure_wipe(ct);
    return ok;
}

} // namespace telefam::profile
