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

/**
 * Decoding of the ADS-B Wx PIREP messages, TYPE Code 27, ED-102B §2.2.3.2.8.2, which report meteorological
 * conditions a pilot described: {@link de.serosystems.lib1090.decoding.pirep.WxPIREP} for the subfields that
 * stand for a number or a range of numbers, one enum per subfield that names a condition, and
 * {@link de.serosystems.lib1090.decoding.pirep.Layer} for the four subfields that describe a layer, which each of the
 * three messages carries.
 * <p>
 * Every enum covers all values of its subfield, so each value a message can carry has a constant, a reserved one
 * included.
 */
package de.serosystems.lib1090.decoding.pirep;
