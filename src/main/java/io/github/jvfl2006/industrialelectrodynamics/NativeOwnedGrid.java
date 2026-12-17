package io.github.jvfl2006.industrialelectrodynamics;

import java.util.concurrent.CompletableFuture;
import net.minecraft.nbt.CompoundTag;

/**
 * Detached grid ownership boundary. The caller retains no live grid reference.
 * This is an opt-in migration primitive, not the active world authority.
 */
final class NativeOwnedGrid implements AutoCloseable {
    private final NativeSimulationWorker<EmbeddedGridSavedData> worker;
    private long lastSubmitted = Long.MIN_VALUE;

    NativeOwnedGrid(CompoundTag checkpoint, int capacity) {
        final CompoundTag input = checkpoint.copy();
        worker = new NativeSimulationWorker<>("IED-grid-owner", capacity, () -> {
            var data = EmbeddedGridSavedData.load(input);
            if (data.quarantined()) {
                String error = data.error();
                data.close();
                throw new IllegalArgumentException(error);
            }
            return data;
        });
    }

    // Only detached values cross this boundary. Never accept arbitrary
    // callbacks from world adapters.
    private CompletableFuture<?> pending;

    private synchronized CompletableFuture<CompoundTag> transact(
            java.util.function.Consumer<EmbeddedGridSavedData> command) {
        if (pending != null && (!pending.isDone() || pending.isCompletedExceptionally()))
            return CompletableFuture.failedFuture(new IllegalStateException("previous transaction pending or failed"));
        return execute(data -> {
            command.accept(data);
            return data.save(new CompoundTag()).copy();
        });
    }

    private synchronized <T> CompletableFuture<T> execute(
            java.util.function.Function<EmbeddedGridSavedData,T> operation) {
        if (pending != null && (!pending.isDone() || pending.isCompletedExceptionally()))
            return CompletableFuture.failedFuture(new IllegalStateException("previous transaction pending or failed"));
        var result = worker.submit(operation);
        pending = result;
        return result.copy();
    }

    record TickSnapshot(long tick, EmbeddedPermanentGrid.Status status) {}

    // Lightweight publication: no NBT materialization on this path.
    synchronized CompletableFuture<TickSnapshot> advanceSnapshot(long tick, int substeps, boolean heat) {
        if (pending != null && (!pending.isDone() || pending.isCompletedExceptionally()))
            return CompletableFuture.failedFuture(new IllegalStateException("previous interval pending or failed"));
        if (tick <= lastSubmitted || substeps < 1)
            return CompletableFuture.failedFuture(new IllegalArgumentException("invalid interval"));
        lastSubmitted = tick;
        return execute(data -> {
            var grid = data.grid();
            grid.tick(tick, substeps, heat);
            if (!grid.activeIslandsConvergedLastTick())
                throw new IllegalStateException("native island did not converge");
            return new TickSnapshot(tick, grid.status());
        });
    }

    record GeneratorInput(java.util.UUID id, double rpm, double inertia,
            double field, double resistance, java.util.Map<java.util.UUID,Double> excitation,
            io.github.jvfl2006.industrialelectrodynamics.physics.IndustrialCollectorThermal thermal) {
        GeneratorInput { excitation = java.util.Map.copyOf(excitation); }
    }
    record GeneratorOutput(java.util.UUID id, double torque, boolean suspended, boolean commutator, double current) {}
    record GeneratorAux(java.util.UUID id, boolean rheostat, double value) {}
    record CoupledFrame(TickSnapshot electrical, java.util.List<GeneratorOutput> generators) {
        CoupledFrame { generators = java.util.List.copyOf(generators); }
    }

