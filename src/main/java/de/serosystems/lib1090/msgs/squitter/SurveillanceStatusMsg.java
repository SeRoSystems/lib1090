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
 * Common API for messages that report the surveillance status of the airborne position message, ED-102B
 * §2.2.3.2.3.2 TABLE 2-12: an alert or the special position identification (SPI) condition.
 */
public interface SurveillanceStatusMsg {

    /**
     * Surveillance status as encoded in the message.
     *
     * @return the surveillance status
     */
    byte getSurveillanceStatusEncoded();

    /**
     * Human-readable description of the surveillance status.
     *
     * @return a human-readable description of the surveillance status
     */
    default String getSurveillanceStatusDescription() {
        String[] desc = {
                "No condition information",
                "Permanent alert (emergency condition)",
                "Temporary alert (change in Mode A identity code other than emergency condition)",
                "SPI condition"
        };

        return desc[getSurveillanceStatusEncoded()];
    }

    /**
     * Whether the message indicates an alert condition.
     *
     * @return true if the surveillance status indicates alert
     */
    default boolean hasAlert() {
        byte surveillanceStatus = getSurveillanceStatusEncoded();
        return surveillanceStatus == 1 || surveillanceStatus == 2;
    }

    /**
     * Whether the message indicates SPI.
     *
     * @return true if the surveillance status indicates SPI
     */
    default boolean hasSPI() {
        return getSurveillanceStatusEncoded() == 3;
    }
}
