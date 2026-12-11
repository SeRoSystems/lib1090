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

package de.serosystems.lib1090.msgs;

import de.serosystems.lib1090.Tools;
import de.serosystems.lib1090.decoding.BitReader;
import de.serosystems.lib1090.exceptions.BadFormatException;
import de.serosystems.lib1090.exceptions.UnspecifiedFormatError;

import java.io.Serializable;
import java.util.Arrays;

/**
 * Decoder for Mode S replies, as defined in ICAO Annex 10 Volume IV §3.1.2 (Mode S).
 */
public class ModeSDownlinkMsg implements Serializable {

    private static final long serialVersionUID = 4487016880104756846L;

    private byte downlinkFormat; // 0-24
    private byte firstField; // the 3 bits after downlink format, the 5 bits after DF and spare for DF 24
    private byte[] payload; // 3 or 10 bytes
    private int parity; // 3 bytes
    private boolean crcRemoved;

    private QualifiedAddress address;

    /*
     * Static fields and functions
     */

    /**
     * CRC Polynomial as of ICAO Annex 10 Volume IV, without leading coefficient.
     */
    public static final int CRC_POLYNOMIAL = 0xfff409;

    /**
     * Precomputed CRC table.
     * For an element CRC_TABLE[i]=j, interpret the bits (MSB = leading coefficient)
     * of index i as coefficients of a polynomial in group F2[X] and multiply it by X^24.
     * Then j is the remainder when dividing this polynomial by the generator polynomial defined by ICAO Annex 10 Volume IV.
     */
    private static final int[] CRC_TABLE = new int[]{
            0x000000, 0xfff409, 0x001c1b, 0xffe812, 0x003836, 0xffcc3f, 0x00242d, 0xffd024,
            0x00706c, 0xff8465, 0x006c77, 0xff987e, 0x00485a, 0xffbc53, 0x005441, 0xffa048,
            0x00e0d8, 0xff14d1, 0x00fcc3, 0xff08ca, 0x00d8ee, 0xff2ce7, 0x00c4f5, 0xff30fc,
            0x0090b4, 0xff64bd, 0x008caf, 0xff78a6, 0x00a882, 0xff5c8b, 0x00b499, 0xff4090,
            0x01c1b0, 0xfe35b9, 0x01ddab, 0xfe29a2, 0x01f986, 0xfe0d8f, 0x01e59d, 0xfe1194,
            0x01b1dc, 0xfe45d5, 0x01adc7, 0xfe59ce, 0x0189ea, 0xfe7de3, 0x0195f1, 0xfe61f8,
            0x012168, 0xfed561, 0x013d73, 0xfec97a, 0x01195e, 0xfeed57, 0x010545, 0xfef14c,
            0x015104, 0xfea50d, 0x014d1f, 0xfeb916, 0x016932, 0xfe9d3b, 0x017529, 0xfe8120,
            0x038360, 0xfc7769, 0x039f7b, 0xfc6b72, 0x03bb56, 0xfc4f5f, 0x03a74d, 0xfc5344,
            0x03f30c, 0xfc0705, 0x03ef17, 0xfc1b1e, 0x03cb3a, 0xfc3f33, 0x03d721, 0xfc2328,
            0x0363b8, 0xfc97b1, 0x037fa3, 0xfc8baa, 0x035b8e, 0xfcaf87, 0x034795, 0xfcb39c,
            0x0313d4, 0xfce7dd, 0x030fcf, 0xfcfbc6, 0x032be2, 0xfcdfeb, 0x0337f9, 0xfcc3f0,
            0x0242d0, 0xfdb6d9, 0x025ecb, 0xfdaac2, 0x027ae6, 0xfd8eef, 0x0266fd, 0xfd92f4,
            0x0232bc, 0xfdc6b5, 0x022ea7, 0xfddaae, 0x020a8a, 0xfdfe83, 0x021691, 0xfde298,
            0x02a208, 0xfd5601, 0x02be13, 0xfd4a1a, 0x029a3e, 0xfd6e37, 0x028625, 0xfd722c,
            0x02d264, 0xfd266d, 0x02ce7f, 0xfd3a76, 0x02ea52, 0xfd1e5b, 0x02f649, 0xfd0240,
            0x0706c0, 0xf8f2c9, 0x071adb, 0xf8eed2, 0x073ef6, 0xf8caff, 0x0722ed, 0xf8d6e4,
            0x0776ac, 0xf882a5, 0x076ab7, 0xf89ebe, 0x074e9a, 0xf8ba93, 0x075281, 0xf8a688,
            0x07e618, 0xf81211, 0x07fa03, 0xf80e0a, 0x07de2e, 0xf82a27, 0x07c235, 0xf8363c,
            0x079674, 0xf8627d, 0x078a6f, 0xf87e66, 0x07ae42, 0xf85a4b, 0x07b259, 0xf84650,
            0x06c770, 0xf93379, 0x06db6b, 0xf92f62, 0x06ff46, 0xf90b4f, 0x06e35d, 0xf91754,
            0x06b71c, 0xf94315, 0x06ab07, 0xf95f0e, 0x068f2a, 0xf97b23, 0x069331, 0xf96738,
            0x0627a8, 0xf9d3a1, 0x063bb3, 0xf9cfba, 0x061f9e, 0xf9eb97, 0x060385, 0xf9f78c,
            0x0657c4, 0xf9a3cd, 0x064bdf, 0xf9bfd6, 0x066ff2, 0xf99bfb, 0x0673e9, 0xf987e0,
            0x0485a0, 0xfb71a9, 0x0499bb, 0xfb6db2, 0x04bd96, 0xfb499f, 0x04a18d, 0xfb5584,
            0x04f5cc, 0xfb01c5, 0x04e9d7, 0xfb1dde, 0x04cdfa, 0xfb39f3, 0x04d1e1, 0xfb25e8,
            0x046578, 0xfb9171, 0x047963, 0xfb8d6a, 0x045d4e, 0xfba947, 0x044155, 0xfbb55c,
            0x041514, 0xfbe11d, 0x04090f, 0xfbfd06, 0x042d22, 0xfbd92b, 0x043139, 0xfbc530,
            0x054410, 0xfab019, 0x05580b, 0xfaac02, 0x057c26, 0xfa882f, 0x05603d, 0xfa9434,
            0x05347c, 0xfac075, 0x052867, 0xfadc6e, 0x050c4a, 0xfaf843, 0x051051, 0xfae458,
            0x05a4c8, 0xfa50c1, 0x05b8d3, 0xfa4cda, 0x059cfe, 0xfa68f7, 0x0580e5, 0xfa74ec,
            0x05d4a4, 0xfa20ad, 0x05c8bf, 0xfa3cb6, 0x05ec92, 0xfa189b, 0x05f089, 0xfa0480,
    };

