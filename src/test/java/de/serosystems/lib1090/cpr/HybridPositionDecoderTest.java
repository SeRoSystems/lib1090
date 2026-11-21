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

package de.serosystems.lib1090.cpr;

import de.serosystems.lib1090.Position;
import de.serosystems.lib1090.StatefulModeSDecoder;
import de.serosystems.lib1090.cpr.HeuristicPositionDecoder.Check;
import de.serosystems.lib1090.cpr.HybridPositionDecoder.Result;
import de.serosystems.lib1090.cpr.ReportAssemblyPositionDecoder.Status;
import de.serosystems.lib1090.msgs.ModeSDownlinkMsg;
import de.serosystems.lib1090.msgs.QualifiedAddress;
import de.serosystems.lib1090.msgs.squitter.PositionMsg;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.time.Instant;
import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.*;

class HybridPositionDecoderTest {

    private static final Instant T0 = Instant.ofEpochSecond(1_600_000_000L);

    /**
     * Even in even seconds, odd in odd ones.
     */
    private static CPREncodedPosition encode(double lat, double lon, int second) {
        return HeuristicPositionDecoderTest.encode(lat, lon, second % 2 == 1, T0.plusSeconds(second));
    }

    private static HybridPositionDecoder<HeuristicPositionDecoder.Result, ReportAssemblyPositionDecoder.Result>
    hybrid() {
        return new HybridPositionDecoder<>(new HeuristicPositionDecoder(), new ED102BPositionDecoder());
    }

    /**
     * Each of the two results is what its decoder returns on its own: for a target that moves, one that jumps, a
     * surface target and one out of range.
     */
    @Test
    void eachResultIsThatOfItsDecoderAlone() {
        Position receiver = new Position(10., 41., null);
        HybridPositionDecoder<HeuristicPositionDecoder.Result, ReportAssemblyPositionDecoder.Result> hybrid = hybrid();
        HeuristicPositionDecoder heuristic = new HeuristicPositionDecoder();
        ED102BPositionDecoder ed102b = new ED102BPositionDecoder();

        CPREncodedPosition[] positions = new CPREncodedPosition[40];
        for (int s = 0; s < 10; s++) positions[s] = encode(40 + s * 0.001, 10, s);
        for (int s = 10; s < 20; s++) positions[s] = encode(41 + s * 0.001, 10, s);
        for (int s = 20; s < 30; s++)
            positions[s] = HeuristicPositionDecoderTest.encodeSurface(41.02, 10, s % 2 == 1, T0.plusSeconds(s));
        for (int s = 30; s < 40; s++) positions[s] = encode(48, 10, 200 + s);

        boolean differ = false;
        for (CPREncodedPosition cpr : positions) {
            HeuristicPositionDecoder.Result first = heuristic.decodePosition(cpr, receiver);
            ReportAssemblyPositionDecoder.Result second = ed102b.decodePosition(cpr, receiver);
            Result<HeuristicPositionDecoder.Result, ReportAssemblyPositionDecoder.Result> both =
                    hybrid.decodePosition(cpr, receiver);

            if (first == null && second == null) {
                assertNull(both);
            } else {
                assertEquals(first, both.getFirst());
                assertEquals(second, both.getSecond());
                differ |= first != null && second != null && first.isReasonable() != second.isAccepted();
            }
        }
        // the two sets of rules do not always agree
        assertTrue(differ);
    }

    /**
     * The first two positions of a target: not confirmed yet by the library's own rules, acquired by those of
     * ED-102B.
     */
    @Test
    void theTwoResultsTellWhatEitherSetOfRulesSays() {
        HybridPositionDecoder<HeuristicPositionDecoder.Result, ReportAssemblyPositionDecoder.Result> hybrid = hybrid();
        assertNull(hybrid.decodePosition(encode(40, 10, 0), null));

        Result<HeuristicPositionDecoder.Result, ReportAssemblyPositionDecoder.Result> both =
                hybrid.decodePosition(encode(40, 10, 1), null);
        assertEquals(EnumSet.of(Check.CONFIRMATION), both.getFirst().getFailedChecks());
        assertEquals(Status.ACQUIRED, both.getSecond().getStatus());
        assertEquals(both.getFirst().getPosition(), both.getSecond().getPosition());
        // each decoder returns a position of its own
        assertNotSame(both.getFirst().getPosition(), both.getSecond().getPosition());
    }

