#include "telefam_chat.hpp"
#include "telefam_crypto.hpp"

#include <algorithm>
#include <array>
#include <cctype>
#include <cstring>

namespace telefam::chat {

namespace {

bool is_valid_utf8_cont(uint8_t b) {
    return (b & 0xC0u) == 0x80u;
}

std::string sanitize_utf8_control(const std::string& raw, size_t max_bytes, bool allow_newlines) {
    std::string out;
    out.reserve(std::min(raw.size(), max_bytes));
    size_t i = 0;
    while (i < raw.size() && out.size() < max_bytes) {
        uint8_t c = static_cast<uint8_t>(raw[i]);
        if (c < 0x80u) {
            if (c == '\n') {
                if (allow_newlines && out.size() < max_bytes) {
                    out.push_back('\n');
                } else if (!allow_newlines && !out.empty() && out.back() != ' ') {
                    out.push_back(' ');
                }
            } else if (c == '\t') {
                if (out.size() < max_bytes) out.push_back(' ');
            } else if (c >= 0x20u && c != 0x7Fu) {
                out.push_back(static_cast<char>(c));
            }
            ++i;
            continue;
        }
        size_t seq_len = 0;
        if ((c & 0xE0u) == 0xC0u && c >= 0xC2u) seq_len = 2;
        else if ((c & 0xF0u) == 0xE0u) seq_len = 3;
        else if ((c & 0xF8u) == 0xF0u && c <= 0xF4u) seq_len = 4;
        else {
            ++i;
            continue;
        }
        if (i + seq_len > raw.size() || out.size() + seq_len > max_bytes) break;
        bool ok = true;
        for (size_t j = 1; j < seq_len; ++j) {
            if (!is_valid_utf8_cont(static_cast<uint8_t>(raw[i + j]))) {
                ok = false;
                break;
            }
        }
        if (ok) {
            out.append(raw, i, seq_len);
            i += seq_len;
        } else {
            ++i;
        }
    }
    while (!out.empty() && (out.front() == ' ' || out.front() == '\n')) out.erase(out.begin());
    while (!out.empty() && (out.back() == ' ' || out.back() == '\n')) out.pop_back();
    return out;
}

std::array<uint8_t, telefam::crypto::kChaChaKeySize> derive_backup_key(
    const std::vector<uint8_t>& key_material,
    const std::string& user_id
) {
    static constexpr char kSalt[] = "telefam.signal.backup.salt.v1";
    const std::string info = "telefam-signal-backup-key:" + user_id;
    return telefam::crypto::hkdf_sha256(
        reinterpret_cast<const uint8_t*>(kSalt), sizeof(kSalt) - 1,
        key_material.data(), key_material.size(),
        reinterpret_cast<const uint8_t*>(info.data()), info.size()
    );
}

std::vector<uint8_t> build_backup_aad(const std::string& user_id) {
    const std::string aad = "telefam:signal:backup:v1:" + user_id;
    return std::vector<uint8_t>(aad.begin(), aad.end());
}

} // namespace

std::string sanitize_message_text(const std::string& raw) {
    return sanitize_utf8_control(raw, 4000, true);
}

int64_t sanitize_disappearing_seconds(int64_t raw_sec) {
    switch (raw_sec) {
        case 86400:
        case 604800:
        case 2592000:
            return raw_sec;
        default:
            return 0;
    }
}

std::string sanitize_sticker_type(const std::string& raw) {
    std::string lower;
    lower.reserve(raw.size());
    for (char ch : raw) {
        lower.push_back(static_cast<char>(std::tolower(static_cast<unsigned char>(ch))));
    }
    if (lower == "gifs" || lower == "gif") return "gifs";
    if (lower == "clips" || lower == "clip") return "clips";
    if (lower == "emojis" || lower == "emoji") return "emojis";
    return "stickers";
}

bool validate_sticker_media_url(const std::string& url) {
    if (url.size() < 12 || url.size() > 512) return false;
    if (url.rfind("https://", 0) != 0) return false;
    for (unsigned char ch : url) {
        if (ch <= 0x20u || ch == 0x7Fu || ch == '@' || ch == '\\' || ch == '<' || ch == '>') {
            return false;
        }
    }
    if (url.find("..") != std::string::npos) return false;

    const size_t host_start = 8; // strlen("https://")
    size_t slash_pos = url.find('/', host_start);
    if (slash_pos == std::string::npos || slash_pos == host_start) return false;
    std::string host;
    host.reserve(slash_pos - host_start);
    for (size_t i = host_start; i < slash_pos; ++i) {
        unsigned char c = static_cast<unsigned char>(url[i]);
        if (c == ':' || c == '?' || c == '#') return false;
        host.push_back(static_cast<char>(std::tolower(c)));
    }
    auto ends_with = [&host](const char* suffix) {
        size_t slen = std::strlen(suffix);
        return host.size() >= slen && host.compare(host.size() - slen, slen, suffix) == 0;
    };
    return host == "static.klipy.com"
        || host == "media.klipy.com"
        || host == "cdn.klipy.com"
        || host == "klipy.com"
        || host == "open-mood-sticker-atlas.lovable.app"
        || ends_with(".lovable.app")
        || ends_with(".lovableproject.com")
        || ends_with(".supabase.co");
}

std::string format_safety_number_blocks(const std::string& raw_digits) {
    std::string digits;
    digits.reserve(60);
    for (unsigned char ch : raw_digits) {
        if (ch >= '0' && ch <= '9') {
            digits.push_back(static_cast<char>(ch));
        }
    }
    if (digits.size() != 60) {
        return "";
    }
    std::string out;
    out.reserve(71);
    for (size_t i = 0; i < 60; i += 5) {
        if (i > 0) out.push_back(' ');
        out.append(digits, i, 5);
    }
    return out;
}

std::string format_message_preview(const std::string& msg_type, const std::string& body_or_title) {
    std::string upper;
    upper.reserve(msg_type.size());
    for (char ch : msg_type) {
        upper.push_back(static_cast<char>(std::toupper(static_cast<unsigned char>(ch))));
    }
    if (upper == "STICKER") return "Sticker";
    if (upper == "GIF") return "GIF";
    if (upper == "CLIP") return "Clip";
    if (upper == "EMOJI") return "Emoji";
    std::string clean = sanitize_utf8_control(body_or_title, 120, false);
    if (clean.empty()) return "Message";
    return clean;
}

std::string extract_https_links_joined(const std::string& text) {
    std::string result;
    size_t pos = 0;
    while (pos < text.size()) {
        size_t found = text.find("https://", pos);
        if (found == std::string::npos) break;
        size_t end = found + 8;
        while (end < text.size()) {
            unsigned char c = static_cast<unsigned char>(text[end]);
            if (c <= 0x20u || c == '<' || c == '>' || c == '"' || c == '\'') break;
            ++end;
        }
        if (end > found + 10) {
            std::string link = text.substr(found, end - found);
            while (!link.empty() && (link.back() == '.' || link.back() == ',' || link.back() == ')' || link.back() == ']')) {
                link.pop_back();
            }
            if (link.size() > 10 && link.size() <= 512) {
                if (!result.empty()) result.push_back('\n');
                result.append(link);
            }
        }
        pos = end;
    }
    return result;
}

bool seal_signal_backup(
    const std::string& user_id,
    const std::vector<uint8_t>& key_material,
    const std::vector<uint8_t>& plain_blob,
    std::vector<uint8_t>& out_sealed
) {
    if (user_id.empty() || key_material.size() < 16 || plain_blob.empty()) return false;
    std::array<uint8_t, telefam::crypto::kChaChaNonceSize> nonce{};
    if (!telefam::crypto::random_bytes(nonce.data(), nonce.size())) return false;
    auto derived_key = derive_backup_key(key_material, user_id);
    auto aad = build_backup_aad(user_id);
    std::vector<uint8_t> ciphertext;
    bool ok = telefam::crypto::chacha20_poly1305_encrypt(derived_key, nonce, aad, plain_blob, ciphertext);
    telefam::crypto::secure_zero(derived_key.data(), derived_key.size());
    if (!ok) return false;

    out_sealed.clear();
    out_sealed.reserve(nonce.size() + ciphertext.size());
    out_sealed.insert(out_sealed.end(), nonce.begin(), nonce.end());
    out_sealed.insert(out_sealed.end(), ciphertext.begin(), ciphertext.end());
    telefam::crypto::secure_wipe(ciphertext);
    return true;
}

bool open_signal_backup(
    const std::string& user_id,
    const std::vector<uint8_t>& key_material,
    const std::vector<uint8_t>& sealed_blob,
    std::vector<uint8_t>& out_plain
) {
    if (user_id.empty() || key_material.size() < 16) return false;
    if (sealed_blob.size() <= telefam::crypto::kChaChaNonceSize + telefam::crypto::kPoly1305TagSize) {
        return false;
    }
    std::array<uint8_t, telefam::crypto::kChaChaNonceSize> nonce{};
    std::memcpy(nonce.data(), sealed_blob.data(), nonce.size());
    std::vector<uint8_t> ciphertext(sealed_blob.begin() + nonce.size(), sealed_blob.end());
    auto derived_key = derive_backup_key(key_material, user_id);
    auto aad = build_backup_aad(user_id);
    bool ok = telefam::crypto::chacha20_poly1305_decrypt(derived_key, nonce, aad, ciphertext, out_plain);
    telefam::crypto::secure_zero(derived_key.data(), derived_key.size());
    telefam::crypto::secure_wipe(ciphertext);
    return ok;
}

} // namespace telefam::chat
