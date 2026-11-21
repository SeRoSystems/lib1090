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
import java.time.Instant;
import java.util.Objects;

/**
 * Decodes the positions of a target with two position decoders side by side, e.g. to compare two sets of rules or
 * to keep what both of them say about a position. It has no rules of its own: each of the two decoders gets every
 * position and every ground speed, keeps its own state, and returns what it would return on its own.
 * <p>
 * The two results are not reconciled. The decoders may disagree on whether a position is to be used, on the position
 * itself, and, with two targets using the same address, on which of the two they follow: the results of one message
 * may then be of different aircraft. Which decoder to follow is up to the caller.
 * <p>
 * For more than two decoders, one of the two can be a hybrid itself.
 *
 * @param <A> what the first decoder returns
 * @param <B> what the second decoder returns
 */
public class HybridPositionDecoder<A extends PositionResult, B extends PositionResult>
        implements PositionDecoder<HybridPositionDecoder.Result<A, B>> {

    /**
     * What the two decoders returned for a position.
     *
     * @param <A> what the first decoder returns
     * @param <B> what the second decoder returns
     */
    public static final class Result<A extends PositionResult, B extends PositionResult>
            implements PositionResult, Serializable {
        private static final long serialVersionUID = 2871305992436174508L;

        private final A first;
        private final B second;

        /**
         * @param first  what the first decoder returned; null if it returned nothing
         * @param second what the second decoder returned; null if it returned nothing
         */
        public Result(A first, B second) {
            this.first = first;
            this.second = second;
        }

        /**
         * @return what the first decoder returned; null if it could not decode the position
         */
        public A getFirst() {
            return first;
        }

        /**
         * @return what the second decoder returned; null if it could not decode the position
         */
        public B getSecond() {
            return second;
        }

        /**
         * Sets the altitude of the positions of both results.
         */
        @Override
        public void setAltitude(Double altitude, Position.AltitudeType type) {
            if (first != null) first.setAltitude(altitude, type);
            if (second != null) second.setAltitude(altitude, type);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            Result<?, ?> that = (Result<?, ?>) o;
            return Objects.equals(first, that.first) && Objects.equals(second, that.second);
        }

        @Override
        public int hashCode() {
            return 31 * Objects.hashCode(first) + Objects.hashCode(second);
        }

        @Override
        public String toString() {
            return "Result{" +
                    "first=" + first +
                    ", second=" + second +
                    '}';
        }
    }

    private final PositionDecoder<A> first;
    private final PositionDecoder<B> second;

    /**
     * @param first  the first decoder, must not be null
     * @param second the second decoder, must not be null; not the same instance as the first one, as each position
     *               would then be decoded twice by it
     */
    public HybridPositionDecoder(PositionDecoder<A> first, PositionDecoder<B> second) {
        this.first = Objects.requireNonNull(first, "first must not be null");
        this.second = Objects.requireNonNull(second, "second must not be null");
        if (first == second) throw new IllegalArgumentException("The two decoders must not be the same instance");
    }

    /**
     * Decodes the next position of the target with both decoders.
     *
     * @param cpr      CPR encoded position
     * @param receiver position of the receiver; may be null if unknown
     * @return what the two decoders returned, of which one may be null; null if both returned null, i.e. neither
     * could decode the position (yet)
     */
    @Override
    public Result<A, B> decodePosition(CPREncodedPosition cpr, Position receiver) {
        A a = first.decodePosition(cpr, receiver);
        B b = second.decodePosition(cpr, receiver);
        return a == null && b == null ? null : new Result<>(a, b);
    }

    @Override
    public void updateGroundSpeed(Double knots, Instant timestamp) {
        first.updateGroundSpeed(knots, timestamp);
        second.updateGroundSpeed(knots, timestamp);
    }

}
