#include "telefam_crypto.hpp"

#include <algorithm>
#include <cstring>
#include <fstream>

namespace telefam::crypto {

namespace {

inline uint32_t rotr32(uint32_t x, uint32_t n) noexcept {
    return (x >> n) | (x << (32 - n));
}

inline uint32_t rotl32(uint32_t x, uint32_t n) noexcept {
    return (x << n) | (x >> (32 - n));
}

inline uint32_t load_be32(const uint8_t* p) noexcept {
    return (static_cast<uint32_t>(p[0]) << 24) |
           (static_cast<uint32_t>(p[1]) << 16) |
           (static_cast<uint32_t>(p[2]) << 8) |
           static_cast<uint32_t>(p[3]);
}

inline uint32_t load_le32(const uint8_t* p) noexcept {
    return static_cast<uint32_t>(p[0]) |
           (static_cast<uint32_t>(p[1]) << 8) |
           (static_cast<uint32_t>(p[2]) << 16) |
           (static_cast<uint32_t>(p[3]) << 24);
}

inline void store_be32(uint8_t* p, uint32_t v) noexcept {
    p[0] = static_cast<uint8_t>(v >> 24);
    p[1] = static_cast<uint8_t>(v >> 16);
    p[2] = static_cast<uint8_t>(v >> 8);
    p[3] = static_cast<uint8_t>(v);
}

inline void store_le32(uint8_t* p, uint32_t v) noexcept {
    p[0] = static_cast<uint8_t>(v);
    p[1] = static_cast<uint8_t>(v >> 8);
    p[2] = static_cast<uint8_t>(v >> 16);
    p[3] = static_cast<uint8_t>(v >> 24);
}

inline void store_le64(uint8_t* p, uint64_t v) noexcept {
    for (int i = 0; i < 8; ++i) {
        p[i] = static_cast<uint8_t>(v >> (8 * i));
    }
}

constexpr uint32_t kSha256K[64] = {
    0x428a2f98u, 0x71374491u, 0xb5c0fbcfu, 0xe9b5dba5u,
    0x3956c25bu, 0x59f111f1u, 0x923f82a4u, 0xab1c5ed5u,
    0xd807aa98u, 0x12835b01u, 0x243185beu, 0x550c7dc3u,
    0x72be5d74u, 0x80deb1feu, 0x9bdc06a7u, 0xc19bf174u,
    0xe49b69c1u, 0xefbe4786u, 0x0fc19dc6u, 0x240ca1ccu,
    0x2de92c6fu, 0x4a7484aau, 0x5cb0a9dcu, 0x76f988dau,
    0x983e5152u, 0xa831c66du, 0xb00327c8u, 0xbf597fc7u,
    0xc6e00bf3u, 0xd5a79147u, 0x06ca6351u, 0x14292967u,
    0x27b70a85u, 0x2e1b2138u, 0x4d2c6dfcu, 0x53380d13u,
    0x650a7354u, 0x766a0abbu, 0x81c2c92eu, 0x92722c85u,
    0xa2bfe8a1u, 0xa81a664bu, 0xc24b8b70u, 0xc76c51a3u,
    0xd192e819u, 0xd6990624u, 0xf40e3585u, 0x106aa070u,
    0x19a4c116u, 0x1e376c08u, 0x2748774cu, 0x34b0bcb5u,
    0x391c0cb3u, 0x4ed8aa4au, 0x5b9cca4fu, 0x682e6ff3u,
    0x748f82eeu, 0x78a5636fu, 0x84c87814u, 0x8cc70208u,
    0x90befffau, 0xa4506cebu, 0xbef9a3f7u, 0xc67178f2u
};

struct Sha256Ctx {
    uint32_t state[8];
    uint64_t bitlen;
    uint8_t buf[64];
    size_t buf_len;
};

void sha256_transform(Sha256Ctx& ctx, const uint8_t block[64]) noexcept {
    uint32_t w[64];
    for (int i = 0; i < 16; ++i) {
        w[i] = load_be32(block + i * 4);
    }
    for (int i = 16; i < 64; ++i) {
        uint32_t s0 = rotr32(w[i - 15], 7) ^ rotr32(w[i - 15], 18) ^ (w[i - 15] >> 3);
        uint32_t s1 = rotr32(w[i - 2], 17) ^ rotr32(w[i - 2], 19) ^ (w[i - 2] >> 10);
        w[i] = w[i - 16] + s0 + w[i - 7] + s1;
    }
    uint32_t a = ctx.state[0], b = ctx.state[1], c = ctx.state[2], d = ctx.state[3];
    uint32_t e = ctx.state[4], f = ctx.state[5], g = ctx.state[6], h = ctx.state[7];
    for (int i = 0; i < 64; ++i) {
        uint32_t S1 = rotr32(e, 6) ^ rotr32(e, 11) ^ rotr32(e, 25);
        uint32_t ch = (e & f) ^ ((~e) & g);
        uint32_t temp1 = h + S1 + ch + kSha256K[i] + w[i];
        uint32_t S0 = rotr32(a, 2) ^ rotr32(a, 13) ^ rotr32(a, 22);
        uint32_t maj = (a & b) ^ (a & c) ^ (b & c);
        uint32_t temp2 = S0 + maj;
        h = g; g = f; f = e; e = d + temp1;
        d = c; c = b; b = a; a = temp1 + temp2;
    }
    ctx.state[0] += a; ctx.state[1] += b; ctx.state[2] += c; ctx.state[3] += d;
    ctx.state[4] += e; ctx.state[5] += f; ctx.state[6] += g; ctx.state[7] += h;
    secure_zero(w, sizeof(w));
}

void sha256_init(Sha256Ctx& ctx) noexcept {
    ctx.state[0] = 0x6a09e667u; ctx.state[1] = 0xbb67ae85u;
    ctx.state[2] = 0x3c6ef372u; ctx.state[3] = 0xa54ff53au;
    ctx.state[4] = 0x510e527fu; ctx.state[5] = 0x9b05688cu;
    ctx.state[6] = 0x1f83d9abu; ctx.state[7] = 0x5be0cd19u;
    ctx.bitlen = 0;
    ctx.buf_len = 0;
}

void sha256_update(Sha256Ctx& ctx, const uint8_t* data, size_t len) noexcept {
    for (size_t i = 0; i < len; ++i) {
        ctx.buf[ctx.buf_len++] = data[i];
        if (ctx.buf_len == 64) {
            sha256_transform(ctx, ctx.buf);
            ctx.bitlen += 512;
            ctx.buf_len = 0;
        }
    }
}

std::array<uint8_t, kSha256Size> sha256_final(Sha256Ctx& ctx) noexcept {
    size_t i = ctx.buf_len;
    if (ctx.buf_len < 56) {
        ctx.buf[i++] = 0x80;
        while (i < 56) ctx.buf[i++] = 0x00;
    } else {
        ctx.buf[i++] = 0x80;
        while (i < 64) ctx.buf[i++] = 0x00;
        sha256_transform(ctx, ctx.buf);
        std::memset(ctx.buf, 0, 56);
    }
    ctx.bitlen += static_cast<uint64_t>(ctx.buf_len) * 8ULL;
    for (int j = 0; j < 8; ++j) {
        ctx.buf[56 + j] = static_cast<uint8_t>(ctx.bitlen >> (56 - 8 * j));
    }
    sha256_transform(ctx, ctx.buf);
    std::array<uint8_t, kSha256Size> out{};
    for (int j = 0; j < 8; ++j) {
        store_be32(out.data() + j * 4, ctx.state[j]);
    }
    secure_zero(&ctx, sizeof(ctx));
    return out;
}

inline void chacha_qr(uint32_t& a, uint32_t& b, uint32_t& c, uint32_t& d) noexcept {
    a += b; d ^= a; d = rotl32(d, 16);
    c += d; b ^= c; b = rotl32(b, 12);
    a += b; d ^= a; d = rotl32(d, 8);
    c += d; b ^= c; b = rotl32(b, 7);
}

void chacha20_block(
    const std::array<uint8_t, kChaChaKeySize>& key,
    uint32_t counter,
    const std::array<uint8_t, kChaChaNonceSize>& nonce,
    uint8_t out[64]
) noexcept {
    uint32_t state[16] = {
        0x61707865u, 0x3320646eu, 0x79622d32u, 0x6b206574u,
        load_le32(key.data() + 0), load_le32(key.data() + 4),
        load_le32(key.data() + 8), load_le32(key.data() + 12),
        load_le32(key.data() + 16), load_le32(key.data() + 20),
        load_le32(key.data() + 24), load_le32(key.data() + 28),
        counter,
        load_le32(nonce.data() + 0), load_le32(nonce.data() + 4), load_le32(nonce.data() + 8)
    };
    uint32_t working[16];
    std::memcpy(working, state, sizeof(state));
    for (int i = 0; i < 10; ++i) {
        chacha_qr(working[0], working[4], working[8], working[12]);
        chacha_qr(working[1], working[5], working[9], working[13]);
        chacha_qr(working[2], working[6], working[10], working[14]);
        chacha_qr(working[3], working[7], working[11], working[15]);
        chacha_qr(working[0], working[5], working[10], working[15]);
        chacha_qr(working[1], working[6], working[11], working[12]);
        chacha_qr(working[2], working[7], working[8], working[13]);
        chacha_qr(working[3], working[4], working[9], working[14]);
    }
    for (int i = 0; i < 16; ++i) {
        store_le32(out + i * 4, working[i] + state[i]);
    }
    secure_zero(state, sizeof(state));
    secure_zero(working, sizeof(working));
}

void chacha20_xor(
    const std::array<uint8_t, kChaChaKeySize>& key,
    uint32_t initial_counter,
    const std::array<uint8_t, kChaChaNonceSize>& nonce,
    const uint8_t* in,
    uint8_t* out,
    size_t len
) noexcept {
    uint8_t keystream[64];
    uint32_t counter = initial_counter;
    size_t offset = 0;
    while (offset < len) {
        chacha20_block(key, counter++, nonce, keystream);
        size_t chunk = std::min<size_t>(64, len - offset);
        for (size_t i = 0; i < chunk; ++i) {
            out[offset + i] = in[offset + i] ^ keystream[i];
        }
        offset += chunk;
    }
    secure_zero(keystream, sizeof(keystream));
}

struct Poly1305 {
    uint32_t r[5]{};
    uint32_t h[5]{};
    uint32_t pad[4]{};
    uint8_t buf[16]{};
    size_t leftover = 0;

