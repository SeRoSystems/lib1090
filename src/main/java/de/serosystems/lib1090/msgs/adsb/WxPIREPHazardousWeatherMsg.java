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
import de.serosystems.lib1090.decoding.pirep.BrakingAction;
import de.serosystems.lib1090.decoding.pirep.Icing;
import de.serosystems.lib1090.decoding.pirep.Layer;
import de.serosystems.lib1090.decoding.pirep.RunwayPosition;
import de.serosystems.lib1090.decoding.pirep.TurbulenceType;
import de.serosystems.lib1090.decoding.pirep.VicinityDirection;
import de.serosystems.lib1090.decoding.pirep.WxPIREP;
import de.serosystems.lib1090.exceptions.BadFormatException;
import de.serosystems.lib1090.exceptions.UnspecifiedFormatError;
import de.serosystems.lib1090.msgs.modes.TypeCodedExtendedSquitter;

import java.io.Serializable;

/**
 * Decoder for the hazardous weather subtype (2) of the ADS-B Wx PIREP message, as defined in ED-102B §2.2.3.2.8.2.5
 * Figure 2-26, introduced in ADS-B version 3.
 */
public class WxPIREPHazardousWeatherMsg extends TypeCodedExtendedSquitter
        implements Serializable, WxPIREPMsg, ADSBMsg {

    private static final long serialVersionUID = 5048872126395384613L;

    private byte icingEncoded; // raw encoded PIREP icing field
    private byte airspeedChangeEncoded; // raw encoded airspeed change field
    private byte windShearHeightEncoded; // raw encoded wind shear height field
    private byte brakingActionEncoded; // raw encoded braking action field
    private byte runwayNumberEncoded; // raw encoded runway number field
    private byte runwayPositionEncoded; // raw encoded runway position field
    private byte layerHeightEncoded; // raw encoded layer 'C' height field
    private byte layerThicknessEncoded; // raw encoded layer 'C' thickness field
    private byte layerHeightTypeEncoded; // raw encoded layer 'C' height type field
    private byte layerCoverageEncoded; // raw encoded layer 'C' coverage field
    private byte flightWeather1VicinityDirectionEncoded; // raw encoded flight weather 1 vicinity direction field
    private byte flightWeather2VicinityDirectionEncoded; // raw encoded flight weather 2 vicinity direction field
    private byte turbulenceTypeEncoded; // raw encoded turbulence type field

    /**
     * protected no-arg constructor e.g. for serialization with Kryo
     **/
    protected WxPIREPHazardousWeatherMsg() {
    }

    /**
     * @param rawMessage raw ADS-B Wx PIREP message as hex string
     * @throws BadFormatException     if message has wrong format
     * @throws UnspecifiedFormatError if message format is not further specified
     */
    public WxPIREPHazardousWeatherMsg(String rawMessage) throws BadFormatException, UnspecifiedFormatError {
        this(new TypeCodedExtendedSquitter(rawMessage));
    }

    /**
     * @param rawMessage raw ADS-B Wx PIREP message as byte array
     * @throws BadFormatException     if message has wrong format
     * @throws UnspecifiedFormatError if message format is not further specified
     */
    public WxPIREPHazardousWeatherMsg(byte[] rawMessage) throws BadFormatException, UnspecifiedFormatError {
        this(new TypeCodedExtendedSquitter(rawMessage));
    }

    /**
     * @param squitter extended squitter which contains this Wx PIREP hazardous weather message
     * @throws BadFormatException if message has wrong format
     */
    public WxPIREPHazardousWeatherMsg(TypeCodedExtendedSquitter squitter) throws BadFormatException {
        super(squitter);

        BitReader br = BitReader.forBigEndian(getMessage());
        WxPIREP.validateFormat(getFormatTypeCode(), br, 2, "hazardous weather");

        icingEncoded = br.readByte(9, 13);
        airspeedChangeEncoded = br.readByte(14, 17);
        windShearHeightEncoded = br.readByte(18, 20);
        brakingActionEncoded = br.readByte(21, 23);
        runwayNumberEncoded = br.readByte(24, 29);
        runwayPositionEncoded = br.readByte(30, 31);
        layerHeightEncoded = br.readByte(32, 37);
        layerThicknessEncoded = br.readByte(38, 42);
        layerHeightTypeEncoded = br.readByte(43, 46);
        layerCoverageEncoded = br.readByte(47, 50);
        flightWeather1VicinityDirectionEncoded = br.readByte(51, 52);
        flightWeather2VicinityDirectionEncoded = br.readByte(53, 54);
        turbulenceTypeEncoded = br.readByte(55, 56);
    }

    @Override
    public byte getMessageSubtype() {
        return 2;
    }

    /**
     * @return the raw encoded PIREP icing field
     */
    public byte getIcingEncoded() {
        return icingEncoded;
    }

    /**
     * @return the icing conditions, ED-102B §2.2.3.2.8.2.5.2 TABLE 2-120
     */
    public Icing getIcing() {
        return Icing.forEncoded(icingEncoded);
    }

    /**
     * @return the raw encoded airspeed change field
     */
    public byte getAirspeedChangeEncoded() {
        return airspeedChangeEncoded;
    }

    /**
     * @return whether the airspeed change is available
     */
    public boolean hasAirspeedChange() {
        return airspeedChangeEncoded != 0;
    }

    /**
     * Decode the airspeed change, ED-102B §2.2.3.2.8.2.5.3 TABLE 2-121.
     *
     * @return the interval of the airspeed change in knots, negative for a loss and positive for a gain, or
     * {@code null} if unavailable
     */
    public Interval getAirspeedChange() {
        return WxPIREP.airspeedChange(airspeedChangeEncoded);
    }

    /**
     * @return the raw encoded wind shear height field
     */
    public byte getWindShearHeightEncoded() {
        return windShearHeightEncoded;
    }

    /**
     * @return whether the wind shear height is available
     */
    public boolean hasWindShearHeight() {
        return windShearHeightEncoded != 0;
    }

    /**
     * Decode the wind shear height, ED-102B §2.2.3.2.8.2.5.4 TABLE 2-122: the height above ground at which the
     * airspeed change occurred.
     *
     * @return the interval of the height in feet above ground level, or {@code null} if unavailable
     */
    public Interval getWindShearHeight() {
        return WxPIREP.windShearHeight(windShearHeightEncoded);
    }

    /**
     * @return the raw encoded braking action field
     */
    public byte getBrakingActionEncoded() {
        return brakingActionEncoded;
    }

    /**
     * @return the braking action on the runway the runway number and position report, ED-102B §2.2.3.2.8.2.5.5
     * TABLE 2-123
     */
    public BrakingAction getBrakingAction() {
        return BrakingAction.forEncoded(brakingActionEncoded);
    }

    /**
     * @return the raw encoded runway number field
     */
    public byte getRunwayNumberEncoded() {
        return runwayNumberEncoded;
    }

    /**
     * @return whether a runway number from 1 to 36 is available
     */
    public boolean hasRunwayNumber() {
        return getRunwayNumber() != null;
    }

    /**
     * Decode the runway number, ED-102B §2.2.3.2.8.2.5.6 TABLE 2-124: the runway the wind shear and the braking
     * action are reported for.
     *
     * @return the runway number from 1 to 36, or {@code null} if unavailable, reserved or "Withdraw Last"
     * @see #isWithdrawLast()
     */
    public Integer getRunwayNumber() {
        return WxPIREP.runwayNumber(runwayNumberEncoded);
    }

    /**
     * @return true if the runway number field reports "Withdraw Last" (code 63), which withdraws a prior ADS-B PIREP
     * submission, ED-102B §2.2.3.2.8.2.5.6 TABLE 2-124 and Appendix G, §G.7
     */
    public boolean isWithdrawLast() {
        return WxPIREP.isWithdrawLast(runwayNumberEncoded);
    }

    /**
     * @return the raw encoded runway position field
     */
    public byte getRunwayPositionEncoded() {
        return runwayPositionEncoded;
    }

    /**
     * @return the position of the runway, ED-102B §2.2.3.2.8.2.5.7 TABLE 2-125; it means something only along with
     * a runway number, see {@link RunwayPosition}
     */
    public RunwayPosition getRunwayPosition() {
        return RunwayPosition.forEncoded(runwayPositionEncoded);
    }

    /**
     * @return Layer 'C', ED-102B §2.2.3.2.8.2.5.8 to §2.2.3.2.8.2.5.11
     */
    @Override
    public Layer getLayer() {
        return new Layer(layerHeightEncoded, layerThicknessEncoded, layerHeightTypeEncoded, layerCoverageEncoded);
    }

    /**
     * @return the raw encoded flight weather 1 vicinity direction field
     */
    public byte getFlightWeather1VicinityDirectionEncoded() {
        return flightWeather1VicinityDirectionEncoded;
    }

    /**
     * @return the direction from the aircraft to the flight weather 1 condition of the flight weather message,
     * ED-102B §2.2.3.2.8.2.5.12 TABLE 2-126; it means something only if that condition is one in the vicinity, see
     * {@link VicinityDirection}
     */
    public VicinityDirection getFlightWeather1VicinityDirection() {
        return VicinityDirection.forEncoded(flightWeather1VicinityDirectionEncoded);
    }

    /**
     * @return the raw encoded flight weather 2 vicinity direction field
     */
    public byte getFlightWeather2VicinityDirectionEncoded() {
        return flightWeather2VicinityDirectionEncoded;
    }

    /**
     * @return the direction from the aircraft to the flight weather 2 condition of the flight weather message,
     * ED-102B §2.2.3.2.8.2.5.13 TABLE 2-126; it means something only if that condition is one in the vicinity, see
     * {@link VicinityDirection}
     */
    public VicinityDirection getFlightWeather2VicinityDirection() {
        return VicinityDirection.forEncoded(flightWeather2VicinityDirectionEncoded);
    }

    /**
     * @return the raw encoded turbulence type field
     */
    public byte getTurbulenceTypeEncoded() {
        return turbulenceTypeEncoded;
    }

    /**
     * @return the type of the turbulence, ED-102B §2.2.3.2.8.2.5.14 TABLE 2-127
     */
    public TurbulenceType getTurbulenceType() {
        return TurbulenceType.forEncoded(turbulenceTypeEncoded);
    }

    @Override
    public String toString() {
        return "WxPIREPHazardousWeatherMsg{" + super.toString() +
                ", messageSubtype=" + getMessageSubtype() +
                ", icingEncoded=" + icingEncoded +
                ", airspeedChangeEncoded=" + airspeedChangeEncoded +
                ", windShearHeightEncoded=" + windShearHeightEncoded +
                ", brakingActionEncoded=" + brakingActionEncoded +
                ", runwayNumberEncoded=" + runwayNumberEncoded +
                ", runwayPositionEncoded=" + runwayPositionEncoded +
                ", layerHeightEncoded=" + layerHeightEncoded +
                ", layerThicknessEncoded=" + layerThicknessEncoded +
                ", layerHeightTypeEncoded=" + layerHeightTypeEncoded +
                ", layerCoverageEncoded=" + layerCoverageEncoded +
                ", flightWeather1VicinityDirectionEncoded=" + flightWeather1VicinityDirectionEncoded +
                ", flightWeather2VicinityDirectionEncoded=" + flightWeather2VicinityDirectionEncoded +
                ", turbulenceTypeEncoded=" + turbulenceTypeEncoded +
                '}';
    }

}
