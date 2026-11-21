package de.serosystems.lib1090.msgs.adsr;

import de.serosystems.lib1090.StatefulModeSDecoder;
import de.serosystems.lib1090.Tools;
import de.serosystems.lib1090.msgs.ModeSDownlinkMsg;
import de.serosystems.lib1090.msgs.modes.TypeCodedExtendedSquitter;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Which class the decoder produces for an ADS-R message, across every format type code and version the
 * dispatch handles.
 * <p>
 * ADS-R arrives as DF=18 with CF=6, and its decoding is <b>stateful</b>: the version comes from an
 * operational status message seen earlier for the same address, so each case primes the decoder first.
 * That switch is hand-written per version and had never been exercised — it is the same shape of code
 * that left ADS-R version 3 airborne missing three subfields.
 */
class ADSRDispatchTest {

    private static final Instant T = Instant.ofEpochSecond(1_600_000_000L);
    private static final String ADDRESS = "ABCDEF";

    private static String hex(byte[] b) {
        StringBuilder s = new StringBuilder();
        for (byte x : b) s.append(String.format("%02X", x));
        return s.toString();
    }

    /**
     * DF=18, CF=6, the given 7-byte ME field, zero parity.
     */
    private static byte[] frame(byte[] me) {
        return Tools.hexStringToByteArray("96" + ADDRESS + hex(me) + "000000");
    }

    /**
     * Operational status, whose ME 41-43 is what tells the decoder which version to assume.
     */
    private static byte[] opStatus(int subtype, int version) {
        byte[] me = new byte[7];
        me[0] = (byte) (31 << 3 | subtype);
        me[5] = (byte) (version << 5);
        return frame(me);
    }

    /**
     * A message whose subtype, where it has one, sits in ME 6-8.
     */
    private static byte[] message(int ftc, int subtype) {
        byte[] me = new byte[7];
        me[0] = (byte) (ftc << 3 | subtype);
        return frame(me);
    }

    /**
     * Format type codes 26 and 29 carry their subtype in ME 6-7 instead.
     */
    private static byte[] messageSubtypeInME67(int ftc, int subtype) {
        byte[] me = new byte[7];
        me[0] = (byte) (ftc << 3 | subtype << 1);
        return frame(me);
    }

    /**
     * Prime the decoder to the given version, then decode {@code raw} as the same target.
     */
    private static ModeSDownlinkMsg decodeAtVersion(int version, int opStatusSubtype, byte[] raw)
            throws Exception {
        StatefulModeSDecoder<?> decoder = newDecoder();
        decoder.decode(opStatus(opStatusSubtype, version), T);
        return decoder.decode(raw, T);
    }

    private static void assertDispatch(int version, byte[] raw, Class<?> expected) throws Exception {
        ModeSDownlinkMsg msg = decodeAtVersion(version, 0, raw);
        assertEquals(expected, msg.getClass(), "version " + version + " -> " + expected.getSimpleName());
        if (expected != TypeCodedExtendedSquitter.class)
            assertInstanceOf(ADSRMsg.class, msg, "every decoded ADS-R message carries the marker");
    }

    // ------------------------------------------------------------------ operational status

    @Test
    void operationalStatus() throws Exception {
        StatefulModeSDecoder<?> d = newDecoder();
        assertEquals(AirborneOperationalStatusV1Msg.class, d.decode(opStatus(0, 1), T).getClass());
        assertEquals(AirborneOperationalStatusV2Msg.class, d.decode(opStatus(0, 2), T).getClass());
        assertEquals(AirborneOperationalStatusV3Msg.class, d.decode(opStatus(0, 3), T).getClass());
        assertEquals(SurfaceOperationalStatusV1Msg.class, d.decode(opStatus(1, 1), T).getClass());
        assertEquals(SurfaceOperationalStatusV2Msg.class, d.decode(opStatus(1, 2), T).getClass());
        assertEquals(SurfaceOperationalStatusV3Msg.class, d.decode(opStatus(1, 3), T).getClass());
    }

