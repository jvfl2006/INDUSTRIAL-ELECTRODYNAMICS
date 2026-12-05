package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.DM300Math;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import net.minecraft.nbt.CompoundTag;
import java.util.*;

/** Nonpersistent session, bound to exactly one native island. */
final class EmbeddedDM300Session implements AutoCloseable {
    record Spec(DM300Mode mode,EmbeddedPermanentGrid.Terminal red,EmbeddedPermanentGrid.Terminal black,UUID clamp,boolean reverse,double tp,double tc){
        Spec{
            Objects.requireNonNull(mode);
            if(mode==DM300Mode.OFF||!mode.supported()||mode.probes!=(red!=null&&black!=null)||(!mode.probes&&(red!=null||black!=null))||mode.clamp!=(clamp!=null)
                ||!Double.isFinite(tp)||tp<=0||tp>1e6||!Double.isFinite(tc)||tc<=0||tc>1e6)
                throw new IllegalArgumentException("invalid DM300 selection");
            if((mode.activeTest()||mode.shunt())&&Objects.equals(red,black))throw new IllegalArgumentException("distinct test terminals required");
        }
    }
    final Spec spec;final ElectricalNetwork network;final IElectricNode red,black,clampNode;
    final AbstractElectricWire clamp;final EmbeddedDM300Probe.Branch probe;
    private DM300Math math;private DM300Math.Reading reading;
    private long sampleTick=Long.MIN_VALUE,sequence;private boolean closed,hasSamples;
    EmbeddedDM300Session(Spec spec,ElectricalNetwork network,IElectricNode red,IElectricNode black,AbstractElectricWire clamp,IElectricNode clampNode){
        this.spec=spec;this.network=network;this.red=red;this.black=black;this.clamp=clamp;this.clampNode=clampNode;
        if(spec.mode.probes&&(red==null||black==null||red.getNetwork()!=network||black.getNetwork()!=network)
            ||spec.mode.clamp&&(clamp==null||clampNode==null||clampNode.getNetwork()!=network))throw new IllegalArgumentException("invalid meter ownership");
        probe=red!=null&&red!=black?new EmbeddedDM300Probe.Branch(red,black,spec.mode):null;
        if(probe!=null){network.addWire(probe);network.setDirty();}
        reset();
    }
    private void reset(){math=new DM300Math(spec.mode.spectralHarmonics(),spec.mode==DM300Mode.DUTY);reading=null;sampleTick=Long.MIN_VALUE;sequence=0;hasSamples=false;}
    void sample(long tick){
        if(closed||spec.mode.activeTest())return;
        if(!network.isConverged()||red!=null&&(red.getNetwork()!=network||black.getNetwork()!=network)||clamp!=null&&(clampNode.getNetwork()!=network||!clamp.isConverged())){
            if(hasSamples)reset();return;
        }
        if(probe!=null&&probe.failed()||spec.mode.shunt()&&!probe.ready()){if(hasSamples)reset();return;}
        double v=red==null?0:red.getVoltage()-black.getVoltage();
        double i=spec.mode.shunt()?probe.amps():clamp==null?0:clamp.current()*(clamp.getNode2()==clampNode?-1:1)*(spec.reverse?-1:1);
        double dt=network.getDeltaTime();
        if(!Double.isFinite(v)||!Double.isFinite(i)||!Double.isFinite(dt)||dt<=0||dt>.25||!Double.isFinite(v*v)||!Double.isFinite(i*i)||!Double.isFinite(v*i)){if(hasSamples)reset();return;}
        hasSamples=true;var r=math.add(v,i,dt);if(r!=null){reading=r;sampleTick=tick;sequence++;}
    }
    CompoundTag read(long tick){
        var mode=spec.mode;
        if(closed)return DM300Readout.status(mode,"DISCONNECTED");
        if(probe!=null&&probe.failed())return DM300Readout.status(mode,probe.fault());
        if(mode.activeTest()){
            var test=probe.result();
            var out=DM300Readout.active(mode,test.status(),test.value(),test.volts(),test.amps(),test.hz());out.putLong("sample",test.timestamp());return out;
        }
        var r=reading;
        if(r==null||tick<sampleTick||tick-sampleTick>30)return DM300Readout.status(mode,"SAMPLING");
        var out=DM300Readout.status(mode,"LIVE");DM300Readout.passive(out,mode,r,spec.tp,spec.tc);out.putLong("sample",sequence);out.putLong("tick",sampleTick);return out;
    }
    @Override public void close(){if(closed)return;closed=true;if(probe!=null&&probe.getNetwork()!=null){probe.remove();network.setDirty();}reset();}
}
