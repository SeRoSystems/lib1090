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

package de.serosystems.lib1090.decoding.pirep;

import de.serosystems.lib1090.decoding.Bound;
import de.serosystems.lib1090.decoding.Interval;
import org.junit.jupiter.api.Test;

import java.util.function.IntFunction;
import java.util.function.ToIntFunction;

import static org.junit.jupiter.api.Assertions.*;

class WxPIREPTest {

    private static Interval of(Bound lowerBound, double lower, Bound upperBound, double upper) {
        return Interval.of(lowerBound, lower, upperBound, upper);
    }

    /**
     * Each code from {@code first} to {@code last} - 1 ends where the next one starts.
     */
    private static void assertContiguous(IntFunction<Interval> decode, int first, int last) {
        for (int code = first; code < last; code++)
            assertEquals(decode.apply(code).getUpper(), decode.apply(code + 1).getLower(), "code " + code);
    }

    /**
     * ED-102B TABLE 2-108: code N is N - 1 to N minutes.
     */
    @Test
    void pirepTime() {
        assertNull(WxPIREP.pirepTime(0));
        assertEquals(of(Bound.AT_LEAST, 0, Bound.BELOW, 1), WxPIREP.pirepTime(1));
        assertEquals(of(Bound.AT_LEAST, 30, Bound.BELOW, 31), WxPIREP.pirepTime(31));
        assertContiguous(WxPIREP::pirepTime, 1, 31);
    }

    /**
     * ED-102B TABLE 2-109.
     */
    @Test
    void flightVisibility() {
        assertNull(WxPIREP.flightVisibility(0));
        assertEquals(of(Bound.AT_LEAST, 0, Bound.BELOW, 1), WxPIREP.flightVisibility(1));
        assertEquals(of(Bound.AT_LEAST, 1, Bound.BELOW, 3), WxPIREP.flightVisibility(2));
        assertEquals(of(Bound.AT_LEAST, 20, Bound.BELOW, 40), WxPIREP.flightVisibility(6));
        assertEquals(of(Bound.AT_LEAST, 40, Bound.NONE, Double.NaN), WxPIREP.flightVisibility(7));
        assertContiguous(WxPIREP::flightVisibility, 1, 6);
    }

    /**
     * ED-102B TABLE 2-111: 500 ft steps up to 18,000 ft, 1,000 ft steps above.
     */
    @Test
    void layerHeight() {
        assertNull(WxPIREP.layerHeight(0));
        assertEquals(of(Bound.NONE, Double.NaN, Bound.BELOW, 500), WxPIREP.layerHeight(1));
        assertEquals(of(Bound.AT_LEAST, 500, Bound.BELOW, 1000), WxPIREP.layerHeight(2));
        assertEquals(of(Bound.AT_LEAST, 1000, Bound.BELOW, 1500), WxPIREP.layerHeight(3));
        assertEquals(of(Bound.AT_LEAST, 17000, Bound.BELOW, 17500), WxPIREP.layerHeight(35));
        assertEquals(of(Bound.AT_LEAST, 17500, Bound.BELOW, 18000), WxPIREP.layerHeight(36));
        assertEquals(of(Bound.AT_LEAST, 18000, Bound.BELOW, 19000), WxPIREP.layerHeight(37));
        assertEquals(of(Bound.AT_LEAST, 20000, Bound.BELOW, 21000), WxPIREP.layerHeight(39));
        assertEquals(of(Bound.AT_LEAST, 43000, Bound.BELOW, 44000), WxPIREP.layerHeight(62));
        assertEquals(of(Bound.AT_LEAST, 44000, Bound.NONE, Double.NaN), WxPIREP.layerHeight(63));
        assertContiguous(WxPIREP::layerHeight, 1, 63);
    }

    /**
     * ED-102B TABLE 2-112: code 1 is "In Layer", then 500 ft steps up to 10,000 ft and 1,000 ft steps above.
     */
    @Test
    void layerThickness() {
        assertNull(WxPIREP.layerThickness(0));
        assertNull(WxPIREP.layerThickness(1));
        assertTrue(WxPIREP.isInLayer(1));
        assertFalse(WxPIREP.isInLayer(0));
        assertFalse(WxPIREP.isInLayer(2));
        assertEquals(of(Bound.AT_LEAST, 0, Bound.BELOW, 500), WxPIREP.layerThickness(2));
        assertEquals(of(Bound.AT_LEAST, 500, Bound.BELOW, 1000), WxPIREP.layerThickness(3));
        assertEquals(of(Bound.AT_LEAST, 1000, Bound.BELOW, 1500), WxPIREP.layerThickness(4));
        assertEquals(of(Bound.AT_LEAST, 9000, Bound.BELOW, 9500), WxPIREP.layerThickness(20));
        assertEquals(of(Bound.AT_LEAST, 9500, Bound.BELOW, 10000), WxPIREP.layerThickness(21));
        assertEquals(of(Bound.AT_LEAST, 10000, Bound.BELOW, 11000), WxPIREP.layerThickness(22));
        assertEquals(of(Bound.AT_LEAST, 12000, Bound.BELOW, 13000), WxPIREP.layerThickness(24));
        assertEquals(of(Bound.AT_LEAST, 18000, Bound.BELOW, 19000), WxPIREP.layerThickness(30));
        assertEquals(of(Bound.AT_LEAST, 19000, Bound.NONE, Double.NaN), WxPIREP.layerThickness(31));
        assertContiguous(WxPIREP::layerThickness, 2, 31);
    }