    /**
     * ADS-R is not specified for version 0, so the message stays an undecoded extended squitter.
     */
    @Test
    void versionZeroIsNotDecoded() throws Exception {
        StatefulModeSDecoder<?> d = newDecoder();
        assertEquals(TypeCodedExtendedSquitter.class, d.decode(opStatus(0, 0), T).getClass());
        // and with no version established, neither is anything that follows
        assertEquals(TypeCodedExtendedSquitter.class, d.decode(message(11, 0), T).getClass());
    }

    /**
     * Versions above 3 are decoded as version 3, newer versions being backward compatible.
     */
    @Test
    void unknownVersionsDecodeAsVersion3() throws Exception {
        StatefulModeSDecoder<?> d = newDecoder();
        assertEquals(AirborneOperationalStatusV3Msg.class, d.decode(opStatus(0, 7), T).getClass());
    }

    // ------------------------------------------------------------------ per format type code

    @Test
    void identification() throws Exception {
        for (int ftc = 1; ftc <= 4; ftc++) {
            assertDispatch(1, message(ftc, 0), IdentificationV1Msg.class);
            assertDispatch(2, message(ftc, 0), IdentificationV2Msg.class);
            // format type code 1 is not defined for identification in version 3, so it is discarded
            // there — but only after the address type has been resolved, which is why it decodes at
            // versions 1 and 2 rather than being lost for all of them
            assertDispatch(3, message(ftc, 0),
                    ftc == 1 ? TypeCodedExtendedSquitter.class : IdentificationV3Msg.class);
        }
    }

    @Test
    void surfacePosition() throws Exception {
        for (int ftc = 5; ftc <= 8; ftc++) {
            assertDispatch(1, message(ftc, 0), SurfacePositionV1Msg.WithNICSupplements.class);
            assertDispatch(2, message(ftc, 0), SurfacePositionV2Msg.WithNICSupplements.class);
            assertDispatch(3, message(ftc, 0), SurfacePositionV3Msg.WithNICSupplements.class);
        }
    }

    @Test
    void airbornePosition() throws Exception {
        for (int ftc : new int[]{9, 12, 18, 20, 22}) {
            assertDispatch(1, message(ftc, 0), AirbornePositionV1Msg.WithNICSupplements.class);
            assertDispatch(2, message(ftc, 0), AirbornePositionV2Msg.WithNICSupplements.class);
            assertDispatch(3, message(ftc, 0), AirbornePositionV3Msg.WithNICSupplements.class);
        }
    }

    @Test
    void velocityOverGround() throws Exception {
        for (int subtype : new int[]{1, 2}) {
            assertDispatch(1, message(19, subtype), VelocityOverGroundV1Msg.class);
            assertDispatch(2, message(19, subtype), VelocityOverGroundV2Msg.class);
            assertDispatch(3, message(19, subtype), AirborneVelocityV3Msg.class);
        }
    }

    @Test
    void airspeedHeading() throws Exception {
        for (int subtype : new int[]{3, 4}) {
            assertDispatch(1, message(19, subtype), AirspeedHeadingV1Msg.class);
            assertDispatch(2, message(19, subtype), AirspeedHeadingV2Msg.class);
            // not available from version 3 on, ED-102B §2.2.18.4.4 NOTE 3, as in the ADS-B path
            assertDispatch(3, message(19, subtype), TypeCodedExtendedSquitter.class);
        }
    }

    /**
     * A version 3 airspeed/heading message stays undecoded and so leaves the difference from barometric altitude
     * alone. Unlike the synthetic messages above, these frames carry a valid parity.
     */
    @Test
    void airspeedHeadingOfVersion3LeavesDiffBaroAltAlone() throws Exception {
        StatefulModeSDecoder<?> d = StatefulModeSDecoder.create();
        d.decode("96123456F80000000060005505AA", T); // ADS-R operational status, version 3
        ModeSDownlinkMsg msg = d.decode("961234569B052C9F401400281C9D", T);
        assertEquals(TypeCodedExtendedSquitter.class, msg.getClass());
        assertNull(d.getDiffBaroAlt(msg));
    }

