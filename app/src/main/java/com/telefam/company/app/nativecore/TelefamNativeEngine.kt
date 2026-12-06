package com.telefam.company.app.nativecore

import androidx.annotation.Keep

@Keep
object TelefamNativeEngine {

    init {
        System.loadLibrary("telefam_core")
    }

    external fun nativeInit(
        vaultPath: String,
        masterKey: ByteArray,
        hwFields: Array<String>,
        nowSec: Long
    ): Boolean

    external fun nativeNormalizePhone(dialCode: String, localNumber: String): String
    external fun nativeNormalizeEmail(email: String): String
    external fun nativeValidateOtp(otp: String): Boolean
    external fun nativeExtractVerificationToken(uri: String): String

    external fun nativeCheckSendCooldown(channel: Int, normalizedId: String, nowSec: Long): Long
    external fun nativeRecordSendSuccess(channel: Int, normalizedId: String, nowSec: Long): Long
    external fun nativeApplyServerCooldown(
        channel: Int,
        normalizedId: String,
        retryAfterSec: Long,
        nowSec: Long
    )

    external fun nativeCheckVerifyAllowed(challengeId: String, nowSec: Long): Long
    external fun nativeRecordVerifyFailure(challengeId: String, nowSec: Long)
    external fun nativeClearVerifyFailures(challengeId: String)

    external fun nativeSaveSession(
        userId: String,
        channel: Int,
        maskedId: String,
        accessToken: String,
        refreshToken: String,
        expiresAtSec: Long
    )

    external fun nativeGetSession(): Array<String>
    external fun nativeClearSession()
    external fun nativeSetThemeMode(mode: Int)
    external fun nativeGetThemeMode(): Int
    external fun nativeSetLastTab(tab: Int)
    external fun nativeGetLastTab(): Int

    external fun nativeSanitizeDisplayName(raw: String): String
    external fun nativeSanitizeUsername(raw: String): String
    external fun nativeSanitizeBio(raw: String): String
    external fun nativeSanitizeGender(raw: String): String
    external fun nativeSanitizeCountryCode(raw: String): String
    external fun nativeDetectCountryFromSignals(
        simIso: String,
        netIso: String,
        localeIso: String,
        tzId: String
    ): String
    external fun nativeCountryFromPhone(e164: String): String
    external fun nativeGenerateRandomUsername(): String
    external fun nativeGeneratePhoneDisplayName(): String
    external fun nativeExtractEmailPrefixName(email: String): String
    external fun nativeExtractEmailPrefixUsername(email: String): String
    external fun nativeValidateImageBytes(ext: String, data: ByteArray, maxBytes: Int): Boolean
    external fun nativeComputeMediaFingerprint(data: ByteArray): String
    external fun nativeGenerateRandomMediaId(ext: String): String
    external fun nativeEncryptBlob(aadSuffix: String, plainBytes: ByteArray): ByteArray?
    external fun nativeDecryptBlob(aadSuffix: String, encBytes: ByteArray): ByteArray?

    external fun nativeGetDeviceFingerprint(): String
    external fun nativeGetIpFingerprint(): String
    external fun nativeGetIdentifierBlindIndex(normalizedId: String): String

    external fun nativeBuildSignedEnvelope(
        method: String,
        path: String,
        bodyJson: String,
        timestampSec: Long
    ): String

    external fun nativeSanitizeError(httpStatus: Int, internalCode: String): String
    external fun nativeFormatCountdown(remainingSeconds: Long): String
    external fun nativeIsSimulationAvailable(): Boolean

    external fun nativeDebugSimulateSendOtp(
        channel: Int,
        normalizedId: String,
        nowSec: Long
    ): Array<String>

    external fun nativeDebugSimulateVerifyOtp(
        challengeId: String,
        otp: String,
        nowSec: Long
    ): Array<String>

    external fun nativeDebugSimulateVerifyLink(
        token: String,
        nowSec: Long
    ): Array<String>

    external fun nativeDebugSimulateGoogleAuth(
        emailOrSub: String,
        nowSec: Long
    ): Array<String>

    external fun nativeSanitizeNickname(raw: String): String
    external fun nativeSanitizeReportReason(raw: String): String
    external fun nativeSanitizeReportDetails(raw: String): String
    external fun nativeSanitizeSearchQuery(raw: String): String
    external fun nativeBuildProfileShareLink(username: String): String
    external fun nativeCheckAndRecordFollowAction(
        targetUserId: String,
        isFollow: Boolean,
        nowSec: Long
    ): Long
    external fun nativeGetClientBotRiskSignal(nowSec: Long): Int
    external fun nativeSanitizeContactError(httpStatus: Int, internalCode: String): String
    external fun nativeDebugGetSimulatedDirectoryJson(): String

    external fun nativeSanitizePrivacyAudience(raw: String): String
    external fun nativeSanitizeThemePreset(raw: String): String
    external fun nativeSanitizeBubbleStyle(raw: String): String
    external fun nativeSetThemePreset(presetId: String)
    external fun nativeGetThemePreset(): String
    external fun nativeSetBubbleStyle(bubbleId: String)
    external fun nativeGetBubbleStyle(): String
    external fun nativeSanitizeSettingsError(httpStatus: Int, internalCode: String): String

    external fun nativeSanitizeMessageText(raw: String): String
    external fun nativeSanitizeDisappearingSeconds(rawSec: Long): Long
    external fun nativeSanitizeStickerType(raw: String): String
    external fun nativeValidateStickerMediaUrl(url: String): Boolean
    external fun nativeFormatSafetyNumberBlocks(rawDigits: String): String
    external fun nativeFormatMessagePreview(msgType: String, bodyOrTitle: String): String
    external fun nativeExtractHttpsLinksJoined(text: String): String
    external fun nativeSealSignalBackup(userId: String, keyMaterial: ByteArray, plainBytes: ByteArray): ByteArray?
    external fun nativeOpenSignalBackup(userId: String, keyMaterial: ByteArray, sealedBytes: ByteArray): ByteArray?

    external fun nativeHasLockedChatsPassword(): Boolean
    external fun nativeCreateLockedChatsPassword(passcode: String, confirmPasscode: String): Array<String>
    external fun nativeVerifyLockedChatsPassword(passcode: String, nowSec: Long): Array<String>
    external fun nativeChangeLockedChatsPassword(
        currentPasscode: String,
        newPasscode: String,
        confirmPasscode: String,
        nowSec: Long
    ): Array<String>
    external fun nativeResetLockedChatsPassword()
}
