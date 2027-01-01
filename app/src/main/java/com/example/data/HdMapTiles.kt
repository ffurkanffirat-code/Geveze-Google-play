package com.example.data

import android.graphics.Color
import android.view.View
import org.osmdroid.tileprovider.MapTileProviderBasic
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.TilesOverlay
import java.util.WeakHashMap

/**
 * Street and satellite sources that still return map imagery without a CARTO key.
 * Density scaling keeps the 256 px tiles aligned with the display. Satellite and
 * the dark street map gain road or place-name overlays so the cockpit stays detailed.
 */
object HdMapTiles {
    val voyager: OnlineTileSourceBase = esriSource(
        name = "EsriWorldStreetHd",
        service = "World_Street_Map",
        maxZoom = 19,
    )

    val dark: OnlineTileSourceBase = esriSource(
        name = "EsriDarkGrayHd",
        service = "Canvas/World_Dark_Gray_Base",
        // Esri returns a "Map data not yet available" tile above this level.
        maxZoom = 16,
    )

    private val darkPlaces: OnlineTileSourceBase = esriSource(
        name = "EsriDarkGrayLabelsHd",
        service = "Canvas/World_Dark_Gray_Reference",
        maxZoom = 16,
    )

    val satellite: OnlineTileSourceBase = esriSource(
        name = "EsriWorldImageryHd",
        service = "World_Imagery",
        maxZoom = 19,
    )

    private val satelliteRoads: OnlineTileSourceBase = esriSource(
        name = "EsriWorldTransportationHd",
        service = "Reference/World_Transportation",
        maxZoom = 18,
    )

    private val satellitePlaces: OnlineTileSourceBase = esriSource(
        name = "EsriWorldPlacesHd",
        service = "Reference/World_Boundaries_and_Places",
        maxZoom = 16,
    )

    private val overlayBags = WeakHashMap<MapView, List<TilesOverlay>>()

    fun configure(map: MapView) {
        map.setUseDataConnection(true)
        map.setMultiTouchControls(true)
        // Density scaling draws each tile at density * 256 px, matching the map projection.
        map.isTilesScaledToDpi = true
        map.isHorizontalMapRepetitionEnabled = false
        map.isVerticalMapRepetitionEnabled = false
        map.minZoomLevel = 3.0
        map.maxZoomLevel = 19.0
        map.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        map.isTilesScaledToDpi = true
    }

    fun apply(
        map: MapView,
        satelliteLayer: Boolean,
        darkTiles: Boolean,
        lightFilter: android.graphics.ColorFilter?,
        darkFilter: android.graphics.ColorFilter?,
    ) {
        clearOverlays(map)
        if (satelliteLayer) {
            map.setTileSource(satellite)
            map.overlayManager.tilesOverlay.setColorFilter(null)
            attachOverlay(map, satelliteRoads)
            attachOverlay(map, satellitePlaces)
        } else {
            map.setTileSource(if (darkTiles) dark else voyager)
            // The dark canvas is already a night basemap. Callers may still pass a night grade.
            map.overlayManager.tilesOverlay.setColorFilter(if (darkTiles) darkFilter else lightFilter)
            if (darkTiles) {
                attachOverlay(map, darkPlaces)
            }
        }
        map.isTilesScaledToDpi = true
        // Night canvas tiles stop at 16. Street and satellite imagery continue to 19.
        val maxZoom = if (!satelliteLayer && darkTiles) 16.0 else 19.0
        map.maxZoomLevel = maxZoom
        if (map.zoomLevelDouble > maxZoom) {
            map.controller.setZoom(maxZoom)
        }
        map.overlayManager.tilesOverlay.loadingBackgroundColor =
            if (darkTiles || satelliteLayer) Color.rgb(12, 20, 32) else Color.rgb(242, 241, 236)
        map.overlayManager.tilesOverlay.loadingLineColor =
            if (darkTiles || satelliteLayer) Color.rgb(38, 55, 78) else Color.rgb(220, 226, 232)
        map.invalidate()
    }

    fun clearOverlays(map: MapView) {
        val bag = overlayBags.remove(map) ?: return
        bag.forEach { overlay ->
            map.overlays.remove(overlay)
            runCatching { overlay.onDetach(map) }
        }
    }

    private fun attachOverlay(map: MapView, source: OnlineTileSourceBase) {
        val provider = MapTileProviderBasic(map.context, source)
        val overlay = TilesOverlay(provider, map.context).apply {
            loadingBackgroundColor = Color.TRANSPARENT
            loadingLineColor = Color.TRANSPARENT
            setUseDataConnection(true)
        }
        // Keep roads under place labels, and keep both under route lines and markers.
        val insertAt = overlayBags[map]?.size ?: 0
        map.overlays.add(insertAt, overlay)
        overlayBags[map] = overlayBags[map].orEmpty() + overlay
    }

    private fun esriSource(name: String, service: String, maxZoom: Int): OnlineTileSourceBase {
        return object : OnlineTileSourceBase(
            name,
            0,
            maxZoom,
            256,
            "",
            arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/$service/MapServer/tile/"),
            "Tiles © Esri",
        ) {
            override fun getTileURLString(pMapTileIndex: Long): String {
                val z = MapTileIndex.getZoom(pMapTileIndex)
                val x = MapTileIndex.getX(pMapTileIndex)
                val y = MapTileIndex.getY(pMapTileIndex)
                return "$baseUrl$z/$y/$x"
            }
        }
    }
}
