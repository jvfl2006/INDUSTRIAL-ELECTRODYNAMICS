package io.github.jvfl2006.industrialelectrodynamics.ics;

import io.github.jvfl2006.industrialelectrodynamics.IndustrialElectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.LeviathanWorldOperation;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Small server-side adapter. It does not tick the turbine, invoke a panel
 * mutation, load a chunk or touch client rendering.
 */
@Mod.EventBusSubscriber(modid = IndustrialElectrodynamics.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class IcsServerTelemetry {
    private static final Map<ServerLevel, IcsSignalBus> BUSES =
            Collections.synchronizedMap(new WeakHashMap<>());

    private IcsServerTelemetry() {}

    public static IcsSignalBus bus(ServerLevel level) {
        if (!level.getServer().isSameThread())
            throw new IllegalStateException("ICS registry is server-thread owned");
        return BUSES.computeIfAbsent(level, unused -> new IcsSignalBus());
    }

    public static IcsSignalBus.Key key(ServerLevel level, BlockPos pos, String metric) {
        return new IcsSignalBus.Key(level.dimension().location().toString(), pos.asLong(), metric);
    }

    public static void recordLeviathan(ServerLevel level, BlockPos pos, LeviathanWorldOperation op) {
        if (!level.getServer().isSameThread()) return;
        IcsSignalBus registry = bus(level);
        long tick = level.getGameTime();
        // Actual solver readings, no estimates and no rewriting the physics engine.
        sample(registry, level, pos, tick, "rpm", op.rpm(), "rpm");
        sample(registry, level, pos, tick, "target_rpm", op.targetRpm(), "rpm");
        sample(registry, level, pos, tick, "opening", op.opening() * 100, "%");
        sample(registry, level, pos, tick, "power_w", op.deliveredPowerW(), "W");
        sample(registry, level, pos, tick, "steam_flow", op.visualFlow() * 100, "%");
        sample(registry, level, pos, tick, "shaft_load", op.visualLoad() * 100, "%");
        sample(registry, level, pos, tick, "tripped", op.tripped() ? 1 : 0, "bool");
        sample(registry, level, pos, tick, "maintenance", op.maintenance() ? 1 : 0, "bool");
        sample(registry, level, pos, tick, "shaft_brake", op.shaftBrake() ? 1 : 0, "bool");
        sample(registry, level, pos, tick, "venting", op.venting() ? 1 : 0, "bool");
        sample(registry, level, pos, tick, "vent_seconds", op.ventTicksRemaining() / 20.0, "s");
    }

    private static void sample(IcsSignalBus bus, ServerLevel level, BlockPos pos, long tick,
                               String metric, double value, String unit) {
        bus.publish(key(level, pos, metric), tick, value, unit);
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            // Transient cache. No world data is destroyed or changed.
            IcsSignalBus bus = BUSES.remove(level);
            if (bus != null) bus.reset();
        }
    }
}