    /**
     * Interpret a given message as coefficients of a polynomial of group F2[X], multiplied by X^24.
     * Then compute the remainder when dividing that polynomial by the CRC generator polynomial defined by ICAO Annex 10 Volume IV.<br>
     * Note: multiplying the polynomial with X^24 has the same effect as appending 24 zero bits (i.e. zero 3 bytes) to the message.
     * The payload given into this function does not include the parity, thus this is exactly what we want here.<br>
     * We used a LUT optimized implementation of<br>
     * <a href="http://www.eurocontrol.int/eec/gallery/content/public/document/eec/report/1994/022_CRC_calculations_for_Mode_S.pdf">an algorithm described here</a>.
     *
     * @param msg raw message as byte array
     * @return parity field as 24 bit integer
     */
    public static int calcParityInt(byte[] msg) {
        int remainder = 0;
        for (byte b : msg) remainder = crcUpdate(remainder, b);
        // return remainder and omit overflowing bits
        return remainder & 0xffffff;
    }

    /**
     * One step of {@link #calcParityInt(byte[])}: the remainder after another byte of the message.
     *
     * @param remainder the remainder so far, possibly with overflowing bits above the 24th
     * @param b         the next byte of the message
     * @return the new remainder, possibly with overflowing bits above the 24th
     */
    private static int crcUpdate(int remainder, byte b) {
        assert CRC_TABLE.length == 1 << 8;
        /* multiply remainder by X^8, creating a polynomial that has potentially a degree higher than 24.
           We split the remainder into a polynomial of those leading monomials (called dividend) and the rest (will be the new remainder).
           Furthermore, we add another 8 coefficients (corresponds to one byte) from the message.
           As we multiply those 8 coefficients by X^24, they will add to the dividend.
           Note: we have precomputed the outcome of this division in the lookup table.
         */
        int dividend = remainder >>> (24 - 8); // extract leading coefficients that will have higher degree than 24 after multiplication
        dividend = (dividend ^ b) & 0xff; // add new 8 coefficients (and remove some bits that are not 0 due to overflows and sign extension)
        remainder <<= 8; // multiply by X^8
        return remainder ^ CRC_TABLE[dividend]; // compute remainder (i.e. look it up), then subtract it.
    }

