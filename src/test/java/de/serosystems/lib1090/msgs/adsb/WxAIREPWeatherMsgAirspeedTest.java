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

import de.serosystems.lib1090.msgs.squitter.AirspeedMsg;
import de.serosystems.lib1090.msgs.squitter.WxAIREPWeatherMsg;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The airspeed of the Wx AIREP weather state (subtype 1) and alternate weather state (subtype 2) messages, which
 * both carry the airspeed type in ME bit 45 and the airspeed in ME bits 46-55, as ADS-B and as ADS-R.
 */
class WxAIREPWeatherMsgAirspeedTest {

    /**
     * A Wx AIREP message (TYPE Code 26) of the given subtype with the given airspeed type and code, all other
     * fields zero, as ADS-B (DF=17) or ADS-R (DF=18, CF=6).
     */
    private static String message(int subtype, boolean trueAirspeed, int airspeedCode, boolean adsr) {
        long me = 26L << 51 | (long) subtype << 49 | (trueAirspeed ? 1L : 0L) << 11 | (long) airspeedCode << 1;
        return (adsr ? "96" : "8D") + "4840D6" + String.format("%014X", me) + "000000";
    }

    private static WxAIREPWeatherMsg create(int subtype, boolean trueAirspeed, int airspeedCode, boolean adsr)
            throws Exception {
        String message = message(subtype, trueAirspeed, airspeedCode, adsr);
        if (subtype == 1)
            return adsr
                    ? new de.serosystems.lib1090.msgs.adsr.WxAIREPWeatherStateMsg(message)
                    : new WxAIREPWeatherStateMsg(message);
        return adsr
                ? new de.serosystems.lib1090.msgs.adsr.WxAIREPAlternateWeatherStateMsg(message)
                : new WxAIREPAlternateWeatherStateMsg(message);
    }

    /**
     * Runs the check for both subtypes, as ADS-B and as ADS-R.
     */
    private interface Check {
        void accept(int subtype, boolean adsr) throws Exception;
    }

    private static void forEachMessage(Check check) throws Exception {
        for (int subtype = 1; subtype <= 2; subtype++)
            for (boolean adsr : new boolean[]{false, true})
                check.accept(subtype, adsr);
    }

    @Test
    void noAirspeed() throws Exception {
        forEachMessage((subtype, adsr) -> {
            AirspeedMsg msg = create(subtype, true, 0, adsr);
            assertFalse(msg.hasAirspeed());
            assertNull(msg.getAirspeed());
            assertFalse(msg.isAirspeedSaturated());
        });
    }

    /**
     * Code N stands for N - 1 kt.
     */
    @Test
    void airspeed() throws Exception {
        forEachMessage((subtype, adsr) -> {
            AirspeedMsg lowest = create(subtype, false, 1, adsr);
            assertTrue(lowest.hasAirspeed());
            assertEquals(1, lowest.getAirspeedEncoded());
            assertEquals(Integer.valueOf(0), lowest.getAirspeed());
            assertFalse(lowest.isAirspeedSaturated());

            AirspeedMsg highestBelowTop = create(subtype, false, 1022, adsr);
            assertEquals(Integer.valueOf(1021), highestBelowTop.getAirspeed());
            assertFalse(highestBelowTop.isAirspeedSaturated());
        });
    }

    /**
     * The top code has no upper end, so the airspeed it gives is only a lower bound.
     */
    @Test
    void topCodeIsSaturated() throws Exception {
        forEachMessage((subtype, adsr) -> {
            AirspeedMsg msg = create(subtype, true, 1023, adsr);
            assertEquals(1023, msg.getAirspeedEncoded());
            assertEquals(Integer.valueOf(1022), msg.getAirspeed());
            assertTrue(msg.isAirspeedSaturated());
        });
    }

    /**
     * The airspeed type, ME bit 45, set for true airspeed, and independent of the airspeed itself.
     */
    @Test
    void airspeedType() throws Exception {
        forEachMessage((subtype, adsr) -> {
            assertTrue(create(subtype, true, 250, adsr).isTrueAirspeed());
            assertFalse(create(subtype, false, 250, adsr).isTrueAirspeed());
            // the type bit alone makes no airspeed, and the airspeed sets no type
            assertFalse(create(subtype, true, 0, adsr).hasAirspeed());
            assertFalse(create(subtype, false, 1023, adsr).isTrueAirspeed());
            assertEquals(Integer.valueOf(249), create(subtype, true, 250, adsr).getAirspeed());
        });
    }
}
