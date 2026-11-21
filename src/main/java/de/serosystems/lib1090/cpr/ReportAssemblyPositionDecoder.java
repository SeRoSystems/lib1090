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
import de.serosystems.lib1090.PositionResult;

import java.io.Serializable;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

/**
 * Stateful decoder for positions with the rules the ADS-B standards give the Report Assembly Function, as far as
 * they concern the position of a target. The rules by which a target is acquired differ between the standards and
 * are those of the subclasses, {@link ED102APositionDecoder} and {@link ED102BPositionDecoder}. Common to both, with
 * the same section numbers in ED-102A and ED-102B, are:
 * <ul>
 *     <li>the validation of the position that acquired the target by a second global decode, §2.2.10.6.2</li>
 *     <li>local decoding against the target's last position from then on, with the reasonableness test of
 *     §2.2.10.6.3, see §2.2.10.4.1.2 a and §2.2.10.4.2.2 a</li>
 *     <li>the expiry of the position after 120 seconds, ED-102A §2.2.10.3.1 f and §2.2.10.3.2 f, ED-102B
 *     §2.2.10.3.1 g and §2.2.10.3.2 f</li>
 * </ul>
 * Until a position is validated, the decoder keeps several tentative positions of the target, where the standards
 * keep one: a position that does not fit a tentative position never changes it, but may, with one of the other
 * format, start another one. A position that is a CPR zone off the target, e.g. from an even and an odd position
 * that do not belong together, fits the target's positions of one format only; these then start a tentative position
 * at the right place, and of the two, only the right one can be validated: by an even and an odd position that both
 * fitted it. While there is more than one tentative position, positions are {@link Status#AMBIGUOUS}.
 * <p>
 * A tentative position stores the last even and the last odd position that started or fitted it. These are the
 * stored positions an even and an odd position that validate it are compared to where the rules of a subclass ask
 * for it, see {@link ED102BPositionDecoder}. An even and an odd position that start a tentative position have none
 * yet and are compared to the positions kept for a global decode.
 * <p>
 * The decoder follows one target per address. The duplicate address processing of §2.2.10.7 is not part of it: once
 * a position is validated, a position that does not fit it is {@link Status#REJECTED} and has no further effect, so
 * that of two targets with the same address, the one validated first is followed until it has had no position for
 * 120 seconds. The reports and their modes are not part of it either: for the position of a target, the Acquisition
 * and the Track State do not differ. The deletion of a target's records after 250 seconds without any message,
 * §2.2.10.1.3 b, is left to the owner of the decoder, e.g. {@link de.serosystems.lib1090.StatefulModeSDecoder}.
 * <p>
 * Where the decoder is stricter than the standards:
 * <ul>
 *     <li>The largest offset from the last position grows with the age of that position beyond 30 seconds. The
 *     standards give the test for a last position of up to 30 seconds ago; ED-102B accepts any position beyond
 *     that, and §2.2.10.6.3 NOTE 3 there suggests this as additional protection.</li>
 *     <li>Airborne positions are kept for a global decode for 200 seconds, the time §2.2.10.1.3 a requires messages
 *     to be retained for, and surface positions for 50 seconds, the largest time an even and an odd one may be
 *     apart.</li>
 * </ul>
 */
public abstract class ReportAssemblyPositionDecoder implements PositionDecoder<ReportAssemblyPositionDecoder.Result> {

    /**
     * What became of a decoded position.
     */
    public enum Status {
        /**
         * The position is the target's only tentative one: acquired, but not validated by a second global decode
         * yet, §2.2.10.6.2. The standards report such a position.
         */
        ACQUIRED,

        /**
         * The target has more than one tentative position, e.g. after an even and an odd position that contradict
         * the first one, or with two targets using the same address. The position is of the tentative position
         * most recently started among those it fits. Which one is the target's shows with the next
         * {@link #VALIDATED} position.
         */
        AMBIGUOUS,

        /**
         * The position is the target's, and the decode that acquired the target has been validated.
         */
        VALIDATED,

