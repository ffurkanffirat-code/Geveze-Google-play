package com.example.obd

import kotlin.math.roundToInt

enum class ObdConnectionState {
    DISCONNECTED,
    CONNECTING,
    INITIALIZING,
    CONNECTED,
    ERROR,
}

data class ObdDeviceItem(
    val name: String,
    val address: String,
    val isLikelyObd: Boolean,
)

data class ObdTelemetry(
    val connectionState: ObdConnectionState = ObdConnectionState.DISCONNECTED,
    val connectedDeviceName: String? = null,
    val connectedAddress: String? = null,
    val protocolName: String? = null,
    val vin: String? = null,
    val statusMessage: String = "OBD-II Bluetooth adaptörü bağlı değil",
    val errorMessage: String? = null,

    // Primary gear / drivetrain data
    val speedKmh: Int? = null,
    val rpm: Int? = null,
    val gearLabel: String? = null, // "P", "N", "1", "2", "3", "4", "5", "6", "7", "8", "D"
    val gearIsDirectFromObd: Boolean = false,
    val gearSourceNote: String = "Bağlı değil",

    // Engine & thermal telemetry
    val coolantTempC: Int? = null,
    val oilTempC: Int? = null,
    val intakeTempC: Int? = null,
    val ambientTempC: Int? = null,
    val throttlePercent: Float? = null,
    val engineLoadPercent: Float? = null,
    val timingAdvanceDeg: Float? = null,

    // Fuel, air & pressure
    val fuelLevelPercent: Float? = null,
    val mafGramsPerSec: Float? = null,
    val mapKpa: Int? = null,
    val barometricKpa: Int? = null,
    val shortTermFuelTrimPct: Float? = null,
    val longTermFuelTrimPct: Float? = null,
    val fuelRateLPer100Km: Float? = null,
    val fuelRateLPerHour: Float? = null,

    // Electrical & diagnostics
    val batteryVoltageV: Float? = null,
    val milOn: Boolean = false,
    val dtcCount: Int = 0,
    val dtcCodes: List<String> = emptyList(),
    val isScanningDtc: Boolean = false,
    val lastUpdateMillis: Long = 0L,
) {
    val isConnected: Boolean
        get() = connectionState == ObdConnectionState.CONNECTED

    val isBusyConnecting: Boolean
        get() = connectionState == ObdConnectionState.CONNECTING ||
            connectionState == ObdConnectionState.INITIALIZING
}

/**
 * Pure, testable parser for standard ELM327 AT & OBD-II Mode 01/03/09 responses.
 */
object ObdProtocolParser {

