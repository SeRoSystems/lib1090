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
import de.serosystems.lib1090.cpr.ReportAssemblyPositionDecoder.Result;
import de.serosystems.lib1090.cpr.ReportAssemblyPositionDecoder.Status;
import de.serosystems.lib1090.msgs.QualifiedAddress;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The rules by which ED-102A acquires a target. What follows the acquisition is the same as for ED-102B, see
 * {@link ED102BPositionDecoderTest}.
 */
class ED102APositionDecoderTest {

    private static final Instant T0 = Instant.ofEpochSecond(1_600_000_000L);

    private static CPREncodedPosition even(double lat, double lon, int second) {
        return HeuristicPositionDecoderTest.encode(lat, lon, false, T0.plusSeconds(second));
    }

    private static CPREncodedPosition odd(double lat, double lon, int second) {
        return HeuristicPositionDecoderTest.encode(lat, lon, true, T0.plusSeconds(second));
    }

    private static CPREncodedPosition surface(double lat, double lon, boolean odd, int second) {
        return HeuristicPositionDecoderTest.encodeSurface(lat, lon, odd, T0.plusSeconds(second));
    }

    private static void assertResult(Status status, double lat, double lon, Result result) {
        assertNotNull(result);
        assertEquals(status, result.getStatus());
        assertEquals(lat, result.getPosition().getLatitude(), 1e-3);
        assertEquals(lon, result.getPosition().getLongitude(), 1e-3);
    }

    /**
     * ED-102A §2.2.10.3.1 and §2.2.10.6.2: an even and an odd position acquire the target, the next even and odd
     * ones validate it.
     */
    @Test
    void aTargetIsAcquiredAndThenValidated() {
        ED102APositionDecoder decoder = new ED102APositionDecoder();
        assertNull(decoder.decodePosition(odd(40, 10, 0), null));
        assertResult(Status.ACQUIRED, 40, 10, decoder.decodePosition(even(40, 10, 1), null));
        assertResult(Status.ACQUIRED, 40, 10, decoder.decodePosition(even(40, 10, 2), null));
        assertResult(Status.VALIDATED, 40, 10, decoder.decodePosition(odd(40, 10, 3), null));
        assertResult(Status.VALIDATED, 40.01, 10, decoder.decodePosition(even(40.01, 10, 4), null));
        // 0.2 degrees are 12 NM, with 6 NM allowed, ED-102A §2.2.10.6.3
        assertResult(Status.REJECTED, 40.21, 10, decoder.decodePosition(odd(40.21, 10, 5), null));
    }

    /**
     * ED-102A §2.2.10.3.1: an even and an odd airborne position are decoded globally if received within 10 seconds,
     * whatever the ground speed, where ED-102B allows 20 seconds up to 500 kt.
     */
    @Test
    void anAirbornePairIsReceivedWithin10Seconds() {
        ED102APositionDecoder decoder = new ED102APositionDecoder();
        assertNull(decoder.decodePosition(even(40, 10, 0), null));
        assertResult(Status.ACQUIRED, 40, 10, decoder.decodePosition(odd(40, 10, 10), null));

        decoder = new ED102APositionDecoder();
        assertNull(decoder.decodePosition(even(40, 10, 0), null));
        assertNull(decoder.decodePosition(odd(40, 10, 11), null));

        decoder = new ED102APositionDecoder();
        assertNull(decoder.decodePosition(even(40, 10, 0), null));
        decoder.updateGroundSpeed(400., T0.plusSeconds(15));
        assertNull(decoder.decodePosition(odd(40, 10, 15), null));

        ED102BPositionDecoder ed102b = new ED102BPositionDecoder();
        assertNull(ed102b.decodePosition(even(40, 10, 0), null));
        ed102b.updateGroundSpeed(400., T0.plusSeconds(15));
        assertResult(Status.ACQUIRED, 40, 10, ed102b.decodePosition(odd(40, 10, 15), null));
    }

    /**
     * ED-102A has no rule for an even and an odd position further apart in time: a target that does not move,
     * received every 15 seconds, is not acquired, where ED-102B §2.2.10.3.1, 1) to 3) acquires it.
     */
    @Test
    void aPairTooFarApartInTimeIsNotDecoded() {
        ED102APositionDecoder decoder = new ED102APositionDecoder();
        ED102BPositionDecoder ed102b = new ED102BPositionDecoder();
        for (int s = 0; s <= 15; s += 15) {
            assertNull(decoder.decodePosition(HeuristicPositionDecoderTest.encode(40, 10, s == 15, T0.plusSeconds(s)),
                    null));
            assertNull(ed102b.decodePosition(HeuristicPositionDecoderTest.encode(40, 10, s == 15, T0.plusSeconds(s)),
                    null));
        }
        assertNull(decoder.decodePosition(even(40, 10, 30), null));
        assertNull(decoder.decodePosition(odd(40, 10, 45), null));
        assertResult(Status.ACQUIRED, 40, 10, ed102b.decodePosition(even(40, 10, 30), null));
    }

