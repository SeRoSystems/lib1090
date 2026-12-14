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
 * The "Turbulence Intensity" subfield of the ADS-B Wx PIREP Temp, Wind &amp; Turbulence message (TYPE=27,
 * Subtype=1), ED-102B §2.2.3.2.8.2.4.7 TABLE 2-118. Codes 6 and 7 are reserved, each with a constant of its
 * own.
 */
public enum TurbulenceIntensity {

    INVALID_OR_NO_DATA(0, "NO or INVALID data"),
    NONE(1, "None"),
    LIGHT(2, "Light"),
    MODERATE(3, "Moderate"),
    SEVERE(4, "Severe"),
    EXTREME(5, "Extreme"),
    RESERVED_6(6, "Reserved"),
    RESERVED_7(7, "Reserved");

    /**
     * In declaration order, which is the order of the encoded values.
     */
    private static final TurbulenceIntensity[] VALUES = values();

    private final byte encoded;
    private final String text;

    TurbulenceIntensity(int encoded, String text) {
        this.encoded = (byte) encoded;
        this.text = text;
    }

    /**
     * @param encoded the encoded value, 0 to 7
     * @return the constant for that value
     * @throws IllegalArgumentException if the value is outside the three bits the field occupies
     */
    public static TurbulenceIntensity forEncoded(int encoded) {
        if (encoded < 0 || encoded >= VALUES.length)
            throw new IllegalArgumentException(
                    "Turbulence intensity " + encoded + " does not fit the three bits it occupies");

        return VALUES[encoded];
    }

    /**
     * @return the encoded value, TABLE 2-118
     */
    public byte getEncoded() {
        return encoded;
    }

    /**
     * @return the meaning as TABLE 2-118 states it
     */
    public String getText() {
        return text;
    }
}
