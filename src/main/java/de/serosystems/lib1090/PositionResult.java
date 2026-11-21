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

package de.serosystems.lib1090;

/**
 * What a {@link de.serosystems.lib1090.cpr.PositionDecoder} returns for a position message. A position decoder
 * decodes the CPR encoded position of the message, which is a horizontal one; the altitude of the message is added
 * to its result with {@link #setAltitude(Double, Position.AltitudeType)}, as
 * {@link StatefulModeSDecoder#extractPosition} does.
 */
public interface PositionResult {

    /**
     * Sets the altitude of the decoded position, or positions, to that of the message they were decoded from.
     *
     * @param altitude in feet
     * @param type     reference system of the altitude
     */
    void setAltitude(Double altitude, Position.AltitudeType type);

}
