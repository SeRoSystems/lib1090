/*
 *  This file is part of lib1090.
 *  Copyright (C) 2026 SeRo Systems GmbH
 *
 *  lib1090 is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  lib1090 is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with de.serosystems.lib1090.  If not, see <http://www.gnu.org/licenses/>.
 */

package de.serosystems.lib1090.msgs.squitter;

import de.serosystems.lib1090.msgs.adsb.OperationalStatusV0Msg;
import de.serosystems.lib1090.msgs.tisb.CoarsePositionMsg;
import de.serosystems.lib1090.msgs.tisb.FineAirbornePositionMsg;
import de.serosystems.lib1090.msgs.tisb.FineSurfacePositionMsg;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Which message classes the interfaces that span versions and subtypes cover, so that a caller can read what
 * they share without telling the classes apart.
 */
class CommonMessageInterfacesTest {

    private static void assertAllImplement(Class<?> common, List<Class<?>> classes) {
        for (Class<?> c : classes)
            assertTrue(common.isAssignableFrom(c), c.getName() + " should be a " + common.getSimpleName());
    }

    @Test
    void operationalStatusOfVersions1To3() {
        assertAllImplement(OperationalStatusV1V2V3Msg.class, Arrays.asList(
                // by version
                OperationalStatusV1Msg.class,
                OperationalStatusV2Msg.class,
                OperationalStatusV2V3Msg.class,
                // by subtype
                AirborneOperationalStatusMsg.class,
                SurfaceOperationalStatusMsg.class,
                // ADS-B
                de.serosystems.lib1090.msgs.adsb.AirborneOperationalStatusV1Msg.class,
                de.serosystems.lib1090.msgs.adsb.AirborneOperationalStatusV2Msg.class,
                de.serosystems.lib1090.msgs.adsb.AirborneOperationalStatusV3Msg.class,
                de.serosystems.lib1090.msgs.adsb.SurfaceOperationalStatusV1Msg.class,
                de.serosystems.lib1090.msgs.adsb.SurfaceOperationalStatusV2Msg.class,
                de.serosystems.lib1090.msgs.adsb.SurfaceOperationalStatusV3Msg.class,
                // ADS-R
                de.serosystems.lib1090.msgs.adsr.AirborneOperationalStatusV1Msg.class,
                de.serosystems.lib1090.msgs.adsr.AirborneOperationalStatusV2Msg.class,
                de.serosystems.lib1090.msgs.adsr.AirborneOperationalStatusV3Msg.class,
                de.serosystems.lib1090.msgs.adsr.SurfaceOperationalStatusV1Msg.class,
                de.serosystems.lib1090.msgs.adsr.SurfaceOperationalStatusV2Msg.class,
                de.serosystems.lib1090.msgs.adsr.SurfaceOperationalStatusV3Msg.class));

        // version 0 reports none of what the interface declares
        assertFalse(OperationalStatusV1V2V3Msg.class.isAssignableFrom(OperationalStatusV0Msg.class));
    }

    @Test
    void positionWithNavigationCharacteristics() {
        assertAllImplement(PositionMsgWithNavigationCharacteristics.class, Arrays.asList(
                AirbornePositionMsg.class,
                SurfacePositionMsg.class,
                // ADS-B
                de.serosystems.lib1090.msgs.adsb.AirbornePositionV0Msg.class,
                de.serosystems.lib1090.msgs.adsb.AirbornePositionV1Msg.class,
                de.serosystems.lib1090.msgs.adsb.AirbornePositionV2Msg.class,
                de.serosystems.lib1090.msgs.adsb.AirbornePositionV3Msg.class,
                de.serosystems.lib1090.msgs.adsb.SurfacePositionV0Msg.class,
                de.serosystems.lib1090.msgs.adsb.SurfacePositionV1Msg.class,
                de.serosystems.lib1090.msgs.adsb.SurfacePositionV2Msg.class,
                de.serosystems.lib1090.msgs.adsb.SurfacePositionV3Msg.class,
                // ADS-R
                de.serosystems.lib1090.msgs.adsr.AirbornePositionV1Msg.class,
                de.serosystems.lib1090.msgs.adsr.AirbornePositionV2Msg.class,
                de.serosystems.lib1090.msgs.adsr.AirbornePositionV3Msg.class,
                de.serosystems.lib1090.msgs.adsr.SurfacePositionV1Msg.class,
                de.serosystems.lib1090.msgs.adsr.SurfacePositionV2Msg.class,
                de.serosystems.lib1090.msgs.adsr.SurfacePositionV3Msg.class,
                // TIS-B
                FineAirbornePositionMsg.class,
                FineSurfacePositionMsg.class));

        // the TIS-B coarse position message carries a position, but no navigation integrity category
        assertTrue(PositionMsg.class.isAssignableFrom(CoarsePositionMsg.class));
        assertFalse(PositionMsgWithNavigationCharacteristics.class.isAssignableFrom(CoarsePositionMsg.class));
    }