    /**
     * The ground speed reaches both decoders. At 400 kt, ED-102B allows an even and an odd position 15 seconds
     * apart; the library's own rules take 10 seconds whatever the speed, so that the first decoder returns nothing.
     */
    @Test
    void oneOfTheTwoResultsMayBeMissing() {
        HybridPositionDecoder<HeuristicPositionDecoder.Result, ReportAssemblyPositionDecoder.Result> hybrid = hybrid();
        assertNull(hybrid.decodePosition(encode(40, 10, 0), null));
        hybrid.updateGroundSpeed(400., T0.plusSeconds(15));

        Result<HeuristicPositionDecoder.Result, ReportAssemblyPositionDecoder.Result> both =
                hybrid.decodePosition(encode(40, 10, 15), null);
        assertNull(both.getFirst());
        assertEquals(Status.ACQUIRED, both.getSecond().getStatus());
    }

    /**
     * The results are not reconciled: when another aircraft takes over the address, the library's own rules start
     * over with it, while those of ED-102B keep rejecting it for 120 seconds.
     */
    @Test
    void theTwoDecodersMayFollowDifferentTargets() {
        HybridPositionDecoder<HeuristicPositionDecoder.Result, ReportAssemblyPositionDecoder.Result> hybrid = hybrid();
        for (int s = 0; s < 6; s++) hybrid.decodePosition(encode(40, 10, s), null);

        Result<HeuristicPositionDecoder.Result, ReportAssemblyPositionDecoder.Result> both = null;
        for (int s = 6; s < 12; s++) both = hybrid.decodePosition(encode(41, 10, s), null);
        assertTrue(both.getFirst().isReasonable());
        assertEquals(41, both.getFirst().getPosition().getLatitude(), 1e-3);
        assertEquals(Status.REJECTED, both.getSecond().getStatus());
    }

    /**
     * The supplier combines two suppliers, per target: a TIS-B target gets the rules of ED-102B for TIS-B.
     */
    @Test
    void theSupplierCombinesTwoSuppliers() {
        for (QualifiedAddress.Source source : QualifiedAddress.Source.values()) {
            PositionDecoder<Result<HeuristicPositionDecoder.Result, ReportAssemblyPositionDecoder.Result>> decoder =
                    PositionDecoderSupplier.hybridPositionDecoder()
                            .apply(new QualifiedAddress(0x40621D, QualifiedAddress.Type.ICAO24, source));
            assertNull(decoder.decodePosition(encode(40, 10, 0), null));
            decoder.updateGroundSpeed(400., T0.plusSeconds(15));
            Result<HeuristicPositionDecoder.Result, ReportAssemblyPositionDecoder.Result> both =
                    decoder.decodePosition(encode(40, 10, 15), null);
            if (source == QualifiedAddress.Source.TIS_B) assertNull(both);
            else assertEquals(Status.ACQUIRED, both.getSecond().getStatus());
        }

        // any two decoders, also of the same kind
        PositionDecoder<Result<HeuristicPositionDecoder.Result, HeuristicPositionDecoder.Result>> speedTestOrNot =
                PositionDecoderSupplier.hybridPositionDecoder(PositionDecoderSupplier.heuristicPositionDecoder(false),
                                PositionDecoderSupplier.heuristicPositionDecoder(true))
                        .apply(new QualifiedAddress(0x40621D, QualifiedAddress.Type.ICAO24,
                                QualifiedAddress.Source.TRANSPONDER));
        for (int s = 0; s < 4; s++) speedTestOrNot.decodePosition(encode(40, 10, s), null);
        // 17 s later, the odd position is too old for a global decode: decoded locally, half a degree in 17 s
        Result<HeuristicPositionDecoder.Result, HeuristicPositionDecoder.Result> fast = speedTestOrNot.decodePosition(
                HeuristicPositionDecoderTest.encode(40.5, 10, false, T0.plusSeconds(20)), null);
        assertEquals(EnumSet.of(Check.SPEED), fast.getFirst().getFailedChecks());
        assertTrue(fast.getSecond().isReasonable());
    }

