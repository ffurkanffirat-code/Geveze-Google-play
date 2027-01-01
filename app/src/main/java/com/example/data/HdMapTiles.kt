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
 * Retina map sources. Carto @2x tiles are 512 px, so osmdroid keeps the same
 * on-screen framing while drawing twice the pixel data. Satellite stays on Esri
 * imagery and gains road plus place-name overlays so the cockpit reads as a
 * detailed hybrid map.
 */
object HdMapTiles {
    val voyager: OnlineTileSourceBase = cartoSource(
        name = "CartoVoyagerHd",
        path = "rastertiles/voyager/",
    )

    val dark: OnlineTileSourceBase = cartoSource(
        name = "CartoDarkHd",
        path = "dark_all/",
    )

    val satellite: OnlineTileSourceBase = esriSource(
        name = "EsriWorldImageryHd",
        service = "World_Imagery",
        maxZoom = 19,
    )

    private val satelliteRoads: OnlineTileSourceBase = esriSource(
        name = "EsriWorldTransportationHd",
        service = "Reference/World_Transportation",
        maxZoom = 19,
    )

    private val satellitePlaces: OnlineTileSourceBase = esriSource(
        name = "EsriWorldPlacesHd",
        service = "Reference/World_Boundaries_and_Places",
        maxZoom = 19,
    )

    private val overlayBags = WeakHashMap<MapView, List<TilesOverlay>>()

    fun configure(map: MapView) {
        map.setUseDataConnection(true)
        map.setMultiTouchControls(true)
        // 512 px @2x tiles scale correctly only when density scaling stays on:
        // drawn size becomes density * 256, matching the previous 256 px maps.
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
            // Callers pass a night grade for Carto dark tiles, never an invert of a light basemap.
            map.overlayManager.tilesOverlay.setColorFilter(if (darkTiles) darkFilter else lightFilter)
        }
        map.isTilesScaledToDpi = true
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

    private fun cartoSource(name: String, path: String): OnlineTileSourceBase {
        return object : OnlineTileSourceBase(
            name,
            0,
            20,
            512,
            "@2x.png",
            arrayOf(
                "https://a.basemaps.cartocdn.com/$path",
                "https://b.basemaps.cartocdn.com/$path",
                "https://c.basemaps.cartocdn.com/$path",
            ),
            "© OpenStreetMap © CARTO",
        ) {
            override fun getTileURLString(pMapTileIndex: Long): String {
                val z = MapTileIndex.getZoom(pMapTileIndex)
                val x = MapTileIndex.getX(pMapTileIndex)
                val y = MapTileIndex.getY(pMapTileIndex)
                return "$baseUrl$z/$x/$y$mImageFilenameEnding"
            }
        }
    }

    private fun esriSource(name: String, service: String, maxZoom: Int): OnlineTileSourceBase {
        return object : OnlineTileSourceBase(
            name,
            0,
            maxZoom,
            256,
            "",
            arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/$service/MapServer/tile/"),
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
