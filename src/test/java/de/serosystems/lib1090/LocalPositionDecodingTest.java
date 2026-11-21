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

package de.serosystems.lib1090;

import de.serosystems.lib1090.cpr.CPREncodedPosition;
import de.serosystems.lib1090.cpr.HeuristicPositionDecoder;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

public class LocalPositionDecodingTest {

    // a reference just west of the antimeridian, for a target just east of it at 10N 179.98W
    private static final Position REFERENCE = new Position(179.99, 10., 0.);

    /**
     * A local decode across the antimeridian returns a longitude within [-180, 180), as the global decode does.
     */
    @Test
    public void airborneAcrossAntimeridian_isNormalized() {
        CPREncodedPosition cpr = CPREncodedPosition.ofAirborne(17, false, 87381, 65966, Instant.EPOCH);

        Position local = cpr.decodeLocal(REFERENCE);
        assertEquals(-179.98, local.getLongitude(), 1e-4);
        assertEquals(10., local.getLatitude(), 1e-4);
    }

    /**
     * The same holds for surface positions, which span a quarter of the longitude range per zone. Decoded against
     * the receiver, the position passes the check of its coordinates: as a target's first position, it is only not
     * confirmed yet.
     */
    @Test
    public void surfaceAcrossAntimeridian_isNormalized() {
        CPREncodedPosition cpr = CPREncodedPosition.ofSurface(17, false, false, 87381, 1718, Instant.EPOCH);

        Position local = cpr.decodeLocal(REFERENCE);
        assertEquals(-179.98, local.getLongitude(), 1e-4);
        assertEquals(10., local.getLatitude(), 1e-4);
        assertEquals(EnumSet.of(HeuristicPositionDecoder.Check.CONFIRMATION),
                new HeuristicPositionDecoder().decodePosition(cpr, REFERENCE).getFailedChecks());
    }

    /**
     * Against a reference within half a latitude zone of a pole, a local decode can come out with a latitude beyond
     * it: an even position encoded for 84.06N would be at 90.06N against 89.99N. There is no position then, as for
     * the global decode.
     */
    @Test
    public void beyondThePole_isNull() {
        CPREncodedPosition cpr = CPREncodedPosition.ofAirborne(17, false, 1311, 0, Instant.EPOCH);

        assertNull(cpr.decodeLocal(new Position(0., 89.99, 0.)));
        assertEquals(84.06, cpr.decodeLocal(new Position(0., 86., 0.)).getLatitude(), 1e-4);
        // the same at the south pole, for a position encoded for 84.06S
        assertNull(CPREncodedPosition.ofAirborne(17, false, (1 << 17) - 1311, 0, Instant.EPOCH)
                .decodeLocal(new Position(0., -89.99, 0.)));
        // the pole itself is a position
        assertEquals(90., CPREncodedPosition.ofAirborne(17, false, 0, 0, Instant.EPOCH)
                .decodeLocal(new Position(0., 89.99, 0.)).getLatitude(), 1e-9);
    }

}
