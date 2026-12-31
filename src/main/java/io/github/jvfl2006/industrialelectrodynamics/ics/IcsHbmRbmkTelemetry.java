package io.github.jvfl2006.industrialelectrodynamics.ics;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.fml.ModList;

/**
 * Optional, read-only inspection of HBM 0.3.0-beta.2/beta.3 RBMK console
 * snapshots and RBMK column/equipment block entities.
 *
 * Never walks unloaded chunks, never force-loads chunks, never simulates
 * heat/flux, and never mutates RBMK state.
 */
public final class IcsHbmRbmkTelemetry {
    private static final String CONSOLE_CLASS =
            "com.hbm_m.blockentity.machines.MachineRbmkConsoleBlockEntity";
    private static final String RBMK_PKG = "com.hbm_m.blockentity.machines.rbmk.";

    private record ConsoleBinding(Class<?> console, Field columns, Field reactorOrigin,
                                  Field fluxBuffer, Field data) {}

    private record ColumnBinding(
        Class<?> baseCol, Field heat, Field reasimWater, Field reasimSteam, Method maxHeat, Method hasLid,
        Class<?> controlCol, Field targetLevel, Field power, Field hasPower,
        Class<?> boilerCol, Field lastOutput, Method getSteamGrade,
        Class<?> coolerCol, Field lastCooled,
        Class<?> outgasserCol, Field progress, Field duration, Field lastUsedFlux,
        Class<?> autoloaderCol, Field cycle, Method hasFuel, Method hasSpace,
        Class<?> craneCol, Field setUpCrane, Field craneProgress, Field loadedHeat, Field loadedEnrichment, Method hasItemLoaded,
        Class<?> panelCol, Field displayValue, Field panelChannel,
        Class<?> rodCol, Field fuelSlot, Class<?> rodItem, Field meltingPoint,
        Method getCoreHeat, Method getHullHeat, Method getEnrichment, Method getPoisonLevel
    ) {}

    private static volatile ConsoleBinding consoleBinding;
    private static volatile boolean consoleAttempted;
    private static volatile ColumnBinding columnBinding;
    private static volatile boolean columnAttempted;

    private IcsHbmRbmkTelemetry() {}

    private static ConsoleBinding consoleBinding(ClassLoader loader) {
        if (consoleAttempted) return consoleBinding;
        synchronized (IcsHbmRbmkTelemetry.class) {
            if (!consoleAttempted) {
                try {
                    Class<?> console = Class.forName(CONSOLE_CLASS, false, loader);
                    Field columns = console.getField("columns");
                    Field reactorOrigin = console.getField("reactorOrigin");
                    Field fluxBuffer = console.getField("fluxBuffer");
                    Class<?> column = columns.getType().getComponentType();
                    Field data = column.getField("data");
                    if (columns.getType().isArray()
                            && data.getType().equals(CompoundTag.class)
                            && fluxBuffer.getType().equals(int[].class)
                            && reactorOrigin.getType().equals(BlockPos.class)) {
                        consoleBinding = new ConsoleBinding(console, columns, reactorOrigin, fluxBuffer, data);
                    }
                } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {}
                consoleAttempted = true;
            }
        }
        return consoleBinding;
    }

    private static Class<?> tryClass(String name, ClassLoader loader) {
        try { return Class.forName(name, false, loader); }
        catch (ReflectiveOperationException | LinkageError ignored) { return null; }
    }

    private static Field tryField(Class<?> cls, String name) {
        if (cls == null) return null;
        try { return cls.getField(name); }
        catch (ReflectiveOperationException | LinkageError ignored) { return null; }
    }

    private static Method tryMethod(Class<?> cls, String name, Class<?>... params) {
        if (cls == null) return null;
        try { return cls.getMethod(name, params); }
        catch (ReflectiveOperationException | LinkageError ignored) { return null; }
    }