        /**
         * The position failed the reasonableness test of §2.2.10.6.3 against the target's validated position: it
         * is too far from it. It is not used; the target keeps its position.
         */
        REJECTED,

        /**
         * The globally decoded position that would have acquired the target is too far from the receiver, ED-102A
         * §2.2.10.3.1 a and §2.2.10.3.2 a, ED-102B §2.2.10.3.1 b and §2.2.10.3.2 a. It is discarded.
         */
        OUT_OF_RANGE
    }

    /**
     * A decoded position and what became of it, see {@link Status}.
     * <p>
     * As the decoder returns it, the position is the horizontal one: its altitude is null, since a CPR encoded
     * position has none. {@link #setAltitude(Double, Position.AltitudeType)} adds that of the message the position
     * came from, as {@link de.serosystems.lib1090.StatefulModeSDecoder#extractPosition} does.
     */
    public static final class Result implements PositionResult, Serializable {
        private static final long serialVersionUID = -6182035471859202764L;

        private final Position position;
        private final Status status;

        /**
         * @param position the decoded position, must not be null
         * @param status   what became of it, must not be null
         */
        public Result(Position position, Status status) {
            this.position = Objects.requireNonNull(position, "position must not be null");
            this.status = Objects.requireNonNull(status, "status must not be null");
        }

        /**
         * @return the decoded position, with latitude and longitude in decimal degrees (WGS84); without altitude
         * unless it has been set
         */
        public Position getPosition() {
            return position;
        }

        @Override
        public void setAltitude(Double altitude, Position.AltitudeType type) {
            position.setAltitude(altitude, type);
        }

        /**
         * @return what became of the position
         */
        public Status getStatus() {
            return status;
        }

        /**
         * Check this before using the position.
         *
         * @return true if the position is the target's, i.e. {@link Status#ACQUIRED} or {@link Status#VALIDATED};
         * false if it was discarded
         */
        public boolean isAccepted() {
            return status == Status.ACQUIRED || status == Status.VALIDATED;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            Result that = (Result) o;
            return position.equals(that.position) && status == that.status;
        }

        @Override
        public int hashCode() {
            return 31 * position.hashCode() + status.hashCode();
        }

        @Override
        public String toString() {
            return "Result{" +
                    "position=" + position +
                    ", status=" + status +
                    '}';
        }
    }

    static final double NM = 1852; // meters

    /**
     * The default maximum operating range of the receiver [m], 300 NM
     */
    public static final double DEFAULT_MAX_RANGE = 300 * NM;

    // largest offset from the last position, §2.2.10.6.3 b
    private static final double MAX_OFFSET_AIRBORNE = 6 * NM;
    private static final double MAX_OFFSET_SURFACE = 0.75 * NM;
    private static final double MAX_OFFSET_TRANSITION = 2.5 * NM; // between an airborne and a surface position

    // age of the last position [s] up to which §2.2.10.6.3 b gives the largest offset
    private static final double REFERENCE_AGE_FOR_OFFSET = 30;

    // largest difference of the second global decode and the local one, §2.2.10.6.2 c
    private static final double VALIDATION_TOLERANCE_AIRBORNE = 5;
    private static final double VALIDATION_TOLERANCE_SURFACE = 1.25;

    // time without position after which a position is invalid, ED-102A §2.2.10.3.1 f and §2.2.10.3.2 f, ED-102B
    // §2.2.10.3.1 g and §2.2.10.3.2 f
    private static final Duration POSITION_TIMEOUT = Duration.ofSeconds(120);

    // how long a position is kept for a global decode. Airborne: as long as §2.2.10.1.3 a requires messages to be
    // retained, for the rule of ED-102B §2.2.10.3.1, 1) to 3), which takes positions further apart in time than
    // the largest time an even and an odd one may otherwise be apart, 20 seconds. Surface: that largest time,
    // §2.2.10.3.2
    private static final Duration AIRBORNE_BUFFER_TIMEOUT = Duration.ofSeconds(200);
    private static final Duration SURFACE_BUFFER_TIMEOUT = Duration.ofSeconds(50);

    private static final int MAX_TENTATIVE = 4;
    private static final int MAX_BUFFERED = 32;

