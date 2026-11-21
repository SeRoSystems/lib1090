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

import java.time.Duration;
import java.time.Instant;

/**
 * Stateful decoder for positions with the rules of ED-102B for the Report Assembly Function, as far as they
 * concern the position of a target. See {@link ReportAssemblyPositionDecoder} for what follows the acquisition of a
 * target, and for where the decoder differs from the standard. A target is acquired, ED-102B §2.2.10.3:
 * <ul>
 *     <li>an airborne one by a global decode of an even and an odd position received within X = min(20,
 *     floor(10000 / V)) seconds for a ground speed of V knots not older than 10 seconds, and within 10 seconds
 *     otherwise; or further apart in time, if the target has hardly moved since its last position of the current
 *     format, received before the one of the other format (§2.2.10.3.1, 1) to 3)); and not more than 300 NM from
 *     the receiver</li>
 *     <li>a surface one, for a receiver on the ground, by a local decode against the receiver's position; in any
 *     case by a global decode of an even and an odd position received within 25 or 50 seconds, not beyond the
 *     maximum operating range of the receiver and not both encoded with all zeros (§2.2.10.3.2)</li>
 * </ul>
 * The rule for positions further apart in time has no limit in ED-102B; here it applies to the positions of the
 * last 200 seconds.
 * <p>
 * TIS-B has rules of its own, ED-102B §2.2.17.4.2: the even and the odd position of a global decode are received
 * within 10 seconds, whatever the target's speed. The decoder follows them for a TIS-B target and applies the tests
 * of {@link ReportAssemblyPositionDecoder}, which ED-102B allows for TIS-B.
 */
public class ED102BPositionDecoder extends ReportAssemblyPositionDecoder {

    // coarse range test of an airborne target's first position, ED-102B §2.2.10.3.1 b
    private static final double MAX_AIRBORNE_RANGE = 300 * NM;

    // largest age of the ground speed for the pairing window, ED-102B §2.2.10.3.1
    private static final Duration MAX_AGE_OF_GROUND_SPEED = Duration.ofSeconds(10);

    private final boolean receiverOnGround;
    private final double maxRange;
    private final boolean tisB;

    private Double groundSpeed;
    private Instant groundSpeedTime;

    /**
     * A decoder for a receiver on the ground with a maximum operating range of 300 NM, for a target received
     * directly or by ADS-R.
     */
    public ED102BPositionDecoder() {
        this(true, DEFAULT_MAX_RANGE, false);
    }

    /**
     * @param receiverOnGround whether the receiver is on the ground. If so, a surface position that fits no
     *                         tentative position starts one by a local decode against the receiver's position,
     *                         ED-102B §2.2.10.3.2. This is right only for a target within 45 NM of that position
     *                         (ED-102B §A.1.7.8 NOTE 2); for one farther away, a global decode starts another
     *                         tentative position, the one that is then validated. Otherwise, only a global decode of
     *                         an even and an odd surface position starts a tentative position
     * @param maxRange         maximum operating range of the receiver [m]: a surface target acquired by a global
     *                         decode is not farther from the receiver, ED-102B §2.2.10.3.2 a. For an airborne target,
     *                         ED-102B §2.2.10.3.1 b sets 300 NM
     * @param tisB             whether the target is a TIS-B target, with the rules of ED-102B §2.2.17.4.2: its even and
     *                         odd position are decoded globally if received within 10 seconds, the pairing window of
     *                         its positions, whatever its ground speed and its receiver
     */
    public ED102BPositionDecoder(boolean receiverOnGround, double maxRange, boolean tisB) {
        this.receiverOnGround = receiverOnGround;
        this.maxRange = maxRange;
        this.tisB = tisB;
    }

    /**
     * The ground speed sets the time an even and an odd airborne position may be apart for a global decode, ED-102B
     * §2.2.10.3.1: X = min(20, floor(10000 / V)) seconds for a ground speed of V knots not older than 10 seconds, and
     * 10 seconds otherwise.
     */
    @Override
    public void updateGroundSpeed(Double knots, Instant timestamp) {
        groundSpeed = knots;
        groundSpeedTime = timestamp;
    }

    @Override
    boolean mayPair(CPREncodedPosition cpr, CPREncodedPosition partner, CPREncodedPosition previous) {
        // ED-102B §2.2.10.3.2 a
        if (cpr.isSurface() && cpr.allZero() && partner.allZero()) return false;

        if (gap(partner.getTimestamp(), cpr.getTimestamp()).compareTo(pairingWindow(cpr, partner)) <= 0) return true;

        // the messages are too far apart in time, but the target has hardly moved since its last message of this
        // format, received before the one of the other format, e.g. even, odd, even (ED-102B §2.2.10.3.1, 1) to 3))
        return !tisB && !cpr.isSurface() && previous != null && cpr.isClose(previous) &&
                !cpr.allZero() && !previous.allZero();
    }

    /**
     * The longest time an even and an odd position may be apart for a global decode.
     */
    private Duration pairingWindow(CPREncodedPosition cpr, CPREncodedPosition other) {
        // the positions carry the window of ED-102B §2.2.10.3.2 for surface positions, 25 or 50 seconds, and that
        // of §2.2.17.4.2 for TIS-B, 10 seconds
        if (tisB || cpr.isSurface()) return cpr.maxGap(other);

        // ED-102B §2.2.10.3.1
        long x = 10;
        if (groundSpeed != null && groundSpeedTime != null &&
                gap(groundSpeedTime, cpr.getTimestamp()).compareTo(MAX_AGE_OF_GROUND_SPEED) <= 0)
            x = (long) Math.min(20., Math.floor(10000. / groundSpeed));
        return Duration.ofSeconds(x);
    }

    @Override
    boolean acquiresSurfaceTargetLocally() {
        // ED-102B §2.2.10.3.2; TIS-B takes a global decode, ED-102B §2.2.17.4.2
        return receiverOnGround && !tisB;
    }

    @Override
    double maxRange(boolean surface) {
        return surface ? maxRange : MAX_AIRBORNE_RANGE;
    }

    @Override
    boolean keepsPositionOutOfRange(boolean surface) {
        // of an airborne pair, the current message is kept, ED-102B §2.2.10.3.1 b; of a surface pair, none,
        // ED-102B §2.2.10.3.2 a
        return !surface;
    }

}
