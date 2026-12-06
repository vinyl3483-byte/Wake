package com.telefam.company.app.security

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.Build
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.telephony.TelephonyManager
import android.util.Base64
import androidx.core.content.ContextCompat
import java.io.File
import java.net.NetworkInterface
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class DeviceHardwareCollector(private val context: Context) {

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val MASTER_WRAP_KEY_ALIAS = "telefam_vault_wrap_aes_v1"
        private const val ATTESTATION_KEY_ALIAS = "telefam_hw_attest_ec_v1"
        private const val WRAPPED_KEY_FILE = "telefam_mk.bin"
    }

    fun getOrCreateVaultMasterKey(): ByteArray {
        val keyFile = File(context.filesDir, WRAPPED_KEY_FILE)
        val wrapKey = getOrCreateAesWrapKey()

        if (keyFile.exists() && keyFile.length() > 16) {
            runCatching {
                val blob = keyFile.readBytes()
                val iv = blob.copyOfRange(0, 12)
                val ct = blob.copyOfRange(12, blob.size)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, wrapKey, GCMParameterSpec(128, iv))
                val plain = cipher.doFinal(ct)
                if (plain.size == 32) return plain
            }
        }

        val freshKey = ByteArray(32)
        SecureRandom().nextBytes(freshKey)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, wrapKey)
        val iv = cipher.iv
        val ct = cipher.doFinal(freshKey)
        val out = ByteArray(iv.size + ct.size)
        System.arraycopy(iv, 0, out, 0, iv.size)
        System.arraycopy(ct, 0, out, iv.size, ct.size)

        val tmp = File(context.filesDir, "$WRAPPED_KEY_FILE.tmp")
        tmp.writeBytes(out)
        tmp.renameTo(keyFile)

        return freshKey
    }

    fun getVaultFilePath(): String = File(context.filesDir, "telefam_vault.bin").absolutePath

    fun collectHardwareFields(): Array<String> {
        val deviceName = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
                Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)
            } else {
                null
            }
        }.getOrNull().orEmpty().ifBlank { "${Build.MANUFACTURER} ${Build.MODEL}".trim() }

        @SuppressLint("HardwareIds")
        val androidId = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty()

        val telephonyId = readLegacyImeiIfPermitted()
        val attestationId = getOrCreateKeystoreAttestationTag()

        val dm = context.resources.displayMetrics
        val screenMetrics = "${dm.widthPixels}x${dm.heightPixels}@${dm.densityDpi}"
        val ipInterfaces = collectActiveNetworkIpSummary()

        return arrayOf(
            deviceName,
            Build.MANUFACTURER.orEmpty(),
            Build.MODEL.orEmpty(),
            Build.BOARD.orEmpty(),
            Build.BRAND.orEmpty(),
            Build.HARDWARE.orEmpty(),
            Build.SUPPORTED_ABIS.joinToString(","),
            Build.VERSION.SDK_INT.toString(),
            androidId,
            telephonyId,
            attestationId,
            screenMetrics,
            ipInterfaces
        )
    }

    @SuppressLint("HardwareIds", "MissingPermission")
    private fun readLegacyImeiIfPermitted(): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return ""
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return ""

        return runCatching {
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                tm?.imei.orEmpty()
            } else {
                @Suppress("DEPRECATION")
                tm?.deviceId.orEmpty()
            }
        }.getOrDefault("")
    }

    private fun collectActiveNetworkIpSummary(): String {
        val parts = mutableListOf<String>()
        runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val activeNet = cm?.activeNetwork
            val linkProps = cm?.getLinkProperties(activeNet)
            linkProps?.linkAddresses?.forEach { addr ->
                val host = addr.address?.hostAddress
                if (!host.isNullOrBlank()) {
                    parts.add(host.substringBefore('%'))
                }
            }
        }
        if (parts.isEmpty()) {
            runCatching {
                val interfaces = NetworkInterface.getNetworkInterfaces()
                while (interfaces != null && interfaces.hasMoreElements()) {
                    val nif = interfaces.nextElement()
                    if (!nif.isUp || nif.isLoopback) continue
                    val addrs = nif.inetAddresses
                    while (addrs.hasMoreElements()) {
                        val addr = addrs.nextElement()
                        if (!addr.isLoopbackAddress) {
                            addr.hostAddress?.let { parts.add(it.substringBefore('%')) }
                        }
                    }
                }
            }
        }
        return parts.sorted().joinToString("|").ifBlank { "no-net" }
    }

    private fun getOrCreateAesWrapKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getKey(MASTER_WRAP_KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        kg.init(
            KeyGenParameterSpec.Builder(
                MASTER_WRAP_KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return kg.generateKey()
    }

    private fun getOrCreateKeystoreAttestationTag(): String {
        return runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (!ks.containsAlias(ATTESTATION_KEY_ALIAS)) {
                val kpg = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, ANDROID_KEYSTORE)
                kpg.initialize(
                    KeyGenParameterSpec.Builder(
                        ATTESTATION_KEY_ALIAS,
                        KeyProperties.PURPOSE_SIGN
                    )
                        .setDigests(KeyProperties.DIGEST_SHA256)
                        .build()
                )
                kpg.generateKeyPair()
            }
            val cert = ks.getCertificate(ATTESTATION_KEY_ALIAS)
            Base64.encodeToString(cert.publicKey.encoded, Base64.NO_WRAP)
        }.getOrDefault("")
    }
}