    /**
     * A position of the target, tentative or validated, with the format and the time of the message it is from.
     */
    private static final class Track {
        private Position position;
        private Instant time;
        private boolean surface;
        // the last even and the last odd message that started or fitted this position while it was tentative
        private CPREncodedPosition lastEven;
        private CPREncodedPosition lastOdd;

        Track(Position decoded, CPREncodedPosition cpr) {
            set(decoded, cpr);
        }

        void set(Position decoded, CPREncodedPosition cpr) {
            // a copy of the coordinates, so that a caller changing the returned position cannot move the reference
            position = new Position(decoded.getLongitude(), decoded.getLatitude(), null);
            time = cpr.getTimestamp();
            surface = cpr.isSurface();
        }

        CPREncodedPosition stored(boolean odd) {
            return odd ? lastOdd : lastEven;
        }

        void store(CPREncodedPosition cpr) {
            CPREncodedPosition current = stored(cpr.isOddFormat());
            if (current != null && cpr.getTimestamp().isBefore(current.getTimestamp())) return;
            if (cpr.isOddFormat()) lastOdd = cpr;
            else lastEven = cpr;
        }

        /**
         * Local decode of a message against this position, which it does not change: see
         * {@link #update(CPREncodedPosition, Position)} for that.
         *
         * @return the decoded position, whether it fits this one or not; null if there is none: its latitude would
         * be beyond the poles
         */
        Position decodeLocal(CPREncodedPosition cpr) {
            return cpr.decodeLocal(position);
        }

        /**
         * Updates this position by the local decode of a message against it, if that passes the reasonableness test
         * of §2.2.10.6.3: the position is not an unreasonable offset from this one. Where §2.2.10.6.3 b and
         * §2.2.10.4.1.2 a (1) disagree, a position at exactly the largest offset passes. The standards give the
         * largest offset for a last position of up to 30 seconds ago, derived from the largest speed over that time
         * (§2.2.10.6.3 NOTE 2); for an older one, it grows with the age accordingly (ED-102B §2.2.10.6.3 NOTE 3).
         *
         * @param cpr   the message
         * @param local its local decode against this position, see {@link #decodeLocal(CPREncodedPosition)}; may be
         *              null
         * @return true if the decoded position fits this one, which it has then replaced; false if it does not, or
         * if there is none
         */
        boolean update(CPREncodedPosition cpr, Position local) {
            if (local == null)
                return false;

            double maxOffset = cpr.isSurface() != surface ? MAX_OFFSET_TRANSITION :
                    cpr.isSurface() ? MAX_OFFSET_SURFACE : MAX_OFFSET_AIRBORNE;
            double age = gap(time, cpr.getTimestamp()).toMillis() / 1000.;
            boolean fits = local.haversine(position) <= maxOffset * Math.max(1, age / REFERENCE_AGE_FOR_OFFSET);
            if (fits) {
                set(local, cpr);
                return true;
            }
            return false;
        }
    }

    /**
     * A position message kept for a global decode with a later one, with the tentative positions it fitted when it
     * was received.
     */
    private static final class Buffered {
        private final CPREncodedPosition cpr;
        private final List<Track> fitted;

        Buffered(CPREncodedPosition cpr, List<Track> fitted) {
            this.cpr = cpr;
            this.fitted = fitted;
        }
    }

    // the validated position; null if the target has none
    private Track track;
    // the tentative positions while there is no validated one, in the order they were started
    private final List<Track> tentative = new ArrayList<>(MAX_TENTATIVE);
    // sorted by timestamp
    private final List<Buffered> buffer = new ArrayList<>();

    /**
     * The rules by which a target is acquired are those of the subclasses in this package.
     */
    ReportAssemblyPositionDecoder() {
    }

    /**
     * Whether an even and an odd position may be decoded globally together. They are of the same size and both
     * airborne or both surface positions.
     *
     * @param cpr      the position just received
     * @param partner  the position of the other format, received before
     * @param previous the last position of the format of {@code cpr} received before {@code partner}: if the two
     *                 fitted the same tentative position, the one stored by it, otherwise the one still kept for a
     *                 global decode; null if there is none
     */
    abstract boolean mayPair(CPREncodedPosition cpr, CPREncodedPosition partner, CPREncodedPosition previous);

