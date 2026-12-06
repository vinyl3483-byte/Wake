#pragma once

#include "telefam_contacts.hpp"
#include "telefam_fingerprint.hpp"
#include "telefam_ratelimit.hpp"
#include "telefam_storage.hpp"

#include <array>
#include <cstdint>
#include <mutex>
#include <string>

namespace telefam::engine {

enum class Channel {
    PHONE = 0,
    EMAIL = 1,
    GOOGLE = 2
};

struct EngineResult {
    bool ok = false;
    std::string sanitized_message;
    int64_t cooldown_remaining_sec = 0;
    std::string normalized_identifier;
    std::string masked_identifier;
    std::string challenge_id;
    std::string debug_otp_hint; // Empty in release; never shown in UI
};

class TelefamCoreEngine {
public:
    bool initialize(
        const std::string& vault_path,
        const std::array<uint8_t, 32>& master_key,
        const fingerprint::HardwareSnapshot& hw_snapshot,
        int64_t now_sec
    );

    bool is_initialized() const;

    std::string validate_and_normalize_phone(const std::string& dial_code, const std::string& local_number) const;
    std::string validate_and_normalize_email(const std::string& email) const;
    bool validate_otp_code(const std::string& otp) const;
    std::string extract_verification_token(const std::string& raw_uri) const;
    std::string mask_identifier(Channel channel, const std::string& normalized) const;

    ratelimit::CooldownDecision check_send_allowed(Channel channel, const std::string& normalized_id, int64_t now_sec);
    int64_t record_send_success(Channel channel, const std::string& normalized_id, int64_t now_sec);
    void apply_server_cooldown(Channel channel, const std::string& normalized_id, int64_t retry_after_sec, int64_t now_sec);

    bool check_verify_allowed(const std::string& challenge_id, int64_t now_sec, int64_t& out_remaining);
    void record_verify_failure(const std::string& challenge_id, int64_t now_sec);
    void clear_verify_failures(const std::string& challenge_id);

    void save_authenticated_session(
        const std::string& user_id,
        Channel channel,
        const std::string& masked_identifier,
        const std::string& access_token,
        const std::string& refresh_token,
        int64_t expires_at_sec
    );
    storage::SessionRecord get_session();
    void clear_session();

    void set_theme_mode(int32_t mode);
    int32_t get_theme_mode() const;
    void set_last_tab(int32_t tab);
    int32_t get_last_tab() const;
    void set_theme_preset(const std::string& preset_id);
    std::string get_theme_preset() const;
    void set_bubble_style(const std::string& bubble_id);
    std::string get_bubble_style() const;

    bool has_locked_chats_password() const;
    EngineResult create_locked_chats_password(const std::string& passcode, const std::string& confirm_passcode);
    EngineResult verify_locked_chats_password(const std::string& passcode, int64_t now_sec);
    EngineResult change_locked_chats_password(
        const std::string& current_passcode,
        const std::string& new_passcode,
        const std::string& confirm_passcode,
        int64_t now_sec
    );
    void reset_locked_chats_password();

    bool encrypt_for_vault(const std::string& aad_suffix, const std::vector<uint8_t>& plain, std::vector<uint8_t>& out_enc) const;
    bool decrypt_from_vault(const std::string& aad_suffix, const std::vector<uint8_t>& enc, std::vector<uint8_t>& out_plain) const;

    std::string get_device_fingerprint() const;
    std::string get_ip_fingerprint() const;
    std::string get_identifier_blind_index(const std::string& normalized_id) const;

    // Returns "timestamp|nonce|signature_hex"
    std::string build_signed_request_envelope(
        const std::string& method,
        const std::string& path,
        const std::string& body_json,
        int64_t timestamp_sec
    ) const;

    std::string sanitize_error(int http_status, const std::string& internal_code) const;
    std::string format_countdown(int64_t remaining_seconds) const;

    int64_t check_follow_action_allowed(const std::string& target_id, bool is_follow, int64_t now_sec);
    int32_t get_client_bot_risk_signal(int64_t now_sec) const;

    bool is_simulation_compiled() const;

#ifdef TELEFAM_DEBUG_SIMULATION
    EngineResult debug_simulate_send_otp(Channel channel, const std::string& normalized_id, int64_t now_sec);
    EngineResult debug_simulate_verify_otp(const std::string& challenge_id, const std::string& otp, int64_t now_sec);
    EngineResult debug_simulate_verify_link(const std::string& token, int64_t now_sec);
    EngineResult debug_simulate_google_auth(const std::string& email_or_sub, int64_t now_sec);
#endif

private:
    void persist_vault_locked();

    mutable std::mutex mutex_;
    bool initialized_ = false;
    std::string vault_path_;
    std::array<uint8_t, 32> master_key_{};
    std::string app_salt_;
    std::string aad_context_;
    fingerprint::FingerprintBundle fingerprints_;
    storage::VaultState vault_;
    contacts::FollowLimitState follow_limit_state_;

#ifdef TELEFAM_DEBUG_SIMULATION
    struct DebugChallenge {
        std::string challenge_id;
        std::string otp;
        std::string link_token;
        Channel channel = Channel::PHONE;
        std::string normalized_id;
        int64_t expires_at_sec = 0;
    };
    DebugChallenge pending_debug_challenge_;
#endif
};

} // namespace telefam::engine
