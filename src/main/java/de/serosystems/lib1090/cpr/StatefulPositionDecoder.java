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

import de.serosystems.lib1090.Position;

import java.time.Duration;
import java.time.Instant;

/**
 * Stateful decoder for positions. Use this one to decode positions.
 */
public class StatefulPositionDecoder implements PositionDecoder {
    /**
     * Maximum distance [m] to receiver
     */
    private static final int MAX_DIST_TO_SENDER = 700000; // 700km

    /**
     * Maximum age of the last position for it to serve as the reference of a local decode, after which the target
     * is decoded as a new one: the time after which ED-102B §2.2.10.3.1 g and §2.2.10.3.2 f consider a global decode
     * invalid, far below the time a target needs to move half a zone, 175 NM airborne or 42 NM on the surface
     * (ED-102B §A.1.7.4 NOTE)
     */
    private static final Duration REFERENCE_TIMEOUT = Duration.ofSeconds(120);

    private CPREncodedPosition lastEven;
    private CPREncodedPosition lastOdd;
    private Position lastPosition;
    private Instant lastTime;
    private int numReasonable; // number of successive reasonable messages
    private final boolean disableSpeedTest;

    /**
     * Default constructor that uses speed test
     */
    public StatefulPositionDecoder() {
        this(false);
    }

    /**
     * Constructor that allows disabling of speed-based reasonableness test. Use this
     * if you have a network of heterogeneous receivers with variable data delay and
     * no deduplication.
     *
     * @param disableSpeedTest true if speed test should not be applied
     */
    public StatefulPositionDecoder(boolean disableSpeedTest) {
        this.disableSpeedTest = disableSpeedTest;
    }

    /**
     * Decodes position with speed estimation-based reasonableness test.
     *
     * @param cpr      CPR encoded position
     * @param receiver position of the receiver for surface decoding and to check if received position was more than 700km away;
     *                 null disables checks and surface decoding
     * @return WGS84 coordinates with latitude and longitude in dec degrees, and altitude in feet. altitude might be null
     * if unavailable. On error, the returned position is null; it is null as well if the position can only be
     * decoded locally, with a latitude beyond the poles, and the decoder keeps its reference then. Check the
     * .isReasonable() flag before using the position. A position that fails a reasonableness test is not used as the reference for the next local
     * decode, so that the next position requires a global decode, or, on the surface, the receiver as reference.
     */
    @Override
    public Position decodePosition(CPREncodedPosition cpr, Position receiver) {
        if (cpr == null) return null;

        // get last position in complementary format for global decoding
        CPREncodedPosition lastOther = cpr.isOddFormat() ? lastEven : lastOdd;

        // store position message for global decoding
        if (cpr.isOddFormat()) lastOdd = cpr;
        else lastEven = cpr;

        // discard the complementary message if it's not compatible for global decoding (e.g. surface/airborne
        // transition or a change in the number of bits); decodeGlobal()/decodePosition() require this to hold
        // and throw otherwise, so this needs to be checked before calling them
        if (lastOther != null && (lastOther.getNBits() != cpr.getNBits() || lastOther.isSurface() != cpr.isSurface()))
            lastOther = null;

        // after a long gap, the target may have moved more than half a zone from the last position, beyond which
        // local decoding is ambiguous, so it is decoded as a new target; the gap is taken between the earlier and the
        // later timestamp, so that it is never negative: Duration.abs() of a negative duration goes through BigDecimal
        // on Java 8
        if (lastTime != null && (cpr.getTimestamp().isAfter(lastTime)
                ? Duration.between(lastTime, cpr.getTimestamp())
                : Duration.between(cpr.getTimestamp(), lastTime)).compareTo(REFERENCE_TIMEOUT) > 0) {
            lastPosition = null;
            numReasonable = 0;
        }

        // only use receiver as reference for surface positions (might be too far away for airborne)
        Position refPos = lastPosition != null ? lastPosition : (cpr.isSurface() ? receiver : null);

        Position newPosition = cpr.decodePosition(lastOther, refPos);

        if (newPosition == null) return null;

        //////// apply some additional (stateful) reasonableness tests //////////

        // check if it's realistic that the target covered this distance (faster than 1000 knots?)
        if (!disableSpeedTest && lastPosition != null && lastTime != null) {
            double td = Math.abs(Duration.between(lastTime, cpr.getTimestamp()).toMillis()) / 1_000.;
            double groundSpeed = newPosition.haversine(lastPosition) / td; // in meters per second

            if (groundSpeed > 514.4)
                newPosition.setReasonable(false);
        }

        // apply additional reasonableness test
        if (receiver != null && receiver.haversine(newPosition) > MAX_DIST_TO_SENDER)
            newPosition.setReasonable(false);

        // a position that failed a test is no reference: the next local decode would come out near it and pass the
        // speed test against it (ED-102B §2.2.10.6.3 b 1)); the target is decoded as a new one instead, as either
        // this position or the last one may be the wrong one
        if (!newPosition.isReasonable()) {
            lastPosition = null;
            lastTime = null;
            numReasonable = 0;
            return newPosition;
        }

        // a copy of the coordinates, the reference for the next local decode, so that a caller changing the
        // returned position cannot move it
        lastPosition = new Position(newPosition.getLongitude(), newPosition.getLatitude(), null);
        lastTime = cpr.getTimestamp();

        // at least 2 good messages before we declare reasonable
        if (numReasonable++ < 2) newPosition.setReasonable(false);

        return newPosition;
    }

}
