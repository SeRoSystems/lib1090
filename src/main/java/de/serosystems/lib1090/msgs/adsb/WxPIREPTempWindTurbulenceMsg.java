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

import de.serosystems.lib1090.decoding.BitReader;
import de.serosystems.lib1090.decoding.Interval;
import de.serosystems.lib1090.decoding.pirep.Layer;
import de.serosystems.lib1090.decoding.pirep.TurbulenceDuration;
import de.serosystems.lib1090.decoding.pirep.TurbulenceIntensity;
import de.serosystems.lib1090.decoding.pirep.TurbulenceLocation;
import de.serosystems.lib1090.decoding.pirep.WxPIREP;
import de.serosystems.lib1090.exceptions.BadFormatException;
import de.serosystems.lib1090.exceptions.UnspecifiedFormatError;
import de.serosystems.lib1090.msgs.modes.TypeCodedExtendedSquitter;

import java.io.Serializable;

/**
 * Decoder for the temp, wind &amp; turbulence subtype (1) of the ADS-B Wx PIREP message, as defined in ED-102B
 * §2.2.3.2.8.2.4 Figure 2-25, introduced in ADS-B version 3.
 */
public class WxPIREPTempWindTurbulenceMsg extends TypeCodedExtendedSquitter
        implements Serializable, WxPIREPMsg, ADSBMsg {

    private static final long serialVersionUID = -2280435861174926350L;

    private byte airTemperatureEncoded; // raw encoded PIREP air temperature field
    private boolean airTemperatureType;
    private byte windDirectionEncoded; // raw encoded PIREP wind direction field
    private short windSpeedEncoded; // raw encoded PIREP wind speed field
    private byte turbulenceDurationEncoded; // raw encoded turbulence duration field
    private byte turbulenceIntensityEncoded; // raw encoded turbulence intensity field
    private byte turbulenceLocationEncoded; // raw encoded turbulence location field
    private byte layerHeightEncoded; // raw encoded layer 'B' height field
    private byte layerThicknessEncoded; // raw encoded layer 'B' thickness field
    private byte layerHeightTypeEncoded; // raw encoded layer 'B' height type field
    private byte layerCoverageEncoded; // raw encoded layer 'B' coverage field

    /**
     * protected no-arg constructor e.g. for serialization with Kryo
     **/
    protected WxPIREPTempWindTurbulenceMsg() {
    }

    /**
     * @param rawMessage raw ADS-B Wx PIREP message as hex string
     * @throws BadFormatException     if message has wrong format
     * @throws UnspecifiedFormatError if message format is not further specified
     */
    public WxPIREPTempWindTurbulenceMsg(String rawMessage) throws BadFormatException, UnspecifiedFormatError {
        this(new TypeCodedExtendedSquitter(rawMessage));
    }

    /**
     * @param rawMessage raw ADS-B Wx PIREP message as byte array
     * @throws BadFormatException     if message has wrong format
     * @throws UnspecifiedFormatError if message format is not further specified
     */
    public WxPIREPTempWindTurbulenceMsg(byte[] rawMessage) throws BadFormatException, UnspecifiedFormatError {
        this(new TypeCodedExtendedSquitter(rawMessage));
    }

    /**
     * @param squitter extended squitter which contains this Wx PIREP temp, wind &amp; turbulence message
     * @throws BadFormatException if message has wrong format
     */
    public WxPIREPTempWindTurbulenceMsg(TypeCodedExtendedSquitter squitter) throws BadFormatException {
        super(squitter);

        BitReader br = BitReader.forBigEndian(getMessage());
        WxPIREP.validateFormat(getFormatTypeCode(), br, 1, "temp, wind & turbulence");

        airTemperatureEncoded = br.readByte(9, 15);
        airTemperatureType = br.readBoolean(16);
        windDirectionEncoded = br.readByte(17, 22);
        windSpeedEncoded = br.readShort(23, 30);
        turbulenceDurationEncoded = br.readByte(31, 32);
        turbulenceIntensityEncoded = br.readByte(33, 35);
        turbulenceLocationEncoded = br.readByte(36, 37);
        layerHeightEncoded = br.readByte(38, 43);
        layerThicknessEncoded = br.readByte(44, 48);
        layerHeightTypeEncoded = br.readByte(49, 52);
        layerCoverageEncoded = br.readByte(53, 56);
    }

    @Override
    public byte getMessageSubtype() {
        return 1;
    }

    /**
     * @return the raw encoded PIREP air temperature field
     */
    public byte getAirTemperatureEncoded() {
        return airTemperatureEncoded;
    }

    /**
     * @return whether the air temperature is available
     */
    public boolean hasAirTemperature() {
        return airTemperatureEncoded != 0;
    }

    /**
     * Decode the PIREP air temperature, ED-102B §2.2.3.2.8.2.4.2 TABLE 2-115.
     *
     * @return the air temperature in degrees Celsius as an interval, a single value except for the lowest and
     * the highest code, or {@code null} if unavailable
     * @see #isStaticAirTemperature() to determine whether this is total or static air temperature
     */
    public Interval getAirTemperature() {
        return WxPIREP.airTemperature(airTemperatureEncoded);
    }

    /**
     * The PIREP air temperature type, ED-102B §2.2.3.2.8.2.4.3, encoded as the Wx AIREP one, TABLE 2-90. A
     * transmitter without the information sets the bit to ZERO, which is total air temperature, so the bit is a
     * statement only along with an air temperature.
     *
     * @return true if the air temperature is static air temperature, false if it is total air temperature
     */
    public boolean isStaticAirTemperature() {
        return airTemperatureType;
    }

    /**
     * @return the raw encoded PIREP wind direction field
     */
    public byte getWindDirectionEncoded() {
        return windDirectionEncoded;
    }

    /**
     * @return whether the wind direction is available, i.e. neither 0 nor a reserved code
     */
    public boolean hasWindDirection() {
        return windDirectionEncoded != 0 && windDirectionEncoded <= 36;
    }

    /**
     * Decode the PIREP wind direction, ED-102B §2.2.3.2.8.2.4.4 TABLE 2-116. Unlike the Wx AIREP wind direction, it
     * is relative to magnetic north, in sectors of 10 degrees; see {@link WxPIREP#windDirection(int)} for the sector
     * around north.
     *
     * @return the interval of the direction the wind comes from in degrees clockwise from magnetic north, or
     * {@code null} if unavailable or reserved
     */
    public Interval getWindDirection() {
        return WxPIREP.windDirection(windDirectionEncoded);
    }

    /**
     * @return the raw encoded PIREP wind speed field
     */
    public short getWindSpeedEncoded() {
        return windSpeedEncoded;
    }

    /**
     * @return whether the wind speed is available
     */
    public boolean hasWindSpeed() {
        return windSpeedEncoded != 0;
    }

    /**
     * Decode the PIREP wind speed, ED-102B §2.2.3.2.8.2.4.5, encoded as the Wx AIREP wind speed, TABLE 2-88.
     *
     * @return the interval of the wind speed in knots, or {@code null} if unavailable
     */
    public Interval getWindSpeed() {
        return WxPIREP.windSpeed(windSpeedEncoded);
    }

    /**
     * @return the raw encoded turbulence duration field
     */
    public byte getTurbulenceDurationEncoded() {
        return turbulenceDurationEncoded;
    }

    /**
     * @return the duration of the turbulence, ED-102B §2.2.3.2.8.2.4.6 TABLE 2-117
     */
    public TurbulenceDuration getTurbulenceDuration() {
        return TurbulenceDuration.forEncoded(turbulenceDurationEncoded);
    }

    /**
     * @return the raw encoded turbulence intensity field
     */
    public byte getTurbulenceIntensityEncoded() {
        return turbulenceIntensityEncoded;
    }

    /**
     * @return the intensity of the turbulence, ED-102B §2.2.3.2.8.2.4.7 TABLE 2-118
     */
    public TurbulenceIntensity getTurbulenceIntensity() {
        return TurbulenceIntensity.forEncoded(turbulenceIntensityEncoded);
    }

    /**
     * @return the raw encoded turbulence location field
     */
    public byte getTurbulenceLocationEncoded() {
        return turbulenceLocationEncoded;
    }

    /**
     * @return where the turbulence was encountered, ED-102B §2.2.3.2.8.2.4.8 TABLE 2-119
     */
    public TurbulenceLocation getTurbulenceLocation() {
        return TurbulenceLocation.forEncoded(turbulenceLocationEncoded);
    }

    /**
     * @return Layer 'B', ED-102B §2.2.3.2.8.2.4.9 to §2.2.3.2.8.2.4.12
     */
    @Override
    public Layer getLayer() {
        return new Layer(layerHeightEncoded, layerThicknessEncoded, layerHeightTypeEncoded, layerCoverageEncoded);
    }

    @Override
    public String toString() {
        return "WxPIREPTempWindTurbulenceMsg{" + super.toString() +
                ", messageSubtype=" + getMessageSubtype() +
                ", airTemperatureEncoded=" + airTemperatureEncoded +
                ", airTemperatureType=" + airTemperatureType +
                ", windDirectionEncoded=" + windDirectionEncoded +
                ", windSpeedEncoded=" + windSpeedEncoded +
                ", turbulenceDurationEncoded=" + turbulenceDurationEncoded +
                ", turbulenceIntensityEncoded=" + turbulenceIntensityEncoded +
                ", turbulenceLocationEncoded=" + turbulenceLocationEncoded +
                ", layerHeightEncoded=" + layerHeightEncoded +
                ", layerThicknessEncoded=" + layerThicknessEncoded +
                ", layerHeightTypeEncoded=" + layerHeightTypeEncoded +
                ", layerCoverageEncoded=" + layerCoverageEncoded +
                '}';
    }

}
