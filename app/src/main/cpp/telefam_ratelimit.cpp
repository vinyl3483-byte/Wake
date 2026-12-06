#include "telefam_ratelimit.hpp"
#include <algorithm>

namespace telefam::ratelimit {

namespace {

int64_t cooldown_duration_for_attempt(uint32_t attempt_count) {
    // 1st and 2nd sends/resends -> 1 minute; 3rd -> 1 hour; 4th+ -> 1 day
    if (attempt_count <= 2) return kOneMinuteSec;
    if (attempt_count == 3) return kOneHourSec;
    return kOneDaySec;
}

void prune_if_expired_window(storage::CooldownRecord& rec, int64_t now_sec) {
    if (rec.last_attempt_sec > 0 && (now_sec - rec.last_attempt_sec) >= kOneDaySec &&
        now_sec >= rec.cooldown_until_sec) {
        rec.attempt_count = 0;
        rec.cooldown_until_sec = 0;
    }
}

void cleanup_old_entries(storage::VaultState& state, int64_t now_sec) {
    for (auto it = state.cooldowns.begin(); it != state.cooldowns.end();) {
        prune_if_expired_window(it->second, now_sec);
        if (it->second.attempt_count == 0 && now_sec >= it->second.cooldown_until_sec) {
            it = state.cooldowns.erase(it);
        } else {
            ++it;
        }
    }
}

} // namespace

CooldownDecision check_send_cooldown(
    storage::VaultState& state,
    const std::string& account_key,
    const std::string& device_key,
    const std::string& ip_key,
    int64_t now_sec
) {
    cleanup_old_entries(state, now_sec);

    const std::string keys[3] = {
        "acct:" + account_key,
        "dev:" + device_key,
        "ip:" + ip_key
    };

    int64_t max_until = 0;
    uint32_t max_attempts = 0;
    for (const auto& k : keys) {
        auto it = state.cooldowns.find(k);
        if (it != state.cooldowns.end()) {
            prune_if_expired_window(it->second, now_sec);
            max_until = std::max(max_until, it->second.cooldown_until_sec);
            max_attempts = std::max(max_attempts, it->second.attempt_count);
        }
    }

    CooldownDecision d;
    if (max_until > now_sec) {
        d.allowed = false;
        d.remaining_seconds = max_until - now_sec;
        d.next_attempt_number = max_attempts;
    } else {
        d.allowed = true;
        d.remaining_seconds = 0;
        d.next_attempt_number = max_attempts + 1;
    }
    return d;
}

int64_t record_send_attempt(
    storage::VaultState& state,
    const std::string& account_key,
    const std::string& device_key,
    const std::string& ip_key,
    int64_t now_sec
) {
    const std::string keys[3] = {
        "acct:" + account_key,
        "dev:" + device_key,
        "ip:" + ip_key
    };

    uint32_t highest_attempt = 0;
    for (const auto& k : keys) {
        auto& rec = state.cooldowns[k];
        prune_if_expired_window(rec, now_sec);
        rec.attempt_count += 1;
        highest_attempt = std::max(highest_attempt, rec.attempt_count);
    }

    int64_t duration = cooldown_duration_for_attempt(highest_attempt);
    int64_t until = now_sec + duration;
    for (const auto& k : keys) {
        auto& rec = state.cooldowns[k];
        rec.attempt_count = std::max(rec.attempt_count, highest_attempt);
        rec.last_attempt_sec = now_sec;
        rec.cooldown_until_sec = std::max(rec.cooldown_until_sec, until);
    }
    return duration;
}

bool check_otp_verify_allowed(
    storage::VaultState& state,
    const std::string& challenge_key,
    int64_t now_sec,
    int64_t& out_remaining_sec
) {
    auto it = state.otp_attempts.find(challenge_key);
    if (it == state.otp_attempts.end()) {
        out_remaining_sec = 0;
        return true;
    }
    if (it->second.locked_until_sec > now_sec) {
        out_remaining_sec = it->second.locked_until_sec - now_sec;
        return false;
    }
    if (it->second.locked_until_sec > 0 && now_sec >= it->second.locked_until_sec) {
        state.otp_attempts.erase(it);
    }
    out_remaining_sec = 0;
    return true;
}

void record_otp_verify_failure(
    storage::VaultState& state,
    const std::string& challenge_key,
    int64_t now_sec
) {
    auto& rec = state.otp_attempts[challenge_key];
    rec.failed_count += 1;
    if (rec.failed_count >= kMaxOtpVerifyFailures) {
        rec.locked_until_sec = now_sec + kOtpLockoutSec;
    }
}

void clear_otp_verify_failures(
    storage::VaultState& state,
    const std::string& challenge_key
) {
    state.otp_attempts.erase(challenge_key);
}

void sync_server_cooldown(
    storage::VaultState& state,
    const std::string& account_key,
    const std::string& device_key,
    const std::string& ip_key,
    int64_t retry_after_sec,
    int64_t now_sec
) {
    if (retry_after_sec <= 0) return;
    const std::string keys[3] = {
        "acct:" + account_key,
        "dev:" + device_key,
        "ip:" + ip_key
    };
    int64_t until = now_sec + retry_after_sec;
    for (const auto& k : keys) {
        auto& rec = state.cooldowns[k];
        rec.last_attempt_sec = now_sec;
        rec.cooldown_until_sec = std::max(rec.cooldown_until_sec, until);
    }
}

} // namespace telefam::ratelimit
