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

import de.serosystems.lib1090.decoding.pirep.*;
import de.serosystems.lib1090.exceptions.BadFormatException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WxPIREPMsgTest {

    /**
     * An ADS-B Wx PIREP message (TYPE Code 27) of the given subtype, ME bits 6-8, with the given bits in ME bits 9-56.
     */
    private static String message(int subtype, long fields) {
        return message(27, subtype, fields);
    }

    private static String message(int typeCode, int subtype, long fields) {
        long me = (long) typeCode << 51 | (long) subtype << 48 | fields;
        return "8D4840D6" + String.format("%014X", me) + "000000";
    }

    /**
     * @return {@code value} placed in ME bits {@code from} to {@code to}
     */
    private static long at(int from, int to, long value) {
        assertTrue(value < 1L << (to - from + 1));
        return value << (56 - to);
    }

    /**
     * ED-102B Figure 2-24: each subfield is read from its own bits.
     */
    @Test
    void flightWeatherLayout() throws Exception {
        WxPIREPFlightWeatherMsg msg = new WxPIREPFlightWeatherMsg(message(0,
                at(9, 13, 17) | at(14, 16, 5) | at(17, 23, 99) | at(24, 30, 116) | at(31, 37, 33)
                        | at(38, 43, 37) | at(44, 48, 1) | at(49, 52, 8) | at(53, 56, 13)));
        assertEquals(0, msg.getMessageSubtype());
        assertEquals(17, msg.getPIREPTimeEncoded());
        assertEquals(WxPIREP.pirepTime(17), msg.getPIREPTime());
        assertEquals(5, msg.getFlightVisibilityEncoded());
        assertEquals(WxPIREP.flightVisibility(5), msg.getFlightVisibility());
        assertEquals(FlightWeather.VOLCANIC_ASH_SULFUROUS_ODOR, msg.getFlightWeather1());
        assertEquals(FlightWeather.LIGHTNING_VICINITY, msg.getFlightWeather2());
        assertEquals(FlightWeather.FREEZING_FOG, msg.getFlightWeather3());

        Layer layer = msg.getLayer();
        assertEquals(new Layer((byte) 37, (byte) 1, (byte) 8, (byte) 13), layer);
        assertEquals(WxPIREP.layerHeight(37), layer.getHeight());
        assertTrue(layer.isInLayer());
        assertFalse(layer.hasThickness());
        assertNull(layer.getThickness());
        assertEquals(LayerHeightType.CLOUD_TOP, layer.getHeightType());
        assertEquals(LayerCoverage.SCATTERED_ABOVE, layer.getCoverage());
    }

    /**
     * ED-102B Figure 2-25: each subfield is read from its own bits.
     */
    @Test
    void tempWindTurbulenceLayout() throws Exception {
        WxPIREPTempWindTurbulenceMsg msg = new WxPIREPTempWindTurbulenceMsg(message(1,
                at(9, 15, 60) | at(16, 16, 1) | at(17, 22, 27) | at(23, 30, 201) | at(31, 32, 2)
                        | at(33, 35, 4) | at(36, 37, 3) | at(38, 43, 12) | at(44, 48, 22) | at(49, 52, 3)
                        | at(53, 56, 5)));
        assertEquals(1, msg.getMessageSubtype());
        assertEquals(WxPIREP.airTemperature(60), msg.getAirTemperature());
        assertEquals(-17, msg.getAirTemperature().getLower());
        assertTrue(msg.isStaticAirTemperature());
        assertTrue(msg.hasWindDirection());
        assertEquals(WxPIREP.windDirection(27), msg.getWindDirection());
        assertEquals(201, msg.getWindSpeedEncoded());
        assertEquals(WxPIREP.windSpeed(201), msg.getWindSpeed());
        assertEquals(TurbulenceDuration.INTERMITTENT, msg.getTurbulenceDuration());
        assertEquals(TurbulenceIntensity.SEVERE, msg.getTurbulenceIntensity());
        assertEquals(TurbulenceLocation.NEAR_CLOUD, msg.getTurbulenceLocation());

        Layer layer = msg.getLayer();
        assertEquals(new Layer((byte) 12, (byte) 22, (byte) 3, (byte) 5), layer);
        assertEquals(WxPIREP.layerThickness(22), layer.getThickness());
        assertEquals(LayerHeightType.TURBULENCE_BASE, layer.getHeightType());
        assertEquals(LayerCoverage.OVERCAST, layer.getCoverage());

        // the reserved wind directions are no direction
        assertFalse(new WxPIREPTempWindTurbulenceMsg(message(1, at(17, 22, 37))).hasWindDirection());
        assertFalse(new WxPIREPTempWindTurbulenceMsg(message(1, at(17, 22, 37))).isStaticAirTemperature());
    }

    /**
     * ED-102B Figure 2-26: each subfield is read from its own bits, Layer 'C' among them, which sits elsewhere than
     * the layers of the other subtypes.
     */
    @Test
    void hazardousWeatherLayout() throws Exception {
        WxPIREPHazardousWeatherMsg msg = new WxPIREPHazardousWeatherMsg(message(2,
                at(9, 13, 23) | at(14, 17, 3) | at(18, 20, 6) | at(21, 23, 5) | at(24, 29, 27) | at(30, 31, 1)
                        | at(32, 37, 63) | at(38, 42, 31) | at(43, 46, 15) | at(47, 50, 9) | at(51, 52, 2)
                        | at(53, 54, 3) | at(55, 56, 2)));
        assertEquals(2, msg.getMessageSubtype());
        assertEquals(Icing.MIXED_PHASE_OR_ICE_CRYSTAL, msg.getIcing());
        assertEquals(WxPIREP.airspeedChange(3), msg.getAirspeedChange());
        assertEquals(WxPIREP.windShearHeight(6), msg.getWindShearHeight());
        assertEquals(BrakingAction.MEDIUM_POOR, msg.getBrakingAction());
        assertEquals(27, msg.getRunwayNumber());
        assertTrue(msg.hasRunwayNumber());
        assertFalse(msg.isWithdrawLast());
        assertEquals(RunwayPosition.LEFT, msg.getRunwayPosition());
        assertEquals(VicinityDirection.EAST, msg.getFlightWeather1VicinityDirection());
        assertEquals(VicinityDirection.WEST, msg.getFlightWeather2VicinityDirection());
        assertEquals(TurbulenceType.MOUNTAIN_WAVE, msg.getTurbulenceType());

        Layer layer = msg.getLayer();
        assertEquals(new Layer((byte) 63, (byte) 31, (byte) 15, (byte) 9), layer);
        assertEquals(LayerHeightType.WAKE_OR_MOUNTAIN_WAVE_ENCOUNTER_TOP, layer.getHeightType());
        assertEquals(LayerCoverage.BROKEN_BELOW, layer.getCoverage());

        WxPIREPHazardousWeatherMsg withdraw = new WxPIREPHazardousWeatherMsg(message(2, at(24, 29, 63)));
        assertTrue(withdraw.isWithdrawLast());
        assertFalse(withdraw.hasRunwayNumber());
        assertNull(withdraw.getRunwayNumber());
    }

    /**
     * A message with all subfields ZERO reports no data anywhere.
     */
    @Test
    void allZerosIsNoData() throws Exception {
        WxPIREPFlightWeatherMsg flightWeather = new WxPIREPFlightWeatherMsg(message(0, 0));
        assertFalse(flightWeather.hasPIREPTime());
        assertNull(flightWeather.getPIREPTime());
        assertFalse(flightWeather.hasFlightVisibility());
        assertEquals(FlightWeather.INVALID_OR_NO_DATA, flightWeather.getFlightWeather1());
        assertFalse(flightWeather.getLayer().hasHeight());
        assertFalse(flightWeather.getLayer().hasThickness());
        assertFalse(flightWeather.getLayer().isInLayer());
        assertEquals(LayerHeightType.INVALID_OR_NO_DATA, flightWeather.getLayer().getHeightType());
        assertEquals(LayerCoverage.INVALID_OR_NO_DATA, flightWeather.getLayer().getCoverage());

        WxPIREPTempWindTurbulenceMsg tempWind = new WxPIREPTempWindTurbulenceMsg(message(1, 0));
        assertFalse(tempWind.hasAirTemperature());
        assertNull(tempWind.getAirTemperature());
        assertFalse(tempWind.hasWindDirection());
        assertFalse(tempWind.hasWindSpeed());
        assertEquals(TurbulenceIntensity.INVALID_OR_NO_DATA, tempWind.getTurbulenceIntensity());

        WxPIREPHazardousWeatherMsg hazardous = new WxPIREPHazardousWeatherMsg(message(2, 0));
        assertEquals(Icing.INVALID_OR_NO_DATA, hazardous.getIcing());
        assertFalse(hazardous.hasAirspeedChange());
        assertFalse(hazardous.hasWindShearHeight());
        assertFalse(hazardous.hasRunwayNumber());
        assertEquals(BrakingAction.INVALID_OR_NO_DATA, hazardous.getBrakingAction());
        assertEquals(TurbulenceType.INVALID_OR_NO_DATA, hazardous.getTurbulenceType());
    }

    /**
     * Each class accepts TYPE Code 27 with its own subtype only.
     */
    @Test
    void rejectsOtherTypeCodesAndSubtypes() {
        assertThrows(BadFormatException.class, () -> new WxPIREPFlightWeatherMsg(message(1, 0)));
        assertThrows(BadFormatException.class, () -> new WxPIREPTempWindTurbulenceMsg(message(2, 0)));
        assertThrows(BadFormatException.class, () -> new WxPIREPHazardousWeatherMsg(message(0, 0)));
        assertThrows(BadFormatException.class, () -> new WxPIREPFlightWeatherMsg(message(26, 0, 0)));
        // the subtype is three bits wide: subtype 4 is not subtype 0
        assertThrows(BadFormatException.class, () -> new WxPIREPFlightWeatherMsg(message(4, 0)));
    }
}