    private static ColumnBinding columnBinding(ClassLoader loader) {
        if (columnAttempted) return columnBinding;
        synchronized (IcsHbmRbmkTelemetry.class) {
            if (!columnAttempted) {
                Class<?> baseCol = tryClass(RBMK_PKG + "RBMKColumnBlockEntity", loader);
                if (baseCol != null) {
                    Class<?> controlCol = tryClass(RBMK_PKG + "RBMKControlBlockEntity", loader);
                    Class<?> boilerCol = tryClass(RBMK_PKG + "RBMKBoilerBlockEntity", loader);
                    Class<?> coolerCol = tryClass(RBMK_PKG + "RBMKCoolerBlockEntity", loader);
                    Class<?> outgasserCol = tryClass(RBMK_PKG + "RBMKOutgasserBlockEntity", loader);
                    Class<?> autoloaderCol = tryClass(RBMK_PKG + "RBMKAutoloaderBlockEntity", loader);
                    Class<?> craneCol = tryClass(RBMK_PKG + "RBMKCraneConsoleBlockEntity", loader);
                    Class<?> panelCol = tryClass(RBMK_PKG + "RBMKPanelBlockEntity", loader);
                    Class<?> rodCol = tryClass(RBMK_PKG + "RBMKRodBlockEntity", loader);
                    Class<?> rodItem = tryClass("com.hbm_m.item.rbmk.RBMKRodItem", loader);
                    Class<?> itemStack = net.minecraft.world.item.ItemStack.class;

                    columnBinding = new ColumnBinding(
                        baseCol, tryField(baseCol, "heat"), tryField(baseCol, "reasimWater"), tryField(baseCol, "reasimSteam"),
                        tryMethod(baseCol, "maxHeat"), tryMethod(baseCol, "hasLid"),
                        controlCol, tryField(controlCol, "targetLevel"), tryField(controlCol, "power"), tryField(controlCol, "hasPower"),
                        boilerCol, tryField(boilerCol, "lastOutput"), tryMethod(boilerCol, "getSteamGrade"),
                        coolerCol, tryField(coolerCol, "lastCooled"),
                        outgasserCol, tryField(outgasserCol, "progress"), tryField(outgasserCol, "duration"), tryField(outgasserCol, "lastUsedFlux"),
                        autoloaderCol, tryField(autoloaderCol, "cycle"), tryMethod(autoloaderCol, "hasFuel"), tryMethod(autoloaderCol, "hasSpace"),
                        craneCol, tryField(craneCol, "setUpCrane"), tryField(craneCol, "progress"), tryField(craneCol, "loadedHeat"),
                        tryField(craneCol, "loadedEnrichment"), tryMethod(craneCol, "hasItemLoaded"),
                        panelCol, tryField(panelCol, "displayValue"), tryField(panelCol, "channel"),
                        rodCol, tryField(rodCol, "fuelSlot"), rodItem, tryField(rodItem, "meltingPoint"),
                        tryMethod(rodItem, "getCoreHeat", itemStack), tryMethod(rodItem, "getHullHeat", itemStack),
                        tryMethod(rodItem, "getEnrichment", itemStack), tryMethod(rodItem, "getPoisonLevel", itemStack)
                    );
                }
                columnAttempted = true;
            }
        }
        return columnBinding;
    }

    public static int observe(ServerLevel level, BlockPos pos) {
        if (!level.getServer().isSameThread() || !ModList.get().isLoaded("hbm_m")) {
            return 0;
        }
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return 0;
        BlockEntity entity = chunk.getBlockEntity(pos);
        if (entity == null || entity.isRemoved()) return 0;

        ClassLoader loader = entity.getClass().getClassLoader();
        ConsoleBinding consoleApi = consoleBinding(loader);
        if (consoleApi != null && consoleApi.console().isInstance(entity)) {
            return observeConsole(level, pos, entity, consoleApi);
        }

        ColumnBinding colApi = columnBinding(loader);
        if (colApi != null && (colApi.baseCol().isInstance(entity)
                || (colApi.autoloaderCol() != null && colApi.autoloaderCol().isInstance(entity))
                || (colApi.craneCol() != null && colApi.craneCol().isInstance(entity))
                || (colApi.panelCol() != null && colApi.panelCol().isInstance(entity)))) {
            return observeColumn(level, pos, entity, colApi);
        }
        return 0;
    }

    /** Reads the 15x15 (225-cell) thermal percentage grid from an RBMK Console. -1 = empty, 0..120 = % of maxHeat. */
    public static byte[] readThermalGrid(ServerLevel level, BlockPos pos) {
        return readThermalGrid(level, pos, 0, 0);
    }

