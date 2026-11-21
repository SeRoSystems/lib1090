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

import java.time.Instant;

/**
 * Decodes the CPR encoded positions of one target, in the order they were received.
 *
 * @param <P> what a decode returns: the decoder defines it, e.g. a position together with the outcome of its checks
 *            as {@link HeuristicPositionDecoder.Result}, the type of {@link HeuristicPositionDecoder}
 */
public interface PositionDecoder<P extends PositionResult> {
    /**
     * Decodes the next position of the target.
     *
     * @param cpr      CPR encoded position
     * @param receiver position of the receiver, e.g. as the reference for surface positions and for range checks;
     *                 may be null if unknown
     * @return the decoded position as the decoder defines it, without altitude; null if the position cannot be
     * decoded (yet)
     */
    P decodePosition(CPREncodedPosition cpr, Position receiver);

    /**
     * Tells the decoder the ground speed of the target, for rules that depend on it, e.g. the time an even and an
     * odd position may be apart for a global decode. {@link de.serosystems.lib1090.StatefulModeSDecoder} calls this
     * for every airborne velocity message of the target it decodes. Does nothing by default.
     *
     * @param knots     ground speed in knots; null if the velocity message reports none, e.g. an airspeed and
     *                  heading message
     * @param timestamp time of applicability (or reception) of the velocity message
     */
    default void updateGroundSpeed(Double knots, Instant timestamp) {
    }
}
