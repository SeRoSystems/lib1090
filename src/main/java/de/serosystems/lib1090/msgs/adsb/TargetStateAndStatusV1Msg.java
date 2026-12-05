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
import de.serosystems.lib1090.decoding.emergency.EmergencyStateV1V2;
import de.serosystems.lib1090.exceptions.BadFormatException;
import de.serosystems.lib1090.exceptions.UnspecifiedFormatError;
import de.serosystems.lib1090.msgs.modes.TypeCodedExtendedSquitter;
import de.serosystems.lib1090.msgs.squitter.EmergencyStateMsg;
import de.serosystems.lib1090.msgs.squitter.NICBaroMsg;
import de.serosystems.lib1090.msgs.squitter.TargetStateAndStatusMsg;

import java.io.Serializable;

/**
 * Decoder for the ADS-B version 1 Target State and Status Message, Subtype=0, as defined in the
 * former standard DO-260A and depicted in ED-102B Appendix N §N.5.2 Figure N-14.
 * This encoding is no longer specified in ED-102B: ED-102B §2.2.3.2.7.1.2 TABLE 2-31 reserves
 * Subtype Code ZERO, noting this coding was defined in RTCA DO-260A, and requires Subtype Code
 * ONE (1) for compliant Transmitting Subsystems; this Subtype=0 format is decoded here only for
 * backward compatibility with legacy transmitters.
 */
public class TargetStateAndStatusV1Msg extends TypeCodedExtendedSquitter implements Serializable, TargetStateAndStatusMsg, EmergencyStateMsg, NICBaroMsg, ADSBMsg {

    private static final long serialVersionUID = 1112214139901070039L;

    private byte verticalDataAvailableAndSourceIndicator;
    private boolean targetAltitudeType;
    private byte targetAltitudeCapability;
    private byte verticalModeIndicator;
    private short targetAltitude;
    private byte horizontalDataAvailableAndSourceIndicator;
    private short targetHeadingTrackAngle;
    private boolean targetHeadingTrackIndicator;
    private byte horizontalModeIndicator;
    private byte nacP;
    private boolean nicBaro;
    private byte sil;
    private boolean capabilityNotTcas;
    private boolean capabilityTcasRaActive;
    private byte emergencyState;

    /**
     * protected no-arg constructor e.g. for serialization with Kryo
     **/
    protected TargetStateAndStatusV1Msg() {
    }

    /**
     * @param rawMessage The full Mode S message in hex representation
     * @throws BadFormatException     if message has the wrong typecode or ADS-B version
     * @throws UnspecifiedFormatError if message format is not further specified
     */
    public TargetStateAndStatusV1Msg(String rawMessage) throws BadFormatException, UnspecifiedFormatError {
        this(new TypeCodedExtendedSquitter(rawMessage));
    }

    /**
     * @param rawMessage The full Mode S message as byte array
     * @throws BadFormatException     if message has the wrong typecode or ADS-B version
     * @throws UnspecifiedFormatError if message format is not further specified
     */
    public TargetStateAndStatusV1Msg(byte[] rawMessage) throws BadFormatException, UnspecifiedFormatError {
        this(new TypeCodedExtendedSquitter(rawMessage));
    }

    /**
     * @param squitter extended squitter which contains this message
     * @throws BadFormatException if message has the wrong typecode
     */
    public TargetStateAndStatusV1Msg(TypeCodedExtendedSquitter squitter) throws BadFormatException {
        super(squitter);

        if (getFormatTypeCode() != 29) {
            throw new BadFormatException("Target state and status messages must have typecode 29");
        }

        BitReader b = BitReader.forBigEndian(getMessage());

        byte subtypeCode = b.readByte(6, 7);
        if (subtypeCode != 0)
            throw new BadFormatException("Target state and status messages must have subtype 0");

        verticalDataAvailableAndSourceIndicator = b.readByte(8, 9);
        targetAltitudeType = b.readBoolean(10);
        targetAltitudeCapability = b.readByte(12, 13);
        verticalModeIndicator = b.readByte(14, 15);
        targetAltitude = b.readShort(16, 25);
        horizontalDataAvailableAndSourceIndicator = b.readByte(26, 27);
        targetHeadingTrackAngle = b.readShort(28, 36);
        targetHeadingTrackIndicator = b.readBoolean(37);
        horizontalModeIndicator = b.readByte(38, 39);
        nacP = b.readByte(40, 43);
        nicBaro = b.readBoolean(44);
        sil = b.readByte(45, 46);
        capabilityNotTcas = b.readBoolean(52);
        capabilityTcasRaActive = b.readBoolean(53);
        emergencyState = b.readByte(54, 56);
    }

