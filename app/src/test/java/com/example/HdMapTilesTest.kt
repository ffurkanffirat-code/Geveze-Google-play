package com.example

import com.example.data.HdMapTiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.osmdroid.util.MapTileIndex

class HdMapTilesTest {
    @Test
    fun voyagerUsesRetinaTiles() {
        val index = MapTileIndex.getTileIndex(12, 2370, 1536)
        val url = HdMapTiles.voyager.getTileURLString(index)
        assertTrue(url.contains("/12/2370/1536@2x.png"))
        assertEquals(512, HdMapTiles.voyager.tileSizePixels)
    }

    @Test
    fun darkMapUsesRetinaTiles() {
        val index = MapTileIndex.getTileIndex(14, 9500, 6100)
        val url = HdMapTiles.dark.getTileURLString(index)
        assertTrue(url.endsWith("/14/9500/6100@2x.png"))
        assertEquals(512, HdMapTiles.dark.tileSizePixels)
    }

    @Test
    fun satelliteUsesEsriRowColumnOrder() {
        val index = MapTileIndex.getTileIndex(15, 19000, 12200)
        val url = HdMapTiles.satellite.getTileURLString(index)
        assertTrue(url.endsWith("/15/12200/19000"))
        assertEquals(19, HdMapTiles.satellite.maximumZoomLevel)
    }
}
