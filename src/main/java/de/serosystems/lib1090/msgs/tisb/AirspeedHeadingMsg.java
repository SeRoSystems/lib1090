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

package de.serosystems.lib1090.msgs.tisb;

import de.serosystems.lib1090.decoding.BitReader;
import de.serosystems.lib1090.exceptions.BadFormatException;
import de.serosystems.lib1090.exceptions.UnspecifiedFormatError;
import de.serosystems.lib1090.msgs.adsb.AirborneOperationalStatusV1Msg;
import de.serosystems.lib1090.msgs.adsb.AirborneOperationalStatusV2Msg;
import de.serosystems.lib1090.msgs.modes.TypeCodedExtendedSquitter;
import de.serosystems.lib1090.msgs.squitter.NACpMsg;

import java.io.Serializable;

/**
 * Decoder for TIS-B airspeed+heading message (subtype 3/4). ED-102B §2.2.3.2.2 TABLE 2-10 reserves
 * these subtype codes for backward compatibility only and no longer defines their content — ED-102B
 * §2.2.3.2.6.5 states the corresponding ADS-B subtypes are "not specified for Subtypes 3, 4, 5, 6 or 7".
 * This format is therefore no longer specified in ED-102B; the applicable reference is the former
 * ED-102A §2.2.17.3.4 Figure 2-30 (TIS-B Velocity Message, Subtypes 3 &amp; 4) — Figure 2-29 in the
 * same section instead covers Subtypes 1 &amp; 2 (Velocity Over Ground).
 */
public class AirspeedHeadingMsg extends TypeCodedExtendedSquitter implements Serializable, AirborneVelocityMsg, de.serosystems.lib1090.msgs.squitter.AirspeedHeadingMsg, TISBMsg, NACpMsg {

    private static final long serialVersionUID = -8123616227800921480L;

    private byte messageSubtype;
    private boolean imf;
    private byte nacp;

    private boolean verticalRateDown; // 0 = up, 1 = down
    private short verticalRateEncoded; // raw encoded vertical rate field

    private boolean headingStatusBit;
    private short headingEncoded; // raw encoded heading field
    private boolean trueAirspeed; // 0 = indicated AS, 1 = true AS
    private short airspeedEncoded; // raw encoded airspeed field

    private boolean geoFlag;
    private boolean diffBaroAltNegative;
    private short diffBaroAltEncoded;
    private boolean nicSupplementA;
    private byte nacv;
    private byte sil;
    private boolean magneticHeading;

    /**
     * protected no-arg constructor e.g. for serialization with Kryo
     **/
    protected AirspeedHeadingMsg() {
    }

    /**
     * @param rawMessage raw TIS-B velocity message as hex string
     * @throws BadFormatException     if message has wrong format
     * @throws UnspecifiedFormatError if message format is not further specified
     *                                subtype 3/4 is no longer specified in ED-102B
     */
    public AirspeedHeadingMsg(String rawMessage) throws BadFormatException, UnspecifiedFormatError {
        this(new TypeCodedExtendedSquitter(rawMessage));
    }

    /**
     * @param rawMessage raw TIS-B velocity message as byte array
     * @throws BadFormatException     if message has wrong format
     * @throws UnspecifiedFormatError if message format is not further specified
     *                                subtype 3/4 is no longer specified in ED-102B
     */
    public AirspeedHeadingMsg(byte[] rawMessage) throws BadFormatException, UnspecifiedFormatError {
        this(new TypeCodedExtendedSquitter(rawMessage));
    }

    /**
     * @param squitter extended squitter containing the velocity message
     * @throws BadFormatException if message has wrong format
     */
    public AirspeedHeadingMsg(TypeCodedExtendedSquitter squitter) throws BadFormatException {
        super(squitter);

        if (getDownlinkFormat() != 18)
            throw new BadFormatException("TIS-B messages must have downlink format 18");

        if (getFormatTypeCode() != 19)
            throw new BadFormatException("TIS-B Airborne Velocity messages must have typecode 19");

        // ED-102B §2.2.17.2 TABLE 2-184
        if (getFirstField() != 2 && getFirstField() != 5)
            throw new BadFormatException("TIS-B messages must have CF value 2 or 5");

        BitReader br = BitReader.forBigEndian(getMessage());

        messageSubtype = br.readByte(6, 8);
        if (messageSubtype != 3 && messageSubtype != 4)
            throw new BadFormatException("Airspeed And Heading messages must have subtype 3 or 4");

        imf = br.readBoolean(9);
        nacp = br.readByte(10, 13);

        headingStatusBit = br.readBoolean(14);
        headingEncoded = br.readShort(15, 24);

        trueAirspeed = br.readBoolean(25);
        airspeedEncoded = br.readShort(26, 35);

        // the GEO flag: the vertical rate source as in ADS-B, and the layout of ME bits 48-56
        geoFlag = br.readBoolean(36);

        verticalRateDown = br.readBoolean(37);
        verticalRateEncoded = br.readShort(38, 46);

        // outside the geo flag's reach: the supplement is carried whichever way the bits below go
        nicSupplementA = br.readBoolean(47);

        if (geoFlag) {
            diffBaroAltNegative = br.readBoolean(49);
            diffBaroAltEncoded = br.readByte(50, 56);
        } else {
            nacv = br.readByte(48, 50);
            sil = br.readByte(51, 52);
            magneticHeading = br.readBoolean(55);
        }
    }

