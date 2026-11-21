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
import de.serosystems.lib1090.PositionResult;

import java.io.Serializable;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * Stateful decoder for positions with the library's own rules: it decodes a position globally if the target's last
 * position of the other format allows it and locally otherwise, and applies its own reasonableness checks, see
 * {@link Check}. The checks are inspired by ED-102B §A.1.7.10.2, but they are not the tests of ED-102B §2.2.10.6, and
 * the decoder does not acquire a target as ED-102B §2.2.10.3 prescribes.
 */
public class HeuristicPositionDecoder implements PositionDecoder<HeuristicPositionDecoder.Result> {

    /**
     * The reasonableness checks a decoded position can fail.
     */
    public enum Check {
        /**
         * The global and the local decode of the position are within 5 meters of each other. Applied to a globally
         * decoded position if there is a reference for a local decode: the target's last position or, for a surface
         * position, the receiver. A position without a local decode, whose latitude would be beyond the poles, fails
         * it.
         */
        GLOBAL_LOCAL_MATCH,

        /**
         * The even and the odd position of the pair used for the global decode are within 3 NM of each other.
         * Applied to globally decoded airborne positions.
         */
        PAIR_DISTANCE,

        /**
         * The target needed no more than 1000 knots to get here from its previous position. Applied if the target
         * has a previous position and the speed test is not disabled.
         */
        SPEED,

        /**
         * The position is within 700 km of the receiver. Applied if the receiver's position is known.
         */
        RECEIVER_RANGE,

        /**
         * At least two positions that passed all other checks precede this one without interruption. A position
         * fails this check only if it passed all other checks: the first two positions of a target, and the first
         * two after a position that failed a check or after more than 120 seconds without one.
         */
        CONFIRMATION
    }

    /**
     * A decoded position, together with the {@link Check checks} it failed.
     * <p>
     * As the decoder returns it, the position is the horizontal one: its altitude is null, since a CPR encoded
     * position has none. {@link #setAltitude(Double, Position.AltitudeType)} adds that of the message the position
     * came from, as {@link de.serosystems.lib1090.StatefulModeSDecoder#extractPosition} does.
     */
    public static final class Result implements PositionResult, Serializable {
        private static final long serialVersionUID = 4079541286031894417L;

        private final Position position;
        // empty or an unmodifiable copy
        private final Set<Check> failedChecks;

        /**
         * A position that passed all checks applied to it.
         *
         * @param position the decoded position, must not be null
         */
        public Result(Position position) {
            this(position, Collections.emptySet());
        }

        /**
         * @param position     the decoded position, must not be null
         * @param failedChecks the checks the position failed, must not be null; empty if it passed all checks
         *                     applied to it
         */
        public Result(Position position, Set<Check> failedChecks) {
            this.position = Objects.requireNonNull(position, "position must not be null");
            Objects.requireNonNull(failedChecks, "failedChecks must not be null");
            this.failedChecks = failedChecks.isEmpty() ? Collections.emptySet() :
                    Collections.unmodifiableSet(EnumSet.copyOf(failedChecks));
        }

        /**
         * @return the decoded position, with latitude and longitude in decimal degrees (WGS84); without altitude
         * unless it has been set
         */
        public Position getPosition() {
            return position;
        }

        @Override
        public void setAltitude(Double altitude, Position.AltitudeType type) {
            position.setAltitude(altitude, type);
        }

        /**
         * @return the checks the position failed, unmodifiable; empty if it passed all checks applied to it
         */
        public Set<Check> getFailedChecks() {
            return failedChecks;
        }

        /**
         * Some transponders broadcast false positions, and a CPR decode can come out in a wrong zone. Check this
         * before using the position.
         *
         * @return true if the position passed all checks applied to it
         */
        public boolean isReasonable() {
            return failedChecks.isEmpty();
        }

        /**
         * @param check a check the position failed
         * @return this position with the given check among its failed ones
         */
        public Result withFailedCheck(Check check) {
            Objects.requireNonNull(check, "check must not be null");
            if (failedChecks.contains(check)) return this;
            Set<Check> failed = EnumSet.of(check);
            failed.addAll(failedChecks);
            return new Result(position, failed);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            Result that = (Result) o;
            return position.equals(that.position) && failedChecks.equals(that.failedChecks);
        }

        @Override
        public int hashCode() {
            return 31 * position.hashCode() + failedChecks.hashCode();
        }

        @Override
        public String toString() {
            return "Result{" +
                    "position=" + position +
                    ", failedChecks=" + failedChecks +
                    '}';
        }
    }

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
    public HeuristicPositionDecoder() {
        this(false);
    }