    @Test
    void surveillanceStatusAndAltitudeCode() {
        for (Class<?> common : Arrays.asList(SurveillanceStatusMsg.class, AltitudeCodeMsg.class)) {
            assertAllImplement(common, Arrays.asList(
                    AirbornePositionMsg.class,
                    // ADS-B
                    de.serosystems.lib1090.msgs.adsb.AirbornePositionV0Msg.class,
                    de.serosystems.lib1090.msgs.adsb.AirbornePositionV1Msg.class,
                    de.serosystems.lib1090.msgs.adsb.AirbornePositionV2Msg.class,
                    de.serosystems.lib1090.msgs.adsb.AirbornePositionV3Msg.class,
                    // ADS-R
                    de.serosystems.lib1090.msgs.adsr.AirbornePositionV1Msg.class,
                    de.serosystems.lib1090.msgs.adsr.AirbornePositionV2Msg.class,
                    de.serosystems.lib1090.msgs.adsr.AirbornePositionV3Msg.class,
                    // TIS-B, the coarse position being no airborne position message
                    FineAirbornePositionMsg.class,
                    CoarsePositionMsg.class));

            // a surface position message reports neither
            assertFalse(common.isAssignableFrom(SurfacePositionMsg.class));
        }
    }

    @Test
    void airspeed() {
        assertAllImplement(AirspeedMsg.class, Arrays.asList(
                AirspeedHeadingMsg.class,
                WxAIREPWeatherMsg.class,
                // ADS-B
                de.serosystems.lib1090.msgs.adsb.AirspeedHeadingV0Msg.class,
                de.serosystems.lib1090.msgs.adsb.AirspeedHeadingV1Msg.class,
                de.serosystems.lib1090.msgs.adsb.AirspeedHeadingV2Msg.class,
                de.serosystems.lib1090.msgs.adsb.WxAIREPWeatherStateMsg.class,
                de.serosystems.lib1090.msgs.adsb.WxAIREPAlternateWeatherStateMsg.class,
                // ADS-R
                de.serosystems.lib1090.msgs.adsr.AirspeedHeadingV1Msg.class,
                de.serosystems.lib1090.msgs.adsr.AirspeedHeadingV2Msg.class,
                de.serosystems.lib1090.msgs.adsr.WxAIREPWeatherStateMsg.class,
                de.serosystems.lib1090.msgs.adsr.WxAIREPAlternateWeatherStateMsg.class,
                // TIS-B
                de.serosystems.lib1090.msgs.tisb.AirspeedHeadingMsg.class));

        // a velocity over ground message reports none
        assertFalse(AirspeedMsg.class.isAssignableFrom(VelocityOverGroundMsg.class));
    }

    @Test
    void nicBaro() {
        assertAllImplement(NICBaroMsg.class, Arrays.asList(
                AirborneOperationalStatusV1V2Msg.class,
                // ADS-B
                de.serosystems.lib1090.msgs.adsb.TargetStateAndStatusV1Msg.class,
                de.serosystems.lib1090.msgs.adsb.TargetStateAndStatusV2Msg.class,
                de.serosystems.lib1090.msgs.adsb.AirborneOperationalStatusV1Msg.class,
                de.serosystems.lib1090.msgs.adsb.AirborneOperationalStatusV2Msg.class,
                // ADS-R
                de.serosystems.lib1090.msgs.adsr.TargetStateAndStatusV2Msg.class,
                de.serosystems.lib1090.msgs.adsr.AirborneOperationalStatusV1Msg.class,
                de.serosystems.lib1090.msgs.adsr.AirborneOperationalStatusV2Msg.class));

        // version 3 no longer transmits it, and a surface operational status message never did
        for (Class<?> without : Arrays.<Class<?>>asList(
                TargetStateAndStatusMsg.class,
                TargetStateAndStatusV2V3Msg.class,
                de.serosystems.lib1090.msgs.adsb.TargetStateAndStatusV3Msg.class,
                de.serosystems.lib1090.msgs.adsr.TargetStateAndStatusV3Msg.class,
                de.serosystems.lib1090.msgs.adsb.AirborneOperationalStatusV3Msg.class,
                de.serosystems.lib1090.msgs.adsr.AirborneOperationalStatusV3Msg.class,
                SurfaceOperationalStatusMsg.class))
            assertFalse(NICBaroMsg.class.isAssignableFrom(without), without.getName());
    }

    /**
     * A message that is no airborne position message, but reports both fields.
     */
    private static final class Fields implements SurveillanceStatusMsg, AltitudeCodeMsg {
        private final byte surveillanceStatus;
        private final short altitudeEncoded;

        Fields(byte surveillanceStatus, short altitudeEncoded) {
            this.surveillanceStatus = surveillanceStatus;
            this.altitudeEncoded = altitudeEncoded;
        }

        @Override
        public byte getSurveillanceStatusEncoded() {
            return surveillanceStatus;
        }

        @Override
        public short getAltitudeEncoded() {
            return altitudeEncoded;
        }
    }

    /**
     * Neither interface asks for more than the field itself, so it can be implemented on its own.
     */
    @Test
    void surveillanceStatusAndAltitudeCodeOnTheirOwn() {
        // 38000 ft in 25 ft increments, i.e. with the Q bit (0x10) set
        Fields spi = new Fields((byte) 3, (short) 0xC38);
        assertTrue(spi.hasSPI());
        assertFalse(spi.hasAlert());
        assertEquals("SPI condition", spi.getSurveillanceStatusDescription());
        assertEquals(Boolean.TRUE, spi.hasQBit());

        Fields temporaryAlert = new Fields((byte) 2, (short) 0);
        assertTrue(temporaryAlert.hasAlert());
        assertFalse(temporaryAlert.hasSPI());
        assertNull(temporaryAlert.hasQBit(), "no altitude, no Q bit");
    }
}
