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
import de.serosystems.lib1090.exceptions.BadFormatException;
import de.serosystems.lib1090.exceptions.UnspecifiedFormatError;
import de.serosystems.lib1090.msgs.modes.TypeCodedExtendedSquitter;
import de.serosystems.lib1090.msgs.squitter.ModeACodeMsg;

import java.io.Serializable;

/**
 * Decoder for the "Regional Mode A Broadcast", TYPE=23 Subtype=7, of ADS-B versions 0 and 1. ED-102B
 * Appendix N §N.1.3 TABLE N-1 (Format Type Codes for Version 0 through Version 3 Messages) lists it for
 * version 1, the "TEST" message with SUBTYPE=7 of DO-260A. DO-260 Change 1 item (1.7) adds the same
 * message to version 0 as an option for transmit-only Class B1 equipment. Versions 2 and 3 define only
 * Subtype 0 of TYPE 23, the test message, so the decoder dispatches this class for version 0 and version
 * 1 targets only. Since version 0 cannot be told apart from a version not known yet,
 * {@link de.serosystems.lib1090.StatefulModeSDecoder.Builder#decodeBeforeVersionKnown(boolean)} does not
 * affect it.
 * <p>
 * ED-102B does not give the message's layout. DO-260 Change 1 §2.2.3.2.7.4.2 Figure 2.2.3.2.7.4-2 does:
 * the Mode A (4096) code in ME bits 9-21, "C1, A1, C2, A2, C4, A4, ZERO, B1, D1, B2, D2, B4, D4".
 * <p>
 * From version 2 onwards the Mode A code is broadcast in the Aircraft Status Message, TYPE=28
 * Subtype=1, ED-102B §2.2.3.2.7.8.1 Figure 2-20.
 */
public class RegionalModeABroadcastMsg extends TypeCodedExtendedSquitter implements Serializable, ModeACodeMsg, ADSBMsg {

    private static final long serialVersionUID = 5076521250730290369L;

    private byte messageSubtype;
    private short modeACode;

    /**
     * protected no-arg constructor e.g. for serialization with Kryo
     **/
    protected RegionalModeABroadcastMsg() {
    }

    /**
     * @param rawMessage raw ADS-B Mode A code message as hex string
     * @throws BadFormatException     if message has wrong format
     * @throws UnspecifiedFormatError if message format is not further specified
     */
    public RegionalModeABroadcastMsg(String rawMessage) throws BadFormatException, UnspecifiedFormatError {
        this(new TypeCodedExtendedSquitter(rawMessage));
    }

    /**
     * @param rawMessage raw ADS-B Mode A code message as byte array
     * @throws BadFormatException     if message has wrong format
     * @throws UnspecifiedFormatError if message format is not further specified
     */
    public RegionalModeABroadcastMsg(byte[] rawMessage) throws BadFormatException, UnspecifiedFormatError {
        this(new TypeCodedExtendedSquitter(rawMessage));
    }

    /**
     * @param squitter extended squitter which contains this Mode A code message
     * @throws BadFormatException if message has wrong format
     */
    public RegionalModeABroadcastMsg(TypeCodedExtendedSquitter squitter) throws BadFormatException {
        super(squitter);

        if (getFormatTypeCode() != 23)
            throw new BadFormatException("Mode A code messages must have typecode 23");

        BitReader reader = BitReader.forBigEndian(getMessage());
        messageSubtype = reader.readByte(6, 8);
        if (messageSubtype != 7)
            throw new BadFormatException("Mode A code messages must have subtype 7");

        modeACode = reader.readShort(9, 21);
    }

    /**
     * @return the subtype code of the message (should always be 7)
     */
    public byte getSubtype() {
        return messageSubtype;
    }

    /**
     * @return the four-digit Mode A (4096) code
     */
    @Override
    public short getModeACode() {
        return modeACode;
    }

    @Override
    public String toString() {
        return "RegionalModeABroadcastMsg{" + super.toString() +
                ", messageSubtype=" + messageSubtype +
                ", modeACode=" + modeACode +
                '}';
    }

}
