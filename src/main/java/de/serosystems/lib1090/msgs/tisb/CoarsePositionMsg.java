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

import de.serosystems.lib1090.Position;
import de.serosystems.lib1090.cpr.CPREncodedPosition;
import de.serosystems.lib1090.decoding.Altitude;
import de.serosystems.lib1090.decoding.BitReader;
import de.serosystems.lib1090.decoding.Bound;
import de.serosystems.lib1090.decoding.Interval;
import de.serosystems.lib1090.exceptions.BadFormatException;
import de.serosystems.lib1090.exceptions.UnspecifiedFormatError;
import de.serosystems.lib1090.msgs.modes.ExtendedSquitter;
import de.serosystems.lib1090.msgs.squitter.AltitudeCodeMsg;
import de.serosystems.lib1090.msgs.squitter.IMFMsg;
import de.serosystems.lib1090.msgs.squitter.PositionMsg;
import de.serosystems.lib1090.msgs.squitter.SurveillanceStatusMsg;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

/**
 * Decoder for TIS-B coarse position, formerly ED-102A §2.2.17.3.5 Figure 2-31. This TIS-B
 * message format has been removed from ED-102B. Its ME field has no format type code.
 * <p>
 * The format is not related to that of the airborne position message, but its surveillance status and its
 * pressure altitude are decoded as specified for that message, ED-102A §2.2.17.3.5.1 and §2.2.17.3.5.4. So it
 * reports them through the same interfaces, {@link SurveillanceStatusMsg} and {@link AltitudeCodeMsg}.
 */
public class CoarsePositionMsg extends ExtendedSquitter
        implements Serializable, PositionMsg, SurveillanceStatusMsg, AltitudeCodeMsg, IMFMsg, TISBMsg {

    private static final long serialVersionUID = 6920442725399745427L;

    private boolean imf;
    private byte surveillanceStatus;
    private byte svid;
    private short altitudeEncoded;
    private boolean groundTrackStatus;
    private byte groundTrackAngle;
    private byte groundSpeed;
    private CPREncodedPosition position;

    /**
     * protected no-arg constructor e.g. for serialization with Kryo
     **/
    protected CoarsePositionMsg() {
    }

    /**
     * @param rawMessage raw TIS-B coarse position message as hex string
     * @param timestamp  timestamp for this position message
     * @throws BadFormatException     if message has wrong format
     * @throws UnspecifiedFormatError if message format is not further specified
     */
    public CoarsePositionMsg(String rawMessage, Instant timestamp) throws BadFormatException, UnspecifiedFormatError {
        this(new ExtendedSquitter(rawMessage), timestamp);
    }

    /**
     * @param rawMessage raw TIS-B coarse position message as byte array
     * @param timestamp  timestamp for this position message
     * @throws BadFormatException     if message has wrong format
     * @throws UnspecifiedFormatError if message format is not further specified
     */
    public CoarsePositionMsg(byte[] rawMessage, Instant timestamp) throws BadFormatException, UnspecifiedFormatError {
        this(new ExtendedSquitter(rawMessage), timestamp);
    }

    /**
     * @param squitter  extended squitter containing the TIS-B position and velocity in low resolution
     * @param timestamp timestamp for this position message
     * @throws BadFormatException if message has wrong format
     */
    public CoarsePositionMsg(ExtendedSquitter squitter, Instant timestamp) throws BadFormatException {
        super(squitter);

        // ED-102A §2.2.17.2 Figure 2-25 and TABLE 2-110
        if (getDownlinkFormat() != 18)
            throw new BadFormatException("TIS-B messages must have downlink format 18");
        if (getFirstField() != 3)
            throw new BadFormatException("TIS-B Coarse Position messages must have CF value 3");

        BitReader br = BitReader.forBigEndian(getMessage());

        imf = br.readBoolean(1);
        surveillanceStatus = br.readByte(2, 3);
        svid = br.readByte(4, 7);
        altitudeEncoded = br.readShort(8, 19);
        groundTrackStatus = br.readBoolean(20);
        groundTrackAngle = br.readByte(21, 25);
        groundSpeed = br.readByte(26, 31);

        boolean cprFormat = br.readBoolean(32);
        short cprEncodedLat = br.readShort(33, 44);
        short cprEncodedLon = br.readShort(45, 56);

        position = CPREncodedPosition.ofAirborne(12, cprFormat, cprEncodedLat, cprEncodedLon,
                Objects.requireNonNull(timestamp, "timestamp"));
    }

    @Override
    public boolean getIMF() {
        return imf;
    }

    /**
     * @return the surveillance status, ME bits 2-3, decoded as specified for the airborne position message,
     * ED-102A §2.2.17.3.5.1
     * @see #getSurveillanceStatusDescription()
     */
    @Override
    public byte getSurveillanceStatusEncoded() {
        return surveillanceStatus;
    }

    /**
     * @return ID to identify TIS-B site
     */
    public byte getServiceVolumeID() {
        return svid;
    }

    /**
     * @return ground track angle in degrees clockwise from true north
     */
    public Float getGroundTrackAngle() {
        if (!groundTrackStatus) return null;
        return groundTrackAngle * 11.25f;
    }

    /**
     * @return the ground speed as transmitted, ME bits 26-31, ED-102A §2.2.17.3.5.7 Table 2-111
     */
    public byte getGroundSpeedEncoded() {
        return groundSpeed;
    }

    /**
     * The ground speed in knots, ED-102A §2.2.17.3.5.7 Table 2-111: code 1 is below 16 kt, code n from 2 to 62 at least
     * 16 + (n - 2) * 32 kt and below 16 + (n - 1) * 32 kt, and code 63 at least 1968 kt, with no upper end.
     *
     * @return the ground speed in knots, or null if no ground speed information is available (code 0)
     */
    public Interval getGroundSpeed() {
        if (groundSpeed == 0) return null;
        if (groundSpeed == 1) return Interval.of(Bound.AT_LEAST, 0, Bound.BELOW, 16);
        if (groundSpeed == 63) return Interval.of(Bound.AT_LEAST, 1968, Bound.NONE, 0);
        return Interval.of(Bound.AT_LEAST, 16 + (groundSpeed - 2) * 32, Bound.BELOW, 16 + (groundSpeed - 1) * 32);
    }

    @Override
    public boolean hasValidPosition() {
        return true;
    }

    @Override
    public CPREncodedPosition getCPREncodedPosition() {
        return position;
    }

    /**
     * @return the 12-bit pressure altitude field, ME bits 8-19, decoded as specified for the airborne position
     * message, ED-102A §2.2.17.3.5.4
     */
    @Override
    public short getAltitudeEncoded() {
        return altitudeEncoded;
    }

    @Override
    public boolean hasValidAltitude() {
        return Altitude.valid12BitAltitude(altitudeEncoded);
    }

    @Override
    public Integer getAltitude() {
        return Altitude.decode12BitAltitude(altitudeEncoded);
    }

    @Override
    public Position.AltitudeType getAltitudeType() {
        return Position.AltitudeType.BAROMETRIC_ALTITUDE;
    }

    @Override
    public String toString() {
        return "CoarsePositionMsg{" + super.toString() +
                ", imf=" + imf +
                ", surveillanceStatus=" + surveillanceStatus +
                ", svid=" + svid +
                ", altitudeEncoded=" + altitudeEncoded +
                ", groundTrackStatus=" + groundTrackStatus +
                ", groundTrackAngle=" + getGroundTrackAngle() +
                ", groundSpeed=" + getGroundSpeed() +
                ", position=" + position +
                '}';
    }

}
