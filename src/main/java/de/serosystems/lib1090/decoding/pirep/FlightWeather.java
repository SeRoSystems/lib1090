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

package de.serosystems.lib1090.decoding.pirep;

/**
 * The "Flight Weather" subfields of the ADS-B Wx PIREP Flight Weather message (TYPE=27, Subtype=0), ED-102B
 * §2.2.3.2.8.2.3.4 to §2.2.3.2.8.2.3.6 TABLE 2-110: one of up to three flight weather conditions the pilot
 * described. Codes 117 to 127 are reserved, each with a constant of its own.
 */
public enum FlightWeather {

    INVALID_OR_NO_DATA(0, "NO or INVALID data"),
    MIST(1, "Mist"),
    DUST_WHIRLS(2, "Dust Whirls"),
    DUST_WHIRLS_VICINITY(3, "Dust Whirls Vicinity"),
    BLOWING_DUST(4, "Blowing Dust"),
    BLOWING_DUST_VICINITY(5, "Blowing Dust Vicinity"),
    DRIFTING_DUST(6, "Drifting Dust"),
    DUST(7, "Dust"),
    DUST_STORM(8, "Dust Storm"),
    DUST_STORM_VICINITY(9, "Dust Storm Vicinity"),
    HEAVY_DUST_STORM(10, "Heavy Dust Storm"),
    THUNDERSTORM_WITH_DUST_STORM(11, "Thunderstorm with Dust Storm"),
    THUNDERSTORM_WITH_DUST_STORM_VICINITY(12, "Thunderstorm with Dust Storm Vicinity"),
    LIGHT_DRIZZLE(13, "Light Drizzle"),
    DRIZZLE(14, "Drizzle"),
    HEAVY_DRIZZLE(15, "Heavy Drizzle"),
    LIGHT_FREEZING_DRIZZLE(16, "Light Freezing Drizzle"),
    FREEZING_DRIZZLE(17, "Freezing Drizzle"),
    HEAVY_FREEZING_DRIZZLE(18, "Heavy Freezing Drizzle"),
    FUNNEL_CLOUD(19, "Funnel Cloud"),
    FUNNEL_CLOUD_VICINITY(20, "Funnel Cloud Vicinity"),
    TORNADO(21, "Tornado"),
    TORNADO_VICINITY(22, "Tornado Vicinity"),
    WATERSPOUT(23, "Waterspout"),
    WATERSPOUT_VICINITY(24, "Waterspout Vicinity"),
    SHALLOW_FOG(25, "Shallow Fog"),
    SHALLOW_FOG_VICINITY(26, "Shallow Fog Vicinity"),
    FOG_PATCHES(27, "Fog Patches"),
    FOG_PATCHES_VICINITY(28, "Fog Patches Vicinity"),
    PARTIAL_FOG(29, "Partial Fog"),
    PARTIAL_FOG_VICINITY(30, "Partial Fog Vicinity"),
    FOG(31, "Fog"),
    FOG_VICINITY(32, "Fog Vicinity"),
    FREEZING_FOG(33, "Freezing Fog"),
    FREEZING_FOG_VICINITY(34, "Freezing Fog Vicinity"),
    SMOKE(35, "Smoke"),
    HAIL(36, "Hail"),
    HAIL_SHOWERS(37, "Hail Showers"),
    HAIL_SHOWERS_VICINITY(38, "Hail Showers Vicinity"),
    THUNDERSTORM_WITH_HAIL(39, "Thunderstorm with Hail"),
    THUNDERSTORM_WITH_HAIL_VICINITY(40, "Thunderstorm with Hail Vicinity"),
    SNOW_PELLETS(41, "Snow Pellets"),
    SNOW_PELLET_SHOWERS(42, "Snow Pellet Showers"),
    SNOW_PELLET_SHOWERS_VICINITY(43, "Snow Pellet Showers Vicinity"),
    THUNDERSTORM_WITH_SNOW_PELLETS(44, "Thunderstorm with Snow Pellets"),
    THUNDERSTORM_WITH_SNOW_PELLETS_VICINITY(45, "Thunderstorm with Snow Pellets Vicinity"),
    HAZE(46, "Haze"),
    ICE_CRYSTALS(47, "Ice Crystals"),
    ICE_CRYSTALS_VICINITY(48, "Ice Crystals Vicinity"),
    ICE_CRYSTAL_SHOWERS(49, "Ice Crystal Showers"),
    ICE_CRYSTAL_SHOWERS_VICINITY(50, "Ice Crystal Showers Vicinity"),
    THUNDERSTORM_WITH_ICE_CRYSTALS(51, "Thunderstorm with Ice Crystals"),
    THUNDERSTORM_WITH_ICE_CRYSTALS_VICINITY(52, "Thunderstorm with Ice Crystals Vicinity"),
    LIGHT_ICE_PELLETS(53, "Light Ice Pellets"),
    ICE_PELLETS(54, "Ice Pellets"),
    HEAVY_ICE_PELLETS(55, "Heavy Ice Pellets"),
    ICE_PELLET_SHOWERS(56, "Ice Pellet Showers"),
    ICE_PELLET_SHOWERS_VICINITY(57, "Ice Pellet Showers Vicinity"),
    THUNDERSTORM_WITH_ICE_PELLETS(58, "Thunderstorm with Ice Pellets"),
    THUNDERSTORM_WITH_ICE_PELLETS_VICINITY(59, "Thunderstorm with Ice Pellets Vicinity"),
    SPRAY(60, "Spray"),
    BLOWING_SPRAY(61, "Blowing Spray"),
    LIGHT_RAIN(62, "Light Rain"),
    RAIN(63, "Rain"),
    HEAVY_RAIN(64, "Heavy Rain"),
    RAIN_SHOWERS(65, "Rain Showers"),
    RAIN_SHOWERS_VICINITY(66, "Rain Showers Vicinity"),
    THUNDERSTORM_WITH_RAIN(67, "Thunderstorm with Rain"),
    THUNDERSTORM_WITH_RAIN_VICINITY(68, "Thunderstorm with Rain Vicinity"),
    LIGHT_FREEZING_RAIN(69, "Light Freezing Rain"),
    FREEZING_RAIN(70, "Freezing Rain"),
    HEAVY_FREEZING_RAIN(71, "Heavy Freezing Rain"),
    BLOWING_SAND(72, "Blowing Sand"),
    BLOWING_SAND_VICINITY(73, "Blowing Sand Vicinity"),
    DRIFTING_SAND(74, "Drifting Sand"),
    SAND(75, "Sand"),
    SANDSTORM(76, "Sandstorm"),
    HEAVY_SANDSTORM(77, "Heavy Sandstorm"),
    THUNDERSTORM_WITH_SANDSTORM(78, "Thunderstorm with Sandstorm"),
    THUNDERSTORM_WITH_SANDSTORM_VICINITY(79, "Thunderstorm with Sandstorm Vicinity"),
    LIGHT_SNOW_GRAINS(80, "Light Snow Grains"),
    SNOW_GRAINS(81, "Snow Grains"),
    HEAVY_SNOW_GRAINS(82, "Heavy Snow Grains"),
    SNOW_GRAIN_SHOWERS(83, "Snow Grain Showers"),
    SNOW_GRAIN_SHOWERS_VICINITY(84, "Snow Grain Showers Vicinity"),
    BLOWING_SNOW(85, "Blowing Snow"),
    BLOWING_SNOW_VICINITY(86, "Blowing Snow Vicinity"),
    DRIFTING_SNOW(87, "Drifting Snow"),
    LIGHT_SNOW(88, "Light Snow"),
    SNOW(89, "Snow"),
    HEAVY_SNOW(90, "Heavy Snow"),
    SNOW_SHOWERS(91, "Snow Showers"),
    SNOW_SHOWERS_VICINITY(92, "Snow Showers Vicinity"),
    THUNDERSTORM_WITH_SNOW(93, "Thunderstorm with Snow"),
    THUNDERSTORM_WITH_SNOW_VICINITY(94, "Thunderstorm with Snow Vicinity"),
    SQUALLS(95, "Squalls"),
    THUNDERSTORM_WITHOUT_PRECIPITATION(96, "Thunderstorm without Precipitation"),
    THUNDERSTORM_WITHOUT_PRECIPITATION_VICINITY(97, "Thunderstorm without Precipitation Vicinity"),
    VOLCANIC_ASH(98, "Volcanic Ash"),
    VOLCANIC_ASH_SULFUROUS_ODOR(99, "Volcanic Ash (Sulfurous) Odor"),
    SKY_CLEAR(100, "Sky Clear"),
    VIRGA_VICINITY(101, "Virga Vicinity"),
    STRATUS_CLOUDS(102, "Stratus Clouds"),
    STRATOCUMULUS_CLOUDS(103, "Stratocumulus Clouds"),
    NIMBOSTRATUS_CLOUDS(104, "Nimbostratus Clouds"),
    ALTOSTRATUS_CLOUDS(105, "Altostratus Clouds"),
    ALTOCUMULUS_CLOUDS(106, "Altocumulus Clouds"),
    CIRROSTRATUS_CLOUDS(107, "Cirrostratus Clouds"),
    CIRRUS_CLOUDS(108, "Cirrus Clouds"),
    CIRROCUMULUS_CLOUDS(109, "Cirrocumulus Clouds"),
    CUMULONIMBUS_CLOUDS(110, "Cumulonimbus Clouds"),
    CUMULONIMBUS_CLOUDS_VICINITY(111, "Cumulonimbus Clouds Vicinity"),
    LENTICULAR_CLOUDS(112, "Lenticular Clouds"),
    LENTICULAR_CLOUDS_VICINITY(113, "Lenticular Clouds Vicinity"),
    CONTRAILS(114, "Contrails"),
    LIGHTNING(115, "Lightning"),
    LIGHTNING_VICINITY(116, "Lightning Vicinity"),
    RESERVED_117(117, "Reserved"),
    RESERVED_118(118, "Reserved"),
    RESERVED_119(119, "Reserved"),
    RESERVED_120(120, "Reserved"),
    RESERVED_121(121, "Reserved"),
    RESERVED_122(122, "Reserved"),
    RESERVED_123(123, "Reserved"),
    RESERVED_124(124, "Reserved"),
    RESERVED_125(125, "Reserved"),
    RESERVED_126(126, "Reserved"),
    RESERVED_127(127, "Reserved");

