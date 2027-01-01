package com.example

import com.example.obd.ObdProtocolParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ObdProtocolTest {

    @Test
    fun parseCorePids_validResponses() {
        assertEquals(2000, ObdProtocolParser.parseRpm("41 0C 1F 40"))
        assertEquals(86, ObdProtocolParser.parseSpeedKmh("41 0D 56"))
        assertEquals(90, ObdProtocolParser.parseTempMinus40("41 05 82", "4105"))
        assertEquals(13.8f, ObdProtocolParser.parseVoltage("13.8V"))
        assertEquals(listOf("P0171", "P0300"), ObdProtocolParser.parseDtcCodes("43 01 71 03 00 00 00"))
        val (mil, count) = ObdProtocolParser.parseMilAndDtcCount("41 01 82 07 65 00")!!
        assertTrue(mil)
        assertEquals(2, count)
    }

    @Test
    fun estimateGear_fromRpmAndSpeed() {
        assertEquals("P", ObdProtocolParser.estimateGearFromRpmSpeed(0, 0).first)
        assertEquals("P / N", ObdProtocolParser.estimateGearFromRpmSpeed(780, 0).first)
        assertEquals("1", ObdProtocolParser.estimateGearFromRpmSpeed(2500, 22).first)
        assertEquals("3", ObdProtocolParser.estimateGearFromRpmSpeed(2400, 50).first)
        assertEquals("5", ObdProtocolParser.estimateGearFromRpmSpeed(2100, 82).first)
    }
}
