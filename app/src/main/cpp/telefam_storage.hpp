#pragma once

#include "telefam_crypto.hpp"
#include <cstdint>
#include <string>
#include <unordered_map>

namespace telefam::storage {

struct CooldownRecord {
    uint32_t attempt_count = 0;
    int64_t last_attempt_sec = 0;
    int64_t cooldown_until_sec = 0;
};

struct OtpAttemptRecord {
    uint32_t failed_count = 0;
    int64_t locked_until_sec = 0;
};

struct SessionRecord {
    bool is_authenticated = false;
    std::string user_id;
    std::string channel; // PHONE | EMAIL | GOOGLE
    std::string masked_identifier;
    std::string access_token;
    std::string refresh_token;
    int64_t expires_at_sec = 0;
};

struct EncryptedDeviceProfile {
    std::string device_name;
    std::string device_model;
    std::string manufacturer;
    std::string hardware_digest;
    std::string telephony_digest;
    std::string ip_fingerprint;
    int64_t updated_at_sec = 0;
};

struct VaultState {
    std::unordered_map<std::string, CooldownRecord> cooldowns;
    std::unordered_map<std::string, OtpAttemptRecord> otp_attempts;
    SessionRecord session;
    EncryptedDeviceProfile device_profile;
    int32_t theme_mode = 0; // 0 = SYSTEM, 1 = DARK, 2 = LIGHT
    int32_t last_active_tab = 0; // 0 = CHATS
    std::string theme_preset_id = "classic_telefam";
    std::string bubble_style_id = "crimson_classic";
    std::string locked_chats_salt_hex;
    std::string locked_chats_verifier_hex;
    uint32_t locked_chats_failed_attempts = 0;
    int64_t locked_chats_cooldown_until_sec = 0;
};

bool load_vault(
    const std::string& vault_path,
    const std::array<uint8_t, crypto::kChaChaKeySize>& master_key,
    const std::string& aad_context,
    VaultState& out_state
);

bool save_vault(
    const std::string& vault_path,
    const std::array<uint8_t, crypto::kChaChaKeySize>& master_key,
    const std::string& aad_context,
    const VaultState& state
);

} // namespace telefam::storage