    @Override
    public boolean getIMF() {
        return imf;
    }

    @Override
    public boolean hasGeoFlag() {
        return geoFlag;
    }

    @Override
    public boolean hasHeadingStatusFlag() {
        return headingStatusBit;
    }

    @Override
    public short getHeadingEncoded() {
        return headingEncoded;
    }

    @Override
    public boolean isTrueAirspeed() {
        return trueAirspeed;
    }

    @Override
    public short getAirspeedEncoded() {
        return airspeedEncoded;
    }

    @Override
    public boolean isSupersonic() {
        return messageSubtype == 4;
    }

    @Override
    public boolean isVerticalRateDown() {
        return verticalRateDown;
    }

    @Override
    public short getVerticalRateEncoded() {
        return verticalRateEncoded;
    }

    /**
     * ME bit 36, which the TIS-B velocity message figure labels "GEO Flag" (ED-102B FIGURE 2-55, ED-102A
     * Figure 2-29), and which ED-102B §2.2.17.3.4.1 decodes as the ADS-B "Source Bit for Vertical Rate": set
     * means a barometric vertical rate, ED-102B TABLE 2-23. The same bit also selects what ME bits 48-56 carry, the
     * difference from barometric altitude when set, NACv and SIL when clear.
     *
     * @return true if the vertical rate is from a barometric source
     */
    @Override
    public boolean isBarometricVerticalSpeed() {
        return geoFlag;
    }

    @Override
    public short getDiffBaroAltEncoded() {
        return diffBaroAltEncoded;
    }

    @Override
    public boolean isDiffBaroAltNegative() {
        return diffBaroAltNegative;
    }

    @Override
    public Byte getNACvEncoded() {
        return hasGeoFlag() ? null : nacv;
    }

    /**
     * NIC supplement A, ME bit 47. The standard has it read together with the Message TYPE Code to
     * decode the NIC of this target's airborne and surface position messages, which is why a
     * receiver keeps it per target rather than per message.
     *
     * @return the NIC supplement A bit
     */
    public boolean getNICSupplementA() {
        return nicSupplementA;
    }

    /**
     * The Navigation Accuracy Category for Position, ME bits 10-13, ED-102B §2.2.17.3.4.4: TIS-B carries it in the
     * velocity message for the target's airborne and surface position messages, and it is decoded as the NACp of the
     * aircraft operational status message, TABLE 2-68.
     *
     * @return the raw encoded NACp (no unit), comparable to NACp in {@link AirborneOperationalStatusV2Msg} and
     * {@link AirborneOperationalStatusV1Msg}
     */
    public byte getNACpEncoded() {
        return nacp;
    }

    @Override
    public Byte getSILEncoded() {
        return hasGeoFlag() ? null : sil;
    }

    /**
     * According to ED-102B §2.2.3.2.7.2.13 TABLE 2-73
     *
     * @return true if horizontal reference direction is magnet north; false if true north; null if info not available
     */
    public Boolean isHeadingReferencedToMagneticNorth() {
        return hasGeoFlag() ? null : magneticHeading;
    }

    @Override
    public String toString() {
        return "AirspeedHeadingMsg{" + super.toString() +
                ", messageSubtype=" + messageSubtype +
                ", imf=" + imf +
                ", nacp=" + nacp +
                ", nicSupplementA=" + nicSupplementA +
                ", verticalRateDown=" + verticalRateDown +
                ", verticalRateEncoded=" + verticalRateEncoded +
                ", headingStatusBit=" + headingStatusBit +
                ", headingEncoded=" + headingEncoded +
                ", trueAirspeed=" + trueAirspeed +
                ", airspeedEncoded=" + airspeedEncoded +
                ", geoFlag=" + geoFlag +
                ", diffBaroAltNegative=" + diffBaroAltNegative +
                ", diffBaroAltEncoded=" + diffBaroAltEncoded +
                ", nacv=" + nacv +
                ", sil=" + sil +
                ", magneticHeading=" + magneticHeading +
                '}';
    }

}
