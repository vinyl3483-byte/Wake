#pragma once

#include <string>

namespace telefam::settings {

std::string sanitize_privacy_audience(const std::string& raw);
std::string sanitize_theme_preset(const std::string& raw);
std::string sanitize_bubble_style(const std::string& raw);
std::string sanitize_settings_error(int http_status, const std::string& internal_code);

} // namespace telefam::settings