    /**
     * See {@link #calcParityInt(byte[])}. This function converts the integer to a 3 byte array.
     * Deprecated, kept for compatibility.
     *
     * @param msg raw message as byte array
     * @return parity field as 3 byte array.
     */
    @Deprecated
    public static byte[] calcParity(byte[] msg) {
        int parity = calcParityInt(msg);
        return new byte[]{
                (byte) ((parity >> 16) & 0xff),
                (byte) ((parity >> 8) & 0xff),
                (byte) (parity & 0xff)
        };
    }

    public static int getExpectedLength(byte downlinkFormat) {
        if (downlinkFormat < 16) return 7;
        else return 14;
    }

    /**
     * protected no-arg constructor e.g. for serialization with Kryo
     **/
    protected ModeSDownlinkMsg() {
    }

    /**
     * NOTE: use this method only for CF 2, 5, and 6
     *
     * @return the IMF field from TIS-B and ADS-R messages or null if unknown
     */
    private static Boolean extractIMF(byte[] payload) {
        // format type code
        int ftc = (payload[3] >>> 3) & 0x1F;

        boolean imf;
        if (ftc >= 9 && ftc <= 18 || ftc >= 20 && ftc <= 22)
            // airborne position
            imf = (payload[3] & 0x1) == 1;
        else if (ftc >= 5 && ftc <= 8)
            // surface position
            imf = ((payload[5] >>> 3) & 0x1) == 1;
        else if (ftc >= 1 && ftc <= 4)
            // ID and category -> no IMF, always ICAO 24
            imf = false; // -> will result in ICAO 24
        else if (ftc == 19)
            // velocity / airspeed
            imf = (payload[4] & 0x80) != 0;
        else if (ftc == 26)
            // Wx AIREP
            imf = (payload[9] & 0x1) != 0;
        else if (ftc == 28)
            // emergency and prio status
            imf = (payload[9] & 0x1) != 0;
        else if (ftc == 29)
            // target state and status
            imf = (payload[9] & 0x20) != 0;
        else if (ftc == 31)
            // operational status
            imf = (payload[9] & 0x1) != 0;

        else return null;

        return imf;
    }

