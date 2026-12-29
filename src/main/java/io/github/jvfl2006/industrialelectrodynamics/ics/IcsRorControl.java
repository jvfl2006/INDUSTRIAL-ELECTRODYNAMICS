package io.github.jvfl2006.industrialelectrodynamics.ics;

import io.github.jvfl2006.industrialelectrodynamics.IedRorBridge;
import io.github.jvfl2006.industrialelectrodynamics.base.IedBaseBlockEntity;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.fml.ModList;

/**
 * Discovery and safe execution of Redstone-Over-Radio interactive functions
 * (IRORInteractive), plus IED native controls and RBMK Console controls.
 * Never fabricates commands and never executes unadvertised or destructive actions.
 */
public final class IcsRorControl {
    public static final int MAX_COMMANDS = 32;
    private static final String INTERACTIVE_CLASS = "com.hbm_m.api.redstoneoverradio.IRORInteractive";
    private static final String CONSOLE_CLASS = "com.hbm_m.blockentity.machines.MachineRbmkConsoleBlockEntity";
    private static final Set<String> BLOCKED_COMMANDS = Set.of("selfdestruct");

    public record CommandSpec(String name, String paramSpec, String raw) {
        public boolean requiresParam() {
            return paramSpec != null && !paramSpec.isEmpty();
        }
    }

    public record ExecutionResult(boolean ok, String message) {}

    private record ApiBinding(Class<?> interactiveType, Method getInfo, Method runFunc) {}
    private record ConsoleBinding(Class<?> consoleType, Field columns, Field columnType, Field reactorOrigin, Method handleControl) {}

    private static volatile ApiBinding apiBinding;
    private static volatile boolean apiAttempted;
    private static volatile ConsoleBinding consoleBinding;
    private static volatile boolean consoleAttempted;

    private IcsRorControl() {}

    private static ApiBinding api(ClassLoader loader) {
        if (apiAttempted) return apiBinding;
        synchronized (IcsRorControl.class) {
            if (!apiAttempted) {
                try {
                    Class<?> type = Class.forName(INTERACTIVE_CLASS, false, loader);
                    Method info = type.getMethod("getFunctionInfo");
                    Method run = type.getMethod("runRORFunction", String.class, String[].class);
                    apiBinding = new ApiBinding(type, info, run);
                } catch (ReflectiveOperationException | LinkageError | SecurityException ignored) {}
                apiAttempted = true;
            }
        }
        return apiBinding;
    }

    private static ConsoleBinding consoleApi(ClassLoader loader) {
        if (consoleAttempted) return consoleBinding;
        synchronized (IcsRorControl.class) {
            if (!consoleAttempted) {
                try {
                    Class<?> type = Class.forName(CONSOLE_CLASS, false, loader);
                    Field columns = type.getField("columns");
                    Class<?> colClass = columns.getType().getComponentType();
                    Field colType = colClass.getField("type");
                    Field origin = type.getField("reactorOrigin");
                    Method handle = type.getMethod("handleControl", ServerLevel.class, int.class, double.class, int.class, int[].class);
                    consoleBinding = new ConsoleBinding(type, columns, colType, origin, handle);
                } catch (ReflectiveOperationException | LinkageError | SecurityException ignored) {}
                consoleAttempted = true;
            }
        }
        return consoleBinding;
    }

    /** Pure parser for advertised FUN: entries. Safe for unit testing without Minecraft. */
    public static List<CommandSpec> parseFunctionInfo(String[] advertised) {
        if (advertised == null || advertised.length == 0) return List.of();
        Map<String, CommandSpec> out = new LinkedHashMap<>();
        for (int i = 0; i < Math.min(128, advertised.length) && out.size() < MAX_COMMANDS; i++) {
            String entry = advertised[i];
            if (entry == null || entry.length() > 96) continue;
            if (!entry.regionMatches(true, 0, "FUN:", 0, 4)) continue;
            String body = entry.substring(4).trim();
            if (body.isEmpty()) continue;
            int bang = body.indexOf('!');
            String cmd = (bang >= 0 ? body.substring(0, bang) : body).trim().toLowerCase(Locale.ROOT);
            String paramSpec = bang >= 0 ? body.substring(bang + 1).trim() : "";
            if (!cmd.matches("[a-z][a-z0-9_<>#]{0,47}") || BLOCKED_COMMANDS.contains(cmd)) continue;
            out.putIfAbsent(cmd, new CommandSpec(cmd, paramSpec, entry));
        }
        return List.copyOf(out.values());
    }