    /**
     * Reads a 15x15 (225-cell) RBMK Console matrix for the given mode:
     * mode 0 = HEAT (% of maxHeat), 1 = FLUX (scaled by maxScale or auto-max), 2 = XENON (%), 3 = RODS (%).
     */
    public static byte[] readThermalGrid(ServerLevel level, BlockPos pos, int mode, int maxScale) {
        if (level == null || pos == null || !level.getServer().isSameThread() || !ModList.get().isLoaded("hbm_m")) {
            return null;
        }
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return null;
        BlockEntity entity = chunk.getBlockEntity(pos);
        if (entity == null || entity.isRemoved()) return null;

        ConsoleBinding api = consoleBinding(entity.getClass().getClassLoader());
        if (api == null || !api.console().isInstance(entity)) return null;
        try {
            if (!(api.reactorOrigin().get(entity) instanceof BlockPos origin)) return null;
            Object raw = api.columns().get(entity);
            if (!(raw instanceof Object[] columns)) return null;
            byte[] grid = new byte[225];
            java.util.Arrays.fill(grid, (byte) -1);

            if (mode == 0) {
                for (int i = 0; i < Math.min(columns.length, 225); i++) {
                    Object column = columns[i];
                    if (column == null) continue;
                    Object payload = api.data().get(column);
                    if (payload instanceof CompoundTag data && data.contains("heat", 99)) {
                        double heat = data.getDouble("heat");
                        double maxHeat = data.contains("maxHeat", 99) ? data.getDouble("maxHeat") : 1500.0;
                        if (!Double.isFinite(maxHeat) || maxHeat <= 0) maxHeat = 1500.0;
                        if (!Double.isFinite(heat) || heat < 0) heat = 0.0;
                        int pct = (int) Math.round(Math.max(0.0, Math.min(120.0, (heat / maxHeat) * 100.0)));
                        grid[i] = (byte) pct;
                    } else {
                        grid[i] = 0;
                    }
                }
                return grid;
            }

            double[] rawVals = new double[225];
            java.util.Arrays.fill(rawVals, Double.NaN);
            double observedMax = 0.0;
            for (int i = 0; i < Math.min(columns.length, 225); i++) {
                Object column = columns[i];
                if (column == null) continue;
                Object payload = api.data().get(column);
                CompoundTag data = payload instanceof CompoundTag tag ? tag : null;
                double v = 0.0;
                if (mode == 1) {
                    v = readColumnFlux(level, origin, i, data);
                } else if (mode == 2) {
                    v = readColumnXenon(level, origin, i, data);
                } else if (mode == 3) {
                    v = (data != null && data.contains("level", 99)) ? data.getDouble("level") * 100.0 : 0.0;
                }
                if (!Double.isFinite(v) || v < 0.0) v = 0.0;
                rawVals[i] = v;
                if (v > observedMax) observedMax = v;
            }
            double denom = mode == 1 ? (maxScale > 0 ? maxScale : Math.max(10.0, observedMax)) : 100.0;
            for (int i = 0; i < 225; i++) {
                if (Double.isNaN(rawVals[i])) continue;
                int pct = (int) Math.round(Math.max(0.0, Math.min(100.0, (rawVals[i] / denom) * 100.0)));
                grid[i] = (byte) pct;
            }
            return grid;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
            return null;
        }
    }

    private static double readColumnFlux(ServerLevel level, BlockPos origin, int index, CompoundTag data) {
        if (data != null) {
            if (data.contains("flux", 99)) return data.getDouble("flux");
            if (data.contains("fluxFast", 99) || data.contains("fluxSlow", 99)) {
                return data.getDouble("fluxFast") + data.getDouble("fluxSlow");
            }
            if (data.contains("fastflux", 99) || data.contains("slowflux", 99)) {
                return data.getDouble("fastflux") + data.getDouble("slowflux");
            }
        }
        BlockPos colPos = origin.offset((index % 15) - 7, 0, (index / 15) - 7);
        IcsHbmRorTelemetry.observe(level, colPos);
        var bus = IcsServerTelemetry.bus(level);
        long now = level.getGameTime();
        var n = bus.current(IcsServerTelemetry.key(level, colPos, "hbm_flux"), now);
        if (n.quality() == IcsSignalBus.Quality.GOOD && n.value().isPresent()) return n.value().getAsDouble();
        var fast = bus.current(IcsServerTelemetry.key(level, colPos, "hbm_fastflux"), now);
        var slow = bus.current(IcsServerTelemetry.key(level, colPos, "hbm_slowflux"), now);
        boolean hasFast = fast.quality() == IcsSignalBus.Quality.GOOD && fast.value().isPresent();
        boolean hasSlow = slow.quality() == IcsSignalBus.Quality.GOOD && slow.value().isPresent();
        if (hasFast || hasSlow) {
            return (hasFast ? fast.value().getAsDouble() : 0.0) + (hasSlow ? slow.value().getAsDouble() : 0.0);
        }
        return 0.0;
    }

