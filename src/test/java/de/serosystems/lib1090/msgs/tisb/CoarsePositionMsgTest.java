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

package de.serosystems.lib1090.msgs.tisb;

import de.serosystems.lib1090.Tools;
import de.serosystems.lib1090.decoding.Bound;
import de.serosystems.lib1090.decoding.Interval;
import de.serosystems.lib1090.msgs.QualifiedAddress;
import de.serosystems.lib1090.msgs.squitter.AltitudeCodeMsg;
import de.serosystems.lib1090.msgs.squitter.SurveillanceStatusMsg;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class CoarsePositionMsgTest {

    private static final Instant T = Instant.ofEpochSecond(1_600_000_000L);

    /**
     * DF=18 with CF=3, the coarse position format, whose IMF is ME bit 1.
     */
    private static CoarsePositionMsg coarsePosition(boolean imf) throws Exception {
        return coarsePosition(imf, 0);
    }

    /**
     * As {@link #coarsePosition(boolean)}, with the ground speed code in ME bits 26-31.
     */
    private static CoarsePositionMsg coarsePosition(boolean imf, int groundSpeed) throws Exception {
        byte[] me = new byte[7];
        me[0] = (byte) (imf ? 0x80 : 0x00);
        me[3] = (byte) (groundSpeed << 1);
        StringBuilder hex = new StringBuilder("93485020");
        for (byte b : me) hex.append(String.format("%02X", b));
        return new CoarsePositionMsg(Tools.hexStringToByteArray(hex + "000000"), T);
    }

    /**
     * A coarse position message with the surveillance status in ME bits 2-3 and the pressure altitude in ME bits
     * 8-19.
     */
    private static CoarsePositionMsg coarsePosition(int surveillanceStatus, int altitudeCode) throws Exception {
        byte[] me = new byte[7];
        me[0] = (byte) (surveillanceStatus << 5 | altitudeCode >>> 11);
        me[1] = (byte) (altitudeCode >>> 3);
        me[2] = (byte) (altitudeCode << 5);
        StringBuilder hex = new StringBuilder("93485020");
        for (byte b : me) hex.append(String.format("%02X", b));
        return new CoarsePositionMsg(Tools.hexStringToByteArray(hex + "000000"), T);
    }

    /**
     * The surveillance status is decoded as specified for the airborne position message, ED-102A §2.2.17.3.5.1.
     */
    @Test
    void testSurveillanceStatus() throws Exception {
        SurveillanceStatusMsg none = coarsePosition(0, 0);
        assertEquals(0, none.getSurveillanceStatusEncoded());
        assertFalse(none.hasAlert());
        assertFalse(none.hasSPI());

        SurveillanceStatusMsg permanentAlert = coarsePosition(1, 0);
        assertEquals(1, permanentAlert.getSurveillanceStatusEncoded());
        assertTrue(permanentAlert.hasAlert());
        assertFalse(permanentAlert.hasSPI());

        SurveillanceStatusMsg temporaryAlert = coarsePosition(2, 0);
        assertEquals(2, temporaryAlert.getSurveillanceStatusEncoded());
        assertTrue(temporaryAlert.hasAlert());
        assertFalse(temporaryAlert.hasSPI());

        SurveillanceStatusMsg spi = coarsePosition(3, 0);
        assertEquals(3, spi.getSurveillanceStatusEncoded());
        assertFalse(spi.hasAlert());
        assertTrue(spi.hasSPI());
        assertEquals("SPI condition", spi.getSurveillanceStatusDescription());
    }

    /**
     * The pressure altitude is decoded as specified for the airborne position message, ED-102A §2.2.17.3.5.4. The
     * surveillance status next to it, which shares a byte with its most significant bit, does not disturb it.
     */
    @Test
    void testPressureAltitude() throws Exception {
        // 38000 ft in 25 ft increments, i.e. with the Q bit (0x10) set
        CoarsePositionMsg msg = coarsePosition(3, 0xC38);
        AltitudeCodeMsg coded = msg;
        assertEquals(0xC38, coded.getAltitudeEncoded());
        assertEquals(Boolean.TRUE, coded.hasQBit());
        assertTrue(msg.hasValidAltitude());
        assertEquals(Integer.valueOf(38000), msg.getAltitude());
        assertEquals(3, msg.getSurveillanceStatusEncoded());

        // all ZEROs: no altitude, and so no Q bit
        CoarsePositionMsg without = coarsePosition(0, 0);
        assertEquals(0, without.getAltitudeEncoded());
        assertNull(without.hasQBit());
        assertFalse(without.hasValidAltitude());
        assertNull(without.getAltitude());
    }

    /**
     * IMF clear means the AA field holds an ICAO 24-bit address, set means a Mode A code and track file
     * number — the same convention as the fine TIS-B messages with CF=2. Earlier releases read it the
     * other way round for CF=3 alone.
     */
    @Test
    void testIMFSelectsTheAddressType() throws Exception {
        CoarsePositionMsg icao = coarsePosition(false);
        assertFalse(icao.getIMF());
        assertEquals(QualifiedAddress.Type.ICAO24, icao.getAddress().getType());

        CoarsePositionMsg modeA = coarsePosition(true);
        assertTrue(modeA.getIMF());
        assertEquals(QualifiedAddress.Type.MODEA_TRACK, modeA.getAddress().getType());
    }

    /**
     * ED-102A §2.2.17.3.5.7 Table 2-111: code 0 is no information, code 1 below 16 kt, codes 2 to 62 are 32 kt wide,
     * and code 63 is at least 1968 kt with no upper end.
     */
    @Test
    void testGroundSpeed() throws Exception {
        assertNull(coarsePosition(false, 0).getGroundSpeed());

        Interval slow = coarsePosition(false, 1).getGroundSpeed();
        assertEquals(Bound.AT_LEAST, slow.getLowerBound());
        assertEquals(0, slow.getLower());
        assertEquals(Bound.BELOW, slow.getUpperBound());
        assertEquals(16, slow.getUpper());

        Interval two = coarsePosition(false, 2).getGroundSpeed();
        assertEquals(16, two.getLower());
        assertEquals(48, two.getUpper());

        Interval sixtyTwo = coarsePosition(false, 62).getGroundSpeed();
        assertEquals(Bound.AT_LEAST, sixtyTwo.getLowerBound());
        assertEquals(1936, sixtyTwo.getLower());
        assertEquals(Bound.BELOW, sixtyTwo.getUpperBound());
        assertEquals(1968, sixtyTwo.getUpper());

        CoarsePositionMsg max = coarsePosition(false, 63);
        assertEquals(63, max.getGroundSpeedEncoded());
        Interval fast = max.getGroundSpeed();
        assertEquals(Bound.AT_LEAST, fast.getLowerBound());
        assertEquals(1968, fast.getLower());
        assertEquals(Bound.NONE, fast.getUpperBound());
    }
}
