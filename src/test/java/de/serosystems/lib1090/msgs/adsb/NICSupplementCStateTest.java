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

package de.serosystems.lib1090.msgs.adsb;

import de.serosystems.lib1090.StatefulModeSDecoder;
import de.serosystems.lib1090.Tools;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * NIC supplement C traveling from a surface operational status message to the surface position messages that
 * follow it, through the decoder's per-target state.
 * <p>
 * Supplement C lives inside the capability class of the surface operational status messages of versions 2 and 3,
 * and no other layout supplies it. The decoder takes the supplements of every operational status the same way,
 * so one whose layout has no supplement C must leave the decoder's copy alone.
 * <p>
 * The supplement is observable through the navigation integrity category of a subsequent surface position, so the
 * assertions read it off a decoded position rather than inspecting decoder internals.
 */
class NICSupplementCStateTest {

    private static final Instant T = Instant.ofEpochSecond(1_600_000_000L);

    private static byte[] frame(byte[] me) {
        StringBuilder s = new StringBuilder("8DABCDEF");
        for (byte b : me) s.append(String.format("%02X", b));
        return Tools.hexStringToByteArray(s + "000000");
    }

    /**
     * Surface operational status, version 3, with NIC supplement A (ME 44) set and NIC supplement C in its
     * capability class (ME 20) as given.
     */
    private static byte[] surfaceStatus(boolean nicSupplementC) {
        byte[] me = new byte[7];
        me[0] = (byte) (31 << 3 | 1);
        me[2] = (byte) (nicSupplementC ? 0x10 : 0x00);
        me[5] = 0x70; // version 3 (ME 41-43) and NIC supplement A (ME 44)
        return frame(me);
    }

    /**
     * Airborne operational status, version 3, with the same NIC supplement A. Its capability class has no NIC
     * supplement C.
     */
    private static byte[] airborneStatus() {
        byte[] me = new byte[7];
        me[0] = (byte) (31 << 3);
        me[5] = 0x70;
        return frame(me);
    }

    /**
     * Surface position, format type code 8, whose NIC depends on the supplements A and C.
     */
    private static byte[] surfacePosition() {
        byte[] me = new byte[7];
        me[0] = (byte) (8 << 3);
        return frame(me);
    }

    private static byte nicOfFollowingPosition(StatefulModeSDecoder<?> decoder) throws Exception {
        SurfacePositionV3Msg position = (SurfacePositionV3Msg) decoder.decode(surfacePosition(), T);
        return position.getNICEncoded();
    }

    /**
     * The synthetic messages of these tests carry no valid parity, so the parity check is disabled.
     */
    private static StatefulModeSDecoder<?> newDecoder() {
        return StatefulModeSDecoder.builder().checkParity(false).build();
    }

    @Test
    void supplementCReachesTheFollowingPosition() throws Exception {
        StatefulModeSDecoder<?> withC = newDecoder();
        withC.decode(surfaceStatus(true), T);

        StatefulModeSDecoder<?> withoutC = newDecoder();
        withoutC.decode(surfaceStatus(false), T);

        assertNotEquals(nicOfFollowingPosition(withoutC), nicOfFollowingPosition(withC),
                "supplement C makes a difference at format type code 8");
    }

    /**
     * An airborne status arriving between a surface status and a position must not clear what the surface one
     * set: its capability class carries no supplement C.
     */
    @Test
    void aLayoutWithoutSupplementCLeavesItAlone() throws Exception {
        StatefulModeSDecoder<?> reference = newDecoder();
        reference.decode(surfaceStatus(true), T);
        byte withC = nicOfFollowingPosition(reference);

        StatefulModeSDecoder<?> decoder = newDecoder();
        decoder.decode(surfaceStatus(true), T);
        decoder.decode(airborneStatus(), T);
        assertEquals(withC, nicOfFollowingPosition(decoder), "airborne status must not clear supplement C");
    }
}
