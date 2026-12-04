package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.battery.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import net.minecraft.nbt.CompoundTag;
import org.patryk3211.powergrid.electricity.sim.AbstractElectricWire;
import org.patryk3211.powergrid.electricity.sim.ElectricalNetwork;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;

/** Detached adapters use the production MNA branches. No BlockEntity, Level or chunk reference. */
abstract class PersistentGridDevice {
    final CompoundTag saved;
    PersistentGridDevice(CompoundTag payload){saved=payload.copy();}
    abstract void bind(ElectricalNetwork network,IElectricNode a,IElectricNode b);
    abstract void unbind();
    void endTick(long tick){}
    abstract CompoundTag snapshot();
    static PersistentGridDevice create(String type,CompoundTag state){
        if(type.equals("source"))return new Source(state);
        LabKind kind=LabKind.valueOf(type);
        if(kind.resistive())return new Resistor(kind,state);
        if(kind.passive())return new Reactive(kind,state);
        if(kind==LabKind.BATTERY_TEST)return new Battery(state);
        throw new IllegalArgumentException("unsupported detached device "+type);
    }
    static double number(CompoundTag t,String k){
        if(!t.contains(k,99)||!Double.isFinite(t.getDouble(k)))throw new IllegalArgumentException("invalid "+k);
        return t.getDouble(k);
    }
    static final class Source extends PersistentGridDevice {
        final PersistentSourceModel model=new PersistentSourceModel();
        PersistentSourceCoupling wire;
        Source(CompoundTag state){
            super(state);var c=saved.getCompound("IEDSource");
            var s=new SourceSettings(c.getBoolean("Enabled"),number(c,"DC"),number(c,"RMS"),number(c,"Hz"),number(c,"Phase"),number(c,"Resistance"),number(c,"TripAmps"));
            double angle=c.contains("Angle")?number(c,"Angle"):Math.toRadians(s.phaseDegrees());
            model.restore(new PersistentSourceModel.Snapshot(s,c.getBoolean("Tripped"),angle,c.contains("DeliveredJ")?number(c,"DeliveredJ"):0,c.contains("InternalLossJ")?number(c,"InternalLossJ"):0));
        }
        void bind(ElectricalNetwork n,IElectricNode a,IElectricNode b){if(wire!=null)throw new IllegalStateException("duplicate source");wire=new PersistentSourceCoupling(model,a,b);n.addNode(wire);}
        void unbind(){if(wire!=null){wire.remove();wire=null;}}
        CompoundTag snapshot(){var c=saved.getCompound("IEDSource");var s=model.snapshot();c.putInt("ModelSchema",1);c.putBoolean("Tripped",s.tripped());c.putDouble("Angle",s.angle());c.putDouble("DeliveredJ",s.deliveredJ());c.putDouble("InternalLossJ",s.internalLossJ());saved.put("IEDSource",c);return saved.copy();}
    }
    static final class Resistor extends PersistentGridDevice {
        final PersistentResistorModel model;PersistentResistorBranch wire;
        Resistor(LabKind kind,CompoundTag state){
            super(state);var c=saved.getCompound("IEDDevice");var p=kind.resistor;model=new PersistentResistorModel(p);
            var h=ResistorPhysics.restore(number(c,"temperature"),number(c,"dissipated"),number(c,"damage"),c.getBoolean("failed"),p);
            model.restore(new PersistentResistorModel.Snapshot(number(c,"resistance"),h,c.contains("resistorSolvedSeconds")?number(c,"resistorSolvedSeconds"):0));
        }
        void bind(ElectricalNetwork n,IElectricNode a,IElectricNode b){if(wire!=null)throw new IllegalStateException("duplicate resistor");wire=new PersistentResistorBranch(model,a,b);n.addWire(wire);}
        void unbind(){if(wire!=null){wire.remove();wire=null;}}
        void endTick(long tick){model.endTick(tick);}
        CompoundTag snapshot(){var c=saved.getCompound("IEDDevice");var s=model.snapshot();var h=s.heat();c.putDouble("resistance",s.baseOhms());c.putDouble("temperature",h.celsius());c.putDouble("dissipated",h.energy());c.putDouble("damage",h.damage());c.putBoolean("failed",h.failed());c.putDouble("resistorSolvedSeconds",s.solvedSeconds());saved.put("IEDDevice",c);return saved.copy();}
    }
    static final class Reactive extends PersistentGridDevice {
        final ReactiveCompanion.Kind kind;final double value,resistance;
        ReactiveCompanion.State history;TrapezoidalReactiveWire wire;
        Reactive(LabKind k,CompoundTag state){
            super(state);kind=k==LabKind.REACTOR?ReactiveCompanion.Kind.INDUCTOR:ReactiveCompanion.Kind.CAPACITOR;
            var c=saved.getCompound("IEDDevice");value=number(c,"value");resistance=number(c,"resistance");
            if(value<1e-6||value>10||resistance<.001||resistance>1000)throw new IllegalArgumentException("reactive parameters");
            history=new ReactiveCompanion.State(number(c,"reactiveVoltage"),number(c,"reactiveCurrent"));
        }
        void bind(ElectricalNetwork n,IElectricNode a,IElectricNode b){
            if(wire!=null)throw new IllegalStateException("duplicate reactive branch");
            wire=new TrapezoidalReactiveWire(kind,value,resistance,history,a,b,kind==ReactiveCompanion.Kind.INDUCTOR);n.addWire(wire);
        }
        void unbind(){if(wire!=null){history=wire.history();wire.remove();wire=null;}}
        CompoundTag snapshot(){if(wire!=null)history=wire.history();var c=saved.getCompound("IEDDevice");c.putDouble("reactiveVoltage",history.voltage());c.putDouble("reactiveCurrent",history.current());c.putDouble("stored",kind==ReactiveCompanion.Kind.INDUCTOR?history.current():history.voltage());saved.put("IEDDevice",c);return saved.copy();}
    }
    static final class Battery extends PersistentGridDevice implements BatteryPortWire.Host {
        BatteryPortWire.Pack pack,pending;BatteryPortWire wire;double solved;
        String fault;
        Battery(CompoundTag state){
            super(state);var c=saved.getCompound("IEDBattery");
            var chemistry=BatteryChemistry.valueOf(c.getString("chemistry"));
            var h=BatteryPhysics.restore(number(c,"soc"),number(c,"soh"),number(c,"polarization"),number(c,"temperature"),number(c,"cycles"),number(c,"damage"),number(c,"heatJ"),number(c,"terminalJ"),c.getBoolean("failed"));
            pack=new BatteryPortWire.Pack(chemistry,h).withIsolation(c.getBoolean("isolated"));fault=c.getString("fault");
        }
        void bind(ElectricalNetwork n,IElectricNode a,IElectricNode b){if(wire!=null)throw new IllegalStateException("duplicate battery");wire=new BatteryPortWire(this,a,b);n.addWire(wire);}
        void unbind(){if(wire!=null){wire.remove();wire=null;}pending=null;}
        public synchronized BatteryPortWire.Pack beginBatteryStep(){return pending=pack;}
        public synchronized void cancelBatteryStep(BatteryPortWire.Pack expected){if(pending==expected)pending=null;}
        public synchronized boolean acceptBatteryStep(BatteryPortWire.Pack expected,BatteryPhysics.Step step,double v,double i){
            if(pending!=expected||pack!=expected)return false;pending=null;
            try{pack=pack.withState(BatteryPhysics.advance(pack.profile(),step,v,i,BatteryPhysics.AMBIENT));solved+=step.dt();return true;}
            catch(IllegalArgumentException ex){pack=pack.withIsolation(true);fault="NUMERICAL FAULT";return false;}
        }
        synchronized void endTick(long tick){if(pending!=null)return;pack=pack.withState(BatteryPhysics.idle(pack.profile(),pack.state(),Math.max(0,.05-solved),BatteryPhysics.AMBIENT));solved=0;}
        synchronized CompoundTag snapshot(){var c=saved.getCompound("IEDBattery");var h=pack.state();c.putDouble("soc",h.soc());c.putDouble("soh",h.soh());c.putDouble("polarization",h.polarization());c.putDouble("temperature",h.celsius());c.putDouble("cycles",h.cycles());c.putDouble("damage",h.damage());c.putDouble("heatJ",h.heatJ());c.putDouble("terminalJ",h.terminalJ());c.putBoolean("failed",h.failed());c.putBoolean("isolated",pack.isolated());c.putString("fault",fault);saved.put("IEDBattery",c);return saved.copy();}
    }
}
