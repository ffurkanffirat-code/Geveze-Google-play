package com.example

import com.example.data.HdMapTiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.osmdroid.util.MapTileIndex

class HdMapTilesTest {
    @Test
    fun streetMapUsesEsriRowColumnOrder() {
        val index = MapTileIndex.getTileIndex(12, 2370, 1536)
        val url = HdMapTiles.voyager.getTileURLString(index)
        assertTrue(url.endsWith("/12/1536/2370"))
        assertTrue(url.contains("World_Street_Map"))
        assertEquals(256, HdMapTiles.voyager.tileSizePixels)
    }

    @Test
    fun darkMapUsesEsriCanvas() {
        val index = MapTileIndex.getTileIndex(14, 9500, 6100)
        val url = HdMapTiles.dark.getTileURLString(index)
        assertTrue(url.endsWith("/14/6100/9500"))
        assertTrue(url.contains("World_Dark_Gray_Base"))
        assertEquals(256, HdMapTiles.dark.tileSizePixels)
        assertEquals(16, HdMapTiles.dark.maximumZoomLevel)
    }

    @Test
    fun satelliteUsesEsriRowColumnOrder() {
        val index = MapTileIndex.getTileIndex(15, 19000, 12200)
        val url = HdMapTiles.satellite.getTileURLString(index)
        assertTrue(url.endsWith("/15/12200/19000"))
        assertEquals(19, HdMapTiles.satellite.maximumZoomLevel)
    }
}