    /**
     * ED-102B TABLE 2-115: whole degrees, code 77 is 0 °C.
     */
    @Test
    void airTemperature() {
        assertNull(WxPIREP.airTemperature(0));
        assertEquals(of(Bound.NONE, Double.NaN, Bound.AT_MOST, -76), WxPIREP.airTemperature(1));
        assertEquals(of(Bound.AT_LEAST, -75, Bound.AT_MOST, -75), WxPIREP.airTemperature(2));
        assertEquals(of(Bound.AT_LEAST, -1, Bound.AT_MOST, -1), WxPIREP.airTemperature(76));
        assertEquals(of(Bound.AT_LEAST, 0, Bound.AT_MOST, 0), WxPIREP.airTemperature(77));
        assertEquals(of(Bound.AT_LEAST, 49, Bound.AT_MOST, 49), WxPIREP.airTemperature(126));
        assertEquals(of(Bound.AT_LEAST, 50, Bound.NONE, Double.NaN), WxPIREP.airTemperature(127));
    }

    /**
     * ED-102B TABLE 2-116: 10 degree sectors, (005, 015] for code 1, the one around north (355, 005] for code 36.
     */
    @Test
    void windDirection() {
        assertNull(WxPIREP.windDirection(0));
        assertEquals(of(Bound.MORE_THAN, 5, Bound.AT_MOST, 15), WxPIREP.windDirection(1));
        assertEquals(of(Bound.MORE_THAN, 345, Bound.AT_MOST, 355), WxPIREP.windDirection(35));
        assertEquals(of(Bound.MORE_THAN, 355, Bound.AT_MOST, 365), WxPIREP.windDirection(36));
        for (int code = 37; code < 64; code++)
            assertNull(WxPIREP.windDirection(code), "reserved code " + code);
        assertContiguous(WxPIREP::windDirection, 1, 36);
    }

    /**
     * ED-102B TABLE 2-88.
     */
    @Test
    void windSpeed() {
        assertNull(WxPIREP.windSpeed(0));
        assertEquals(of(Bound.AT_LEAST, 0, Bound.BELOW, 1), WxPIREP.windSpeed(1));
        assertEquals(of(Bound.AT_LEAST, 253, Bound.BELOW, 254), WxPIREP.windSpeed(254));
        assertEquals(of(Bound.AT_LEAST, 254, Bound.NONE, Double.NaN), WxPIREP.windSpeed(255));
        assertContiguous(WxPIREP::windSpeed, 1, 255);
    }

    /**
     * ED-102B TABLE 2-121: losses are negative, gains positive, code 8 is either below 10 kt.
     */
    @Test
    void airspeedChange() {
        assertNull(WxPIREP.airspeedChange(0));
        assertEquals(of(Bound.NONE, Double.NaN, Bound.AT_MOST, -40), WxPIREP.airspeedChange(1));
        assertEquals(of(Bound.MORE_THAN, -40, Bound.AT_MOST, -35), WxPIREP.airspeedChange(2));
        assertEquals(of(Bound.MORE_THAN, -15, Bound.AT_MOST, -10), WxPIREP.airspeedChange(7));
        assertEquals(of(Bound.MORE_THAN, -10, Bound.BELOW, 10), WxPIREP.airspeedChange(8));
        assertEquals(of(Bound.AT_LEAST, 10, Bound.BELOW, 15), WxPIREP.airspeedChange(9));
        assertEquals(of(Bound.AT_LEAST, 35, Bound.BELOW, 40), WxPIREP.airspeedChange(14));
        assertEquals(of(Bound.AT_LEAST, 40, Bound.NONE, Double.NaN), WxPIREP.airspeedChange(15));
        assertContiguous(WxPIREP::airspeedChange, 1, 15);
        for (int code = 1; code < 8; code++)
            assertEquals(WxPIREP.airspeedChange(16 - code).negated(), WxPIREP.airspeedChange(code), "code " + code);
    }

