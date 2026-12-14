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

package de.serosystems.lib1090.msgs.adsb;

import de.serosystems.lib1090.decoding.pirep.Layer;

/**
 * Common API for the ADS-B Wx PIREP messages, TYPE Code 27, ED-102B §2.2.3.2.8.2, introduced in ADS-B version 3.
 * They report meteorological conditions a pilot described, and each carries one layer.
 * <p>
 * The three subtypes are sent on condition and belong together: the PIREP time of the
 * {@link WxPIREPFlightWeatherMsg} applies to all of them, and the vicinity directions of the
 * {@link WxPIREPHazardousWeatherMsg} refer to the flight weather conditions of the {@link WxPIREPFlightWeatherMsg}.
 * Relating them is left to the caller.
 */
public interface WxPIREPMsg {

    /**
     * @return the raw encoded message subtype, ED-102B TABLE 2-107 (0 for {@link WxPIREPFlightWeatherMsg}, 1 for
     * {@link WxPIREPTempWindTurbulenceMsg}, 2 for {@link WxPIREPHazardousWeatherMsg})
     */
    byte getMessageSubtype();

    /**
     * @return the layer the message carries: Layer 'A' of the flight weather, Layer 'B' of the temp, wind &amp;
     * turbulence, Layer 'C' of the hazardous weather message
     */
    Layer getLayer();
}