    /**
     * @return the raw vertical data available and source indicator value
     */
    public byte getVerticalDataAvailableAndSourceIndicator() {
        return verticalDataAvailableAndSourceIndicator;
    }

    public boolean hasTargetAltitudeCapability() {
        return targetAltitudeCapability != 1 && targetAltitudeCapability != 2;
    }

    @Override
    public boolean hasSelectedAltitude() {
        // codes 1011-1023 are invalid
        return verticalDataAvailableAndSourceIndicator != 0 && targetAltitude <= 1010;
    }

    @Override
    public short getSelectedAltitudeEncoded() {
        return targetAltitude;
    }

    @Override
    public Integer getSelectedAltitude() {
        return hasSelectedAltitude() ? 100 * targetAltitude - 1000 : null;
    }

    @Override
    public boolean hasSelectedHeading() {
        // codes 360-511 are invalid
        return horizontalDataAvailableAndSourceIndicator != 0 && targetHeadingTrackAngle <= 359;
    }

    @Override
    public Float getSelectedHeading() {
        return hasSelectedHeading() ? (float) targetHeadingTrackAngle : null;
    }

    @Override
    public short getSelectedHeadingEncoded() {
        return targetHeadingTrackAngle;
    }

    @Override
    public byte getNACpEncoded() {
        return nacP;
    }

    @Override
    public boolean getBarometricAltitudeIntegrityCode() {
        return nicBaro;
    }

    @Override
    public byte getSILEncoded() {
        return sil;
    }

    /**
     * Version 1 transmits no SIL supplement. It does not leave the basis open either: the probability
     * is per flight hour, which the later versions express by clearing the bit they added.
     *
     * @return false, version 1 having fixed the basis to "per flight hour"
     */
    @Override
    public boolean getSILSupplement() {
        return false;
    }

    /**
     * ME bit 52 of the "Capability/Mode Codes" subfield, inverted: clear means "TCAS/ACAS operational or
     * unknown", set "TCAS/ACAS not operational", ICAO Doc 9871 First Edition §D.2.15.
     *
     * @return true if TCAS/ACAS is operational or its state is unknown, false if it is not operational
     */
    @Override
    public boolean hasOperationalTCAS() {
        return !capabilityNotTcas;
    }

    /**
     * @return true if a TCAS resolution advisory is active
     */
    public boolean hasActiveTCASResolutionAdvisory() {
        return capabilityTcasRaActive;
    }

    @Override
    public byte getEmergencyStateEncoded() {
        return emergencyState;
    }

    @Override
    public EmergencyStateV1V2 getEmergencyState() {
        return EmergencyStateV1V2.forEncoded(emergencyState);
    }

    @Override
    public String toString() {
        return "TargetStateAndStatusV1Msg{" + super.toString() +
                ", verticalDataAvailableAndSourceIndicator=" + verticalDataAvailableAndSourceIndicator +
                ", targetAltitudeType=" + targetAltitudeType +
                ", targetAltitudeCapability=" + targetAltitudeCapability +
                ", verticalModeIndicator=" + verticalModeIndicator +
                ", targetAltitude=" + targetAltitude +
                ", horizontalDataAvailableAndSourceIndicator=" + horizontalDataAvailableAndSourceIndicator +
                ", targetHeadingTrackAngle=" + targetHeadingTrackAngle +
                ", targetHeadingTrackIndicator=" + targetHeadingTrackIndicator +
                ", horizontalModeIndicator=" + horizontalModeIndicator +
                ", nacP=" + nacP +
                ", nicBaro=" + nicBaro +
                ", sil=" + sil +
                ", capabilityNotTcas=" + capabilityNotTcas +
                ", capabilityTcasRaActive=" + capabilityTcasRaActive +
                ", emergencyState=" + emergencyState +
                '}';
    }

}
