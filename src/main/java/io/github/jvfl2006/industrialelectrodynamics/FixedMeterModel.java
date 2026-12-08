package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.SignalSampler;
import net.minecraft.nbt.CompoundTag;
/** Fixed instrument settings persist; waveform samples do not. */
final class FixedMeterModel {
    final LabKind kind;final double resistance,value;
    final SignalSampler sampler=new SignalSampler();
    private SignalSampler.Snapshot reading;
    private final RecorderEventHistory events;
    private String eventState="PENDING";
    FixedMeterModel(LabKind kind,CompoundTag saved){
        if(!kind.meter())throw new IllegalArgumentException("not a fixed meter");
        this.kind=kind;var t=saved.getCompound("IEDDevice");
        resistance=kind.defaultResistance;value=kind.defaultValue;
        events=kind==LabKind.EXPERIMENTAL_RECORDER?new RecorderEventHistory(saved.getCompound("IEDRecorderEvents")):null;
        if(t.contains("resistance",99)&&Double.compare(t.getDouble("resistance"),resistance)!=0)
            throw new IllegalArgumentException("unexpected fixed meter burden");
    }
    void sample(double v,double i,double dt,boolean valid){
        if(!valid||!Double.isFinite(v)||!Double.isFinite(i)||!Double.isFinite(dt)||dt<=0||!Double.isFinite(v*v)||!Double.isFinite(i*i)||!Double.isFinite(v*i)){sampler.reset();reading=null;recordState("PENDING");return;}
        var next=sampler.add(v,i,dt);if(next!=null){reading=next;recordState(next.reading().rmsVolts()>value?"OVERRANGE":"ON");}
    }
    private void recordState(String state){
        if(events!=null&&!state.equals(eventState)){events.add(state);eventState=state;}
    }
    CompoundTag checkpoint(CompoundTag root){
        if(events!=null)root.put("IEDRecorderEvents",events.save());
        return root.copy();
    }
    CompoundTag panel(){
        var t=new CompoundTag();t.putString("kind",kind.id);t.putDouble("value",value);t.putDouble("resistance",resistance);t.putDouble("stored",0);
        t.putString("state",reading==null?"PENDING":"ON");
        if(events!=null){var history=events.save();t.putLong("eventCount",history.getLong("count"));t.put("events",history.getList("events",10));}
        if(kind==LabKind.EXPERIMENTAL_RECORDER&&reading!=null&&reading.reading().rmsVolts()>value){
            t.putString("state","OVERRANGE");t.putBoolean("measured",false);return t;
        }
        DeviceObservationMapper.signal(t,reading);
        if((kind==LabKind.OSCILLOSCOPE||kind==LabKind.EXPERIMENTAL_RECORDER)&&reading!=null){double[] trace=reading.trace();int[] q=new int[trace.length];for(int j=0;j<q.length;j++)q[j]=Float.floatToIntBits((float)trace[j]);t.putIntArray("trace",q);}
        return t;
    }
}
