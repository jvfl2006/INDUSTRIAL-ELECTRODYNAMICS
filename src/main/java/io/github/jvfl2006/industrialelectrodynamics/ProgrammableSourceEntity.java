package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.physics.PersistentSourceModel;
import io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.IElectricEntity.CircuitBuilder;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;

public final class ProgrammableSourceEntity extends IedElectricBlockEntity {
    // Lazy because the IedElectricBlockEntity constructor may call buildCircuit.
    private PersistentSourceModel model;
    synchronized PersistentSourceModel sourceModel() {
        if (model == null) model = new PersistentSourceModel();
        return model;
    }
    /** Read-only API must not lazily instantiate the model. */
    synchronized PersistentSourceModel sourceModelIfPresent() { return model; }
    private volatile boolean earthReference = true;
    private volatile double earthQuality;
    boolean physicallyGrounded(){return earthReference&&earthQuality>0;}
    public void earthReference(boolean value){
        if(level instanceof net.minecraft.server.level.ServerLevel l&&NativeAuthorityRuntime.suppressed(l))throw new IllegalStateException("native earth-reference control not implemented");
        earthReference=value;setChanged();
    }
    private java.util.UUID gridToken;
    java.util.UUID persistentGridToken(){if(gridToken==null)gridToken=java.util.UUID.randomUUID();return gridToken;}
    private boolean savedTrip;
    private long lastSolvedTick=Long.MIN_VALUE, observedSamples;
    private int saveTicks;

    public ProgrammableSourceEntity(BlockPos pos, BlockState blockState) {
        super(LabRegistry.SOURCE_ENTITY.get(), pos, blockState);
    }

    @Override public void buildCircuit(CircuitBuilder nativeBuilder) {
        var builder=new PowerGridCircuitAccess(nativeBuilder);
        builder.setTerminalCount(2);
        builder.addComponent(new PersistentSourceCoupling(sourceModel(), builder.terminalNode(0), builder.terminalNode(1)));
        builder.addWire(new EarthReference(builder.terminalNode(1)));
    }
    @Override public boolean isNoisy() { return false; }

    public void configure(SourceSettings value) {
        if(level instanceof net.minecraft.server.level.ServerLevel l&&NativeAuthorityRuntime.configureSource(l,this,value))return;
        sourceModel().configure(value);
        setChanged();
    }
    public void setEnabled(boolean enabled) {
        var nativeSettings=level instanceof net.minecraft.server.level.ServerLevel l?NativeAuthorityRuntime.sourceSettings(l,this):null;
        configure((nativeSettings!=null?nativeSettings:sourceModel().settings()).withEnabled(enabled));
    }

    @Override public void electricalTick() {
        if(level instanceof net.minecraft.server.level.ServerLevel l)earthQuality=EarthNetwork.at(l,worldPosition.below());
        PersistentGridRuntime.checkpointLoaded(this);
        var model = sourceModel();
        long samples = model.solvedSamples();
        if (samples != observedSamples && level != null) {
            observedSamples = samples; lastSolvedTick = level.getGameTime();
        }
        if(level!=null&&lastSolvedTick!=Long.MIN_VALUE&&level.getGameTime()-lastSolvedTick>5)model.invalidateReading();
        boolean tripped = model.tripped();
        if (savedTrip != tripped || (++saveTicks % 20 == 0 && model.settings().enabled())) {
            savedTrip = tripped; setChanged();
        }
    }

