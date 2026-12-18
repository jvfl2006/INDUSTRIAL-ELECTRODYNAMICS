package io.github.jvfl2006.industrialelectrodynamics;

// Embedded backend port of PersistentGridDevice; physics and callbacks unchanged.

import io.github.jvfl2006.industrialelectrodynamics.battery.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import net.minecraft.nbt.CompoundTag;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.AbstractElectricWire;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.ElectricalNetwork;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IElectricNode;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.INode;
import java.util.*;

/** Detached adapters use the production MNA branches. No BlockEntity, Level or chunk reference. */
abstract class EmbeddedPersistentGridDevice {
    final CompoundTag saved;
    EmbeddedPersistentGridDevice(CompoundTag payload){saved=payload.copy();}
    abstract void bind(ElectricalNetwork network,IElectricNode a,IElectricNode b);
    void bind(ElectricalNetwork network,IElectricNode[] nodes){if(nodes.length!=2)throw new IllegalArgumentException("two-terminal device");requireOwned(network,nodes);bind(network,nodes[0],nodes[1]);}
    static void requireOwned(ElectricalNetwork n,IElectricNode[] nodes){
        Objects.requireNonNull(n);var seen=Collections.newSetFromMap(new IdentityHashMap<IElectricNode,Boolean>());
        for(var node:nodes)if(node==null||node.getNetwork()!=n||!seen.add(node))throw new IllegalArgumentException("invalid terminal ownership");
    }
    abstract void unbind();
    void endTick(long tick){}
    int requiredSubsteps(){return 1;}
    abstract CompoundTag snapshot();
    /** Optional live read-only projection. Never invoke the mutating checkpoint writer for API reads. */
    CompoundTag apiPanel(){return null;}
    void configurePanel(CompoundTag t){throw new IllegalArgumentException("unsupported native device configuration");}
    CompoundTag livePanel(boolean wired){return apiPanel();}
    static int terminals(String type){if(type.startsWith("dc_dc:"))return 4;if(type.equals(UrbanDistributionBoard.TYPE))return UrbanDistributionBoard.PORTS;if(type.startsWith("urban_transformer:"))return UrbanPoleTransformer.Rating.valueOf(type.substring(18)).ports();if(type.startsWith("hvdc:"))return 5;if(EmbeddedGeneratorDevices.supports(type))return EmbeddedGeneratorDevices.terminals(type);if(type.equals(NativeCableJunction.TYPE))return 1;if(type.equals("supervisor"))return 32;if(type.equals("lead_charger")||type.startsWith("cell_charger:"))return 4;if(type.startsWith("phase:"))return PhaseKind.valueOf(type.substring(6)).count;if(type.startsWith("transformer:"))return 4;if(type.startsWith("grid:"))return GridKind.valueOf(type.substring(5)).terminals;if(type.startsWith("converter:"))return ConverterKind.valueOf(type.substring(10)).terminals();if(type.startsWith("protection:"))return ProtectionKind.valueOf(type.substring(11)).terminals();return 2;}
    /** Builder-based multi-terminal adapters share the same native circuit constructor as loaded views. */
    abstract static class Built extends EmbeddedPersistentGridDevice {
        private EmbeddedCircuitAccess circuit;
        Built(CompoundTag state){super(state);}
        abstract void build(EmbeddedCircuitAccess builder);
        @Override final void bind(ElectricalNetwork n,IElectricNode a,IElectricNode b){throw new UnsupportedOperationException("use terminal array");}
        @Override final void bind(ElectricalNetwork n,IElectricNode[] nodes){
            if(circuit!=null)throw new IllegalStateException("duplicate circuit");
            requireOwned(n,nodes);
            var next=new EmbeddedCircuitAccess(Arrays.asList(nodes));
            build(next);next.attach(n);circuit=next;
        }
        @Override final void unbind(){
            if(circuit!=null){circuit.detach();circuit=null;}
        }
    }
    static EmbeddedPersistentGridDevice create(String type,CompoundTag state){
        if(type.startsWith("dc_dc:"))return new EmbeddedDcDcConverter(DcDcControl.Rating.valueOf(type.substring(6)),state);
        if(type.equals(UrbanEnergyBridge.TYPE))return new UrbanEnergyBridge.Model(state);
        if(type.equals(UrbanDistributionBoard.TYPE))return new UrbanDistributionBoard.Model(state);
        if(type.startsWith("urban_transformer:"))return new UrbanPoleTransformer.Model(UrbanPoleTransformer.Rating.valueOf(type.substring(18)),state);
        if(EmbeddedGeneratorDevices.supports(type))return EmbeddedGeneratorDevices.create(type,state);
        if(type.equals(NativeCableJunction.TYPE)){
            NativeCableJunction.point(state);
            return new EmbeddedPersistentGridDevice(state){
                void bind(ElectricalNetwork n,IElectricNode a,IElectricNode b){throw new UnsupportedOperationException("single junction terminal");}
                @Override void bind(ElectricalNetwork n,IElectricNode[] nodes){if(nodes.length!=1)throw new IllegalArgumentException("junction terminal count");requireOwned(n,nodes);}
                void unbind(){}
                CompoundTag snapshot(){return saved.copy();}
                CompoundTag apiPanel(){var tag=new CompoundTag();tag.putString("kind","cable_junction");return tag;}
            };
        }
        if(type.equals("source"))return new Source(state);
        if(type.equals("tesla"))return new EmbeddedTeslaDevice(state);
        if(type.startsWith("hvdc:"))return new EmbeddedHvdcConverter(HvdcRating.valueOf(type.substring(5)),state);
        if(type.equals("supervisor"))return new EmbeddedSupervisorDevice(state);
        if(type.equals("coil:primary")||type.equals("coil:secondary"))return new Built(state){void build(EmbeddedCircuitAccess b){b.setTerminalCount(2);b.connect(GridProtection.OPEN_R,b.terminalNode(0),b.terminalNode(1));}CompoundTag snapshot(){return saved.copy();}CompoundTag apiPanel(){var t=new CompoundTag();t.putString("kind","coil");return t;}};
        if(type.equals("conductor:busbar")||type.equals("conductor:bushing"))return new Built(state){
            final double resistance=type.equals("conductor:bushing")?.0004:.00015;
            final SignalSampler sampler=new SignalSampler(true);SignalSampler.Snapshot reading;
            void build(EmbeddedCircuitAccess b){
                b.setTerminalCount(2);
                class Branch extends EmbeddedMonitoredResistance implements io.github.jvfl2006.industrialelectrodynamics.solverlab.IOuterHook{
                    Branch(){super(resistance,b.terminalNode(0),b.terminalNode(1));}
                    public void postUpperSolve(){if(getNetwork()!=null&&isConverged()){var r=sampler.add(potentialDifference(),current(),getNetwork().getDeltaTime());if(r!=null)reading=r;}else{sampler.reset();reading=null;}}
                }
                b.addWire(new Branch());
            }
            CompoundTag apiPanel(){var t=new CompoundTag();t.putString("kind","conductor");t.putDouble("resistance",resistance);DeviceObservationMapper.signal(t,reading);return t;}
            CompoundTag snapshot(){return saved.copy();}
        };
        if(type.startsWith("cell_charger:"))return new Built(state){
            final CellChargerModel model=new CellChargerModel(CellChargerModel.Rating.valueOf(type.substring(13)));{model.read(saved);}
            void configurePanel(CompoundTag t){model.configure(t);}
            void build(EmbeddedCircuitAccess b){EmbeddedCellChargerCircuit.build(b,model);}
            CompoundTag apiPanel(){return model.panel();}
            CompoundTag snapshot(){model.write(saved);return saved.copy();}
        };
        if(type.equals("lead_charger"))return new Built(state){
            final LeadChargerModel model=new LeadChargerModel();{model.readState(saved);}
            void configurePanel(CompoundTag t){model.configure(t);}
            void build(EmbeddedCircuitAccess b){EmbeddedLeadChargerCircuit.build(b,model);}
            CompoundTag apiPanel(){return model.panelData();}
            CompoundTag snapshot(){model.writeState(saved);return saved.copy();}
        };
        if(type.startsWith("grid:")){
            var kind=GridKind.valueOf(type.substring(5));
            return new EmbeddedPersistentGridSeriesDevice(kind,state);
        }
        if(type.startsWith("phase:"))return new Phase(PhaseKind.valueOf(type.substring(6)),state);
        if(type.startsWith("transformer:"))return new Built(state){
            final EmbeddedTransformerCircuitModel model=new EmbeddedTransformerCircuitModel();
            final boolean modular=type.equals("transformer:modular");
            final TransformerDesign design=transformerDesign(saved,modular);
            {model.read(saved.getCompound("IEDTransformer").getCompound("dynamics"));}
            CompoundTag apiPanel(){return DeviceObservationMapper.transformerValues(design,modular,model.magEnergy,model.primaryReading,model.secondaryReading);}
            CompoundTag livePanel(boolean wired){
                var t=apiPanel();var n=saved.getCompound("IEDTransformer");t.putBoolean("wired",wired);t.putString("diagnosis",design==null?"No closed magnetic path":"FORMED");
                t.putInt("p",n.getInt("p"));t.putInt("s",n.getInt("s"));if(design!=null)t.putDouble("area",design.area());t.putDouble("structureLossJ",n.getDouble("structureLossJ"));
                if(modular){t.putInt("width",n.getInt("w"));t.putInt("height",n.getInt("h"));t.putInt("pc",n.getInt("pc"));t.putInt("sc",n.getInt("sc"));}return t;
            }
            void build(EmbeddedCircuitAccess b){model.build(b,design,!modular);}
            CompoundTag snapshot(){var t=saved.getCompound("IEDTransformer");t.put("dynamics",model.state());return saved.copy();}
        };
        if(type.startsWith("converter:")&&ConverterKind.valueOf(type.substring(10)).advanced())return new EmbeddedAdvancedConverter(ConverterKind.valueOf(type.substring(10)),state);
        if(type.startsWith("converter:"))return new Built(state){
            final EmbeddedConverterModel model=new EmbeddedConverterModel(ConverterKind.valueOf(type.substring(10)));{model.readState(saved);model.formed(true);}
            void configurePanel(CompoundTag t){model.configure(t);}
            CompoundTag apiPanel(){return model.panelData();}
            void build(EmbeddedCircuitAccess b){model.buildCircuit(b);}
            void endTick(long tick){model.endTick();}
            CompoundTag snapshot(){model.writeState(saved);return saved.copy();}
        };
        if(type.equals("protection:SYNC"))return new EmbeddedSynchronizer(state);
        if(type.startsWith("protection:"))return new Built(state){
            final EmbeddedProtectionModel model=new EmbeddedProtectionModel(ProtectionKind.valueOf(type.substring(11)));{model.readState(saved);model.cabinetReady(true);}
            void configurePanel(CompoundTag t){model.configure(t);}
            CompoundTag apiPanel(){return model.panelData();}
            void build(EmbeddedCircuitAccess b){model.buildCircuit(b);}
            void endTick(long tick){model.endTick();}
            CompoundTag snapshot(){model.writeState(saved);return saved.copy();}
        };
        LabKind kind=LabKind.valueOf(type);
        if(kind.resistive())return new Resistor(kind,state);
        if(kind.passive())return new Reactive(kind,state);
        if(kind.cellBattery())return new EmbeddedCellPackDevice(kind.cellChemistry(),kind.cellEnclosure(),state);
        if(kind.battery())return new Battery(kind,state);
        if(kind.meter())return new Built(state){
            final FixedMeterModel meter=new FixedMeterModel(kind,saved);
            EmbeddedMonitoredResistance port;
            void build(EmbeddedCircuitAccess b){
                
                b.setTerminalCount(2);
                class Port extends EmbeddedMonitoredResistance implements io.github.jvfl2006.industrialelectrodynamics.solverlab.IOuterHook{
                    Port(){super(meter.resistance,b.terminalNode(0),b.terminalNode(1));}
                    public void postUpperSolve(){if(getNetwork()!=null)meter.sample(potentialDifference(),current(),getNetwork().getDeltaTime(),isConverged());}
                }
                port=new Port();b.addWire(port);
            }
            void configurePanel(CompoundTag t){if(!t.contains("highVoltage",1))throw new IllegalArgumentException("missing meter range");meter.configureRange(t.getBoolean("highVoltage"));if(port!=null)port.setResistance(meter.resistance);}
            CompoundTag apiPanel(){return meter.panel();}
            CompoundTag snapshot(){return meter.checkpoint(saved);}
        };
        throw new IllegalArgumentException("unsupported detached device "+type);
    }
    static TransformerDesign transformerDesign(CompoundTag state,boolean modular){
        var n=state.getCompound("IEDTransformer");int p=n.getInt("p"),s=n.getInt("s");
        if(p<10||s<10||p>(modular?200:800)||s>(modular?200:800))throw new IllegalArgumentException("transformer turns");
        if(!modular)return TransformerDesign.compact(p,s);
        if(!n.getBoolean("formed"))return null;
        int w=n.getInt("w"),h=n.getInt("h"),pc=n.getInt("pc"),sc=n.getInt("sc");
        if(w<3||w>32||h<3||h>32||pc<1||sc<1||pc+sc>2*(h-2))throw new IllegalArgumentException("invalid core");
        return TransformerDesign.modular(pc*p,sc*s,2*(w+h)-4);
    }
    static double number(CompoundTag t,String k){
        if(!t.contains(k,99)||!Double.isFinite(t.getDouble(k)))throw new IllegalArgumentException("invalid "+k);
        return t.getDouble(k);
    }
    static final class Phase extends Built {
        final EmbeddedPhaseModel model;
        Phase(PhaseKind kind,CompoundTag state){super(state);model=new EmbeddedPhaseModel(kind);model.readState(saved);model.cabinetReady(true);}
        CompoundTag apiPanel(){var t=model.panelData(false);t.remove("wired");return t;}
        CompoundTag livePanel(boolean wired){return model.panelData(wired);}
        void configurePanel(CompoundTag t){model.configure(t);}
        void build(EmbeddedCircuitAccess b){model.buildCircuit(b);}
        void endTick(long tick){model.endTick(tick);}
        CompoundTag snapshot(){model.writeState(saved);return saved.copy();}
    }
    static final class Source extends EmbeddedPersistentGridDevice {
        final PersistentSourceModel model=new PersistentSourceModel();
        EmbeddedPersistentSourceCoupling wire;
        private EmbeddedMonitoredResistance earth;
        double earthResistance;
        Source(CompoundTag state){
            super(state);var c=saved.getCompound("IEDSource");
            earthResistance=SourceEarthReference.resistance(!c.contains("EarthReference")||c.getBoolean("EarthReference"),SourceEarthReference.quality(c));
            var s=new SourceSettings(c.getBoolean("Enabled"),number(c,"DC"),number(c,"RMS"),number(c,"Hz"),number(c,"Phase"),number(c,"Resistance"),number(c,"TripAmps"));
            double angle=c.contains("Angle")?number(c,"Angle"):Math.toRadians(s.phaseDegrees());
            model.restore(new PersistentSourceModel.Snapshot(s,c.getBoolean("Tripped"),angle,c.contains("DeliveredJ")?number(c,"DeliveredJ"):0,c.contains("InternalLossJ")?number(c,"InternalLossJ"):0));
        }
        void bind(ElectricalNetwork n,IElectricNode a,IElectricNode b){
            if(wire!=null||earth!=null)throw new IllegalStateException("duplicate source");
            try{
                wire=new EmbeddedPersistentSourceCoupling(model,a,b);n.addNode(wire);
                earth=new EmbeddedMonitoredResistance(earthResistance,b,null){};n.addWire(earth);
            }catch(RuntimeException ex){unbind();throw ex;}
        }
        void earthSample(double quality){
            var c=saved.getCompound("IEDSource");
            earthResistance=SourceEarthReference.resistance(!c.contains("EarthReference")||c.getBoolean("EarthReference"),quality);
            c.putDouble("EarthQuality",quality);
            if(earth!=null&&earth.getResistance()!=earthResistance)earth.setResistance(earthResistance);
        }
        void unbind(){
            if(earth!=null){if(earth.getNetwork()!=null)earth.remove();earth=null;}
            if(wire!=null){if(wire.getNetwork()!=null)wire.remove();wire=null;}
        }
        CompoundTag snapshot(){var c=saved.getCompound("IEDSource");var s=model.snapshot();var settings=s.settings();c.putBoolean("Enabled",settings.enabled());c.putDouble("DC",settings.dc());c.putDouble("RMS",settings.rms());c.putDouble("Hz",settings.hz());c.putDouble("Phase",settings.phaseDegrees());c.putDouble("Resistance",settings.resistance());c.putDouble("TripAmps",settings.tripAmps());c.putInt("ModelSchema",1);c.putBoolean("Tripped",s.tripped());c.putDouble("Angle",s.angle());c.putDouble("DeliveredJ",s.deliveredJ());c.putDouble("InternalLossJ",s.internalLossJ());saved.put("IEDSource",c);return saved.copy();}
    }
    static final class Resistor extends EmbeddedPersistentGridDevice {
        final PersistentResistorModel model;EmbeddedPersistentResistorBranch wire;
        Resistor(LabKind kind,CompoundTag state){
            super(state);var c=saved.getCompound("IEDDevice");var p=kind.resistor;model=new PersistentResistorModel(p);
            var h=ResistorPhysics.restore(number(c,"temperature"),number(c,"dissipated"),number(c,"damage"),c.getBoolean("failed"),p);
            model.restore(new PersistentResistorModel.Snapshot(UrbanLighting.migrateResistance(kind,number(c,"resistance")),h,c.contains("resistorSolvedSeconds")?number(c,"resistorSolvedSeconds"):0));
        }
        void bind(ElectricalNetwork n,IElectricNode a,IElectricNode b){if(wire!=null)throw new IllegalStateException("duplicate resistor");wire=new EmbeddedPersistentResistorBranch(model,a,b);n.addWire(wire);}
        void unbind(){if(wire!=null){wire.remove();wire=null;}}
        void endTick(long tick){model.endTick(tick);}
        CompoundTag apiPanel(){
            synchronized(model){
                var s=model.snapshot();var h=s.heat();var t=new CompoundTag();t.putString("kind","resistor");
                t.putDouble("resistance",s.baseOhms());t.putDouble("temperature",h.celsius());t.putDouble("energy",h.energy());
                t.putDouble("damage",h.damage());t.putBoolean("failed",h.failed());
                DeviceObservationMapper.signal(t,model.reading());return t;
            }
        }
        CompoundTag snapshot(){var c=saved.getCompound("IEDDevice");var s=model.snapshot();var h=s.heat();c.putDouble("resistance",s.baseOhms());c.putDouble("temperature",h.celsius());c.putDouble("dissipated",h.energy());c.putDouble("damage",h.damage());c.putBoolean("failed",h.failed());c.putDouble("resistorSolvedSeconds",s.solvedSeconds());saved.put("IEDDevice",c);return saved.copy();}
    }
    static final class Reactive extends EmbeddedPersistentGridDevice {
        final ReactiveCompanion.Kind kind;double value,resistance;
        ReactiveCompanion.State history;EmbeddedTrapezoidalReactiveWire wire;
        final io.github.jvfl2006.industrialelectrodynamics.physics.SignalSampler sampler=new io.github.jvfl2006.industrialelectrodynamics.physics.SignalSampler();
        io.github.jvfl2006.industrialelectrodynamics.physics.SignalSampler.Snapshot reading;
        Reactive(LabKind k,CompoundTag state){
            super(state);kind=k==LabKind.REACTOR?ReactiveCompanion.Kind.INDUCTOR:ReactiveCompanion.Kind.CAPACITOR;
            var c=saved.getCompound("IEDDevice");value=number(c,"value");resistance=number(c,"resistance");
            if(value<1e-6||value>10||resistance<.001||resistance>1000)throw new IllegalArgumentException("reactive parameters");
            history=new ReactiveCompanion.State(number(c,"reactiveVoltage"),number(c,"reactiveCurrent"));
        }
        void bind(ElectricalNetwork n,IElectricNode a,IElectricNode b){
            if(wire!=null)throw new IllegalStateException("duplicate reactive branch");
            wire=new EmbeddedTrapezoidalReactiveWire(kind,value,resistance,history,a,b,kind==ReactiveCompanion.Kind.INDUCTOR){
                @Override protected void onSolved(double v,double i,double dt,ReactiveCompanion.State state){var next=sampler.add(v,i,dt);if(next!=null)reading=next;}
                @Override protected void onInvalid(){sampler.reset();reading=null;}
            };n.addWire(wire);
        }
        void unbind(){if(wire!=null){history=wire.history();wire.remove();wire=null;}sampler.reset();reading=null;}
        void configure(double nextValue,double nextResistance){
            if(!Double.isFinite(nextValue)||!Double.isFinite(nextResistance)||nextValue<1e-6||nextValue>10||nextResistance<.001||nextResistance>1000)throw new IllegalArgumentException("Invalid component settings");
            if(value==nextValue&&resistance==nextResistance)return;
            if(wire!=null){wire.configureBranch(nextValue,nextResistance);history=wire.history();}
            else history=kind==ReactiveCompanion.Kind.INDUCTOR?new ReactiveCompanion.State(0,history.current()):new ReactiveCompanion.State(history.voltage(),0);
            value=nextValue;resistance=nextResistance;sampler.reset();reading=null;
        }
        CompoundTag apiPanel(){
            var h=wire==null?history:wire.history();var t=new CompoundTag();
            t.putString("kind",kind==ReactiveCompanion.Kind.INDUCTOR?"reactor":"capacitor");
            t.putDouble("value",value);t.putDouble("resistance",resistance);
            t.putDouble("reactiveVoltage",h.voltage());t.putDouble("reactiveCurrent",h.current());
            t.putDouble("stored",kind==ReactiveCompanion.Kind.INDUCTOR?h.current():h.voltage());
            t.putDouble("energy",ReactiveCompanion.energy(kind,value,h));t.putString("state",reading==null?"PENDING":"ON");
            DeviceObservationMapper.signal(t,reading);return t;
        }
        CompoundTag snapshot(){if(wire!=null)history=wire.history();var c=saved.getCompound("IEDDevice");c.putDouble("value",value);c.putDouble("resistance",resistance);c.putDouble("reactiveVoltage",history.voltage());c.putDouble("reactiveCurrent",history.current());c.putDouble("stored",kind==ReactiveCompanion.Kind.INDUCTOR?history.current():history.voltage());saved.put("IEDDevice",c);return saved.copy();}
    }
    static final class Battery extends EmbeddedPersistentGridDevice implements EmbeddedBatteryPortWire.Host {
        EmbeddedBatteryPortWire.Pack pack,pending;EmbeddedBatteryPortWire wire;double solved;
        String fault;final LabKind kind;private double voltage,current,dt;private boolean measured;
        Battery(LabKind kind,CompoundTag state){
            super(state);this.kind=kind;var c=saved.getCompound("IEDBattery");
            var chemistry=BatteryChemistry.valueOf(c.getString("chemistry"));
            var h=BatteryPhysics.restore(number(c,"soc"),number(c,"soh"),number(c,"polarization"),number(c,"temperature"),number(c,"cycles"),number(c,"damage"),number(c,"heatJ"),number(c,"terminalJ"),c.getBoolean("failed"));
            if(kind.leadBattery()&&c.contains("design",10)&&!c.getBoolean("invalidLeadSave")){
                var box=LeadAcidDesign.Case.byId(kind.id);
                var design=LeadAcidNbt.readLayout(c.getCompound("design"),box);
                pack=new EmbeddedBatteryPortWire.Pack(design.compile(box).profile(),h,design.design().reversed(),c.getBoolean("isolated"));
            }else if(kind.leadBattery()){
                pack=new EmbeddedBatteryPortWire.Pack(BatteryChemistry.LEAD_AGM,BatteryPhysics.restore(0,1,0,25,0,1,0,0,true)).withIsolation(true);
            }else pack=new EmbeddedBatteryPortWire.Pack(chemistry,h).withIsolation(c.getBoolean("isolated"));
            fault=c.getString("fault");double elapsed=c.getDouble("solvedSeconds");solved=Double.isFinite(elapsed)?Math.max(0,Math.min(.05,elapsed)):0;
        }
        void bind(ElectricalNetwork n,IElectricNode a,IElectricNode b){if(wire!=null)throw new IllegalStateException("duplicate battery");wire=new EmbeddedBatteryPortWire(this,a,b);n.addWire(wire);}
        void unbind(){if(wire!=null){wire.remove();wire=null;}pending=null;}
        public synchronized EmbeddedBatteryPortWire.Pack beginBatteryStep(){return pending=pack;}
        public synchronized void cancelBatteryStep(EmbeddedBatteryPortWire.Pack expected){if(pending==expected)pending=null;}
        public synchronized boolean acceptBatteryStep(EmbeddedBatteryPortWire.Pack expected,BatteryPhysics.Step step,double v,double i){
            if(pending!=expected||pack!=expected)return false;pending=null;
            try{pack=pack.withState(BatteryPhysics.advance(pack.profile(),step,v,i,BatteryPhysics.AMBIENT));solved+=step.dt();measured=!expected.isolated();voltage=v;current=i;dt=step.dt();return true;}
            catch(IllegalArgumentException ex){pack=pack.withIsolation(true);fault="NUMERICAL FAULT";measured=false;return false;}
        }
        synchronized void endTick(long tick){if(pending!=null)return;if(solved<=0)measured=false;pack=pack.withState(BatteryPhysics.idle(pack.profile(),pack.state(),Math.max(0,.05-solved),BatteryPhysics.AMBIENT));solved=0;}
        private CompoundTag batteryTag(){return saved.getCompound("IEDBattery");}
        private boolean configured(){return !kind.leadBattery()||batteryTag().contains("design",10)&&!batteryTag().getBoolean("invalidLeadSave");}
        private int[] stock(){var n=batteryTag();return n.contains("stock",11)?LeadAcidMaterial.restore(n.getIntArray("stock")):new int[LeadAcidMaterial.values().length];}
        synchronized void stock(int[] value,boolean depositing){
            if(!kind.leadBattery()||depositing&&(configured()||batteryTag().getBoolean("invalidLeadSave")))throw new IllegalArgumentException("Case already assembled or damaged");
            batteryTag().putIntArray("stock",LeadAcidMaterial.restore(value));
        }
        synchronized void configureBattery(CompoundTag t,boolean creative,boolean operator,boolean wired){
            if(pending!=null)throw new IllegalArgumentException("Electrical solve in progress");
            var n=batteryTag();
            if(kind.leadBattery()){
                if(t.getBoolean("resetNumericalFault")){
                    if(!operator||wired||!configured()||!pack.isolated()||pack.state().failed())throw new IllegalArgumentException("Disconnected recoverable battery and creative operator required");
                    pack=pack.withIsolation(false);fault="";measured=false;solved=0;return;
                }
                if(t.contains("creativeSoc",99)){
                    if(!operator||wired||!configured()||pack.state().failed()||pack.isolated())throw new IllegalArgumentException("Disconnected healthy battery and creative operator required");
                    double soc=number(t,"creativeSoc");if(soc<0||soc>1)throw new IllegalArgumentException("SOC must be 0 to 100%");
                    var old=pack.state();pack=pack.withState(BatteryPhysics.restore(soc,old.soh(),0,old.celsius(),old.cycles(),old.damage(),old.heatJ(),old.terminalJ(),false));
                    measured=false;solved=0;return;
                }
                if(t.getBoolean("deposit")||t.getBoolean("withdraw"))throw new IllegalArgumentException("Inventory command requires resident actor");
                if(configured()||n.getBoolean("invalidLeadSave"))throw new IllegalArgumentException("Case already assembled or damaged");
                var box=LeadAcidDesign.Case.byId(kind.id);var layout=LeadAcidNbt.readLayout(t,box);var design=layout.compile(box);
                if(t.getBoolean("saveDraft")){n.put("draft",LeadAcidNbt.write(layout));return;}
                int[] nextStock=creative?stock():LeadAcidMaterial.consume(stock(),LeadAcidMaterial.requirements(layout,box));
                var next=new EmbeddedBatteryPortWire.Pack(design.profile(),BatteryPhysics.fresh(0),layout.design().reversed());
                n.putIntArray("stock",nextStock);n.put("design",LeadAcidNbt.write(layout));n.remove("draft");
                pack=next;fault="";measured=false;solved=0;return;
            }
            if(!operator||!t.getBoolean("commission")||!t.contains("chemistry",8))throw new IllegalArgumentException("Battery commissioning requires creative operator, chemistry and SOC");
            var chemistry=BatteryChemistry.valueOf(t.getString("chemistry"));double soc=number(t,"soc");
            if(soc<0||soc>1)throw new IllegalArgumentException("SOC must be 0 to 100%");
            pack=new EmbeddedBatteryPortWire.Pack(chemistry,BatteryPhysics.fresh(soc));fault="";measured=false;solved=0;
        }
        @Override synchronized CompoundTag livePanel(boolean wired){
            var p=pack.profile();var s=pack.state();var t=new CompoundTag();
            t.putString("kind","battery_core_test");t.putString("chemistry",p.chemistry.name());t.putString("reference",p.reference);
            t.putDouble("soc",s.soc());t.putDouble("soh",s.soh());t.putDouble("ocv",p.voltage(s.soc()));t.putDouble("polarization",s.polarization());
            t.putDouble("capacity",p.ah*s.soh());t.putDouble("remainingAh",p.ah*s.soh()*s.soc());t.putDouble("nominalV",p.nominalV);
            t.putDouble("resistance",s.failed()||pack.isolated()?BatteryPhysics.OPEN_R:p.resistance(s.soc(),s.celsius(),s.soh()));
            t.putDouble("chemicalJ",BatteryPhysics.chemicalJ(p,s));t.putDouble("rcJ",BatteryPhysics.polarizationJ(p,s));
            t.putDouble("heatJ",s.heatJ());t.putDouble("terminalJ",s.terminalJ());t.putDouble("temperature",s.celsius());t.putDouble("cycles",s.cycles());t.putDouble("damage",s.damage());
            t.putDouble("chargeV",p.chargeV);t.putDouble("cutV",p.cutV);t.putDouble("maxCharge",p.maxCharge);t.putDouble("continuous",p.continuous);
            t.putBoolean("failed",s.failed());t.putBoolean("isolated",pack.isolated());t.putString("fault",fault);t.putBoolean("measured",measured&&configured());
            if(measured&&configured()){t.putDouble("voltage",voltage);t.putDouble("current",current);t.putDouble("power",voltage*current);t.putDouble("dt",dt);}
            t.putString("state",s.failed()?"FAILED":pack.isolated()?"NUM FAULT":!measured||Math.abs(current)<.001?"IDLE":current>0?"DISCHARGE":"CHARGE");
            if(kind.leadBattery()){
                var n=batteryTag();var box=LeadAcidDesign.Case.byId(kind.id);
                t.putString("kind","lead_battery");t.putString("case",kind.id);t.putBoolean("wired",wired);t.putBoolean("configured",configured());t.putBoolean("invalidLeadSave",n.getBoolean("invalidLeadSave"));t.putIntArray("stock",stock());
                t.put("design",n.contains("design",10)?n.getCompound("design").copy():n.contains("draft",10)?n.getCompound("draft").copy():LeadAcidNbt.write(LeadAcidLayout.auto(LeadAcidDesign.defaults(),box,50)));
                if(!configured())t.putString("state",n.getBoolean("invalidLeadSave")?"INVALID SAVE":n.contains("draft",10)?"DRAFT":"EMPTY");
            }return t;
        }
        synchronized CompoundTag snapshot(){var c=saved.getCompound("IEDBattery");var h=pack.state();c.putString("chemistry",pack.chemistry().name());c.putDouble("soc",h.soc());c.putDouble("soh",h.soh());c.putDouble("polarization",h.polarization());c.putDouble("temperature",h.celsius());c.putDouble("cycles",h.cycles());c.putDouble("damage",h.damage());c.putDouble("heatJ",h.heatJ());c.putDouble("terminalJ",h.terminalJ());c.putBoolean("failed",h.failed());c.putBoolean("isolated",pack.isolated());c.putString("fault",fault);c.putDouble("solvedSeconds",solved);saved.put("IEDBattery",c);return saved.copy();}
    }
}