    /**
     * In declaration order, which is the order of the encoded values.
     */
    private static final FlightWeather[] VALUES = values();

    private final byte encoded;
    private final String text;

    FlightWeather(int encoded, String text) {
        this.encoded = (byte) encoded;
        this.text = text;
    }

    /**
     * @param encoded the encoded value, 0 to 127
     * @return the constant for that value
     * @throws IllegalArgumentException if the value is outside the seven bits the field occupies
     */
    public static FlightWeather forEncoded(int encoded) {
        if (encoded < 0 || encoded >= VALUES.length)
            throw new IllegalArgumentException(
                    "Flight weather " + encoded + " does not fit the seven bits it occupies");

        return VALUES[encoded];
    }

    /**
     * @return the encoded value, TABLE 2-110
     */
    public byte getEncoded() {
        return encoded;
    }

    /**
     * @return the meaning as TABLE 2-110 states it
     */
    public String getText() {
        return text;
    }

    /**
     * Whether the condition is one with the vicinity modifier, the only conditions for which the "Flight Weather
     * Vicinity Direction" subfields of the Hazardous Weather message mean something, ED-102B §2.2.3.2.8.2.5.12.
     *
     * @return true if the condition is reported in the vicinity of the aircraft
     */
    public boolean isVicinity() {
        return text.endsWith(" Vicinity");
    }
}
