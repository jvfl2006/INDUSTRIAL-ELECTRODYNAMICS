package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.ReactiveCompanion.Kind;
import io.github.jvfl2006.industrialelectrodynamics.physics.ReactiveCompanion.State;
import net.minecraft.nbt.CompoundTag;
import org.patryk3211.powergrid.electricity.base.IElectricEntity.CircuitBuilder;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
/** Same coupled winding circuit in both chunk ownership modes. */
final class TransformerCircuitModel{
    volatile SignalSampler.Snapshot primaryReading,secondaryReading;
    volatile double magEnergy;
    private boolean damp;
    private TrapezoidalReactiveWire primaryPort,secondaryPort,magPort;
    private CompoundTag pending=new CompoundTag();private boolean pendingRestore;
    private State history(String name){return ReactiveCompanion.initialState(new State(pending.getDouble(name+"V"),pending.getDouble(name+"I")));}
    void read(CompoundTag tag){pending=tag.copy();pendingRestore=true;}
    void clear(){pending=new CompoundTag();pendingRestore=true;}
    CompoundTag state(){
        var t=pending.copy();
        if(primaryPort!=null&&!pendingRestore){put(t,"p",primaryPort.history());put(t,"s",secondaryPort.history());put(t,"m",magPort.history());}
        return t;
    }
    private static void put(CompoundTag t,String k,State s){t.putDouble(k+"V",s.voltage());t.putDouble(k+"I",s.current());}
    void build(CircuitBuilder b,TransformerDesign d,boolean damp){build(new PowerGridCircuitAccess(b),d,damp);}
    void build(io.github.jvfl2006.industrialelectrodynamics.api.CircuitConstruction<org.patryk3211.powergrid.electricity.sim.node.IElectricNode,org.patryk3211.powergrid.electricity.sim.AbstractElectricWire,org.patryk3211.powergrid.electricity.sim.node.INode> b,TransformerDesign d,boolean damp){
        if(!pendingRestore)pending=state();b.setTerminalCount(4);primaryReading=secondaryReading=null;magEnergy=0;primaryPort=secondaryPort=magPort=null;if(d==null)return;this.damp=damp;
        var p1=b.terminalNode(0);var p2=b.terminalNode(1);var s1=b.terminalNode(2);var s2=b.terminalNode(3);
        var pi=b.addInternalNode();var si=b.addInternalNode();
        primaryPort=new Port(d.primaryLeakage(),d.primaryR(),p1,pi,p1,p2,true,history("p"));b.addWire(primaryPort);
        secondaryPort=new Port(d.secondaryLeakage(),d.secondaryR(),s1,si,s1,s2,false,history("s"));b.addWire(secondaryPort);
        // A finite magnetizing branch makes steady DC transformation vanish in the linear limit.
        magPort=new TrapezoidalReactiveWire(Kind.INDUCTOR,d.magnetizing(),.001,history("m"),pi,p2,damp){
            @Override protected void onSolved(double v,double i,double dt,State s){magEnergy=ReactiveCompanion.energy(Kind.INDUCTOR,d.magnetizing(),s);}
        };b.addWire(magPort);magEnergy=ReactiveCompanion.energy(Kind.INDUCTOR,d.magnetizing(),magPort.history());pending=new CompoundTag();pendingRestore=false;
        // Power Grid's passive MNA transformer coupling transfers load current to the primary.
        b.couple((float)d.ratio(),.001f,pi,p2,si,s2);
    }
    private final class Port extends TrapezoidalReactiveWire {
        private final IElectricNode pos,neg;private final boolean primary;
        private SignalSampler sampler=new SignalSampler();
        Port(double l,double r,IElectricNode a,IElectricNode b,IElectricNode pos,IElectricNode neg,boolean primary,State initial){
            super(Kind.INDUCTOR,l,r,initial,a,b,damp);this.pos=pos;this.neg=neg;this.primary=primary;
        }
        @Override protected void onSolved(double v,double i,double dt,State s){
            double oriented=getNode1()==pos?i:-i;
            var snap=sampler.add(pos.getVoltage()-neg.getVoltage(),primary?oriented:-oriented,dt);
            if(snap!=null){if(primary)primaryReading=snap;else secondaryReading=snap;}
        }
        @Override protected void onInvalid(){sampler=new SignalSampler();if(primary)primaryReading=null;else secondaryReading=null;}
    }

}
