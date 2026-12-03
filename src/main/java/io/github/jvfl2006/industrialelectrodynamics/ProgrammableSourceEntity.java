package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.physics.MeasurementWindow;
import io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.IElectricEntity.CircuitBuilder;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
import org.patryk3211.powergrid.electricity.sim.node.ProvidedVoltageSourceCoupling;

public final class ProgrammableSourceEntity extends ElectricBlockEntity {
    private volatile SourceSettings settings = SourceSettings.DEFAULT;
    private volatile boolean tripped;
    private volatile boolean earthReference = true;
    private volatile double earthQuality;
    boolean physicallyGrounded(){return earthReference&&earthQuality>0;}
    public void earthReference(boolean value){earthReference=value;setChanged();}
    private boolean savedTrip;
    private volatile double actualStep;
    private volatile String state = "OFF";
    private volatile MeasurementWindow.Reading reading;
    private volatile long lastSolvedTick=Long.MIN_VALUE;

    public ProgrammableSourceEntity(BlockPos pos, BlockState blockState) {
        super(LabRegistry.SOURCE_ENTITY.get(), pos, blockState);
    }

    @Override public void buildCircuit(CircuitBuilder builder) {
        builder.setTerminalCount(2);
        builder.add(new LabCoupling(builder.terminalNode(0), builder.terminalNode(1)));
        builder.add(new EarthReference(builder.terminalNode(1)));
    }
    @Override public boolean isNoisy() { return false; }

    public void configure(SourceSettings value) {
        tripped = false;
        settings = value;
        reading = null;
        state = value.enabled() ? "PENDING" : "OFF";
        setChanged();
    }
    public void setEnabled(boolean enabled) { configure(settings.withEnabled(enabled)); }

    @Override public void electricalTick() {
        if(level instanceof net.minecraft.server.level.ServerLevel l)earthQuality=EarthNetwork.at(l,worldPosition.below());
        if(level!=null&&lastSolvedTick!=Long.MIN_VALUE&&level.getGameTime()-lastSolvedTick>5)reading=null;
        if (savedTrip != tripped) {
            savedTrip = tripped;
            setChanged();
        }
    }

    @Override protected void read(CompoundTag tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        if (tag.contains("IEDSource")) {
            CompoundTag cfg = tag.getCompound("IEDSource");
            try {
                earthReference=!cfg.contains("EarthReference")||cfg.getBoolean("EarthReference");
                settings = new SourceSettings(cfg.getBoolean("Enabled"), cfg.getDouble("DC"), cfg.getDouble("RMS"),
                        cfg.getDouble("Hz"), cfg.getDouble("Phase"), cfg.getDouble("Resistance"), cfg.getDouble("TripAmps"));
                tripped = cfg.getBoolean("Tripped");
                savedTrip = tripped;
            } catch (IllegalArgumentException e) {
                settings = SourceSettings.DEFAULT;
                tripped = false;
            }
        }
    }
    @Override protected void write(CompoundTag tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        SourceSettings s = settings;
        if (s == null) return;
        CompoundTag cfg = new CompoundTag();
        cfg.putBoolean("EarthReference",earthReference);cfg.putBoolean("Enabled", s.enabled()); cfg.putBoolean("Tripped", tripped);
        cfg.putDouble("DC", s.dc()); cfg.putDouble("RMS", s.rms()); cfg.putDouble("Hz", s.hz());
        cfg.putDouble("Phase", s.phaseDegrees()); cfg.putDouble("Resistance", s.resistance()); cfg.putDouble("TripAmps", s.tripAmps());
        tag.put("IEDSource", cfg);
    }

    public CompoundTag panelData() {
        SourceSettings s = settings;
        CompoundTag t = new CompoundTag();
        t.putString("kind", "source");
        t.putBoolean("enabled", s.enabled() && !tripped);
        t.putBoolean("ac", s.hz() > 0);
        t.putDouble("volts", s.hz() > 0 ? s.rms() : s.dc());
        t.putDouble("hz", s.hz() > 0 ? s.hz() : 60);
        t.putDouble("phase", s.phaseDegrees());
        t.putDouble("resistance", s.resistance());
        t.putDouble("trip", s.tripAmps());
        t.putString("state", tripped ? "TRIPPED" : state);
        t.putDouble("dt", actualStep);
        PanelData.putReading(t, reading);
        return t;
    }

