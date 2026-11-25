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

package de.serosystems.lib1090.msgs.squitter;

/**
 * Common API for messages that report an airspeed: the airspeed and heading messages of ADS-B versions 0 to 2
 * and the Wx AIREP weather messages of version 3. Both transmit it the same way, as an airspeed type that tells
 * indicated from true airspeed and a 10-bit field, in which 0 means that no airspeed is available and the top
 * code is open-ended.
 */
public interface AirspeedMsg {

    /**
     * @return the raw encoded airspeed field (10 bit)
     */
    short getAirspeedEncoded();

    /**
     * @return true if airspeed is true airspeed (TAS), false if airspeed is indicated airspeed (IAS)
     */
    boolean isTrueAirspeed();

    /**
     * @return whether airspeed is available
     */
    default boolean hasAirspeed() {
        return getAirspeedEncoded() != 0;
    }

    /**
     * The airspeed the code stands for in the table of the message, which also defines how it relates to the
     * actual airspeed; see the message for that. For the top code, it is only a lower bound, see
     * {@link #isAirspeedSaturated()}.
     *
     * @return airspeed in knots or null if not available. The latter can also be checked using
     * {@link #hasAirspeed()}.
     * @see #isTrueAirspeed() to determine whether this is indicated or true airspeed
     */
    Integer getAirspeed();

    /**
     * @return true if the airspeed is the top code, which has no upper end; {@link #getAirspeed()} is then only
     * a lower bound
     */
    default boolean isAirspeedSaturated() {
        return getAirspeedEncoded() == 1023;
    }

}
