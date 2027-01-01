package com.example.data

enum class ChannelType {
    RADIO,
    TV,
}

enum class MediaTab {
    DASHBOARD,
    OBD,
    RADIO,
    TV,
    YOUTUBE,
    YOUTUBE_MUSIC,
    AI_ASSISTANT,
}

enum class OrientationMode(val labelResId: Int) {
    AUTO(com.example.R.string.car_mode_auto),
    LANDSCAPE(com.example.R.string.car_mode_landscape),
    PORTRAIT(com.example.R.string.car_mode_portrait),
}

enum class ActiveMediaKind {
    NONE,
    RADIO,
    TV,
    YOUTUBE,
    YOUTUBE_MUSIC,
}

data class MediaChannel(
    val id: String,
    val name: String,
    val subtitle: String,
    val type: ChannelType,
    val category: String,
    val popularityScore: Int,
    val streamUrl: String,
    val fallbackWebUrl: String,
    val badgeText: String,
    val accentHex: Long,
    val prefersWebMode: Boolean = false,
    val logoUrl: String? = null,
)

data class GpsTelemetry(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val speedKmh: Float = 0f,
    val maxSpeedKmh: Float = 0f,
    val tripDistanceKm: Float = 0f,
    val headingDeg: Float = 0f,
    val hasHeading: Boolean = false,
    val accuracyMeters: Float? = null,
    val altitudeMeters: Double? = null,
    val hasFix: Boolean = false,
    val permissionGranted: Boolean = false,
    val gpsEnabled: Boolean = true,
    val locationLabel: String? = null,
    val lastUpdateMillis: Long = 0L,
)

data class BreakReminderState(
    val enabled: Boolean = true,
    val intervalMinutes: Int = 90,
    val continuousDriveSeconds: Long = 0L,
    val snoozeExtraSeconds: Long = 0L,
    val tripDistanceKm: Float = 0f,
    val isTimerManuallyRunning: Boolean = false,
    val isAutoDrivingDetected: Boolean = false,
    val isBreakDue: Boolean = false,
    val bannerDismissed: Boolean = false,
    val completedBreaks: Int = 0,
) {
    val targetSeconds: Long
        get() = (intervalMinutes * 60L + snoozeExtraSeconds).coerceAtLeast(60L)

    val progressFraction: Float
        get() = (continuousDriveSeconds.toFloat() / targetSeconds.toFloat()).coerceIn(0f, 1f)

    val remainingSeconds: Long
        get() = (targetSeconds - continuousDriveSeconds).coerceAtLeast(0L)

    val isCounting: Boolean
        get() = isTimerManuallyRunning || isAutoDrivingDetected
}

data class AiChatMessage(
    val id: String,
    val text: String,
    val isFromUser: Boolean,
    val timestampMillis: Long = System.currentTimeMillis(),
    val isError: Boolean = false,
)

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val partialText: String) : AiUiState
    data class Error(val message: String) : AiUiState
}

data class NavPoint(
    val latitude: Double,
    val longitude: Double,
)

data class NavDestinationSuggestion(
    val id: String,
    val title: String,
    val subtitle: String,
    val point: NavPoint,
    val distanceKm: Double? = null,
)

enum class ManeuverType {
    STRAIGHT,
    TURN_LEFT,
    TURN_RIGHT,
    SLIGHT_LEFT,
    SLIGHT_RIGHT,
    ROUNDABOUT,
    UTURN,
    ARRIVE,
}

data class NavStep(
    val instructionTr: String,
    val roadName: String,
    val maneuver: ManeuverType,
    val distanceMeters: Double,
    val durationSeconds: Double,
    val location: NavPoint,
    val roundaboutExit: Int? = null,
)

data class NavigationRoute(
    val destinationTitle: String,
    val destinationSubtitle: String,
    val destinationPoint: NavPoint,
    val polyline: List<NavPoint>,
    val steps: List<NavStep>,
    val totalDistanceMeters: Double,
    val totalDurationSeconds: Double,
    val isEstimatedFromDefaultOrigin: Boolean = false,
)