    public static List<CommandSpec> discover(ServerLevel level, BlockPos pos) {
        if (level == null || pos == null || !level.getServer().isSameThread()) return List.of();
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return List.of();
        BlockEntity target = chunk.getBlockEntity(pos);
        if (target == null || target.isRemoved()) return List.of();

        if (ModList.get().isLoaded("hbm_m")) {
            ConsoleBinding cb = consoleApi(target.getClass().getClassLoader());
            if (cb != null && cb.consoleType().isInstance(target)) {
                try {
                    if (cb.reactorOrigin().get(target) instanceof BlockPos) {
                        return List.of(
                            new CommandSpec("rbmk_az5", "", "FUN:rbmk_az5"),
                            new CommandSpec("rbmk_rods_all", "percent (0-100)", "FUN:rbmk_rods_all!percent (0-100)")
                        );
                    }
                } catch (ReflectiveOperationException | RuntimeException ignored) {}
            }
            ApiBinding api = api(target.getClass().getClassLoader());
            if (api != null && api.interactiveType().isInstance(target)) {
                try {
                    Object raw = api.getInfo().invoke(target);
                    if (raw instanceof String[] info) {
                        return parseFunctionInfo(info);
                    }
                } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {}
            }
        }

        if (target instanceof io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.LeviathanPartEntity) {
            return List.of(
                new CommandSpec("trip", "", "FUN:trip"),
                new CommandSpec("stop", "", "FUN:stop"),
                new CommandSpec("reset_trip", "", "FUN:reset_trip"),
                new CommandSpec("governor_auto", "", "FUN:governor_auto"),
                new CommandSpec("brake_on", "", "FUN:brake_on"),
                new CommandSpec("brake_off", "", "FUN:brake_off"),
                new CommandSpec("shaft_brake", "1|0", "FUN:shaft_brake!1|0"),
                new CommandSpec("set_opening", "percent (0-100)", "FUN:set_opening!percent (0-100)"),
                new CommandSpec("set_target_rpm", "rpm", "FUN:set_target_rpm!rpm"),
                new CommandSpec("vent_inlet", "", "FUN:vent_inlet"),
                new CommandSpec("vent_exhaust", "", "FUN:vent_exhaust"),
                new CommandSpec("toggle_maintenance", "", "FUN:toggle_maintenance"),
                new CommandSpec("service", "", "FUN:service"),
                new CommandSpec("toggle_return_inlet", "", "FUN:toggle_return_inlet")
            );
        }
        if (target instanceof IedBaseBlockEntity ied) {
            return parseFunctionInfo(IedRorBridge.functions(ied));
        }
        var relayCmds = io.github.jvfl2006.industrialelectrodynamics.ProtectionRelay.commands(target);
        if (!relayCmds.isEmpty()) return relayCmds;
        var sirenCmds = io.github.jvfl2006.industrialelectrodynamics.IndustrialSiren.commands(target);
        if (!sirenCmds.isEmpty()) return sirenCmds;
        var seqCmds = io.github.jvfl2006.industrialelectrodynamics.StartupSequencer.commands(target);
        if (!seqCmds.isEmpty()) return seqCmds;
        return List.of();
    }

    public static ExecutionResult execute(ServerLevel level, BlockPos pos, String command, String paramsText) {
        if (level == null || pos == null || command == null || !level.getServer().isSameThread()) {
            return new ExecutionResult(false, "Invalid execution context");
        }
        String normalizedCmd = command.trim().toLowerCase(Locale.ROOT);
        if (BLOCKED_COMMANDS.contains(normalizedCmd) || !normalizedCmd.matches("[a-z][a-z0-9_<>#]{0,47}")) {
            return new ExecutionResult(false, "Command rejected");
        }
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return new ExecutionResult(false, "Target chunk is not loaded");
        BlockEntity target = chunk.getBlockEntity(pos);
        if (target == null || target.isRemoved()) return new ExecutionResult(false, "Target block entity missing");

        List<CommandSpec> advertised = discover(level, pos);
        CommandSpec spec = advertised.stream().filter(s -> s.name().equals(normalizedCmd)).findFirst().orElse(null);
        if (spec == null) {
            return new ExecutionResult(false, "Command not supported by target: " + normalizedCmd);
        }

        String[] params = splitParams(paramsText);

        if (ModList.get().isLoaded("hbm_m")) {
            ConsoleBinding cb = consoleApi(target.getClass().getClassLoader());
            if (cb != null && cb.consoleType().isInstance(target)) {
                return executeConsole(level, target, cb, normalizedCmd, params);
            }
            ApiBinding api = api(target.getClass().getClassLoader());
            if (api != null && api.interactiveType().isInstance(target)) {
                try {
                    Object res = api.runFunc().invoke(target, "FUN:" + normalizedCmd, params);
                    target.setChanged();
                    String msg = res == null ? "OK" : String.valueOf(res);
                    return new ExecutionResult(!msg.startsWith("Exception:"), msg);
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    return new ExecutionResult(false, cause.getMessage() != null ? cause.getMessage() : "Execution failed");
                }
            }
        }

        if (target instanceof io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.LeviathanPartEntity lp) {
            try {
                boolean ok = lp.rorCommand(normalizedCmd, params);
                return new ExecutionResult(ok, ok
                    ? "Leviathan: " + normalizedCmd + " OK"
                    : "Leviathan rejected command (check turbine formed/state)");
            } catch (RuntimeException ex) {
                return new ExecutionResult(false, "Leviathan error: " + ex.getMessage());
            }
        }
        if (target instanceof IedBaseBlockEntity ied) {
            String res = IedRorBridge.command(ied, "FUN:" + normalizedCmd, params);
            boolean ok = res != null && !res.startsWith("Exception:");
            return new ExecutionResult(ok, res != null ? res : "OK");
        }
        if (!io.github.jvfl2006.industrialelectrodynamics.ProtectionRelay.commands(target).isEmpty()) {
            return io.github.jvfl2006.industrialelectrodynamics.ProtectionRelay.execute(level, target, normalizedCmd, params);
        }
        if (!io.github.jvfl2006.industrialelectrodynamics.IndustrialSiren.commands(target).isEmpty()) {
            return io.github.jvfl2006.industrialelectrodynamics.IndustrialSiren.execute(level, target, normalizedCmd);
        }
        if (!io.github.jvfl2006.industrialelectrodynamics.StartupSequencer.commands(target).isEmpty()) {
            return io.github.jvfl2006.industrialelectrodynamics.StartupSequencer.execute(level, target, normalizedCmd);
        }
        return new ExecutionResult(false, "Target does not support remote control");
    }