    @Override protected void read(CompoundTag tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        if(!clientPacket&&tag.hasUUID("IEDGridToken"))gridToken=tag.getUUID("IEDGridToken");
        readSourceState(tag);
    }
    void readSourceState(CompoundTag tag){
        if (tag.contains("IEDSource")) {
            CompoundTag cfg = tag.getCompound("IEDSource");
            try {
                earthReference=!cfg.contains("EarthReference")||cfg.getBoolean("EarthReference");
                earthQuality=SourceEarthReference.quality(cfg);
                var settings = new SourceSettings(cfg.getBoolean("Enabled"), cfg.getDouble("DC"), cfg.getDouble("RMS"),
                        cfg.getDouble("Hz"), cfg.getDouble("Phase"), cfg.getDouble("Resistance"), cfg.getDouble("TripAmps"));
                boolean tripped = cfg.getBoolean("Tripped");
                if (cfg.contains("ModelSchema")) {
                    if (cfg.getInt("ModelSchema") != 1 || !cfg.contains("Angle",6) ||
                        !cfg.contains("DeliveredJ",6) || !cfg.contains("InternalLossJ",6))
                        throw new IllegalArgumentException("invalid source model schema");
                    sourceModel().restore(new PersistentSourceModel.Snapshot(settings,tripped,
                        cfg.getDouble("Angle"),cfg.getDouble("DeliveredJ"),cfg.getDouble("InternalLossJ")));
                } else {
                    sourceModel().restore(new PersistentSourceModel.Snapshot(settings,tripped,
                        Math.toRadians(settings.phaseDegrees()),0,0));
                }
                savedTrip = tripped;
            } catch (IllegalArgumentException e) {
                sourceModel().restore(new PersistentSourceModel.Snapshot(SourceSettings.DEFAULT,true,0,0,0));
                savedTrip = true;
            }
        }
    }
    @Override protected void write(CompoundTag tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        if(!clientPacket)tag.putUUID("IEDGridToken",persistentGridToken());
        writeSourceState(tag);
    }
    void writeSourceState(CompoundTag tag){
        var snapshot = sourceModel().snapshot();
        SourceSettings s = snapshot.settings();
        CompoundTag cfg = new CompoundTag();
        cfg.putBoolean("EarthReference",earthReference);
        // Capture the last qualified terrain while available, never load a remote chunk.
        double quality=earthQuality;
        if(level instanceof net.minecraft.server.level.ServerLevel l&&l.hasChunkAt(worldPosition.below()))quality=EarthNetwork.at(l,worldPosition.below());
        cfg.putDouble("EarthQuality",quality);
        cfg.putBoolean("Enabled", s.enabled()); cfg.putBoolean("Tripped", snapshot.tripped());
        cfg.putInt("ModelSchema",1); cfg.putDouble("Angle",snapshot.angle());
        cfg.putDouble("DeliveredJ",snapshot.deliveredJ()); cfg.putDouble("InternalLossJ",snapshot.internalLossJ());
        cfg.putDouble("DC", s.dc()); cfg.putDouble("RMS", s.rms()); cfg.putDouble("Hz", s.hz());
        cfg.putDouble("Phase", s.phaseDegrees()); cfg.putDouble("Resistance", s.resistance()); cfg.putDouble("TripAmps", s.tripAmps());
        tag.put("IEDSource", cfg);
    }

    public CompoundTag panelData() {
        var model = sourceModel(); var snapshot = model.snapshot();
        SourceSettings s = snapshot.settings(); boolean tripped = snapshot.tripped();
        CompoundTag t = new CompoundTag();
        t.putString("kind", "source");
        t.putBoolean("enabled", s.enabled() && !tripped);
        t.putBoolean("ac", s.hz() > 0);
        t.putDouble("volts", s.hz() > 0 ? s.rms() : s.dc());
        t.putDouble("hz", s.hz() > 0 ? s.hz() : 60);
        t.putDouble("phase", s.phaseDegrees());
        t.putDouble("resistance", s.resistance());
        t.putDouble("trip", s.tripAmps());
        t.putString("state", model.state());
        t.putDouble("dt", model.actualStep());
        t.putDouble("deliveredJ",snapshot.deliveredJ()); t.putDouble("internalLossJ",snapshot.internalLossJ());
        PanelData.putReading(t, model.reading());
        return t;
    }

    public Component report() {
        var model = sourceModel(); var snapshot = model.snapshot();
        var s = snapshot.settings(); boolean tripped = snapshot.tripped();
        double actualStep = model.actualStep();
        String text = String.format(Locale.ROOT, "IED [%s] %s | %.3f V %s | %.2f Hz | phase %.1f deg | R %.4f ohm | trip %.2f A peak",
                tripped ? "TRIPPED" : model.state(), s.rms() > 0 ? "AC" : "DC", s.rms() > 0 ? s.rms() : s.dc(),
                s.rms() > 0 ? "RMS" : "DC", s.hz(), s.phaseDegrees(), s.resistance(), s.tripAmps());
        text += String.format(Locale.ROOT," | return %s (soil %.2f)",earthReference?"EARTH B":"FLOATING",earthQuality);
        if (actualStep > 0) text += String.format(Locale.ROOT, "\nSolver dt: %.12f s | %.6f samples/cycle", actualStep, s.hz() > 0 ? 1 / (actualStep * s.hz()) : 0);
        var m = model.reading();
        if (m != null) text += String.format(Locale.ROOT,
                "\nMeasured: %.3f V RMS | %.3f A RMS | %.3f W out | %.3f VA | PF %.3f | %.3f J / %.3f s",
                m.rmsVolts(), m.rmsAmps(), m.activeWatts(), m.apparentVA(), m.powerFactor(), m.energyJoules(), m.seconds());
        else text += "\nNo completed measurement window. Connect circuit and allow it to solve.";
        return Component.literal(text);
    }

    /** Game bench supply B reference; finite, present only on qualified terrain.
     * Floating mode leaves both poles isolated apart from numerical open leakage. */
    private final class EarthReference extends MonitoredResistance implements org.patryk3211.powergrid.electricity.sim.solver.IOuterHook {
        EarthReference(IElectricNode node){super(io.github.jvfl2006.industrialelectrodynamics.physics.GridProtection.OPEN_R,node,null);}
        @Override public void preSolve(){
            double next=SourceEarthReference.resistance(earthReference,earthQuality);
            if(next!=getResistance())setResistance(next);
        }
    }
}
