package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.ReactiveCompanion;
import net.minecraft.nbt.CompoundTag;

/**
 * Detached native MNA circuits for the modular DC machine, inspired by the
 * Power Grid generator (patryk3211, Apache-2.0). No world references.
 * World admission is deliberately deferred until topology and shaft ownership
 * are connected. All electrical branches use the one IED solver.
 */
final class EmbeddedGeneratorDevices {
    static final String COMMUTATOR="generator:commutator", WINDING="generator:winding",
            RHEOSTAT="generator:rheostat", CARBON="generator:carbon_pile", HOUSING="generator:housing", CONNECTOR="generator:connector";
    static final String AC_SINGLE="generator:ac_single",AC_STAR="generator:ac_star",AC_DELTA="generator:ac_delta";
    static boolean acOutput(String type){return AC_SINGLE.equals(type)||AC_STAR.equals(type)||AC_DELTA.equals(type);}
    static boolean output(String type){return COMMUTATOR.equals(type)||acOutput(type);}
    static boolean supports(String type) {
        return output(type)||WINDING.equals(type)||RHEOSTAT.equals(type)||CARBON.equals(type)||HOUSING.equals(type)||CONNECTOR.equals(type);
    }
    static int terminals(String type) {
        return switch(type) { case RHEOSTAT -> 3; case CARBON -> 4; case COMMUTATOR,AC_SINGLE,WINDING,HOUSING,CONNECTOR -> 2; case AC_STAR -> 4; case AC_DELTA -> 3;
            default -> throw new IllegalArgumentException("unknown generator device"); };
    }
    static EmbeddedPersistentGridDevice create(String type,CompoundTag state) {
        return switch(type) {
            case COMMUTATOR -> new Commutator(state); case AC_SINGLE,AC_STAR,AC_DELTA -> new EmbeddedAcGenerator(type,state);
            case WINDING -> new Winding(state);
            case RHEOSTAT -> new Rheostat(state);
            case CARBON -> new CarbonPile(state);
            case HOUSING,CONNECTOR -> new Housing(state);
            default -> throw new IllegalArgumentException("unknown generator device");
        };
    }
    private static double boundedNumber(CompoundTag t,String key,double fallback,double min,double max) {
        double v=t.contains(key,99)?t.getDouble(key):fallback;
        if(!Double.isFinite(v)||v<min||v>max)throw new IllegalArgumentException("invalid "+key);
        return v;
    }
    private abstract static class Part extends EmbeddedPersistentGridDevice.Built {
        final CompoundTag data;
        Part(CompoundTag state){super(state);data=saved.getCompound("IEDGenerator");}
        final CompoundTag saveData(){saved.put("IEDGenerator",data.copy());return saved.copy();}
        CompoundTag panel(String kind){var t=new CompoundTag();t.putString("kind",kind);return t;}
    }
    static final class Housing extends Part {
        Housing(CompoundTag state){super(state);}
        void build(EmbeddedCircuitAccess b){b.setTerminalCount(2);b.connect(.00005f,b.terminalNode(0),b.terminalNode(1));}
        CompoundTag snapshot(){return saveData();}
        CompoundTag apiPanel(){return panel("generator_housing");}
    }
    static final class Commutator extends Part implements IRotor {
        private GeneratorCoupling coupling;
        private float rpm, inertia, field, reaction;
        private double resistance;
        // Input must be explicitly sampled from the authoritative mechanical assembly each tick.
        // Neither saved RPM nor saved field is accepted as a fresh mechanical drive.
        Commutator(CompoundTag state){super(state);resistance=boundedNumber(data,"resistance",.5,1e-6,1e6);}
        void mechanicalSample(double rpm,double inertia,double field,double resistance) {
            if(!Double.isFinite(rpm)||Math.abs(rpm)>30000||!Double.isFinite(inertia)||inertia<=0||inertia>1e6||
               !Double.isFinite(field)||Math.abs(field)>1e5||!Double.isFinite(resistance)||resistance<1e-6||resistance>1e6)
                throw new IllegalArgumentException("invalid shaft sample");
            this.rpm=(float)rpm;this.inertia=(float)inertia;this.field=(float)field;reaction=0;
            if(this.resistance!=resistance){this.resistance=resistance;if(coupling!=null)coupling.setResistance((float)resistance);}
        }
        void clearMechanicalSample(){rpm=0;inertia=0;field=0;reaction=0;}
        public float getInertia(){return inertia;}
        public float getAngularVelocity(){return rpm;}
        public void applyTickForce(float force){if(Float.isFinite(force))reaction+=force;}
        double reactionTorque(){return reaction;}
        void build(EmbeddedCircuitAccess b){
            b.setTerminalCount(2);coupling=new GeneratorCoupling(b.terminalNode(0),b.terminalNode(1),(float)resistance,this);
            coupling.setFieldStrengthProvider(()->field);b.addComponent(coupling);
        }
        CompoundTag apiPanel(){
            var t=panel("generator_commutator");t.putDouble("rpm",rpm);t.putDouble("field",field);
            t.putDouble("reactionTorque",reaction);t.putDouble("resistance",resistance);
            if(coupling!=null&&coupling.isConverged()){
                t.putDouble("emf",coupling.getVoltage());t.putDouble("current",-coupling.getCurrent());
            }
            return t;
        }
        CompoundTag snapshot(){data.putDouble("resistance",resistance);return saveData();}
    }
    static final class Winding extends Part {
        private EmbeddedTrapezoidalReactiveWire wire;
        private final double resistance,inductance,turns,length,area,capacity;
        private final boolean designed;
        private ReactiveCompanion.State history;
        private double field,temperature,heatJ,lossWatts,effectiveResistance,nextResistance;
        Winding(CompoundTag state){
            super(state);
            designed=data.getInt("windingModel")==1;
            turns=boundedNumber(data,"turns",WindingCalibration.TURNS,1,100000);
            length=boundedNumber(data,"meanTurnMetres",WindingCalibration.MEAN_TURN_M,.01,100);
            area=boundedNumber(data,"copperMm2",WindingCalibration.AREA_MM2,.01,10000);
            // Legacy checkpoints keep the exact electrical parameters and stored
            // companion history. Geometry is applied only on explicit new admission.
            resistance=boundedNumber(data,"resistance",designed?WindingCalibration.coldResistance(turns,length,area):7.5,.0001,1e6);
            inductance=boundedNumber(data,"inductance",designed?WindingCalibration.inductance(turns):GeneratorExcitation.windingInductance(resistance),1e-8,1e6);
            capacity=WindingCalibration.capacity(turns,length,area);
            temperature=boundedNumber(data,"temperature",20,-50,2000);
            heatJ=boundedNumber(data,"heatJ",0,0,1e15);
            effectiveResistance=boundedNumber(data,"effectiveResistance",resistance,.000025,1e7);
            nextResistance=boundedNumber(data,"nextResistance",effectiveResistance,.000025,1e7);
            history=new ReactiveCompanion.State(boundedNumber(data,"voltage",0,-1e9,1e9),boundedNumber(data,"current",0,-1e9,1e9));
            field=WindingCalibration.field(history.current(),turns);
        }
        void build(EmbeddedCircuitAccess b){
            b.setTerminalCount(2);
            if(wire!=null)history=wire.history();
            wire=new EmbeddedTrapezoidalReactiveWire(ReactiveCompanion.Kind.INDUCTOR,inductance,effectiveResistance,history,b.terminalNode(0),b.terminalNode(1),true){
                @Override public void preSolve(){
                    super.preSolve();
                    // The target is frozen during every electrical interval.
                    // At most a single bounded stamp update per game tick.
                    if(effectiveResistance!=nextResistance){updateSeriesResistance(nextResistance);effectiveResistance=nextResistance;}
                }
                @Override protected void onSolved(double v,double i,double dt,ReactiveCompanion.State next){
                    field=WindingCalibration.field(i,turns);
                    lossWatts=i*i*seriesResistance();
                    if(!Double.isFinite(lossWatts))throw new ArithmeticException("invalid winding heat");
                    heatJ=Math.min(1e15,heatJ+lossWatts*dt);
                    temperature=WindingCalibration.nextTemperature(temperature,lossWatts,dt,capacity);
                }
                @Override protected void onInvalid(){field=0;lossWatts=0;}
            };b.addWire(wire);
        }
        @Override void endTick(long tick){
            // Legacy loaded circuits retain their original stamps. Only newly admitted
            // explicitly versioned windings receive the temperature-dependent branch.
            if(!designed){nextResistance=effectiveResistance;return;}
            double target=WindingCalibration.hotResistance(resistance,temperature);
            // Gradual thermal feedback avoids discontinuous R/L migration and
            // repeated matrix refactorizations within a microstep loop.
            nextResistance=Math.max(effectiveResistance*.995,Math.min(effectiveResistance*1.005,target));
        }
        double solvedField(){return field;}
        CompoundTag apiPanel(){var t=panel("generator_winding");t.putDouble("field",field);t.putString("fieldUnit","coupling_coefficient");t.putDouble("resistance",resistance);t.putDouble("inductance",inductance);t.putDouble("turns",turns);t.putDouble("meanTurnMetres",length);t.putDouble("copperMm2",area);t.putDouble("temperature",temperature);t.putDouble("hotResistance",effectiveResistance);t.putDouble("lossWatts",lossWatts);t.putDouble("heatJ",heatJ);if(wire!=null&&wire.isConverged())t.putDouble("current",wire.current());return t;}
        CompoundTag snapshot(){var h=wire==null?history:wire.history();data.putDouble("resistance",resistance);data.putDouble("inductance",inductance);data.putDouble("effectiveResistance",effectiveResistance);data.putDouble("nextResistance",nextResistance);data.putDouble("turns",turns);data.putDouble("meanTurnMetres",length);data.putDouble("copperMm2",area);data.putDouble("temperature",temperature);data.putDouble("heatJ",heatJ);data.putDouble("voltage",h.voltage());data.putDouble("current",h.current());data.putDouble("field",field);return saveData();}
    }
    static final class Rheostat extends Part {
        private double resistance,arm;
        private ElectricWire first,second;
        Rheostat(CompoundTag state){super(state);resistance=boundedNumber(data,"resistance",100,.0001,1e8);arm=boundedNumber(data,"arm",.5,0,1);}
        void build(EmbeddedCircuitAccess b){
            b.setTerminalCount(3);var r=GeneratorRegulation.rheostat(resistance,arm);
            first=new ElectricWire(r.firstOhms(),b.terminalNode(0),b.terminalNode(1));
            second=new ElectricWire(r.secondOhms(),b.terminalNode(1),b.terminalNode(2));b.addWire(first);b.addWire(second);
        }
        void setArm(double arm){
            if(!Double.isFinite(arm)||arm<0||arm>1)throw new IllegalArgumentException("invalid arm");
            this.arm=arm;var r=GeneratorRegulation.rheostat(resistance,arm);
            if(first!=null){first.setResistance(r.firstOhms());second.setResistance(r.secondOhms());}
        }
        CompoundTag apiPanel(){var t=panel("generator_rheostat");var r=GeneratorRegulation.rheostat(resistance,arm);t.putDouble("arm",arm);t.putDouble("firstOhms",r.firstOhms());t.putDouble("secondOhms",r.secondOhms());return t;}
        CompoundTag snapshot(){data.putDouble("resistance",resistance);data.putDouble("arm",arm);return saveData();}
    }
    static final class CarbonPile extends Part {
        private final double coilResistance,gain;
        private double base,trim,pull;
        private ElectricWire coil;
        private SwitchedWire pile;
        CarbonPile(CompoundTag state){
            super(state);coilResistance=boundedNumber(data,"coilResistance",50,.0001,1e6);
            base=boundedNumber(data,"base",0,0,1e6);trim=boundedNumber(data,"trim",1,.01,10);
            gain=boundedNumber(data,"gain",10,0,100);pull=boundedNumber(data,"pull",0,0,2);
        }
        void build(EmbeddedCircuitAccess b){
            b.setTerminalCount(4);coil=new ElectricWire(coilResistance,b.terminalNode(0),b.terminalNode(1));
            pile=new SwitchedWire(1,b.terminalNode(2),b.terminalNode(3),false);
            refresh();b.addWire(coil);b.addWire(pile);
        }
        private void refresh(){
            double r=GeneratorRegulation.pileResistance(base,trim,pull,gain);
            if(pile!=null){if(Double.isFinite(r)){pile.setResistance(r);pile.setState(true);}else pile.setState(false);}
        }
        void setBase(double next){if(!Double.isFinite(next)||next<0||next>100)throw new IllegalArgumentException("invalid pile stack");if(base!=next){base=next;refresh();}}
        void setTrim(double next){if(!Double.isFinite(next)||next<.01||next>10)throw new IllegalArgumentException("invalid trim");trim=next;refresh();}
        @Override void endTick(long tick){
            if(coil!=null&&coil.isConverged()){pull=GeneratorRegulation.coilPull(pull,coil.current());refresh();}
        }
        CompoundTag apiPanel(){var t=panel("generator_carbon_pile");t.putDouble("pull",pull);t.putDouble("trim",trim);t.putBoolean("closed",base>0);if(base>0)t.putDouble("resistance",GeneratorRegulation.pileResistance(base,trim,pull,gain));return t;}
        CompoundTag snapshot(){data.putDouble("coilResistance",coilResistance);data.putDouble("base",base);data.putDouble("trim",trim);data.putDouble("gain",gain);data.putDouble("pull",pull);return saveData();}
    }
}