    /**
     * Whether a surface position that fits no tentative position is decoded locally against the receiver's
     * position.
     */
    abstract boolean acquiresSurfaceTargetLocally();

    /**
     * The largest distance [m] from the receiver of a global decode that acquires a target.
     *
     * @param surface whether the target is a surface target
     */
    abstract double maxRange(boolean surface);

    /**
     * Whether the position just received is kept for a later global decode if the one with it is too far from the
     * receiver. The other position of that decode is not.
     *
     * @param surface whether the target is a surface target
     */
    abstract boolean keepsPositionOutOfRange(boolean surface);

    /**
     * Decodes the next position of the target.
     *
     * @param cpr      CPR encoded position
     * @param receiver position of the receiver, for the range tests and as the reference for surface positions.
     *                 Surface positions repeat every 90 degrees of latitude and longitude, so that even a global
     *                 decode of an even and an odd one gives several places, of which the one nearest to a
     *                 reference is taken (§A.1.7.8). Null if unknown: there are no range tests then, and a
     *                 target that has no position yet gets none from surface positions. A target that has one,
     *                 e.g. from its airborne phase, is its own reference: its surface positions are decoded locally
     *                 against its position, and globally, for the validation, with that position as the reference
     * @return the decoded position, without altitude, and what became of it; check {@link Result#isAccepted()}
     * before using it. Null if there is no position: the message fits no tentative position and was kept for a global
     * decode with a later one, or its local decode against the target's validated position would have a latitude
     * beyond the poles
     */
    @Override
    public Result decodePosition(CPREncodedPosition cpr, Position receiver) {
        if (cpr == null) return null;

        if (track != null) {
            // the position is not valid anymore if the target has had none for too long
            if (gap(track.time, cpr.getTimestamp()).compareTo(POSITION_TIMEOUT) > 0) {
                track = null;
            } else {
                // §2.2.10.4.1.2 a and §2.2.10.4.2.2 a
                Position local = track.decodeLocal(cpr);
                // no position: its latitude would be beyond the poles
                if (local == null)
                    return null;
                if (!track.update(cpr, local))
                    return new Result(local, Status.REJECTED);
                return new Result(local, Status.VALIDATED);
            }
        }

        return initiate(cpr, receiver);
    }

    /**
     * The target has no validated position: §2.2.10.3 and §2.2.10.6.2.
     */
    private Result initiate(CPREncodedPosition cpr, Position receiver) {
        expire(cpr.getTimestamp());

        // the tentative positions the message fits are updated by it, §A.1.7.10.2 NOTE
        List<Track> fitted = new ArrayList<>(MAX_TENTATIVE);
        for (Track t : tentative) {
            Position local = t.decodeLocal(cpr);
            if (t.update(cpr, local)) {
                fitted.add(t);
            }
        }

        Result result = pair(cpr, fitted, receiver);
        // only now: a message is compared to the one stored before it
        for (Track t : fitted) t.store(cpr);
        return result;
    }