    /**
     *
     * @param reply the bytes of the reply
     * @param crcRemoved whether the CRC has already been removed from the parity field, leaving only the address
     *                   or interrogator code overlaid on it
     * @throws BadFormatException     if message has invalid length or downlink format
     * @throws UnspecifiedFormatError if message format is not further specified
     */
    public ModeSDownlinkMsg(byte[] reply, boolean crcRemoved) throws BadFormatException, UnspecifiedFormatError {
        // check format invariants
        this.crcRemoved = crcRemoved;

        if (reply.length != 7 && reply.length != 14) // initial test
            throw new BadFormatException("Raw message has an invalid length of " + reply.length);

        downlinkFormat = reply[0];
        firstField = (byte) (downlinkFormat & 0x7);
        downlinkFormat = (byte) (downlinkFormat >>> 3 & 0x1F);

        // DF 24 is a special case: its DF field is only the two bits 11, followed by a spare bit and the
        // KE and ND fields, which firstField keeps so that the first byte can be rebuilt from both fields
        if (downlinkFormat > 23) {
            // verify that the third most significant bit is 0 (DF=24 is 11000)
            if ((downlinkFormat & 0b00000100) != 0) {
                throw new BadFormatException("Third MSB of Comm-D Extended Length Message must be 0");
            }

            downlinkFormat = 24;
            firstField = (byte) (reply[0] & 0x1F);
        }

        int expectedLength = getExpectedLength(downlinkFormat);
        if (reply.length != expectedLength) {
            throw new BadFormatException("Downlink format " + downlinkFormat + " has length " + expectedLength +
                    ", but only " + reply.length + " bytes provided");
        }

        // extract payload
        payload = Arrays.copyOfRange(reply, 1, reply.length - 3);

        // extract parity field
        parity = (reply[reply.length - 3] & 0xff) << 16 | (reply[reply.length - 2] & 0xff) << 8 |
                (reply[reply.length - 1] & 0xff);

        // extract ICAO24 address
        QualifiedAddress.Type type = null;
        int addr = 0;
        switch (downlinkFormat) {
            case 0: // Short air-air (ACAS)
            case 4: // Short altitude reply
            case 5: // Short identity reply
            case 16: // Long air-air (ACAS)
            case 20: // Long Comm-B, altitude reply
            case 21: // Long Comm-B, identity reply
            case 24: // Long Comm-D (ELM)
                addr = getOverlay();
                break;

            case 11: // all call replies
            case 17:
            case 18:
            case 19: // Extended squitter
                addr = (payload[0] & 0xff) << 16 | (payload[1] & 0xff) << 8 | (payload[2] & 0xff);

                if (downlinkFormat == 18 && firstField == 7)
                    throw new UnspecifiedFormatError("Got invalid (reserved) format");

                break;

            default: // unknown downlink format
                // throw exception
                throw new BadFormatException("Invalid downlink format " + downlinkFormat + " detected.");
        }

        // determine address type according to ED-102B §2.2.3.2.1.5 TABLE 2-8, "Determining the Type of
        // Address in the AA Field", and address source as per QualifiedAddress.Source. For DF=18 with
        // CF=2 and IMF=1, and with CF=3, which ED-102B reserves, the address type follows ED-102A
        // Table 2-11 instead: only version 2 TIS-B sends them, and the decoder decodes them only in its
        // TIS-B v2 compatibility mode (see StatefulModeSDecoder.Builder#tisbV2CompatibilityMode). DF=19 is
        // not in that table, and ICAO Annex 10 Volume IV §3.1.2.8.8 defines only its AF field, so its AA field
        // is reserved, whatever the AF (see #assumingAdsbAddress())
        QualifiedAddress.Source source;
        if (downlinkFormat == 18) {
            // check CF
            switch (firstField) {
                case 0:
                    type = QualifiedAddress.Type.ICAO24;
                    source = QualifiedAddress.Source.NON_TRANSPONDER;
                    break;
                case 1:
                    type = QualifiedAddress.Type.ANONYMOUS;
                    source = QualifiedAddress.Source.NON_TRANSPONDER;
                    break;
                case 2:
                case 5:
                case 6:
                    source = firstField == 6 ? QualifiedAddress.Source.ADS_R : QualifiedAddress.Source.TIS_B;
                    Boolean imf = extractIMF(payload);
                    if (imf == null)
                        type = QualifiedAddress.Type.UNKNOWN;
                    else if (firstField == 2) // TIS-B
                        type = imf ? QualifiedAddress.Type.MODEA_TRACK : QualifiedAddress.Type.ICAO24;
                    else if (firstField == 5) // TIS-B
                        type = imf ? QualifiedAddress.Type.RESERVED : QualifiedAddress.Type.NON_ICAO;
                    else // firstField == 6 // ADS-R
                        type = imf ? QualifiedAddress.Type.ANONYMOUS : QualifiedAddress.Type.ICAO24;
                    break;
                case 3:
                    // coarse position
                    source = QualifiedAddress.Source.TIS_B;
                    if ((payload[3] & 0x80) == 0) // IMF field
                        type = QualifiedAddress.Type.ICAO24;
                    else
                        type = QualifiedAddress.Type.MODEA_TRACK;

                    break;
                case 4:
                    type = QualifiedAddress.Type.TISB_MANAGEMENT_INFO;
                    source = QualifiedAddress.Source.TIS_B;
                    break;
                default: // CF=7 has been rejected above, so this cannot happen
                    throw new IllegalStateException("unexpected CF " + firstField);
            }
        } else if (downlinkFormat == 19) {
            type = QualifiedAddress.Type.RESERVED;
            source = QualifiedAddress.Source.TRANSPONDER;
        } else {
            type = QualifiedAddress.Type.ICAO24;
            source = QualifiedAddress.Source.TRANSPONDER;
        }

        address = new QualifiedAddress(addr, type, source);
    }

