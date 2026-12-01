package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.IElectricEntity.CircuitBuilder;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
import org.patryk3211.powergrid.electricity.sim.solver.IOuterHook;
import java.util.List;

/** Passive real diode bridge. DC output is unsmoothed; external capacitors
 * may be wired by the player. Thermal state is a game-scale lumped model. */
public final class ConverterEntity extends ElectricBlockEntity {
    private volatile boolean formed,fault;
    private volatile double heat,lossJ,load;
    private volatile Snapshot snapshot;
    private volatile int ticks;
    private List<PowerDiodeWire> diodes;
    private IElectricNode[] ac;
    private IElectricNode positive,negative;
    private record Snapshot(MeasurementWindow.Reading dc,double ac1,double ac2,double ac3,double lossW,double inputW){}
    public ConverterEntity(BlockPos p,BlockState s){super(LabRegistry.CONVERTER_ENTITY.get(),p,s);}
    ConverterKind kind(){return ((ConverterBlock)getBlockState().getBlock()).kind;}
    @Override public boolean isNoisy(){return false;}
    @Override public void buildCircuit(CircuitBuilder b){
        var k=kind();b.setTerminalCount(k.terminals());
        ac=new IElectricNode[k.ac];for(int j=0;j<k.ac;j++)ac[j]=b.terminalNode(j);
        positive=b.terminalNode(k.ac);negative=b.terminalNode(k.ac+1);
        var internal=b.addInternalNode();
        diodes=RectifierCircuit.bridge(RectifierCircuit.INDUSTRIAL_DIODE,internal,negative,ac);
        for(var d:diodes)b.add(d);
        b.add(new OutputMeter(internal,positive));
    }
    public void configure(CompoundTag t){
        if(t.getBoolean("reset")&&heat<25){fault=false;setChanged();}
    }
    private final class OutputMeter extends MonitoredResistance implements IOuterHook {
        final IElectricNode internal;final SignalSampler dc=new SignalSampler();
        double elapsed,ab2,bc2,ca2,lossEnergy;
        OutputMeter(IElectricNode a,IElectricNode b){super(GridProtection.OPEN_R,a,b);internal=a;}
        @Override public void preSolve(){
            double r=formed&&!fault?.002:GridProtection.OPEN_R;
            if(r!=getResistance())setResistance(r);
        }
        @Override public void postUpperSolve(){
            if(getNetwork()==null||!isConverged())return;
            double dt=getNetwork().getDeltaTime(),i=getNode1()==internal?current():-current();
            double v=positive.getVoltage()-negative.getVoltage();
            if(!Double.isFinite(i)||!Double.isFinite(v)||dt<=0)return;
            double losses=Math.max(0,internalPower());
            for(var d:diodes)losses+=Math.max(0,d.internalPower());
            if(!Double.isFinite(losses))return;
            lossJ=Math.min(1e15,lossJ+losses*dt);
            load=Math.max(0,Math.min(1,load+(Math.min(1,Math.abs(i)/kind().amps)-load)*Math.min(1,dt*3)));
            heat=Math.max(0,Math.min(500,heat+(losses/250-heat*(.03+.10*load))*dt));
            if(heat>=100||Math.abs(i)>kind().amps*4)fault=true;
            double ab=ac[0].getVoltage()-ac[1].getVoltage();
            double bc=ac.length==3?ac[1].getVoltage()-ac[2].getVoltage():0;
            double ca=ac.length==3?ac[2].getVoltage()-ac[0].getVoltage():0;
            elapsed+=dt;ab2+=ab*ab*dt;bc2+=bc*bc*dt;ca2+=ca*ca*dt;lossEnergy+=losses*dt;
            var s=dc.add(v,i,dt);
            if(s!=null&&elapsed>0){
                double loss=lossEnergy/elapsed;
                snapshot=new Snapshot(s.reading(),Math.sqrt(ab2/elapsed),Math.sqrt(bc2/elapsed),Math.sqrt(ca2/elapsed),loss,s.reading().activeWatts()+loss);
                elapsed=ab2=bc2=ca2=lossEnergy=0;
            }
        }
    }
    @Override public void electricalTick(){
        if(!(level instanceof ServerLevel l))return;
        var s=getBlockState();formed=((ConverterBlock)s.getBlock()).complete(l,worldPosition,s);
        if(++ticks%5==0){
            int fan=formed?(int)Math.min(3,Math.ceil(Math.max(load,Math.min(1,heat/80))*3)):0;
            if(s.getValue(ConverterBlock.FAN)!=fan||s.getValue(ConverterBlock.FAULT)!=fault)
                l.setBlock(worldPosition,s.setValue(ConverterBlock.FAN,fan).setValue(ConverterBlock.FAULT,fault),3);
        }
        if(ticks%20==0)setChanged();
    }
    @Override protected void read(CompoundTag t,boolean client){
        super.read(t,client);var n=t.getCompound("IEDConverter");fault=n.getBoolean("fault");
        double h=n.getDouble("heat"),j=n.getDouble("lossJ");heat=Double.isFinite(h)?Math.max(0,Math.min(500,h)):0;lossJ=Double.isFinite(j)?Math.max(0,j):0;
    }
    @Override protected void write(CompoundTag t,boolean client){
        super.write(t,client);var n=new CompoundTag();n.putBoolean("fault",fault);n.putDouble("heat",heat);n.putDouble("lossJ",lossJ);t.put("IEDConverter",n);
    }
    public CompoundTag panelData(){
        var t=new CompoundTag();t.putString("kind","converter");t.putString("device",kind().id);t.putBoolean("formed",formed);t.putBoolean("fault",fault);t.putDouble("heat",heat);t.putDouble("load",load);t.putDouble("rating",kind().amps);t.putDouble("lossJ",lossJ);t.putInt("phases",kind().ac);
        var s=snapshot;if(s!=null){PanelData.putReading(t,s.dc());t.putDouble("ab",s.ac1());t.putDouble("bc",s.ac2());t.putDouble("ca",s.ac3());t.putDouble("lossW",s.lossW());t.putDouble("inputW",s.inputW());}return t;
    }
}