    private static ExecutionResult executeConsole(ServerLevel level, BlockEntity console, ConsoleBinding cb, String cmd, String[] params) {
        try {
            if (!(cb.reactorOrigin().get(console) instanceof BlockPos)) {
                return new ExecutionResult(false, "RBMK console not linked to reactor");
            }
            if ("rbmk_az5".equals(cmd)) {
                cb.handleControl().invoke(console, level, 1, 0.0, 0, new int[0]);
                return new ExecutionResult(true, "AZ-5 triggered");
            }
            if ("rbmk_rods_all".equals(cmd)) {
                if (params.length == 0) return new ExecutionResult(false, "Missing percent parameter (0-100)");
                double pct = Double.parseDouble(params[0].trim());
                if (!Double.isFinite(pct) || pct < 0 || pct > 100) {
                    return new ExecutionResult(false, "Percent must be 0..100");
                }
                Object rawCols = cb.columns().get(console);
                if (!(rawCols instanceof Object[] cols) || cols.length != 225) {
                    return new ExecutionResult(false, "Console columns unavailable");
                }
                List<Integer> indices = new ArrayList<>();
                for (int i = 0; i < 225; i++) {
                    if (cols[i] != null && "CONTROL".equals(String.valueOf(cb.columnType().get(cols[i])))) {
                        indices.add(i);
                    }
                }
                if (indices.isEmpty()) return new ExecutionResult(false, "No control rods found on console");
                int[] arr = indices.stream().mapToInt(Integer::intValue).toArray();
                cb.handleControl().invoke(console, level, 0, pct / 100.0, 0, arr);
                return new ExecutionResult(true, "Set " + arr.length + " rods to " + pct + "%");
            }
            return new ExecutionResult(false, "Unknown console command");
        } catch (NumberFormatException nfe) {
            return new ExecutionResult(false, "Invalid numeric parameter");
        } catch (Exception ex) {
            return new ExecutionResult(false, "Console command failed");
        }
    }

    public static String[] splitParams(String paramsText) {
        if (paramsText == null) return new String[0];
        String trimmed = paramsText.trim();
        if (trimmed.isEmpty()) return new String[0];
        return trimmed.split(":", -1);
    }

    /** Generates ready-to-use button/lever action strings ("cmd" or "cmd!params") from advertised specs. */
    public static List<String> presetActions(List<CommandSpec> specs) {
        if (specs == null || specs.isEmpty()) return List.of();
        List<String> out = new ArrayList<>();
        for (CommandSpec spec : specs) {
            if (spec == null || spec.name() == null || spec.name().isEmpty()) continue;
            if (!spec.requiresParam()) {
                out.add(spec.name());
                continue;
            }
            String p = spec.paramSpec().toLowerCase(Locale.ROOT);
            String n = spec.name().toLowerCase(Locale.ROOT);
            if (n.contains("rpm") || p.contains("rpm") || p.contains("1600")) {
                out.add(spec.name() + "!1500");
                out.add(spec.name() + "!1200");
                out.add(spec.name() + "!600");
                out.add(spec.name() + "!0");
            } else if (p.contains("percent") || p.contains("0-100") || p.contains("level")
                    || n.contains("rod") || n.contains("level") || n.contains("opening")) {
                out.add(spec.name() + "!100|0");
                out.add(spec.name() + "!0");
                out.add(spec.name() + "!50");
                out.add(spec.name() + "!100");
            } else {
                out.add(spec.name() + "!1|0");
                out.add(spec.name() + "!1");
                out.add(spec.name() + "!0");
            }
        }
        return List.copyOf(out);
    }
}