    /**
     * ED-102B TABLE 2-122.
     */
    @Test
    void windShearHeight() {
        assertNull(WxPIREP.windShearHeight(0));
        assertEquals(of(Bound.MORE_THAN, 0, Bound.AT_MOST, 200), WxPIREP.windShearHeight(1));
        assertEquals(of(Bound.MORE_THAN, 200, Bound.AT_MOST, 500), WxPIREP.windShearHeight(2));
        assertEquals(of(Bound.MORE_THAN, 1100, Bound.AT_MOST, 1400), WxPIREP.windShearHeight(5));
        assertEquals(of(Bound.MORE_THAN, 1700, Bound.AT_MOST, 2000), WxPIREP.windShearHeight(7));
        assertContiguous(WxPIREP::windShearHeight, 1, 7);
    }

    /**
     * ED-102B TABLE 2-124: runways 1 to 36, 37 to 62 reserved, 63 "Withdraw Last".
     */
    @Test
    void runwayNumber() {
        assertNull(WxPIREP.runwayNumber(0));
        assertEquals(1, WxPIREP.runwayNumber(1));
        assertEquals(36, WxPIREP.runwayNumber(36));
        assertNull(WxPIREP.runwayNumber(37));
        assertNull(WxPIREP.runwayNumber(62));
        assertNull(WxPIREP.runwayNumber(63));
        assertTrue(WxPIREP.isWithdrawLast(63));
        assertFalse(WxPIREP.isWithdrawLast(36));
    }

    /**
     * Every enum has one constant per value its subfield can carry, in the order of the codes.
     */
    @Test
    void enumsCoverEveryCodeInOrder() {
        assertCovers(FlightWeather.values(), 7, FlightWeather::getEncoded);
        assertCovers(Icing.values(), 5, Icing::getEncoded);
        assertCovers(LayerHeightType.values(), 4, LayerHeightType::getEncoded);
        assertCovers(LayerCoverage.values(), 4, LayerCoverage::getEncoded);
        assertCovers(TurbulenceDuration.values(), 2, TurbulenceDuration::getEncoded);
        assertCovers(TurbulenceIntensity.values(), 3, TurbulenceIntensity::getEncoded);
        assertCovers(TurbulenceLocation.values(), 2, TurbulenceLocation::getEncoded);
        assertCovers(TurbulenceType.values(), 2, TurbulenceType::getEncoded);
        assertCovers(BrakingAction.values(), 3, BrakingAction::getEncoded);
        assertCovers(RunwayPosition.values(), 2, RunwayPosition::getEncoded);
        assertCovers(VicinityDirection.values(), 2, VicinityDirection::getEncoded);

        assertThrows(IllegalArgumentException.class, () -> FlightWeather.forEncoded(128));
        assertThrows(IllegalArgumentException.class, () -> RunwayPosition.forEncoded(-1));
    }

    private static <E extends Enum<E>> void assertCovers(E[] values, int bits, ToIntFunction<E> encoded) {
        assertEquals(1 << bits, values.length, values[0].getDeclaringClass().getSimpleName());
        for (E e : values)
            assertEquals(e.ordinal(), encoded.applyAsInt(e), e.toString());
    }

    /**
     * ED-102B TABLE 2-110 spot checks, and which conditions carry the vicinity modifier.
     */
    @Test
    void flightWeather() {
        assertEquals(FlightWeather.INVALID_OR_NO_DATA, FlightWeather.forEncoded(0));
        assertEquals(FlightWeather.MIST, FlightWeather.forEncoded(1));
        assertEquals(FlightWeather.FREEZING_FOG, FlightWeather.forEncoded(33));
        assertEquals(FlightWeather.HEAVY_RAIN, FlightWeather.forEncoded(64));
        assertEquals(FlightWeather.VOLCANIC_ASH_SULFUROUS_ODOR, FlightWeather.forEncoded(99));
        assertEquals(FlightWeather.LIGHTNING_VICINITY, FlightWeather.forEncoded(116));
        assertEquals(FlightWeather.RESERVED_117, FlightWeather.forEncoded(117));

        assertTrue(FlightWeather.DUST_WHIRLS_VICINITY.isVicinity());
        assertTrue(FlightWeather.VIRGA_VICINITY.isVicinity());
        assertFalse(FlightWeather.LIGHTNING.isVicinity());
        assertFalse(FlightWeather.INVALID_OR_NO_DATA.isVicinity());
        assertFalse(FlightWeather.RESERVED_127.isVicinity());
    }
}
