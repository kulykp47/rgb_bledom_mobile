package com.kulykp47.rgbbledom

import com.kulykp47.rgbbledom.ble.LedProtocols
import com.kulykp47.rgbbledom.model.ChannelOrder
import com.kulykp47.rgbbledom.model.GattCharacteristicInfo
import com.kulykp47.rgbbledom.model.GattCharacteristicProperties
import com.kulykp47.rgbbledom.model.GattServiceInfo
import com.kulykp47.rgbbledom.model.LedProfile
import com.kulykp47.rgbbledom.model.RgbColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LedProtocolsTest {

    @Test
    fun powerPacketsMatchPcSpecification() {
        assertEquals("CC 23 33", LedProtocols.bytesToHex(LedProtocols.buildPowerPacket(LedProfile.TRIONES, true)))
        assertEquals("CC 24 33", LedProtocols.bytesToHex(LedProtocols.buildPowerPacket(LedProfile.TRIONES, false)))
        assertEquals(
            "7E 00 04 F0 00 01 FF 00 EF",
            LedProtocols.bytesToHex(LedProtocols.buildPowerPacket(LedProfile.ELK_BLEDOM, true)),
        )
        assertEquals(
            "7E 00 04 00 00 00 FF 00 EF",
            LedProtocols.bytesToHex(LedProtocols.buildPowerPacket(LedProfile.ELK_BLEDOM, false)),
        )
    }

    @Test
    fun staticAndScaledColorPacketsRespectBrightnessAndChannelOrder() {
        // Triones scales RGB by brightness & remaps channels
        assertEquals(
            "56 80 00 40 00 F0 AA",
            LedProtocols.bytesToHex(
                LedProtocols.buildColorPacket(LedProfile.TRIONES, 255, 128, 0, brightness = 50, channelOrder = ChannelOrder.RBG),
            ),
        )

        // ELK-BLEDOM static packet does NOT software-scale brightness, only remaps channels
        assertEquals(
            "7E 00 05 03 80 FF 00 00 EF",
            LedProtocols.bytesToHex(
                LedProtocols.buildColorPacket(LedProfile.ELK_BLEDOM, 255, 128, 0, brightness = 50, channelOrder = ChannelOrder.GRB),
            ),
        )

        // Atomic scaled packet DOES software-scale brightness on ELK-BLEDOM too
        assertEquals(
            "7E 00 05 03 40 80 00 00 EF",
            LedProtocols.bytesToHex(
                LedProtocols.buildScaledColorPacket(LedProfile.ELK_BLEDOM, 255, 128, 0, brightness = 50, channelOrder = ChannelOrder.GRB),
            ),
        )
    }

    @Test
    fun brightnessAndEffectPacketsMatchPcSpecification() {
        assertEquals(
            "7E 00 01 4B 00 00 00 00 EF",
            LedProtocols.bytesToHex(
                LedProtocols.buildBrightnessPacket(LedProfile.ELK_BLEDOM, 75, RgbColor(255, 0, 0)),
            ),
        )

        val trionesFx = LedProtocols.buildEffectPackets(LedProfile.TRIONES, "rainbow-fade", speedPercent = 100)
        assertEquals(1, trionesFx.size)
        assertEquals("BB 25 01 44", LedProtocols.bytesToHex(trionesFx[0]))

        val trionesSlow = LedProtocols.buildEffectPackets(LedProfile.TRIONES, "rainbow-fade", speedPercent = 1)
        assertEquals("BB 25 1F 44", LedProtocols.bytesToHex(trionesSlow[0]))

        val elkFx = LedProtocols.buildEffectPackets(LedProfile.ELK_BLEDOM, "rainbow-fade", speedPercent = 50)
        assertEquals(2, elkFx.size)
        assertEquals("7E 00 03 8A 03 00 00 00 EF", LedProtocols.bytesToHex(elkFx[0]))
        assertEquals("7E 00 02 32 00 00 00 00 EF", LedProtocols.bytesToHex(elkFx[1]))
    }

    @Test
    fun hexParserHandlesSpacedContiguousAndPrefixedStrings() {
        assertEquals("CC 23 33", LedProtocols.bytesToHex(LedProtocols.parseHexString("cc 23 33")))
        assertEquals("CC 23 33", LedProtocols.bytesToHex(LedProtocols.parseHexString("0xCC,0x23-0x33")))
        assertEquals("7E 00 04 F0", LedProtocols.bytesToHex(LedProtocols.parseHexString("7e0004f0")))
    }

    @Test(expected = IllegalArgumentException::class)
    fun hexParserRejectsOddLengthContiguousString() {
        LedProtocols.parseHexString("CC233")
    }

    @Test
    fun detectProtocolAutoSelectsTrionesElkOrManual() {
        val writable = GattCharacteristicProperties(false, true, true, false, false)
        val readOnly = GattCharacteristicProperties(true, false, false, false, false)

        val trionesTree = listOf(
            GattServiceInfo(
                uuid = "0000ffd5-0000-1000-8000-00805f9b34fb",
                shortUuid = "ffd5",
                characteristics = listOf(
                    GattCharacteristicInfo("0000ffd9-0000-1000-8000-00805f9b34fb", "ffd9", writable),
                ),
            ),
        )
        val d1 = LedProtocols.detectProtocolFromServices(trionesTree)
        assertEquals(LedProfile.TRIONES, d1.profile)
        assertEquals("ffd9", d1.characteristic?.shortUuid)

        val elkTree = listOf(
            GattServiceInfo(
                uuid = "0000fff0-0000-1000-8000-00805f9b34fb",
                shortUuid = "fff0",
                characteristics = listOf(
                    GattCharacteristicInfo("0000fff3-0000-1000-8000-00805f9b34fb", "fff3", writable),
                ),
            ),
        )
        val d2 = LedProtocols.detectProtocolFromServices(elkTree)
        assertEquals(LedProfile.ELK_BLEDOM, d2.profile)
        assertEquals("fff3", d2.characteristic?.shortUuid)

        val unknownTree = listOf(
            GattServiceInfo(
                uuid = "00001800-0000-1000-8000-00805f9b34fb",
                shortUuid = "1800",
                characteristics = listOf(
                    GattCharacteristicInfo("00002a00-0000-1000-8000-00805f9b34fb", "2a00", readOnly),
                ),
            ),
        )
        val d3 = LedProtocols.detectProtocolFromServices(unknownTree)
        assertEquals(LedProfile.MANUAL, d3.profile)
        assertNull(d3.characteristic)
    }

    @Test
    fun quickScanFilterMatchesPrefixesAndKnownServices() {
        assertTrue(LedProtocols.matchesQuickScanFilter("ELK-BLEDOM12", emptyList()))
        assertTrue(LedProtocols.matchesQuickScanFilter("triones:ABCD", emptyList()))
        assertTrue(LedProtocols.matchesQuickScanFilter("CustomLamp", listOf("0000fff0-0000-1000-8000-00805f9b34fb")))
        assertFalse(LedProtocols.matchesQuickScanFilter("Galaxy Buds", emptyList()))
    }
}
