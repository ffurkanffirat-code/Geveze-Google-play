package com.example.data

import android.location.Location
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

private const val TAG = "NavigationRepo"
private const val ARRIVAL_THRESHOLD_METERS = 45.0
private const val STEP_ADVANCE_THRESHOLD_METERS = 35.0
private const val DEFAULT_LAT = 39.92077
private const val DEFAULT_LON = 32.85411

class NavigationRepository(
    private val nominatim: NominatimService = NavigationNetworkClient.nominatim,
    private val osrm: OsrmService = NavigationNetworkClient.osrm,
) {
    private val _state = MutableStateFlow(NavigationState())
    val state: StateFlow<NavigationState> = _state.asStateFlow()

    fun set3dEnabled(enabled: Boolean) {
        _state.update { it.copy(is3dEnabled = enabled) }
    }

    fun toggleVoiceGuidance() {
        _state.update { it.copy(voiceGuidanceEnabled = !it.voiceGuidanceEnabled) }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun reportMissingOrigin() {
        _state.update {
            it.copy(
                isRouting = false,
                errorMessage = "Rota için GPS konumu bekleniyor. Konum iznini ve GPS’i açın.",
            )
        }
    }

    fun clearSearchResults() {
        _state.update { it.copy(searchResults = emptyList(), isSearching = false, errorMessage = null) }
    }

    fun stopNavigation() {
        _state.update {
            it.copy(
                activeRoute = null,
                currentStepIndex = 0,
                distanceToNextTurnMeters = 0.0,
                remainingDistanceMeters = 0.0,
                remainingDurationSeconds = 0.0,
                etaMillis = 0L,
                arrived = false,
                errorMessage = null,
            )
        }
    }

    suspend fun searchDestinations(
        query: String,
        originLat: Double?,
        originLon: Double?,
        nearByBias: Boolean = false,
    ): List<NavDestinationSuggestion> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 2) {
            _state.update { it.copy(searchResults = emptyList(), isSearching = false, errorMessage = null) }
            return@withContext emptyList()
        }
        _state.update { it.copy(searchResults = emptyList(), isSearching = true, errorMessage = null) }
        try {
            val viewbox = if (originLat != null && originLon != null) {
                val delta = if (nearByBias) 0.25 else 0.9
                "${originLon - delta},${originLat + delta},${originLon + delta},${originLat - delta}"
            } else {
                null
            }
            val raw = nominatim.searchPlaces(
                query = clean,
                viewbox = viewbox,
                bounded = if (nearByBias && viewbox != null) 1 else null,
            )
            // If bounded nearby search returned empty, broaden search across Turkey
            val results = if (raw.isEmpty() && nearByBias) {
                nominatim.searchPlaces(query = clean)
            } else {
                raw
            }

            val mapped = results.mapNotNull { dto ->
                val lat = dto.lat.toDoubleOrNull() ?: return@mapNotNull null
                val lon = dto.lon.toDoubleOrNull() ?: return@mapNotNull null
                val parts = dto.displayName.split(",").map { it.trim() }.filter { it.isNotBlank() }
                val title = dto.name?.takeIf { it.isNotBlank() } ?: parts.firstOrNull().orEmpty()
                val subtitle = parts.drop(1).take(3).joinToString(", ")
                val distKm = if (originLat != null && originLon != null) {
                    distanceMeters(originLat, originLon, lat, lon) / 1000.0
                } else {
                    null
                }
                NavDestinationSuggestion(
                    id = "place_${dto.placeId}_${lat}_$lon",
                    title = title,
                    subtitle = subtitle.ifBlank { dto.displayName },
                    point = NavPoint(lat, lon),
                    distanceKm = distKm,
                )
            }.let { list ->
                if (originLat != null && originLon != null) {
                    list.sortedBy { it.distanceKm ?: Double.MAX_VALUE }
                } else {
                    list
                }
            }

            _state.update {
                it.copy(
                    searchResults = mapped,
                    isSearching = false,
                    errorMessage = if (mapped.isEmpty()) "Sonuç bulunamadı. Farklı bir yer adı deneyin." else null,
                )
            }
            mapped
        } catch (e: Exception) {
            Log.e(TAG, "Destination search failed", e)
            _state.update {
                it.copy(
                    searchResults = emptyList(),
                    isSearching = false,
                    errorMessage = "Konum araması başarısız oldu. İnternet bağlantınızı kontrol edin.",
                )
            }
            emptyList()
        }
    }

    suspend fun startNavigationTo(
        destination: NavDestinationSuggestion,
        originLat: Double?,
        originLon: Double?,
    ): Boolean = withContext(Dispatchers.IO) {
        val startLat = originLat ?: DEFAULT_LAT
        val startLon = originLon ?: DEFAULT_LON
        val usingFallbackOrigin = originLat == null || originLon == null

        _state.update { it.copy(isRouting = true, errorMessage = null, arrived = false) }
        try {
            val coords = "$startLon,$startLat;${destination.point.longitude},${destination.point.latitude}"
            val response = osrm.getDrivingRoute(coords)
            val routeDto = response.routes.firstOrNull()
            if (response.code != "Ok" || routeDto == null) {
                _state.update {
                    it.copy(
                        isRouting = false,
                        errorMessage = "Bu hedef için araç rotası hesaplanamadı.",
                    )
                }
                return@withContext false
            }

            val poly = routeDto.geometry?.coordinates.orEmpty().mapNotNull { pair ->
                if (pair.size >= 2) NavPoint(pair[1], pair[0]) else null
            }

            val steps = routeDto.legs.flatMap { it.steps }.mapNotNull { step ->
                val loc = step.maneuver?.location ?: return@mapNotNull null
                if (loc.size < 2) return@mapNotNull null
                val mType = mapManeuverType(step.maneuver.type, step.maneuver.modifier)
                val instruction = formatTurkishInstruction(
                    type = step.maneuver.type,
                    modifier = step.maneuver.modifier,
                    exit = step.maneuver.exit,
                    roadName = step.name,
                )
                NavStep(
                    instructionTr = instruction,
                    roadName = step.name,
                    maneuver = mType,
                    distanceMeters = step.distance,
                    durationSeconds = step.duration,
                    location = NavPoint(loc[1], loc[0]),
                    roundaboutExit = step.maneuver.exit,
                )
            }

            val route = NavigationRoute(
                destinationTitle = destination.title,
                destinationSubtitle = destination.subtitle,
                destinationPoint = destination.point,
                polyline = poly,
                steps = steps,
                totalDistanceMeters = routeDto.distance,
                totalDurationSeconds = routeDto.duration,
                isEstimatedFromDefaultOrigin = usingFallbackOrigin,
            )

            val firstIdx = if (steps.size > 1) 1 else 0
            val firstDist = steps.firstOrNull()?.distanceMeters ?: route.totalDistanceMeters
            val eta = System.currentTimeMillis() + (route.totalDurationSeconds * 1000.0).toLong()

            _state.update {
                it.copy(
                    activeRoute = route,
                    currentStepIndex = firstIdx,
                    distanceToNextTurnMeters = firstDist,
                    remainingDistanceMeters = route.totalDistanceMeters,
                    remainingDurationSeconds = route.totalDurationSeconds,
                    etaMillis = eta,
                    isRouting = false,
                    is3dEnabled = true,
                    arrived = false,
                    errorMessage = if (usingFallbackOrigin) {
                        "GPS henüz hazır olmadığı için rota Ankara merkezinden hesaplandı."
                    } else {
                        null
                    },
                )
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "OSRM routing failed", e)
            _state.update {
                it.copy(
                    isRouting = false,
                    errorMessage = "Rota servisine ulaşılamadı. Lütfen tekrar deneyin.",
                )
            }
            false
        }
    }

    fun onGpsUpdate(telemetry: GpsTelemetry) {
        val current = _state.value
        val route = current.activeRoute ?: return
        val lat = telemetry.latitude ?: return
        val lon = telemetry.longitude ?: return
        if (!telemetry.hasFix) return

        val destDist = distanceMeters(lat, lon, route.destinationPoint.latitude, route.destinationPoint.longitude)
        if (destDist <= ARRIVAL_THRESHOLD_METERS) {
            _state.update {
                it.copy(
                    arrived = true,
                    distanceToNextTurnMeters = 0.0,
                    remainingDistanceMeters = 0.0,
                    remainingDurationSeconds = 0.0,
                    etaMillis = System.currentTimeMillis(),
                )
            }
            return
        }

        // Advance step if driver has passed near current maneuver point
        var stepIdx = current.currentStepIndex.coerceIn(0, (route.steps.size - 1).coerceAtLeast(0))
        if (route.steps.isNotEmpty() && stepIdx < route.steps.lastIndex) {
            val stepPoint = route.steps[stepIdx].location
            val dStep = distanceMeters(lat, lon, stepPoint.latitude, stepPoint.longitude)
            if (dStep < STEP_ADVANCE_THRESHOLD_METERS) {
                stepIdx++
            }
        }

        val distToTurn = if (route.steps.isNotEmpty()) {
            val target = route.steps[stepIdx].location
            distanceMeters(lat, lon, target.latitude, target.longitude)
        } else {
            destDist
        }

        // Compute remaining distance/duration from current step onward
        val tailDist = route.steps.drop(stepIdx + 1).sumOf { it.distanceMeters }
        val tailDur = route.steps.drop(stepIdx + 1).sumOf { it.durationSeconds }
        val remainingDist = (distToTurn + tailDist).coerceAtLeast(destDist)
        val avgSpeedMs = (route.totalDistanceMeters / route.totalDurationSeconds.coerceAtLeast(1.0)).coerceIn(8.0, 32.0)
        val remainingDur = if (tailDur > 0.0) (distToTurn / avgSpeedMs) + tailDur else remainingDist / avgSpeedMs

        _state.update {
            it.copy(
                currentStepIndex = stepIdx,
                distanceToNextTurnMeters = distToTurn,
                remainingDistanceMeters = remainingDist,
                remainingDurationSeconds = remainingDur,
                etaMillis = System.currentTimeMillis() + (remainingDur * 1000.0).toLong(),
            )
        }
    }

    private fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val out = FloatArray(1)
        Location.distanceBetween(lat1, lon1, lat2, lon2, out)
        return out[0].toDouble()
    }

    private fun mapManeuverType(type: String, modifier: String?): ManeuverType {
        return when (type.lowercase()) {
            "arrive" -> ManeuverType.ARRIVE
            "roundabout", "rotary", "roundabout turn" -> ManeuverType.ROUNDABOUT
            else -> when (modifier?.lowercase()) {
                "left", "sharp left" -> ManeuverType.TURN_LEFT
                "right", "sharp right" -> ManeuverType.TURN_RIGHT
                "slight left" -> ManeuverType.SLIGHT_LEFT
                "slight right" -> ManeuverType.SLIGHT_RIGHT
                "uturn" -> ManeuverType.UTURN
                else -> ManeuverType.STRAIGHT
            }
        }
    }

    private fun formatTurkishInstruction(
        type: String,
        modifier: String?,
        exit: Int?,
        roadName: String,
    ): String {
        val street = roadName.trim().takeIf { it.isNotBlank() }
        val action = when (type.lowercase()) {
            "depart" -> "Yola çıkın"
            "arrive" -> "Hedefe ulaştınız"
            "roundabout", "rotary", "roundabout turn" -> {
                if (exit != null && exit > 0) "Döner kavşaktan $exit. çıkıştan çıkın"
                else "Döner kavşaktan çıkın"
            }
            "fork" -> when (modifier?.lowercase()) {
                "left", "slight left" -> "Yol ayrımından sola ayrılın"
                "right", "slight right" -> "Yol ayrımından sağa ayrılın"
                else -> "Düz devam edin"
            }
            "merge" -> "Yola katılın"
            "on ramp", "off ramp" -> when (modifier?.lowercase()) {
                "left", "slight left" -> "Soldaki çıkışa girin"
                "right", "slight right" -> "Sağdaki çıkışa girin"
                else -> "Çıkışa yönelin"
            }
            else -> when (modifier?.lowercase()) {
                "sharp left" -> "Keskin sola dönün"
                "left" -> "Sola dönün"
                "slight left" -> "Hafif sola yönelin"
                "sharp right" -> "Keskin sağa dönün"
                "right" -> "Sağa dönün"
                "slight right" -> "Hafif sağa yönelin"
                "uturn" -> "U dönüşü yapın"
                else -> "Düz devam edin"
            }
        }
        return if (street != null && type.lowercase() != "arrive") {
            "$action • $street"
        } else {
            action
        }
    }
}