    /**
     * We assume the following message format:<br>
     * | DF (5) | FF (3) | Payload (24/80) | PI/AP (24) |
     *
     * @param rawMessage Mode S message as byte array
     * @throws BadFormatException     if message has invalid length or payload does
     *                                not match specification or parity has invalid length
     * @throws UnspecifiedFormatError if message format is not further specified
     */
    public ModeSDownlinkMsg(byte[] rawMessage) throws BadFormatException, UnspecifiedFormatError {
        this(rawMessage, false);
    }

    /**
     * We assume the following message format:<br>
     * | DF (5) | FF (3) | Payload (24/80) | PI/AP (24) |
     *
     * @param rawMessage Mode S message in hex representation
     * @throws BadFormatException     if message is no hex string of even length, has invalid length or payload does
     *                                not match specification or parity has invalid length
     * @throws UnspecifiedFormatError if message format is not further specified
     */
    public ModeSDownlinkMsg(String rawMessage) throws BadFormatException, UnspecifiedFormatError {
        this(parseHex(rawMessage), false);
    }

    /**
     * We assume the following message format:<br>
     * | DF (5) | FF (3) | Payload (24/80) | PI/AP (24) |
     *
     * @param rawMessage Mode S message in hex representation
     * @param crcRemoved whether the CRC has already been removed from the parity field, leaving only the address or
     *                   interrogator code overlaid on it
     * @throws BadFormatException     if message is no hex string of even length, has invalid length or payload does
     *                                not match specification or parity has invalid length
     * @throws UnspecifiedFormatError if message format is not further specified
     */
    public ModeSDownlinkMsg(String rawMessage, boolean crcRemoved) throws BadFormatException, UnspecifiedFormatError {
        this(parseHex(rawMessage), crcRemoved);
    }

    private static byte[] parseHex(String rawMessage) throws BadFormatException {
        try {
            return Tools.hexStringToByteArray(rawMessage);
        } catch (IllegalArgumentException e) {
            throw new BadFormatException(e.getMessage(), rawMessage);
        }
    }

    /**
     * Copy constructor for subclasses
     *
     * @param reply instance of ModeSReply to copy from
     */
    public ModeSDownlinkMsg(ModeSDownlinkMsg reply) {
        downlinkFormat = reply.downlinkFormat;
        firstField = reply.firstField;
        payload = reply.payload;
        parity = reply.parity;
        crcRemoved = reply.crcRemoved;
        address = reply.address;
    }

    /**
     * Copy of a reply with another address
     *
     * @param reply   instance of ModeSReply to copy from
     * @param address the address of the copy
     */
    private ModeSDownlinkMsg(ModeSDownlinkMsg reply, QualifiedAddress address) {
        this(reply);
        this.address = address;
    }

