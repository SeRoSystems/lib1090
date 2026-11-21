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

import de.serosystems.lib1090.PositionResult;
import de.serosystems.lib1090.msgs.QualifiedAddress;

import java.util.Objects;
import java.util.function.Function;

/**
 * Creates the position decoder of a new target.
 *
 * @param <P> what the decoders return, see {@link PositionDecoder}
 */
public interface PositionDecoderSupplier<P extends PositionResult>
        extends Function<QualifiedAddress, PositionDecoder<P>> {

    static PositionDecoderSupplier<HeuristicPositionDecoder.Result> heuristicPositionDecoder() {
        return address -> new HeuristicPositionDecoder();
    }

    static PositionDecoderSupplier<HeuristicPositionDecoder.Result> heuristicPositionDecoder(
            final boolean disableSpeedTest) {
        return address -> new HeuristicPositionDecoder(disableSpeedTest);
    }

    /**
     * @return a supplier of decoders with the rules of ED-102A, for a receiver with a maximum operating range of
     * 300 NM, see {@link ED102APositionDecoder}
     */
    static PositionDecoderSupplier<ReportAssemblyPositionDecoder.Result> ed102aPositionDecoder() {
        return ed102aPositionDecoder(ReportAssemblyPositionDecoder.DEFAULT_MAX_RANGE);
    }

    /**
     * @param maxRange maximum operating range of the receiver [m]
     * @return a supplier of decoders with the rules of ED-102A, see {@link ED102APositionDecoder}
     */
    static PositionDecoderSupplier<ReportAssemblyPositionDecoder.Result> ed102aPositionDecoder(
            final double maxRange) {
        return address -> new ED102APositionDecoder(maxRange);
    }

    /**
     * @return a supplier of decoders with the rules of ED-102B, for a receiver on the ground with a maximum
     * operating range of 300 NM, see {@link ED102BPositionDecoder}
     */
    static PositionDecoderSupplier<ReportAssemblyPositionDecoder.Result> ed102bPositionDecoder() {
        return ed102bPositionDecoder(true, ED102BPositionDecoder.DEFAULT_MAX_RANGE);
    }

    /**
     * @param receiverOnGround whether the receiver is on the ground, see
     *                         {@link ED102BPositionDecoder#ED102BPositionDecoder(boolean, double, boolean)}
     * @param maxRange         maximum operating range of the receiver [m]
     * @return a supplier of decoders with the rules of ED-102B, see {@link ED102BPositionDecoder}; a TIS-B target
     * gets one with the rules for TIS-B
     */
    static PositionDecoderSupplier<ReportAssemblyPositionDecoder.Result> ed102bPositionDecoder(
            final boolean receiverOnGround, final double maxRange) {
        return address -> new ED102BPositionDecoder(receiverOnGround, maxRange,
                address.getSource() == QualifiedAddress.Source.TIS_B);
    }

    /**
     * @return a supplier of decoders that decode each position with the library's own rules and with those of
     * ED-102B, both with their defaults, see {@link HybridPositionDecoder}: the first result is that of a
     * {@link HeuristicPositionDecoder}, the second one that of an {@link ED102BPositionDecoder}
     */
    static PositionDecoderSupplier<HybridPositionDecoder.Result<HeuristicPositionDecoder.Result,
            ReportAssemblyPositionDecoder.Result>> hybridPositionDecoder() {
        return hybridPositionDecoder(heuristicPositionDecoder(), ed102bPositionDecoder());
    }

    /**
     * @param first  supplier of the first decoder of each target, must not be null
     * @param second supplier of the second decoder of each target, must not be null
     * @param <A>    what the first decoders return
     * @param <B>    what the second decoders return
     * @return a supplier of decoders that decode each position with a decoder of either supplier, see
     * {@link HybridPositionDecoder}
     */
    static <A extends PositionResult, B extends PositionResult>
    PositionDecoderSupplier<HybridPositionDecoder.Result<A, B>> hybridPositionDecoder(
            final PositionDecoderSupplier<A> first, final PositionDecoderSupplier<B> second) {
        Objects.requireNonNull(first, "first must not be null");
        Objects.requireNonNull(second, "second must not be null");
        return address -> new HybridPositionDecoder<>(first.apply(address), second.apply(address));
    }
}
