#include "telefam_contacts.hpp"

#include <algorithm>
#include <cctype>

namespace telefam::contacts {

namespace {

std::string sanitize_utf8_clean(const std::string& raw, bool allow_newline, size_t max_codepoints) {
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
            if (c == '<' || c == '>' || c == '"' || c == '\'') {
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
                bool is_spoof = (cp >= 0x200Bu && cp <= 0x200Fu) ||
                                (cp >= 0x202Au && cp <= 0x202Eu) ||
                                (cp >= 0x2066u && cp <= 0x2069u) ||
                                cp == 0xFEFFu;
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

    size_t start = 0;
    while (start < out.size() && std::isspace(static_cast<unsigned char>(out[start]))) ++start;
    size_t end = out.size();
    while (end > start && std::isspace(static_cast<unsigned char>(out[end - 1]))) --end;
    return out.substr(start, end - start);
}

void prune_old_timestamps(FollowLimitState& state, int64_t now_sec) {
    while (!state.action_timestamps_sec.empty() &&
           (now_sec - state.action_timestamps_sec.front()) >= 60) {
        state.action_timestamps_sec.pop_front();
    }
    if (state.action_timestamps_sec.empty()) {
        state.total_unfollows_window = 0;
        state.target_toggle_counts.clear();
    }
}

} // namespace

std::string sanitize_nickname(const std::string& raw) {
    return sanitize_utf8_clean(raw, false, 40);
}

std::string sanitize_report_reason(const std::string& raw) {
    std::string upper;
    for (unsigned char c : raw) {
        if (!std::isspace(c)) {
            upper.push_back(static_cast<char>(std::toupper(c)));
        }
    }
    if (upper == "SPAM_BOT" ||
        upper == "HARASSMENT" ||
        upper == "IMPERSONATION" ||
        upper == "INAPPROPRIATE_CONTENT" ||
        upper == "SCAM_FRAUD" ||
        upper == "OTHER") {
        return upper;
    }
    return "OTHER";
}

std::string sanitize_report_details(const std::string& raw) {
    return sanitize_utf8_clean(raw, true, 300);
}

std::string sanitize_search_query(const std::string& raw) {
    return sanitize_utf8_clean(raw, false, 60);
}

std::string build_profile_share_link(const std::string& username) {
    std::string handle;
    for (unsigned char c : username) {
        if (c == '@' && handle.empty()) continue;
        if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_') {
            handle.push_back(static_cast<char>(c));
        } else if (c >= 'A' && c <= 'Z') {
            handle.push_back(static_cast<char>(std::tolower(c)));
        }
        if (handle.size() >= 20) break;
    }
    if (handle.empty()) handle = "telefam";
    return "https://telefam.company/u/" + handle;
}

bool check_and_record_follow_action(
    FollowLimitState& state,
    const std::string& target_user_id,
    bool is_follow,
    int64_t now_sec,
    int64_t& out_retry_after_sec
) {
    prune_old_timestamps(state, now_sec);
    if (static_cast<int32_t>(state.action_timestamps_sec.size()) >= kMaxFollowActionsPerMinute) {
        int64_t oldest = state.action_timestamps_sec.front();
        int64_t rem = 60 - (now_sec - oldest);
        out_retry_after_sec = (rem > 0) ? rem : 1;
        return false;
    }
    state.action_timestamps_sec.push_back(now_sec);
    if (!is_follow) {
        state.total_unfollows_window += 1;
    }
    if (!target_user_id.empty()) {
        state.target_toggle_counts[target_user_id] += 1;
    }
    out_retry_after_sec = 0;
    return true;
}

int32_t compute_client_risk_signal(const FollowLimitState& state, int64_t now_sec) {
    int32_t score = 0;
    int32_t burst_10s = 0;
    int32_t count_60s = 0;
    for (int64_t ts : state.action_timestamps_sec) {
        if (now_sec - ts < 60) ++count_60s;
        if (now_sec - ts <= 10) ++burst_10s;
    }
    if (burst_10s >= 6) score += 35;
    else if (burst_10s >= 4) score += 15;

    if (count_60s >= 18) score += 30;
    else if (count_60s >= 12) score += 15;

    if (state.total_unfollows_window >= 8) score += 20;

    for (const auto& kv : state.target_toggle_counts) {
        if (kv.second >= 4) {
            score += 20;
            break;
        }
    }
    return std::min(100, score);
}

std::string sanitize_contact_error(int http_status, const std::string& internal_code) {
    if (http_status == 429 ||
        internal_code == "RATE_LIMITED" ||
        internal_code == "BOT_RISK_BLOCKED") {
        return "An error has occurred. Try again later.";
    }
    return "An error has occurred. Try again later.";
}

#ifdef TELEFAM_DEBUG_SIMULATION
std::string debug_get_simulated_directory_json() {
    // Debug-only simulated verified contacts (stripped completely in Release builds)
    return R"([
        {"userId":"dbg_u_01","displayName":"Physicistcolloh","username":"@tele250091","bio":"Quantum coffee & Kotlin","countryCode":"KE","gender":"MALE","followersCount":12,"followingCount":8,"subscribersCount":2,"isFollowing":true,"followsYou":true,"isSubscriber":false,"avatarTone":1,"backgroundCount":2},
        {"userId":"dbg_u_02","displayName":"Martinharris208","username":"@tele172212","bio":"Building fast systems","countryCode":"US","gender":"MALE","followersCount":9,"followingCount":5,"subscribersCount":1,"isFollowing":true,"followsYou":true,"isSubscriber":false,"avatarTone":1,"backgroundCount":0},
        {"userId":"dbg_u_03","displayName":"Kerinaog26","username":"@tele469366","bio":"Stay connected ✨","countryCode":"KE","gender":"FEMALE","followersCount":4,"followingCount":7,"subscribersCount":0,"isFollowing":true,"followsYou":true,"isSubscriber":false,"avatarTone":2,"backgroundCount":3},
        {"userId":"dbg_u_04","displayName":"Colloh185","username":"@tele360716","bio":"Night owl & photography","countryCode":"UG","gender":"UNSPECIFIED","followersCount":15,"followingCount":11,"subscribersCount":0,"isFollowing":true,"followsYou":true,"isSubscriber":false,"avatarTone":3,"backgroundCount":1},
        {"userId":"dbg_u_05","displayName":"Viarosekiptoo","username":"@tele887300","bio":"Chef & food traveler","countryCode":"KE","gender":"FEMALE","followersCount":21,"followingCount":14,"subscribersCount":3,"isFollowing":true,"followsYou":true,"isSubscriber":true,"avatarTone":4,"backgroundCount":2},
        {"userId":"dbg_u_06","displayName":"Ronokiptoo428","username":"@tele479734","bio":"Open source contributor","countryCode":"TZ","gender":"MALE","followersCount":6,"followingCount":10,"subscribersCount":0,"isFollowing":true,"followsYou":true,"isSubscriber":false,"avatarTone":1,"backgroundCount":0},
        {"userId":"dbg_u_07","displayName":"Passdemog","username":"@tele139096","bio":"Minimalist design","countryCode":"GB","gender":"NON_BINARY","followersCount":3,"followingCount":2,"subscribersCount":0,"isFollowing":false,"followsYou":false,"isSubscriber":false,"avatarTone":1,"backgroundCount":1},
        {"userId":"dbg_u_08","displayName":"Violachepzrono","username":"@tele896225","bio":"Music & sunrise hikes","countryCode":"KE","gender":"FEMALE","followersCount":18,"followingCount":6,"subscribersCount":1,"isFollowing":true,"followsYou":false,"isSubscriber":false,"avatarTone":1,"backgroundCount":0},
        {"userId":"dbg_u_09","displayName":"AmaniTech","username":"@amanitech25","bio":"Android & C++ systems","countryCode":"RW","gender":"MALE","followersCount":30,"followingCount":12,"subscribersCount":4,"isFollowing":false,"followsYou":true,"isSubscriber":true,"avatarTone":2,"backgroundCount":2},
        {"userId":"dbg_u_10","displayName":"ZuriStudio","username":"@zuristudio","bio":"Digital art & stories","countryCode":"NG","gender":"FEMALE","followersCount":44,"followingCount":19,"subscribersCount":5,"isFollowing":false,"followsYou":true,"isSubscriber":false,"avatarTone":3,"backgroundCount":1},
        {"userId":"dbg_u_11","displayName":"NadiaK","username":"@nadiak99","bio":"Weekend runner","countryCode":"DE","gender":"FEMALE","followersCount":7,"followingCount":9,"subscribersCount":0,"isFollowing":false,"followsYou":false,"isSubscriber":false,"avatarTone":4,"backgroundCount":0},
        {"userId":"dbg_u_12","displayName":"TariqDev","username":"@tariq_dev","bio":"Distributed DBs & coffee","countryCode":"AE","gender":"MALE","followersCount":26,"followingCount":15,"subscribersCount":2,"isFollowing":false,"followsYou":false,"isSubscriber":false,"avatarTone":1,"backgroundCount":2}
    ])";
}
#endif

} // namespace telefam::contacts
