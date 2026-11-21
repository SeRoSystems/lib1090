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

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class ED102BPositionDecoderTest {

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

    /**
     * Even in even seconds, odd in odd ones.
     */
    private static CPREncodedPosition encode(double lat, double lon, int second) {
        return HeuristicPositionDecoderTest.encode(lat, lon, second % 2 == 1, T0.plusSeconds(second));
    }

    private static void assertResult(Status status, double lat, double lon, Result result) {
        assertResult(status, lat, lon, result, null);
    }

    private static void assertResult(Status status, double lat, double lon, Result result, String message) {
        assertNotNull(result, message);
        assertEquals(status, result.getStatus(), message);
        assertEquals(lat, result.getPosition().getLatitude(), 1e-3, message);
        assertEquals(lon, result.getPosition().getLongitude(), 1e-3, message);
        assertEquals(status == Status.ACQUIRED || status == Status.VALIDATED, result.isAccepted());
        // a decoded position is a horizontal one
        assertNull(result.getPosition().getAltitude());
    }

    /**
     * A target at 40N 10E whose position is validated; its last position is of T0 + 3 s.
     */
    private static ED102BPositionDecoder track() {
        ED102BPositionDecoder decoder = new ED102BPositionDecoder();
        decoder.decodePosition(odd(40, 10, 0), null);
        decoder.decodePosition(even(40, 10, 1), null);
        decoder.decodePosition(even(40, 10, 2), null);
        assertResult(Status.VALIDATED, 40, 10, decoder.decodePosition(odd(40, 10, 3), null));
        return decoder;
    }

    /**
     * The example of ED-102B §2.2.10.6.2 NOTE 2: of the positions P1 odd, P2 even, P3 even, P4 even and P5 odd, P2
     * acquires the target with a global decode, and P5 validates it with a second one, of P4 and P5.
     */
    @Test
    void aTargetIsAcquiredAndThenValidated() {
        ED102BPositionDecoder decoder = new ED102BPositionDecoder();
        assertNull(decoder.decodePosition(odd(40, 10, 0), null));
        assertResult(Status.ACQUIRED, 40, 10, decoder.decodePosition(even(40, 10, 1), null));
        assertResult(Status.ACQUIRED, 40, 10, decoder.decodePosition(even(40, 10, 2), null));
        assertResult(Status.ACQUIRED, 40, 10, decoder.decodePosition(even(40, 10, 3), null));
        assertResult(Status.VALIDATED, 40, 10, decoder.decodePosition(odd(40, 10, 4), null));
        assertResult(Status.VALIDATED, 40.01, 10, decoder.decodePosition(even(40.01, 10, 5), null));
    }

    /**
     * A position received before the target was acquired does not validate it, ED-102B §2.2.10.6.2 a.
     */
    @Test
    void aPositionReceivedBeforeTheAcquisitionDoesNotValidate() {
        ED102BPositionDecoder decoder = new ED102BPositionDecoder();
        assertNull(decoder.decodePosition(even(40, 10, 0), null));
        assertNull(decoder.decodePosition(even(40, 10, 1), null));
        assertResult(Status.ACQUIRED, 40, 10, decoder.decodePosition(odd(40, 10, 2), null));
        // with the even position of T0, this would be a global decode within 10 seconds
        assertResult(Status.ACQUIRED, 40, 10, decoder.decodePosition(odd(40, 10, 3), null));
        assertResult(Status.VALIDATED, 40, 10, decoder.decodePosition(even(40, 10, 4), null));
    }

    /**
     * An even position and an odd one after the given time, with a ground speed, if any, of the given age.
     */
    private static Result pair(int seconds, Double groundSpeed, int ageOfGroundSpeed) {
        ED102BPositionDecoder decoder = new ED102BPositionDecoder();
        assertNull(decoder.decodePosition(even(40, 10, 0), null));
        if (ageOfGroundSpeed >= 0) decoder.updateGroundSpeed(groundSpeed, T0.plusSeconds(seconds - ageOfGroundSpeed));
        return decoder.decodePosition(odd(40, 10, seconds), null);
    }

    /**
     * ED-102B §2.2.10.3.1: an even and an odd airborne position are decoded globally if received within
     * X = min(20, floor(10000 / V)) seconds, or within 10 seconds without a ground speed of at most 10 seconds ago.
     */
    @Test
    void thePairingWindowFollowsTheGroundSpeed() {
        assertNotNull(pair(10, null, -1));
        assertNull(pair(11, null, -1));

        // up to 500 kt: 20 seconds
        assertNotNull(pair(20, 400., 10));
        assertNull(pair(21, 400., 10));
        assertNotNull(pair(20, 0., 0));

        // 800 kt: 12 seconds; 2000 kt: 5 seconds
        assertNotNull(pair(12, 800., 0));
        assertNull(pair(13, 800., 0));
        assertNotNull(pair(5, 2000., 0));
        assertNull(pair(6, 2000., 0));

        // a ground speed of 11 seconds ago, or a velocity message without ground speed, does not count
        assertNull(pair(15, 400., 11));
        assertNull(pair(15, null, 0));
    }

    /**
     * ED-102B §2.2.10.3.1, 1) to 3): too far apart in time, an even and an odd airborne position are still decoded
     * globally if the target has hardly moved since its last position of the current format, received before the
     * one of the other format.
     */
    @Test
    void aPairTooFarApartInTimeIsDecodedIfTheTargetHasHardlyMoved() {
        ED102BPositionDecoder decoder = new ED102BPositionDecoder();
        assertNull(decoder.decodePosition(even(40, 10, 0), null));
        assertNull(decoder.decodePosition(odd(40, 10, 15), null));
        assertResult(Status.ACQUIRED, 40, 10, decoder.decodePosition(even(40, 10, 30), null));

        // a tenth of a degree is more than 1000 steps of the encoded latitude
        ED102BPositionDecoder moved = new ED102BPositionDecoder();
        assertNull(moved.decodePosition(even(40, 10, 0), null));
        assertNull(moved.decodePosition(odd(40, 10, 15), null));
        assertNull(moved.decodePosition(even(40.1, 10, 30), null));

        // the position of the current format was not received before the one of the other format
        ED102BPositionDecoder order = new ED102BPositionDecoder();
        assertNull(order.decodePosition(odd(40, 10, 0), null));
        assertNull(order.decodePosition(even(40, 10, 15), null));
        assertNull(order.decodePosition(even(40, 10, 30), null));

        // positions encoded with all zeros do not count
        ED102BPositionDecoder zeros = new ED102BPositionDecoder();
        assertNull(zeros.decodePosition(CPREncodedPosition.ofAirborne(17, false, 0, 0, T0), null));
        assertNull(zeros.decodePosition(odd(0, 0, 15), null));
        assertNull(zeros.decodePosition(CPREncodedPosition.ofAirborne(17, false, 0, 0, T0.plusSeconds(30)), null));

        // positions are kept for 200 seconds
        ED102BPositionDecoder old = new ED102BPositionDecoder();
        assertNull(old.decodePosition(even(40, 10, 0), null));
        assertNull(old.decodePosition(odd(40, 10, 100), null));
        assertNull(old.decodePosition(even(40, 10, 201), null));
        ED102BPositionDecoder kept = new ED102BPositionDecoder();
        assertNull(kept.decodePosition(even(40, 10, 0), null));
        assertNull(kept.decodePosition(odd(40, 10, 100), null));
        assertResult(Status.ACQUIRED, 40, 10, kept.decodePosition(even(40, 10, 200), null));

        // not for TIS-B, whose window does not depend on the ground speed either
        ED102BPositionDecoder tisB = new ED102BPositionDecoder(true, ED102BPositionDecoder.DEFAULT_MAX_RANGE, true);
        assertNull(tisB.decodePosition(even(40, 10, 0), null));
        tisB.updateGroundSpeed(400., T0.plusSeconds(15));
        assertNull(tisB.decodePosition(odd(40, 10, 15), null));
        assertNull(tisB.decodePosition(even(40, 10, 30), null));
        assertResult(Status.ACQUIRED, 40, 10, tisB.decodePosition(odd(40, 10, 40), null));
    }

    /**
     * For the validation, the stored position of that rule is the one stored by the tentative position, here the odd
     * one of the two that acquired the target. Neither of them is kept for a global decode anymore.
     */
    @Test
    void aValidatingPairTooFarApartInTimeIsComparedToThePositionsThatAcquiredTheTarget() {
        // 0.0005 degrees per second are 55 m/s: 0.015 degrees in 30 seconds, 330 steps of the encoded latitude
        ED102BPositionDecoder decoder = new ED102BPositionDecoder();
        assertNull(decoder.decodePosition(even(40, 10, 0), null));
        assertResult(Status.ACQUIRED, 40.0025, 10, decoder.decodePosition(odd(40.0025, 10, 5), null));
        assertResult(Status.ACQUIRED, 40.01, 10, decoder.decodePosition(even(40.01, 10, 20), null));

        // odd, even, odd
        assertResult(Status.VALIDATED, 40.0175, 10, decoder.decodePosition(odd(40.0175, 10, 35), null));
    }

    /**
     * The stored position is the last one of its format: here the even one that acquired the target, not the one
     * before it, which is still kept for a global decode.
     */
    @Test
    void aValidatingPairTooFarApartInTimeIsComparedToTheLastStoredPosition() {
        // 0.0009 degrees per second are 100 m/s: 0.027 degrees in 30 seconds, 590 steps of the encoded latitude, but
        // 0.054 degrees in 60 seconds, 1180 steps
        ED102BPositionDecoder decoder = new ED102BPositionDecoder();
        assertNull(decoder.decodePosition(even(40, 10, 0), null));
        assertNull(decoder.decodePosition(odd(40.0135, 10, 15), null));
        assertResult(Status.ACQUIRED, 40.027, 10, decoder.decodePosition(even(40.027, 10, 30), null));
        assertResult(Status.ACQUIRED, 40.0405, 10, decoder.decodePosition(odd(40.0405, 10, 45), null));

        // even, odd, even: compared to the even position at 30 s
        assertResult(Status.VALIDATED, 40.054, 10, decoder.decodePosition(even(40.054, 10, 60), null));
    }

    /**
     * The stored position was received before the one of the other format, ED-102B §2.2.10.3.1, 1).
     */
    @Test
    void theStoredPositionOfAValidatingPairPrecedesThePositionOfTheOtherFormat() {
        ED102BPositionDecoder decoder = new ED102BPositionDecoder();
        assertNull(decoder.decodePosition(even(40, 10, 0), null));
        assertResult(Status.ACQUIRED, 40, 10, decoder.decodePosition(odd(40, 10, 5), null));
        assertResult(Status.ACQUIRED, 40, 10, decoder.decodePosition(odd(40, 10, 20), null));

        // 4 NM, more than 1000 steps of the encoded latitude, from the even position at 0 s
        assertResult(Status.ACQUIRED, 40.0667, 10, decoder.decodePosition(even(40.0667, 10, 40), null));

        // close to the even position at 40 s, but that one was received after the odd one at 20 s, which is still
        // at the old place
        assertResult(Status.ACQUIRED, 40.0667, 10, decoder.decodePosition(even(40.0667, 10, 60), null));
    }

    /**
     * A stored position is not used for longer than a position is kept for a global decode, 200 seconds.
     */
    @Test
    void aStoredPositionIsNotUsedAfter200Seconds() {
        assertEquals(Status.VALIDATED, afterEvenPositionsOnly(205).getStatus());
        assertEquals(Status.ACQUIRED, afterEvenPositionsOnly(206).getStatus());
    }

    /**
     * A target that does not move: acquired by an even and an odd position at 0 and 5 s, then even positions only,
     * until an odd one 15 seconds after the last even one, which is compared to the odd one at 5 s.
     */
    private static Result afterEvenPositionsOnly(int second) {
        ED102BPositionDecoder decoder = new ED102BPositionDecoder();
        decoder.decodePosition(even(40, 10, 0), null);
        decoder.decodePosition(odd(40, 10, 5), null);
        for (int t = 30; t <= 180; t += 30) decoder.decodePosition(even(40, 10, t), null);
        decoder.decodePosition(even(40, 10, second - 15), null);
        return decoder.decodePosition(odd(40, 10, second), null);
    }

    /**
     * That rule can pair positions that do not belong together: a target in a holding pattern, received once every
     * 90 seconds, over the fix, 4.5 NM from it and over the fix again, is acquired from these three a CPR zone off,
     * at 46N. Its next odd position does not fit that place, and with the even one after it starts a second
     * tentative position, at the right place. That one is validated, by the next odd and even position.
     */
    @Test
    void aTargetAcquiredFromPositionsFarApartInTimeIsValidatedAtTheRightPlace() {
        ED102BPositionDecoder decoder = new ED102BPositionDecoder();
        assertNull(decoder.decodePosition(even(40, 10, 0), null));
        assertNull(decoder.decodePosition(odd(39.935, 10.05, 90), null));
        Result wrong = decoder.decodePosition(even(40, 10, 180), null);
        assertEquals(Status.ACQUIRED, wrong.getStatus());
        assertEquals(46, wrong.getPosition().getLatitude(), 1e-3);

        assertNull(decoder.decodePosition(odd(40, 10, 181), null));
        assertResult(Status.AMBIGUOUS, 40, 10, decoder.decodePosition(even(40, 10, 182), null));
        assertResult(Status.AMBIGUOUS, 40, 10, decoder.decodePosition(odd(40, 10, 183), null));
        assertResult(Status.VALIDATED, 40, 10, decoder.decodePosition(even(40, 10, 184), null));
    }

    /**
     * ED-102B §2.2.10.3.1 b: an airborne target is not acquired more than 300 NM from the receiver.
     */
    @Test
    void anAirborneTargetIsNotAcquiredOutOfRange() {
        Position far = new Position(10., 30., null); // 600 NM to the south
        ED102BPositionDecoder decoder = new ED102BPositionDecoder();
        assertNull(decoder.decodePosition(even(40, 10, 0), far));
        assertResult(Status.OUT_OF_RANGE, 40, 10, decoder.decodePosition(odd(40, 10, 1), far));
        // the current position is kept for the next global decode, the other one is not
        assertResult(Status.OUT_OF_RANGE, 40, 10, decoder.decodePosition(even(40, 10, 2), far));

        Position near = new Position(10., 36., null); // 240 NM to the south
        decoder = new ED102BPositionDecoder();
        assertNull(decoder.decodePosition(even(40, 10, 0), near));
        assertResult(Status.ACQUIRED, 40, 10, decoder.decodePosition(odd(40, 10, 1), near));
    }

    /**
     * ED-102B §2.2.10.6.3: a position more than 6 NM from the last one, received at most 30 seconds before, is not
     * used, and the target keeps its position.
     */
    @Test
    void anUnreasonableOffsetIsRejected() {
        ED102BPositionDecoder decoder = track();
        // 0.2 degrees are 12 NM
        assertResult(Status.REJECTED, 40.2, 10, decoder.decodePosition(even(40.2, 10, 4), null));
        assertResult(Status.VALIDATED, 40, 10, decoder.decodePosition(odd(40, 10, 5), null));
        // 0.09 degrees are 5.4 NM
        assertResult(Status.VALIDATED, 40.09, 10, decoder.decodePosition(even(40.09, 10, 6), null));
        assertResult(Status.REJECTED, 40, 10.2, decoder.decodePosition(odd(40, 10.2, 7), null));
    }

    /**
     * ED-102B §2.2.10.6.3 NOTE 3: beyond 30 seconds, the largest offset grows with the age of the last position
     * that was used: 12 NM are too much after 55 seconds, with 11 NM allowed, and not after 70, with 14 NM.
     */
    @Test
    void theLargestOffsetGrowsWithTheAgeOfTheLastPosition() {
        ED102BPositionDecoder decoder = track();
        for (int s = 4; s <= 58; s += 2)
            assertResult(Status.REJECTED, 40.2, 10, decoder.decodePosition(even(40.2, 10, s), null));
        assertResult(Status.VALIDATED, 40.2, 10, decoder.decodePosition(even(40.2, 10, 73), null));
        assertResult(Status.VALIDATED, 40.2, 10, decoder.decodePosition(odd(40.2, 10, 74), null));
    }

    /**
     * The decoder follows one target per address: with a validated position, positions of another target with the
     * same address, 60 NM away here, are rejected and do not change it. The other target is acquired once the
     * first one has had no position for 120 seconds.
     */
    @Test
    void aSecondTargetIsRejectedUntilTheFirstOneHasExpired() {
        ED102BPositionDecoder decoder = track();
        for (int s = 4; s <= 3 + 120; s++)
            assertResult(Status.REJECTED, 41, 10, decoder.decodePosition(encode(41, 10, s), null), "t = " + s);
        assertNull(decoder.decodePosition(encode(41, 10, 124), null));
        assertResult(Status.ACQUIRED, 41, 10, decoder.decodePosition(encode(41, 10, 125), null));
        assertResult(Status.ACQUIRED, 41, 10, decoder.decodePosition(encode(41, 10, 126), null));
        assertResult(Status.VALIDATED, 41, 10, decoder.decodePosition(encode(41, 10, 127), null));

        // both from the start, alternating: the first one with an even and an odd position that both fit it wins
        decoder = new ED102BPositionDecoder();
        assertNull(decoder.decodePosition(even(40, 10, 0), null));
        assertNull(decoder.decodePosition(even(41, 10, 0), null));
        // the newest even position is the other target's, and cannot be decoded with this one: their numbers of
        // longitude zones differ
        assertResult(Status.ACQUIRED, 40, 10, decoder.decodePosition(odd(40, 10, 1), null));
        assertResult(Status.AMBIGUOUS, 41, 10, decoder.decodePosition(odd(41, 10, 1), null));
        assertResult(Status.AMBIGUOUS, 40, 10, decoder.decodePosition(even(40, 10, 2), null));
        assertResult(Status.AMBIGUOUS, 41, 10, decoder.decodePosition(even(41, 10, 2), null));
        assertResult(Status.VALIDATED, 41, 10, decoder.decodePosition(odd(41, 10, 3), null));
        assertResult(Status.REJECTED, 40, 10, decoder.decodePosition(odd(40, 10, 3), null));
        assertResult(Status.VALIDATED, 41, 10, decoder.decodePosition(even(41, 10, 4), null));
    }

    /**
     * A local decode can come out with a latitude beyond the poles: against 89.99N, that of an even position encoded
     * for 84.06N would be 90.06N. There is no position then.
     */
    @Test
    void aLocalDecodeBeyondThePoleIsNoPosition() {
        ED102BPositionDecoder decoder = new ED102BPositionDecoder();
        decoder.decodePosition(odd(89.99, 10, 0), null);
        decoder.decodePosition(even(89.99, 10, 1), null);
        decoder.decodePosition(even(89.99, 10, 2), null);
        assertResult(Status.VALIDATED, 89.99, 10, decoder.decodePosition(odd(89.99, 10, 3), null));

        assertNull(decoder.decodePosition(even(84.06, 10, 4), null));

        // the target keeps its position
        assertResult(Status.VALIDATED, 89.99, 10, decoder.decodePosition(even(89.99, 10, 5), null));
    }

    /**
     * Acquired with an odd position that is not its own, the target comes out at 70.5N 35.3W. Its even positions
     * fit that place, its odd ones do not: the next one starts a second tentative position, at the right place, and
     * that one is validated, by an even and an odd position that both fit it.
     */
    @Test
    void aTargetAcquiredInAWrongZoneIsValidatedAtTheRightPlace() {
        ED102BPositionDecoder decoder = new ED102BPositionDecoder();
        assertNull(decoder.decodePosition(odd(40, 10, 0), null));
        Result wrong = decoder.decodePosition(even(46.5, 10, 1), null);
        assertEquals(Status.ACQUIRED, wrong.getStatus());
        assertEquals(70.5, wrong.getPosition().getLatitude(), 1e-3);
        wrong = decoder.decodePosition(even(46.5, 10, 2), null);
        assertEquals(Status.ACQUIRED, wrong.getStatus());
        assertEquals(70.5, wrong.getPosition().getLatitude(), 1e-3);

        assertResult(Status.AMBIGUOUS, 46.5, 10, decoder.decodePosition(odd(46.5, 10, 3), null));
        assertResult(Status.AMBIGUOUS, 46.5, 10, decoder.decodePosition(even(46.5, 10, 4), null));
        assertResult(Status.VALIDATED, 46.5, 10, decoder.decodePosition(odd(46.5, 10, 5), null));
        assertResult(Status.VALIDATED, 46.5, 10, decoder.decodePosition(even(46.5, 10, 6), null));
    }

    /**
     * ED-102B §2.2.10.3.1 g: after 120 seconds without position, the target has none.
     */
    @Test
    void thePositionExpiresAfter120Seconds() {
        assertResult(Status.VALIDATED, 40.1, 10, track().decodePosition(even(40.1, 10, 3 + 120), null));

        ED102BPositionDecoder decoder = track();
        assertNull(decoder.decodePosition(even(40.1, 10, 3 + 121), null));
        assertResult(Status.ACQUIRED, 40.1, 10, decoder.decodePosition(odd(40.1, 10, 3 + 122), null));

        // a tentative position as well
        decoder = new ED102BPositionDecoder();
        assertNull(decoder.decodePosition(even(40, 10, 0), null));
        assertResult(Status.ACQUIRED, 40, 10, decoder.decodePosition(odd(40, 10, 1), null));
        assertNull(decoder.decodePosition(even(40, 10, 122), null));
    }

    /**
     * ED-102B §2.2.10.3.2: for a receiver on the ground, the first surface position is decoded locally against the
     * receiver's position; the validation takes a global decode of an even and an odd position received after it.
     */
    @Test
    void aSurfaceTargetIsAcquiredLocallyByAReceiverOnTheGround() {
        Position receiver = new Position(10., 50., null);
        ED102BPositionDecoder decoder = new ED102BPositionDecoder();
        assertResult(Status.ACQUIRED, 50.01, 10, decoder.decodePosition(surface(50.01, 10, false, 0), receiver));
        assertResult(Status.ACQUIRED, 50.01, 10, decoder.decodePosition(surface(50.01, 10, true, 1), receiver));
        assertResult(Status.VALIDATED, 50.01, 10, decoder.decodePosition(surface(50.01, 10, false, 2), receiver));

        // without the receiver's position, a surface position cannot be decoded
        decoder = new ED102BPositionDecoder();
        assertNull(decoder.decodePosition(surface(50.01, 10, false, 0), null));
        assertNull(decoder.decodePosition(surface(50.01, 10, true, 1), null));
    }

    /**
     * ED-102B §A.1.7.8 NOTE 2: a surface target 120 NM from the receiver is decoded locally to a place a zone off,
     * its even positions to one place and its odd ones to another. A global decode of an even and an odd one starts
     * a third tentative position, at the right place, and that one is validated. A receiver that is not on the
     * ground waits for the global decode in the first place.
     */
    @Test
    void aSurfaceTargetFarFromAReceiverOnTheGroundIsValidatedAtTheRightPlace() {
        Position receiver = new Position(10., 50., null);
        ED102BPositionDecoder decoder = new ED102BPositionDecoder();
        Result wrong = decoder.decodePosition(surface(52, 10, false, 0), receiver);
        assertEquals(Status.ACQUIRED, wrong.getStatus());
        assertEquals(50.5, wrong.getPosition().getLatitude(), 1e-3);
        // the zones of the odd format are of another size: 1.5 NM off, with 0.75 NM allowed
        wrong = decoder.decodePosition(surface(52, 10, true, 1), receiver);
        assertEquals(Status.AMBIGUOUS, wrong.getStatus());
        assertEquals(50.475, wrong.getPosition().getLatitude(), 1e-3);
        assertEquals(Status.AMBIGUOUS, decoder.decodePosition(surface(52, 10, false, 2), receiver).getStatus());
        assertResult(Status.AMBIGUOUS, 52, 10, decoder.decodePosition(surface(52, 10, true, 3), receiver));
        assertResult(Status.AMBIGUOUS, 52, 10, decoder.decodePosition(surface(52, 10, false, 4), receiver));
        assertResult(Status.VALIDATED, 52, 10, decoder.decodePosition(surface(52, 10, true, 5), receiver));
        assertResult(Status.VALIDATED, 52, 10, decoder.decodePosition(surface(52, 10, false, 6), receiver));

        ED102BPositionDecoder airborne = new ED102BPositionDecoder(false, ED102BPositionDecoder.DEFAULT_MAX_RANGE,
                false);
        assertNull(airborne.decodePosition(surface(52, 10, false, 0), receiver));
        assertResult(Status.ACQUIRED, 52, 10, airborne.decodePosition(surface(52, 10, true, 1), receiver));
        assertResult(Status.ACQUIRED, 52, 10, airborne.decodePosition(surface(52, 10, false, 2), receiver));
        assertResult(Status.VALIDATED, 52, 10, airborne.decodePosition(surface(52, 10, true, 3), receiver));
    }

    /**
     * ED-102B §2.2.10.3.2 a: a receiver that is not on the ground acquires a surface target with a global decode of
     * an even and an odd position within 25 seconds, the target reporting more than 25 kt here, and not beyond its
     * maximum operating range.
     */
    @Test
    void aSurfaceTargetIsAcquiredGloballyByAReceiverNotOnTheGround() {
        Position receiver = new Position(10., 50., null);
        ED102BPositionDecoder decoder = new ED102BPositionDecoder(false, 200_000, false);
        assertNull(decoder.decodePosition(surface(51, 10, false, 0), receiver));
        assertNull(decoder.decodePosition(surface(51, 10, true, 26), receiver));
        assertResult(Status.ACQUIRED, 51, 10, decoder.decodePosition(surface(51, 10, false, 51), receiver));

        // 111 km to the north, with a maximum operating range of 100 km
        decoder = new ED102BPositionDecoder(false, 100_000, false);
        assertNull(decoder.decodePosition(surface(51, 10, false, 0), receiver));
        assertResult(Status.OUT_OF_RANGE, 51, 10, decoder.decodePosition(surface(51, 10, true, 1), receiver));
        // both positions are discarded
        assertNull(decoder.decodePosition(surface(51, 10, false, 2), receiver));

        // positions encoded with all zeros give no position
        decoder = new ED102BPositionDecoder(false, 200_000, false);
        Duration window = Duration.ofSeconds(25);
        assertNull(decoder.decodePosition(CPREncodedPosition.ofSurface(17, false, window, 0, 0, T0), receiver));
        assertNull(decoder.decodePosition(CPREncodedPosition.ofSurface(17, true, window, 0, 0, T0.plusSeconds(1)),
                receiver));
    }

    /**
     * ED-102B §2.2.10.2 NOTE: a target that changes between the airborne and the surface format keeps its position.
     * Its offset from the last position may be 2.5 NM then, and 0.75 NM from one surface position to the next.
     */
    @Test
    void aTargetKeepsItsPositionWhenItChangesTheFormat() {
        ED102BPositionDecoder decoder = track();
        // 0.03 degrees are 1.8 NM
        assertResult(Status.VALIDATED, 40.03, 10, decoder.decodePosition(surface(40.03, 10, false, 4), null));
        assertResult(Status.REJECTED, 40.06, 10, decoder.decodePosition(surface(40.06, 10, true, 5), null));
        assertResult(Status.VALIDATED, 40.04, 10, decoder.decodePosition(surface(40.04, 10, true, 6), null));
        assertResult(Status.VALIDATED, 40.07, 10, decoder.decodePosition(even(40.07, 10, 7), null));

        // 0.05 degrees are 3 NM
        assertResult(Status.REJECTED, 40.05, 10, track().decodePosition(surface(40.05, 10, false, 4), null));

        // an airborne target is validated by an even and an odd surface position as well
        decoder = new ED102BPositionDecoder();
        assertNull(decoder.decodePosition(even(40, 10, 0), null));
        assertResult(Status.ACQUIRED, 40, 10, decoder.decodePosition(odd(40, 10, 1), null));
        assertResult(Status.ACQUIRED, 40.01, 10, decoder.decodePosition(surface(40.01, 10, false, 2), null));
        assertResult(Status.VALIDATED, 40.01, 10, decoder.decodePosition(surface(40.01, 10, true, 3), null));
    }

    private static CPREncodedPosition raw(boolean odd, int xz, int yz, int second) {
        return CPREncodedPosition.ofAirborne(17, odd, yz, xz, T0.plusSeconds(second));
    }

    private static CPREncodedPosition rawSurface(boolean odd, int xz, int yz, int second) {
        return CPREncodedPosition.ofSurface(17, odd, Duration.ofSeconds(25), yz, xz, T0.plusSeconds(second));
    }

    /**
     * The test procedure of ED-102B §2.4.10.6.2 for the validation, steps 2 to 4: pair 1 acquires the target,
     * which is reported; pair 2 from another place is not reported. Then either pair, repeated, is reported with its
     * odd position, but not with its even one.
     */
    @Test
    void ed102bTestProcedureForTheValidation() {
        for (boolean repeatPair1 : new boolean[]{true, false}) {
            ED102BPositionDecoder decoder = new ED102BPositionDecoder();
            assertNull(decoder.decodePosition(even(39, -74, 0), null));
            assertResult(Status.ACQUIRED, 39, -74, decoder.decodePosition(odd(39, -74, 1), null));
            assertNull(decoder.decodePosition(even(44, -74, 2), null));
            assertFalse(decoder.decodePosition(odd(44, -74, 3), null).isAccepted());

            double lat = repeatPair1 ? 39 : 44;
            assertFalse(decoder.decodePosition(even(lat, -74, 4), null).isAccepted());
            assertResult(Status.VALIDATED, lat, -74, decoder.decodePosition(odd(lat, -74, 5), null));
            assertResult(Status.VALIDATED, lat, -74, decoder.decodePosition(even(lat, -74, 6), null));
            assertResult(Status.VALIDATED, lat, -74, decoder.decodePosition(odd(lat, -74, 7), null));
        }
    }

    /**
     * The test procedures of ED-102B §2.4.10.6.3, steps 1 and 2, and §2.4.10.7.1, with the values of their tables:
     * an even and an odd position 6.004 and 6.103 NM from the target's are not reported and do not change the
     * target's position. Without duplicate address processing, the candidate duplicate track they are to initiate
     * is a second tentative position here, which goes when the target is validated.
     */
    @Test
    void ed102bTestProcedureForTheLocalReasonablenessTest() {
        ED102BPositionDecoder decoder = new ED102BPositionDecoder();
        assertNull(decoder.decodePosition(raw(false, 71361, 65500, 0), null));
        Result result = decoder.decodePosition(raw(true, 98304, 51301, 1), null);
        assertEquals(Status.ACQUIRED, result.getStatus());
        assertEquals(38.998346, result.getPosition().getLatitude(), 1e-6);
        assertEquals(-74.000000, result.getPosition().getLongitude(), 1e-6);
        result = decoder.decodePosition(raw(false, 71361, 65536, 2), null);
        assertEquals(Status.ACQUIRED, result.getStatus());
        assertEquals(39.000000, result.getPosition().getLatitude(), 1e-6);
        assertEquals(-74.000025, result.getPosition().getLongitude(), 1e-6);

        assertNull(decoder.decodePosition(raw(false, 71386, 67724, 3), null));
        result = decoder.decodePosition(raw(true, 98328, 53488, 4), null);
        assertEquals(Status.AMBIGUOUS, result.getStatus());
        assertEquals(39.100156, result.getPosition().getLatitude(), 1e-6);
        assertEquals(-73.998535, result.getPosition().getLongitude(), 1e-6);

        // the target's own positions validate it, where it was
        assertResult(Status.AMBIGUOUS, 39, -74, decoder.decodePosition(raw(false, 71361, 65536, 5), null));
        assertResult(Status.VALIDATED, 39, -74, decoder.decodePosition(odd(39, -74, 6), null));
        // from then on, the other positions are rejected
        assertEquals(Status.REJECTED, decoder.decodePosition(raw(false, 71386, 67724, 7), null).getStatus());
        assertEquals(Status.REJECTED, decoder.decodePosition(raw(true, 98328, 53488, 8), null).getStatus());
        assertResult(Status.VALIDATED, 39, -74, decoder.decodePosition(raw(false, 71361, 65536, 9), null));
    }

    /**
     * The test procedure of ED-102B §2.4.10.6.3, steps 3 and 4, for surface positions, with the values of its
     * tables: an even and an odd position 3.7 NM from the target's do not change its position.
     */
    @Test
    void ed102bTestProcedureForTheLocalReasonablenessTestOnTheSurface() {
        Position receiver = new Position(-74., 39.3, null);
        ED102BPositionDecoder decoder = new ED102BPositionDecoder(false, ED102BPositionDecoder.DEFAULT_MAX_RANGE,
                false);
        assertNull(decoder.decodePosition(rawSurface(false, 23302, 130929, 0), receiver));
        Result result = decoder.decodePosition(rawSurface(true, 0, 74133, 1), receiver);
        assertEquals(Status.ACQUIRED, result.getStatus());
        assertEquals(38.998357, result.getPosition().getLatitude(), 1e-6);
        assertEquals(-74.000000, result.getPosition().getLongitude(), 1e-6);
        result = decoder.decodePosition(rawSurface(false, 23302, 0, 2), receiver);
        assertEquals(Status.ACQUIRED, result.getStatus());
        assertEquals(39.000000, result.getPosition().getLatitude(), 1e-6);
        assertEquals(-73.999995, result.getPosition().getLongitude(), 1e-6);

        assertNull(decoder.decodePosition(rawSurface(false, 23424, 5373, 3), receiver));
        assertFalse(decoder.decodePosition(rawSurface(true, 120, 79557, 4), receiver).isAccepted());

        assertFalse(decoder.decodePosition(rawSurface(false, 23302, 0, 5), receiver).isAccepted());
        assertResult(Status.VALIDATED, 38.998357, -74, decoder.decodePosition(rawSurface(true, 0, 74133, 6), receiver));
        assertEquals(Status.REJECTED, decoder.decodePosition(rawSurface(false, 23424, 5373, 7), receiver).getStatus());
    }

    /**
     * The position a decode returns is the caller's: changing it does not move the target.
     */
    @Test
    void changingTheReturnedPositionLeavesTheTargetAlone() {
        ED102BPositionDecoder decoder = track();
        Position returned = decoder.decodePosition(even(40, 10, 4), null).getPosition();
        returned.setLatitude(50.);
        assertResult(Status.VALIDATED, 40, 10, decoder.decodePosition(odd(40, 10, 5), null));

        // nor a tentative position
        decoder = new ED102BPositionDecoder();
        assertNull(decoder.decodePosition(even(40, 10, 0), null));
        decoder.decodePosition(odd(40, 10, 1), null).getPosition().setLatitude(50.);
        decoder.decodePosition(even(40, 10, 2), null).getPosition().setLatitude(50.);
        assertResult(Status.VALIDATED, 40, 10, decoder.decodePosition(odd(40, 10, 3), null));
    }

    /**
     * The supplier gives a TIS-B target the rules for TIS-B.
     */
    @Test
    void theSupplierTellsTisBTargetsApart() {
        PositionDecoderSupplier<Result> supplier = PositionDecoderSupplier.ed102bPositionDecoder();
        for (QualifiedAddress.Source source : QualifiedAddress.Source.values()) {
            PositionDecoder<Result> decoder =
                    supplier.apply(new QualifiedAddress(0x40621D, QualifiedAddress.Type.ICAO24, source));
            assertNull(decoder.decodePosition(even(40, 10, 0), null));
            decoder.updateGroundSpeed(400., T0.plusSeconds(15));
            Result result = decoder.decodePosition(odd(40, 10, 15), null);
            if (source == QualifiedAddress.Source.TIS_B) assertNull(result);
            else assertResult(Status.ACQUIRED, 40, 10, result);
        }
    }

    /**
     * The altitude of the message is set on the position of a result, and does not reach the target's position.
     */
    @Test
    void theAltitudeIsSetOnThePosition() {
        ED102BPositionDecoder decoder = track();
        Result result = decoder.decodePosition(even(40, 10, 4), null);
        result.setAltitude(1000., Position.AltitudeType.BAROMETRIC_ALTITUDE);
        assertEquals(1000., result.getPosition().getAltitude());
        assertEquals(Position.AltitudeType.BAROMETRIC_ALTITUDE, result.getPosition().getAltitudeType());
        assertEquals(Status.VALIDATED, result.getStatus());
        assertResult(Status.VALIDATED, 40, 10, decoder.decodePosition(odd(40, 10, 5), null));
    }

    @Test
    void aResultSurvivesSerialization() throws Exception {
        Result result = new Result(new Position(10., 50., null), Status.AMBIGUOUS);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(result);
        }
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            assertEquals(result, in.readObject());
        }
        assertNotEquals(result, new Result(new Position(10., 50., null), Status.VALIDATED));
    }

}
