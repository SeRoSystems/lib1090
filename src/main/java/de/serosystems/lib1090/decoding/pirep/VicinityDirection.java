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
 * The "Flight Weather Vicinity Direction" subfields of the ADS-B Wx PIREP Hazardous Weather message (TYPE=27,
 * Subtype=2), ED-102B §2.2.3.2.8.2.5.12 and §2.2.3.2.8.2.5.13 TABLE 2-126: the direction from the aircraft to
 * the "Flight Weather 1" resp. "Flight Weather 2" condition of the Flight Weather message (Subtype=0).
 * <p>
 * The table has no code for "no data", yet a transmitter without the information sets the subfield to ZERO,
 * which is {@link #NORTH}. The direction therefore means something only for a condition with the vicinity
 * modifier, see {@link FlightWeather#isVicinity()}, which is reported in another message.
 */
public enum VicinityDirection {

    NORTH(0, "North"),
    SOUTH(1, "South"),
    EAST(2, "East"),
    WEST(3, "West");

    /**
     * In declaration order, which is the order of the encoded values.
     */
    private static final VicinityDirection[] VALUES = values();

    private final byte encoded;
    private final String text;

    VicinityDirection(int encoded, String text) {
        this.encoded = (byte) encoded;
        this.text = text;
    }

    /**
     * @param encoded the encoded value, 0 to 3
     * @return the constant for that value
     * @throws IllegalArgumentException if the value is outside the two bits the field occupies
     */
    public static VicinityDirection forEncoded(int encoded) {
        if (encoded < 0 || encoded >= VALUES.length)
            throw new IllegalArgumentException(
                    "Vicinity direction " + encoded + " does not fit the two bits it occupies");

        return VALUES[encoded];
    }

    /**
     * @return the encoded value, TABLE 2-126
     */
    public byte getEncoded() {
        return encoded;
    }

    /**
     * @return the meaning as TABLE 2-126 states it
     */
    public String getText() {
        return text;
    }
}
