#pragma once

#include <cstdint>
#include <deque>
#include <string>
#include <unordered_map>

namespace telefam::contacts {

constexpr int32_t kMaxFollowActionsPerMinute = 20;

struct FollowLimitState {
    std::deque<int64_t> action_timestamps_sec;
    std::unordered_map<std::string, int32_t> target_toggle_counts;
    int32_t total_unfollows_window = 0;
};

std::string sanitize_nickname(const std::string& raw);
std::string sanitize_report_reason(const std::string& raw);
std::string sanitize_report_details(const std::string& raw);
std::string sanitize_search_query(const std::string& raw);
std::string build_profile_share_link(const std::string& username);

// Returns true if allowed (<= 20 follow/unfollow ops per 60s), false if rate limited.
bool check_and_record_follow_action(
    FollowLimitState& state,
    const std::string& target_user_id,
    bool is_follow,
    int64_t now_sec,
    int64_t& out_retry_after_sec
);

int32_t compute_client_risk_signal(
    const FollowLimitState& state,
    int64_t now_sec
);

std::string sanitize_contact_error(int http_status, const std::string& internal_code);

#ifdef TELEFAM_DEBUG_SIMULATION
// Returns pipe-delimited rows for debug-only offline directory simulation (never compiled in Release).
std::string debug_get_simulated_directory_json();
#endif

} // namespace telefam::contacts
