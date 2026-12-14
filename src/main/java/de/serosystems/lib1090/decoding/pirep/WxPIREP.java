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

import de.serosystems.lib1090.decoding.BitReader;
import de.serosystems.lib1090.decoding.Bound;
import de.serosystems.lib1090.decoding.Interval;
import de.serosystems.lib1090.decoding.WxAIREP;
import de.serosystems.lib1090.exceptions.BadFormatException;

/**
 * Decoding of the subfields of the ADS-B Wx PIREP messages, TYPE Code 27, ED-102B §2.2.3.2.8.2, that stand for a
 * number or a range of numbers. Each method takes the encoded subfield and returns {@code null} for code 0, "NO or
 * INVALID data", and for the codes the standard reserves.
 * <p>
 * The tables state a range per code, each with its own choice of included end; the methods return it as an
 * {@link Interval} with both ends and bounds as tabulated.
 */
public final class WxPIREP {

    private WxPIREP() {
    }

    /**
     * Validate that a message is the Wx PIREP message of the given subtype, ME bits 6-8.
     *
     * @param formatTypeCode the message's format type code
     * @param br             bit reader over the 7-byte ME field
     * @param subtype        the expected subtype: 0 flight weather, 1 temp, wind &amp; turbulence, 2 hazardous weather
     * @param name           the subtype's name, for the exception text
     * @throws BadFormatException if the TYPE Code is not 27 or the subtype not the expected one
     */
    public static void validateFormat(byte formatTypeCode, BitReader br, int subtype, String name)
            throws BadFormatException {
        if (formatTypeCode != 27)
            throw new BadFormatException("Wx PIREP messages must have typecode 27");
        if (br.readByte(6, 8) != subtype)
            throw new BadFormatException("Wx PIREP " + name + " message must have subtype " + subtype);
    }

    /**
     * The "PIREP Time", ED-102B §2.2.3.2.8.2.3.2 TABLE 2-108: how long before the current time the aircraft
     * encountered the conditions the pilot described. Code N stands for N - 1 to N minutes.
     *
     * @param encoded the raw 5-bit field
     * @return the interval of the elapsed time in minutes, or {@code null} if unavailable
     */
    public static Interval pirepTime(int encoded) {
        if (encoded == 0) return null;
        return Interval.of(Bound.AT_LEAST, encoded - 1, Bound.BELOW, encoded);
    }

    /**
     * The "Flight Visibility", ED-102B §2.2.3.2.8.2.3.3 TABLE 2-109.
     *
     * @param encoded the raw 3-bit field
     * @return the interval of the in-flight visibility in statute miles, or {@code null} if unavailable
     */
    public static Interval flightVisibility(int encoded) {
        switch (encoded) {
            case 1:
                return Interval.of(Bound.AT_LEAST, 0, Bound.BELOW, 1);
            case 2:
                return Interval.of(Bound.AT_LEAST, 1, Bound.BELOW, 3);
            case 3:
                return Interval.of(Bound.AT_LEAST, 3, Bound.BELOW, 5);
            case 4:
                return Interval.of(Bound.AT_LEAST, 5, Bound.BELOW, 10);
            case 5:
                return Interval.of(Bound.AT_LEAST, 10, Bound.BELOW, 20);
            case 6:
                return Interval.of(Bound.AT_LEAST, 20, Bound.BELOW, 40);
            case 7:
                return Interval.of(Bound.AT_LEAST, 40, Bound.NONE, Double.NaN);
            default:
                return null;
        }
    }

    /**
     * The "Layer Height", ED-102B §2.2.3.2.8.2.3.7 TABLE 2-111: steps of 500 ft up to 18,000 ft (code 36), of
     * 1,000 ft above. Code 1 is any height below 500 ft, code 63 any of 44,000 ft or more.
     *
     * @param encoded the raw 6-bit field
     * @return the interval of the layer height in feet above mean sea level, or {@code null} if unavailable
     */
    public static Interval layerHeight(int encoded) {
        if (encoded == 0) return null;
        if (encoded == 1) return Interval.of(Bound.NONE, Double.NaN, Bound.BELOW, 500);
        if (encoded <= 36) return Interval.of(Bound.AT_LEAST, (encoded - 1) * 500, Bound.BELOW, encoded * 500);
        if (encoded <= 62)
            return Interval.of(Bound.AT_LEAST, 18000 + (encoded - 37) * 1000, Bound.BELOW, 19000 + (encoded - 37) * 1000);
        return Interval.of(Bound.AT_LEAST, 44000, Bound.NONE, Double.NaN);
    }

    /**
     * The "Layer Thickness", ED-102B §2.2.3.2.8.2.3.8 TABLE 2-112: steps of 500 ft up to 10,000 ft (code 21), of
     * 1,000 ft above. Code 1 is "In Layer", which states no thickness, see {@link #isInLayer(int)}. Code 2 is any
     * thickness below 500 ft, code 31 any of 19,000 ft or more.
     *
     * @param encoded the raw 5-bit field
     * @return the interval of the layer thickness in feet, or {@code null} if unavailable or "In Layer"
     */
    public static Interval layerThickness(int encoded) {
        if (encoded <= 1) return null;
        if (encoded == 2) return Interval.of(Bound.AT_LEAST, 0, Bound.BELOW, 500);
        if (encoded <= 21) return Interval.of(Bound.AT_LEAST, (encoded - 2) * 500, Bound.BELOW, (encoded - 1) * 500);
        if (encoded <= 30)
            return Interval.of(Bound.AT_LEAST, 10000 + (encoded - 22) * 1000, Bound.BELOW, 11000 + (encoded - 22) * 1000);
        return Interval.of(Bound.AT_LEAST, 19000, Bound.NONE, Double.NaN);
    }

