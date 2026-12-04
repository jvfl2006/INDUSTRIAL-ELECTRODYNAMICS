package io.github.jvfl2006.industrialelectrodynamics.physics;

import java.util.Objects;

/** Single thermal owner; solver samples and idle cooling use the original ResistorPhysics. */
public final class PersistentResistorModel {
    public record Snapshot(double baseOhms, ResistorPhysics.State heat, double solvedSeconds) {
        public Snapshot {
            Objects.requireNonNull(heat);
            if (!Double.isFinite(baseOhms) || baseOhms <= 0 || !Double.isFinite(solvedSeconds) || solvedSeconds < 0 ||
                !Double.isFinite(heat.celsius()) || !Double.isFinite(heat.energy()) || !Double.isFinite(heat.damage()))
                throw new IllegalArgumentException("invalid resistor snapshot");
        }
    }
    public record Step(double resistance) {}
    private final ResistorPhysics.Profile profile;
    private double baseOhms, solvedSeconds;
    private ResistorPhysics.State heat = ResistorPhysics.State.COLD;
    private final SignalSampler sampler = new SignalSampler(true);
    private SignalSampler.Snapshot reading;
    private Step pending;
    private long lastTick;
    private boolean tickSeen;
    private int idleTicks;

    public PersistentResistorModel(ResistorPhysics.Profile profile) {
        this.profile = Objects.requireNonNull(profile); baseOhms = profile.defaultOhms();
    }
    public synchronized void configure(double ohms) {
        if (heat.failed() || !profile.valid(ohms)) throw new IllegalArgumentException("Invalid resistance or permanently failed resistor");
        baseOhms = ohms; pending = null; sampler.reset(); reading = null;
    }
    public synchronized double baseOhms() { return baseOhms; }
    public synchronized ResistorPhysics.State heat() { return heat; }
    public synchronized SignalSampler.Snapshot reading() { return reading; }
    public synchronized Snapshot snapshot() { return new Snapshot(baseOhms, heat, solvedSeconds); }
    public synchronized void restore(Snapshot s) {
        if (!profile.valid(s.baseOhms())) throw new IllegalArgumentException("resistance outside profile");
        var h=s.heat(); baseOhms=s.baseOhms();
        heat=ResistorPhysics.restore(h.celsius(),h.energy(),h.damage(),h.failed(),profile);
        solvedSeconds=s.solvedSeconds(); pending=null; sampler.reset(); reading=null; idleTicks=0; tickSeen=false;
    }
    public synchronized Step begin() { return pending = new Step(ResistorPhysics.resistance(profile,baseOhms,heat)); }
    public synchronized boolean finish(Step step,boolean converged,double v,double i,double dt) {
        if (step==null || pending!=step) return false;
        pending=null;
        if (!converged || !Double.isFinite(v) || !Double.isFinite(i) || !Double.isFinite(dt) || dt<=0 || !Double.isFinite(v*i*dt)) {
            sampler.reset(); reading=null; return false;
        }
        heat=ResistorPhysics.advance(profile,heat,v,i,dt); solvedSeconds+=dt;
        var sample=sampler.add(v,i,dt); if (sample!=null) reading=sample;
        return true;
    }
    /** Fill only the part of a world tick not already advanced by converged solver substeps. */
    public synchronized void endTick(long gameTick) {
        if (tickSeen && gameTick<=lastTick) return;
        tickSeen=true; lastTick=gameTick;
        double elapsed=solvedSeconds; solvedSeconds=0;
        heat=ResistorPhysics.advance(profile,heat,0,0,Math.max(0,.05-elapsed));
        if (elapsed<=0) { if (++idleTicks>=5) { sampler.reset(); reading=null; idleTicks=5; } }
        else idleTicks=0;
    }
}
