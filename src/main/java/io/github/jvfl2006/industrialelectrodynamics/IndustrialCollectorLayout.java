package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Deterministic physical offsets, independent of Block/registry bootstrap.
 * The four electrical phase identities are never inferred from item placement order.
 */
final class IndustrialCollectorLayout {
    private static final int[] LATERAL = {-2, -1, 1, 2};
    private IndustrialCollectorLayout() {}
    static BlockPos position(BlockPos master, Direction.Axis axis, int port) {
        if(port < 0 || port >= LATERAL.length) throw new IllegalArgumentException("industrial port");
        Direction side = axis == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
        return master.above().relative(side, LATERAL[port]);
    }
    static BlockPos masterPosition(BlockPos terminal, Direction.Axis axis, int port) {
        if(port < 0 || port >= LATERAL.length) throw new IllegalArgumentException("industrial port");
        Direction side = axis == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
        return terminal.below().relative(side, -LATERAL[port]);
    }
}
