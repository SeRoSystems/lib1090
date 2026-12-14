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

import de.serosystems.lib1090.decoding.Interval;
import de.serosystems.lib1090.decoding.WxAIREP;

/**
 * Common API for the weather-related ADS-B/ADS-R Wx AIREP subtypes: the weather state subtype (1),
 * ED-102B §2.2.3.2.7.6.4, and the alternate weather state subtype (2), ED-102B §2.2.3.2.7.6.5.
 * Further fields shared by these two subtypes will be added here as they are decoded.
 */
public interface WxAIREPWeatherMsg extends WxAIREPMsg, AirspeedMsg {

    /**
     * @return the raw encoded icing status field, ED-102B §2.2.3.2.7.6.4.2 TABLE 2-86 (weather
     * state) resp. §2.2.3.2.7.6.5.2 (alternate weather state, same encoding)
     */
    byte getIcingStatusEncoded();

    /**
     * @return true if air temperature is static air temperature, false if air temperature is total air
     * temperature, which is the air temperature type bit as transmitted, ED-102B §2.2.3.2.7.6.4.6 TABLE 2-90
     */
    boolean isStaticAirTemperature();

    /**
     * @return the raw encoded air temperature field, ED-102B §2.2.3.2.7.6.4.7 TABLE 2-91
     */
    short getAirTemperatureEncoded();

    /**
     * @return whether the air temperature field is available
     */
    default boolean hasAirTemperature() {
        return getAirTemperatureEncoded() != 0;
    }

    /**
     * Decode the air temperature field.
     *
     * @return the interval of the air temperature in degrees Celsius, or {@code null} if unavailable, see
     * {@link WxAIREP#airTemperature(int)}
     * @see #isStaticAirTemperature() to determine whether this is total or static air temperature
     */
    default Interval getAirTemperature() {
        return WxAIREP.airTemperature(getAirTemperatureEncoded());
    }

    /**
     * @return true if airspeed is True Airspeed (TAS), false if airspeed is Indicated Airspeed (IAS), which is
     * the airspeed type bit as transmitted, ED-102B §2.2.3.2.7.6.4.8 TABLE 2-92
     */
    @Override
    boolean isTrueAirspeed();

    /**
     * @return the raw encoded airspeed field, ED-102B §2.2.3.2.7.6.4.9 TABLE 2-93
     */
    @Override
    short getAirspeedEncoded();

    /**
     * Decode the airspeed field.
     *
     * @return a lower bound for the airspeed in knots, or {@code null} if unavailable
     * @see #isTrueAirspeed() to determine whether this is indicated or true airspeed
     */
    @Override
    default Integer getAirspeed() {
        if (!hasAirspeed()) return null;
        return getAirspeedEncoded() - 1;
    }
}
