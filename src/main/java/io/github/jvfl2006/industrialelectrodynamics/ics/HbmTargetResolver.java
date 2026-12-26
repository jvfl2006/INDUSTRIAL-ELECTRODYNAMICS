package io.github.jvfl2006.industrialelectrodynamics.ics;

import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.fml.ModList;

/**
 * Resolves HBM RBMK column filler blocks and multiblock part proxies to their
 * authoritative base/controller BlockPos without ever force-loading chunks.
 */
public final class HbmTargetResolver {
    private static final String FILLER_CLASS = "com.hbm_m.block.machines.rbmk.RBMKColumnFillerBlock";
    private static final String PART_CLASS = "com.hbm_m.interfaces.IMultiblockPart";
    private static final String ROR_INFO_CLASS = "com.hbm_m.api.redstoneoverradio.IRORInfo";

    private record Binding(
        Class<?> fillerBlock, Method findBase,
        Class<?> multiblockPart, Method getControllerPos,
        Class<?> rorInfo, Method rorResolve
    ) {}

    private static volatile Binding binding;
    private static volatile boolean attempted;

    private HbmTargetResolver() {}

    private static Binding binding(ClassLoader loader) {
        if (attempted) return binding;
        synchronized (HbmTargetResolver.class) {
            if (!attempted) {
                try {
                    Class<?> filler = Class.forName(FILLER_CLASS, false, loader);
                    Method findBase = filler.getMethod("findBase", BlockGetter.class, BlockPos.class);
                    Class<?> part = Class.forName(PART_CLASS, false, loader);
                    Method ctrl = part.getMethod("getControllerPos");
                    Class<?> info = Class.forName(ROR_INFO_CLASS, false, loader);
                    Method resolve = null;
                    try {
                        resolve = info.getMethod("resolve", LevelReader.class, BlockPos.class);
                    } catch (NoSuchMethodException ignored) {}
                    binding = new Binding(filler, findBase, part, ctrl, info, resolve);
                } catch (ReflectiveOperationException | LinkageError | SecurityException ignored) {
                    // HBM not present or incompatible API; fail safely.
                }
                attempted = true;
            }
        }
        return binding;
    }

    private static boolean validLoaded(ServerLevel level, BlockPos pos) {
        if (pos == null || !level.getWorldBorder().isWithinBounds(pos)
                || pos.getY() < level.getMinBuildHeight() || pos.getY() >= level.getMaxBuildHeight()) {
            return false;
        }
        return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }

    /**
     * Resolves a clicked world position to its canonical BlockEntity position.
     * Returns null if out of bounds or chunk is unloaded.
     */
    public static BlockPos resolvePos(ServerLevel level, BlockPos pos) {
        if (level == null || !validLoaded(level, pos)) return null;
        if (!ModList.get().isLoaded("hbm_m")) return pos;

        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return null;
        var state = chunk.getBlockState(pos);
        Binding api = binding(state.getBlock().getClass().getClassLoader());
        if (api == null) return pos;

        try {
            if (api.fillerBlock().isInstance(state.getBlock())) {
                Object base = api.findBase().invoke(null, level, pos);
                if (base instanceof BlockPos basePos && validLoaded(level, basePos)) {
                    return basePos;
                }
            }
            BlockEntity be = chunk.getBlockEntity(pos);
            if (be != null && !api.rorInfo().isInstance(be) && api.multiblockPart().isInstance(be)) {
                Object ctrl = api.getControllerPos().invoke(be);
                if (ctrl instanceof BlockPos ctrlPos && validLoaded(level, ctrlPos)) {
                    return ctrlPos;
                }
            }
            if (be == null && api.rorResolve() != null) {
                Object resolved = api.rorResolve().invoke(null, level, pos);
                if (resolved instanceof BlockEntity resolvedBe && !resolvedBe.isRemoved()) {
                    BlockPos rPos = resolvedBe.getBlockPos();
                    if (validLoaded(level, rPos)) return rPos;
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            // Fall back to original pos safely.
        }
        return pos;
    }
}
