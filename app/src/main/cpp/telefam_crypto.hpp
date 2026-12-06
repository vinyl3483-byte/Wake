#pragma once

#include <array>
#include <cstddef>
#include <cstdint>
#include <string>
#include <vector>

namespace telefam::crypto {

constexpr size_t kSha256Size = 32;
constexpr size_t kChaChaKeySize = 32;
constexpr size_t kChaChaNonceSize = 12;
constexpr size_t kPoly1305TagSize = 16;

void secure_zero(void* ptr, size_t len) noexcept;

template <typename Container>
void secure_wipe(Container& c) noexcept {
    if (!c.empty()) {
        secure_zero(c.data(), c.size() * sizeof(typename Container::value_type));
        c.clear();
    }
}

bool constant_time_eq(const uint8_t* a, const uint8_t* b, size_t len) noexcept;

std::array<uint8_t, kSha256Size> sha256(const uint8_t* data, size_t len);
std::array<uint8_t, kSha256Size> sha256(const std::string& data);

std::array<uint8_t, kSha256Size> hmac_sha256(
    const uint8_t* key, size_t key_len,
    const uint8_t* data, size_t data_len
);

std::array<uint8_t, kSha256Size> hkdf_sha256(
    const uint8_t* salt, size_t salt_len,
    const uint8_t* ikm, size_t ikm_len,
    const uint8_t* info, size_t info_len
);

bool chacha20_poly1305_encrypt(
    const std::array<uint8_t, kChaChaKeySize>& key,
    const std::array<uint8_t, kChaChaNonceSize>& nonce,
    const std::vector<uint8_t>& aad,
    const std::vector<uint8_t>& plaintext,
    std::vector<uint8_t>& ciphertext_with_tag
);

bool chacha20_poly1305_decrypt(
    const std::array<uint8_t, kChaChaKeySize>& key,
    const std::array<uint8_t, kChaChaNonceSize>& nonce,
    const std::vector<uint8_t>& aad,
    const std::vector<uint8_t>& ciphertext_with_tag,
    std::vector<uint8_t>& plaintext
);

bool random_bytes(uint8_t* out, size_t len);

std::string to_hex(const uint8_t* data, size_t len);
bool from_hex(const std::string& hex, std::vector<uint8_t>& out);
std::string to_base64url(const uint8_t* data, size_t len);

} // namespace telefam::crypto