    private static double readColumnXenon(ServerLevel level, BlockPos origin, int index, CompoundTag data) {
        if (data != null && data.contains("xenon", 99)) {
            return data.getDouble("xenon");
        }
        BlockPos colPos = origin.offset((index % 15) - 7, 0, (index / 15) - 7);
        IcsHbmRorTelemetry.observe(level, colPos);
        var n = IcsServerTelemetry.bus(level).current(IcsServerTelemetry.key(level, colPos, "hbm_xenon"), level.getGameTime());
        return (n.quality() == IcsSignalBus.Quality.GOOD && n.value().isPresent()) ? n.value().getAsDouble() : 0.0;
    }

    private static int observeConsole(ServerLevel level, BlockPos pos, BlockEntity entity, ConsoleBinding api) {
        try {
            if (!(api.reactorOrigin().get(entity) instanceof BlockPos origin)) return 0;
            Object raw = api.columns().get(entity);
            if (!(raw instanceof Object[] columns)) return 0;
            ColumnBinding colApi = columnBinding(entity.getClass().getClassLoader());
            double maximum = Double.NEGATIVE_INFINITY, mean = 0, maxFuelPct = Double.NEGATIVE_INFINITY;
            int scanned = 0, heatCount = 0, rods = 0, overheat = 0;
            for (int i = 0; i < Math.min(columns.length, 225); i++) {
                Object column = columns[i];
                if (column == null) continue;
                scanned++;
                Object payload = api.data().get(column);
                if (payload instanceof CompoundTag data) {
                    if (data.contains("heat", 99)) {
                        double value = data.getDouble("heat");
                        if (Double.isFinite(value)) {
                            maximum = Math.max(maximum, value);
                            mean += value;
                            heatCount++;
                            if (data.contains("maxHeat", 99)) {
                                double maxH = data.getDouble("maxHeat");
                                if (Double.isFinite(maxH) && maxH > 0 && value >= 0.8 * maxH) overheat++;
                            }
                        }
                    }
                    if (data.contains("level", 99)) rods++;
                }
                if (colApi != null && colApi.rodCol() != null && colApi.fuelSlot() != null
                        && colApi.rodItem() != null && colApi.meltingPoint() != null && colApi.getHullHeat() != null) {
                    BlockPos colPos = origin.offset((i % 15) - 7, 0, (i / 15) - 7);
                    var chunk = level.getChunkSource().getChunkNow(colPos.getX() >> 4, colPos.getZ() >> 4);
                    if (chunk != null) {
                        BlockEntity colBe = chunk.getBlockEntity(colPos);
                        if (colBe != null && colApi.rodCol().isInstance(colBe)) {
                            Object rawStack = colApi.fuelSlot().get(colBe);
                            if (rawStack instanceof net.minecraft.world.item.ItemStack fuel && !fuel.isEmpty() && colApi.rodItem().isInstance(fuel.getItem())) {
                                double hull = ((Number) colApi.getHullHeat().invoke(null, fuel)).doubleValue();
                                double melt = colApi.meltingPoint().getDouble(fuel.getItem());
                                if (Double.isFinite(hull) && Double.isFinite(melt) && melt > 0) {
                                    maxFuelPct = Math.max(maxFuelPct, (hull / melt) * 100.0);
                                }
                            }
                        }
                    }
                }
            }
            IcsSignalBus bus = IcsServerTelemetry.bus(level);
            long tick = level.getGameTime();
            int written = 0;
            if (publish(bus, level, pos, tick, "hbm_console_columns", scanned, "")) written++;
            if (publish(bus, level, pos, tick, "hbm_console_control_rods", rods, "")) written++;
            if (publish(bus, level, pos, tick, "hbm_console_overheat", overheat, "")) written++;
            if (heatCount > 0) {
                if (publish(bus, level, pos, tick, "hbm_console_max_heat", maximum, "C")) written++;
                if (publish(bus, level, pos, tick, "hbm_console_mean_heat", mean / heatCount, "C")) written++;
            }
            if (Double.isFinite(maxFuelPct)) {
                if (publish(bus, level, pos, tick, "hbm_console_max_fuel_pct", maxFuelPct, "%")) written++;
            }
            if (api.fluxBuffer().get(entity) instanceof int[] flux && flux.length > 0) {
                if (publish(bus, level, pos, tick, "hbm_console_flux", flux[flux.length - 1], "")) written++;
            }
            return written;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
            return 0;
        }
    }

