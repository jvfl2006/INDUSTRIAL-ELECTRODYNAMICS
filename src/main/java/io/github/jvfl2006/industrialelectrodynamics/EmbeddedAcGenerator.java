package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import net.minecraft.nbt.CompoundTag;

/** Shaft-coupled, floating averaged synchronous armature. Existing field
 * windings are excitation only. Separate fixed Y/delta blocks prevent a live
 * neutral from being silently repurposed. No stored RPM accepted on reload. */
final class EmbeddedAcGenerator extends EmbeddedPersistentGridDevice.Built {
    private final String type;private final int phases;private final boolean delta;
    private int poles=4;private boolean enabled=true,active;private String fault="";
    private double rpm,field,inertia,resistance=.5,angle,temperature=25,shaftJ,outputJ,lossJ,reaction;
    private double voltageLimit=36000,currentLimit=800;
    private CompoundTag tripSample=new CompoundTag();
    private CompoundTag thermalTripSample=new CompoundTag();
    private EmbeddedInverterPortWire[] wires;private final SignalSampler[] meters=new SignalSampler[3];private final SignalSampler.Snapshot[] readings=new SignalSampler.Snapshot[3];private double virtualOmega,startOmega,unresolvedJ;
    EmbeddedAcGenerator(String type,CompoundTag root){
        super(root);this.type=type;phases=type.equals(EmbeddedGeneratorDevices.AC_SINGLE)?1:3;delta=type.equals(EmbeddedGeneratorDevices.AC_DELTA);
        var n=root.getCompound("IEDGenerator");
        if(n.contains("poles",3)){poles=n.getInt("poles");if(!AlternatorPhysics.validPoles(poles))throw new IllegalArgumentException("Invalid poles");}
        if(n.contains("enabled",1))enabled=n.getBoolean("enabled");
        unresolvedJ=read(n,"unresolvedJ",0);angle=read(n,"angle",0);temperature=read(n,"temperature",25);shaftJ=read(n,"shaftJ",0);outputJ=read(n,"outputJ",0);lossJ=read(n,"lossJ",0);
        voltageLimit=read(n,"voltageLimit",36000);currentLimit=read(n,"currentLimit",800);fault=n.getString("fault");tripSample=n.getCompound("tripSample").copy();thermalTripSample=n.getCompound("thermalTripSample").copy();
        if(temperature< -100||lossJ<0||voltageLimit<1||voltageLimit>550000||currentLimit<1||currentLimit>4000)throw new IllegalArgumentException("Invalid armature state");
        if(temperature>=160){
            trip("OVERHEAT");
            if(thermalTripSample.isEmpty()){
                // A restored game save has no evidence of the original step.
                thermalTripSample.putString("origin","restored_hot_state");
                thermalTripSample.putDouble("temperatureAfter",temperature);
                thermalTripSample.putDouble("lossTotalJ",lossJ);
            }
        }
    }
    private static double read(CompoundTag n,String k,double fallback){if(!n.contains(k,99))return fallback;return number(n,k);}
    void clearMechanicalSample(){active=false;rpm=field=inertia=reaction=virtualOmega=startOmega=0;}
    void mechanicalSample(double rpm,double inertia,double field,double resistance){
        if(!Double.isFinite(rpm)||Math.abs(rpm)>30000||!Double.isFinite(inertia)||inertia<=0||!Double.isFinite(field)||Math.abs(field)>1e5||!Double.isFinite(resistance)||resistance<=0)throw new IllegalArgumentException("Invalid shaft sample");
        this.rpm=rpm;this.inertia=inertia;this.field=field;this.resistance=resistance;active=true;reaction=0;virtualOmega=startOmega=AlternatorPhysics.omega(rpm);
    }
    double reactionTorque(){return reaction;}
    @Override int requiredSubsteps(){return active?Math.min(512,(int)Math.ceil(AlternatorPhysics.hz(rpm,poles)*1.00001)):1;}
    @Override void configurePanel(CompoundTag n){
        if(n.getBoolean("reset")){if(temperature>70||Math.abs(rpm)>1)throw new IllegalArgumentException("Stop and cool armature before reset");fault="";tripSample=new CompoundTag();thermalTripSample=new CompoundTag();enabled=false;return;}
        int next=n.getInt("poles");double v=number(n,"voltageLimit"),i=number(n,"currentLimit");
        if(!AlternatorPhysics.validPoles(next)||v<1||v>550000||i<1||i>4000)throw new IllegalArgumentException("Invalid output configuration");
        if(next!=poles&&Math.abs(rpm)>1)throw new IllegalArgumentException("Stop shaft before changing pole count");
        poles=next;voltageLimit=v;currentLimit=i;
        boolean requestEnable=n.getBoolean("enabled");
        // Explicit Apply / enable acknowledges an overvoltage trip and retries with
        // the current limits, even if a previous Apply already saved them.
        // The solver checks terminal peaks again on every energized substep.
        // No automatic restart, and no bypass of thermal or other latched faults.
        if(temperature>=160)trip("OVERHEAT");
        if(requestEnable&&"OVERVOLTAGE".equals(fault)){fault="";tripSample=new CompoundTag();}
        enabled=requestEnable&&fault.isEmpty();
    }
    @Override void build(EmbeddedCircuitAccess b){
        b.setTerminalCount(EmbeddedGeneratorDevices.terminals(type));wires=new EmbeddedInverterPortWire[phases];
        for(int j=0;j<phases;j++){
            var end=b.terminalNode(phases==1?1:delta?(j+1)%3:3);
            wires[j]=j==0?new Coordinator(b.terminalNode(j),end):new EmbeddedInverterPortWire(b.terminalNode(j),end);
            meters[j]=new SignalSampler();b.addWire(wires[j]);
        }
    }
    private void trip(String reason){
        // Thermal lockout takes priority over a retryable voltage fault.
        if(fault.isEmpty()||("OVERHEAT".equals(reason)&&"OVERVOLTAGE".equals(fault)))fault=reason;
        enabled=false;
    }
    private void recordElectricalTrip(String reason,int phase,double v,double i,double emf){
        if(!tripSample.isEmpty())return;
        tripSample.putString("reason",reason);tripSample.putInt("phase",phase);
        tripSample.putDouble("peakV",Math.abs(v));tripSample.putDouble("peakA",Math.abs(i));
        tripSample.putDouble("emf",Math.abs(emf));tripSample.putDouble("limitV",voltageLimit);
        tripSample.putDouble("limitA",currentLimit);tripSample.putDouble("rpm",virtualOmega*30/Math.PI);
        tripSample.putDouble("temperature",temperature);
    }
    /** One hook for all phases: hook iteration order cannot change rotor state. */
    private final class Coordinator extends EmbeddedInverterPortWire implements IOuterHook {
        private double dt,reserved;private boolean on;
        Coordinator(IElectricNode a,IElectricNode b){super(a,b);}
        @Override public boolean safeguardedNewton(){return phases==1;}
        @Override public void preSolve(){
            dt=network.getDeltaTime();if(temperature>=160)trip("OVERHEAT");on=active&&enabled&&fault.isEmpty()&&dt>0&&Double.isFinite(dt);reserved=0;
            if(on&&AlternatorPhysics.hz(virtualOmega*30/Math.PI,poles)*dt>.05){trip("TIME STEP / FREQUENCY");on=false;}
            if(active&&dt>0&&Double.isFinite(dt))angle=Math.IEEEremainder(angle+virtualOmega*poles*.5*dt,2*Math.PI);
            double budget=active?.5*inertia*virtualOmega*virtualOmega:0;
            double[] emf=new double[phases];double sum=0;
            for(int j=0;j<phases;j++){emf[j]=on?AlternatorPhysics.coefficient(field,phases,j,angle)*virtualOmega:0;sum+=Math.abs(emf[j]);}
            double limit=on&&sum>1e-9?Math.min(currentLimit*Math.sqrt(2),budget/(sum*dt)):0;
            for(int j=0;j<phases;j++){
                double r=Math.max(1e-6,resistance/phases);
                // A stopped but connected winding must remain a passive copper
                // branch. Shaft-energy exhaustion is not an electrical disconnect.
                if(on)wires[j].configureArmature(emf[j],r,limit);
                else wires[j].configure(0,r,0);
                reserved+=Math.abs(emf[j])*limit*dt;
            }
        }
        @Override public void postUpperSolve(){
            if(!on||!isConverged()){
                if(!on&&isConverged()){
                    double leakageJ=0;
                    for(var wire:wires){double v=wire.potentialDifference();double i=wire.current();leakageJ+=v*i*dt;}
                    if(!Double.isFinite(leakageJ)||leakageJ<0||!Double.isFinite(lossJ+leakageJ)||!Double.isFinite(outputJ-leakageJ))throw new ArithmeticException("Invalid idle armature leakage");
                    outputJ-=leakageJ;lossJ+=leakageJ;temperature+=leakageJ/12000;
                }
                if(on&&active){double energy=.5*inertia*virtualOmega*virtualOmega,next=Math.max(0,energy-reserved);unresolvedJ+=energy-next;shaftJ+=energy-next;virtualOmega=Math.copySign(Math.sqrt(2*next/inertia),virtualOmega);reaction=inertia*(virtualOmega-startOmega)/.05;}
                for(int j=0;j<phases;j++){meters[j].reset();readings[j]=null;}return;
            }
            double work=0,output=0,heat=0;
            for(int j=0;j<phases;j++){
                var wire=wires[j];double v=wire.getNode1()==wire.referencePositive?wire.potentialDifference():-wire.potentialDifference();
                double i=wire.orientedCurrent(),shaft=-wire.target()*(i-AveragedInverterPort.LEAK*v)*dt,export=-v*i*dt;
                if(!Double.isFinite(v)||!Double.isFinite(i)||!Double.isFinite(shaft)||!Double.isFinite(export)||!Double.isFinite(shaft-export))throw new ArithmeticException("Invalid armature solver sample");
                work+=shaft;output+=export;heat+=Math.max(0,shaft-export);
                var next=meters[j].add(v,-i,dt);if(next!=null)readings[j]=next;
                if(Math.abs(v)>voltageLimit*Math.sqrt(2)){recordElectricalTrip("OVERVOLTAGE",j,v,i,wire.target());trip("OVERVOLTAGE");}
                else if(Math.abs(i)>currentLimit*Math.sqrt(2)*1.05){recordElectricalTrip("OVERCURRENT",j,v,i,wire.target());trip("OVERCURRENT");}
            }
            double energy=.5*inertia*virtualOmega*virtualOmega,next=energy-work;
            double oldTemperature=temperature,nextTemperature=temperature+heat/12000;
            double nextUnresolved=unresolvedJ+(next< -1e-5?-next:0);
            // Reject invalid aggregate game state before committing any ledger.
            if(!Double.isFinite(next)||!Double.isFinite(nextUnresolved)||
                !Double.isFinite(shaftJ+work)||!Double.isFinite(outputJ+output)||
                !Double.isFinite(lossJ+heat)||!Double.isFinite(nextTemperature))
                throw new ArithmeticException("Nonfinite virtual armature ledger");
            if(next< -1e-5)throw new ArithmeticException("Armature shaft energy deficit");
            virtualOmega=Math.copySign(Math.sqrt(2*Math.max(0,next)/inertia),virtualOmega);
            reaction=inertia*(virtualOmega-startOmega)/.05;
            shaftJ+=work;outputJ+=output;lossJ+=heat;temperature=nextTemperature;
            if(temperature>=160){
                trip("OVERHEAT");tripSample.putDouble("overheatTemperature",temperature);
                if(thermalTripSample.isEmpty()){
                    thermalTripSample.putString("origin","solved_game_step");
                    thermalTripSample.putDouble("temperatureBefore",oldTemperature);
                    thermalTripSample.putDouble("temperatureAfter",temperature);
                    thermalTripSample.putDouble("lossDeltaJ",heat);
                    thermalTripSample.putDouble("lossTotalJ",lossJ);
                    thermalTripSample.putDouble("stepSeconds",dt);
                }
            }
        }
    }
    @Override void endTick(long tick){temperature=25+(temperature-25)*Math.exp(-.05/180);}
    @Override CompoundTag snapshot(){
        var n=new CompoundTag();n.putInt("poles",poles);n.putBoolean("enabled",enabled);n.putString("fault",fault);n.putDouble("angle",angle);n.putDouble("temperature",temperature);n.putDouble("shaftJ",shaftJ);n.putDouble("unresolvedJ",unresolvedJ);n.putDouble("outputJ",outputJ);n.putDouble("lossJ",lossJ);n.putDouble("voltageLimit",voltageLimit);n.putDouble("currentLimit",currentLimit);
        n.put("tripSample",tripSample.copy());n.put("thermalTripSample",thermalTripSample.copy());saved.put("IEDGenerator",n);return saved.copy();
    }
    @Override CompoundTag apiPanel(){
        var n=new CompoundTag();n.putString("kind","generator_ac");n.putString("connection",phases==1?"1~":delta?"DELTA":"STAR");n.putString("fault",fault);n.putInt("poles",poles);n.putInt("phases",phases);n.putBoolean("enabled",enabled);n.putBoolean("active",active&&enabled&&fault.isEmpty());n.putDouble("rpm",rpm);n.putDouble("hz",AlternatorPhysics.hz(rpm,poles));n.putDouble("field",field);n.putDouble("angle",Math.toDegrees(angle));n.putDouble("reactionTorque",reaction);n.putDouble("resistance",resistance/phases);n.putDouble("temperature",temperature);n.putDouble("mechanicalJ",shaftJ);n.putDouble("electricalJ",outputJ);n.putDouble("lossJ",lossJ);n.putDouble("unresolvedJ",unresolvedJ);n.putDouble("voltageLimit",voltageLimit);n.putDouble("currentLimit",currentLimit);n.putString("sequence",rpm>=0?"ABC":"ACB");
        n.put("tripSample",tripSample.copy());n.put("thermalTripSample",thermalTripSample.copy());n.putDouble("openCircuitRms",Math.abs(field*AlternatorPhysics.omega(rpm))/phases);
        if(wires!=null)for(int j=0;j<wires.length;j++){var reading=readings[j];if(reading!=null){var m=reading.reading();n.putDouble("v"+j,m.rmsVolts());n.putDouble("i"+j,m.rmsAmps());n.putDouble("w"+j,m.activeWatts());if(Double.isFinite(reading.frequency()))n.putDouble("measuredHz"+j,reading.frequency());}}
        return n;
    }
}
