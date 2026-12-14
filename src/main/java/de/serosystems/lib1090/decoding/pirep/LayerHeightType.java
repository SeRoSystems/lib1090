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
 * The "Layer Height Type" subfield of a layer in the ADS-B Wx PIREP messages (TYPE=27), ED-102B
 * §2.2.3.2.8.2.3.9 TABLE 2-113: the type of the layer and whether its height is the base or the top of it.
 */
public enum LayerHeightType {

    INVALID_OR_NO_DATA(0, "NO or INVALID data"),
    ICING_BASE(1, "Icing Base"),
    ICING_TOP(2, "Icing Top"),
    TURBULENCE_BASE(3, "Turbulence Base"),
    TURBULENCE_TOP(4, "Turbulence Top"),
    FOG_BASE(5, "Fog Base"),
    FOG_TOP(6, "Fog Top"),
    CLOUD_BASE(7, "Cloud Base"),
    CLOUD_TOP(8, "Cloud Top"),
    HAZE_BASE(9, "Haze Base"),
    HAZE_TOP(10, "Haze Top"),
    SMOKE_BASE(11, "Smoke Base"),
    SMOKE_TOP(12, "Smoke Top"),
    DUST_BASE(13, "Dust Base"),
    DUST_TOP(14, "Dust Top"),
    WAKE_OR_MOUNTAIN_WAVE_ENCOUNTER_TOP(15, "Wake/Mountain Wave Encounter Top");

    /**
     * In declaration order, which is the order of the encoded values.
     */
    private static final LayerHeightType[] VALUES = values();

    private final byte encoded;
    private final String text;

    LayerHeightType(int encoded, String text) {
        this.encoded = (byte) encoded;
        this.text = text;
    }

    /**
     * @param encoded the encoded value, 0 to 15
     * @return the constant for that value
     * @throws IllegalArgumentException if the value is outside the four bits the field occupies
     */
    public static LayerHeightType forEncoded(int encoded) {
        if (encoded < 0 || encoded >= VALUES.length)
            throw new IllegalArgumentException(
                    "Layer height type " + encoded + " does not fit the four bits it occupies");

        return VALUES[encoded];
    }

    /**
     * @return the encoded value, TABLE 2-113
     */
    public byte getEncoded() {
        return encoded;
    }

    /**
     * @return the meaning as TABLE 2-113 states it
     */
    public String getText() {
        return text;
    }
}