    void init(const uint8_t key[32]) noexcept {
        uint32_t t0 = load_le32(key + 0) & 0x0fffffffu;
        uint32_t t1 = load_le32(key + 4) & 0x0ffffffcu;
        uint32_t t2 = load_le32(key + 8) & 0x0ffffffcu;
        uint32_t t3 = load_le32(key + 12) & 0x0ffffffcu;
        r[0] = t0 & 0x03ffffffu;
        r[1] = ((t0 >> 26) | (t1 << 6)) & 0x03ffff03u;
        r[2] = ((t1 >> 20) | (t2 << 12)) & 0x03ffc0ffu;
        r[3] = ((t2 >> 14) | (t3 << 18)) & 0x03f03fffu;
        r[4] = (t3 >> 8) & 0x000fffffu;
        std::memset(h, 0, sizeof(h));
        pad[0] = load_le32(key + 16);
        pad[1] = load_le32(key + 20);
        pad[2] = load_le32(key + 24);
        pad[3] = load_le32(key + 28);
        leftover = 0;
    }

    void blocks(const uint8_t* m, size_t len, uint32_t hibit) noexcept {
        uint32_t r0 = r[0], r1 = r[1], r2 = r[2], r3 = r[3], r4 = r[4];
        uint32_t s1 = r1 * 5, s2 = r2 * 5, s3 = r3 * 5, s4 = r4 * 5;
        uint32_t h0 = h[0], h1 = h[1], h2 = h[2], h3 = h[3], h4 = h[4];

        while (len >= 16) {
            uint32_t t0 = load_le32(m + 0);
            uint32_t t1 = load_le32(m + 4);
            uint32_t t2 = load_le32(m + 8);
            uint32_t t3 = load_le32(m + 12);

            h0 += t0 & 0x03ffffffu;
            h1 += ((t0 >> 26) | (t1 << 6)) & 0x03ffffffu;
            h2 += ((t1 >> 20) | (t2 << 12)) & 0x03ffffffu;
            h3 += ((t2 >> 14) | (t3 << 18)) & 0x03ffffffu;
            h4 += (t3 >> 8) | (hibit << 24);

            uint64_t d0 = uint64_t(h0) * r0 + uint64_t(h1) * s4 + uint64_t(h2) * s3 + uint64_t(h3) * s2 + uint64_t(h4) * s1;
            uint64_t d1 = uint64_t(h0) * r1 + uint64_t(h1) * r0 + uint64_t(h2) * s4 + uint64_t(h3) * s3 + uint64_t(h4) * s2;
            uint64_t d2 = uint64_t(h0) * r2 + uint64_t(h1) * r1 + uint64_t(h2) * r0 + uint64_t(h3) * s4 + uint64_t(h4) * s3;
            uint64_t d3 = uint64_t(h0) * r3 + uint64_t(h1) * r2 + uint64_t(h2) * r1 + uint64_t(h3) * r0 + uint64_t(h4) * s4;
            uint64_t d4 = uint64_t(h0) * r4 + uint64_t(h1) * r3 + uint64_t(h2) * r2 + uint64_t(h3) * r1 + uint64_t(h4) * r0;

            uint32_t c = uint32_t(d0 >> 26); h0 = uint32_t(d0) & 0x03ffffffu; d1 += c;
            c = uint32_t(d1 >> 26); h1 = uint32_t(d1) & 0x03ffffffu; d2 += c;
            c = uint32_t(d2 >> 26); h2 = uint32_t(d2) & 0x03ffffffu; d3 += c;
            c = uint32_t(d3 >> 26); h3 = uint32_t(d3) & 0x03ffffffu; d4 += c;
            c = uint32_t(d4 >> 26); h4 = uint32_t(d4) & 0x03ffffffu; h0 += c * 5;
            c = h0 >> 26; h0 &= 0x03ffffffu; h1 += c;

            m += 16;
            len -= 16;
        }
        h[0] = h0; h[1] = h1; h[2] = h2; h[3] = h3; h[4] = h4;
    }

