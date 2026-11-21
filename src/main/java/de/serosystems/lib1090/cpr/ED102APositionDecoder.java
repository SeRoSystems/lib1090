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

package de.serosystems.lib1090.cpr;

/**
 * Stateful decoder for positions with the rules of ED-102A for the Report Assembly Function, as far as they
 * concern the position of a target. See {@link ReportAssemblyPositionDecoder} for what follows the acquisition of a
 * target, and for where the decoder differs from the standard. A target is acquired, ED-102A §2.2.10.3, by a global
 * decode of an even and an odd position
 * <ul>
 *     <li>received within 10 seconds for an airborne target (§2.2.10.3.1), and within 25 or 50 seconds for a surface
 *     target (§2.2.10.3.2), and</li>
 *     <li>not beyond the maximum operating range of the receiver.</li>
 * </ul>
 * Other than ED-102B, see {@link ED102BPositionDecoder}, ED-102A does not take the ground speed of the target
 * into account, has no rule for an even and an odd position further apart in time, and does not decode the first
 * surface position of a target locally against the receiver's position.
 * <p>
 * For TIS-B, ED-102A §2.2.17.4.2 gives the same 10 seconds, and allows the tests of
 * {@link ReportAssemblyPositionDecoder}, which the decoder applies.
 */
public class ED102APositionDecoder extends ReportAssemblyPositionDecoder {

    private final double maxRange;

    /**
     * A decoder for a receiver with a maximum operating range of 300 NM.
     */
    public ED102APositionDecoder() {
        this(DEFAULT_MAX_RANGE);
    }

    /**
     * @param maxRange maximum operating range of the receiver [m]: a target acquired by a global decode is not
     *                 farther from the receiver, ED-102A §2.2.10.3.1 a and §2.2.10.3.2 a
     */
    public ED102APositionDecoder(double maxRange) {
        this.maxRange = maxRange;
    }

    @Override
    boolean mayPair(CPREncodedPosition cpr, CPREncodedPosition partner, CPREncodedPosition previous) {
        // the positions carry the time of ED-102A §2.2.10.3.1 for airborne positions, 10 seconds, that of
        // §2.2.10.3.2 for surface positions, 25 or 50 seconds, and that of §2.2.17.4.2 for TIS-B, 10 seconds
        return gap(partner.getTimestamp(), cpr.getTimestamp()).compareTo(cpr.maxGap(partner)) <= 0;
    }

    @Override
    boolean acquiresSurfaceTargetLocally() {
        // ED-102A §2.2.10.3.2 takes an even and an odd position
        return false;
    }

    @Override
    double maxRange(boolean surface) {
        return maxRange;
    }

    @Override
    boolean keepsPositionOutOfRange(boolean surface) {
        // the even and the odd position are discarded, ED-102A §2.2.10.3.1 a and §2.2.10.3.2 a
        return false;
    }

}
