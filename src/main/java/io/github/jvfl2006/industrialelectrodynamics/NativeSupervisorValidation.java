package io.github.jvfl2006.industrialelectrodynamics;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;

/** The server thread validates dirty/resident portions before solving.
 * A periodic audit also covers changes made outside normal block callbacks. */
final class NativeSupervisorValidation {
    private static final int AUDIT_INTERVAL = 20;
    private final Map<UUID, Assembly> assemblies = new HashMap<>();
    private final Map<Long, Set<Assembly>> observers = new HashMap<>();

    record Observation(PersistentGridFootprint footprint, PersistentGridFootprint.Status status, CompoundTag structure) {}

    private static final class ChunkCheck {
        final List<PersistentGridFootprint.Cell> cells = new ArrayList<>();
        WeakReference<LevelChunk> previous = new WeakReference<>(null);
        boolean matches;
        boolean dirty = true;

        PersistentGridFootprint.Status verify(ServerLevel level, boolean audit) {
            var current = NativeLoadedWorld.chunk(level, BlockPos.of(cells.get(0).pos()));
            if (current == null) {
                previous.clear();
                return PersistentGridFootprint.Status.UNLOADED;
            }
            if (dirty || audit || previous.get() != current) {
                matches = cells.stream().allMatch(cell -> cell.matches(current.getBlockState(BlockPos.of(cell.pos()))));
                previous = new WeakReference<>(current);
                dirty = false;
            }
            return matches ? PersistentGridFootprint.Status.COMPLETE : PersistentGridFootprint.Status.BROKEN;
        }
    }

    private static final class Assembly {
        final EmbeddedPermanentGrid.Device device;
        final PersistentGridFootprint footprint;
        final CompoundTag structure;
        final Map<Long, ChunkCheck> chunks = new HashMap<>();

        Assembly(EmbeddedPermanentGrid.Device device) {
            this.device = device;
            var state = device.state();
            footprint = PersistentGridFootprint.read(state);
            structure = state.getCompound("IEDSupervisor");
            for (var cell : footprint.cells()) {
                chunks.computeIfAbsent(chunkKey(BlockPos.of(cell.pos())), key -> new ChunkCheck()).cells.add(cell);
            }
        }
    }

    private static long chunkKey(BlockPos pos) {
        return ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4);
    }

    void prune(EmbeddedPermanentGrid grid) {
        var entries = assemblies.values().iterator();
        while (entries.hasNext()) {
            var assembly = entries.next();
            if (grid.deviceSpec(assembly.device.id()).orElse(null) != assembly.device) {
                unwatch(assembly);
                entries.remove();
            }
        }
    }

    private void unwatch(Assembly assembly) {
        for (long chunk : assembly.chunks.keySet()) {
            var watching = observers.get(chunk);
            watching.remove(assembly);
            if (watching.isEmpty()) observers.remove(chunk);
        }
    }

    void changed(BlockPos pos) {
        long key = chunkKey(pos);
        var watching = observers.get(key);
        if (watching != null) for (var assembly : watching) assembly.chunks.get(key).dirty = true;
    }

    Observation observe(ServerLevel level, EmbeddedPermanentGrid.Device device) {
        var assembly = assemblies.get(device.id());
        if (assembly == null || assembly.device != device) {
            var replacement = new Assembly(device);
            if (assembly != null) unwatch(assembly);
            assembly = replacement;
            assemblies.put(device.id(), assembly);
            for (long chunk : assembly.chunks.keySet()) observers.computeIfAbsent(chunk, key -> new HashSet<>()).add(assembly);
        }
        if (!assembly.structure.getBoolean("formed") || !assembly.structure.contains("volumeCells")) {
            return new Observation(assembly.footprint, assembly.footprint.verify(level), assembly.structure);
        }
        boolean audit = Math.floorMod(level.getGameTime() + device.id().hashCode(), AUDIT_INTERVAL) == 0;
        var status = PersistentGridFootprint.Status.COMPLETE;
        for (var chunk : assembly.chunks.values()) {
            var current = chunk.verify(level, audit);
            if (current == PersistentGridFootprint.Status.BROKEN) {
                status = current;
                break;
            }
            if (current == PersistentGridFootprint.Status.UNLOADED) status = current;
        }
        return new Observation(assembly.footprint, status, assembly.structure);
    }
}
