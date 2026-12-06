package com.telefam.company.app.security

import android.content.Context
import android.telephony.TelephonyManager
import com.telefam.company.app.nativecore.TelefamNativeEngine
import java.util.Locale
import java.util.TimeZone

class CountryDeviceDetector(private val context: Context) {

    fun detectCountryIso2(): String {
        val tm = runCatching {
            context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        }.getOrNull()

        val simIso = runCatching { tm?.simCountryIso.orEmpty() }.getOrDefault("")
        val netIso = runCatching { tm?.networkCountryIso.orEmpty() }.getOrDefault("")
        val localeIso = runCatching { Locale.getDefault().country.orEmpty() }.getOrDefault("")
        val tzId = runCatching { TimeZone.getDefault().id.orEmpty() }.getOrDefault("")

        return TelefamNativeEngine.nativeDetectCountryFromSignals(
            simIso = simIso,
            netIso = netIso,
            localeIso = localeIso,
            tzId = tzId
        )
    }
}
