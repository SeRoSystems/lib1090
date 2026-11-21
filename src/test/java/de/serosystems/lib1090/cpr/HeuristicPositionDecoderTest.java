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
import de.serosystems.lib1090.cpr.HeuristicPositionDecoder.Check;
import de.serosystems.lib1090.cpr.HeuristicPositionDecoder.Result;
import de.serosystems.lib1090.msgs.adsb.AirbornePositionV0Msg;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.time.Instant;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class HeuristicPositionDecoderTest {

    // the well-known pair for 40621D, which decodes globally to 52.2658N 3.9389E
    private static final String EVEN = "8D40621D58C382D690C8AC2863A7";
    private static final String ODD = "8D40621D58C386435CC412692AD6";
    private static final Instant T0 = Instant.ofEpochSecond(1_600_000_000L);

    private static CPREncodedPosition cpr(String raw, Instant timestamp) throws Exception {
        return new AirbornePositionV0Msg(raw, timestamp).getCPREncodedPosition();
    }

    /**
     * The position a decode returns is the caller's: changing it does not move the reference the next local decode
     * of the same target uses.
     */
    @Test
    void changingTheReturnedPositionLeavesTheReferenceAlone() throws Exception {
        HeuristicPositionDecoder untouched = new HeuristicPositionDecoder(true);
        HeuristicPositionDecoder changed = new HeuristicPositionDecoder(true);
        for (HeuristicPositionDecoder decoder : new HeuristicPositionDecoder[]{untouched, changed})
            assertNull(decoder.decodePosition(cpr(EVEN, T0), null));

        assertNotNull(untouched.decodePosition(cpr(ODD, T0.plusSeconds(1)), null));
        Position returned = changed.decodePosition(cpr(ODD, T0.plusSeconds(1)), null).getPosition();
        assertEquals(52.2658, returned.getLatitude(), 1e-4);
        returned.setLatitude(returned.getLatitude() + 5);
        returned.setLongitude(returned.getLongitude() + 5);

        // 30 s later the even frame is too old to pair with, so the next odd frame is decoded locally
        Position expected = untouched.decodePosition(cpr(ODD, T0.plusSeconds(31)), null).getPosition();
        Position actual = changed.decodePosition(cpr(ODD, T0.plusSeconds(31)), null).getPosition();
        assertEquals(expected.getLatitude(), actual.getLatitude(), 1e-9);
        assertEquals(expected.getLongitude(), actual.getLongitude(), 1e-9);
        assertEquals(52.2658, actual.getLatitude(), 1e-4);
    }

    /**
     * Airborne CPR encoding with 17 bits, ED-102B §A.1.7.3.
     */
    static CPREncodedPosition encode(double lat, double lon, boolean odd, Instant timestamp) {
        int i = odd ? 1 : 0;
        double dLat = 360.0 / (60 - i);
        int yz = (int) Math.floor((1 << 17) * mod(lat, dLat) / dLat + 0.5);
        double rLat = dLat * (yz / (double) (1 << 17) + Math.floor(lat / dLat));
        double dLon = 360.0 / Math.max(nl(rLat) - i, 1);
        int xz = (int) Math.floor((1 << 17) * mod(lon, dLon) / dLon + 0.5);
        return CPREncodedPosition.ofAirborne(17, odd, yz % (1 << 17), xz % (1 << 17), timestamp);
    }

    private static double mod(double x, double y) {
        return x - y * Math.floor(x / y);
    }

    private static int nl(double lat) {
        if (lat == 0) return 59;
        if (Math.abs(lat) == 87) return 2;
        if (Math.abs(lat) > 87) return 1;
        double a = 1 - Math.cos(Math.PI / 30);
        double b = Math.pow(Math.cos(Math.toRadians(lat)), 2);
        return (int) Math.floor(2 * Math.PI / Math.acos(1 - a / b));
    }

    /**
     * A track at 40N 10E, whose last position, at T0 + 3 s, is reasonable.
     */
    private static HeuristicPositionDecoder track() {
        HeuristicPositionDecoder decoder = new HeuristicPositionDecoder();
        for (int s = 0; s < 4; s++) decoder.decodePosition(encode(40, 10, s % 2 == 1, T0.plusSeconds(s)), null);
        return decoder;
    }

    /**
     * After two hours, the target is 4° further north, more than half an even zone of 6°. Decoded locally against
     * the old position, it came out at 38N, flagged reasonable. Now it is decoded as a new target: no position
     * without a pair, and one not yet reasonable with it.
     */
    @Test
    void anOldPositionIsNoReference() throws Exception {
        HeuristicPositionDecoder decoder = track();
        assertTrue(decoder.decodePosition(encode(40, 10, false, T0.plusSeconds(4)), null).isReasonable());

        HeuristicPositionDecoder returned = track();
        assertNull(returned.decodePosition(encode(44, 10, false, T0.plusSeconds(7200)), null));
        Result global = returned.decodePosition(encode(44, 10, true, T0.plusSeconds(7201)), null);
        assertEquals(44, global.getPosition().getLatitude(), 1e-3);
        assertEquals(10, global.getPosition().getLongitude(), 1e-3);
        assertFalse(global.isReasonable());
        assertEquals(EnumSet.of(Check.CONFIRMATION), global.getFailedChecks());
    }

    /**
     * The last position stays the reference for 120 s.
     */
    @Test
    void theReferenceExpiresAfter120Seconds() throws Exception {
        Result local = track().decodePosition(encode(40.1, 10, false, T0.plusSeconds(3 + 120)), null);
        assertEquals(40.1, local.getPosition().getLatitude(), 1e-3);
        assertTrue(local.isReasonable());

        assertNull(track().decodePosition(encode(40.1, 10, false, T0.plusSeconds(3 + 121)), null));
    }

    /**
     * An even frame for 46.5N 10E, e.g. from a duplicate address, pairs with the track's last odd frame to 70.5N
     * 35.3W, flagged not reasonable. As the reference, it made the true target's following even frames decode
     * locally to 70N 31.5W, reasonable from the fourth on. Now they give no position until a pair is available again.
     */
    @Test
    void anUnreasonablePositionIsNoReference() throws Exception {
        HeuristicPositionDecoder decoder = track();
        Result wrong = decoder.decodePosition(encode(46.5, 10, false, T0.plusSeconds(4)), null);
        assertEquals(70.5, wrong.getPosition().getLatitude(), 1e-3);
        assertFalse(wrong.isReasonable());
        assertEquals(EnumSet.of(Check.GLOBAL_LOCAL_MATCH, Check.PAIR_DISTANCE,
                Check.SPEED), wrong.getFailedChecks());

        for (int s = 16; s <= 40; s += 4)
            assertNull(decoder.decodePosition(encode(40, 10, false, T0.plusSeconds(s)), null), "t = " + s);

        Position global = decoder.decodePosition(encode(40, 10, true, T0.plusSeconds(41)), null).getPosition();
        assertEquals(40, global.getLatitude(), 1e-3);
        assertEquals(10, global.getLongitude(), 1e-3);
    }

    /**
     * A position is reasonable once two positions that passed all other checks precede it, and it says which check
     * it failed otherwise.
     */
    @Test
    void aPositionSaysWhichChecksItFailed() {
        HeuristicPositionDecoder decoder = new HeuristicPositionDecoder();
        assertNull(decoder.decodePosition(encode(40, 10, false, T0), null));
        for (int s = 1; s <= 2; s++)
            assertEquals(EnumSet.of(Check.CONFIRMATION),
                    decoder.decodePosition(encode(40, 10, s % 2 == 1, T0.plusSeconds(s)), null).getFailedChecks());
        Result third = decoder.decodePosition(encode(40, 10, true, T0.plusSeconds(3)), null);
        assertTrue(third.isReasonable());
        assertEquals(Collections.emptySet(), third.getFailedChecks());
        // a decoded position is a horizontal one
        assertNull(third.getPosition().getAltitude());

        // 17 s later, the odd frame is too old to pair with: decoded locally, half a degree in 17 s is too fast
        Result fast = decoder.decodePosition(encode(40.5, 10, false, T0.plusSeconds(20)), null);
        assertEquals(40.5, fast.getPosition().getLatitude(), 1e-3);
        assertEquals(EnumSet.of(Check.SPEED), fast.getFailedChecks());

        // the same without speed test, but with a receiver 1000 km to the south
        HeuristicPositionDecoder far = new HeuristicPositionDecoder(true);
        Position receiver = new Position(10., 31., null);
        assertNull(far.decodePosition(encode(40, 10, false, T0), receiver));
        assertEquals(EnumSet.of(Check.RECEIVER_RANGE),
                far.decodePosition(encode(40, 10, true, T0.plusSeconds(1)), receiver).getFailedChecks());
    }

    /**
     * Surface CPR encoding with 17 bits, ED-102B §A.1.7.4.
     */
    static CPREncodedPosition encodeSurface(double lat, double lon, boolean odd, Instant timestamp) {
        int i = odd ? 1 : 0;
        double dLat = 90.0 / (60 - i);
        int yz = (int) Math.floor((1 << 17) * mod(lat, dLat) / dLat + 0.5);
        double rLat = dLat * (yz / (double) (1 << 17) + Math.floor(lat / dLat));
        double dLon = 90.0 / Math.max(nl(rLat) - i, 1);
        int xz = (int) Math.floor((1 << 17) * mod(lon, dLon) / dLon + 0.5);
        return CPREncodedPosition.ofSurface(17, odd, true, yz % (1 << 17), xz % (1 << 17), timestamp);
    }

    /**
     * A surface target at 180 kt north, whose even frame pairs with an 18 s old odd one: the global decode is a zone,
     * about 170 km, off and flagged not reasonable. As the reference, it kept the following local decodes that far
     * off, reasonable from the third on. Now they are decoded against the receiver, and come out right once the odd
     * frame is too old to pair with.
     */
    @Test
    void anUnreasonableSurfacePositionIsNoReference() throws Exception {
        Position receiver = new Position(10.0, 50.0, null);
        double degreesPerSecond = 92.6 / 111195; // 180 kt north
        HeuristicPositionDecoder decoder = new HeuristicPositionDecoder();
        assertEquals(50, decoder.decodePosition(encodeSurface(50, 10, true, T0), receiver).getPosition()
                .getLatitude(), 1e-3);

        Result wrong = decoder.decodePosition(encodeSurface(50 + 18 * degreesPerSecond, 10, false,
                T0.plusSeconds(18)), receiver);
        assertEquals(51.5, wrong.getPosition().getLatitude(), 0.1);
        assertFalse(wrong.isReasonable());

        // the odd frame pairs for 25 s
        Result last = null;
        for (int s = 26; s <= 32; s += 2) {
            last = decoder.decodePosition(encodeSurface(50 + s * degreesPerSecond, 10, false, T0.plusSeconds(s)),
                    receiver);
            assertEquals(50 + s * degreesPerSecond, last.getPosition().getLatitude(), 1e-3, "t = " + s);
            assertEquals(10, last.getPosition().getLongitude(), 1e-3, "t = " + s);
        }
        assertTrue(last.isReasonable());
    }

    /**
     * A target that crosses the antimeridian is decoded locally to a longitude within [-180, 180), and so passes
     * the check of its coordinates.
     */
    @Test
    void aLocalDecodeAcrossTheAntimeridianIsReasonable() {
        HeuristicPositionDecoder decoder = new HeuristicPositionDecoder();
        for (int s = 0; s < 4; s++) decoder.decodePosition(encode(10, 179.99, s % 2 == 1, T0.plusSeconds(s)), null);

        // 17 s later, the odd frame is too old to pair with
        Result local = decoder.decodePosition(encode(10, -179.98, false, T0.plusSeconds(20)), null);
        assertEquals(-179.98, local.getPosition().getLongitude(), 1e-4);
        assertEquals(10, local.getPosition().getLatitude(), 1e-4);
        assertTrue(local.isReasonable());
    }

    private static final Position POSITION = new Position(10., 50., null);

    /**
     * A result does not change: a further failed check gives another one, and neither the set it was created from
     * nor the one it returns changes it.
     */
    @Test
    void aResultDoesNotChange() {
        Result passed = new Result(POSITION);
        assertTrue(passed.isReasonable());
        assertTrue(passed.getFailedChecks().isEmpty());

        Result failed = passed.withFailedCheck(Check.SPEED);
        assertTrue(passed.isReasonable());
        assertFalse(failed.isReasonable());
        assertEquals(EnumSet.of(Check.SPEED), failed.getFailedChecks());
        assertSame(POSITION, failed.getPosition());
        assertSame(failed, failed.withFailedCheck(Check.SPEED));
        assertEquals(EnumSet.of(Check.SPEED, Check.RECEIVER_RANGE),
                failed.withFailedCheck(Check.RECEIVER_RANGE).getFailedChecks());

        Set<Check> checks = EnumSet.of(Check.PAIR_DISTANCE);
        Result copied = new Result(POSITION, checks);
        checks.add(Check.SPEED);
        assertEquals(EnumSet.of(Check.PAIR_DISTANCE), copied.getFailedChecks());
        assertThrows(UnsupportedOperationException.class, () -> copied.getFailedChecks().add(Check.SPEED));
        assertThrows(UnsupportedOperationException.class, () -> passed.getFailedChecks().add(Check.SPEED));
    }

    /**
     * A target at 89.99N 10E with a reasonable position; its last position is an even one of T0 + 3 s.
     */
    private static HeuristicPositionDecoder nearThePole(boolean disableSpeedTest) {
        HeuristicPositionDecoder decoder = new HeuristicPositionDecoder(disableSpeedTest);
        assertNull(decoder.decodePosition(encode(89.99, 10, true, T0), null));
        for (int s = 1; s <= 3; s++)
            assertNotNull(decoder.decodePosition(encode(89.99, 10, s % 2 == 0, T0.plusSeconds(s)), null));
        return decoder;
    }

    /**
     * A local decode can come out with a latitude beyond the poles: against 89.99N, that of an even position encoded
     * for 84.06N would be 90.06N. There is no position then, and the decoder keeps its reference: the target's next
     * position is decoded locally against it.
     */
    @Test
    void aLocalDecodeBeyondThePoleIsNoPosition() {
        HeuristicPositionDecoder decoder = nearThePole(false);

        // too long after the last odd position for a global decode
        assertNull(decoder.decodePosition(encode(84.06, 10, false, T0.plusSeconds(20)), null));

        Result next = decoder.decodePosition(encode(89.99, 10, false, T0.plusSeconds(21)), null);
        assertTrue(next.isReasonable());
        assertEquals(89.99, next.getPosition().getLatitude(), 1e-3);
    }

    /**
     * A globally decoded position that has no local decode against the target's last position, as its latitude would
     * be beyond the poles, does not match it.
     */
    @Test
    void aGlobalDecodeWithoutLocalDecodeFailsTheMatch() {
        HeuristicPositionDecoder decoder = nearThePole(true);

        // too long after the last even position for a global decode; against 89.99N, its local decode would be at
        // 90.16N
        assertNull(decoder.decodePosition(encode(84.06, 10, true, T0.plusSeconds(20)), null));

        Result global = decoder.decodePosition(encode(84.06, 10, false, T0.plusSeconds(21)), null);
        assertEquals(84.06, global.getPosition().getLatitude(), 1e-3);
        assertEquals(EnumSet.of(Check.GLOBAL_LOCAL_MATCH), global.getFailedChecks());
    }

    /**
     * The altitude of the message is set on the position of a result.
     */
    @Test
    void theAltitudeIsSetOnThePosition() {
        Result result = new Result(new Position(10., 50., null), EnumSet.of(Check.CONFIRMATION));
        result.setAltitude(1000., Position.AltitudeType.BAROMETRIC_ALTITUDE);
        assertEquals(new Position(10., 50., 1000., Position.AltitudeType.BAROMETRIC_ALTITUDE), result.getPosition());
        assertEquals(EnumSet.of(Check.CONFIRMATION), result.getFailedChecks());
    }

    @Test
    void aResultSurvivesSerialization() throws Exception {
        for (Result result : new Result[]{new Result(POSITION),
                new Result(POSITION).withFailedCheck(Check.CONFIRMATION)}) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
                out.writeObject(result);
            }
            try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
                assertEquals(result, in.readObject());
            }
        }
    }

    @Test
    void equalPositionsWithEqualChecksAreEqual() {
        Result a = new Result(new Position(10., 50., null), EnumSet.of(Check.SPEED));
        Result b = new Result(POSITION).withFailedCheck(Check.SPEED);
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, new Result(POSITION));
    }

}