    @Test
    void emergencyOrPriorityStatus() throws Exception {
        assertDispatch(1, message(28, 1), EmergencyOrPriorityStatusV1Msg.class);
        assertDispatch(2, message(28, 1), EmergencyOrPriorityStatusV2Msg.class);
        assertDispatch(3, message(28, 1), EmergencyOrPriorityStatusV3Msg.class);
        // only subtype 1 is handled
        assertDispatch(2, message(28, 2), TypeCodedExtendedSquitter.class);
    }

    @Test
    void targetStateAndStatus() throws Exception {
        assertDispatch(2, messageSubtypeInME67(29, 1), TargetStateAndStatusV2Msg.class);
        assertDispatch(3, messageSubtypeInME67(29, 1), TargetStateAndStatusV3Msg.class);
        assertDispatch(2, messageSubtypeInME67(29, 0), TypeCodedExtendedSquitter.class);
        // ADS-R of version 1 targets uses subtype 1 in the version 2 format, ED-102A §2.2.18.4.6 NOTE 1, and not
        // subtype 0, the version 1 ADS-B format
        assertDispatch(1, messageSubtypeInME67(29, 1), TargetStateAndStatusV2Msg.class);
        assertDispatch(1, messageSubtypeInME67(29, 0), TypeCodedExtendedSquitter.class);
    }

    @Test
    void wxAIREP() throws Exception {
        assertDispatch(3, messageSubtypeInME67(26, 0), WxAIREPAircraftStateMsg.class);
        assertDispatch(3, messageSubtypeInME67(26, 1), WxAIREPWeatherStateMsg.class);
        assertDispatch(3, messageSubtypeInME67(26, 2), WxAIREPAlternateWeatherStateMsg.class);
        // subtype 3 is not assigned
        assertDispatch(3, messageSubtypeInME67(26, 3), TypeCodedExtendedSquitter.class);
        // new in version 3; earlier versions leave it undecoded
        assertDispatch(2, messageSubtypeInME67(26, 0), TypeCodedExtendedSquitter.class);
    }

    /**
     * Both format type codes reach the dispatch only because {@code ModeSDownlinkMsg.extractIMF} knows
     * where their IMF flag sits. Without that the address type is
     * {@link de.serosystems.lib1090.msgs.QualifiedAddress.Type#UNKNOWN}, which keys a fresh
     * {@code DecoderData} whose version is 0 — and ADS-R decoding stops there, being unspecified for
     * version 0. Resolving the address type and deciding whether the message is defined for the
     * target's version are separate steps, and this asserts they stay that way.
     */
    @Test
    void addressTypeResolvesIndependentlyOfWhetherTheMessageIsDefined() throws Exception {
        StatefulModeSDecoder<?> d = newDecoder();
        d.decode(opStatus(0, 3), T);

        // version 3 discards identification at format type code 1, yet the address is still qualified
        ModeSDownlinkMsg identification = d.decode(message(1, 0), T);
        assertEquals(TypeCodedExtendedSquitter.class, identification.getClass());
        assertEquals(de.serosystems.lib1090.msgs.QualifiedAddress.Type.ICAO24,
                identification.getAddress().getType());

        // Wx AIREP carries its IMF at ME 56, so the flag selects the address type
        assertEquals(de.serosystems.lib1090.msgs.QualifiedAddress.Type.ICAO24,
                d.decode(messageSubtypeInME67(26, 0), T).getAddress().getType());
        byte[] anonymous = messageSubtypeInME67(26, 0);
        anonymous[10] = 0x01;                       // ME 56
        assertEquals(de.serosystems.lib1090.msgs.QualifiedAddress.Type.ANONYMOUS,
                d.decode(anonymous, T).getAddress().getType());
    }

    /**
     * A format type code the table does not assign stays an undecoded extended squitter.
     */
    @Test
    void unassignedFormatTypeCodes() throws Exception {
        for (int ftc : new int[]{0, 23, 24, 25, 27, 30}) {
            assertDispatch(2, message(ftc, 0), TypeCodedExtendedSquitter.class);
        }
    }

    /**
     * The synthetic messages of these tests carry no valid parity, so the parity check is disabled.
     */
    private static StatefulModeSDecoder<?> newDecoder() {
        return StatefulModeSDecoder.builder().checkParity(false).build();
    }
}
