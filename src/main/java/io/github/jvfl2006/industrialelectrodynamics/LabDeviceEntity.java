package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.SignalSampler;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.IElectricEntity.CircuitBuilder;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
import org.patryk3211.powergrid.electricity.sim.special.CRSeriesWire;
import org.patryk3211.powergrid.electricity.sim.special.LRSeriesWire;
import org.patryk3211.powergrid.electricity.sim.solver.IOuterHook;

public final class LabDeviceEntity extends ElectricBlockEntity {
    private record Settings(double value,double resistance){}
    private volatile Settings config;
    private volatile SignalSampler.Snapshot snapshot;
    private volatile double stored;
    private volatile boolean dirty;
    public LabDeviceEntity(BlockPos pos,BlockState state){super(LabRegistry.DEVICE_ENTITY.get(),pos,state);}
    private LabKind kind(){return ((LabDeviceBlock)getBlockState().getBlock()).kind;}
    private Settings settings(){var s=config;return s!=null?s:new Settings(kind().defaultValue,kind().defaultResistance);}
    public void configure(double value,double resistance){
        if(!kind().passive()||!Double.isFinite(value)||!Double.isFinite(resistance)
                ||value<1e-6||value>10||resistance<0.001||resistance>1000)throw new IllegalArgumentException("Invalid component settings");
        // Changing component parameters is a laboratory setup action, not an energy-conserving switch.
        config=new Settings(value,resistance);snapshot=null;setChanged();
    }
    @Override public void buildCircuit(CircuitBuilder b){
        b.setTerminalCount(2);var a=b.terminalNode(0);var z=b.terminalNode(1);var s=settings();
        switch(kind()){
            case CAPACITOR -> {var w=new Capacitor(s,a,z);w.setVoltage((float)stored);b.add(w);}
            case REACTOR -> {var w=new Reactor(s,a,z);w.setCurrent((float)stored);b.add(w);}
            default -> b.add(new Meter(s.resistance(),a,z));
        }
    }
    @Override public boolean isNoisy(){return false;}
    @Override public void electricalTick(){if(dirty){dirty=false;setChanged();}}
    @Override protected void read(CompoundTag t,boolean clientPacket){
        super.read(t,clientPacket);
        if(t.contains("IEDDevice")){
            var n=t.getCompound("IEDDevice");double v=n.getDouble("value"),r=n.getDouble("resistance");
            if(kind().passive()&&Double.isFinite(v)&&v>=1e-6&&v<=10&&Double.isFinite(r)&&r>=0.001&&r<=1000)config=new Settings(v,r);
            double e=n.getDouble("stored");stored=Double.isFinite(e)?e:0;
        }
    }
    @Override protected void write(CompoundTag t,boolean clientPacket){
        super.write(t,clientPacket);var s=settings();var n=new CompoundTag();
        n.putDouble("value",s.value());n.putDouble("resistance",s.resistance());n.putDouble("stored",stored);t.put("IEDDevice",n);
    }
    public CompoundTag panelData(){
        var t=new CompoundTag();var s=settings();var k=kind();
        t.putString("kind",k.id);t.putDouble("value",s.value());t.putDouble("resistance",s.resistance());
        t.putDouble("stored",stored);
        if(k.passive())t.putDouble("energy",0.5*s.value()*stored*stored);
        var m=snapshot;
        t.putString("state",m==null?"PENDING":"ON");
        if(m!=null){
            PanelData.putReading(t,m.reading());t.putDouble("dt",m.dt());
            t.putDouble("frequency",m.frequency());t.putDouble("instantV",m.instantaneousV());t.putDouble("instantI",m.instantaneousI());
            if(k==LabKind.OSCILLOSCOPE){double[] trace=m.trace();int[] q=new int[trace.length];
                for(int j=0;j<q.length;j++)q[j]=Float.floatToIntBits((float)trace[j]);t.putIntArray("trace",q);}
        }
        return t;
    }
    private void sample(SignalSampler sampler,double v,double i,double dt){
        var result=sampler.add(v,i,dt);if(result!=null)snapshot=result;
    }
    private final class Meter extends ElectricWire implements IOuterHook {
        final SignalSampler sampler=new SignalSampler();
        Meter(double r,IElectricNode a,IElectricNode b){super(r,a,b);}
        @Override public void postUpperSolve(){
            if(getNetwork()!=null&&isConverged())sample(sampler,potentialDifference(),current(),getNetwork().getDeltaTime());
        }
    }
    private final class Capacitor extends CRSeriesWire {
        Settings last; SignalSampler sampler=new SignalSampler();
        Capacitor(Settings s,IElectricNode a,IElectricNode b){super(s.value(),s.resistance(),a,b);last=s;}
        @Override public void preSolve(){var s=settings();if(last!=s&&!last.equals(s)){setCR(s.value(),s.resistance());last=s;sampler=new SignalSampler();snapshot=null;}}
        @Override public void postUpperSolve(){super.postUpperSolve();if(getNetwork()!=null&&isConverged()){
            double v=capacitorVoltage();if(Double.isFinite(v)){stored=v;dirty=true;}
            sample(sampler,potentialDifference(),current(),getNetwork().getDeltaTime());}}
    }
    private final class Reactor extends LRSeriesWire {
        Settings last; SignalSampler sampler=new SignalSampler();
        Reactor(Settings s,IElectricNode a,IElectricNode b){super(s.value(),s.resistance(),a,b);last=s;}
        @Override public void preSolve(){var s=settings();if(last!=s&&!last.equals(s)){setLR(s.value(),s.resistance());last=s;sampler=new SignalSampler();snapshot=null;}}
        @Override public void postUpperSolve(){double i=current();super.postUpperSolve();if(getNetwork()!=null&&isConverged()){
            if(Double.isFinite(i)){stored=i;dirty=true;}
            sample(sampler,potentialDifference(),i,getNetwork().getDeltaTime());}}
    }
}
