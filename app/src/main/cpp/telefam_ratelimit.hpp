#pragma once

#include "telefam_storage.hpp"
#include <cstdint>
#include <string>

namespace telefam::ratelimit {

constexpr int64_t kOneMinuteSec = 60;
constexpr int64_t kOneHourSec = 3600;
constexpr int64_t kOneDaySec = 86400;
constexpr uint32_t kMaxOtpVerifyFailures = 5;
constexpr int64_t kOtpLockoutSec = 900; // 15 minutes

struct CooldownDecision {
    bool allowed = false;
    int64_t remaining_seconds = 0;
    uint32_t next_attempt_number = 0;
};

CooldownDecision check_send_cooldown(
    storage::VaultState& state,
    const std::string& account_key,
    const std::string& device_key,
    const std::string& ip_key,
    int64_t now_sec
);

int64_t record_send_attempt(
    storage::VaultState& state,
    const std::string& account_key,
    const std::string& device_key,
    const std::string& ip_key,
    int64_t now_sec
);

bool check_otp_verify_allowed(
    storage::VaultState& state,
    const std::string& challenge_key,
    int64_t now_sec,
    int64_t& out_remaining_sec
);

void record_otp_verify_failure(
    storage::VaultState& state,
    const std::string& challenge_key,
    int64_t now_sec
);

void clear_otp_verify_failures(
    storage::VaultState& state,
    const std::string& challenge_key
);

void sync_server_cooldown(
    storage::VaultState& state,
    const std::string& account_key,
    const std::string& device_key,
    const std::string& ip_key,
    int64_t retry_after_sec,
    int64_t now_sec
);

} // namespace telefam::ratelimit
