package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import java.util.Objects;

/** Passive channel shared by the live compatibility and native MNA ports.
 * The channel and return path receive disjoint parts of solved energy. */
final class ArcChannelModel {
    private final ArcPhysics.Channel channel=new ArcPhysics.Channel();
    private ArcPhysics.Gap gap;
    private boolean live=true,started;
    private double waitSeconds,pendingJ,pendingReturnJ,returnR,initialArcR;
    record Energy(double channelJ,double returnJ){}
    ArcChannelModel(ArcPhysics.Gap gap){this.gap=Objects.requireNonNull(gap);}
    synchronized void gap(ArcPhysics.Gap next){gap=Objects.requireNonNull(next);}
    synchronized void initialVoltage(double volts){double hold=DischargeDynamics.holdingVoltage(gap.length(),gap.wet(),0,false);initialArcR=returnR*hold/Math.max(1,Math.abs(volts)-hold);}
    synchronized void returnResistance(double r){returnR=Double.isFinite(r)?Math.max(0,Math.min(GridProtection.OPEN_R/2,r)):0;}
    synchronized boolean live(){return live;}
    synchronized Energy drain(){var e=new Energy(pendingJ,pendingReturnJ);pendingJ=pendingReturnJ=0;return e;}
    synchronized double drainJ(){double e=pendingJ;pendingJ=0;return e;}
    synchronized double drainReturnJ(){double e=pendingReturnJ;pendingReturnJ=0;return e;}
    synchronized double prepare(double volts){
        if(live&&!started&&ArcPhysics.canStrike(volts,gap)){started=true;channel.strike();initialVoltage(volts);}
        return !started||!live?GridProtection.OPEN_R:Math.min(GridProtection.OPEN_R,Math.max(initialArcR,channel.resistance(gap))+returnR);
    }
    synchronized void sample(double v,double i,double dt){
        if(!Double.isFinite(v)||!Double.isFinite(i)||!Double.isFinite(dt)||dt<=0)return;
        if(!started){waitSeconds+=dt;if(waitSeconds>=.1)live=false;return;}if(!live)return;
        double total=GridProtection.dissipated(v,i,dt);
        double body=Math.min(total,Math.max(0,i*i*returnR*dt));
        double e=channel.sample(v-i*returnR,i,dt,gap);
        pendingJ=Math.min(1e15,pendingJ+Math.min(e,total-body));pendingReturnJ=Math.min(1e15,pendingReturnJ+body);
        live=channel.active();initialArcR=0;
    }
}
