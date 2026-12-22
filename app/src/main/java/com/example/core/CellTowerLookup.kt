package com.example.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class SignalQuality {
    EXCELLENT,
    GOOD,
    FAIR,
    WEAK
}

object CellTowerLookup {

    private val carrierMap: Map<String, String> = mapOf(
        // Bangladesh (MCC 470)
        "470-01" to "Grameenphone",
        "470-02" to "Robi",
        "470-03" to "Banglalink",
        "470-04" to "Teletalk",
        "470-05" to "Citycell (Legacy)",
        "470-06" to "Citycell",
        "470-07" to "Airtel (Robi)",
        "470-09" to "Banglalion",
        "470-10" to "Ollo",
        // Common regional carriers
        "404-10" to "Airtel IN",
        "404-45" to "Airtel IN",
        "404-11" to "Vi IN",
        "404-20" to "Vi IN",
        "405-857" to "Jio IN",
        "405-861" to "Jio IN",
        "405-872" to "Jio IN",
        "410-01" to "Jazz PK",
        "410-03" to "Ufone PK",
        "410-04" to "Zong PK",
        "410-06" to "Telenor PK",
        "413-01" to "Mobitel LK",
        "413-02" to "Dialog LK",
        "429-01" to "Nepal Telecom",
        "429-02" to "Ncell NP",
        "414-01" to "MPT MM",
        "414-05" to "Ooredoo MM",
        "414-06" to "Atom MM"
    )

    private val countryCodeMap: Map<String, String> = mapOf(
        "470" to "BD",
        "404" to "IN",
        "405" to "IN",
        "410" to "PK",
        "413" to "LK",
        "414" to "MM",
        "429" to "NP",
        "310" to "US",
        "311" to "US",
        "234" to "UK"
    )

    fun normalizeMnc(mnc: String): String {
        val trimmed = mnc.trim()
        if (trimmed.isEmpty() || trimmed == "—") return trimmed
        return if (trimmed.length == 1 && trimmed[0].isDigit()) "0$trimmed" else trimmed
    }

    /**
     * Resolves an operator/carrier name directly from MCC and MNC (returns null if unknown).
     */
    fun resolveCarrier(mcc: String, mnc: String): String? {
        val cleanMcc = mcc.trim()
        val cleanMnc = normalizeMnc(mnc)
        if (cleanMcc.isEmpty() || cleanMnc.isEmpty() || cleanMcc == "—" || cleanMnc == "—") {
            return null
        }
        return carrierMap["$cleanMcc-$cleanMnc"]
    }

    /**
     * Formats a user-facing operator display string using MCC/MNC lookup first,
     * falling back gracefully to the SIM operator name or country hint.
     */
    fun displayOperator(mcc: String, mnc: String, fallbackOperator: String): String {
        val resolved = resolveCarrier(mcc, mnc)
        val trimmedFallback = fallbackOperator.trim()
        val isNoSim = trimmedFallback.equals("No SIM", ignoreCase = true) ||
            trimmedFallback.equals("Unavailable", ignoreCase = true) ||
            trimmedFallback.isEmpty()

        return when {
            resolved != null && isNoSim -> "$resolved (No SIM)"
            resolved != null -> resolved
            !isNoSim -> trimmedFallback
            else -> {
                val cleanMcc = mcc.trim()
                val cleanMnc = normalizeMnc(mnc)
                val country = countryCodeMap[cleanMcc]
                if (cleanMcc.isNotEmpty() && cleanMcc != "—" && cleanMnc.isNotEmpty() && cleanMnc != "—") {
                    if (country != null) "MCC $cleanMcc-$cleanMnc ($country • No SIM)"
                    else "MCC $cleanMcc-$cleanMnc (No SIM)"
                } else {
                    "No SIM"
                }
            }
        }
    }

    /**
     * Radio-aware cellular signal strength classification based on dBm.
     */
    fun classifySignal(radioType: String, dbm: Int): SignalQuality {
        val radio = radioType.uppercase(Locale.ROOT)
        return when {
            radio.contains("GSM") || radio.contains("2G") -> when {
                dbm >= -75 -> SignalQuality.EXCELLENT
                dbm >= -85 -> SignalQuality.GOOD
                dbm >= -95 -> SignalQuality.FAIR
                else -> SignalQuality.WEAK
            }
            radio.contains("WCDMA") || radio.contains("UMTS") || radio.contains("3G") -> when {
                dbm >= -80 -> SignalQuality.EXCELLENT
                dbm >= -90 -> SignalQuality.GOOD
                dbm >= -100 -> SignalQuality.FAIR
                else -> SignalQuality.WEAK
            }
            else -> when { // LTE / 5G NR / default
                dbm >= -85 -> SignalQuality.EXCELLENT
                dbm >= -95 -> SignalQuality.GOOD
                dbm >= -108 -> SignalQuality.FAIR
                else -> SignalQuality.WEAK
            }
        }
    }

    /**
     * Formats epoch milliseconds into a human-readable date/time with year and timezone.
     */
    fun formatReadableTimestamp(
        timestamp: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm:ss (z)", Locale.ENGLISH)
        fmt.timeZone = timeZone
        return fmt.format(Date(timestamp))
    }

    /**
     * Returns an ISO-8601-style UTC string for telemetry exports and logs.
     */
    fun formatIsoUtc(timestamp: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ENGLISH)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date(timestamp))
    }
}
