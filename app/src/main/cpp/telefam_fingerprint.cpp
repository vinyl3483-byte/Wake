#include "telefam_fingerprint.hpp"
#include "telefam_crypto.hpp"

#include <algorithm>
#include <cctype>
#include <sstream>

namespace telefam::fingerprint {

namespace {

std::string normalize_token(const std::string& in) {
    std::string out;
    out.reserve(in.size());
    for (unsigned char c : in) {
        if (!std::iscntrl(c)) {
            out.push_back(static_cast<char>(std::tolower(c)));
        }
    }
    return out;
}

} // namespace

std::string blind_index(const std::string& domain, const std::string& value, const std::string& app_salt) {
    std::string payload = domain + ":" + normalize_token(value);
    auto mac = crypto::hmac_sha256(
        reinterpret_cast<const uint8_t*>(app_salt.data()), app_salt.size(),
        reinterpret_cast<const uint8_t*>(payload.data()), payload.size()
    );
    std::string hex = crypto::to_hex(mac.data(), mac.size());
    crypto::secure_wipe(payload);
    crypto::secure_zero(mac.data(), mac.size());
    return hex;
}

FingerprintBundle compute_fingerprints(
    const HardwareSnapshot& snapshot,
    const std::string& app_salt
) {
    // Hardware component digest (never exposes raw IMEI or ANDROID_ID)
    std::ostringstream hw_stream;
    hw_stream << normalize_token(snapshot.manufacturer) << "|"
              << normalize_token(snapshot.brand) << "|"
              << normalize_token(snapshot.model) << "|"
              << normalize_token(snapshot.board) << "|"
              << normalize_token(snapshot.hardware) << "|"
              << normalize_token(snapshot.abis) << "|"
              << normalize_token(snapshot.sdk_level) << "|"
              << normalize_token(snapshot.screen_metrics);

    std::string hw_raw = hw_stream.str();
    auto hw_mac = crypto::hmac_sha256(
        reinterpret_cast<const uint8_t*>(app_salt.data()), app_salt.size(),
        reinterpret_cast<const uint8_t*>(hw_raw.data()), hw_raw.size()
    );
    std::string hw_digest = crypto::to_hex(hw_mac.data(), hw_mac.size());
    crypto::secure_wipe(hw_raw);
    crypto::secure_zero(hw_mac.data(), hw_mac.size());

    // Strong device fingerprint combining hardware, device name, IMEI/telephony slot (when available),
    // Android ID, and Keystore hardware attestation ID.
    std::ostringstream dev_stream;
    dev_stream << hw_digest << "|"
               << normalize_token(snapshot.device_name) << "|"
               << normalize_token(snapshot.android_id) << "|"
               << normalize_token(snapshot.telephony_id) << "|"
               << normalize_token(snapshot.keystore_attestation_id);

    std::string dev_raw = dev_stream.str();
    auto dev_mac = crypto::hmac_sha256(
        reinterpret_cast<const uint8_t*>(app_salt.data()), app_salt.size(),
        reinterpret_cast<const uint8_t*>(dev_raw.data()), dev_raw.size()
    );
    std::string dev_fp = crypto::to_hex(dev_mac.data(), dev_mac.size());
    crypto::secure_wipe(dev_raw);
    crypto::secure_zero(dev_mac.data(), dev_mac.size());

    // IP fingerprint from active network interface signature
    std::string ip_raw = "ip:" + normalize_token(snapshot.local_ip_interfaces);
    auto ip_mac = crypto::hmac_sha256(
        reinterpret_cast<const uint8_t*>(app_salt.data()), app_salt.size(),
        reinterpret_cast<const uint8_t*>(ip_raw.data()), ip_raw.size()
    );
    std::string ip_fp = crypto::to_hex(ip_mac.data(), ip_mac.size());
    crypto::secure_wipe(ip_raw);
    crypto::secure_zero(ip_mac.data(), ip_mac.size());

    std::string label = snapshot.manufacturer;
    if (!snapshot.model.empty()) {
        if (!label.empty()) label += " ";
        label += snapshot.model;
    }

    FingerprintBundle bundle;
    bundle.device_fingerprint_hash = std::move(dev_fp);
    bundle.ip_fingerprint_hash = std::move(ip_fp);
    bundle.hardware_digest_hash = std::move(hw_digest);
    bundle.sanitized_device_label = std::move(label);
    return bundle;
}

} // namespace telefam::fingerprint
