#pragma once

#include <string>

namespace telefam::fingerprint {

struct HardwareSnapshot {
    std::string device_name;
    std::string manufacturer;
    std::string model;
    std::string board;
    std::string brand;
    std::string hardware;
    std::string abis;
    std::string sdk_level;
    std::string android_id;
    std::string telephony_id; // IMEI when accessible (< API 29 + permitted), else empty
    std::string keystore_attestation_id;
    std::string screen_metrics;
    std::string local_ip_interfaces;
};

struct FingerprintBundle {
    std::string device_fingerprint_hash;
    std::string ip_fingerprint_hash;
    std::string hardware_digest_hash;
    std::string sanitized_device_label;
};

FingerprintBundle compute_fingerprints(
    const HardwareSnapshot& snapshot,
    const std::string& app_salt
);

std::string blind_index(const std::string& domain, const std::string& value, const std::string& app_salt);

} // namespace telefam::fingerprint
