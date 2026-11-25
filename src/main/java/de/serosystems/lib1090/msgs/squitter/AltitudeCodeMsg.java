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

import de.serosystems.lib1090.decoding.Altitude;

/**
 * Common API for messages that report an altitude in the 12-bit altitude field of the airborne position
 * message, ED-102B §2.2.3.2.3.4.3: the code itself and the Q bit that tells its increments.
 */
public interface AltitudeCodeMsg {

    /**
     * 12-bit altitude field as encoded in the message.
     *
     * @return encoded altitude field
     */
    short getAltitudeEncoded();

    /**
     * Decode the Q bit from the raw encoded altitude field.
     *
     * @return decoded Q bit, or null if altitude is not available
     */
    default Boolean hasQBit() {
        if (getAltitudeEncoded() == 0) return null;
        return Altitude.decode12BitQBit(getAltitudeEncoded());
    }
}
