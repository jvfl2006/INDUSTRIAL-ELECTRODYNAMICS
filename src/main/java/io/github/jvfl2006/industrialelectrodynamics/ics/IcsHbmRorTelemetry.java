package io.github.jvfl2006.industrialelectrodynamics.ics;

import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.fml.ModList;

/**
 * Optional HBM's Nuclear Tech Modernized read-only Redstone-Over-Radio bridge.
 *
 * Designed from the publicly inspectable FFA branch API. At runtime it checks
 * that the exact published interface and VALUE getter signatures exist; the
 * original beta.2 JAR must still be tested for verified compatibility.
 *
 * No compile/runtime hard dependency, no RTTY broadcasts, no invocation of
 * IRORInteractive.runRORFunction, no chunk loading or reactor simulation.
 */
public final class IcsHbmRorTelemetry {
    private static final String PROVIDER =
            "com.hbm_m.api.redstoneoverradio.IRORValueProvider";
    private static volatile Binding binding;
    private static volatile boolean attempted;

    private record Binding(Class<?> type, Method info, Method value) {}
    private IcsHbmRorTelemetry() {}

    private static Binding binding(ClassLoader loader) {
        if (attempted) return binding;
        synchronized (IcsHbmRorTelemetry.class) {
            if (!attempted) {
                try {
                    Class<?> type = Class.forName(PROVIDER, false, loader);
                    Method info = type.getMethod("getFunctionInfo");
                    Method value = type.getMethod("provideRORValue", String.class);
                    if (info.getReturnType().equals(String[].class)
                            && value.getReturnType().equals(String.class)) {
                        binding = new Binding(type, info, value);
                    }
                } catch (ReflectiveOperationException | LinkageError | SecurityException ignored) {
                    // The connected HBM version does not advertise this API.
                }
                attempted = true;
            }
        }
        return binding;
    }

    /** Returns a count of published authoritative numerical measurements. */
    public static int observe(ServerLevel level, BlockPos pos) {
        if (!ModList.get().isLoaded("hbm_m") || !level.getServer().isSameThread())
            return 0;
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return 0;
        BlockEntity target = chunk.getBlockEntity(pos);
        if (target == null || target.isRemoved()) return 0;
        Binding api = binding(target.getClass().getClassLoader());
        if (api == null || !api.type().isInstance(target)) return 0;
        try {
            // Always discover names at the target, never guess reactor metrics.
            Object rawInfo = api.info().invoke(target);
            if (!(rawInfo instanceof String[] advertised)) return 0;
            var samples = IcsRorSamples.typed(advertised, name -> {
                try {
                    Object value = api.value().invoke(target, name);
                    return value instanceof String text ? text : null;
                } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
                    return null;
                }
            });
            if (samples.isEmpty()) return 0;
            IcsSignalBus bus = IcsServerTelemetry.bus(level);
            long tick = level.getGameTime();
            int written = 0;
            for (var item : samples.entrySet()) {
                // ROR source strings are unitless. Unit inference without verified
                // HBM documentation would misleadingly invent physical dimensions.
                if (bus.publish(IcsServerTelemetry.key(level, pos, item.getKey()),
                        tick, item.getValue().value(), item.getValue().unit())) written++;
            }
            return written;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            // An optional mod mismatch is an OFFLINE signal, not a world crash.
            return 0;
        }
    }
}