    private static int observeColumn(ServerLevel level, BlockPos pos, BlockEntity entity, ColumnBinding api) {
        IcsSignalBus bus = IcsServerTelemetry.bus(level);
        long tick = level.getGameTime();
        int written = 0;
        try {
            if (api.baseCol().isInstance(entity)) {
                double heat = api.heat() != null ? api.heat().getDouble(entity) : Double.NaN;
                if (publish(bus, level, pos, tick, "rbmk_heat", heat, "C")) written++;

                double maxH = api.maxHeat() != null ? ((Number) api.maxHeat().invoke(entity)).doubleValue() : Double.NaN;
                if (Double.isFinite(maxH) && maxH > 0) {
                    if (publish(bus, level, pos, tick, "rbmk_max_heat", maxH, "C")) written++;
                    if (Double.isFinite(heat)) {
                        if (publish(bus, level, pos, tick, "rbmk_heat_pct", (heat / maxH) * 100.0, "%")) written++;
                    }
                }
                if (api.hasLid() != null) {
                    boolean lid = Boolean.TRUE.equals(api.hasLid().invoke(entity));
                    if (publish(bus, level, pos, tick, "rbmk_lid", lid ? 1.0 : 0.0, "bool")) written++;
                }
                if (api.reasimWater() != null) {
                    if (publish(bus, level, pos, tick, "rbmk_reasim_water", api.reasimWater().getInt(entity), "mB")) written++;
                }
                if (api.reasimSteam() != null) {
                    if (publish(bus, level, pos, tick, "rbmk_reasim_steam", api.reasimSteam().getInt(entity), "mB")) written++;
                }
            }

            if (api.controlCol() != null && api.controlCol().isInstance(entity)) {
                if (api.targetLevel() != null) {
                    if (publish(bus, level, pos, tick, "rbmk_target_level", api.targetLevel().getDouble(entity) * 100.0, "%")) written++;
                }
                if (api.power() != null) {
                    if (publish(bus, level, pos, tick, "rbmk_power", api.power().getLong(entity), "HE")) written++;
                }
                if (api.hasPower() != null) {
                    if (publish(bus, level, pos, tick, "rbmk_has_power", api.hasPower().getBoolean(entity) ? 1.0 : 0.0, "bool")) written++;
                }
            }

            if (api.boilerCol() != null && api.boilerCol().isInstance(entity)) {
                if (api.getSteamGrade() != null) {
                    int grade = ((Number) api.getSteamGrade().invoke(entity)).intValue();
                    if (publish(bus, level, pos, tick, "rbmk_steam_grade", grade, "")) written++;
                }
                if (api.lastOutput() != null) {
                    if (publish(bus, level, pos, tick, "rbmk_steam_output", api.lastOutput().getInt(entity), "mB/t")) written++;
                }
            }

            if (api.coolerCol() != null && api.coolerCol().isInstance(entity) && api.lastCooled() != null) {
                if (publish(bus, level, pos, tick, "rbmk_cooled", api.lastCooled().getInt(entity), "HU")) written++;
            }

            if (api.outgasserCol() != null && api.outgasserCol().isInstance(entity)) {
                if (api.progress() != null && api.duration() != null) {
                    double prog = api.progress().getDouble(entity);
                    int dur = api.duration().getInt(entity);
                    double pct = dur > 0 ? Math.max(0.0, Math.min(100.0, (prog / dur) * 100.0)) : 0.0;
                    if (publish(bus, level, pos, tick, "rbmk_progress", pct, "%")) written++;
                }
                if (api.lastUsedFlux() != null) {
                    if (publish(bus, level, pos, tick, "rbmk_used_flux", api.lastUsedFlux().getDouble(entity), "")) written++;
                }
            }

            if (api.autoloaderCol() != null && api.autoloaderCol().isInstance(entity)) {
                if (api.hasFuel() != null && publish(bus, level, pos, tick, "rbmk_has_fuel", Boolean.TRUE.equals(api.hasFuel().invoke(entity)) ? 1.0 : 0.0, "bool")) written++;
                if (api.hasSpace() != null && publish(bus, level, pos, tick, "rbmk_has_space", Boolean.TRUE.equals(api.hasSpace().invoke(entity)) ? 1.0 : 0.0, "bool")) written++;
                if (api.cycle() != null && publish(bus, level, pos, tick, "rbmk_cycle", api.cycle().getInt(entity), "")) written++;
            }

            if (api.craneCol() != null && api.craneCol().isInstance(entity)) {
                if (api.setUpCrane() != null && publish(bus, level, pos, tick, "rbmk_crane_ready", api.setUpCrane().getBoolean(entity) ? 1.0 : 0.0, "bool")) written++;
                if (api.hasItemLoaded() != null && publish(bus, level, pos, tick, "rbmk_crane_loaded", Boolean.TRUE.equals(api.hasItemLoaded().invoke(entity)) ? 1.0 : 0.0, "bool")) written++;
                if (api.craneProgress() != null && publish(bus, level, pos, tick, "rbmk_crane_progress", api.craneProgress().getDouble(entity), "")) written++;
                if (api.loadedHeat() != null && publish(bus, level, pos, tick, "rbmk_loaded_heat", api.loadedHeat().getDouble(entity), "C")) written++;
                if (api.loadedEnrichment() != null && publish(bus, level, pos, tick, "rbmk_loaded_enrichment", api.loadedEnrichment().getDouble(entity) * 100.0, "%")) written++;
            }

            if (api.panelCol() != null && api.panelCol().isInstance(entity)) {
                if (api.displayValue() != null && publish(bus, level, pos, tick, "rbmk_display_value", api.displayValue().getDouble(entity), "")) written++;
                if (api.panelChannel() != null && publish(bus, level, pos, tick, "rbmk_channel", api.panelChannel().getInt(entity), "")) written++;
            }

            if (api.rodCol() != null && api.rodCol().isInstance(entity) && api.fuelSlot() != null && api.rodItem() != null) {
                Object rawStack = api.fuelSlot().get(entity);
                if (rawStack instanceof net.minecraft.world.item.ItemStack fuel && !fuel.isEmpty() && api.rodItem().isInstance(fuel.getItem())) {
                    double core = api.getCoreHeat() != null ? ((Number) api.getCoreHeat().invoke(null, fuel)).doubleValue() : Double.NaN;
                    double hull = api.getHullHeat() != null ? ((Number) api.getHullHeat().invoke(null, fuel)).doubleValue() : Double.NaN;
                    double melt = api.meltingPoint() != null ? api.meltingPoint().getDouble(fuel.getItem()) : Double.NaN;
                    if (publish(bus, level, pos, tick, "rbmk_fuel_core_heat", core, "C")) written++;
                    if (publish(bus, level, pos, tick, "rbmk_fuel_hull_heat", hull, "C")) written++;
                    if (Double.isFinite(melt) && melt > 0) {
                        if (publish(bus, level, pos, tick, "rbmk_fuel_melting_point", melt, "C")) written++;
                        if (Double.isFinite(hull) && publish(bus, level, pos, tick, "rbmk_fuel_meltdown_pct", (hull / melt) * 100.0, "%")) written++;
                    }
                    if (api.getEnrichment() != null) {
                        double enrich = ((Number) api.getEnrichment().invoke(null, fuel)).doubleValue() * 100.0;
                        if (publish(bus, level, pos, tick, "rbmk_fuel_enrichment", enrich, "%")) written++;
                    }
                    if (api.getPoisonLevel() != null) {
                        double poison = ((Number) api.getPoisonLevel().invoke(null, fuel)).doubleValue() * 100.0;
                        if (publish(bus, level, pos, tick, "rbmk_fuel_xenon_pct", poison, "%")) written++;
                    }
                }
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {}
        return written;
    }

    private static boolean publish(IcsSignalBus bus, ServerLevel level, BlockPos position,
                                   long tick, String metric, double value, String unit) {
        return Double.isFinite(value) && bus.publish(
                IcsServerTelemetry.key(level, position, metric), tick, value, unit);
    }
}