    synchronized CompletableFuture<CoupledFrame> advanceCoupled(long tick, int substeps,
            boolean heat, java.util.Collection<GeneratorInput> drives,
            java.util.Collection<GeneratorAux> auxiliary) {
        var controls = java.util.List.copyOf(auxiliary);
        var inputs = java.util.List.copyOf(drives);
        if (pending != null && (!pending.isDone() || pending.isCompletedExceptionally()))
            return CompletableFuture.failedFuture(new IllegalStateException("previous interval pending or failed"));
        if (tick <= lastSubmitted || substeps < 1)
            return CompletableFuture.failedFuture(new IllegalArgumentException("invalid interval"));
        lastSubmitted = tick;
        return execute(data -> {
            var grid = data.grid();
            grid.clearGeneratorSamples();
            for (var a : controls) {
                if (a.rheostat()) {
                    double arm=grid.livePanel(a.id()).getDouble("arm");
                    grid.generatorArm(a.id(),Math.max(0,Math.min(1,arm+a.value())));
                } else grid.generatorStack(a.id(),a.value());
            }
            for (var d : inputs) {
                grid.generatorDriveExcited(d.id(),d.rpm(),d.inertia(),d.field(),d.resistance(),d.excitation());
                if(d.thermal()!=null)grid.generatorThermal(d.id(),d.thermal());
            }
            grid.tick(tick,substeps,heat);
            if (!grid.activeIslandsConvergedLastTick())
                throw new IllegalStateException("native island did not converge");
            var outputs = new java.util.ArrayList<GeneratorOutput>();
            for (var d : inputs) {
                boolean suspended = grid.suspended(d.id());
                var panel=suspended ? new CompoundTag() : grid.livePanel(d.id());
                outputs.add(new GeneratorOutput(d.id(),suspended ? 0 : grid.generatorReaction(d.id()),suspended,
                    !suspended&&!panel.getString("kind").equals("generator_ac"),panel.getDouble("current")));
            }
            return new CoupledFrame(new TickSnapshot(tick,grid.status()),outputs);
        });
    }

    record LightningInput(EmbeddedPermanentGrid.Terminal a,EmbeddedPermanentGrid.Terminal b,boolean direct){}
    record EnvironmentInput(
            java.util.List<NativeEarthTopology.Contact> metal,
            java.util.Map<java.util.UUID,java.util.List<EmbeddedPermanentGrid.Terminal>> groups,
            java.util.List<java.util.UUID> removedContacts,
            java.util.List<EmbeddedTransientEffects.ContactSpec> contacts,
            java.util.List<java.util.UUID> removedArcs,
            java.util.List<EmbeddedTransientEffects.ArcSpec> arcs,
            java.util.List<EmbeddedPermanentGrid.Terminal> monitors,
            java.util.List<LightningInput> lightning,
            java.util.Map<java.util.UUID,Double> teslaDemand) {
        EnvironmentInput {
            metal=java.util.List.copyOf(metal);
            var copy=new java.util.LinkedHashMap<java.util.UUID,java.util.List<EmbeddedPermanentGrid.Terminal>>();
            groups.forEach((id,ports)->copy.put(id,java.util.List.copyOf(ports)));
            groups=java.util.Map.copyOf(copy);
            removedContacts=java.util.List.copyOf(removedContacts); contacts=java.util.List.copyOf(contacts);
            removedArcs=java.util.List.copyOf(removedArcs); arcs=java.util.List.copyOf(arcs);
            monitors=java.util.List.copyOf(monitors); lightning=java.util.List.copyOf(lightning);
            teslaDemand=java.util.Map.copyOf(teslaDemand);
        }
    }
    synchronized CompletableFuture<Void> prepareEnvironment(EnvironmentInput input) {
        return execute(data -> {
            var grid=data.grid();
            for(var id:input.removedContacts())grid.removeContactEffect(id);
            grid.setWorldConnections(input.metal(),input.groups());
            for(var contact:input.contacts())grid.contactEffect(contact);
            for(var id:input.removedArcs())grid.removeArcEffect(id);
            for(var arc:input.arcs())grid.arcEffect(arc);
            grid.monitorEffectTerminals(input.monitors());
            input.teslaDemand().forEach(grid::armTeslaRF);
            for(var strike:input.lightning())grid.lightning(strike.a(),strike.b(),strike.direct());
            return null;
        });
    }
    record EnvironmentOutput(EmbeddedTransientEffects.Frame effects,
            java.util.List<NativeWorldConductors.PositionedEffect> devices,
            java.util.Map<java.util.UUID,Double> teslaEnergy) {
        EnvironmentOutput { devices=java.util.List.copyOf(devices); teslaEnergy=java.util.Map.copyOf(teslaEnergy); }
    }
    synchronized CompletableFuture<EnvironmentOutput> settleEnvironment(java.util.Map<java.util.UUID,Boolean> leases) {
        var validity=java.util.Map.copyOf(leases);
        return execute(data -> {
            var grid=data.grid();
            var energy=new java.util.LinkedHashMap<java.util.UUID,Double>();
            validity.forEach((id,valid)->{
                if(grid.deviceSpec(id).isPresent()&&!grid.suspended(id))energy.put(id,grid.settleTeslaRF(id,valid));
            });
            var effects=new java.util.ArrayList<NativeWorldConductors.PositionedEffect>();
            for(var sample:grid.drainDeviceEffects())
                grid.deviceSpec(sample.device()).ifPresent(d->effects.add(new NativeWorldConductors.PositionedEffect(d.position(),sample)));
            return new EnvironmentOutput(grid.drainEffects(),effects,energy);
        });
    }

