package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.SignalSampler;
import net.minecraft.nbt.CompoundTag;
/** Fixed instrument settings persist; waveform samples do not. */
final class FixedMeterModel {
    final LabKind kind;final double resistance,value;
    final SignalSampler sampler=new SignalSampler();
    private SignalSampler.Snapshot reading;
    FixedMeterModel(LabKind kind,CompoundTag saved){
        if(!kind.meter())throw new IllegalArgumentException("not a fixed meter");
        this.kind=kind;var t=saved.getCompound("IEDDevice");
        resistance=kind.defaultResistance;value=kind.defaultValue;
        if(t.contains("resistance",99)&&Double.compare(t.getDouble("resistance"),resistance)!=0)
            throw new IllegalArgumentException("unexpected fixed meter burden");
    }
    void sample(double v,double i,double dt,boolean valid){
        if(!valid||!Double.isFinite(v)||!Double.isFinite(i)||!Double.isFinite(dt)||dt<=0||!Double.isFinite(v*v)||!Double.isFinite(i*i)||!Double.isFinite(v*i)){sampler.reset();reading=null;return;}
        var next=sampler.add(v,i,dt);if(next!=null)reading=next;
    }
    CompoundTag panel(){
        var t=new CompoundTag();t.putString("kind",kind.id);t.putDouble("value",value);t.putDouble("resistance",resistance);t.putDouble("stored",0);
        t.putString("state",reading==null?"PENDING":"ON");
        if(kind==LabKind.EXPERIMENTAL_RECORDER&&reading!=null&&reading.reading().rmsVolts()>value){
            t.putString("state","OVERRANGE");t.putBoolean("measured",false);return t;
        }
        DeviceObservationMapper.signal(t,reading);
        if((kind==LabKind.OSCILLOSCOPE||kind==LabKind.EXPERIMENTAL_RECORDER)&&reading!=null){double[] trace=reading.trace();int[] q=new int[trace.length];for(int j=0;j<q.length;j++)q[j]=Float.floatToIntBits((float)trace[j]);t.putIntArray("trace",q);}
        return t;
    }
}