    /**
     * @param encoded the raw 5-bit layer thickness field
     * @return true for code 1, "In Layer", ED-102B §2.2.3.2.8.2.3.8 TABLE 2-112
     */
    public static boolean isInLayer(int encoded) {
        return encoded == 1;
    }

    /**
     * The "PIREP Air Temperature", ED-102B §2.2.3.2.8.2.4.2 TABLE 2-115: whole degrees, code N standing for
     * N - 77 °C. Code 1 is any temperature of -76 °C or less, code 127 any of 50 °C or more.
     *
     * @param encoded the raw 7-bit field
     * @return the air temperature in degrees Celsius as an interval, a single value for codes 2 to 126, or
     * {@code null} if unavailable
     */
    public static Interval airTemperature(int encoded) {
        if (encoded == 0) return null;
        if (encoded == 1) return Interval.of(Bound.NONE, Double.NaN, Bound.AT_MOST, -76);
        if (encoded == 127) return Interval.of(Bound.AT_LEAST, 50, Bound.NONE, Double.NaN);
        return Interval.of(Bound.AT_LEAST, encoded - 77, Bound.AT_MOST, encoded - 77);
    }

    /**
     * The "PIREP Wind Direction", ED-102B §2.2.3.2.8.2.4.4 TABLE 2-116: sectors of 10 degrees relative to magnetic
     * north, each excluding its lower and including its upper end. Code N stands for more than 10 * N - 5 up to
     * 10 * N + 5 degrees, so that code 36, more than 355 up to 005 degrees, wraps around north: its interval is
     * (355, 365], which keeps it a single interval; subtract 360 from a value above 360.
     *
     * @param encoded the raw 6-bit field
     * @return the interval of the direction the wind comes from in degrees clockwise from magnetic north, or
     * {@code null} if unavailable or reserved (codes 37 to 63)
     */
    public static Interval windDirection(int encoded) {
        if (encoded == 0 || encoded > 36) return null;
        return Interval.of(Bound.MORE_THAN, encoded * 10 - 5, Bound.AT_MOST, encoded * 10 + 5);
    }

    /**
     * The "PIREP Wind Speed", ED-102B §2.2.3.2.8.2.4.5, encoded as the Wx AIREP wind speed, TABLE 2-88: steps of
     * 1 kt, code N standing for N - 1 up to N kt, and code 255 for any wind speed of 254 kt or more.
     *
     * @param encoded the raw 8-bit field
     * @return the interval of the wind speed in knots, or {@code null} if unavailable
     */
    public static Interval windSpeed(int encoded) {
        return WxAIREP.windSpeed(encoded);
    }

    /**
     * The "Airspeed Change", ED-102B §2.2.3.2.8.2.5.3 TABLE 2-121, as a signed change: a loss is negative, a gain
     * positive. Code 8 is a loss or gain of less than 10 kt, codes 1 to 7 a loss, codes 9 to 15 a gain, in steps of
     * 5 kt, up to one of 40 kt or more.
     *
     * @param encoded the raw 4-bit field
     * @return the interval of the airspeed change in knots, or {@code null} if unavailable
     */
    public static Interval airspeedChange(int encoded) {
        if (encoded == 0) return null;
        if (encoded == 8) return Interval.of(Bound.MORE_THAN, -10, Bound.BELOW, 10);
        if (encoded < 8) return gain(16 - encoded).negated();
        return gain(encoded);
    }

    /**
     * @param encoded an airspeed change code from 9 to 15
     * @return the interval of the gain it stands for in knots
     */
    private static Interval gain(int encoded) {
        if (encoded == 15) return Interval.of(Bound.AT_LEAST, 40, Bound.NONE, Double.NaN);
        return Interval.of(Bound.AT_LEAST, (encoded - 7) * 5, Bound.BELOW, (encoded - 6) * 5);
    }

    /**
     * The "Wind Shear Height", ED-102B §2.2.3.2.8.2.5.4 TABLE 2-122: the height above ground at which the reported
     * airspeed change occurred, each interval excluding its lower and including its upper end. Code 1 stands for up
     * to 200 ft, the others for steps of 300 ft up to 2000 ft.
     *
     * @param encoded the raw 3-bit field
     * @return the interval of the height in feet above ground level, or {@code null} if unavailable
     */
    public static Interval windShearHeight(int encoded) {
        if (encoded == 0) return null;
        if (encoded == 1) return Interval.of(Bound.MORE_THAN, 0, Bound.AT_MOST, 200);
        return Interval.of(Bound.MORE_THAN, 200 + (encoded - 2) * 300, Bound.AT_MOST, 200 + (encoded - 1) * 300);
    }

    /**
     * The "Runway Number", ED-102B §2.2.3.2.8.2.5.6 TABLE 2-124.
     *
     * @param encoded the raw 6-bit field
     * @return the runway number from 1 to 36, or {@code null} if unavailable, reserved (codes 37 to 62) or
     * "Withdraw Last" (code 63, see {@link #isWithdrawLast(int)})
     */
    public static Integer runwayNumber(int encoded) {
        if (encoded == 0 || encoded > 36) return null;
        return encoded;
    }

    /**
     * @param encoded the raw 6-bit runway number field
     * @return true for code 63, "Withdraw Last", ED-102B §2.2.3.2.8.2.5.6 TABLE 2-124, which withdraws a prior
     * ADS-B PIREP submission (Appendix G, §G.7)
     */
    public static boolean isWithdrawLast(int encoded) {
        return encoded == 63;
    }
}
