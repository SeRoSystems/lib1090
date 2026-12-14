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

/**
 * The "PIREP Icing" subfield of the ADS-B Wx PIREP Hazardous Weather message (TYPE=27, Subtype=2), ED-102B
 * §2.2.3.2.8.2.5.2 TABLE 2-120: the icing conditions the pilot described. Codes 24 to 31 are reserved, each
 * with a constant of its own.
 */
public enum Icing {

    INVALID_OR_NO_DATA(0, "NO or INVALID data"),
    NO_ICING(1, "No icing"),
    UNSPECIFIED_TYPE_AND_INTENSITY(2, "Icing of Unspecified Type and Unspecified Intensity"),
    TRACE_UNSPECIFIED_TYPE(3, "Trace Icing of Unspecified Type"),
    TRACE_RIME(4, "Trace Icing of Rime Type"),
    TRACE_CLEAR(5, "Trace Icing of Clear Type"),
    TRACE_MIXED(6, "Trace Icing of Mixed Type"),
    LIGHT_UNSPECIFIED_TYPE(7, "Light Icing of Unspecified Type"),
    LIGHT_RIME(8, "Light Icing of Rime Type"),
    LIGHT_CLEAR(9, "Light Icing of Clear Type"),
    LIGHT_MIXED(10, "Light Icing of Mixed Type"),
    MODERATE_UNSPECIFIED_TYPE(11, "Moderate Icing of Unspecified Type"),
    MODERATE_RIME(12, "Moderate Icing of Rime Type"),
    MODERATE_CLEAR(13, "Moderate Icing of Clear Type"),
    MODERATE_MIXED(14, "Moderate Icing of Mixed Type"),
    SEVERE_UNSPECIFIED_TYPE(15, "Severe Icing of Unspecified Type"),
    SEVERE_RIME(16, "Severe Icing of Rime Type"),
    SEVERE_CLEAR(17, "Severe Icing of Clear Type"),
    SEVERE_MIXED(18, "Severe Icing of Mixed Type"),
    RIME_UNSPECIFIED_INTENSITY(19, "Rime Icing of Unspecified Intensity"),
    CLEAR_UNSPECIFIED_INTENSITY(20, "Clear Icing of Unspecified Intensity"),
    MIXED_UNSPECIFIED_INTENSITY(21, "Mixed Icing of Unspecified Intensity"),
    SUPERCOOLED_LARGE_DROPLET(22, "Supercooled Large Droplet Icing"),
    MIXED_PHASE_OR_ICE_CRYSTAL(23, "Mixed Phase/ Ice Crystal Icing"),
    RESERVED_24(24, "Reserved"),
    RESERVED_25(25, "Reserved"),
    RESERVED_26(26, "Reserved"),
    RESERVED_27(27, "Reserved"),
    RESERVED_28(28, "Reserved"),
    RESERVED_29(29, "Reserved"),
    RESERVED_30(30, "Reserved"),
    RESERVED_31(31, "Reserved");

    /**
     * In declaration order, which is the order of the encoded values.
     */
    private static final Icing[] VALUES = values();

    private final byte encoded;
    private final String text;

    Icing(int encoded, String text) {
        this.encoded = (byte) encoded;
        this.text = text;
    }

    /**
     * @param encoded the encoded value, 0 to 31
     * @return the constant for that value
     * @throws IllegalArgumentException if the value is outside the five bits the field occupies
     */
    public static Icing forEncoded(int encoded) {
        if (encoded < 0 || encoded >= VALUES.length)
            throw new IllegalArgumentException(
                    "Icing " + encoded + " does not fit the five bits it occupies");

        return VALUES[encoded];
    }

    /**
     * @return the encoded value, TABLE 2-120
     */
    public byte getEncoded() {
        return encoded;
    }

    /**
     * @return the meaning as TABLE 2-120 states it
     */
    public String getText() {
        return text;
    }
}