    fun cleanResponse(raw: String): String {
        return raw
            .replace("\r", " ")
            .replace("\n", " ")
            .replace(">", " ")
            .replace("SEARCHING...", " ", ignoreCase = true)
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun isInvalid(cleaned: String): Boolean {
        if (cleaned.isBlank()) return true
        val upper = cleaned.uppercase()
        return upper.contains("NO DATA") ||
            upper.contains("UNABLE TO CONNECT") ||
            upper.contains("STOPPED") ||
            upper.contains("ERROR") ||
            upper.contains("?") ||
            upper.contains("CAN ERROR") ||
            upper.contains("BUS INIT") && upper.contains("ERROR")
    }

    private fun extractHexBytesAfterPrefix(raw: String, prefixHex: String): List<Int>? {
        val cleaned = cleanResponse(raw)
        if (isInvalid(cleaned)) return null
        val compact = cleaned.replace(" ", "").uppercase()
        val idx = compact.indexOf(prefixHex.uppercase())
        if (idx < 0) return null
        val payload = compact.substring(idx + prefixHex.length)
        if (payload.length < 2) return null
        val bytes = mutableListOf<Int>()
        var i = 0
        while (i + 1 < payload.length) {
            val b = payload.substring(i, i + 2).toIntOrNull(16) ?: break
            bytes.add(b)
            i += 2
        }
        return bytes.takeIf { it.isNotEmpty() }
    }

    // 010C -> Engine RPM: ((A*256)+B)/4
    fun parseRpm(raw: String): Int? {
        val b = extractHexBytesAfterPrefix(raw, "410C") ?: return null
        if (b.size < 2) return null
        return ((b[0] * 256) + b[1]) / 4
    }

    // 010D -> Vehicle Speed km/h: A
    fun parseSpeedKmh(raw: String): Int? {
        val b = extractHexBytesAfterPrefix(raw, "410D") ?: return null
        return b[0]
    }

    // 0105 -> Coolant Temp °C: A - 40
    fun parseTempMinus40(raw: String, responsePrefix: String): Int? {
        val b = extractHexBytesAfterPrefix(raw, responsePrefix) ?: return null
        return b[0] - 40
    }

    // 0104 / 0111 / 012F -> Percentage: A * 100 / 255
    fun parsePercent(raw: String, responsePrefix: String): Float? {
        val b = extractHexBytesAfterPrefix(raw, responsePrefix) ?: return null
        return (b[0] * 100f / 255f).coerceIn(0f, 100f)
    }

    // 010B / 0133 -> kPa: A
    fun parseSingleByte(raw: String, responsePrefix: String): Int? {
        val b = extractHexBytesAfterPrefix(raw, responsePrefix) ?: return null
        return b[0]
    }

    // 0110 -> MAF air flow g/s: ((A*256)+B)/100
    fun parseMaf(raw: String): Float? {
        val b = extractHexBytesAfterPrefix(raw, "4110") ?: return null
        if (b.size < 2) return null
        return ((b[0] * 256) + b[1]) / 100f
    }

    // 010E -> Timing advance deg: A/2 - 64
    fun parseTimingAdvance(raw: String): Float? {
        val b = extractHexBytesAfterPrefix(raw, "410E") ?: return null
        return (b[0] / 2f) - 64f
    }

    // 0106 / 0107 -> Short/Long term fuel trim %: (A / 1.28) - 100
    fun parseFuelTrim(raw: String, responsePrefix: String): Float? {
        val b = extractHexBytesAfterPrefix(raw, responsePrefix) ?: return null
        return (b[0] / 1.28f) - 100f
    }

    // 01A4 -> Transmission Actual Gear (ISO 15031-5): byte[0] bit flags or bytes[2..3] ratio/gear
    fun parseDirectGear01A4(raw: String): String? {
        val b = extractHexBytesAfterPrefix(raw, "41A4") ?: return null
        if (b.size < 4) return null
        val gearRatioRaw = (b[2] * 256) + b[3]
        if (gearRatioRaw == 0) return null
        // Some OEMs encode discrete ratio as gear index; guard safely
        val scaled = gearRatioRaw / 1000f
        return when {
            scaled < 0.1f -> null
            scaled > 3.1f -> "1"
            scaled > 1.95f -> "2"
            scaled > 1.32f -> "3"
            scaled > 0.98f -> "4"
            scaled > 0.78f -> "5"
            scaled > 0.62f -> "6"
            scaled > 0.48f -> "7"
            scaled > 0.35f -> "8"
            else -> null
        }
    }

    // 0101 -> Monitor status (MIL lamp & DTC count)
    fun parseMilAndDtcCount(raw: String): Pair<Boolean, Int>? {
        val b = extractHexBytesAfterPrefix(raw, "4101") ?: return null
        val statusA = b[0]
        val milOn = (statusA and 0x80) != 0
        val count = statusA and 0x7F
        return milOn to count
    }

    // ATRV -> Battery voltage e.g. "13.8V"
    fun parseVoltage(raw: String): Float? {
        val cleaned = cleanResponse(raw)
        val match = Regex("""(\d{1,2}\.\d{1,2})\s*[Vv]?""").find(cleaned) ?: return null
        return match.groupValues[1].toFloatOrNull()
    }

    // Mode 03 -> Diagnostic Trouble Codes (DTC)
    fun parseDtcCodes(raw: String): List<String> {
        val cleaned = cleanResponse(raw)
        if (isInvalid(cleaned)) return emptyList()
        val compact = cleaned.replace(" ", "").uppercase()
        val idx = compact.indexOf("43")
        if (idx < 0) return emptyList()
        val payload = compact.substring(idx + 2)
        val codes = mutableListOf<String>()
        var i = 0
        while (i + 3 < payload.length) {
            val word = payload.substring(i, i + 4)
            i += 4
            if (word == "0000") continue
            val firstNibble = word[0].digitToIntOrNull(16) ?: continue
            val prefix = when ((firstNibble shr 2) and 0x03) {
                0 -> "P"
                1 -> "C"
                2 -> "B"
                else -> "U"
            }
            val secondChar = (firstNibble and 0x03).toString()
            codes.add("$prefix$secondChar${word.substring(1)}")
        }
        return codes.distinct()
    }

    // Mode 0902 -> VIN ASCII extraction (best effort for single/multi-frame CAN)
    fun parseVin(raw: String): String? {
        val cleaned = cleanResponse(raw)
        if (isInvalid(cleaned)) return null
        val hexOnly = cleaned.replace(Regex("""\b\d:\s*"""), " ")
            .replace(" ", "")
            .uppercase()
        val start = hexOnly.indexOf("4902")
        if (start < 0) return null
        val payload = hexOnly.substring(start + 6.coerceAtMost(hexOnly.length - start))
        val sb = StringBuilder()
        var i = 0
        while (i + 1 < payload.length) {
            val b = payload.substring(i, i + 2).toIntOrNull(16)
            i += 2
            if (b != null && b in 0x30..0x5A) {
                sb.append(b.toChar())
            }
        }
        val candidate = sb.toString().filter { it.isLetterOrDigit() }
        return if (candidate.length >= 11) candidate.take(17) else null
    }

    /**
     * Derives the active gear from real OBD-II RPM and Speed when the vehicle
     * does not expose a direct gear PID (standard on most passenger vehicles).
     */
    fun estimateGearFromRpmSpeed(rpm: Int?, speedKmh: Int?): Pair<String?, String> {
        if (rpm == null && speedKmh == null) return null to "Veri bekleniyor"
        val s = speedKmh ?: 0
        val r = rpm ?: 0
        if (s < 2) {
            return if (r < 450) {
                "P" to "Hız 0 km/s • Kontak/Park"
            } else {
                "P / N" to "Rölanti (${r} d/d)"
            }
        }
        if (r < 500) {
            return "D" to "Hız/RPM düşük"
        }
        val ratio = r.toFloat() / s.toFloat()
        val gear = when {
            ratio >= 88f -> "1"
            ratio >= 56f -> "2"
            ratio >= 39f -> "3"
            ratio >= 29f -> "4"
            ratio >= 22.5f -> "5"
            else -> "6"
        }
        return gear to "Hız/RPM oranından (${ratio.roundToInt()} d/d·km)"
    }

    /**
     * Standard gasoline stoichiometric fuel rate estimation from real MAF (g/s).
     */
    fun estimateFuelConsumption(mafGramsPerSec: Float?, speedKmh: Int?): Pair<Float?, Float?> {
        if (mafGramsPerSec == null || mafGramsPerSec <= 0.1f) return null to null
        // Gasoline AFR ≈ 14.7:1, density ≈ 745 g/L -> L/h = MAF * 3600 / (14.7 * 745)
        val litersPerHour = (mafGramsPerSec * 3600f) / (14.7f * 745f)
        val litersPer100Km = if (speedKmh != null && speedKmh >= 5) {
            (litersPerHour / speedKmh.toFloat()) * 100f
        } else {
            null
        }
        return litersPer100Km?.coerceIn(0f, 50f) to litersPerHour.coerceIn(0f, 60f)
    }
}