    /**
     * Global decode of a message with one kept for it, or, if there is none, keeping the message for a later one.
     *
     * @param fitted the tentative positions the message fits
     */
    private Result pair(CPREncodedPosition cpr, List<Track> fitted, Position receiver) {
        // validation, §2.2.10.6.2: a global decode with a message that fitted one of the same tentative
        // positions, the newest first. Both were then received after the messages that started it (a)
        for (int i = buffer.size() - 1; i >= 0; i--) {
            Buffered partner = buffer.get(i);
            if (!pairs(partner.cpr, cpr) || Collections.disjoint(partner.fitted, fitted)) continue;

            List<Track> common = new ArrayList<>(fitted);
            common.retainAll(partner.fitted);
            // a global decode of surface positions gives one place per 90° quadrant, and takes a reference to tell
            // which: without the receiver's position, the tentative position, which may be a CPR zone, i.e. a few
            // degrees, off, but is in the right quadrant
            Position global = decodeGlobal(cpr, partner.cpr, stored(common, cpr, partner.cpr),
                    receiver != null ? receiver : common.get(0).position);
            if (global == null || outOfRange(global, cpr, receiver)) continue;
            buffer.remove(i);

            double tolerance = cpr.isSurface() ? VALIDATION_TOLERANCE_SURFACE : VALIDATION_TOLERANCE_AIRBORNE;
            for (Track t : common) {
                // its position is the local decode of the current message (b and c)
                if (t.position.haversine(global) <= tolerance) {
                    track = t;
                    tentative.clear();
                    buffer.clear();
                    return new Result(new Position(t.position.getLongitude(), t.position.getLatitude(), null),
                            Status.VALIDATED);
                }
            }

            // the tentative positions are not validated: the global decode takes their place (d)
            for (Track t : common) remove(t);
            return startTentative(global, cpr, partner.cpr);
        }

        // acquisition, §2.2.10.3: a global decode with any other message, the newest first. This includes
        // messages that fitted a tentative position: a position a CPR zone off the target fits the target's
        // messages of one format, but not those of the other
        Position outOfRange = null;
        for (int i = buffer.size() - 1; i >= 0; i--) {
            Buffered partner = buffer.get(i);
            if (!pairs(partner.cpr, cpr) || !Collections.disjoint(partner.fitted, fitted)) continue;
            // a global decode of surface positions gives one place per 90° quadrant, and takes a reference to tell
            // which: without the receiver's position, there is none here
            if (cpr.isSurface() && receiver == null) continue;

            Position global = decodeGlobal(cpr, partner.cpr, previous(i, cpr), receiver);
            if (global == null) continue;

            if (outOfRange(global, cpr, receiver)) {
                buffer.remove(i);
                if (outOfRange == null) outOfRange = global;
                continue;
            }

            // a global decode at a tentative position the message fits would validate it, but the other message
            // did not fit it when it was received, so the two may not be independent of the ones that started it
            boolean atFitted = false;
            for (Track t : fitted)
                atFitted |= t.position.haversine(global) <=
                        (cpr.isSurface() ? VALIDATION_TOLERANCE_SURFACE : VALIDATION_TOLERANCE_AIRBORNE);
            if (atFitted) continue;

            buffer.remove(i);
            return startTentative(global, cpr, partner.cpr);
        }

        if (outOfRange != null) {
            if (keepsPositionOutOfRange(cpr.isSurface())) addBuffered(new Buffered(cpr, fitted));
            return new Result(outOfRange, Status.OUT_OF_RANGE);
        }

        if (cpr.isSurface() && fitted.isEmpty() && receiver != null && acquiresSurfaceTargetLocally()) {
            Position local = cpr.decodeLocal(receiver);
            // there is none if its latitude would be beyond the poles
            if (local != null) return startTentative(local, cpr, null);
        }

        addBuffered(new Buffered(cpr, fitted));
        if (fitted.isEmpty()) return null;

        // of the tentative positions the message fits, the one started last
        Position newest = fitted.get(fitted.size() - 1).position;
        return new Result(new Position(newest.getLongitude(), newest.getLatitude(), null), tentativeStatus());
    }

    /**
     * @param decoded the position of the message
     * @param cpr     the message that starts the tentative position
     * @param partner the message it was decoded globally with; null for a local decode
     */
    private Result startTentative(Position decoded, CPREncodedPosition cpr, CPREncodedPosition partner) {
        if (tentative.size() >= MAX_TENTATIVE) {
            Track oldest = tentative.get(0);
            for (Track t : tentative)
                if (t.time.isBefore(oldest.time)) oldest = t;
            remove(oldest);
        }
        Track started = new Track(decoded, cpr);
        if (partner != null) started.store(partner);
        started.store(cpr);
        tentative.add(started);
        return new Result(decoded, tentativeStatus());
    }

    private Status tentativeStatus() {
        return tentative.size() == 1 ? Status.ACQUIRED : Status.AMBIGUOUS;
    }