    /**
     * ED-102A §2.2.10.3.2: a surface target is acquired by a global decode of an even and an odd position within 25
     * seconds, the target reporting more than 25 kt here, also by a receiver on the ground, for which ED-102B
     * decodes the first position locally.
     */
    @Test
    void aSurfaceTargetIsAcquiredByAGlobalDecode() {
        Position receiver = new Position(10., 50., null);
        ED102APositionDecoder decoder = new ED102APositionDecoder();
        assertNull(decoder.decodePosition(surface(50.01, 10, false, 0), receiver));
        assertNull(decoder.decodePosition(surface(50.01, 10, true, 26), receiver));
        assertResult(Status.ACQUIRED, 50.01, 10, decoder.decodePosition(surface(50.01, 10, false, 51), receiver));
        assertResult(Status.ACQUIRED, 50.01, 10, decoder.decodePosition(surface(50.01, 10, true, 52), receiver));
        assertResult(Status.VALIDATED, 50.01, 10, decoder.decodePosition(surface(50.01, 10, false, 53), receiver));

        assertResult(Status.ACQUIRED, 50.01, 10,
                new ED102BPositionDecoder().decodePosition(surface(50.01, 10, false, 0), receiver));

        // without the receiver's position, a surface position cannot be decoded
        decoder = new ED102APositionDecoder();
        assertNull(decoder.decodePosition(surface(50.01, 10, false, 0), null));
        assertNull(decoder.decodePosition(surface(50.01, 10, true, 1), null));
    }

    /**
     * ED-102A has no rule for positions encoded with all zeros: an even and an odd surface one are decoded, to
     * 0N 0E for a receiver there, where ED-102B §2.2.10.3.2 a gives no position.
     */
    @Test
    void positionsEncodedWithAllZerosAreDecoded() {
        Position receiver = new Position(0.1, 0.1, null);
        Duration window = Duration.ofSeconds(25);
        CPREncodedPosition even = CPREncodedPosition.ofSurface(17, false, window, 0, 0, T0);
        CPREncodedPosition odd = CPREncodedPosition.ofSurface(17, true, window, 0, 0, T0.plusSeconds(1));

        ED102APositionDecoder decoder = new ED102APositionDecoder();
        assertNull(decoder.decodePosition(even, receiver));
        assertResult(Status.ACQUIRED, 0, 0, decoder.decodePosition(odd, receiver));

        ED102BPositionDecoder ed102b = new ED102BPositionDecoder(false, ED102BPositionDecoder.DEFAULT_MAX_RANGE, false);
        assertNull(ed102b.decodePosition(even, receiver));
        assertNull(ed102b.decodePosition(odd, receiver));
    }

    /**
     * ED-102A §2.2.10.3.1 a and §2.2.10.3.2 a: a target is not acquired beyond the maximum operating range of the
     * receiver, 300 NM by default, and the even and the odd position are both discarded, where ED-102B keeps the
     * current one of an airborne target.
     */
    @Test
    void aTargetIsNotAcquiredOutOfRange() {
        Position far = new Position(10., 30., null); // 600 NM to the south
        ED102APositionDecoder decoder = new ED102APositionDecoder();
        assertNull(decoder.decodePosition(even(40, 10, 0), far));
        assertResult(Status.OUT_OF_RANGE, 40, 10, decoder.decodePosition(odd(40, 10, 1), far));
        assertNull(decoder.decodePosition(even(40, 10, 2), far));
        assertResult(Status.OUT_OF_RANGE, 40, 10, decoder.decodePosition(odd(40, 10, 3), far));

        // 240 NM to the south: in range by default, not with a maximum operating range of 200 NM
        Position near = new Position(10., 36., null);
        decoder = new ED102APositionDecoder();
        assertNull(decoder.decodePosition(even(40, 10, 0), near));
        assertResult(Status.ACQUIRED, 40, 10, decoder.decodePosition(odd(40, 10, 1), near));
        decoder = new ED102APositionDecoder(200 * 1852);
        assertNull(decoder.decodePosition(even(40, 10, 0), near));
        assertResult(Status.OUT_OF_RANGE, 40, 10, decoder.decodePosition(odd(40, 10, 1), near));

        // a surface target 111 km to the north, with a maximum operating range of 100 km
        Position receiver = new Position(10., 50., null);
        decoder = new ED102APositionDecoder(100_000);
        assertNull(decoder.decodePosition(surface(51, 10, false, 0), receiver));
        assertResult(Status.OUT_OF_RANGE, 51, 10, decoder.decodePosition(surface(51, 10, true, 1), receiver));
        assertNull(decoder.decodePosition(surface(51, 10, false, 2), receiver));
    }

    private static CPREncodedPosition raw(boolean odd, int xz, int yz, int second) {
        return CPREncodedPosition.ofAirborne(17, odd, yz, xz, T0.plusSeconds(second));
    }

