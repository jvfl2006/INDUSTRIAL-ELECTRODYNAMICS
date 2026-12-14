package io.github.jvfl2006.industrialelectrodynamics.ics;

import io.github.jvfl2006.industrialelectrodynamics.LabRegistry;
import io.github.jvfl2006.industrialelectrodynamics.base.IedBaseBlockEntity;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A real persistent physical instrument. Link metadata is owned by the server;
 * the data bus is transient and read-only. Merely looking at a monitor never
 * causes chunks or foreign machines to be loaded.
 */
public final class IcsPanelEntity extends IedBaseBlockEntity {
    private UUID identity = UUID.randomUUID();
    private BlockPos target;
    private String metric = "rpm";

    public IcsPanelEntity(BlockPos position, BlockState state) {
        super(LabRegistry.ICS_PANEL_ENTITY.get(), position, state);
    }

    @Override public void tick() {
        super.tick();
        if (target != null && level instanceof ServerLevel server
                && server.getGameTime()%10 == Math.floorMod(worldPosition.asLong(),10))
            io.github.jvfl2006.industrialelectrodynamics.IcsNativeReadAdapter.observe(server,target);
    }

    public CompoundTag panel() {
        CompoundTag out = new CompoundTag();
        out.putString("kind", "ics_panel");
        out.putUUID("token", identity);
        out.putString("device", getBlockState().getBlock() instanceof IcsPanelBlock b
                ? b.form().name().toLowerCase(java.util.Locale.ROOT) : "monitor");
        out.putBoolean("linked", target != null);
        out.putString("metric", metric);
        if (target != null) {
            out.putInt("x", target.getX());
            out.putInt("y", target.getY());
            out.putInt("z", target.getZ());
        }
        if (!(level instanceof ServerLevel server) || target == null) {
            out.putString("quality", IcsSignalBus.Quality.OFFLINE.name());
            return out;
        }
        var bus = IcsServerTelemetry.bus(server);
        var key = IcsServerTelemetry.key(server, target, metric);
        var sample = bus.current(key, server.getGameTime());
        out.putString("quality", sample.quality().name());
        out.putLong("sampleTick", sample.tick());
        out.putString("unit", sample.unit());
        out.putBoolean("hasValue", sample.value().isPresent());
        if (sample.value().isPresent()) out.putDouble("value", sample.value().getAsDouble());
        var history = new ListTag();
        for (var entry : bus.history(key, 56)) {
            var item = new CompoundTag();
            item.putLong("tick", entry.tick());
            item.putBoolean("valid", entry.quality() == IcsSignalBus.Quality.GOOD && entry.value().isPresent());
            if (entry.value().isPresent()) item.putDouble("value", entry.value().getAsDouble());
            history.add(item);
        }
        out.put("history", history);
        out.putBoolean("highAlarm", bus.alarm(key, IcsSignalBus.Direction.HIGH)
                .map(IcsSignalBus.AlarmState::active).orElse(false));
        out.putBoolean("lowAlarm", bus.alarm(key, IcsSignalBus.Direction.LOW)
                .map(IcsSignalBus.AlarmState::active).orElse(false));
        return out;
    }

    /** Only link configuration is accepted, never arbitrary machine commands. */
    public void configure(ServerPlayer player, CompoundTag request) {
        if (!(level instanceof ServerLevel server) || request == null
                || !request.hasUUID("token") || !identity.equals(request.getUUID("token"))
                || player.isSpectator() || !player.getAbilities().mayBuild
                || !level.mayInteract(player, worldPosition))
            throw new IllegalArgumentException("ICS access denied or stale instrument identity");
        String action = request.getString("action");
        if ("trip".equals(action)) {
            // The only remote actuator in this experimental revision is an
            // administrator-confirmed emergency stop. Delegate to the turbine's
            // *existing* server-side authorization and trip routine.
            if (!player.hasPermissions(2) || !request.getBoolean("confirmed")
                    || !(getBlockState().getBlock() instanceof IcsPanelBlock panel)
                    || panel.form() != IcsPanelBlock.Form.MONITOR || target == null
                    || !server.hasChunkAt(target) || !server.getWorldBorder().isWithinBounds(target))
                throw new IllegalArgumentException("ICS remote emergency stop not authorized");
            if (!(server.getBlockEntity(target) instanceof
                    io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.LeviathanPartEntity machine)
                    || !machine.hasPanel())
                throw new IllegalArgumentException("ICS remote target is not a loaded Leviathan");
            CompoundTag remote = machine.panel();
            if (!remote.hasUUID("token")) throw new IllegalStateException("Leviathan identity unavailable");
            CompoundTag safeStop = new CompoundTag();
            safeStop.putUUID("token", remote.getUUID("token"));
            safeStop.putString("action", "trip");
            machine.configurePanel(player, safeStop);
            player.sendSystemMessage(net.minecraft.network.chat.Component.translatable("ied.ics.trip_success"));
            return;
        }
        if ("unlink".equals(action)) {
            target = null;
            metric = "rpm";
            notifyUpdate();
            return;
        }
        if (!"link".equals(action)) throw new IllegalArgumentException("ICS unsupported action");
        for (String coordinate : new String[]{"x", "y", "z"})
            if (!request.contains(coordinate, 3)) throw new IllegalArgumentException("ICS missing coordinate");
        String nextMetric = request.getString("metric");
        if (!nextMetric.matches("[a-z][a-z0-9_]{0,47}"))
            throw new IllegalArgumentException("ICS invalid signal");
        BlockPos next = new BlockPos(request.getInt("x"), request.getInt("y"), request.getInt("z"));
        if (next.getY() < level.getMinBuildHeight() || next.getY() >= level.getMaxBuildHeight()
                || !server.getWorldBorder().isWithinBounds(next))
            throw new IllegalArgumentException("ICS position outside world limits");
        // A remote machine may be unloaded. Do not force load it just to save a link.
        target = next;
        metric = nextMetric;
        notifyUpdate();
    }

    @Override protected void write(CompoundTag tag, boolean client) {
        super.write(tag, client);
        if (client) return;
        tag.putUUID("IcsIdentity", identity);
        if (target != null) tag.putLong("IcsTarget", target.asLong());
        tag.putString("IcsMetric", metric);
    }

    @Override protected void read(CompoundTag tag, boolean client) {
        super.read(tag, client);
        if (client) return;
        if (tag.hasUUID("IcsIdentity")) identity = tag.getUUID("IcsIdentity");
        target = tag.contains("IcsTarget", 4) ? BlockPos.of(tag.getLong("IcsTarget")) : null;
        String saved = tag.getString("IcsMetric");
        metric = saved.matches("[a-z][a-z0-9_]{0,47}") ? saved : "rpm";
    }
}