    /**
     * Removes a tentative position, together with the messages that fitted it.
     */
    private void remove(Track t) {
        tentative.remove(t);
        buffer.removeIf(b -> b.fitted.contains(t));
    }

    private void addBuffered(Buffered entry) {
        int i = buffer.size();
        while (i > 0 && buffer.get(i - 1).cpr.getTimestamp().isAfter(entry.cpr.getTimestamp())) i--;
        buffer.add(i, entry);
        if (buffer.size() > MAX_BUFFERED) buffer.remove(0);
    }

    private void expire(Instant now) {
        for (Track t : new ArrayList<>(tentative))
            if (Duration.between(t.time, now).compareTo(POSITION_TIMEOUT) > 0) remove(t);
        buffer.removeIf(b -> expired(b.cpr, now));
    }

    private static boolean expired(CPREncodedPosition cpr, Instant now) {
        return Duration.between(cpr.getTimestamp(), now)
                .compareTo(cpr.isSurface() ? SURFACE_BUFFER_TIMEOUT : AIRBORNE_BUFFER_TIMEOUT) > 0;
    }

    /**
     * Global decode of a message with a buffered one, if the rules allow the two to be decoded together.
     *
     * @param partner   the buffered message, of the other format
     * @param previous  the last message of the format of {@code cpr} received before {@code partner}; null if there
     *                  is none
     * @param reference for a surface position, must not be null then
     * @return the position of the message; null if the two may not be decoded together or cannot be, e.g. if their
     * numbers of longitude zones differ
     */
    private Position decodeGlobal(CPREncodedPosition cpr, CPREncodedPosition partner, CPREncodedPosition previous,
                                  Position reference) {
        return mayPair(cpr, partner, previous) ? cpr.decodeGlobal(partner, reference, false) : null;
    }

    /**
     * The last message of the format of {@code cpr} stored by the tentative positions a pair validates, received
     * before the partner and not longer ago than a message is kept for a global decode.
     *
     * @param tracks  the tentative positions both messages of the pair fitted
     * @param cpr     the message just received
     * @param partner the message of the other format, received before
     * @return the message; null if there is none
     */
    private static CPREncodedPosition stored(List<Track> tracks, CPREncodedPosition cpr, CPREncodedPosition partner) {
        return tracks.stream()
                .map(t -> t.stored(cpr.isOddFormat()))
                .filter(c -> c != null && compatible(c, cpr) &&
                        c.getTimestamp().isBefore(partner.getTimestamp()) &&
                        !expired(c, cpr.getTimestamp()))
                .max(Comparator.comparing(CPREncodedPosition::getTimestamp))
                .orElse(null);
    }

    /**
     * The last buffered message of the format of {@code cpr} received before the partner at the given index, for a
     * pair that starts a tentative position.
     *
     * @return the message; null if there is none
     */
    private CPREncodedPosition previous(int partnerIndex, CPREncodedPosition cpr) {
        for (int i = partnerIndex - 1; i >= 0; i--) {
            CPREncodedPosition candidate = buffer.get(i).cpr;
            if (candidate.isOddFormat() == cpr.isOddFormat() && compatible(candidate, cpr)) return candidate;
        }
        return null;
    }

    private boolean outOfRange(Position global, CPREncodedPosition cpr, Position receiver) {
        return receiver != null && receiver.haversine(global) > maxRange(cpr.isSurface());
    }

    /**
     * Whether two messages are an even and an odd one that can be decoded together.
     */
    private static boolean pairs(CPREncodedPosition a, CPREncodedPosition b) {
        return a.isOddFormat() != b.isOddFormat() && compatible(a, b);
    }

    private static boolean compatible(CPREncodedPosition a, CPREncodedPosition b) {
        return a.getNBits() == b.getNBits() && a.isSurface() == b.isSurface();
    }

    /**
     * The time between two timestamps, whichever is the earlier one: Duration.abs() of a negative duration goes
     * through BigDecimal on Java 8.
     */
    static Duration gap(Instant a, Instant b) {
        return b.isAfter(a) ? Duration.between(a, b) : Duration.between(b, a);
    }

}
