#include "telefam_auth_engine.hpp"
#include "telefam_crypto.hpp"
#include "telefam_profile.hpp"
#include "telefam_settings.hpp"

#include <algorithm>
#include <cctype>
#include <cstdio>
#include <sstream>

#ifdef TELEFAM_DEBUG_SIMULATION
#include <android/log.h>
#endif

namespace telefam::engine {

namespace {

constexpr char kAppSaltInfo[] = "telefam.company.app.salt.v1";
constexpr char kRequestSignInfo[] = "telefam.company.app.reqsign.v1";

bool is_ascii_digit(char c) {
    return c >= '0' && c <= '9';
}

bool is_safe_token_char(char c) {
    return (c >= 'a' && c <= 'z') ||
           (c >= 'A' && c <= 'Z') ||
           (c >= '0' && c <= '9') ||
           c == '-' || c == '_' || c == '.';
}

} // namespace

bool TelefamCoreEngine::initialize(
    const std::string& vault_path,
    const std::array<uint8_t, 32>& master_key,
    const fingerprint::HardwareSnapshot& hw_snapshot,
    int64_t now_sec
) {
    std::lock_guard<std::mutex> lock(mutex_);
    vault_path_ = vault_path;
    master_key_ = master_key;

    auto salt_key = crypto::hkdf_sha256(
        nullptr, 0,
        master_key_.data(), master_key_.size(),
        reinterpret_cast<const uint8_t*>(kAppSaltInfo), sizeof(kAppSaltInfo) - 1
    );
    app_salt_ = crypto::to_hex(salt_key.data(), salt_key.size());
    crypto::secure_zero(salt_key.data(), salt_key.size());

    fingerprints_ = fingerprint::compute_fingerprints(hw_snapshot, app_salt_);
    aad_context_ = "telefam.vault.v1:" + fingerprints_.device_fingerprint_hash;

    storage::load_vault(vault_path_, master_key_, aad_context_, vault_);

    // Update encrypted device profile at rest (never stored in plaintext)
    vault_.device_profile.device_name = hw_snapshot.device_name;
    vault_.device_profile.device_model = hw_snapshot.model;
    vault_.device_profile.manufacturer = hw_snapshot.manufacturer;
    vault_.device_profile.hardware_digest = fingerprints_.hardware_digest_hash;
    vault_.device_profile.telephony_digest = hw_snapshot.telephony_id.empty()
        ? ""
        : fingerprint::blind_index("telephony", hw_snapshot.telephony_id, app_salt_);
    vault_.device_profile.ip_fingerprint = fingerprints_.ip_fingerprint_hash;
    vault_.device_profile.updated_at_sec = now_sec;

    persist_vault_locked();
    initialized_ = true;
    return true;
}

bool TelefamCoreEngine::is_initialized() const {
    std::lock_guard<std::mutex> lock(mutex_);
    return initialized_;
}

void TelefamCoreEngine::persist_vault_locked() {
    storage::save_vault(vault_path_, master_key_, aad_context_, vault_);
}

std::string TelefamCoreEngine::validate_and_normalize_phone(
    const std::string& dial_code,
    const std::string& local_number
) const {
    std::string clean_dial;
    for (char c : dial_code) {
        if (is_ascii_digit(c)) clean_dial.push_back(c);
    }
    std::string clean_local;
    for (char c : local_number) {
        if (is_ascii_digit(c)) clean_local.push_back(c);
    }
    // Strip leading zeros on local subscriber number
    while (!clean_local.empty() && clean_local.front() == '0') {
        clean_local.erase(clean_local.begin());
    }
    if (clean_dial.empty() || clean_dial.size() > 4) return "";
    size_t total_digits = clean_dial.size() + clean_local.size();
    if (clean_local.size() < 6 || total_digits < 8 || total_digits > 15) {
        return "";
    }
    return "+" + clean_dial + clean_local;
}

std::string TelefamCoreEngine::validate_and_normalize_email(const std::string& email) const {
    size_t start = 0;
    while (start < email.size() && std::isspace(static_cast<unsigned char>(email[start]))) ++start;
    size_t end = email.size();
    while (end > start && std::isspace(static_cast<unsigned char>(email[end - 1]))) --end;
    if (end <= start) return "";

    std::string trimmed;
    trimmed.reserve(end - start);
    for (size_t i = start; i < end; ++i) {
        unsigned char uc = static_cast<unsigned char>(email[i]);
        if (std::isspace(uc) || std::iscntrl(uc)) return "";
        trimmed.push_back(static_cast<char>(std::tolower(uc)));
    }
    if (trimmed.size() > 254) return "";

    size_t at_pos = trimmed.find('@');
    if (at_pos == std::string::npos || at_pos == 0 || trimmed.find('@', at_pos + 1) != std::string::npos) {
        return "";
    }
    std::string local = trimmed.substr(0, at_pos);
    std::string domain = trimmed.substr(at_pos + 1);
    if (local.size() > 64 || domain.size() < 4 || domain.size() > 253) return "";
    if (local.front() == '.' || local.back() == '.' || local.find("..") != std::string::npos) return "";
    if (domain.front() == '.' || domain.back() == '.' || domain.find("..") != std::string::npos) return "";
    size_t dot_pos = domain.rfind('.');
    if (dot_pos == std::string::npos || domain.size() - dot_pos - 1 < 2) return "";
    return trimmed;
}

bool TelefamCoreEngine::validate_otp_code(const std::string& otp) const {
    if (otp.size() != 6) return false;
    for (char c : otp) {
        if (!is_ascii_digit(c)) return false;
    }
    return true;
}

std::string TelefamCoreEngine::extract_verification_token(const std::string& raw_uri) const {
    if (raw_uri.empty()) return "";
    std::string token;
    const std::string key = "token=";
    size_t pos = raw_uri.find(key);
    if (pos != std::string::npos) {
        size_t start = pos + key.size();
        size_t end = raw_uri.find('&', start);
        if (end == std::string::npos) end = raw_uri.size();
        token = raw_uri.substr(start, end - start);
    } else if (raw_uri.find("://") == std::string::npos) {
        token = raw_uri;
    }
    if (token.size() < 16 || token.size() > 256) return "";
    for (char c : token) {
        if (!is_safe_token_char(c)) return "";
    }
    return token;
}

std::string TelefamCoreEngine::mask_identifier(Channel channel, const std::string& normalized) const {
    if (normalized.empty()) return "";
    if (channel == Channel::EMAIL) {
        size_t at = normalized.find('@');
        if (at == std::string::npos || at < 2) return normalized;
        return normalized.substr(0, 2) + "***" + normalized.substr(at);
    }
    return normalized;
}

ratelimit::CooldownDecision TelefamCoreEngine::check_send_allowed(
    Channel /*channel*/,
    const std::string& normalized_id,
    int64_t now_sec
) {
    std::lock_guard<std::mutex> lock(mutex_);
    std::string acct_idx = fingerprint::blind_index("acct", normalized_id, app_salt_);
    auto decision = ratelimit::check_send_cooldown(
        vault_,
        acct_idx,
        fingerprints_.device_fingerprint_hash,
        fingerprints_.ip_fingerprint_hash,
        now_sec
    );
    persist_vault_locked();
    return decision;
}

int64_t TelefamCoreEngine::record_send_success(
    Channel /*channel*/,
    const std::string& normalized_id,
    int64_t now_sec
) {
    std::lock_guard<std::mutex> lock(mutex_);
    std::string acct_idx = fingerprint::blind_index("acct", normalized_id, app_salt_);
    int64_t cooldown = ratelimit::record_send_attempt(
        vault_,
        acct_idx,
        fingerprints_.device_fingerprint_hash,
        fingerprints_.ip_fingerprint_hash,
        now_sec
    );
    persist_vault_locked();
    return cooldown;
}

void TelefamCoreEngine::apply_server_cooldown(
    Channel /*channel*/,
    const std::string& normalized_id,
    int64_t retry_after_sec,
    int64_t now_sec
) {
    std::lock_guard<std::mutex> lock(mutex_);
    std::string acct_idx = fingerprint::blind_index("acct", normalized_id, app_salt_);
    ratelimit::sync_server_cooldown(
        vault_,
        acct_idx,
        fingerprints_.device_fingerprint_hash,
        fingerprints_.ip_fingerprint_hash,
        retry_after_sec,
        now_sec
    );
    persist_vault_locked();
}

bool TelefamCoreEngine::check_verify_allowed(
    const std::string& challenge_id,
    int64_t now_sec,
    int64_t& out_remaining
) {
    std::lock_guard<std::mutex> lock(mutex_);
    std::string ch_idx = fingerprint::blind_index("challenge", challenge_id, app_salt_);
    return ratelimit::check_otp_verify_allowed(vault_, ch_idx, now_sec, out_remaining);
}

void TelefamCoreEngine::record_verify_failure(const std::string& challenge_id, int64_t now_sec) {
    std::lock_guard<std::mutex> lock(mutex_);
    std::string ch_idx = fingerprint::blind_index("challenge", challenge_id, app_salt_);
    ratelimit::record_otp_verify_failure(vault_, ch_idx, now_sec);
    persist_vault_locked();
}

void TelefamCoreEngine::clear_verify_failures(const std::string& challenge_id) {
    std::lock_guard<std::mutex> lock(mutex_);
    std::string ch_idx = fingerprint::blind_index("challenge", challenge_id, app_salt_);
    ratelimit::clear_otp_verify_failures(vault_, ch_idx);
    persist_vault_locked();
}

void TelefamCoreEngine::save_authenticated_session(
    const std::string& user_id,
    Channel channel,
    const std::string& masked_identifier,
    const std::string& access_token,
    const std::string& refresh_token,
    int64_t expires_at_sec
) {
    std::lock_guard<std::mutex> lock(mutex_);
    vault_.session.is_authenticated = true;
    vault_.session.user_id = user_id;
    vault_.session.channel = (channel == Channel::PHONE) ? "PHONE" :
                             (channel == Channel::EMAIL) ? "EMAIL" : "GOOGLE";
    vault_.session.masked_identifier = masked_identifier;
    vault_.session.access_token = access_token;
    vault_.session.refresh_token = refresh_token;
    vault_.session.expires_at_sec = expires_at_sec;
    persist_vault_locked();
}

storage::SessionRecord TelefamCoreEngine::get_session() {
    std::lock_guard<std::mutex> lock(mutex_);
    return vault_.session;
}

void TelefamCoreEngine::clear_session() {
    std::lock_guard<std::mutex> lock(mutex_);
    crypto::secure_wipe(vault_.session.access_token);
    crypto::secure_wipe(vault_.session.refresh_token);
    vault_.session = storage::SessionRecord{};
    persist_vault_locked();
}

void TelefamCoreEngine::set_theme_mode(int32_t mode) {
    std::lock_guard<std::mutex> lock(mutex_);
    if (mode < 0 || mode > 2) mode = 0;
    vault_.theme_mode = mode;
    persist_vault_locked();
}

int32_t TelefamCoreEngine::get_theme_mode() const {
    std::lock_guard<std::mutex> lock(mutex_);
    return vault_.theme_mode;
}

void TelefamCoreEngine::set_last_tab(int32_t tab) {
    std::lock_guard<std::mutex> lock(mutex_);
    if (tab < 0 || tab > 4) tab = 0;
    vault_.last_active_tab = tab;
    persist_vault_locked();
}

int32_t TelefamCoreEngine::get_last_tab() const {
    std::lock_guard<std::mutex> lock(mutex_);
    return vault_.last_active_tab;
}

void TelefamCoreEngine::set_theme_preset(const std::string& preset_id) {
    std::lock_guard<std::mutex> lock(mutex_);
    vault_.theme_preset_id = settings::sanitize_theme_preset(preset_id);
    persist_vault_locked();
}

std::string TelefamCoreEngine::get_theme_preset() const {
    std::lock_guard<std::mutex> lock(mutex_);
    return settings::sanitize_theme_preset(vault_.theme_preset_id);
}

void TelefamCoreEngine::set_bubble_style(const std::string& bubble_id) {
    std::lock_guard<std::mutex> lock(mutex_);
    vault_.bubble_style_id = settings::sanitize_bubble_style(bubble_id);
    persist_vault_locked();
}

std::string TelefamCoreEngine::get_bubble_style() const {
    std::lock_guard<std::mutex> lock(mutex_);
    return settings::sanitize_bubble_style(vault_.bubble_style_id);
}

namespace {

constexpr uint32_t kLockedPasscodeRounds = 20000;

bool is_valid_locked_passcode(const std::string& pass) {
    if (pass.size() < 4 || pass.size() > 64) return false;
    for (unsigned char c : pass) {
        if (std::iscntrl(c)) return false;
    }
    return true;
}

std::array<uint8_t, crypto::kSha256Size> derive_locked_verifier(
    const std::vector<uint8_t>& salt,
    const std::string& app_salt,
    const std::string& passcode
) {
    std::string seed = "telefam.locked_chats.v1|" + app_salt + "|" + passcode;
    auto digest = crypto::hmac_sha256(
        salt.data(), salt.size(),
        reinterpret_cast<const uint8_t*>(seed.data()), seed.size()
    );
    crypto::secure_wipe(seed);
    std::array<uint8_t, crypto::kSha256Size + 4> round_input{};
    for (uint32_t r = 1; r < kLockedPasscodeRounds; ++r) {
        std::memcpy(round_input.data(), digest.data(), digest.size());
        round_input[crypto::kSha256Size] = static_cast<uint8_t>(r & 0xFFu);
        round_input[crypto::kSha256Size + 1] = static_cast<uint8_t>((r >> 8) & 0xFFu);
        round_input[crypto::kSha256Size + 2] = static_cast<uint8_t>((r >> 16) & 0xFFu);
        round_input[crypto::kSha256Size + 3] = static_cast<uint8_t>((r >> 24) & 0xFFu);
        digest = crypto::hmac_sha256(salt.data(), salt.size(), round_input.data(), round_input.size());
    }
    crypto::secure_zero(round_input.data(), round_input.size());
    return digest;
}

} // namespace

bool TelefamCoreEngine::has_locked_chats_password() const {
    std::lock_guard<std::mutex> lock(mutex_);
    return !vault_.locked_chats_salt_hex.empty() && !vault_.locked_chats_verifier_hex.empty();
}

EngineResult TelefamCoreEngine::create_locked_chats_password(
    const std::string& passcode,
    const std::string& confirm_passcode
) {
    EngineResult res;
    std::lock_guard<std::mutex> lock(mutex_);
    if (!vault_.locked_chats_verifier_hex.empty()) {
        res.ok = false;
        res.sanitized_message = "Passcode is already set.";
        return res;
    }
    if (!is_valid_locked_passcode(passcode)) {
        res.ok = false;
        res.sanitized_message = "Passcode must be at least 4 characters.";
        return res;
    }
    bool matches = (passcode.size() == confirm_passcode.size()) &&
        crypto::constant_time_eq(
            reinterpret_cast<const uint8_t*>(passcode.data()),
            reinterpret_cast<const uint8_t*>(confirm_passcode.data()),
            passcode.size()
        );
    if (!matches) {
        res.ok = false;
        res.sanitized_message = "Passcodes do not match.";
        return res;
    }

    std::vector<uint8_t> salt(16);
    if (!crypto::random_bytes(salt.data(), salt.size())) {
        res.ok = false;
        res.sanitized_message = "An error has occurred. Please try again.";
        return res;
    }
    auto verifier = derive_locked_verifier(salt, app_salt_, passcode);
    vault_.locked_chats_salt_hex = crypto::to_hex(salt.data(), salt.size());
    vault_.locked_chats_verifier_hex = crypto::to_hex(verifier.data(), verifier.size());
    vault_.locked_chats_failed_attempts = 0;
    vault_.locked_chats_cooldown_until_sec = 0;
    crypto::secure_wipe(salt);
    crypto::secure_zero(verifier.data(), verifier.size());
    persist_vault_locked();
    res.ok = true;
    return res;
}

EngineResult TelefamCoreEngine::verify_locked_chats_password(
    const std::string& passcode,
    int64_t now_sec
) {
    EngineResult res;
    std::lock_guard<std::mutex> lock(mutex_);
    if (vault_.locked_chats_salt_hex.empty() || vault_.locked_chats_verifier_hex.empty()) {
        res.ok = false;
        res.sanitized_message = "No passcode is configured.";
        return res;
    }
    if (now_sec < vault_.locked_chats_cooldown_until_sec) {
        res.ok = false;
        res.cooldown_remaining_sec = vault_.locked_chats_cooldown_until_sec - now_sec;
        res.sanitized_message = "Please wait before trying again.";
        return res;
    }

    std::vector<uint8_t> salt;
    std::vector<uint8_t> stored_verifier;
    if (!crypto::from_hex(vault_.locked_chats_salt_hex, salt) ||
        !crypto::from_hex(vault_.locked_chats_verifier_hex, stored_verifier) ||
        stored_verifier.size() != crypto::kSha256Size) {
        res.ok = false;
        res.sanitized_message = "An error has occurred. Please try again.";
        return res;
    }

    auto candidate = derive_locked_verifier(salt, app_salt_, passcode);
    bool valid = crypto::constant_time_eq(candidate.data(), stored_verifier.data(), crypto::kSha256Size);
    crypto::secure_zero(candidate.data(), candidate.size());
    crypto::secure_wipe(salt);
    crypto::secure_wipe(stored_verifier);

    if (!valid) {
        vault_.locked_chats_failed_attempts += 1;
        if (vault_.locked_chats_failed_attempts >= 5) {
            uint32_t shift = std::min(vault_.locked_chats_failed_attempts - 5, 4u);
            int64_t penalty = 30LL << shift;
            vault_.locked_chats_cooldown_until_sec = now_sec + penalty;
            res.cooldown_remaining_sec = penalty;
        }
        persist_vault_locked();
        res.ok = false;
        res.sanitized_message = res.cooldown_remaining_sec > 0
            ? "Please wait before trying again."
            : "Incorrect passcode.";
        return res;
    }

    vault_.locked_chats_failed_attempts = 0;
    vault_.locked_chats_cooldown_until_sec = 0;
    persist_vault_locked();
    res.ok = true;
    return res;
}

EngineResult TelefamCoreEngine::change_locked_chats_password(
    const std::string& current_passcode,
    const std::string& new_passcode,
    const std::string& confirm_passcode,
    int64_t now_sec
) {
    EngineResult verify_res = verify_locked_chats_password(current_passcode, now_sec);
    if (!verify_res.ok) {
        return verify_res;
    }

    EngineResult res;
    if (!is_valid_locked_passcode(new_passcode)) {
        res.ok = false;
        res.sanitized_message = "Passcode must be at least 4 characters.";
        return res;
    }
    bool matches = (new_passcode.size() == confirm_passcode.size()) &&
        crypto::constant_time_eq(
            reinterpret_cast<const uint8_t*>(new_passcode.data()),
            reinterpret_cast<const uint8_t*>(confirm_passcode.data()),
            new_passcode.size()
        );
    if (!matches) {
        res.ok = false;
        res.sanitized_message = "Passcodes do not match.";
        return res;
    }

    std::lock_guard<std::mutex> lock(mutex_);
    std::vector<uint8_t> salt(16);
    if (!crypto::random_bytes(salt.data(), salt.size())) {
        res.ok = false;
        res.sanitized_message = "An error has occurred. Please try again.";
        return res;
    }
    auto verifier = derive_locked_verifier(salt, app_salt_, new_passcode);
    vault_.locked_chats_salt_hex = crypto::to_hex(salt.data(), salt.size());
    vault_.locked_chats_verifier_hex = crypto::to_hex(verifier.data(), verifier.size());
    vault_.locked_chats_failed_attempts = 0;
    vault_.locked_chats_cooldown_until_sec = 0;
    crypto::secure_wipe(salt);
    crypto::secure_zero(verifier.data(), verifier.size());
    persist_vault_locked();
    res.ok = true;
    return res;
}

void TelefamCoreEngine::reset_locked_chats_password() {
    std::lock_guard<std::mutex> lock(mutex_);
    crypto::secure_wipe(vault_.locked_chats_salt_hex);
    crypto::secure_wipe(vault_.locked_chats_verifier_hex);
    vault_.locked_chats_failed_attempts = 0;
    vault_.locked_chats_cooldown_until_sec = 0;
    persist_vault_locked();
}

bool TelefamCoreEngine::encrypt_for_vault(
    const std::string& aad_suffix,
    const std::vector<uint8_t>& plain,
    std::vector<uint8_t>& out_enc
) const {
    std::lock_guard<std::mutex> lock(mutex_);
    if (!initialized_) return false;
    return profile::encrypt_blob(master_key_, aad_context_ + ":" + aad_suffix, plain, out_enc);
}

bool TelefamCoreEngine::decrypt_from_vault(
    const std::string& aad_suffix,
    const std::vector<uint8_t>& enc,
    std::vector<uint8_t>& out_plain
) const {
    std::lock_guard<std::mutex> lock(mutex_);
    if (!initialized_) return false;
    return profile::decrypt_blob(master_key_, aad_context_ + ":" + aad_suffix, enc, out_plain);
}

std::string TelefamCoreEngine::get_device_fingerprint() const {
    std::lock_guard<std::mutex> lock(mutex_);
    return fingerprints_.device_fingerprint_hash;
}

std::string TelefamCoreEngine::get_ip_fingerprint() const {
    std::lock_guard<std::mutex> lock(mutex_);
    return fingerprints_.ip_fingerprint_hash;
}

std::string TelefamCoreEngine::get_identifier_blind_index(const std::string& normalized_id) const {
    std::lock_guard<std::mutex> lock(mutex_);
    return fingerprint::blind_index("acct", normalized_id, app_salt_);
}

std::string TelefamCoreEngine::build_signed_request_envelope(
    const std::string& method,
    const std::string& path,
    const std::string& body_json,
    int64_t timestamp_sec
) const {
    std::lock_guard<std::mutex> lock(mutex_);
    uint8_t nonce_raw[16];
    if (!crypto::random_bytes(nonce_raw, sizeof(nonce_raw))) {
        return "";
    }
    std::string nonce_hex = crypto::to_hex(nonce_raw, sizeof(nonce_raw));
    auto body_hash = crypto::sha256(body_json);
    std::string body_hash_hex = crypto::to_hex(body_hash.data(), body_hash.size());

    auto sign_key = crypto::hkdf_sha256(
        nullptr, 0,
        master_key_.data(), master_key_.size(),
        reinterpret_cast<const uint8_t*>(kRequestSignInfo), sizeof(kRequestSignInfo) - 1
    );

    std::ostringstream canonical;
    canonical << method << "|" << path << "|" << timestamp_sec << "|" << nonce_hex << "|"
              << body_hash_hex << "|" << fingerprints_.device_fingerprint_hash << "|"
              << fingerprints_.ip_fingerprint_hash;
    std::string canonical_str = canonical.str();

    auto sig = crypto::hmac_sha256(
        sign_key.data(), sign_key.size(),
        reinterpret_cast<const uint8_t*>(canonical_str.data()), canonical_str.size()
    );
    std::string sig_hex = crypto::to_hex(sig.data(), sig.size());

    crypto::secure_zero(sign_key.data(), sign_key.size());
    crypto::secure_zero(sig.data(), sig.size());
    crypto::secure_wipe(canonical_str);

    return std::to_string(timestamp_sec) + "|" + nonce_hex + "|" + sig_hex;
}

std::string TelefamCoreEngine::sanitize_error(int http_status, const std::string& internal_code) const {
    if (http_status == 429 || internal_code == "RATE_LIMITED") {
        return "Please wait before requesting another code.";
    }
    if (http_status == 401 || internal_code == "INVALID_OTP" || internal_code == "EXPIRED_OTP") {
        return "Invalid or expired verification code.";
    }
    return "An error has occurred. Please try again.";
}

std::string TelefamCoreEngine::format_countdown(int64_t remaining_seconds) const {
    if (remaining_seconds <= 0) return "00:00";
    char buf[32];
    if (remaining_seconds < 3600) {
        int64_t mins = remaining_seconds / 60;
        int64_t secs = remaining_seconds % 60;
        std::snprintf(buf, sizeof(buf), "%02lld:%02lld",
                      static_cast<long long>(mins), static_cast<long long>(secs));
    } else {
        int64_t hrs = remaining_seconds / 3600;
        int64_t mins = (remaining_seconds % 3600) / 60;
        int64_t secs = remaining_seconds % 60;
        std::snprintf(buf, sizeof(buf), "%02lld:%02lld:%02lld",
                      static_cast<long long>(hrs),
                      static_cast<long long>(mins),
                      static_cast<long long>(secs));
    }
    return std::string(buf);
}

int64_t TelefamCoreEngine::check_follow_action_allowed(
    const std::string& target_id,
    bool is_follow,
    int64_t now_sec
) {
    std::lock_guard<std::mutex> lock(mutex_);
    int64_t retry_after = 0;
    if (contacts::check_and_record_follow_action(follow_limit_state_, target_id, is_follow, now_sec, retry_after)) {
        return 0;
    }
    return retry_after;
}

int32_t TelefamCoreEngine::get_client_bot_risk_signal(int64_t now_sec) const {
    std::lock_guard<std::mutex> lock(mutex_);
    return contacts::compute_client_risk_signal(follow_limit_state_, now_sec);
}

bool TelefamCoreEngine::is_simulation_compiled() const {
#ifdef TELEFAM_DEBUG_SIMULATION
    return true;
#else
    return false;
#endif
}

#ifdef TELEFAM_DEBUG_SIMULATION
EngineResult TelefamCoreEngine::debug_simulate_send_otp(
    Channel channel,
    const std::string& normalized_id,
    int64_t now_sec
) {
    EngineResult res;
    auto decision = check_send_allowed(channel, normalized_id, now_sec);
    if (!decision.allowed) {
        res.ok = false;
        res.cooldown_remaining_sec = decision.remaining_seconds;
        res.sanitized_message = "Please wait before requesting another code.";
        return res;
    }

    uint8_t rnd[24];
    crypto::random_bytes(rnd, sizeof(rnd));
    uint32_t otp_num = (static_cast<uint32_t>(rnd[0]) << 24 |
                        static_cast<uint32_t>(rnd[1]) << 16 |
                        static_cast<uint32_t>(rnd[2]) << 8 |
                        static_cast<uint32_t>(rnd[3])) % 900000u + 100000u;
    char otp_buf[8];
    std::snprintf(otp_buf, sizeof(otp_buf), "%06u", otp_num);

    std::string challenge_id = "dbg_" + crypto::to_hex(rnd + 4, 10);
    std::string link_token = crypto::to_base64url(rnd + 14, 10) + crypto::to_hex(rnd + 4, 8);

    {
        std::lock_guard<std::mutex> lock(mutex_);
        pending_debug_challenge_.challenge_id = challenge_id;
        pending_debug_challenge_.otp = otp_buf;
        pending_debug_challenge_.link_token = link_token;
        pending_debug_challenge_.channel = channel;
        pending_debug_challenge_.normalized_id = normalized_id;
        pending_debug_challenge_.expires_at_sec = now_sec + 300;
    }

    int64_t cooldown = record_send_success(channel, normalized_id, now_sec);

    __android_log_print(
        ANDROID_LOG_DEBUG,
        "TelefamDebugAuth",
        "Debug OTP generated: %s | link: telefam://verify?token=%s",
        otp_buf,
        link_token.c_str()
    );

    res.ok = true;
    res.cooldown_remaining_sec = cooldown;
    res.normalized_identifier = normalized_id;
    res.masked_identifier = mask_identifier(channel, normalized_id);
    res.challenge_id = challenge_id;
    res.debug_otp_hint = otp_buf;
    return res;
}

EngineResult TelefamCoreEngine::debug_simulate_verify_otp(
    const std::string& challenge_id,
    const std::string& otp,
    int64_t now_sec
) {
    EngineResult res;
    int64_t lock_rem = 0;
    if (!check_verify_allowed(challenge_id, now_sec, lock_rem)) {
        res.ok = false;
        res.cooldown_remaining_sec = lock_rem;
        res.sanitized_message = "Please wait before trying again.";
        return res;
    }

    DebugChallenge copy;
    {
        std::lock_guard<std::mutex> lock(mutex_);
        copy = pending_debug_challenge_;
    }

    if (copy.challenge_id.empty() || copy.challenge_id != challenge_id || now_sec > copy.expires_at_sec) {
        record_verify_failure(challenge_id, now_sec);
        res.ok = false;
        res.sanitized_message = "Invalid or expired verification code.";
        return res;
    }

    bool matches_generated = (otp.size() == copy.otp.size()) &&
        crypto::constant_time_eq(
            reinterpret_cast<const uint8_t*>(otp.data()),
            reinterpret_cast<const uint8_t*>(copy.otp.data()),
            otp.size()
        );
    // In debug simulation mode only, also allow standard test code 123456 for automated/manual emulator testing
    const std::string test_code = "123456";
    bool matches_test = (otp.size() == test_code.size()) &&
        crypto::constant_time_eq(
            reinterpret_cast<const uint8_t*>(otp.data()),
            reinterpret_cast<const uint8_t*>(test_code.data()),
            otp.size()
        );

    if (!matches_generated && !matches_test) {
        record_verify_failure(challenge_id, now_sec);
        res.ok = false;
        res.sanitized_message = "Invalid or expired verification code.";
        return res;
    }

    clear_verify_failures(challenge_id);
    uint8_t tok[32];
    crypto::random_bytes(tok, sizeof(tok));
    std::string access = "dbg_at_" + crypto::to_base64url(tok, 16);
    std::string refresh = "dbg_rt_" + crypto::to_base64url(tok + 16, 16);
    std::string uid = "usr_" + fingerprint::blind_index("uid", copy.normalized_id, app_salt_).substr(0, 16);
    std::string masked = mask_identifier(copy.channel, copy.normalized_id);

    save_authenticated_session(uid, copy.channel, masked, access, refresh, now_sec + 3600);

    res.ok = true;
    res.normalized_identifier = copy.normalized_id;
    res.masked_identifier = masked;
    res.challenge_id = challenge_id;
    return res;
}

EngineResult TelefamCoreEngine::debug_simulate_verify_link(const std::string& token, int64_t now_sec) {
    EngineResult res;
    DebugChallenge copy;
    {
        std::lock_guard<std::mutex> lock(mutex_);
        copy = pending_debug_challenge_;
    }
    if (copy.link_token.empty() || copy.link_token.size() != token.size() ||
        !crypto::constant_time_eq(
            reinterpret_cast<const uint8_t*>(copy.link_token.data()),
            reinterpret_cast<const uint8_t*>(token.data()),
            token.size()
        ) || now_sec > copy.expires_at_sec) {
        res.ok = false;
        res.sanitized_message = "Invalid or expired verification link.";
        return res;
    }
    uint8_t tok[32];
    crypto::random_bytes(tok, sizeof(tok));
    std::string access = "dbg_at_" + crypto::to_base64url(tok, 16);
    std::string refresh = "dbg_rt_" + crypto::to_base64url(tok + 16, 16);
    std::string uid = "usr_" + fingerprint::blind_index("uid", copy.normalized_id, app_salt_).substr(0, 16);
    std::string masked = mask_identifier(copy.channel, copy.normalized_id);
    save_authenticated_session(uid, copy.channel, masked, access, refresh, now_sec + 3600);
    res.ok = true;
    res.normalized_identifier = copy.normalized_id;
    res.masked_identifier = masked;
    return res;
}

EngineResult TelefamCoreEngine::debug_simulate_google_auth(const std::string& email_or_sub, int64_t now_sec) {
    EngineResult res;
    std::string normalized = validate_and_normalize_email(email_or_sub);
    if (normalized.empty()) normalized = email_or_sub;
    uint8_t tok[32];
    crypto::random_bytes(tok, sizeof(tok));
    std::string access = "dbg_at_" + crypto::to_base64url(tok, 16);
    std::string refresh = "dbg_rt_" + crypto::to_base64url(tok + 16, 16);
    std::string uid = "usr_" + fingerprint::blind_index("uid", normalized, app_salt_).substr(0, 16);
    std::string masked = mask_identifier(Channel::EMAIL, normalized);
    save_authenticated_session(uid, Channel::GOOGLE, masked, access, refresh, now_sec + 3600);
    res.ok = true;
    res.normalized_identifier = normalized;
    res.masked_identifier = masked;
    return res;
}
#endif

} // namespace telefam::engine