data class NavigationState(
    val is3dEnabled: Boolean = true,
    val voiceGuidanceEnabled: Boolean = true,
    val isSearching: Boolean = false,
    val isRouting: Boolean = false,
    val searchResults: List<NavDestinationSuggestion> = emptyList(),
    val activeRoute: NavigationRoute? = null,
    val currentStepIndex: Int = 0,
    val distanceToNextTurnMeters: Double = 0.0,
    val remainingDistanceMeters: Double = 0.0,
    val remainingDurationSeconds: Double = 0.0,
    val etaMillis: Long = 0L,
    val arrived: Boolean = false,
    val errorMessage: String? = null,
) {
    val isNavigating: Boolean
        get() = activeRoute != null

    val nextStep: NavStep?
        get() = activeRoute?.steps?.getOrNull(
            currentStepIndex.coerceIn(0, (activeRoute.steps.size - 1).coerceAtLeast(0)),
        )
}

data class ActivePlayback(
    val kind: ActiveMediaKind = ActiveMediaKind.NONE,
    val channelId: String? = null,
    val title: String = "",
    val subtitle: String = "",
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val errorMessage: String? = null,
)

enum class CockpitThemeMode(
    val titleTr: String,
    val subtitleTr: String,
    val accentHex: Long,
    val secondaryHex: Long,
) {
    FIREPLACE(
        titleTr = "Canlı Şömine",
        subtitleTr = "Titreşen alevler & sıcak korlar",
        accentHex = 0xFFFFC178,
        secondaryHex = 0xFFFF7A1A,
    ),
    WEATHER_LIVE(
        titleTr = "Canlı Hava",
        subtitleTr = "Anlık hava durumuna göre gökyüzü",
        accentHex = 0xFF38BDF8,
        secondaryHex = 0xFF0EA5E9,
    ),
    RAIN_NIGHT(
        titleTr = "Yağmurlu Gece",
        subtitleTr = "Gece ışıkları & süzülen yağmur",
        accentHex = 0xFF60A5FA,
        secondaryHex = 0xFFFFB454,
    ),
    AURORA(
        titleTr = "Kuzey Işıkları",
        subtitleTr = "Canlı yeşil-cyan atmosfer",
        accentHex = 0xFF22E5A8,
        secondaryHex = 0xFF00D4FF,
    ),
    STARLIGHT(
        titleTr = "Yıldızlı Gece",
        subtitleTr = "Parlayan yıldızlar & derin uzay",
        accentHex = 0xFFA78BFA,
        secondaryHex = 0xFF38BDF8,
    ),
    CARBON(
        titleTr = "Spor Karbon",
        subtitleTr = "Minimal karanlık yarış kokpiti",
        accentHex = 0xFFFF4D5A,
        secondaryHex = 0xFF94A3B8,
    ),
}

data class WeatherSnapshot(
    val temperatureC: Double? = null,
    val weatherCode: Int = -1,
    val isDay: Boolean = false,
    val windKmh: Double? = null,
    val humidityPercent: Int? = null,
    val conditionLabel: String = "Yükleniyor…",
    val isFromGps: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val updatedAtMillis: Long = 0L,
)

