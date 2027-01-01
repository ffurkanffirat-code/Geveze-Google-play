package com.example.data

import kotlin.math.roundToInt

/**
 * Unified map projection & imagery mode shared by the phone Apple-Maps-style map
 * and the Android Auto 3D car screen.
 */
enum class MapDisplayMode(val labelTr: String) {
    TWO_D("2B"),
    THREE_D("3B"),
    SATELLITE("Uydu"),
}

/**
 * Apple Maps color palette selector independent from the cockpit HUD chrome.
 */
enum class MapPaletteMode(val labelTr: String) {
    AUTO("Oto"),
    APPLE_LIGHT("Açık"),
    APPLE_DARK("Koyu"),
}

/**
 * Configurable shortcut icons displayed inside the Home dock bar.
 */
enum class HomeShortcut(val labelTr: String) {
    MAP("Harita"),
    RADIO("Radyo"),
    TV("Canlı TV"),
    YOUTUBE("YouTube"),
    YOUTUBE_MUSIC("YT Music"),
    OBD("Vites/OBD"),
    AI_ASSISTANT("Asistan"),
    CAR_MIRROR("Yansıt"),
}

/**
 * Full personal customization state for the Home cockpit screen.
 */
data class HomeCustomization(
    val showSpeedometer: Boolean = true,
    val showPowerBars: Boolean = true,
    val showGearBadge: Boolean = true,
    val showSearchPill: Boolean = true,
    val showMapTools: Boolean = true,
    val showWeatherPills: Boolean = true,
    val showBottomDockBar: Boolean = true,
    val showStatusLine: Boolean = true,
    val customTitle: String = "",
    val accentOverrideHex: Long? = null,
    val dockOrder: List<HomeShortcut> = HomeShortcut.entries,
    val hiddenShortcuts: Set<HomeShortcut> = emptySet(),
) {
    val visibleShortcuts: List<HomeShortcut>
        get() = dockOrder.filter { it !in hiddenShortcuts }.ifEmpty { listOf(HomeShortcut.MAP) }

    companion object {
        val ACCENT_PRESETS: List<Pair<String, Long?>> = listOf(
            "Tema" to null,
            "Apple Mavi" to 0xFF007AFF,
            "Turkuaz" to 0xFF22D3EE,
            "Zümrüt" to 0xFF22C55E,
            "Turuncu" to 0xFFFF9500,
            "Kırmızı" to 0xFFFF3B30,
            "Mor" to 0xFFAF52DE,
        )

        fun encodeOrder(order: List<HomeShortcut>): String =
            order.joinToString(",") { it.name }

        fun decodeOrder(raw: String?): List<HomeShortcut> {
            if (raw.isNullOrBlank()) return HomeShortcut.entries
            val parsed = raw.split(",")
                .mapNotNull { name -> runCatching { HomeShortcut.valueOf(name.trim()) }.getOrNull() }
                .distinct()
            val missing = HomeShortcut.entries.filter { it !in parsed }
            return parsed + missing
        }

        fun encodeHidden(hidden: Set<HomeShortcut>): String =
            hidden.joinToString(",") { it.name }

        fun decodeHidden(raw: String?): Set<HomeShortcut> {
            if (raw.isNullOrBlank()) return emptySet()
            return raw.split(",")
                .mapNotNull { name -> runCatching { HomeShortcut.valueOf(name.trim()) }.getOrNull() }
                .toSet()
        }
    }
}

/**
 * Shared smooth speed-to-color transition used on phone and Android Auto gauges:
 * 0–45 km/h: base accent -> 45–90: warm amber -> 90–135: vivid crimson -> 135–200+: deep dark red.
 */
object SpeedColorRamp {
    private const val AMBER_ARGB: Int = 0xFFF59E0B.toInt()
    private const val CRIMSON_ARGB: Int = 0xFFEF233C.toInt()
    private const val DARK_RED_ARGB: Int = 0xFF7A0410.toInt()

    fun colorIntForSpeed(speedKmh: Float, baseAccentArgb: Int): Int {
        val s = speedKmh.coerceAtLeast(0f)
        return when {
            s <= 45f -> lerpArgb(baseAccentArgb, baseAccentArgb, 0f)
            s <= 90f -> lerpArgb(baseAccentArgb, AMBER_ARGB, (s - 45f) / 45f)
            s <= 135f -> lerpArgb(AMBER_ARGB, CRIMSON_ARGB, (s - 90f) / 45f)
            else -> lerpArgb(CRIMSON_ARGB, DARK_RED_ARGB, ((s - 135f) / 65f).coerceIn(0f, 1f))
        }
    }

    fun redIntensity(speedKmh: Float): Float =
        ((speedKmh - 70f) / 110f).coerceIn(0f, 1f)

    fun lerpArgb(start: Int, end: Int, fraction: Float): Int {
        val t = fraction.coerceIn(0f, 1f)
        val a = ((start ushr 24) and 0xFF) + (((end ushr 24) and 0xFF) - ((start ushr 24) and 0xFF)) * t
        val r = ((start ushr 16) and 0xFF) + (((end ushr 16) and 0xFF) - ((start ushr 16) and 0xFF)) * t
        val g = ((start ushr 8) and 0xFF) + (((end ushr 8) and 0xFF) - ((start ushr 8) and 0xFF)) * t
        val b = (start and 0xFF) + ((end and 0xFF) - (start and 0xFF)) * t
        return (a.roundToInt() shl 24) or
            (r.roundToInt() shl 16) or
            (g.roundToInt() shl 8) or
            b.roundToInt()
    }
}
