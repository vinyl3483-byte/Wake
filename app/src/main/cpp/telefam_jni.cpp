#include <jni.h>
#include "telefam_auth_engine.hpp"
#include "telefam_chat.hpp"
#include "telefam_contacts.hpp"
#include "telefam_crypto.hpp"
#include "telefam_profile.hpp"
#include "telefam_settings.hpp"

#include <array>
#include <cstring>
#include <string>
#include <vector>

namespace {

telefam::engine::TelefamCoreEngine g_engine;

std::string jstring_to_std(JNIEnv* env, jstring js) {
    if (!js) return "";
    const char* chars = env->GetStringUTFChars(js, nullptr);
    if (!chars) return "";
    std::string res(chars);
    env->ReleaseStringUTFChars(js, chars);
    return res;
}

telefam::engine::Channel int_to_channel(jint ch) {
    if (ch == 1) return telefam::engine::Channel::EMAIL;
    if (ch == 2) return telefam::engine::Channel::GOOGLE;
    return telefam::engine::Channel::PHONE;
}

jobjectArray make_result_array(JNIEnv* env, const telefam::engine::EngineResult& r) {
    jclass strClass = env->FindClass("java/lang/String");
    jobjectArray arr = env->NewObjectArray(6, strClass, nullptr);
    env->SetObjectArrayElement(arr, 0, env->NewStringUTF(r.ok ? "1" : "0"));
    env->SetObjectArrayElement(arr, 1, env->NewStringUTF(r.sanitized_message.c_str()));
    env->SetObjectArrayElement(arr, 2, env->NewStringUTF(std::to_string(r.cooldown_remaining_sec).c_str()));
    env->SetObjectArrayElement(arr, 3, env->NewStringUTF(r.normalized_identifier.c_str()));
    env->SetObjectArrayElement(arr, 4, env->NewStringUTF(r.masked_identifier.c_str()));
    env->SetObjectArrayElement(arr, 5, env->NewStringUTF(r.challenge_id.c_str()));
    return arr;
}

} // namespace

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeInit(
    JNIEnv* env,
    jobject /*thiz*/,
    jstring vaultPath,
    jbyteArray masterKey,
    jobjectArray hwFields,
    jlong nowSec
) {
    if (!vaultPath || !masterKey || !hwFields) return JNI_FALSE;
    jsize keyLen = env->GetArrayLength(masterKey);
    if (keyLen != 32) return JNI_FALSE;

    std::array<uint8_t, 32> key{};
    env->GetByteArrayRegion(masterKey, 0, 32, reinterpret_cast<jbyte*>(key.data()));

    auto get_field = [&](jsize idx) -> std::string {
        if (idx >= env->GetArrayLength(hwFields)) return "";
        jstring s = static_cast<jstring>(env->GetObjectArrayElement(hwFields, idx));
        std::string out = jstring_to_std(env, s);
        if (s) env->DeleteLocalRef(s);
        return out;
    };

    telefam::fingerprint::HardwareSnapshot snap;
    snap.device_name = get_field(0);
    snap.manufacturer = get_field(1);
    snap.model = get_field(2);
    snap.board = get_field(3);
    snap.brand = get_field(4);
    snap.hardware = get_field(5);
    snap.abis = get_field(6);
    snap.sdk_level = get_field(7);
    snap.android_id = get_field(8);
    snap.telephony_id = get_field(9);
    snap.keystore_attestation_id = get_field(10);
    snap.screen_metrics = get_field(11);
    snap.local_ip_interfaces = get_field(12);

    std::string path = jstring_to_std(env, vaultPath);
    bool ok = g_engine.initialize(path, key, snap, static_cast<int64_t>(nowSec));
    telefam::crypto::secure_zero(key.data(), key.size());
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeNormalizePhone(
    JNIEnv* env, jobject, jstring dialCode, jstring localNumber
) {
    std::string out = g_engine.validate_and_normalize_phone(
        jstring_to_std(env, dialCode),
        jstring_to_std(env, localNumber)
    );
    return env->NewStringUTF(out.c_str());
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeNormalizeEmail(
    JNIEnv* env, jobject, jstring email
) {
    std::string out = g_engine.validate_and_normalize_email(jstring_to_std(env, email));
    return env->NewStringUTF(out.c_str());
}

JNIEXPORT jboolean JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeValidateOtp(
    JNIEnv* env, jobject, jstring otp
) {
    return g_engine.validate_otp_code(jstring_to_std(env, otp)) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeExtractVerificationToken(
    JNIEnv* env, jobject, jstring uri
) {
    std::string out = g_engine.extract_verification_token(jstring_to_std(env, uri));
    return env->NewStringUTF(out.c_str());
}

JNIEXPORT jlong JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeCheckSendCooldown(
    JNIEnv* env, jobject, jint channel, jstring normalizedId, jlong nowSec
) {
    auto d = g_engine.check_send_allowed(
        int_to_channel(channel),
        jstring_to_std(env, normalizedId),
        static_cast<int64_t>(nowSec)
    );
    return d.allowed ? 0L : static_cast<jlong>(d.remaining_seconds);
}

JNIEXPORT jlong JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeRecordSendSuccess(
    JNIEnv* env, jobject, jint channel, jstring normalizedId, jlong nowSec
) {
    return static_cast<jlong>(g_engine.record_send_success(
        int_to_channel(channel),
        jstring_to_std(env, normalizedId),
        static_cast<int64_t>(nowSec)
    ));
}

JNIEXPORT void JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeApplyServerCooldown(
    JNIEnv* env, jobject, jint channel, jstring normalizedId, jlong retryAfterSec, jlong nowSec
) {
    g_engine.apply_server_cooldown(
        int_to_channel(channel),
        jstring_to_std(env, normalizedId),
        static_cast<int64_t>(retryAfterSec),
        static_cast<int64_t>(nowSec)
    );
}

JNIEXPORT jlong JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeCheckVerifyAllowed(
    JNIEnv* env, jobject, jstring challengeId, jlong nowSec
) {
    int64_t rem = 0;
    bool ok = g_engine.check_verify_allowed(jstring_to_std(env, challengeId), static_cast<int64_t>(nowSec), rem);
    return ok ? 0L : static_cast<jlong>(rem);
}

JNIEXPORT void JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeRecordVerifyFailure(
    JNIEnv* env, jobject, jstring challengeId, jlong nowSec
) {
    g_engine.record_verify_failure(jstring_to_std(env, challengeId), static_cast<int64_t>(nowSec));
}

JNIEXPORT void JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeClearVerifyFailures(
    JNIEnv* env, jobject, jstring challengeId
) {
    g_engine.clear_verify_failures(jstring_to_std(env, challengeId));
}

JNIEXPORT void JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeSaveSession(
    JNIEnv* env, jobject,
    jstring userId, jint channel, jstring maskedId,
    jstring accessToken, jstring refreshToken, jlong expiresAtSec
) {
    g_engine.save_authenticated_session(
        jstring_to_std(env, userId),
        int_to_channel(channel),
        jstring_to_std(env, maskedId),
        jstring_to_std(env, accessToken),
        jstring_to_std(env, refreshToken),
        static_cast<int64_t>(expiresAtSec)
    );
}

JNIEXPORT jobjectArray JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeGetSession(JNIEnv* env, jobject) {
    auto s = g_engine.get_session();
    jclass strClass = env->FindClass("java/lang/String");
    jobjectArray arr = env->NewObjectArray(6, strClass, nullptr);
    env->SetObjectArrayElement(arr, 0, env->NewStringUTF(s.is_authenticated ? "1" : "0"));
    env->SetObjectArrayElement(arr, 1, env->NewStringUTF(s.user_id.c_str()));
    env->SetObjectArrayElement(arr, 2, env->NewStringUTF(s.channel.c_str()));
    env->SetObjectArrayElement(arr, 3, env->NewStringUTF(s.masked_identifier.c_str()));
    env->SetObjectArrayElement(arr, 4, env->NewStringUTF(s.access_token.c_str()));
    env->SetObjectArrayElement(arr, 5, env->NewStringUTF(std::to_string(s.expires_at_sec).c_str()));
    return arr;
}

JNIEXPORT void JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeClearSession(JNIEnv*, jobject) {
    g_engine.clear_session();
}

JNIEXPORT void JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeSetThemeMode(JNIEnv*, jobject, jint mode) {
    g_engine.set_theme_mode(static_cast<int32_t>(mode));
}

JNIEXPORT jint JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeGetThemeMode(JNIEnv*, jobject) {
    return static_cast<jint>(g_engine.get_theme_mode());
}

JNIEXPORT void JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeSetLastTab(JNIEnv*, jobject, jint tab) {
    g_engine.set_last_tab(static_cast<int32_t>(tab));
}

JNIEXPORT jint JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeGetLastTab(JNIEnv*, jobject) {
    return static_cast<jint>(g_engine.get_last_tab());
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeSanitizeDisplayName(
    JNIEnv* env, jobject, jstring raw
) {
    return env->NewStringUTF(telefam::profile::sanitize_display_name(jstring_to_std(env, raw)).c_str());
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeSanitizeUsername(
    JNIEnv* env, jobject, jstring raw
) {
    return env->NewStringUTF(telefam::profile::sanitize_username(jstring_to_std(env, raw)).c_str());
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeSanitizeBio(
    JNIEnv* env, jobject, jstring raw
) {
    return env->NewStringUTF(telefam::profile::sanitize_bio(jstring_to_std(env, raw)).c_str());
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeSanitizeGender(
    JNIEnv* env, jobject, jstring raw
) {
    return env->NewStringUTF(telefam::profile::sanitize_gender(jstring_to_std(env, raw)).c_str());
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeSanitizeCountryCode(
    JNIEnv* env, jobject, jstring raw
) {
    return env->NewStringUTF(telefam::profile::sanitize_country_code(jstring_to_std(env, raw)).c_str());
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeDetectCountryFromSignals(
    JNIEnv* env, jobject, jstring simIso, jstring netIso, jstring localeIso, jstring tzId
) {
    std::string code = telefam::profile::detect_country_from_signals(
        jstring_to_std(env, simIso),
        jstring_to_std(env, netIso),
        jstring_to_std(env, localeIso),
        jstring_to_std(env, tzId)
    );
    return env->NewStringUTF(code.c_str());
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeCountryFromPhone(
    JNIEnv* env, jobject, jstring e164
) {
    return env->NewStringUTF(telefam::profile::country_from_phone_e164(jstring_to_std(env, e164)).c_str());
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeGenerateRandomUsername(
    JNIEnv* env, jobject
) {
    return env->NewStringUTF(telefam::profile::generate_random_tele_username().c_str());
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeGeneratePhoneDisplayName(
    JNIEnv* env, jobject
) {
    return env->NewStringUTF(telefam::profile::generate_phone_display_name().c_str());
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeExtractEmailPrefixName(
    JNIEnv* env, jobject, jstring email
) {
    return env->NewStringUTF(telefam::profile::extract_email_prefix_display_name(jstring_to_std(env, email)).c_str());
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeExtractEmailPrefixUsername(
    JNIEnv* env, jobject, jstring email
) {
    return env->NewStringUTF(telefam::profile::extract_email_prefix_username(jstring_to_std(env, email)).c_str());
}

JNIEXPORT jboolean JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeValidateImageBytes(
    JNIEnv* env, jobject, jstring ext, jbyteArray data, jint maxBytes
) {
    if (!data) return JNI_FALSE;
    jsize len = env->GetArrayLength(data);
    if (len <= 0 || len > maxBytes) return JNI_FALSE;
    std::vector<uint8_t> buf(static_cast<size_t>(len));
    env->GetByteArrayRegion(data, 0, len, reinterpret_cast<jbyte*>(buf.data()));
    bool ok = telefam::profile::validate_image_magic_and_extension(
        jstring_to_std(env, ext), buf.data(), buf.size(), static_cast<size_t>(maxBytes)
    );
    telefam::crypto::secure_wipe(buf);
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeComputeMediaFingerprint(
    JNIEnv* env, jobject, jbyteArray data
) {
    if (!data) return env->NewStringUTF("");
    jsize len = env->GetArrayLength(data);
    if (len <= 0) return env->NewStringUTF("");
    std::vector<uint8_t> buf(static_cast<size_t>(len));
    env->GetByteArrayRegion(data, 0, len, reinterpret_cast<jbyte*>(buf.data()));
    std::string fp = telefam::profile::compute_media_fingerprint(buf.data(), buf.size());
    telefam::crypto::secure_wipe(buf);
    return env->NewStringUTF(fp.c_str());
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeGenerateRandomMediaId(
    JNIEnv* env, jobject, jstring ext
) {
    return env->NewStringUTF(telefam::profile::generate_random_media_id(jstring_to_std(env, ext)).c_str());
}

JNIEXPORT jbyteArray JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeEncryptBlob(
    JNIEnv* env, jobject, jstring aadSuffix, jbyteArray plainBytes
) {
    if (!plainBytes) return nullptr;
    jsize len = env->GetArrayLength(plainBytes);
    std::vector<uint8_t> plain(static_cast<size_t>(len));
    if (len > 0) {
        env->GetByteArrayRegion(plainBytes, 0, len, reinterpret_cast<jbyte*>(plain.data()));
    }
    std::vector<uint8_t> enc;
    bool ok = g_engine.encrypt_for_vault(jstring_to_std(env, aadSuffix), plain, enc);
    telefam::crypto::secure_wipe(plain);
    if (!ok) return nullptr;
    jbyteArray out = env->NewByteArray(static_cast<jsize>(enc.size()));
    env->SetByteArrayRegion(out, 0, static_cast<jsize>(enc.size()), reinterpret_cast<const jbyte*>(enc.data()));
    return out;
}

JNIEXPORT jbyteArray JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeDecryptBlob(
    JNIEnv* env, jobject, jstring aadSuffix, jbyteArray encBytes
) {
    if (!encBytes) return nullptr;
    jsize len = env->GetArrayLength(encBytes);
    std::vector<uint8_t> enc(static_cast<size_t>(len));
    if (len > 0) {
        env->GetByteArrayRegion(encBytes, 0, len, reinterpret_cast<jbyte*>(enc.data()));
    }
    std::vector<uint8_t> plain;
    bool ok = g_engine.decrypt_from_vault(jstring_to_std(env, aadSuffix), enc, plain);
    if (!ok) return nullptr;
    jbyteArray out = env->NewByteArray(static_cast<jsize>(plain.size()));
    if (!plain.empty()) {
        env->SetByteArrayRegion(out, 0, static_cast<jsize>(plain.size()), reinterpret_cast<const jbyte*>(plain.data()));
    }
    telefam::crypto::secure_wipe(plain);
    return out;
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeGetDeviceFingerprint(JNIEnv* env, jobject) {
    return env->NewStringUTF(g_engine.get_device_fingerprint().c_str());
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeGetIpFingerprint(JNIEnv* env, jobject) {
    return env->NewStringUTF(g_engine.get_ip_fingerprint().c_str());
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeGetIdentifierBlindIndex(
    JNIEnv* env, jobject, jstring normalizedId
) {
    return env->NewStringUTF(g_engine.get_identifier_blind_index(jstring_to_std(env, normalizedId)).c_str());
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeBuildSignedEnvelope(
    JNIEnv* env, jobject, jstring method, jstring path, jstring bodyJson, jlong timestampSec
) {
    std::string out = g_engine.build_signed_request_envelope(
        jstring_to_std(env, method),
        jstring_to_std(env, path),
        jstring_to_std(env, bodyJson),
        static_cast<int64_t>(timestampSec)
    );
    return env->NewStringUTF(out.c_str());
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeSanitizeError(
    JNIEnv* env, jobject, jint httpStatus, jstring internalCode
) {
    std::string out = g_engine.sanitize_error(static_cast<int>(httpStatus), jstring_to_std(env, internalCode));
    return env->NewStringUTF(out.c_str());
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeFormatCountdown(
    JNIEnv* env, jobject, jlong remainingSeconds
) {
    std::string out = g_engine.format_countdown(static_cast<int64_t>(remainingSeconds));
    return env->NewStringUTF(out.c_str());
}

JNIEXPORT jboolean JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeIsSimulationAvailable(JNIEnv*, jobject) {
    return g_engine.is_simulation_compiled() ? JNI_TRUE : JNI_FALSE;
}

#ifdef TELEFAM_DEBUG_SIMULATION
JNIEXPORT jobjectArray JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeDebugSimulateSendOtp(
    JNIEnv* env, jobject, jint channel, jstring normalizedId, jlong nowSec
) {
    auto res = g_engine.debug_simulate_send_otp(
        int_to_channel(channel),
        jstring_to_std(env, normalizedId),
        static_cast<int64_t>(nowSec)
    );
    return make_result_array(env, res);
}

JNIEXPORT jobjectArray JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeDebugSimulateVerifyOtp(
    JNIEnv* env, jobject, jstring challengeId, jstring otp, jlong nowSec
) {
    auto res = g_engine.debug_simulate_verify_otp(
        jstring_to_std(env, challengeId),
        jstring_to_std(env, otp),
        static_cast<int64_t>(nowSec)
    );
    return make_result_array(env, res);
}

JNIEXPORT jobjectArray JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeDebugSimulateVerifyLink(
    JNIEnv* env, jobject, jstring token, jlong nowSec
) {
    auto res = g_engine.debug_simulate_verify_link(
        jstring_to_std(env, token),
        static_cast<int64_t>(nowSec)
    );
    return make_result_array(env, res);
}

JNIEXPORT jobjectArray JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeDebugSimulateGoogleAuth(
    JNIEnv* env, jobject, jstring emailOrSub, jlong nowSec
) {
    auto res = g_engine.debug_simulate_google_auth(
        jstring_to_std(env, emailOrSub),
        static_cast<int64_t>(nowSec)
    );
    return make_result_array(env, res);
}
#else
JNIEXPORT jobjectArray JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeDebugSimulateSendOtp(
    JNIEnv* env, jobject, jint, jstring, jlong
) {
    telefam::engine::EngineResult r;
    r.ok = false;
    r.sanitized_message = "An error has occurred. Please try again.";
    return make_result_array(env, r);
}

JNIEXPORT jobjectArray JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeDebugSimulateVerifyOtp(
    JNIEnv* env, jobject, jstring, jstring, jlong
) {
    telefam::engine::EngineResult r;
    r.ok = false;
    r.sanitized_message = "An error has occurred. Please try again.";
    return make_result_array(env, r);
}

JNIEXPORT jobjectArray JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeDebugSimulateVerifyLink(
    JNIEnv* env, jobject, jstring, jlong
) {
    telefam::engine::EngineResult r;
    r.ok = false;
    r.sanitized_message = "An error has occurred. Please try again.";
    return make_result_array(env, r);
}

JNIEXPORT jobjectArray JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeDebugSimulateGoogleAuth(
    JNIEnv* env, jobject, jstring, jlong
) {
    telefam::engine::EngineResult r;
    r.ok = false;
    r.sanitized_message = "An error has occurred. Please try again.";
    return make_result_array(env, r);
}
#endif

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeSanitizeNickname(
    JNIEnv* env, jobject, jstring raw
) {
    return env->NewStringUTF(telefam::contacts::sanitize_nickname(jstring_to_std(env, raw)).c_str());
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeSanitizeReportReason(
    JNIEnv* env, jobject, jstring raw
) {
    return env->NewStringUTF(telefam::contacts::sanitize_report_reason(jstring_to_std(env, raw)).c_str());
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeSanitizeReportDetails(
    JNIEnv* env, jobject, jstring raw
) {
    return env->NewStringUTF(telefam::contacts::sanitize_report_details(jstring_to_std(env, raw)).c_str());
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeSanitizeSearchQuery(
    JNIEnv* env, jobject, jstring raw
) {
    return env->NewStringUTF(telefam::contacts::sanitize_search_query(jstring_to_std(env, raw)).c_str());
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeBuildProfileShareLink(
    JNIEnv* env, jobject, jstring username
) {
    return env->NewStringUTF(telefam::contacts::build_profile_share_link(jstring_to_std(env, username)).c_str());
}

JNIEXPORT jlong JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeCheckAndRecordFollowAction(
    JNIEnv* env, jobject, jstring targetUserId, jboolean isFollow, jlong nowSec
) {
    return static_cast<jlong>(g_engine.check_follow_action_allowed(
        jstring_to_std(env, targetUserId),
        isFollow == JNI_TRUE,
        static_cast<int64_t>(nowSec)
    ));
}

JNIEXPORT jint JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeGetClientBotRiskSignal(
    JNIEnv*, jobject, jlong nowSec
) {
    return static_cast<jint>(g_engine.get_client_bot_risk_signal(static_cast<int64_t>(nowSec)));
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeSanitizeContactError(
    JNIEnv* env, jobject, jint httpStatus, jstring internalCode
) {
    return env->NewStringUTF(
        telefam::contacts::sanitize_contact_error(static_cast<int>(httpStatus), jstring_to_std(env, internalCode)).c_str()
    );
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeDebugGetSimulatedDirectoryJson(
    JNIEnv* env, jobject
) {
#ifdef TELEFAM_DEBUG_SIMULATION
    return env->NewStringUTF(telefam::contacts::debug_get_simulated_directory_json().c_str());
#else
    return env->NewStringUTF("[]");
#endif
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeSanitizePrivacyAudience(
    JNIEnv* env, jobject, jstring raw
) {
    return env->NewStringUTF(telefam::settings::sanitize_privacy_audience(jstring_to_std(env, raw)).c_str());
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeSanitizeThemePreset(
    JNIEnv* env, jobject, jstring raw
) {
    return env->NewStringUTF(telefam::settings::sanitize_theme_preset(jstring_to_std(env, raw)).c_str());
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeSanitizeBubbleStyle(
    JNIEnv* env, jobject, jstring raw
) {
    return env->NewStringUTF(telefam::settings::sanitize_bubble_style(jstring_to_std(env, raw)).c_str());
}

JNIEXPORT void JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeSetThemePreset(
    JNIEnv* env, jobject, jstring presetId
) {
    g_engine.set_theme_preset(jstring_to_std(env, presetId));
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeGetThemePreset(JNIEnv* env, jobject) {
    return env->NewStringUTF(g_engine.get_theme_preset().c_str());
}

JNIEXPORT void JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeSetBubbleStyle(
    JNIEnv* env, jobject, jstring bubbleId
) {
    g_engine.set_bubble_style(jstring_to_std(env, bubbleId));
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeGetBubbleStyle(JNIEnv* env, jobject) {
    return env->NewStringUTF(g_engine.get_bubble_style().c_str());
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeSanitizeSettingsError(
    JNIEnv* env, jobject, jint httpStatus, jstring internalCode
) {
    return env->NewStringUTF(
        telefam::settings::sanitize_settings_error(static_cast<int>(httpStatus), jstring_to_std(env, internalCode)).c_str()
    );
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeSanitizeMessageText(
    JNIEnv* env, jobject, jstring raw
) {
    return env->NewStringUTF(telefam::chat::sanitize_message_text(jstring_to_std(env, raw)).c_str());
}

JNIEXPORT jlong JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeSanitizeDisappearingSeconds(
    JNIEnv*, jobject, jlong rawSec
) {
    return static_cast<jlong>(telefam::chat::sanitize_disappearing_seconds(static_cast<int64_t>(rawSec)));
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeSanitizeStickerType(
    JNIEnv* env, jobject, jstring raw
) {
    return env->NewStringUTF(telefam::chat::sanitize_sticker_type(jstring_to_std(env, raw)).c_str());
}

JNIEXPORT jboolean JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeValidateStickerMediaUrl(
    JNIEnv* env, jobject, jstring url
) {
    return telefam::chat::validate_sticker_media_url(jstring_to_std(env, url)) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeFormatSafetyNumberBlocks(
    JNIEnv* env, jobject, jstring rawDigits
) {
    return env->NewStringUTF(telefam::chat::format_safety_number_blocks(jstring_to_std(env, rawDigits)).c_str());
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeFormatMessagePreview(
    JNIEnv* env, jobject, jstring msgType, jstring bodyOrTitle
) {
    return env->NewStringUTF(
        telefam::chat::format_message_preview(
            jstring_to_std(env, msgType),
            jstring_to_std(env, bodyOrTitle)
        ).c_str()
    );
}

JNIEXPORT jstring JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeExtractHttpsLinksJoined(
    JNIEnv* env, jobject, jstring text
) {
    return env->NewStringUTF(telefam::chat::extract_https_links_joined(jstring_to_std(env, text)).c_str());
}

JNIEXPORT jbyteArray JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeSealSignalBackup(
    JNIEnv* env, jobject, jstring userId, jbyteArray keyMaterial, jbyteArray plainBytes
) {
    if (!userId || !keyMaterial || !plainBytes) return nullptr;
    jsize keyLen = env->GetArrayLength(keyMaterial);
    jsize plainLen = env->GetArrayLength(plainBytes);
    if (keyLen < 16 || plainLen <= 0) return nullptr;
    std::vector<uint8_t> km(static_cast<size_t>(keyLen));
    std::vector<uint8_t> plain(static_cast<size_t>(plainLen));
    env->GetByteArrayRegion(keyMaterial, 0, keyLen, reinterpret_cast<jbyte*>(km.data()));
    env->GetByteArrayRegion(plainBytes, 0, plainLen, reinterpret_cast<jbyte*>(plain.data()));

    std::vector<uint8_t> sealed;
    bool ok = telefam::chat::seal_signal_backup(jstring_to_std(env, userId), km, plain, sealed);
    telefam::crypto::secure_wipe(km);
    telefam::crypto::secure_wipe(plain);
    if (!ok) return nullptr;

    jbyteArray out = env->NewByteArray(static_cast<jsize>(sealed.size()));
    env->SetByteArrayRegion(out, 0, static_cast<jsize>(sealed.size()), reinterpret_cast<const jbyte*>(sealed.data()));
    return out;
}

JNIEXPORT jbyteArray JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeOpenSignalBackup(
    JNIEnv* env, jobject, jstring userId, jbyteArray keyMaterial, jbyteArray sealedBytes
) {
    if (!userId || !keyMaterial || !sealedBytes) return nullptr;
    jsize keyLen = env->GetArrayLength(keyMaterial);
    jsize sealedLen = env->GetArrayLength(sealedBytes);
    if (keyLen < 16 || sealedLen <= 28) return nullptr;
    std::vector<uint8_t> km(static_cast<size_t>(keyLen));
    std::vector<uint8_t> sealed(static_cast<size_t>(sealedLen));
    env->GetByteArrayRegion(keyMaterial, 0, keyLen, reinterpret_cast<jbyte*>(km.data()));
    env->GetByteArrayRegion(sealedBytes, 0, sealedLen, reinterpret_cast<jbyte*>(sealed.data()));

    std::vector<uint8_t> plain;
    bool ok = telefam::chat::open_signal_backup(jstring_to_std(env, userId), km, sealed, plain);
    telefam::crypto::secure_wipe(km);
    telefam::crypto::secure_wipe(sealed);
    if (!ok) return nullptr;

    jbyteArray out = env->NewByteArray(static_cast<jsize>(plain.size()));
    if (!plain.empty()) {
        env->SetByteArrayRegion(out, 0, static_cast<jsize>(plain.size()), reinterpret_cast<const jbyte*>(plain.data()));
    }
    telefam::crypto::secure_wipe(plain);
    return out;
}

JNIEXPORT jboolean JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeHasLockedChatsPassword(JNIEnv*, jobject) {
    return g_engine.has_locked_chats_password() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jobjectArray JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeCreateLockedChatsPassword(
    JNIEnv* env, jobject, jstring passcode, jstring confirmPasscode
) {
    auto res = g_engine.create_locked_chats_password(
        jstring_to_std(env, passcode),
        jstring_to_std(env, confirmPasscode)
    );
    return make_result_array(env, res);
}

JNIEXPORT jobjectArray JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeVerifyLockedChatsPassword(
    JNIEnv* env, jobject, jstring passcode, jlong nowSec
) {
    auto res = g_engine.verify_locked_chats_password(
        jstring_to_std(env, passcode),
        static_cast<int64_t>(nowSec)
    );
    return make_result_array(env, res);
}

JNIEXPORT jobjectArray JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeChangeLockedChatsPassword(
    JNIEnv* env, jobject, jstring currentPasscode, jstring newPasscode, jstring confirmPasscode, jlong nowSec
) {
    auto res = g_engine.change_locked_chats_password(
        jstring_to_std(env, currentPasscode),
        jstring_to_std(env, newPasscode),
        jstring_to_std(env, confirmPasscode),
        static_cast<int64_t>(nowSec)
    );
    return make_result_array(env, res);
}

JNIEXPORT void JNICALL
Java_com_telefam_company_app_nativecore_TelefamNativeEngine_nativeResetLockedChatsPassword(JNIEnv*, jobject) {
    g_engine.reset_locked_chats_password();
}

} // extern "C"

