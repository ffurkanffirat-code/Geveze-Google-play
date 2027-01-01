package com.example.auto

import android.content.Intent
import android.net.Uri
import androidx.car.app.model.DateTimeWithZone
import androidx.car.app.model.Distance
import androidx.car.app.navigation.model.Destination
import androidx.car.app.navigation.model.Maneuver
import androidx.car.app.navigation.model.Step
import androidx.car.app.navigation.model.TravelEstimate
import androidx.car.app.navigation.model.Trip
import com.example.data.ManeuverType
import com.example.data.NavDestinationSuggestion
import com.example.data.NavPoint
import com.example.data.NavStep
import com.example.data.NavigationState
import java.util.TimeZone
import java.util.UUID
import kotlin.math.max

data class GeoNavQuery(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val label: String? = null,
    val searchQuery: String? = null,
)

object GevezeAutoSupport {

    fun mapManeuver(step: NavStep?): Maneuver {
        val type = step?.maneuver
        val builder = when (type) {
            ManeuverType.TURN_LEFT -> Maneuver.Builder(Maneuver.TYPE_TURN_NORMAL_LEFT)
            ManeuverType.TURN_RIGHT -> Maneuver.Builder(Maneuver.TYPE_TURN_NORMAL_RIGHT)
            ManeuverType.SLIGHT_LEFT -> Maneuver.Builder(Maneuver.TYPE_TURN_SLIGHT_LEFT)
            ManeuverType.SLIGHT_RIGHT -> Maneuver.Builder(Maneuver.TYPE_TURN_SLIGHT_RIGHT)
            ManeuverType.ROUNDABOUT -> Maneuver.Builder(Maneuver.TYPE_ROUNDABOUT_ENTER_AND_EXIT_CCW)
                .setRoundaboutExitNumber((step.roundaboutExit ?: 1).coerceAtLeast(1))
            ManeuverType.UTURN -> Maneuver.Builder(Maneuver.TYPE_U_TURN_LEFT)
            ManeuverType.ARRIVE -> Maneuver.Builder(Maneuver.TYPE_DESTINATION)
            else -> Maneuver.Builder(Maneuver.TYPE_STRAIGHT)
        }
        return builder.build()
    }

    fun distanceForCar(meters: Double): Distance {
        val safeMeters = meters.coerceAtLeast(1.0)
        return if (safeMeters >= 1000.0) {
            Distance.create(safeMeters / 1000.0, Distance.UNIT_KILOMETERS)
        } else {
            Distance.create(safeMeters, Distance.UNIT_METERS)
        }
    }

    fun travelEstimate(nav: NavigationState): TravelEstimate {
        val remMeters = nav.remainingDistanceMeters.coerceAtLeast(1.0)
        val remSec = nav.remainingDurationSeconds.toLong().coerceAtLeast(0L)
        val arrivalMillis = if (nav.etaMillis > 0L) {
            nav.etaMillis
        } else {
            System.currentTimeMillis() + remSec * 1000L
        }
        return TravelEstimate.Builder(
            distanceForCar(remMeters),
            DateTimeWithZone.create(arrivalMillis, TimeZone.getDefault()),
        )
            .setRemainingTimeSeconds(remSec)
            .build()
    }

    fun buildTrip(nav: NavigationState): Trip {
        val builder = Trip.Builder().setLoading(nav.isRouting && nav.activeRoute == null)
        val route = nav.activeRoute ?: return builder.build()
        val destination = Destination.Builder()
            .setName(route.destinationTitle)
            .setAddress(route.destinationSubtitle.ifBlank { route.destinationTitle })
            .build()
        val destEstimate = travelEstimate(nav)
        builder.addDestination(destination, destEstimate)

        val next = nav.nextStep
        if (next != null) {
            val step = Step.Builder(next.instructionTr.ifBlank { route.destinationTitle })
                .setManeuver(mapManeuver(next))
                .setRoad(next.roadName)
                .build()
            val stepSeconds = maneuverRemainingSeconds(nav)
            val stepEstimate = TravelEstimate.Builder(
                distanceForCar(nav.distanceToNextTurnMeters),
                DateTimeWithZone.create(
                    System.currentTimeMillis() + stepSeconds * 1000L,
                    TimeZone.getDefault(),
                ),
            )
                .setRemainingTimeSeconds(stepSeconds)
                .build()
            builder.addStep(step, stepEstimate)
            if (next.roadName.isNotBlank()) {
                builder.setCurrentRoad(next.roadName)
            }
        }
        return builder.build()
    }

    fun maneuverRemainingSeconds(nav: NavigationState): Long {
        val tripMeters = nav.remainingDistanceMeters
        val tripSeconds = nav.remainingDurationSeconds.coerceAtLeast(0.0)
        val stepMeters = nav.distanceToNextTurnMeters.coerceAtLeast(0.0)
        val seconds = if (tripMeters > 1.0) {
            tripSeconds * (stepMeters / tripMeters)
        } else {
            nav.nextStep?.durationSeconds ?: 0.0
        }
        return seconds.toLong().coerceAtLeast(0L)
    }

    fun parseNavigateIntent(intent: Intent?): GeoNavQuery? {
        if (intent == null) return null
        val data = intent.data
        if (data != null) return parseGeoUri(data)
        // A bare query extra is accepted only from the car navigation action.
        // The exported phone activity must not start a route from an arbitrary extra.
        if (intent.action == "androidx.car.app.action.NAVIGATE") {
            return intent.getStringExtra("query")?.let { GeoNavQuery(searchQuery = it) }
        }
        return null
    }

    fun parseGeoUri(uri: Uri): GeoNavQuery? {
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme != "geo" && scheme != "google.navigation") return null
        val raw = uri.schemeSpecificPart.orEmpty()
        val query = runCatching { uri.getQueryParameter("q") }.getOrNull()
            ?: raw.substringAfter("q=", missingDelimiterValue = "").substringBefore("&").ifBlank { null }
        if (!query.isNullOrBlank()) {
            parseLatLonLabel(query)?.let { return it }
            return GeoNavQuery(searchQuery = query)
        }
        parseLatLonLabel(raw.substringBefore("?"))?.let { return it }
        return GeoNavQuery(searchQuery = raw.ifBlank { null })
    }

    fun suggestionFromQuery(query: GeoNavQuery): NavDestinationSuggestion? {
        val lat = query.latitude ?: return null
        val lon = query.longitude ?: return null
        val title = query.label?.takeIf { it.isNotBlank() } ?: "Hedef"
        return NavDestinationSuggestion(
            id = "geo_${UUID.randomUUID()}",
            title = title,
            subtitle = "$lat, $lon",
            point = NavPoint(lat, lon),
        )
    }

    private fun parseLatLonLabel(raw: String): GeoNavQuery? {
        val cleaned = raw.trim()
        val label = Regex("\\(([^)]+)\\)").find(cleaned)?.groupValues?.getOrNull(1)
        val coords = cleaned.replace(Regex("\\([^)]*\\)"), "").trim()
        val parts = coords.split(",")
        if (parts.size < 2) return null
        val lat = parts[0].trim().toDoubleOrNull() ?: return null
        val lon = parts[1].trim().toDoubleOrNull() ?: return null
        if (lat == 0.0 && lon == 0.0) return null
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
        return GeoNavQuery(latitude = lat, longitude = lon, label = label)
    }
}
