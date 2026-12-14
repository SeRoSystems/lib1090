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
 * The "Braking Action" subfield of the ADS-B Wx PIREP Hazardous Weather message (TYPE=27, Subtype=2),
 * ED-102B §2.2.3.2.8.2.5.5 TABLE 2-123: the braking action the pilot described on the runway that the
 * "Runway Number" and "Runway Position" subfields report.
 */
public enum BrakingAction {

    INVALID_OR_NO_DATA(0, "NO or INVALID data"),
    DRY_RUNWAY(1, "Dry RWY"),
    GOOD(2, "Good"),
    GOOD_MEDIUM(3, "Good-Medium"),
    MEDIUM(4, "Medium"),
    MEDIUM_POOR(5, "Medium-Poor"),
    POOR(6, "Poor"),
    NIL(7, "Nil");

    /**
     * In declaration order, which is the order of the encoded values.
     */
    private static final BrakingAction[] VALUES = values();

    private final byte encoded;
    private final String text;

    BrakingAction(int encoded, String text) {
        this.encoded = (byte) encoded;
        this.text = text;
    }

    /**
     * @param encoded the encoded value, 0 to 7
     * @return the constant for that value
     * @throws IllegalArgumentException if the value is outside the three bits the field occupies
     */
    public static BrakingAction forEncoded(int encoded) {
        if (encoded < 0 || encoded >= VALUES.length)
            throw new IllegalArgumentException(
                    "Braking action " + encoded + " does not fit the three bits it occupies");

        return VALUES[encoded];
    }

    /**
     * @return the encoded value, TABLE 2-123
     */
    public byte getEncoded() {
        return encoded;
    }

    /**
     * @return the meaning as TABLE 2-123 states it
     */
    public String getText() {
        return text;
    }
}
