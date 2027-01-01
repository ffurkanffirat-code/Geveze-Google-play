package com.example

import android.content.Intent
import android.net.Uri
import com.example.auto.GevezeAutoSupport
import com.example.data.ManeuverType
import com.example.data.NavPoint
import com.example.data.NavStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GevezeAutoSupportTest {

    @Test
    fun parseGeoCoordinatesWithLabel() {
        val query = GevezeAutoSupport.parseGeoUri(Uri.parse("geo:0,0?q=39.9208,32.8541(Kizilay)"))
        assertNotNull(query)
        assertEquals(39.9208, query!!.latitude!!, 0.0001)
        assertEquals(32.8541, query.longitude!!, 0.0001)
        assertEquals("Kizilay", query.label)
    }

    @Test
    fun parseGeoSearchQuery() {
        val query = GevezeAutoSupport.parseGeoUri(Uri.parse("geo:0,0?q=Ankara"))
        assertEquals("Ankara", query?.searchQuery)
        assertNull(query?.latitude)
    }

    @Test
    fun bareQueryExtraDoesNotStartNavigation() {
        val intent = Intent(Intent.ACTION_MAIN).putExtra("query", "Ankara")
        assertNull(GevezeAutoSupport.parseNavigateIntent(intent))
    }

    @Test
    fun geoViewIntentStartsFromUri() {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=Ankara"))
        assertEquals("Ankara", GevezeAutoSupport.parseNavigateIntent(intent)?.searchQuery)
    }

    @Test
    fun roundaboutManeuverIncludesExitNumber() {
        val maneuver = GevezeAutoSupport.mapManeuver(
            NavStep(
                instructionTr = "Döner kavşaktan 2. çıkıştan çıkın",
                roadName = "Atatürk Bulvarı",
                maneuver = ManeuverType.ROUNDABOUT,
                distanceMeters = 80.0,
                durationSeconds = 12.0,
                location = NavPoint(39.92, 32.85),
                roundaboutExit = 2,
            ),
        )
        assertEquals(2, maneuver.roundaboutExitNumber)
    }

    @Test
    fun maneuverEstimateUsesStepShareOfTrip() {
        val nav = com.example.data.NavigationState(
            distanceToNextTurnMeters = 250.0,
            remainingDistanceMeters = 1000.0,
            remainingDurationSeconds = 200.0,
        )
        assertEquals(50L, GevezeAutoSupport.maneuverRemainingSeconds(nav))
    }
}