    /**
     * Constructor that allows disabling of speed-based reasonableness test. Use this
     * if you have a network of heterogeneous receivers with variable data delay and
     * no deduplication.
     *
     * @param disableSpeedTest true if speed test should not be applied
     */
    public HeuristicPositionDecoder(boolean disableSpeedTest) {
        this.disableSpeedTest = disableSpeedTest;
    }

    /**
     * Decodes position using the global or local CPR decoding, and applies the reasonableness checks.
     *
     * @param cpr      CPR encoded position
     * @param receiver position of the receiver for surface decoding and to check if received position was more than 700km away;
     *                 null disables checks and surface decoding
     * @return WGS84 coordinates with latitude and longitude in dec degrees, without altitude, and the checks the
     * position failed. Null if there is no position: the message cannot be decoded (yet), or only locally and with a
     * latitude beyond the poles; the decoder keeps its reference then. Check {@link Result#isReasonable()} before
     * using the position. A
     * position that fails a check other than {@link Check#CONFIRMATION} is not used as the reference for the next
     * local decode, so that the next position requires a global decode, or, on the surface, the receiver as reference.
     */
    @Override
    public Result decodePosition(CPREncodedPosition cpr, Position receiver) {
        if (cpr == null) return null;

        // get last position in complementary format for global decoding
        CPREncodedPosition lastOther = cpr.isOddFormat() ? lastEven : lastOdd;

        // store position message for global decoding
        if (cpr.isOddFormat()) lastOdd = cpr;
        else lastEven = cpr;

        // discard the complementary message if it's not compatible for global decoding (e.g. surface/airborne
        // transition or a change in the number of bits); decodeGlobalPair() requires this to hold and throws
        // otherwise, so this needs to be checked before calling it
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

        // apply global decoding; a surface position is ambiguous by a 90° quadrant without a reference
        Position[] pair = lastOther == null || (cpr.isSurface() && refPos == null) ? null :
                cpr.decodeGlobalPair(lastOther, refPos, true);
        Position globalPos = pair == null ? null : pair[0];

        // apply local decoding; there is none either if its latitude would be beyond the poles
        Position localPos = refPos != null ? cpr.decodeLocal(refPos) : null;

        // prefer global over local position
        Position newPosition = globalPos != null ? globalPos : localPos;
        if (newPosition == null) return null;

        //////// Reasonableness Checks //////////
        // inspired by ED-102B §A.1.7.10.2

        Result decoded = new Result(newPosition); // be positive :-)
        double mu = 5.0; // 5 meters is a random small distance

        // check distance between global and local position if possible -> should be almost equal; a reference
        // against which the position has no local decode is far from the global one
        if (globalPos != null && refPos != null && (localPos == null || globalPos.haversine(localPos) > mu))
            decoded = decoded.withFailedCheck(Check.GLOBAL_LOCAL_MATCH);

        // check that the even and odd position belong together: within 3 NM (= 555.6 m/s * 10 seconds)
        if (pair != null && !cpr.isSurface() && pair[1].haversine(globalPos) > 5556)
            decoded = decoded.withFailedCheck(Check.PAIR_DISTANCE);

        // check if it's realistic that the target covered this distance (faster than 1000 knots?)
        if (!disableSpeedTest && lastPosition != null && lastTime != null) {
            double td = Math.abs(Duration.between(lastTime, cpr.getTimestamp()).toMillis()) / 1_000.;
            double groundSpeed = newPosition.haversine(lastPosition) / td; // in meters per second

            if (groundSpeed > 514.4)
                decoded = decoded.withFailedCheck(Check.SPEED);
        }

        // check the distance to the receiver
        if (receiver != null && receiver.haversine(newPosition) > MAX_DIST_TO_SENDER)
            decoded = decoded.withFailedCheck(Check.RECEIVER_RANGE);

        // a position that failed a check is no reference: the next local decode would come out near it and pass the
        // speed test against it (ED-102B §2.2.10.6.3 b 1)); the target is decoded as a new one instead, as either
        // this position or the last one may be the wrong one
        if (!decoded.isReasonable()) {
            lastPosition = null;
            lastTime = null;
            numReasonable = 0;
            return decoded;
        }

        // a copy of the coordinates, the reference for the next local decode, so that a caller changing the
        // returned position cannot move it
        lastPosition = new Position(newPosition.getLongitude(), newPosition.getLatitude(), null);
        lastTime = cpr.getTimestamp();

        // at least 2 good messages before we declare reasonable
        if (numReasonable++ < 2) decoded = decoded.withFailedCheck(Check.CONFIRMATION);

        return decoded;
    }

}