    public Component report() {
        var s = settings;
        String text = String.format(Locale.ROOT, "IED [%s] %s | %.3f V %s | %.2f Hz | phase %.1f deg | R %.4f ohm | trip %.2f A peak",
                tripped ? "TRIPPED" : state, s.rms() > 0 ? "AC" : "DC", s.rms() > 0 ? s.rms() : s.dc(),
                s.rms() > 0 ? "RMS" : "DC", s.hz(), s.phaseDegrees(), s.resistance(), s.tripAmps());
        text += String.format(Locale.ROOT," | return %s (soil %.2f)",earthReference?"EARTH B":"FLOATING",earthQuality);
        if (actualStep > 0) text += String.format(Locale.ROOT, "\nSolver dt: %.12f s | %.6f samples/cycle", actualStep, s.hz() > 0 ? 1 / (actualStep * s.hz()) : 0);
        var m = reading;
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
            double next=earthReference&&earthQuality>0?2/earthQuality:io.github.jvfl2006.industrialelectrodynamics.physics.GridProtection.OPEN_R;
            if(next!=getResistance())setResistance(next);
        }
    }
    private final class LabCoupling extends ProvidedVoltageSourceCoupling {
        private SourceSettings last;
        private double angle, dt;
        private boolean energized;
        private MeasurementWindow window = new MeasurementWindow();
        private double elapsed;
        LabCoupling(IElectricNode positive, IElectricNode negative) {
            super(positive, negative, 0.01f);
        }
        @Override public void preSolve() {
            var s = settings;
            if (s == null) s = SourceSettings.DEFAULT;
            if (last != s) {
                last = s;
                angle = Math.toRadians(s.phaseDegrees());
                window = new MeasurementWindow();
                elapsed = 0;
                reading = null;
            }
            dt = getNetwork() == null ? 0 : getNetwork().getDeltaTime();
            actualStep = dt;
            energized = s.enabled() && !tripped && s.adequateStep(dt);
            state = tripped ? "TRIPPED" : !s.enabled() ? "OFF" : !energized ? "LOW_SAMPLE_RATE" : "ON";
            // High impedance when off/tripped; not an ideal disconnected switch.
            float r = energized ? (float)s.resistance() : 1.0e6f;
            if (getResistance() != r) setResistance(r);
            setVoltage(energized ? s.emf(angle) : 0);
            if (Double.isFinite(dt)&&dt > 0) angle = Math.IEEEremainder(angle + 2 * Math.PI * s.hz() * dt, 2 * Math.PI);
            if (!energized) { reading = null; elapsed = 0; window = new MeasurementWindow(); }
        }
        @Override public void postUpperSolve() {
            if (!energized || getNetwork() == null || !getNetwork().isConverged()) {
                reading=null;elapsed=0;window=new MeasurementWindow();return;
            }
            if(level!=null)lastSolvedTick=level.getGameTime();
            double v = getPositive().getVoltage() - getNegative().getVoltage();
            // Power Grid coupling equation: Vterminal - R*I = E.
            // Coupling I enters the positive terminal; negate for power delivered.
            double i = -getCurrent();
            if (!Double.isFinite(v) || !Double.isFinite(i)) { tripped = true; reading = null; return; }
            if (Math.abs(i) > last.tripAmps()) { tripped = true; state = "TRIPPED"; reading = null; return; }
            window.add(v, i, dt);
            elapsed += dt;
            // Integer cycles for the normal 50/60 Hz test, approximately 1 second otherwise.
            if (elapsed >= 1 - 1e-9) {
                reading = window.reading();
                elapsed = 0;
                window = new MeasurementWindow();
            }
        }
    }
}