    void update(const uint8_t* m, size_t len) noexcept {
        if (leftover) {
            size_t want = std::min(16 - leftover, len);
            std::memcpy(buf + leftover, m, want);
            m += want;
            len -= want;
            leftover += want;
            if (leftover < 16) return;
            blocks(buf, 16, 1);
            leftover = 0;
        }
        if (len >= 16) {
            size_t want = len & ~size_t(15);
            blocks(m, want, 1);
            m += want;
            len -= want;
        }
        if (len) {
            std::memcpy(buf, m, len);
            leftover = len;
        }
    }

    void pad16(size_t data_len) noexcept {
        size_t rem = data_len % 16;
        if (rem != 0) {
            uint8_t zeros[16]{};
            update(zeros, 16 - rem);
        }
    }

    void finish(uint8_t mac[16]) noexcept {
        if (leftover) {
            buf[leftover++] = 1;
            while (leftover < 16) buf[leftover++] = 0;
            blocks(buf, 16, 0);
        }
        uint32_t h0 = h[0], h1 = h[1], h2 = h[2], h3 = h[3], h4 = h[4];
        uint32_t c = h1 >> 26; h1 &= 0x03ffffffu;
        h2 += c; c = h2 >> 26; h2 &= 0x03ffffffu;
        h3 += c; c = h3 >> 26; h3 &= 0x03ffffffu;
        h4 += c; c = h4 >> 26; h4 &= 0x03ffffffu;
        h0 += c * 5; c = h0 >> 26; h0 &= 0x03ffffffu;
        h1 += c;

        uint32_t g0 = h0 + 5; c = g0 >> 26; g0 &= 0x03ffffffu;
        uint32_t g1 = h1 + c; c = g1 >> 26; g1 &= 0x03ffffffu;
        uint32_t g2 = h2 + c; c = g2 >> 26; g2 &= 0x03ffffffu;
        uint32_t g3 = h3 + c; c = g3 >> 26; g3 &= 0x03ffffffu;
        uint32_t g4 = h4 + c - (1u << 26);

        uint32_t mask = (g4 >> 31) - 1;
        g0 &= mask; g1 &= mask; g2 &= mask; g3 &= mask; g4 &= mask;
        mask = ~mask;
        h0 = (h0 & mask) | g0;
        h1 = (h1 & mask) | g1;
        h2 = (h2 & mask) | g2;
        h3 = (h3 & mask) | g3;
        h4 = (h4 & mask) | g4;

        uint64_t f0 = (h0 | (h1 << 26)) + uint64_t(pad[0]);
        uint64_t f1 = ((h1 >> 6) | (h2 << 20)) + uint64_t(pad[1]) + (f0 >> 32);
        uint64_t f2 = ((h2 >> 12) | (h3 << 14)) + uint64_t(pad[2]) + (f1 >> 32);
        uint64_t f3 = ((h3 >> 18) | (h4 << 8)) + uint64_t(pad[3]) + (f2 >> 32);

        store_le32(mac + 0, static_cast<uint32_t>(f0));
        store_le32(mac + 4, static_cast<uint32_t>(f1));
        store_le32(mac + 8, static_cast<uint32_t>(f2));
        store_le32(mac + 12, static_cast<uint32_t>(f3));
        secure_zero(this, sizeof(*this));
    }
};

void compute_poly1305_tag(
    const std::array<uint8_t, kChaChaKeySize>& key,
    const std::array<uint8_t, kChaChaNonceSize>& nonce,
    const std::vector<uint8_t>& aad,
    const uint8_t* ciphertext,
    size_t ct_len,
    uint8_t out_tag[kPoly1305TagSize]
) noexcept {
    uint8_t otk_block[64];
    chacha20_block(key, 0, nonce, otk_block);
    Poly1305 poly;
    poly.init(otk_block);
    secure_zero(otk_block, sizeof(otk_block));

    if (!aad.empty()) {
        poly.update(aad.data(), aad.size());
        poly.pad16(aad.size());
    }
    if (ct_len > 0) {
        poly.update(ciphertext, ct_len);
        poly.pad16(ct_len);
    }
    uint8_t lens[16];
    store_le64(lens, static_cast<uint64_t>(aad.size()));
    store_le64(lens + 8, static_cast<uint64_t>(ct_len));
    poly.update(lens, 16);
    poly.finish(out_tag);
}

} // namespace

void secure_zero(void* ptr, size_t len) noexcept {
    if (!ptr || len == 0) return;
    volatile uint8_t* p = static_cast<volatile uint8_t*>(ptr);
    while (len--) {
        *p++ = 0;
    }
}

bool constant_time_eq(const uint8_t* a, const uint8_t* b, size_t len) noexcept {
    volatile uint8_t diff = 0;
    for (size_t i = 0; i < len; ++i) {
        diff |= static_cast<uint8_t>(a[i] ^ b[i]);
    }
    return diff == 0;
}

std::array<uint8_t, kSha256Size> sha256(const uint8_t* data, size_t len) {
    Sha256Ctx ctx;
    sha256_init(ctx);
    if (len > 0 && data != nullptr) {
        sha256_update(ctx, data, len);
    }
    return sha256_final(ctx);
}

std::array<uint8_t, kSha256Size> sha256(const std::string& data) {
    return sha256(reinterpret_cast<const uint8_t*>(data.data()), data.size());
}

std::array<uint8_t, kSha256Size> hmac_sha256(
    const uint8_t* key, size_t key_len,
    const uint8_t* data, size_t data_len
) {
    uint8_t k_pad[64]{};
    if (key_len > 64) {
        auto hashed = sha256(key, key_len);
        std::memcpy(k_pad, hashed.data(), kSha256Size);
        secure_zero(hashed.data(), hashed.size());
    } else if (key != nullptr && key_len > 0) {
        std::memcpy(k_pad, key, key_len);
    }

    uint8_t i_pad[64];
    uint8_t o_pad[64];
    for (size_t i = 0; i < 64; ++i) {
        i_pad[i] = k_pad[i] ^ 0x36u;
        o_pad[i] = k_pad[i] ^ 0x5cu;
    }

    Sha256Ctx inner;
    sha256_init(inner);
    sha256_update(inner, i_pad, 64);
    if (data != nullptr && data_len > 0) {
        sha256_update(inner, data, data_len);
    }
    auto inner_hash = sha256_final(inner);

    Sha256Ctx outer;
    sha256_init(outer);
    sha256_update(outer, o_pad, 64);
    sha256_update(outer, inner_hash.data(), inner_hash.size());
    auto res = sha256_final(outer);

    secure_zero(k_pad, sizeof(k_pad));
    secure_zero(i_pad, sizeof(i_pad));
    secure_zero(o_pad, sizeof(o_pad));
    secure_zero(inner_hash.data(), inner_hash.size());
    return res;
}

std::array<uint8_t, kSha256Size> hkdf_sha256(
    const uint8_t* salt, size_t salt_len,
    const uint8_t* ikm, size_t ikm_len,
    const uint8_t* info, size_t info_len
) {
    uint8_t zero_salt[kSha256Size]{};
    const uint8_t* actual_salt = (salt && salt_len > 0) ? salt : zero_salt;
    size_t actual_salt_len = (salt && salt_len > 0) ? salt_len : kSha256Size;

    auto prk = hmac_sha256(actual_salt, actual_salt_len, ikm, ikm_len);
    std::vector<uint8_t> t_in;
    t_in.reserve(info_len + 1);
    if (info && info_len > 0) {
        t_in.insert(t_in.end(), info, info + info_len);
    }
    t_in.push_back(0x01);
    auto okm = hmac_sha256(prk.data(), prk.size(), t_in.data(), t_in.size());
    secure_zero(prk.data(), prk.size());
    secure_wipe(t_in);
    return okm;
}

bool chacha20_poly1305_encrypt(
    const std::array<uint8_t, kChaChaKeySize>& key,
    const std::array<uint8_t, kChaChaNonceSize>& nonce,
    const std::vector<uint8_t>& aad,
    const std::vector<uint8_t>& plaintext,
    std::vector<uint8_t>& ciphertext_with_tag
) {
    ciphertext_with_tag.resize(plaintext.size() + kPoly1305TagSize);
    if (!plaintext.empty()) {
        chacha20_xor(key, 1, nonce, plaintext.data(), ciphertext_with_tag.data(), plaintext.size());
    }
    compute_poly1305_tag(
        key, nonce, aad,
        ciphertext_with_tag.data(), plaintext.size(),
        ciphertext_with_tag.data() + plaintext.size()
    );
    return true;
}

bool chacha20_poly1305_decrypt(
    const std::array<uint8_t, kChaChaKeySize>& key,
    const std::array<uint8_t, kChaChaNonceSize>& nonce,
    const std::vector<uint8_t>& aad,
    const std::vector<uint8_t>& ciphertext_with_tag,
    std::vector<uint8_t>& plaintext
) {
    if (ciphertext_with_tag.size() < kPoly1305TagSize) {
        return false;
    }
    size_t ct_len = ciphertext_with_tag.size() - kPoly1305TagSize;
    uint8_t expected_tag[kPoly1305TagSize];
    compute_poly1305_tag(
        key, nonce, aad,
        ciphertext_with_tag.data(), ct_len,
        expected_tag
    );
    bool valid = constant_time_eq(
        expected_tag,
        ciphertext_with_tag.data() + ct_len,
        kPoly1305TagSize
    );
    secure_zero(expected_tag, sizeof(expected_tag));
    if (!valid) {
        return false;
    }
    plaintext.resize(ct_len);
    if (ct_len > 0) {
        chacha20_xor(key, 1, nonce, ciphertext_with_tag.data(), plaintext.data(), ct_len);
    }
    return true;
}

bool random_bytes(uint8_t* out, size_t len) {
    if (!out || len == 0) return false;
    std::ifstream urandom("/dev/urandom", std::ios::binary);
    if (!urandom.is_open()) return false;
    urandom.read(reinterpret_cast<char*>(out), static_cast<std::streamsize>(len));
    return urandom.good();
}

std::string to_hex(const uint8_t* data, size_t len) {
    static constexpr char kHex[] = "0123456789abcdef";
    std::string out;
    out.resize(len * 2);
    for (size_t i = 0; i < len; ++i) {
        out[i * 2] = kHex[(data[i] >> 4) & 0x0Fu];
        out[i * 2 + 1] = kHex[data[i] & 0x0Fu];
    }
    return out;
}

bool from_hex(const std::string& hex, std::vector<uint8_t>& out) {
    if (hex.size() % 2 != 0) return false;
    out.clear();
    out.reserve(hex.size() / 2);
    auto nibble = [](char c) -> int {
        if (c >= '0' && c <= '9') return c - '0';
        if (c >= 'a' && c <= 'f') return c - 'a' + 10;
        if (c >= 'A' && c <= 'F') return c - 'A' + 10;
        return -1;
    };
    for (size_t i = 0; i < hex.size(); i += 2) {
        int hi = nibble(hex[i]);
        int lo = nibble(hex[i + 1]);
        if (hi < 0 || lo < 0) return false;
        out.push_back(static_cast<uint8_t>((hi << 4) | lo));
    }
    return true;
}

std::string to_base64url(const uint8_t* data, size_t len) {
    static constexpr char kTbl[] =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";
    std::string out;
    out.reserve(((len + 2) / 3) * 4);
    for (size_t i = 0; i < len; i += 3) {
        uint32_t b0 = data[i];
        uint32_t b1 = (i + 1 < len) ? data[i + 1] : 0;
        uint32_t b2 = (i + 2 < len) ? data[i + 2] : 0;
        uint32_t triple = (b0 << 16) | (b1 << 8) | b2;
        out.push_back(kTbl[(triple >> 18) & 0x3Fu]);
        out.push_back(kTbl[(triple >> 12) & 0x3Fu]);
        if (i + 1 < len) out.push_back(kTbl[(triple >> 6) & 0x3Fu]);
        if (i + 2 < len) out.push_back(kTbl[triple & 0x3Fu]);
    }
    return out;
}

} // namespace telefam::crypto