    /**
     * With the stateful Mode S decoder: the well-known pair for 40621D.
     */
    @Test
    void theStatefulDecoderReturnsBothResults() throws Exception {
        StatefulModeSDecoder<Result<HeuristicPositionDecoder.Result, ReportAssemblyPositionDecoder.Result>> decoder =
                StatefulModeSDecoder.builder()
                        .positionDecoderSupplier(PositionDecoderSupplier.hybridPositionDecoder())
                        .build();

        ModeSDownlinkMsg even = decoder.decode("8D40621D58C382D690C8AC2863A7", T0);
        assertNull(decoder.extractPosition(even.getAddress(), (PositionMsg) even, null));
        ModeSDownlinkMsg odd = decoder.decode("8D40621D58C386435CC412692AD6", T0.plusSeconds(1));
        Result<HeuristicPositionDecoder.Result, ReportAssemblyPositionDecoder.Result> both =
                decoder.extractPosition(odd.getAddress(), (PositionMsg) odd, null);
        assertEquals(52.2658, both.getFirst().getPosition().getLatitude(), 1e-4);
        assertFalse(both.getFirst().isReasonable());
        assertEquals(52.2658, both.getSecond().getPosition().getLatitude(), 1e-4);
        assertTrue(both.getSecond().isAccepted());
        // both positions have the altitude of the message
        assertEquals(38000., both.getFirst().getPosition().getAltitude());
        assertEquals(38000., both.getSecond().getPosition().getAltitude());
        assertEquals(Position.AltitudeType.BAROMETRIC_ALTITUDE, both.getSecond().getPosition().getAltitudeType());
    }

    /**
     * The altitude is set on the positions of both results, and one of them may be missing.
     */
    @Test
    void theAltitudeIsSetOnBothResults() {
        HeuristicPositionDecoder.Result first = new HeuristicPositionDecoder.Result(new Position(10., 50., null));
        ReportAssemblyPositionDecoder.Result second = new ReportAssemblyPositionDecoder.Result(
                new Position(10., 50., null), Status.VALIDATED);

        new Result<>(first, second).setAltitude(1000., Position.AltitudeType.BAROMETRIC_ALTITUDE);
        assertEquals(1000., first.getPosition().getAltitude());
        assertEquals(Position.AltitudeType.BAROMETRIC_ALTITUDE, first.getPosition().getAltitudeType());
        assertEquals(1000., second.getPosition().getAltitude());
        assertEquals(Position.AltitudeType.BAROMETRIC_ALTITUDE, second.getPosition().getAltitudeType());

        new Result<HeuristicPositionDecoder.Result, ReportAssemblyPositionDecoder.Result>(null, second)
                .setAltitude(2000., Position.AltitudeType.ABOVE_WGS84_ELLIPSOID);
        assertEquals(1000., first.getPosition().getAltitude());
        assertEquals(2000., second.getPosition().getAltitude());
    }

    @Test
    void theTwoDecodersAreNotTheSame() {
        HeuristicPositionDecoder decoder = new HeuristicPositionDecoder();
        assertThrows(IllegalArgumentException.class, () -> new HybridPositionDecoder<>(decoder, decoder));
        assertThrows(NullPointerException.class, () -> new HybridPositionDecoder<>(decoder, null));
        assertThrows(NullPointerException.class, () -> new HybridPositionDecoder<>(null, decoder));
    }

    @Test
    void aResultSurvivesSerialization() throws Exception {
        Result<HeuristicPositionDecoder.Result, ReportAssemblyPositionDecoder.Result> result = new Result<>(null,
                new ReportAssemblyPositionDecoder.Result(new Position(10., 50., null), Status.ACQUIRED));
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(result);
        }
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            assertEquals(result, in.readObject());
        }
        assertNotEquals(result, new Result<>(null, null));
    }

}
