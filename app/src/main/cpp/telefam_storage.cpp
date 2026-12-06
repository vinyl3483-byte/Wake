#include "telefam_storage.hpp"

#include <cstdio>
#include <cstring>
#include <fstream>
#include <vector>

namespace telefam::storage {

namespace {

constexpr uint8_t kMagic[4] = {'T', 'F', 'M', 'V'};
constexpr uint8_t kVersion = 1;

void write_u32(std::vector<uint8_t>& buf, uint32_t v) {
    buf.push_back(static_cast<uint8_t>(v & 0xFFu));
    buf.push_back(static_cast<uint8_t>((v >> 8) & 0xFFu));
    buf.push_back(static_cast<uint8_t>((v >> 16) & 0xFFu));
    buf.push_back(static_cast<uint8_t>((v >> 24) & 0xFFu));
}

void write_i64(std::vector<uint8_t>& buf, int64_t v) {
    uint64_t u = static_cast<uint64_t>(v);
    for (int i = 0; i < 8; ++i) {
        buf.push_back(static_cast<uint8_t>((u >> (8 * i)) & 0xFFu));
    }
}

void write_str(std::vector<uint8_t>& buf, const std::string& s) {
    uint32_t len = static_cast<uint32_t>(s.size());
    write_u32(buf, len);
    buf.insert(buf.end(), s.begin(), s.end());
}

bool read_u32(const std::vector<uint8_t>& buf, size_t& pos, uint32_t& out) {
    if (pos + 4 > buf.size()) return false;
    out = static_cast<uint32_t>(buf[pos]) |
          (static_cast<uint32_t>(buf[pos + 1]) << 8) |
          (static_cast<uint32_t>(buf[pos + 2]) << 16) |
          (static_cast<uint32_t>(buf[pos + 3]) << 24);
    pos += 4;
    return true;
}

bool read_i64(const std::vector<uint8_t>& buf, size_t& pos, int64_t& out) {
    if (pos + 8 > buf.size()) return false;
    uint64_t u = 0;
    for (int i = 0; i < 8; ++i) {
        u |= static_cast<uint64_t>(buf[pos + i]) << (8 * i);
    }
    pos += 8;
    out = static_cast<int64_t>(u);
    return true;
}

bool read_str(const std::vector<uint8_t>& buf, size_t& pos, std::string& out) {
    uint32_t len = 0;
    if (!read_u32(buf, pos, len)) return false;
    if (len > 1024u * 1024u || pos + len > buf.size()) return false;
    out.assign(reinterpret_cast<const char*>(buf.data() + pos), len);
    pos += len;
    return true;
}

std::vector<uint8_t> serialize_state(const VaultState& state) {
    std::vector<uint8_t> out;
    out.reserve(512);

    write_u32(out, static_cast<uint32_t>(state.cooldowns.size()));
    for (const auto& [key, rec] : state.cooldowns) {
        write_str(out, key);
        write_u32(out, rec.attempt_count);
        write_i64(out, rec.last_attempt_sec);
        write_i64(out, rec.cooldown_until_sec);
    }

    write_u32(out, static_cast<uint32_t>(state.otp_attempts.size()));
    for (const auto& [key, rec] : state.otp_attempts) {
        write_str(out, key);
        write_u32(out, rec.failed_count);
        write_i64(out, rec.locked_until_sec);
    }

    out.push_back(state.session.is_authenticated ? 1 : 0);
    write_str(out, state.session.user_id);
    write_str(out, state.session.channel);
    write_str(out, state.session.masked_identifier);
    write_str(out, state.session.access_token);
    write_str(out, state.session.refresh_token);
    write_i64(out, state.session.expires_at_sec);

    write_str(out, state.device_profile.device_name);
    write_str(out, state.device_profile.device_model);
    write_str(out, state.device_profile.manufacturer);
    write_str(out, state.device_profile.hardware_digest);
    write_str(out, state.device_profile.telephony_digest);
    write_str(out, state.device_profile.ip_fingerprint);
    write_i64(out, state.device_profile.updated_at_sec);
    write_u32(out, static_cast<uint32_t>(state.theme_mode));
    write_u32(out, static_cast<uint32_t>(state.last_active_tab));
    write_str(out, state.theme_preset_id);
    write_str(out, state.bubble_style_id);
    write_str(out, state.locked_chats_salt_hex);
    write_str(out, state.locked_chats_verifier_hex);
    write_u32(out, state.locked_chats_failed_attempts);
    write_i64(out, state.locked_chats_cooldown_until_sec);
    return out;
}

bool deserialize_state(const std::vector<uint8_t>& buf, VaultState& state) {
    size_t pos = 0;
    uint32_t cd_count = 0;
    if (!read_u32(buf, pos, cd_count) || cd_count > 4096u) return false;
    state.cooldowns.clear();
    for (uint32_t i = 0; i < cd_count; ++i) {
        std::string key;
        CooldownRecord rec;
        if (!read_str(buf, pos, key) ||
            !read_u32(buf, pos, rec.attempt_count) ||
            !read_i64(buf, pos, rec.last_attempt_sec) ||
            !read_i64(buf, pos, rec.cooldown_until_sec)) {
            return false;
        }
        state.cooldowns.emplace(std::move(key), rec);
    }

    uint32_t otp_count = 0;
    if (!read_u32(buf, pos, otp_count) || otp_count > 4096u) return false;
    state.otp_attempts.clear();
    for (uint32_t i = 0; i < otp_count; ++i) {
        std::string key;
        OtpAttemptRecord rec;
        if (!read_str(buf, pos, key) ||
            !read_u32(buf, pos, rec.failed_count) ||
            !read_i64(buf, pos, rec.locked_until_sec)) {
            return false;
        }
        state.otp_attempts.emplace(std::move(key), rec);
    }

    if (pos >= buf.size()) return false;
    state.session.is_authenticated = (buf[pos++] != 0);
    if (!read_str(buf, pos, state.session.user_id) ||
        !read_str(buf, pos, state.session.channel) ||
        !read_str(buf, pos, state.session.masked_identifier) ||
        !read_str(buf, pos, state.session.access_token) ||
        !read_str(buf, pos, state.session.refresh_token) ||
        !read_i64(buf, pos, state.session.expires_at_sec)) {
        return false;
    }

    if (!read_str(buf, pos, state.device_profile.device_name) ||
        !read_str(buf, pos, state.device_profile.device_model) ||
        !read_str(buf, pos, state.device_profile.manufacturer) ||
        !read_str(buf, pos, state.device_profile.hardware_digest) ||
        !read_str(buf, pos, state.device_profile.telephony_digest) ||
        !read_str(buf, pos, state.device_profile.ip_fingerprint) ||
        !read_i64(buf, pos, state.device_profile.updated_at_sec)) {
        return false;
    }

    if (pos + 8 <= buf.size()) {
        uint32_t tm = 0;
        uint32_t lt = 0;
        if (!read_u32(buf, pos, tm) || !read_u32(buf, pos, lt)) {
            return false;
        }
        state.theme_mode = static_cast<int32_t>(tm);
        state.last_active_tab = static_cast<int32_t>(lt);
    } else {
        state.theme_mode = 0;
        state.last_active_tab = 0;
    }
    if (pos < buf.size()) {
        if (!read_str(buf, pos, state.theme_preset_id) ||
            !read_str(buf, pos, state.bubble_style_id)) {
            return false;
        }
    } else {
        state.theme_preset_id = "classic_telefam";
        state.bubble_style_id = "crimson_classic";
    }
    if (pos < buf.size()) {
        if (!read_str(buf, pos, state.locked_chats_salt_hex) ||
            !read_str(buf, pos, state.locked_chats_verifier_hex) ||
            !read_u32(buf, pos, state.locked_chats_failed_attempts) ||
            !read_i64(buf, pos, state.locked_chats_cooldown_until_sec)) {
            return false;
        }
    } else {
        state.locked_chats_salt_hex.clear();
        state.locked_chats_verifier_hex.clear();
        state.locked_chats_failed_attempts = 0;
        state.locked_chats_cooldown_until_sec = 0;
    }
    return pos == buf.size();
}

} // namespace

bool load_vault(
    const std::string& vault_path,
    const std::array<uint8_t, crypto::kChaChaKeySize>& master_key,
    const std::string& aad_context,
    VaultState& out_state
) {
    std::ifstream file(vault_path, std::ios::binary | std::ios::ate);
    if (!file.is_open()) {
        out_state = VaultState{};
        return false;
    }
    auto file_size = file.tellg();
    if (file_size < static_cast<std::streamoff>(5 + crypto::kChaChaNonceSize + crypto::kPoly1305TagSize) ||
        file_size > static_cast<std::streamoff>(8 * 1024 * 1024)) {
        out_state = VaultState{};
        return false;
    }
    file.seekg(0, std::ios::beg);
    std::vector<uint8_t> raw(static_cast<size_t>(file_size));
    if (!file.read(reinterpret_cast<char*>(raw.data()), file_size)) {
        out_state = VaultState{};
        return false;
    }

    if (std::memcmp(raw.data(), kMagic, 4) != 0 || raw[4] != kVersion) {
        crypto::secure_wipe(raw);
        out_state = VaultState{};
        return false;
    }

    std::array<uint8_t, crypto::kChaChaNonceSize> nonce{};
    std::memcpy(nonce.data(), raw.data() + 5, crypto::kChaChaNonceSize);
    std::vector<uint8_t> ct(raw.begin() + 5 + crypto::kChaChaNonceSize, raw.end());
    std::vector<uint8_t> aad(aad_context.begin(), aad_context.end());

    std::vector<uint8_t> plaintext;
    bool ok = crypto::chacha20_poly1305_decrypt(master_key, nonce, aad, ct, plaintext);
    crypto::secure_wipe(raw);
    crypto::secure_wipe(ct);
    if (!ok) {
        crypto::secure_wipe(plaintext);
        out_state = VaultState{};
        return false;
    }

    bool parsed = deserialize_state(plaintext, out_state);
    crypto::secure_wipe(plaintext);
    if (!parsed) {
        out_state = VaultState{};
        return false;
    }
    return true;
}

bool save_vault(
    const std::string& vault_path,
    const std::array<uint8_t, crypto::kChaChaKeySize>& master_key,
    const std::string& aad_context,
    const VaultState& state
) {
    std::array<uint8_t, crypto::kChaChaNonceSize> nonce{};
    if (!crypto::random_bytes(nonce.data(), nonce.size())) {
        return false;
    }
    std::vector<uint8_t> plaintext = serialize_state(state);
    std::vector<uint8_t> aad(aad_context.begin(), aad_context.end());
    std::vector<uint8_t> ct;
    bool ok = crypto::chacha20_poly1305_encrypt(master_key, nonce, aad, plaintext, ct);
    crypto::secure_wipe(plaintext);
    if (!ok) {
        crypto::secure_wipe(ct);
        return false;
    }

    std::string tmp_path = vault_path + ".tmp";
    {
        std::ofstream out(tmp_path, std::ios::binary | std::ios::trunc);
        if (!out.is_open()) {
            crypto::secure_wipe(ct);
            return false;
        }
        out.write(reinterpret_cast<const char*>(kMagic), 4);
        out.write(reinterpret_cast<const char*>(&kVersion), 1);
        out.write(reinterpret_cast<const char*>(nonce.data()), static_cast<std::streamsize>(nonce.size()));
        out.write(reinterpret_cast<const char*>(ct.data()), static_cast<std::streamsize>(ct.size()));
        out.flush();
        if (!out.good()) {
            crypto::secure_wipe(ct);
            std::remove(tmp_path.c_str());
            return false;
        }
    }
    crypto::secure_wipe(ct);
    if (std::rename(tmp_path.c_str(), vault_path.c_str()) != 0) {
        std::remove(tmp_path.c_str());
        return false;
    }
    return true;
}

} // namespace telefam::storage