    /**
     * The test procedure of ED-102A §2.4.10.6.2 for the validation, steps 2 to 4: pair 1 acquires the target,
     * which is reported; pair 2 from another place is not reported. Then either pair, repeated, is reported with its
     * odd position, but not with its even one.
     */
    @Test
    void ed102aTestProcedureForTheValidation() {
        for (boolean repeatPair1 : new boolean[]{true, false}) {
            ED102APositionDecoder decoder = new ED102APositionDecoder();
            assertNull(decoder.decodePosition(even(39, -74, 0), null));
            assertResult(Status.ACQUIRED, 39, -74, decoder.decodePosition(odd(39, -74, 1), null));
            assertNull(decoder.decodePosition(even(44, -74, 2), null));
            assertFalse(decoder.decodePosition(odd(44, -74, 3), null).isAccepted());

            double lat = repeatPair1 ? 39 : 44;
            assertFalse(decoder.decodePosition(even(lat, -74, 4), null).isAccepted());
            assertResult(Status.VALIDATED, lat, -74, decoder.decodePosition(odd(lat, -74, 5), null));
            assertResult(Status.VALIDATED, lat, -74, decoder.decodePosition(even(lat, -74, 6), null));
        }
    }

    /**
     * The test procedure of ED-102A §2.4.10.6.3, steps 1 and 2: an even and an odd position more than 6 NM from the
     * target's are not reported and do not change the target's position.
     * <p>
     * The table of ED-102A puts its two positions 6.0047 and 6.0042 NM from the target's, which takes a sphere of
     * 6378.7 km. On the WGS-84 ellipsoid they are 5.988 NM away, and 5.997 NM with the great circle distance of this
     * library, so that they fit the target's position. ED-102B §2.4.10.6.3 has other values, 6.004 NM away on the
     * ellipsoid: with those, the procedure gives what it is to give.
     */
    @Test
    void ed102aTestProcedureForTheLocalReasonablenessTest() {
        for (boolean valuesOfED102B : new boolean[]{false, true}) {
            ED102APositionDecoder decoder = new ED102APositionDecoder();
            assertNull(decoder.decodePosition(raw(false, 71361, 65500, 0), null));
            Result result = decoder.decodePosition(raw(true, 98304, 51301, 1), null);
            assertEquals(Status.ACQUIRED, result.getStatus());
            assertEquals(38.998346, result.getPosition().getLatitude(), 1e-6);
            assertEquals(-74.000000, result.getPosition().getLongitude(), 1e-6);
            result = decoder.decodePosition(raw(false, 71361, 65536, 2), null);
            assertEquals(Status.ACQUIRED, result.getStatus());
            assertEquals(39.000000, result.getPosition().getLatitude(), 1e-6);
            assertEquals(-74.000025, result.getPosition().getLongitude(), 1e-6);

            if (valuesOfED102B) {
                assertNull(decoder.decodePosition(raw(false, 71386, 67724, 3), null));
                assertEquals(Status.AMBIGUOUS, decoder.decodePosition(raw(true, 98328, 53488, 4), null).getStatus());
                // the target's own positions validate it, where it was
                assertResult(Status.AMBIGUOUS, 39, -74, decoder.decodePosition(raw(false, 71361, 65536, 5), null));
                assertResult(Status.VALIDATED, 39, -74, decoder.decodePosition(odd(39, -74, 6), null));
                assertEquals(Status.REJECTED, decoder.decodePosition(raw(false, 71386, 67724, 7), null).getStatus());
            } else {
                result = decoder.decodePosition(raw(false, 71386, 67718, 3), null);
                assertTrue(result.isAccepted());
                assertEquals(39.099884, result.getPosition().getLatitude(), 1e-6);
                assertEquals(-73.998533, result.getPosition().getLongitude(), 1e-6);
                result = decoder.decodePosition(raw(true, 98328, 53482, 4), null);
                assertTrue(result.isAccepted());
                assertEquals(39.099876, result.getPosition().getLatitude(), 1e-6);
                assertEquals(-73.998535, result.getPosition().getLongitude(), 1e-6);
            }
        }
    }

    /**
     * The supplier gives every target the same rules: ED-102A §2.2.17.4.2 takes 10 seconds for TIS-B as well.
     */
    @Test
    void theSupplierGivesEveryTargetTheSameRules() {
        PositionDecoderSupplier<Result> supplier = PositionDecoderSupplier.ed102aPositionDecoder();
        for (QualifiedAddress.Source source : QualifiedAddress.Source.values()) {
            PositionDecoder<Result> decoder =
                    supplier.apply(new QualifiedAddress(0x40621D, QualifiedAddress.Type.ICAO24, source));
            assertNull(decoder.decodePosition(even(40, 10, 0), null));
            assertResult(Status.ACQUIRED, 40, 10, decoder.decodePosition(odd(40, 10, 10), null));
        }

        PositionDecoder<Result> shortRange = PositionDecoderSupplier.ed102aPositionDecoder(200 * 1852).apply(
                new QualifiedAddress(0x40621D, QualifiedAddress.Type.ICAO24, QualifiedAddress.Source.TRANSPONDER));
        Position receiver = new Position(10., 36., null);
        assertNull(shortRange.decodePosition(even(40, 10, 0), receiver));
        assertResult(Status.OUT_OF_RANGE, 40, 10, shortRange.decodePosition(odd(40, 10, 1), receiver));
    }

}
