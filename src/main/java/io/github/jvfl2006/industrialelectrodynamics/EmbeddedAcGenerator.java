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
    private double voltageLimit=36000,currentLimit=800,temperatureLimit=160;
    private double peakVoltage,peakCurrent,lastStepSeconds;
    private IndustrialCollectorThermal thermal=new IndustrialCollectorThermal(12000,12000.0/180);
    private final CyclePowerWindow cycleWindow=new CyclePowerWindow(1);
    private final double[] armatureCurrent=new double[3],emfs=new double[3];
    private double armatureL,armatureDampingJ,armatureStructureJ,armatureAuditJ,protectionDumpJ,clampLossJ,stepResistance;
    private CyclePowerWindow.Result cycleReading;
    private long completedCycleWindows;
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
        thermal=new IndustrialCollectorThermal(read(n,"thermalCapacity",12000),read(n,"thermalCooling",12000.0/180));
        temperatureLimit=read(n,"temperatureLimit",160);peakVoltage=read(n,"peakVoltage",0);peakCurrent=read(n,"peakCurrent",0);
        if(n.getInt("armatureModel")==1){
            armatureL=read(n,"armatureL",0);armatureDampingJ=read(n,"armatureDampingJ",0);armatureStructureJ=read(n,"armatureStructureJ",0);armatureAuditJ=read(n,"armatureAuditJ",0);protectionDumpJ=read(n,"protectionDumpJ",0);clampLossJ=read(n,"clampLossJ",0);
            if(armatureL<0||armatureDampingJ<0||armatureAuditJ<0||protectionDumpJ<0||clampLossJ<0)throw new IllegalArgumentException("invalid armature history");
            for(int j=0;j<phases;j++){armatureCurrent[j]=read(n,"armatureCurrent"+j,0);if(armatureL==0&&armatureCurrent[j]!=0)throw new IllegalArgumentException("current without armature inductance");}
        }else if(n.contains("armatureL",99)&&!saved.contains("IEDPreviousCollector"))saved.put("IEDPreviousCollector",n.copy());
        if(temperature< -100||lossJ<0||!validLimit(voltageLimit)||!validLimit(currentLimit)||!validTemperature(temperatureLimit))throw new IllegalArgumentException("Invalid armature state");
        if(temperature>=temperatureLimit){
            trip("OVERHEAT");
            if(thermalTripSample.isEmpty()){
                // A restored game save has no evidence of the original step.
                thermalTripSample.putString("origin","restored_hot_state");
                thermalTripSample.putDouble("temperatureAfter",temperature);
                thermalTripSample.putDouble("lossTotalJ",lossJ);
            }
        }
    }
    private static boolean validLimit(double value){return Double.isFinite(value)&&value>0;}
    private static boolean validTemperature(double value){return Double.isFinite(value)&&value>=-273.15;}
    private static double read(CompoundTag n,String k,double fallback){if(!n.contains(k,99))return fallback;return number(n,k);}
    void clearMechanicalSample(){active=false;rpm=field=inertia=reaction=virtualOmega=startOmega=0;}
    void mechanicalSample(double rpm,double inertia,double field,double resistance){
        if(!Double.isFinite(rpm)||Math.abs(rpm)>30000||!Double.isFinite(inertia)||inertia<=0||!Double.isFinite(field)||Math.abs(field)>1e5||!Double.isFinite(resistance)||resistance<=0)throw new IllegalArgumentException("Invalid shaft sample");
        double nextL=resistance/phases*ArmatureCircuitPhysics.LEAKAGE_TIME_SECONDS;
        if(nextL!=armatureL){
            double before=armatureEnergy();
            for(int j=0;j<phases;j++)armatureCurrent[j]*=armatureL/nextL;
            armatureL=nextL;armatureStructureJ+=armatureEnergy()-before;
        }
        this.rpm=rpm;this.inertia=inertia;this.field=field;this.resistance=resistance;active=true;reaction=0;virtualOmega=startOmega=AlternatorPhysics.omega(rpm);
    }
    void configureThermal(IndustrialCollectorThermal next){
        if(!thermal.equals(next)){double energy=(temperature-25)*thermal.capacityJPerK();temperature=25+energy/next.capacityJPerK();thermal=next;}
    }
    void substepExcitation(double value){if(!Double.isFinite(value)||Math.abs(value)>1e5)throw new ArithmeticException("invalid substep field");field=value;}
    private double armatureEnergy(){double e=0;for(int j=0;j<phases;j++)e+=.5*armatureL*armatureCurrent[j]*armatureCurrent[j];return e;}
    double reactionTorque(){return reaction;}
    String timelineSample(){var s=new StringBuilder("rpm=").append(rpm).append(" virtual_rpm=").append(virtualOmega*30/Math.PI).append(" field=").append(field).append(" angle_rad=").append(angle).append(" torque_Nm=").append(reaction).append(" enabled=").append(enabled).append(" active=").append(active).append(" temperature_C=").append(temperature).append(" shaft_J=").append(shaftJ).append(" output_J=").append(outputJ).append(" loss_J=").append(lossJ).append(" unresolved_J=").append(unresolvedJ).append(" armature_L_H=").append(armatureL).append(" armature_stored_J=").append(armatureEnergy()).append(" armature_damping_J=").append(armatureDampingJ).append(" armature_audit_J=").append(armatureAuditJ).append(" protection_dump_J=").append(protectionDumpJ).append(" clamp_loss_J=").append(clampLossJ);if(wires!=null)for(int j=0;j<phases;j++){var w=wires[j];double v=w.getNode1()==w.referencePositive?w.potentialDifference():-w.potentialDifference();s.append(" phase").append(j).append("_V=").append(v).append(" phase").append(j).append("_A=").append(w.orientedCurrent()).append(" phase").append(j).append("_emf_V=").append(emfs[j]);}return s.toString();}
    @Override int requiredSubsteps(){return active?Math.min(512,(int)Math.ceil(AlternatorPhysics.hz(rpm,poles)*1.00001)):1;}
    @Override void configurePanel(CompoundTag n){
        if(n.getBoolean("reset")){fault="";tripSample=new CompoundTag();thermalTripSample=new CompoundTag();enabled=false;return;}
        int next=n.getInt("poles");double v=number(n,"voltageLimit"),i=number(n,"currentLimit"),t=n.contains("temperatureLimit")?number(n,"temperatureLimit"):temperatureLimit;
        if(!AlternatorPhysics.validPoles(next)||!validLimit(v)||!validLimit(i)||!validTemperature(t))throw new IllegalArgumentException("Invalid output configuration");
        poles=next;voltageLimit=v;currentLimit=i;temperatureLimit=t;
        boolean requestEnable=n.getBoolean("enabled");
        // Explicit Apply / enable acknowledges an overvoltage trip and retries with
        // the current limits, even if a previous Apply already saved them.
        // The solver checks terminal peaks again on every energized substep.
        // A deliberate live Apply may rearm electrical or thermal protection.
        // It never alters shaft speed, temperature, phase angle or energy history.
        // Numerical failures still require explicit Reset / grid recovery.
        if(requestEnable&&("OVERVOLTAGE".equals(fault)||"OVERCURRENT".equals(fault)||"OVERHEAT".equals(fault))){
            if(!"OVERHEAT".equals(fault)||temperature<temperatureLimit){fault="";tripSample=new CompoundTag();thermalTripSample=new CompoundTag();}
        }
        if(requestEnable&&temperature>=temperatureLimit)trip("OVERHEAT");
        enabled=requestEnable&&fault.isEmpty();
    }
    @Override void build(EmbeddedCircuitAccess b){
        b.setTerminalCount(EmbeddedGeneratorDevices.terminals(type));wires=new EmbeddedInverterPortWire[phases];
        cycleWindow.reset();cycleReading=null;completedCycleWindows=0;java.util.Arrays.fill(readings,null);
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
        private double dt,previousAngle;private boolean on;
        Coordinator(IElectricNode a,IElectricNode b){super(a,b);}
        @Override public boolean safeguardedNewton(){return phases==1;}
        @Override public void preSolve(){
            dt=network.getDeltaTime();if(temperature>=temperatureLimit)trip("OVERHEAT");on=active&&enabled&&fault.isEmpty()&&dt>0&&Double.isFinite(dt);previousAngle=angle;
            if(on&&AlternatorPhysics.hz(virtualOmega*30/Math.PI,poles)*dt>.05){trip("TIME STEP / FREQUENCY");on=false;}
            if(active&&dt>0&&Double.isFinite(dt))angle=Math.IEEEremainder(angle+virtualOmega*poles*.5*dt,2*Math.PI);
            double budget=active?.5*inertia*virtualOmega*virtualOmega:0;
            double sum=0;
            for(int j=0;j<phases;j++){emfs[j]=on?AlternatorPhysics.coefficient(field,phases,j,angle)*virtualOmega:0;sum+=Math.abs(emfs[j]);}
            // The electrical trip observes actual peak current. Only the finite
            // shaft-energy budget is allowed to limit extraction before a trip.
            double limit=on&&sum>1e-9?Math.min(Double.MAX_VALUE,budget/(sum*dt)):0;
            stepResistance=Math.max(1e-6,resistance/phases*Math.max(.1,1+.00393*(temperature-25)));
            for(int j=0;j<phases;j++){
                if(on){
                    var c=ArmatureCircuitPhysics.companion(emfs[j],stepResistance,armatureL,armatureCurrent[j],dt);
                    wires[j].configureArmatureHistory(emfs[j],c.target(),c.resistance(),limit);
                }else wires[j].configure(0,stepResistance,0);
            }
        }
        @Override public void postUpperSolve(){
            if(!on||!isConverged()){
                if(!on&&isConverged()){
                    double leakageJ=0;
                    for(var wire:wires){double v=wire.potentialDifference();double i=wire.current();leakageJ+=v*i*dt;}
                    if(!Double.isFinite(leakageJ)||leakageJ<0||!Double.isFinite(lossJ+leakageJ)||!Double.isFinite(outputJ-leakageJ))throw new ArithmeticException("Invalid idle armature leakage");
                    double dump=armatureEnergy();java.util.Arrays.fill(armatureCurrent,0);
                    // An opened protection path absorbs the pre-existing winding energy internally.
                    protectionDumpJ+=dump;outputJ-=leakageJ;lossJ+=leakageJ+dump;temperature+=(leakageJ+dump)/thermal.capacityJPerK();
                }
                if(!isConverged())angle=previousAngle;
                for(int j=0;j<phases;j++){meters[j].reset();readings[j]=null;}cycleWindow.reset();cycleReading=null;completedCycleWindows=0;return;
            }
            double work=0,output=0,heat=0,damping=0,audit=0,clamp=0;
            // Record actual terminal line voltages in the same integration window as the windings.
            // The extra channels have no current: they are voltage-only observations, not energy branches.
            double[] volts=new double[phases==3?6:phases],amps=new double[volts.length],nextCurrent=new double[phases];
            for(int j=0;j<phases;j++){
                var wire=wires[j];double v=wire.getNode1()==wire.referencePositive?wire.potentialDifference():-wire.potentialDifference();
                double i=wire.orientedCurrent(),copperI=i-AveragedInverterPort.LEAK*v;
                var balance=ArmatureCircuitPhysics.work(emfs[j],v,copperI,stepResistance,armatureL,armatureCurrent[j],dt,AveragedInverterPort.LEAK);
                nextCurrent[j]=copperI;
                work+=balance.shaftJ();output+=balance.outputJ();heat+=balance.heatJ();damping+=balance.dampingJ();audit+=Math.abs(balance.residualJ());clamp+=balance.clampJ();
                volts[j]=v;amps[j]=-i;
                var next=meters[j].add(v,-i,dt);if(next!=null)readings[j]=next;
                peakVoltage=Math.max(peakVoltage,Math.abs(v));peakCurrent=Math.max(peakCurrent,Math.abs(i));lastStepSeconds=dt;
                if(Math.abs(v)/Math.sqrt(2)>voltageLimit){recordElectricalTrip("OVERVOLTAGE",j,v,i,emfs[j]);trip("OVERVOLTAGE");}
                else if(Math.abs(i)/(Math.sqrt(2)*1.05)>currentLimit){recordElectricalTrip("OVERCURRENT",j,v,i,emfs[j]);trip("OVERCURRENT");}
            }
            double energy=.5*inertia*virtualOmega*virtualOmega,next=energy-work;
            double oldTemperature=temperature,nextTemperature=temperature+heat/thermal.capacityJPerK();
            double nextUnresolved=unresolvedJ+(next< -1e-5?-next:0);
            // Reject invalid aggregate game state before committing any ledger.
            if(!Double.isFinite(next)||!Double.isFinite(nextUnresolved)||
                !Double.isFinite(shaftJ+work)||!Double.isFinite(outputJ+output)||
                !Double.isFinite(lossJ+heat)||!Double.isFinite(nextTemperature))
                throw new ArithmeticException("Nonfinite virtual armature ledger");
            if(next< -1e-5)throw new ArithmeticException("Armature shaft energy deficit");
            double oldOmega=virtualOmega;
            virtualOmega=Math.copySign(Math.sqrt(2*Math.max(0,next)/inertia),virtualOmega);
            double sumOmega=virtualOmega+oldOmega;
            double impulse=Math.abs(sumOmega)>1e-12?-2*work/sumOmega:inertia*(virtualOmega-oldOmega);
            double torque=impulse/dt;
            if(phases==3)for(int j=0;j<3;j++)volts[3+j]=delta?volts[j]:volts[j]-volts[(j+1)%3];
            double traveled=Math.abs(oldOmega*poles*.5*dt);
            if(traveled<1e-12){cycleReading=null;completedCycleWindows=0;}
            var cycle=cycleWindow.add(volts,amps,torque,work/dt,dt,traveled);
            if(cycle!=null){cycleReading=cycle;completedCycleWindows++;}
            reaction+=impulse/.05;
            System.arraycopy(nextCurrent,0,armatureCurrent,0,phases);armatureDampingJ+=damping;armatureAuditJ+=audit;clampLossJ+=clamp;
            shaftJ+=work;outputJ+=output;lossJ+=heat;temperature=nextTemperature;
            if(temperature>=temperatureLimit){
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
    @Override void endTick(long tick){temperature=thermal.cool(temperature,.05);}
    @Override CompoundTag snapshot(){
        var n=new CompoundTag();n.putInt("poles",poles);n.putBoolean("enabled",enabled);n.putString("fault",fault);n.putDouble("angle",angle);n.putDouble("temperature",temperature);n.putDouble("shaftJ",shaftJ);n.putDouble("unresolvedJ",unresolvedJ);n.putDouble("outputJ",outputJ);n.putDouble("lossJ",lossJ);n.putDouble("voltageLimit",voltageLimit);n.putDouble("currentLimit",currentLimit);n.putDouble("temperatureLimit",temperatureLimit);n.putDouble("peakVoltage",peakVoltage);n.putDouble("peakCurrent",peakCurrent);
        n.putInt("armatureModel",1);n.putDouble("armatureL",armatureL);n.putDouble("armatureDampingJ",armatureDampingJ);n.putDouble("armatureStructureJ",armatureStructureJ);n.putDouble("armatureAuditJ",armatureAuditJ);n.putDouble("protectionDumpJ",protectionDumpJ);n.putDouble("clampLossJ",clampLossJ);
        for(int j=0;j<phases;j++)n.putDouble("armatureCurrent"+j,armatureCurrent[j]);
        n.putDouble("thermalCapacity",thermal.capacityJPerK());n.putDouble("thermalCooling",thermal.coolingWPerK());n.put("tripSample",tripSample.copy());n.put("thermalTripSample",thermalTripSample.copy());saved.put("IEDGenerator",n);return saved.copy();
    }
    @Override CompoundTag apiPanel(){
        var n=new CompoundTag();n.putString("kind","generator_ac");n.putString("connection",phases==1?"1~":delta?"DELTA":"STAR");n.putString("fault",fault);n.putInt("poles",poles);n.putInt("phases",phases);n.putBoolean("enabled",enabled);n.putBoolean("active",active&&enabled&&fault.isEmpty());n.putDouble("rpm",rpm);n.putDouble("hz",AlternatorPhysics.hz(rpm,poles));n.putDouble("field",field);n.putDouble("angle",Math.toDegrees(angle));n.putDouble("reactionTorque",reaction);n.putDouble("resistance",resistance/phases);n.putDouble("temperature",temperature);n.putDouble("mechanicalJ",shaftJ);n.putDouble("electricalJ",outputJ);n.putDouble("lossJ",lossJ);n.putDouble("unresolvedJ",unresolvedJ);n.putDouble("voltageLimit",voltageLimit);n.putDouble("currentLimit",currentLimit);n.putDouble("temperatureLimit",temperatureLimit);n.putDouble("peakVoltage",peakVoltage);n.putDouble("peakCurrent",peakCurrent);n.putString("sequence",rpm>=0?"ABC":"ACB");
        n.putDouble("armatureInductance",armatureL);n.putDouble("armatureStoredJ",armatureEnergy());n.putDouble("armatureDampingJ",armatureDampingJ);n.putDouble("armatureStructureJ",armatureStructureJ);n.putDouble("armatureAuditJ",armatureAuditJ);n.putDouble("protectionDumpJ",protectionDumpJ);n.putDouble("clampLossJ",clampLossJ);n.putDouble("operatingResistance",stepResistance);
        n.putDouble("thermalCapacity",thermal.capacityJPerK());n.putDouble("thermalCooling",thermal.coolingWPerK());n.put("tripSample",tripSample.copy());n.put("thermalTripSample",thermalTripSample.copy());n.putDouble("openCircuitRms",Math.abs(field*AlternatorPhysics.omega(rpm))/phases);n.putDouble("virtualRpm",virtualOmega*30/Math.PI);n.putDouble("inertia",inertia);n.putDouble("stepSeconds",lastStepSeconds);n.putDouble("rotorEnergyJ",active?.5*inertia*virtualOmega*virtualOmega:0);if(wires!=null)for(int j=0;j<phases;j++){n.putDouble("emf"+j,emfs[j]);n.putDouble("effectiveCurrentLimit"+j,wires[j].currentLimit());}
        if(wires!=null)for(int j=0;j<wires.length;j++){var reading=readings[j];if(reading!=null){var m=reading.reading();n.putDouble("v"+j,m.rmsVolts());n.putDouble("i"+j,m.rmsAmps());n.putDouble("w"+j,m.activeWatts());if(Double.isFinite(reading.frequency()))n.putDouble("measuredHz"+j,reading.frequency());}}
        if(cycleReading!=null){n.putDouble("meanReactionTorque",cycleReading.torqueNm());n.putDouble("meanShaftW",cycleReading.shaftW());n.putDouble("cycleWindowSeconds",cycleReading.seconds());n.putLong("completedCycleWindows",completedCycleWindows);if(phases==3)for(int j=0;j<3;j++)n.putDouble("lineRms"+j,cycleReading.phases()[3+j].rmsVolts());for(int j=0;j<phases;j++){var m=cycleReading.phases()[j];n.putDouble("v"+j,m.rmsVolts());n.putDouble("i"+j,m.rmsAmps());n.putDouble("w"+j,m.activeWatts());n.putDouble("va"+j,m.apparentVA());n.putDouble("pf"+j,m.powerFactor());n.putDouble("nonActiveVA"+j,Math.sqrt(Math.max(0,m.apparentVA()*m.apparentVA()-m.activeWatts()*m.activeWatts())));}}
        return n;
    }
}
