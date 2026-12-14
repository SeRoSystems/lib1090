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
import de.serosystems.lib1090.decoding.pirep.FlightWeather;
import de.serosystems.lib1090.decoding.pirep.Layer;
import de.serosystems.lib1090.decoding.pirep.WxPIREP;
import de.serosystems.lib1090.exceptions.BadFormatException;
import de.serosystems.lib1090.exceptions.UnspecifiedFormatError;
import de.serosystems.lib1090.msgs.modes.TypeCodedExtendedSquitter;

import java.io.Serializable;

/**
 * Decoder for the flight weather subtype (0) of the ADS-B Wx PIREP message, as defined in ED-102B §2.2.3.2.8.2.3
 * Figure 2-24, introduced in ADS-B version 3.
 */
public class WxPIREPFlightWeatherMsg extends TypeCodedExtendedSquitter implements Serializable, WxPIREPMsg, ADSBMsg {

    private static final long serialVersionUID = 7316642207435260981L;

    private byte pirepTimeEncoded; // raw encoded PIREP time field
    private byte flightVisibilityEncoded; // raw encoded flight visibility field
    private byte flightWeather1Encoded; // raw encoded flight weather 1 field
    private byte flightWeather2Encoded; // raw encoded flight weather 2 field
    private byte flightWeather3Encoded; // raw encoded flight weather 3 field
    private byte layerHeightEncoded; // raw encoded layer 'A' height field
    private byte layerThicknessEncoded; // raw encoded layer 'A' thickness field
    private byte layerHeightTypeEncoded; // raw encoded layer 'A' height type field
    private byte layerCoverageEncoded; // raw encoded layer 'A' coverage field

    /**
     * protected no-arg constructor e.g. for serialization with Kryo
     **/
    protected WxPIREPFlightWeatherMsg() {
    }

    /**
     * @param rawMessage raw ADS-B Wx PIREP message as hex string
     * @throws BadFormatException     if message has wrong format
     * @throws UnspecifiedFormatError if message format is not further specified
     */
    public WxPIREPFlightWeatherMsg(String rawMessage) throws BadFormatException, UnspecifiedFormatError {
        this(new TypeCodedExtendedSquitter(rawMessage));
    }

    /**
     * @param rawMessage raw ADS-B Wx PIREP message as byte array
     * @throws BadFormatException     if message has wrong format
     * @throws UnspecifiedFormatError if message format is not further specified
     */
    public WxPIREPFlightWeatherMsg(byte[] rawMessage) throws BadFormatException, UnspecifiedFormatError {
        this(new TypeCodedExtendedSquitter(rawMessage));
    }

    /**
     * @param squitter extended squitter which contains this Wx PIREP flight weather message
     * @throws BadFormatException if message has wrong format
     */
    public WxPIREPFlightWeatherMsg(TypeCodedExtendedSquitter squitter) throws BadFormatException {
        super(squitter);

        BitReader br = BitReader.forBigEndian(getMessage());
        WxPIREP.validateFormat(getFormatTypeCode(), br, 0, "flight weather");

        pirepTimeEncoded = br.readByte(9, 13);
        flightVisibilityEncoded = br.readByte(14, 16);
        flightWeather1Encoded = br.readByte(17, 23);
        flightWeather2Encoded = br.readByte(24, 30);
        flightWeather3Encoded = br.readByte(31, 37);
        layerHeightEncoded = br.readByte(38, 43);
        layerThicknessEncoded = br.readByte(44, 48);
        layerHeightTypeEncoded = br.readByte(49, 52);
        layerCoverageEncoded = br.readByte(53, 56);
    }

    @Override
    public byte getMessageSubtype() {
        return 0;
    }

    /**
     * @return the raw encoded PIREP time field
     */
    public byte getPIREPTimeEncoded() {
        return pirepTimeEncoded;
    }

    /**
     * @return whether the PIREP time is available
     */
    public boolean hasPIREPTime() {
        return pirepTimeEncoded != 0;
    }

    /**
     * Decode the PIREP time, ED-102B §2.2.3.2.8.2.3.2 TABLE 2-108: how long before the current time the aircraft
     * encountered the conditions the pilot described. The value stays the same for all transmissions of one
     * PIREP submission, so it is relative to the time the submission was delivered to the transmitter rather than
     * to the time of this message (ED-102B Appendix G, §G.6.1.1).
     *
     * @return the interval of the elapsed time in minutes, or {@code null} if unavailable
     */
    public Interval getPIREPTime() {
        return WxPIREP.pirepTime(pirepTimeEncoded);
    }

    /**
     * @return the raw encoded flight visibility field
     */
    public byte getFlightVisibilityEncoded() {
        return flightVisibilityEncoded;
    }

    /**
     * @return whether the flight visibility is available
     */
    public boolean hasFlightVisibility() {
        return flightVisibilityEncoded != 0;
    }

    /**
     * Decode the flight visibility, ED-102B §2.2.3.2.8.2.3.3 TABLE 2-109.
     *
     * @return the interval of the in-flight visibility in statute miles, or {@code null} if unavailable
     */
    public Interval getFlightVisibility() {
        return WxPIREP.flightVisibility(flightVisibilityEncoded);
    }

    /**
     * @return the raw encoded flight weather 1 field
     */
    public byte getFlightWeather1Encoded() {
        return flightWeather1Encoded;
    }

    /**
     * @return the first of up to three flight weather conditions, ED-102B §2.2.3.2.8.2.3.4 TABLE 2-110
     */
    public FlightWeather getFlightWeather1() {
        return FlightWeather.forEncoded(flightWeather1Encoded);
    }

    /**
     * @return the raw encoded flight weather 2 field
     */
    public byte getFlightWeather2Encoded() {
        return flightWeather2Encoded;
    }

    /**
     * @return the second of up to three flight weather conditions, ED-102B §2.2.3.2.8.2.3.5 TABLE 2-110
     */
    public FlightWeather getFlightWeather2() {
        return FlightWeather.forEncoded(flightWeather2Encoded);
    }

    /**
     * @return the raw encoded flight weather 3 field
     */
    public byte getFlightWeather3Encoded() {
        return flightWeather3Encoded;
    }

    /**
     * @return the third of up to three flight weather conditions, ED-102B §2.2.3.2.8.2.3.6 TABLE 2-110; unlike the
     * other two, no vicinity direction is reported for it
     */
    public FlightWeather getFlightWeather3() {
        return FlightWeather.forEncoded(flightWeather3Encoded);
    }

    /**
     * @return Layer 'A', ED-102B §2.2.3.2.8.2.3.7 to §2.2.3.2.8.2.3.10
     */
    @Override
    public Layer getLayer() {
        return new Layer(layerHeightEncoded, layerThicknessEncoded, layerHeightTypeEncoded, layerCoverageEncoded);
    }

    @Override
    public String toString() {
        return "WxPIREPFlightWeatherMsg{" + super.toString() +
                ", messageSubtype=" + getMessageSubtype() +
                ", pirepTimeEncoded=" + pirepTimeEncoded +
                ", flightVisibilityEncoded=" + flightVisibilityEncoded +
                ", flightWeather1Encoded=" + flightWeather1Encoded +
                ", flightWeather2Encoded=" + flightWeather2Encoded +
                ", flightWeather3Encoded=" + flightWeather3Encoded +
                ", layerHeightEncoded=" + layerHeightEncoded +
                ", layerThicknessEncoded=" + layerThicknessEncoded +
                ", layerHeightTypeEncoded=" + layerHeightTypeEncoded +
                ", layerCoverageEncoded=" + layerCoverageEncoded +
                '}';
    }

}
