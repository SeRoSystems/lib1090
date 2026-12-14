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
 * The "Layer Coverage" subfield of a layer in the ADS-B Wx PIREP messages (TYPE=27), ED-102B
 * §2.2.3.2.8.2.3.10 TABLE 2-114: the extent of the layer the pilot described.
 */
public enum LayerCoverage {

    INVALID_OR_NO_DATA(0, "NO or INVALID data"),
    NONE(1, "None"),
    FEW(2, "FEW"),
    SCATTERED(3, "Scattered (SCT)"),
    BROKEN(4, "Broken (BKN)"),
    OVERCAST(5, "Overcast (OVC)"),
    NONE_BELOW(6, "None Below"),
    FEW_BELOW(7, "FEW Below"),
    SCATTERED_BELOW(8, "SCT Below"),
    BROKEN_BELOW(9, "BKN Below"),
    OVERCAST_BELOW(10, "OVC Below"),
    NONE_ABOVE(11, "None Above"),
    FEW_ABOVE(12, "FEW Above"),
    SCATTERED_ABOVE(13, "SCT Above"),
    BROKEN_ABOVE(14, "BKN Above"),
    OVERCAST_ABOVE(15, "OVC Above");

    /**
     * In declaration order, which is the order of the encoded values.
     */
    private static final LayerCoverage[] VALUES = values();

    private final byte encoded;
    private final String text;

    LayerCoverage(int encoded, String text) {
        this.encoded = (byte) encoded;
        this.text = text;
    }

    /**
     * @param encoded the encoded value, 0 to 15
     * @return the constant for that value
     * @throws IllegalArgumentException if the value is outside the four bits the field occupies
     */
    public static LayerCoverage forEncoded(int encoded) {
        if (encoded < 0 || encoded >= VALUES.length)
            throw new IllegalArgumentException(
                    "Layer coverage " + encoded + " does not fit the four bits it occupies");

        return VALUES[encoded];
    }

    /**
     * @return the encoded value, TABLE 2-114
     */
    public byte getEncoded() {
        return encoded;
    }

    /**
     * @return the meaning as TABLE 2-114 states it
     */
    public String getText() {
        return text;
    }
}
