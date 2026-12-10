package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import net.minecraft.nbt.CompoundTag;

/** Shared series-branch equations for loaded GridEntity and detached native solver adapters. */
final class GridBranchDynamics {
    record State(boolean requested,boolean tripped,boolean failed,boolean flashLatched,double temperature,
                 double stress,double fuseHeat,double loss,double wear){}
    record Result(State state,double arcJ,boolean flash){}
    private final ArcPhysics.Channel channel=new ArcPhysics.Channel();
    private double previousI,oldV;
    private boolean wasClosed,localArc;
    static ArcPhysics.Gap gap(GridKind k,double physicalGap,int motion,boolean wet,double wear){
        return new ArcPhysics.Gap(k.voltage,k.airSwitch?physicalGap:Math.max(.001,.1*(1-motion/(double)MotionProfile.STEPS)),wet,!k.airSwitch,InsulationPhysics.condition(wear));
    }
    boolean arcing(){return channel.active();}
    double resistance(GridKind k,State s,double earthQuality,boolean groundValid,int motion,ArcPhysics.Gap gap){
        double target=k.junction()?k.resistance*.5:k.resistance;
        if(k==GridKind.FUSE)target=s.tripped()?GridProtection.OPEN_R:k.resistance;
        else if(k==GridKind.GROUND)target=groundValid?k.resistance/Math.max(.05,earthQuality):GridProtection.OPEN_R;
        else if(k.switching&&!k.pilot()){
            boolean close=s.requested()&&!s.tripped()&&!s.failed()&&motion>=MotionProfile.STEPS;
            if(wasClosed&&!close&&Math.abs(previousI)>.25)channel.strike();
            // Open-contact withstand is an upper envelope; exposed gaps can strike earlier.
            if(!close&&!s.failed()&&!channel.active()&&(Math.abs(oldV)>k.electricalClass.withstandPeak||k.airSwitch&&ArcPhysics.canStrike(oldV,gap)))channel.strike();
            if(close)channel.clear();localArc=channel.active();target=close?k.resistance:channel.resistance(gap);
            wasClosed=close;
        }
        return target;
    }
    Result advance(GridKind k,State s,double limit,double v,double i,double dt,ArcPhysics.Gap gap){
        if(!Double.isFinite(v)||!Double.isFinite(i)||!Double.isFinite(dt)||dt<=0)return new Result(s,0,false);
        previousI=i;oldV=v;
        double e=GridProtection.dissipated(v,i,dt),loss=Math.min(1e15,s.loss()+e);
        double temp=Math.max(0,Math.min(1e6,s.temperature()+e/k.thermalCapacity()-s.temperature()*dt*.03));
        double wear=s.wear(),arcJ=0,stress=s.stress(),fuseHeat=s.fuseHeat();
        boolean requested=s.requested(),tripped=s.tripped(),failed=s.failed(),latched=s.flashLatched(),flash=false;
        if(localArc){arcJ=channel.sample(v,i,dt,gap);wear=InsulationPhysics.advanceWear(wear,arcJ,k.voltage);}
        if(k.switching&&!k.pilot()&&temp>350&&!failed){failed=true;requested=false;tripped=true;}
        if(localArc&&temp>650&&!latched){latched=true;flash=true;}
        if(k==GridKind.FUSE){var fuse=ThermalFuse.advance(fuseHeat,tripped,i,k.rating,dt);fuseHeat=fuse.heat();if(fuse.blown())tripped=true;}
        if(k.protection()&&requested&&!tripped){var step=GridProtection.overload(stress,i,limit,dt);stress=step.stress();if(step.trip()){tripped=true;requested=false;}}
        return new Result(new State(requested,tripped,failed,latched,temp,stress,fuseHeat,loss,wear),arcJ,flash);
    }
    CompoundTag save(){
        var t=new CompoundTag();t.putDouble("I",previousI);t.putDouble("V",oldV);t.putBoolean("Closed",wasClosed);t.putBoolean("LocalArc",localArc);
        var a=channel.snapshot();t.putDouble("Ion",a.ion());t.putDouble("Age",a.age());t.putDouble("Quiet",a.quiet());t.putDouble("PrevI",a.previousI());t.putDouble("Energy",a.energy());t.putDouble("Unsupported",a.unsupported());t.putBoolean("Active",a.active());return t;
    }
    void load(CompoundTag t){
        try{
            double i=t.getDouble("I"),v=t.getDouble("V");if(!Double.isFinite(i)||!Double.isFinite(v))throw new IllegalArgumentException();
            var s=new ArcPhysics.Channel.Snapshot(t.getDouble("Ion"),t.getDouble("Age"),t.getDouble("Quiet"),t.getDouble("PrevI"),t.getDouble("Energy"),t.getDouble("Unsupported"),t.getBoolean("Active"));
            channel.restore(s);previousI=i;oldV=v;wasClosed=t.getBoolean("Closed");localArc=t.getBoolean("LocalArc");
        }catch(IllegalArgumentException invalid){channel.clear();previousI=oldV=0;wasClosed=localArc=false;}
    }
}
