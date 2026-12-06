#pragma once

#include <array>
#include <cstdint>
#include <string>
#include <vector>

namespace telefam::profile {

std::string sanitize_display_name(const std::string& raw);
std::string sanitize_username(const std::string& raw);
std::string sanitize_bio(const std::string& raw);
std::string sanitize_gender(const std::string& raw);
std::string sanitize_country_code(const std::string& raw);

std::string detect_country_from_signals(
    const std::string& sim_iso,
    const std::string& network_iso,
    const std::string& locale_iso,
    const std::string& timezone_id
);

std::string country_from_phone_e164(const std::string& e164);

std::string generate_random_tele_username();
std::string generate_phone_display_name();
std::string extract_email_prefix_display_name(const std::string& email);
std::string extract_email_prefix_username(const std::string& email);

bool validate_image_magic_and_extension(
    const std::string& extension,
    const uint8_t* bytes,
    size_t len,
    size_t max_bytes
);

std::string compute_media_fingerprint(const uint8_t* bytes, size_t len);
std::string generate_random_media_id(const std::string& ext);

bool encrypt_blob(
    const std::array<uint8_t, 32>& master_key,
    const std::string& aad,
    const std::vector<uint8_t>& plaintext,
    std::vector<uint8_t>& out_encrypted
);

bool decrypt_blob(
    const std::array<uint8_t, 32>& master_key,
    const std::string& aad,
    const std::vector<uint8_t>& encrypted,
    std::vector<uint8_t>& out_plaintext
);

} // namespace telefam::profile
