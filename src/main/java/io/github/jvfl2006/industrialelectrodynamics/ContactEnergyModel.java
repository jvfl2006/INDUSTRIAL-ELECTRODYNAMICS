package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
/** Samples a passive contact only after a converged solver substep. */
final class ContactEnergyModel {
    private final SignalSampler sampler=new SignalSampler();
    private double pending,hz=Double.NaN;
    synchronized void sample(double v,double i,double dt){
        if(!Double.isFinite(v)||!Double.isFinite(i)||!Double.isFinite(dt)||dt<=0)return;
        var result=sampler.add(v,i,dt);
        pending+=GridProtection.dissipated(v,i,dt);
        if(result!=null)hz=result.frequency();
    }
    synchronized double drain(){double j=pending;pending=0;return j;}
    synchronized double frequency(){return hz;}
}
