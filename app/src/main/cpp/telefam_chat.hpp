#pragma once

#include <cstdint>
#include <string>
#include <vector>

namespace telefam::chat {

std::string sanitize_message_text(const std::string& raw);
int64_t sanitize_disappearing_seconds(int64_t raw_sec);
std::string sanitize_sticker_type(const std::string& raw);
bool validate_sticker_media_url(const std::string& url);
std::string format_safety_number_blocks(const std::string& raw_digits);
std::string format_message_preview(const std::string& msg_type, const std::string& body_or_title);
std::string extract_https_links_joined(const std::string& text);

bool seal_signal_backup(
    const std::string& user_id,
    const std::vector<uint8_t>& key_material,
    const std::vector<uint8_t>& plain_blob,
    std::vector<uint8_t>& out_sealed
);

bool open_signal_backup(
    const std::string& user_id,
    const std::vector<uint8_t>& key_material,
    const std::vector<uint8_t>& sealed_blob,
    std::vector<uint8_t>& out_plain
);

} // namespace telefam::chat