    // Read only requested panels on the owner thread; never expose a live model.
    synchronized CompletableFuture<java.util.Map<java.util.UUID,CompoundTag>> readPanels(
            java.util.Collection<java.util.UUID> requested) {
        var ids = java.util.List.copyOf(requested);
        return execute(data -> {
            var result = new java.util.LinkedHashMap<java.util.UUID,CompoundTag>();
            for (var id : ids) result.put(id,data.grid().livePanel(id).copy());
            return java.util.Collections.unmodifiableMap(result);
        });
    }

    synchronized CompletableFuture<EmbeddedPermanentGrid.CheckpointFrame> captureFrame() {
        return execute(data -> data.grid().captureCheckpoint());
    }

    synchronized CompletableFuture<CompoundTag> checkpoint() {
        return transact(data -> {});
    }

    CompletableFuture<CompoundTag> editTopology(
            java.util.Collection<java.util.UUID> removeDevices,
            java.util.Collection<java.util.UUID> removeCables,
            java.util.Collection<EmbeddedPermanentGrid.Device> addDevices,
            java.util.Collection<EmbeddedPermanentGrid.Cable> addCables) {
        var rd = java.util.List.copyOf(removeDevices);
        var rc = java.util.List.copyOf(removeCables);
        var ad = java.util.List.copyOf(addDevices);
        var ac = java.util.List.copyOf(addCables);
        // Device defensively copies NBT at construction and on access;
        // Cable and Terminal contain only immutable values.
        return transact(data -> data.editTopology(rd, rc, ad, ac));
    }

    CompletableFuture<CompoundTag> configureResistor(java.util.UUID id, double resistance) {
        return transact(data -> data.configureResistor(id, resistance));
    }

    CompletableFuture<CompoundTag> configureReactive(java.util.UUID id, double value, double resistance) {
        return transact(data -> data.configureReactive(id, value, resistance));
    }

    CompletableFuture<CompoundTag> commandSwitch(java.util.UUID id, boolean closed, boolean reset, double limit) {
        return transact(data -> data.commandSwitch(id, closed, reset, limit));
    }

    CompletableFuture<CompoundTag> configureBattery(java.util.UUID id, CompoundTag config,
            boolean creative, boolean operator) {
        var input = config.copy();
        return transact(data -> data.configureBattery(id, input, creative, operator));
    }

    CompletableFuture<CompoundTag> configureFamily(java.util.UUID id, CompoundTag config) {
        var input = config.copy();
        return transact(data -> data.configureFamily(id, input));
    }

    CompletableFuture<CompoundTag> batteryStock(java.util.UUID id, int[] stock, boolean depositing) {
        var input = stock.clone();
        return transact(data -> data.batteryStock(id, input, depositing));
    }

    /**
     * One outstanding interval at a time. No world callback executes here.
     * A failed interval poisons this session; restore the last accepted
     * checkpoint in a new session rather than continuing partial histories.
     */
    synchronized CompletableFuture<CompoundTag> advance(long tick, int substeps, boolean heat) {
        if (pending != null && (!pending.isDone() || pending.isCompletedExceptionally()))
            return CompletableFuture.failedFuture(new IllegalStateException("previous interval pending or failed"));
        if (tick <= lastSubmitted || substeps < 1)
            return CompletableFuture.failedFuture(new IllegalArgumentException("invalid interval"));
        lastSubmitted = tick;
        return transact(data -> {
            var grid = data.grid();
            grid.tick(tick, substeps, heat);
            if (!grid.activeIslandsConvergedLastTick())
                throw new IllegalStateException("native island did not converge");
        });
    }

    CompletableFuture<Void> closeAsync() { return worker.closeAsync(); }
    @Override public void close() { worker.close(); }
}
