package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Current-backend adapter. No calls that create networks, terminals or chunk tickets. */
final class PowerGridReadAccess implements ElectricalReadAccess {
    private final ServerLevel level;
    PowerGridReadAccess(ServerLevel level) { this.level = Objects.requireNonNull(level); }

    @Override public SourceObservation source(Location location) {
        Objects.requireNonNull(location);
        if (!level.getServer().isSameThread()) throw new IllegalStateException("IED reads require server thread");
        if (!level.dimension().location().toString().equals(location.dimension())) return SourceObservation.unavailable();
        var pos = new BlockPos(location.x(), location.y(), location.z());
        // Detached owner has priority until normal lifecycle transfers its lease.
        var detached = PersistentGridRuntime.readDetachedSource(level, pos);
        if (detached.isPresent()) return detached.get();
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk != null && chunk.getBlockEntities().get(pos) instanceof ProgrammableSourceEntity source
                && !source.isRemoved()) {
            var model = source.sourceModelIfPresent();
            if (model != null) return SourceObservationMapper.observe(model, Residency.LOADED);
        }
        return SourceObservation.unavailable();
    }
}
