package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.ics.IcsServerTelemetry;
import io.github.jvfl2006.industrialelectrodynamics.ics.IcsSignalBus;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

/**
 * Narrow read-only adapter for the existing authoritative IED electrical solver.
 * This class intentionally stays in the main package so it can use the native
 * identity, residency and solver-suspension gates without exposing them publicly.
 *
 * Never changes device configuration, activates a block, loads a remote chunk,
 * or invents measurements from nominal equipment ratings.
 */
public final class IcsNativeReadAdapter {
    private IcsNativeReadAdapter() {}

    public static void observe(ServerLevel level, BlockPos target) {
        if (!level.getServer().isSameThread() || !NativeLoadedWorld.loaded(level, target)
                || !NativeAuthorityRuntime.suppressed(level)) return;
        if (!(NativeLoadedWorld.entity(level, target) instanceof IedDeviceBlockEntity device)
                || device.isRemoved()) return;
        String nativeType = device.nativeDeviceType();
        if (nativeType == null || nativeType.equals("supervisor")
                || nativeType.startsWith("coil:") || nativeType.startsWith("conductor:")) return;
        try {
            // Requires live device identity, correct graph lease and healthy authority.
            CompoundTag panel = NativeAuthorityRuntime.livePanel(level, device);
            if (panel == null || panel.getBoolean("numericalSuspended")) return;
            IcsSignalBus bus = IcsServerTelemetry.bus(level);
            long tick = level.getGameTime();
            String kind = panel.getString("kind");
            switch (kind) {
                case "grid" -> {
                    if (panel.getBoolean("measured")) {
                        put(bus, level, target, tick, panel, "vrms", "V");
                        put(bus, level, target, tick, panel, "irms", "A");
                        put(bus, level, target, tick, panel, "watts", "W");
                        put(bus, level, target, tick, panel, "frequency", "Hz");
                    }
                }
                case "transformer" -> {
                    if (panel.getBoolean("pmeasured")) transformer(bus, level, target, tick, panel, "p");
                    if (panel.getBoolean("smeasured")) transformer(bus, level, target, tick, panel, "s");
                }
                case "phase" -> {
                    if (panel.getBoolean("lineMeasured")) {
                        for (String key : new String[]{"vab", "vbc", "vca"}) put(bus, level, target, tick, panel, key, "V");
                        put(bus, level, target, tick, panel, "totalW", "W");
                        put(bus, level, target, tick, panel, "totalVA", "VA");
                        put(bus, level, target, tick, panel, "totalPF", "");
                        put(bus, level, target, tick, panel, "neutral", "A");
                        put(bus, level, target, tick, panel, "unbalance", "%");
                    }
                }
                case "converter" -> {
                    if (panel.getBoolean("measured")) {
                        for (String key : new String[]{"ab", "bc", "ca"})
                            put(bus, level, target, tick, panel, key, "V");
                        put(bus, level, target, tick, panel, "outputW", "W");
                    }
                }
                case "generator_ac" -> {
                    put(bus, level, target, tick, panel, "rpm", "rpm");
                    put(bus, level, target, tick, panel, "hz", "Hz");
                    put(bus, level, target, tick, panel, "temperature", "C");
                    put(bus, level, target, tick, panel, "meanReactionTorque", "Nm");
                    for (int i=0; i<3; i++) {
                        put(bus, level, target, tick, panel, "v"+i, "V");
                        put(bus, level, target, tick, panel, "i"+i, "A");
                        put(bus, level, target, tick, panel, "w"+i, "W");
                    }
                }
                default -> {
                    // Unknown equipment stays explicitly unavailable, not a fake zero.
                }
            }
        } catch (IllegalStateException | IllegalArgumentException ignored) {
            // Disconnected, unloaded, quarantined or identity-stale devices stop
            // publishing. Existing values automatically become STALE.
        }
    }

    private static void transformer(IcsSignalBus bus, ServerLevel level, BlockPos pos, long tick,
                                    CompoundTag panel, String side) {
        put(bus, level, pos, tick, panel, side+"v", "V");
        put(bus, level, pos, tick, panel, side+"i", "A");
        put(bus, level, pos, tick, panel, side+"p", "W");
        put(bus, level, pos, tick, panel, side+"s", "VA");
        put(bus, level, pos, tick, panel, side+"pf", "");
        put(bus, level, pos, tick, panel, side+"f", "Hz");
    }

    private static void put(IcsSignalBus bus, ServerLevel level, BlockPos pos,
                            long tick, CompoundTag panel, String key, String unit) {
        if (!panel.contains(key, 99)) return;
        double value = panel.getDouble(key);
        if (Double.isFinite(value)) bus.publish(IcsServerTelemetry.key(level,pos,key.toLowerCase(java.util.Locale.ROOT)),tick,value,unit);
    }
}
