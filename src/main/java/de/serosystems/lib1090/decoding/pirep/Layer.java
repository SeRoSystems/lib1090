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

import de.serosystems.lib1090.decoding.Interval;

import java.util.Objects;

/**
 * A layer the pilot described in an ADS-B Wx PIREP message, ED-102B §2.2.3.2.8.2.3.7 to §2.2.3.2.8.2.3.10: its
 * height, thickness, type and coverage. The Flight Weather message reports it as Layer 'A', the Temp, Wind &amp;
 * Turbulence message as Layer 'B' and the Hazardous Weather message as Layer 'C', all encoded alike.
 */
public final class Layer {

    private final byte heightEncoded;
    private final byte thicknessEncoded;
    private final byte heightTypeEncoded;
    private final byte coverageEncoded;

    /**
     * @param heightEncoded     the raw 6-bit layer height field
     * @param thicknessEncoded  the raw 5-bit layer thickness field
     * @param heightTypeEncoded the raw 4-bit layer height type field
     * @param coverageEncoded   the raw 4-bit layer coverage field
     */
    public Layer(byte heightEncoded, byte thicknessEncoded, byte heightTypeEncoded, byte coverageEncoded) {
        this.heightEncoded = heightEncoded;
        this.thicknessEncoded = thicknessEncoded;
        this.heightTypeEncoded = heightTypeEncoded;
        this.coverageEncoded = coverageEncoded;
    }

    /**
     * @return the raw encoded layer height field
     */
    public byte getHeightEncoded() {
        return heightEncoded;
    }

    /**
     * @return whether the layer height is available
     */
    public boolean hasHeight() {
        return heightEncoded != 0;
    }

    /**
     * @return the interval of the layer height in feet above mean sea level, or {@code null} if unavailable,
     * see {@link WxPIREP#layerHeight(int)}
     * @see #getHeightType() for whether this is the base or the top of the layer
     */
    public Interval getHeight() {
        return WxPIREP.layerHeight(heightEncoded);
    }

    /**
     * @return the raw encoded layer thickness field
     */
    public byte getThicknessEncoded() {
        return thicknessEncoded;
    }

    /**
     * @return whether the layer thickness is available as a range of feet, i.e. neither unavailable nor
     * "In Layer"
     */
    public boolean hasThickness() {
        return thicknessEncoded > 1;
    }

    /**
     * @return true if the thickness field reports "In Layer" instead of a thickness, ED-102B TABLE 2-112
     */
    public boolean isInLayer() {
        return WxPIREP.isInLayer(thicknessEncoded);
    }

    /**
     * @return the interval of the layer thickness in feet, or {@code null} if unavailable or "In Layer",
     * see {@link WxPIREP#layerThickness(int)}
     */
    public Interval getThickness() {
        return WxPIREP.layerThickness(thicknessEncoded);
    }

    /**
     * @return the raw encoded layer height type field
     */
    public byte getHeightTypeEncoded() {
        return heightTypeEncoded;
    }

    /**
     * @return the type of the layer and whether its height is the base or the top of it
     */
    public LayerHeightType getHeightType() {
        return LayerHeightType.forEncoded(heightTypeEncoded);
    }

    /**
     * @return the raw encoded layer coverage field
     */
    public byte getCoverageEncoded() {
        return coverageEncoded;
    }

    /**
     * @return the extent of the layer
     */
    public LayerCoverage getCoverage() {
        return LayerCoverage.forEncoded(coverageEncoded);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Layer)) return false;
        Layer other = (Layer) o;
        return heightEncoded == other.heightEncoded && thicknessEncoded == other.thicknessEncoded
                && heightTypeEncoded == other.heightTypeEncoded && coverageEncoded == other.coverageEncoded;
    }

    @Override
    public int hashCode() {
        return Objects.hash(heightEncoded, thicknessEncoded, heightTypeEncoded, coverageEncoded);
    }

    @Override
    public String toString() {
        return "Layer{" +
                "heightEncoded=" + heightEncoded +
                ", thicknessEncoded=" + thicknessEncoded +
                ", heightTypeEncoded=" + heightTypeEncoded +
                ", coverageEncoded=" + coverageEncoded +
                '}';
    }
}