    /**
     * This reply with its AA field taken as the 24-bit ICAO address of a transponder, as ED-102A Figure 2-2 NOTE 3
     * does for DF=19 with AF=0. ED-102B and ICAO Annex 10 Volume IV do not define these bits, so {@link #getAddress()}
     * types them {@link QualifiedAddress.Type#RESERVED}; whether the assumption holds, the reply does not tell. The
     * result is a plain reply, to be decoded again.
     *
     * @return a copy of this reply with address type {@link QualifiedAddress.Type#ICAO24}
     * @throws BadFormatException if this is not DF=19 with AF=0
     */
    public ModeSDownlinkMsg assumingAdsbAddress() throws BadFormatException {
        if (downlinkFormat != 19 || firstField != 0)
            throw new BadFormatException("Not DF=19 with AF=0");
        return new ModeSDownlinkMsg(this, new QualifiedAddress(address.getAddress(),
                QualifiedAddress.Type.ICAO24, QualifiedAddress.Source.TRANSPONDER));
    }


    /**
     * @return downlink format of the Mode S reply
     */
    public byte getDownlinkFormat() {
        return downlinkFormat;
    }

    /**
     * Note: the definition of this field depends on the return value of {@link #getDownlinkFormat()}:<br>
     * - if 17: CA (capability) field<br>
     * - if 18: CF (TIS-B coarse format) field<br>
     * - if 19: AF (application) field<br>
     * - if 24: KE (control, ELM) and ND (number of D-segment) fields, the five bits after the two-bit
     * DF field and the spare bit<br>
     *
     * @return the first field (three bits after downlink format, five for DF 24)
     */
    public byte getFirstField() {
        return firstField;
    }

    /**
     * The address of the reply. DF 11, 17 and 18 carry it in the clear, in their AA field; DF 19 carries 24 bits in its
     * place that no standard in force defines, typed {@link QualifiedAddress.Type#RESERVED} (see
     * {@link #assumingAdsbAddress()}). The other formats (DF 0, 4, 5, 16, 20, 21 and 24) carry it only overlaid on the
     * CRC in their parity field (AP field), and the address is recovered from there by removing the CRC: it cannot be
     * checked against the reply itself, and a reply with an undetected bit error yields another address. Callers
     * usually check such addresses against the targets known from replies with an address in the clear. A Comm-B reply
     * (DF 20, 21) may also carry data parity instead, and then yields a "Modified AA" rather than the aircraft address;
     * see {@link de.serosystems.lib1090.msgs.modes.CommBReply}.
     *
     * @return fully qualified address (with type)
     */
    public QualifiedAddress getAddress() {
        return address;
    }

    /**
     * The payload, the Mode S reply without its first and last three bytes.
     * <p>
     * <b>The array is not a copy and must not be modified:</b> it is this message's own, shared with every
     * message decoded or copied from it, so a change would alter all of them. It is not copied for
     * performance.
     *
     * @return payload as 3- or 10-byte array
     */
    public byte[] getPayload() {
        return payload;
    }

    /**
     * The parity field as received: the CRC overlaid with the address or interrogator code, or only the address or
     * interrogator code if the CRC has already been removed (see {@code crcRemoved} of the constructors).
     *
     * @return the parity field
     */
    public int getParity() {
        return parity;
    }

    /**
     * The address or interrogator code that the CRC in the parity field is overlaid on (ICAO Annex 10 Volume IV
     * §3.1.2.3.3.2), i.e. what the field holds once the CRC is removed; 0 for an intact extended squitter. If the CRC
     * has already been removed (see {@code crcRemoved} of the constructors), that is the parity field itself.
     *
     * @return the address or interrogator code overlaid on the CRC
     */
    protected int getOverlay() {
        return crcRemoved ? parity : calcParityInt() ^ parity;
    }

    /**
     * @return calculates Mode S parity as 24 bit integer
     */
    public int calcParityInt() {
        // as calcParityInt(withoutParity()), without building the array
        int remainder = crcUpdate(0, (byte) (downlinkFormat << 3 | firstField));
        for (byte b : payload) remainder = crcUpdate(remainder, b);
        return remainder & 0xffffff;
    }

