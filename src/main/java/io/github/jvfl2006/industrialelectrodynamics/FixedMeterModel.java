package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.SignalSampler;
import net.minecraft.nbt.CompoundTag;
/** Fixed instrument settings persist; waveform samples do not. */
final class FixedMeterModel {
    final LabKind kind;double resistance;final double value;
    private boolean highVoltage;
    final SignalSampler sampler=new SignalSampler();
    private SignalSampler.Snapshot reading;
    private final RecorderEventHistory events;
    private final QualityWindowHistory quality;
    private String eventState="PENDING";
    FixedMeterModel(LabKind kind,CompoundTag saved){
        if(!kind.meter())throw new IllegalArgumentException("not a fixed meter");
        this.kind=kind;var t=saved.getCompound("IEDDevice");
        highVoltage=kind==LabKind.MULTIMETER&&saved.getBoolean("IEDMeterHighVoltage");resistance=highVoltage?1e12:kind.defaultResistance;value=kind.defaultValue;
        events=kind.recorder()?new RecorderEventHistory(saved.getCompound("IEDRecorderEvents")):null;
        quality=kind==LabKind.QUALITY_RECORDER?new QualityWindowHistory(saved.getCompound("IEDQualityHistory")):null;
        if(t.contains("resistance",99)&&Double.compare(t.getDouble("resistance"),kind.defaultResistance)!=0)
            throw new IllegalArgumentException("unexpected fixed meter burden");
    }
    void configureRange(boolean high){
        if(kind!=LabKind.MULTIMETER)throw new IllegalArgumentException("unsupported meter range");
        highVoltage=high;resistance=high?1e12:kind.defaultResistance;sampler.reset();reading=null;
    }
    void sample(double v,double i,double dt,boolean valid){
        if(!valid||!Double.isFinite(v)||!Double.isFinite(i)||!Double.isFinite(dt)||dt<=0||!Double.isFinite(v*v)||!Double.isFinite(i*i)||!Double.isFinite(v*i)){sampler.reset();reading=null;recordState("PENDING");return;}
        var next=sampler.add(v,i,dt);if(next!=null){
            reading=next;boolean over=kind.recorder()&&next.reading().rmsVolts()>value;
            recordState(over?"OVERRANGE":"ON");
            if(quality!=null&&!over)quality.add(next.reading().rmsVolts(),next.frequency());
        }
    }
    private void recordState(String state){
        if(events!=null&&!state.equals(eventState)){events.add(state);eventState=state;}
    }
    CompoundTag checkpoint(CompoundTag root){
        if(kind==LabKind.MULTIMETER)root.putBoolean("IEDMeterHighVoltage",highVoltage);
        if(events!=null)root.put("IEDRecorderEvents",events.save());
        if(quality!=null)root.put("IEDQualityHistory",quality.save());
        return root.copy();
    }
    CompoundTag panel(){
        var t=new CompoundTag();t.putString("kind",kind.id);t.putDouble("value",value);t.putDouble("resistance",resistance);t.putDouble("stored",0);
        t.putString("state",reading==null?"PENDING":"ON");
        if(kind==LabKind.MULTIMETER){double range=highVoltage?1e7:1000;t.putBoolean("highVoltage",highVoltage);t.putDouble("rangeRms",range);if(reading!=null&&reading.reading().rmsVolts()>range){t.putString("state","OVERRANGE");t.putBoolean("rangeExceeded",true);}}
        if(events!=null){var history=events.save();t.putLong("eventCount",history.getLong("count"));t.put("events",history.getList("events",10));}
        if(quality!=null)t.put("qualityHistory",quality.save());
        if(kind.recorder()&&reading!=null&&reading.reading().rmsVolts()>value){
            t.putString("state","OVERRANGE");t.putBoolean("measured",false);return t;
        }
        DeviceObservationMapper.signal(t,reading);
        if((kind==LabKind.OSCILLOSCOPE||kind.recorder())&&reading!=null){double[] trace=reading.trace();int[] q=new int[trace.length];for(int j=0;j<q.length;j++)q[j]=Float.floatToIntBits((float)trace[j]);t.putIntArray("trace",q);}
        return t;
    }
}
