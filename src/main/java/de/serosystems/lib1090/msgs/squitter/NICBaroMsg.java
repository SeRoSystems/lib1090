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
 * Common API for messages that report the barometric altitude integrity code (NIC_BARO), which indicates
 * whether barometric altitude was cross-checked: the target state and status and the airborne operational
 * status messages of ADS-B versions 1 and 2. Version 3 no longer transmits it, so its messages do not
 * implement this interface.
 * <p>
 * The subfield is no longer specified in ED-102B: §2.2.3.2.7.1.3.9 for the target state and status and
 * §2.2.3.2.7.2.10 for the operational status message, which used to define it, are now a "Reserved
 * Section...removed and no longer applicable". The governing former-standard references are the same
 * sections of ED-102A.
 */
public interface NICBaroMsg {

    /**
     * @return the barometric altitude integrity code (NIC_BARO) indicating whether barometric
     * altitude was cross-checked
     */
    boolean getBarometricAltitudeIntegrityCode();

}
