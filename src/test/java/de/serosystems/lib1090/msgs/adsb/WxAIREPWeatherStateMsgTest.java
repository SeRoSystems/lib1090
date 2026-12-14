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

import de.serosystems.lib1090.decoding.Bound;
import de.serosystems.lib1090.decoding.Interval;
import de.serosystems.lib1090.decoding.WxAIREP;
import de.serosystems.lib1090.msgs.squitter.WxAIREPWeatherMsg;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WxAIREPWeatherStateMsgTest {

    /**
     * A Wx AIREP weather state message (TYPE Code 26, subtype 1) with the given wind speed code in ME 16-23, as
     * ADS-B (DF=17) or ADS-R (DF=18, CF=6).
     */
    private static String message(int windSpeedCode, boolean adsr) {
        long me = 26L << 51 | 1L << 49 | (long) windSpeedCode << 33;
        return (adsr ? "96" : "8D") + "4840D6" + String.format("%014X", me) + "000000";
    }

    private static Interval adsb(int code) throws Exception {
        return new WxAIREPWeatherStateMsg(message(code, false)).getWindSpeed();
    }

    private static Interval adsr(int code) throws Exception {
        return new de.serosystems.lib1090.msgs.adsr.WxAIREPWeatherStateMsg(message(code, true)).getWindSpeed();
    }

    /**
     * ED-102B TABLE 2-88: code N is N - 1 up to N kt, code 255 any wind speed of 254 kt or more.
     */
    @Test
    void windSpeedCodesAreIntervals() throws Exception {
        assertNull(adsb(0));
        assertNull(adsr(0));
        assertFalse(new WxAIREPWeatherStateMsg(message(0, false)).hasWindSpeed());
        for (boolean isADSR : new boolean[]{false, true}) {
            assertEquals(Interval.of(Bound.AT_LEAST, 0, Bound.BELOW, 1), isADSR ? adsr(1) : adsb(1));
            assertEquals(Interval.of(Bound.AT_LEAST, 99, Bound.BELOW, 100), isADSR ? adsr(100) : adsb(100));
            assertEquals(Interval.of(Bound.AT_LEAST, 253, Bound.BELOW, 254), isADSR ? adsr(254) : adsb(254));
            assertEquals(Interval.of(Bound.AT_LEAST, 254, Bound.NONE, Double.NaN), isADSR ? adsr(255) : adsb(255));
        }
    }

    /**
     * A Wx AIREP weather state (subtype 1) or alternate weather state (subtype 2) message with the given air
     * temperature code in ME 37-44, as ADS-B or ADS-R.
     */
    private static WxAIREPWeatherMsg airTemperatureMessage(int subtype, int code, boolean adsr) throws Exception {
        long me = 26L << 51 | (long) subtype << 49 | (long) code << 12;
        String message = (adsr ? "96" : "8D") + "4840D6" + String.format("%014X", me) + "000000";
        if (subtype == 1)
            return adsr
                    ? new de.serosystems.lib1090.msgs.adsr.WxAIREPWeatherStateMsg(message)
                    : new WxAIREPWeatherStateMsg(message);
        return adsr
                ? new de.serosystems.lib1090.msgs.adsr.WxAIREPAlternateWeatherStateMsg(message)
                : new WxAIREPAlternateWeatherStateMsg(message);
    }

    /**
     * ED-102B TABLE 2-91, for both subtypes that carry it: code 1 is any temperature below -76.5 °C, code N from 2
     * to 254 the 0.5 °C from N * 0.5 - 77.5 °C on, code 255 any of 50 °C or more.
     */
    @Test
    void airTemperatureCodesAreIntervals() throws Exception {
        for (int subtype = 1; subtype <= 2; subtype++) {
            for (boolean adsr : new boolean[]{false, true}) {
                String name = "subtype " + subtype + (adsr ? ", ADS-R" : ", ADS-B");
                assertFalse(airTemperatureMessage(subtype, 0, adsr).hasAirTemperature(), name);
                assertNull(airTemperatureMessage(subtype, 0, adsr).getAirTemperature(), name);
                assertEquals(Interval.of(Bound.NONE, Double.NaN, Bound.BELOW, -76.5),
                        airTemperatureMessage(subtype, 1, adsr).getAirTemperature(), name);
                assertEquals(Interval.of(Bound.AT_LEAST, -76.5, Bound.BELOW, -76),
                        airTemperatureMessage(subtype, 2, adsr).getAirTemperature(), name);
                assertEquals(Interval.of(Bound.AT_LEAST, 0, Bound.BELOW, 0.5),
                        airTemperatureMessage(subtype, 155, adsr).getAirTemperature(), name);
                assertEquals(Interval.of(Bound.AT_LEAST, 49.5, Bound.BELOW, 50),
                        airTemperatureMessage(subtype, 254, adsr).getAirTemperature(), name);
                assertEquals(Interval.of(Bound.AT_LEAST, 50, Bound.NONE, Double.NaN),
                        airTemperatureMessage(subtype, 255, adsr).getAirTemperature(), name);
            }
        }
        // the intervals leave no gap: each code ends exactly where the next one starts
        for (int code = 1; code < 255; code++)
            assertEquals(WxAIREP.airTemperature(code).getUpper(), WxAIREP.airTemperature(code + 1).getLower(),
                    "code " + code);
    }
}