    /**
     * @return the reply without its parity field, the first byte rebuilt from the downlink format and
     * the first field
     */
    private byte[] withoutParity() {
        byte[] message = new byte[payload.length + 1];

        message[0] = (byte) (downlinkFormat << 3 | firstField);
        System.arraycopy(payload, 0, message, 1, payload.length);

        return message;
    }

    /**
     * A reader over the reply without its parity field, so that bit positions are the ones ICAO Annex 10
     * Volume IV numbers the reply's bits with: bit 1 is the most significant bit of the downlink format.
     *
     * @return a big-endian reader over the reply's bits 1 to 32 or 1 to 88
     */
    protected BitReader getBitReader() {
        return BitReader.forBigEndian(withoutParity());
    }

    /**
     * Re-builds the message from the fields and returns it as a hex string, with the CRC overlaid in the parity field
     * as transmitted, also if it had been removed (see {@code crcRemoved} of the constructors).
     *
     * @return the reply as a hex string
     */
    public String getHexMessage() {
        byte[] msg = new byte[4 + payload.length];
        msg[0] = (byte) (downlinkFormat << 3 | firstField);
        System.arraycopy(payload, 0, msg, 1, payload.length);
        int crc = crcRemoved ? getParity() ^ calcParityInt() : getParity();
        msg[1 + payload.length] = (byte) ((crc >> 16) & 0xff);
        msg[1 + payload.length + 1] = (byte) ((crc >> 8) & 0xff);
        msg[1 + payload.length + 2] = (byte) (crc & 0xff);
        return Tools.toHexString(msg);
    }

    /**
     * Important note: use this method for extended squitter/ADS-B messages (DF 17, 18) only! Other messages overlay
     * the CRC with an address or an interrogator code other than 0, which this check cannot know.
     * <p>
     * If the CRC has already been removed from the parity field (see {@code crcRemoved} of the constructors), the field
     * of an intact message is 0.
     *
     * @return true if parity in message matched calculated parity
     */
    public boolean checkParity() {
        return crcRemoved ? getParity() == 0 : calcParityInt() == getParity();
    }

    /**
     * Two replies are equal if they have the same downlink format and content, the same parity field once the CRC is
     * removed, and the same address. Whether the CRC still has to be removed or already has been is taken from
     * {@code crcRemoved} of the constructors.
     */
    @Override
    public boolean equals(Object o) {
        if (o == null) return false;
        if (o == this) return true;
        if (o.getClass() != getClass()) return false;

        ModeSDownlinkMsg other = (ModeSDownlinkMsg) o;

        // same type?
        if (this.getDownlinkFormat() != other.getDownlinkFormat())
            return false;

        // the address follows from the content and the parity field, except for its type in a DF=19 reply, which
        // depends on whether it has been taken as an ADS-B address (see #assumingAdsbAddress())
        if (!this.address.equals(other.address))
            return false;

        // check the full payload
        if (!Tools.areEqual(this.getPayload(), other.getPayload()) ||
                this.getFirstField() != other.getFirstField())
            return false;

        // and finally the parity field once the CRC is removed, if it has not been already
        return this.getOverlay() == other.getOverlay();
    }

    @Override
    public String toString() {
        return "ModeSReply{" +
                "downlinkFormat=" + downlinkFormat +
                ", firstField=" + firstField +
                ", payload=" + Tools.toHexString(payload) +
                ", crcRemoved=" + crcRemoved +
                ", class=" + getClass().getSimpleName() +
                ", address=" + address.toString() +
                '}';
    }

    @Override
    public int hashCode() {
        // the address stands in for the parity field once the CRC is removed, which it is for the formats that overlay
        // the address on the CRC; the parity field as received cannot take part, as it depends on crcRemoved
        int result = downlinkFormat;
        result = 31 * result + (int) firstField;
        result = 31 * result + Arrays.hashCode(payload);
        result = 31 * result + address.hashCode();
        return result;
    }
}