enum class CockpitLayoutStyle(
    val titleTr: String,
    val subtitleTr: String,
    val accentHex: Long,
    val secondaryHex: Long,
    val dockBgHex: Long,
    val cardBgHex: Long,
    val badgeText: String,
    val defaultMapLayer: String, // "SATELLITE", "STREET", "CARTO"
    val useLightMap: Boolean,
    val isMiniStyle: Boolean,
) {
    MINI_SATELLITE(
        titleTr = "Uydu Turkuaz",
        subtitleTr = "Tam ekran uydu harita + turkuaz bar",
        accentHex = 0xFF39A9A9,
        secondaryHex = 0xFF22E58B,
        dockBgHex = 0xC83A8F93,
        cardBgHex = 0xFF0A161A,
        badgeText = "READY",
        defaultMapLayer = "SATELLITE",
        useLightMap = false,
        isMiniStyle = true,
    ),
    MINI_OBSIDIAN(
        titleTr = "Gece Obsidian",
        subtitleTr = "Karanlık harita + elektrik mavi",
        accentHex = 0xFF38BDF8,
        secondaryHex = 0xFF6366F1,
        dockBgHex = 0xCC162338,
        cardBgHex = 0xFF0A101C,
        badgeText = "READY",
        defaultMapLayer = "STREET",
        useLightMap = false,
        isMiniStyle = true,
    ),
    MINI_SPORT_RED(
        titleTr = "Sport Kırmızı",
        subtitleTr = "Uydu harita + JCW kırmızı yarış",
        accentHex = 0xFFFF3B4E,
        secondaryHex = 0xFFFF8A34,
        dockBgHex = 0xCC4A161E,
        cardBgHex = 0xFF1A0A0D,
        badgeText = "SPORT",
        defaultMapLayer = "SATELLITE",
        useLightMap = false,
        isMiniStyle = true,
    ),
    MINI_ELECTRIC_LIME(
        titleTr = "Elektrik Lime",
        subtitleTr = "Karanlık harita + neon lime ECO",
        accentHex = 0xFFC8F53B,
        secondaryHex = 0xFF22E58B,
        dockBgHex = 0xCC223310,
        cardBgHex = 0xFF0D140A,
        badgeText = "ECO",
        defaultMapLayer = "STREET",
        useLightMap = false,
        isMiniStyle = true,
    ),
    MINI_DAYLIGHT(
        titleTr = "Gün Işığı",
        subtitleTr = "Aydınlık gündüz harita + sade mavi",
        accentHex = 0xFF0284C7,
        secondaryHex = 0xFF0D9488,
        dockBgHex = 0xD9E2EEF5,
        cardBgHex = 0xFFE6EEF4,
        badgeText = "DRIVE",
        defaultMapLayer = "STREET",
        useLightMap = true,
        isMiniStyle = true,
    ),
    PANORAMIC_FIRE(
        titleTr = "Panoramik",
        subtitleTr = "Geniş harita + dairesel hız",
        accentHex = 0xFFFFC178,
        secondaryHex = 0xFFFF7A1A,
        dockBgHex = 0xCC161210,
        cardBgHex = 0xFF121010,
        badgeText = "READY",
        defaultMapLayer = "STREET",
        useLightMap = false,
        isMiniStyle = false,
    ),
    EV_PRO(
        titleTr = "Elektro EV",
        subtitleTr = "Dijital hız + mor-mavi panel",
        accentHex = 0xFF6366F1,
        secondaryHex = 0xFF38BDF8,
        dockBgHex = 0xCC121730,
        cardBgHex = 0xFF0E1228,
        badgeText = "READY",
        defaultMapLayer = "STREET",
        useLightMap = false,
        isMiniStyle = false,
    ),
    LIME_SPORT(
        titleTr = "Neon Lime",
        subtitleTr = "Karbon grid + sarı-yeşil",
        accentHex = 0xFFC8F53B,
        secondaryHex = 0xFF9EE81A,
        dockBgHex = 0xCC1B2214,
        cardBgHex = 0xFF121512,
        badgeText = "SPORT",
        defaultMapLayer = "STREET",
        useLightMap = false,
        isMiniStyle = false,
    ),
    ANDROID_AUTO_SPLIT(
        titleTr = "Auto Split",
        subtitleTr = "Sade 3'lü araç kart düzeni",
        accentHex = 0xFF60A5FA,
        secondaryHex = 0xFFFFCBA4,
        dockBgHex = 0xCC141E2B,
        cardBgHex = 0xFF131A24,
        badgeText = "AUTO",
        defaultMapLayer = "STREET",
        useLightMap = false,
        isMiniStyle = false,
    ),
}
