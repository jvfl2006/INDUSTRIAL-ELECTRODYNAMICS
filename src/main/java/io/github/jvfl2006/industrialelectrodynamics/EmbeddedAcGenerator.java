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
    private double peakVoltage,peakCurrent;
    private double fieldMin,fieldMax,fieldIntegral,fieldSquaredIntegral,fieldTime;
    private final double[] emfSquaredIntegral=new double[3];
    private boolean resolvedExcitation;
    // Effective armature leakage calibration: 10 ms L/R at the cold copper resistance.
    // Independent of shaft speed, load, voltage, and excitation; not a current clamp.
    private static final double ARMATURE_TIME_CONSTANT=.010;
    private final double[] armatureCurrent=new double[3];
    private double armatureL,armatureDampingJ,armatureStructureJ,armatureAuditJ;
    private java.util.List<AcShaftDrive.Input> driveInputs=java.util.List.of();
    private AcShaftDrive.Work[] driveWork=new AcShaftDrive.Work[0];
    private double frictionNm,tickFrictionJ,tickAngle,driveSourceJ,driveRotorJ,clutchSlipJ,frictionJ;
    private CompoundTag tripSample=new CompoundTag();
    private CompoundTag thermalTripSample=new CompoundTag();
    private ArmaturePhase[] wires;private RotorEquation rotor;private double midpointOmega,kineticDeltaJ,integrationLossJ,energyResidualJ,shaftSyncJ,shaftReferenceJ,angularImpulse;private final SignalSampler[] meters=new SignalSampler[3];private final SignalSampler.Snapshot[] readings=new SignalSampler.Snapshot[3];private double virtualOmega,startOmega,unresolvedJ;
    EmbeddedAcGenerator(String type,CompoundTag root){
        super(root);this.type=type;phases=type.equals(EmbeddedGeneratorDevices.AC_SINGLE)?1:3;delta=type.equals(EmbeddedGeneratorDevices.AC_DELTA);
        var n=root.getCompound("IEDGenerator");
        if(n.contains("poles",3)){poles=n.getInt("poles");if(!AlternatorPhysics.validPoles(poles))throw new IllegalArgumentException("Invalid poles");}
        if(n.contains("enabled",1))enabled=n.getBoolean("enabled");
        unresolvedJ=read(n,"unresolvedJ",0);integrationLossJ=read(n,"integrationLossJ",0);shaftSyncJ=read(n,"shaftSyncJ",0);shaftReferenceJ=read(n,"shaftReferenceJ",0);angle=read(n,"angle",0);temperature=read(n,"temperature",25);shaftJ=read(n,"shaftJ",0);outputJ=read(n,"outputJ",0);lossJ=read(n,"lossJ",0);
        driveSourceJ=read(n,"driveSourceJ",0);driveRotorJ=read(n,"driveRotorJ",0);clutchSlipJ=read(n,"clutchSlipJ",0);frictionJ=read(n,"frictionJ",0);
        armatureL=read(n,"armatureL",0);armatureDampingJ=read(n,"armatureDampingJ",0);armatureStructureJ=read(n,"armatureStructureJ",0);armatureAuditJ=read(n,"armatureAuditJ",0);
        if(armatureL<0||armatureDampingJ<0||armatureAuditJ<0)throw new IllegalArgumentException("Invalid armature magnetic state");
        for(int j=0;j<phases;j++){armatureCurrent[j]=read(n,"armatureCurrent"+j,0);if(armatureL==0&&armatureCurrent[j]!=0)throw new IllegalArgumentException("Armature current without inductance");}
        peakVoltage=read(n,"peakVoltage",0);peakCurrent=read(n,"peakCurrent",0);
        String legacyFault=n.getString("fault");tripSample=n.getCompound("tripSample").copy();thermalTripSample=n.getCompound("thermalTripSample").copy();
        // Migrate collectors latched by the removed automatic protections.
        if(java.util.Set.of("OVERVOLTAGE","OVERCURRENT","OVERHEAT","TIME STEP / FREQUENCY").contains(legacyFault))enabled=true;
        else if(!legacyFault.isEmpty()){fault=legacyFault;enabled=false;}
        if(temperature< -100||lossJ<0||peakVoltage<0||peakCurrent<0)throw new IllegalArgumentException("Invalid armature state");
        if(temperature>=160){
            if(thermalTripSample.isEmpty()){
                // A restored game save has no evidence of the original step.
                thermalTripSample.putString("origin","restored_hot_state");
                thermalTripSample.putDouble("temperatureAfter",temperature);
                thermalTripSample.putDouble("lossTotalJ",lossJ);
            }
        }
    }
    private static double read(CompoundTag n,String k,double fallback){if(!n.contains(k,99))return fallback;return number(n,k);}
    void clearMechanicalSample(){active=false;rpm=field=reaction=0;driveInputs=java.util.List.of();driveWork=new AcShaftDrive.Work[0];frictionNm=0;resetFieldWindow();}
    private void resetFieldWindow(){fieldMin=Double.POSITIVE_INFINITY;fieldMax=Double.NEGATIVE_INFINITY;fieldIntegral=fieldSquaredIntegral=fieldTime=0;resolvedExcitation=false;java.util.Arrays.fill(emfSquaredIntegral,0);}
    void mechanicalSample(double rpm,double inertia,double field,double resistance){
        if(!Double.isFinite(rpm)||Math.abs(rpm)>30000||!Double.isFinite(inertia)||inertia<=0||!Double.isFinite(field)||Math.abs(field)>1e5||!Double.isFinite(resistance)||resistance<=0)throw new IllegalArgumentException("Invalid shaft sample");
        double nextOmega=AlternatorPhysics.omega(rpm);
        // The external shaft owns the tick-boundary state. Its signed energy
        // transfer is explicit rather than hidden by overwriting rotor speed.
        double sampledEnergy=.5*inertia*nextOmega*nextOmega;
        shaftSyncJ+=sampledEnergy-shaftReferenceJ;
        shaftReferenceJ=sampledEnergy;angularImpulse=0;
        if(!Double.isFinite(shaftSyncJ))throw new ArithmeticException("Invalid shaft synchronization");
        double nextL=resistance/phases*ARMATURE_TIME_CONSTANT;
        if(!Double.isFinite(nextL)||nextL<=0)throw new IllegalArgumentException("Invalid armature inductance");
        if(armatureL!=nextL){double before=armatureEnergy();armatureL=nextL;armatureStructureJ+=armatureEnergy()-before;}
        this.rpm=rpm;this.inertia=inertia;this.field=field;this.resistance=resistance;active=true;reaction=0;virtualOmega=startOmega=nextOmega;
        configureDrive(java.util.List.of(),0);
        resetFieldWindow();
    }
    void substepExcitation(double value){
        if(!Double.isFinite(value)||Math.abs(value)>1e5)throw new ArithmeticException("Invalid substep excitation");
        field=value;resolvedExcitation=true;
    }
    void configureDrive(java.util.List<AcShaftDrive.Input> inputs,double friction){
        if(!Double.isFinite(friction)||friction<0||inputs.size()>16)throw new IllegalArgumentException("Invalid shaft friction or source count");
        driveInputs=java.util.List.copyOf(inputs);driveWork=new AcShaftDrive.Work[inputs.size()];java.util.Arrays.fill(driveWork,AcShaftDrive.Work.ZERO);
        frictionNm=friction;tickFrictionJ=tickAngle=0;
    }
    AcShaftDrive.Result driveResult(){return new AcShaftDrive.Result(virtualOmega*30/Math.PI,reaction,java.util.Arrays.asList(driveWork.clone()),tickFrictionJ,tickAngle);}
    private double armatureEnergy(){double e=0;for(int j=0;j<phases;j++)e+=.5*armatureL*armatureCurrent[j]*armatureCurrent[j];return e;}
    double reactionTorque(){return reaction;}
    String timelineSample(){
        var s=new StringBuilder("rpm=").append(rpm).append(" virtual_rpm=").append(virtualOmega*30/Math.PI)
            .append(" field=").append(field).append(" angle_rad=").append(angle).append(" torque_Nm=").append(reaction)
            .append(" enabled=").append(enabled).append(" active=").append(active).append(" temperature_C=").append(temperature)
            .append(" shaft_J=").append(shaftJ).append(" output_J=").append(outputJ).append(" loss_J=").append(lossJ).append(" unresolved_J=").append(unresolvedJ);
        s.append(" midpoint_rpm=").append(midpointOmega*30/Math.PI).append(" kinetic_delta_J=").append(kineticDeltaJ)
            .append(" shaft_sync_J=").append(shaftSyncJ).append(" numerical_dissipation_J=").append(integrationLossJ).append(" energy_residual_J=").append(energyResidualJ);
        s.append(" armature_L_H=").append(armatureL).append(" armature_stored_J=").append(armatureEnergy()).append(" armature_damping_J=").append(armatureDampingJ).append(" armature_structure_J=").append(armatureStructureJ).append(" armature_audit_J=").append(armatureAuditJ);
        s.append(" drive_source_J=").append(driveSourceJ).append(" drive_rotor_J=").append(driveRotorJ).append(" clutch_slip_J=").append(clutchSlipJ).append(" friction_J=").append(frictionJ);
        for(int j=0;j<driveInputs.size();j++){var d=driveInputs.get(j);var w=driveWork[j];s.append(" drive").append(j).append("_source_rpm=").append(d.sourceRpm()).append(" drive").append(j).append("_target_rpm=").append(d.targetRpm()).append(" drive").append(j).append("_limit_Nm=").append(d.limitNm()).append(" drive").append(j).append("_impulse_Nms=").append(w.impulse()).append(" drive").append(j).append("_slip_J=").append(w.slipJ());}
        if(wires!=null)for(int j=0;j<wires.length;j++){
            var w=wires[j];
            s.append(" phase").append(j).append("_V=").append(w.voltage()).append(" phase").append(j).append("_A=").append(-w.exportCurrent())
                .append(" phase").append(j).append("_emf_V=").append(w.k*midpointOmega);
        }return s.toString();
    }

    @Override int requiredSubsteps(){double speed=Math.abs(rpm);for(var d:driveInputs)speed=Math.max(speed,Math.abs(d.targetRpm()));return active?Math.min(512,(int)Math.ceil(AlternatorPhysics.hz(speed,poles)*1.00001)):1;}
    @Override void configurePanel(CompoundTag n){
        if(n.getBoolean("reset")){if(!fault.isEmpty()){if(Math.abs(rpm)>1)throw new IllegalArgumentException("Stop shaft before clearing numerical fault");fault="";enabled=false;}tripSample=new CompoundTag();thermalTripSample=new CompoundTag();peakVoltage=peakCurrent=0;return;}
        int next=n.getInt("poles");
        if(!AlternatorPhysics.validPoles(next))throw new IllegalArgumentException("Invalid pole count");
        if(next!=poles&&Math.abs(rpm)>1)throw new IllegalArgumentException("Stop shaft before changing pole count");
        poles=next;enabled=n.getBoolean("enabled")&&fault.isEmpty();
    }
    @Override void build(EmbeddedCircuitAccess b){
        b.setTerminalCount(EmbeddedGeneratorDevices.terminals(type));
        rotor=new RotorEquation(b.terminals());wires=new ArmaturePhase[phases];
        b.addComponent(rotor);
        for(int j=0;j<phases;j++){
            var end=b.terminalNode(phases==1?1:delta?(j+1)%3:3);
            wires[j]=new ArmaturePhase(j,b.terminalNode(j),end);
            meters[j]=new SignalSampler();b.addComponent(wires[j]);
        }
    }
    /** Current unknown x>0 exports electrical power. The winding equation is
     * V=k*omega_mid-R*x, and all phases share one mechanical momentum equation.
     * Eliminating omega_mid gives a passive positive-semidefinite reflected
     * impedance dt/(2J)*k*k^T, not a switched current clamp. */
    private final class ArmaturePhase extends CouplingNode implements IStaticResidual {
        private final IElectricNode positive,negative;
        private final int phase;private double k,r=1e8,impedance=1e8,historyRhs;
        ArmaturePhase(int phase,IElectricNode positive,IElectricNode negative){this.phase=phase;this.positive=positive;this.negative=negative;}
        @Override public boolean isSource(){return true;}
        @Override public java.util.List<INode> affectedNodes(){return java.util.List.of(this);}
        @Override public void addStaticResidual(IResidualAdder a){a.add(index,historyRhs);}
        @Override public java.util.Collection<IElectricNode> coupledNodes(){return java.util.List.of(positive,negative);}
        @Override public void couple(IAdmittanceAdder a){
            a.add(index,index,-impedance);
            a.add(index,positive.getIndex(),-1);a.add(index,negative.getIndex(),1);
            a.add(positive.getIndex(),index,-1);a.add(negative.getIndex(),index,1);
            a.add(index,rotor.getIndex(),k);a.add(rotor.getIndex(),index,k);
        }
        void configure(double nextK,double nextR,double dt){
            double inductive=armatureL/dt,nextImpedance=nextR+inductive;
            historyRhs=-inductive*armatureCurrent[phase];
            if(!Double.isFinite(nextImpedance)||!Double.isFinite(historyRhs))throw new ArithmeticException("Invalid armature companion");
            if(network!=null){
                network.alterConductanceMatrix(index,index,impedance-nextImpedance);
                network.alterConductanceMatrix(index,rotor.getIndex(),nextK-k);
                network.alterConductanceMatrix(rotor.getIndex(),index,nextK-k);
            }
            k=nextK;r=nextR;impedance=nextImpedance;
        }
        double voltage(){return positive.getVoltage()-negative.getVoltage();}
        double exportCurrent(){return getStateValue();}
    }
    /** Implicit midpoint rotor: J*(omega1-omega0)=-dt*sum(k*x).
     * The MNA solution satisfies kinetic energy change = -dt*omega_mid*sum(k*x),
     * including regeneration and signed reversal through zero RPM. */
    private final class RotorEquation extends CouplingNode implements IOuterHook,IStaticResidual,ISolverHook {
        private final java.util.List<IElectricNode> terminals;
        private double diagonal=1,rhs,dt,previousAngle,omega0,theta=.5,driveSlope,extraSlope;
        private boolean on;
        RotorEquation(java.util.List<IElectricNode> terminals){this.terminals=java.util.List.copyOf(terminals);}
        @Override public boolean isSource(){return true;}
        @Override public java.util.Collection<IElectricNode> coupledNodes(){return terminals;}
        @Override public java.util.List<INode> affectedNodes(){return java.util.List.of(this);}
        @Override public void couple(IAdmittanceAdder a){a.add(index,index,diagonal);}
        @Override public void addStaticResidual(IResidualAdder a){a.add(index,rhs);}
        @Override public boolean safeguardedNewton(){return true;}
        private double shaftTorque(double omega){double t=AcShaftDrive.brake(omega,frictionNm,driveSlope);for(var d:driveInputs)t+=AcShaftDrive.torque(d,omega,driveSlope);return t;}
        private double slopeAt(double omega){
            double slope=frictionNm>0&&driveSlope*Math.abs(omega)<frictionNm?driveSlope:0;
            for(var d:driveInputs){
                double slip=(d.targetOmega()-omega)*Math.signum(d.targetRpm());
                if(slip>0&&driveSlope*slip<d.limitNm())slope+=driveSlope;
            }
            return slope;
        }
        @Override public void startIteration(int iteration){
            if(!active||driveSlope==0)return;
            // The bounded monotone law is piecewise linear. Use the actual
            // tangent to avoid dozens of fixed-point iterations each substep.
            double next=slopeAt(getStateValue());
            network.alterConductanceMatrix(index,index,next-extraSlope);
            diagonal+=next-extraSlope;extraSlope=next;
        }
        @Override public void addResidual(IResidualAdder a){if(active&&driveSlope>0){double omega=getStateValue();a.add(index,-(shaftTorque(omega)+extraSlope*omega));}}
        @Override public void preSolve(){
            dt=network.getDeltaTime();on=active&&enabled&&fault.isEmpty()&&dt>0&&Double.isFinite(dt);previousAngle=angle;
            omega0=active?virtualOmega:0;
            if(on&&AlternatorPhysics.hz(omega0*30/Math.PI,poles)*dt>.05)throw new ArithmeticException("Armature sampling interval inadequate");
            // Freeze electromagnetic coefficient at a predicted mid-angle;
            // electrical current and angular velocity themselves solve together.
            double midAngle=Math.IEEEremainder(angle+omega0*poles*.25*dt,2*Math.PI);
            double[] coefficients=new double[phases];double stiffness=0;
            double r=on?resistance/phases:1e8;
            for(int j=0;j<phases;j++){coefficients[j]=on?AlternatorPhysics.coefficient(field,phases,j,midAngle):0;stiffness+=coefficients[j]*coefficients[j]/(r+armatureL/dt);}
            // For very stiff dissipative shaft loads, an implicit theta step
            // prevents midpoint sign ringing. Its discrete dissipation is
            // reported separately, never silently added to copper heat.
            double gamma=on?dt*stiffness/inertia:0;
            int count=frictionNm>0?1:0;for(var d:driveInputs)if(d.limitNm()>0&&d.targetRpm()!=0)count++;
            // The extra shaft tangent contributes at most 2J/dt (theta>=.5).
            // Include that bound in the monotonicity estimate for passive loads.
            double combinedGamma=gamma+(active&&count>0?2:0);
            theta=combinedGamma>2?1-1/combinedGamma:.5;
            double base=active?inertia/(theta*dt):1;
            driveSlope=active&&count>0?base/count:0;extraSlope=slopeAt(omega0);
            double nextDiagonal=base+extraSlope;
            rhs=active?base*omega0:0;
            if(!Double.isFinite(nextDiagonal)||!Double.isFinite(rhs))throw new ArithmeticException("Invalid implicit rotor equation");
            network.alterConductanceMatrix(index,index,nextDiagonal-diagonal);diagonal=nextDiagonal;
            for(int j=0;j<phases;j++)wires[j].configure(coefficients[j],r,dt);
        }
        @Override public void postUpperSolve(){
            if(!network.isConverged()){
                angle=previousAngle;
                for(int j=0;j<phases;j++){meters[j].reset();readings[j]=null;}return;
            }
            midpointOmega=active?getStateValue():omega0;
            double work=0,output=0,heat=0,torque=0,magneticDelta=0,magneticDamping=0;
            double[] nextCurrent=new double[phases];
            for(int j=0;j<phases;j++){
                var w=wires[j];double v=w.voltage(),x=w.exportCurrent();
                double copper=w.r*x*x*dt,shaft=w.k*midpointOmega*x*dt,export=v*x*dt;
                if(!Double.isFinite(v)||!Double.isFinite(x)||!Double.isFinite(copper)||!Double.isFinite(shaft)||!Double.isFinite(export))throw new ArithmeticException("Invalid implicit armature sample");
                double di=x-armatureCurrent[j];nextCurrent[j]=x;
                magneticDelta+=armatureL*di*(armatureCurrent[j]+.5*di);
                magneticDamping+=.5*armatureL*di*di;
                work+=shaft;output+=export;heat+=copper;torque+=w.k*x;
                if(on){var next=meters[j].add(v,x,dt);if(next!=null)readings[j]=next;
                    peakVoltage=Math.max(peakVoltage,Math.abs(v));peakCurrent=Math.max(peakCurrent,Math.abs(x));}
                else {meters[j].reset();readings[j]=null;}
            }
            // Never recover a tiny momentum change by subtracting two nearly
            // equal large angular velocities (catastrophic cancellation).
            double electromagneticImpulse=on?-dt*torque:0;
            double driveImpulse=0,sourceWork=0,rotorWork=0,slipWork=0;
            var accepted=new AcShaftDrive.Work[driveInputs.size()];
            for(int j=0;j<accepted.length;j++){var w=AcShaftDrive.work(driveInputs.get(j),midpointOmega,driveSlope,dt);accepted[j]=w;driveImpulse+=w.impulse();sourceWork+=w.sourceJ();rotorWork+=w.rotorJ();slipWork+=w.slipJ();}
            double brakeImpulse=active?AcShaftDrive.brake(midpointOmega,frictionNm,driveSlope)*dt:0;
            double brakeWork=-brakeImpulse*midpointOmega;
            double impulse=electromagneticImpulse+driveImpulse+brakeImpulse;
            double deltaOmega=active?impulse/inertia:0;
            double omega1=omega0+deltaOmega;
            double deltaK=active?impulse*Math.fma(.5,deltaOmega,omega0):0;
            double numericLoss=active?(theta-.5)*impulse*deltaOmega:0;
            double armatureError=Math.abs(work-output-heat-magneticDelta-magneticDamping);
            double error=Math.abs(deltaK+work+numericLoss+brakeWork-rotorWork)+armatureError+Math.abs(sourceWork-rotorWork-slipWork);
            double scale=Math.max(1,Math.abs(deltaK)+Math.abs(work)+Math.abs(output)+heat+Math.abs(rotorWork)+brakeWork+Math.abs(sourceWork)+Math.abs(magneticDelta)+magneticDamping);
            if(!Double.isFinite(error)||!Double.isFinite(omega1)||error>1e-5*scale+1e-6)
                throw new ArithmeticException("Implicit armature energy residual "+error+" J");
            double oldTemperature=temperature,nextTemperature=temperature+heat/12000;
            if(!Double.isFinite(nextTemperature)||!Double.isFinite(shaftJ+work)||!Double.isFinite(outputJ+output)||!Double.isFinite(lossJ+heat))
                throw new ArithmeticException("Nonfinite virtual armature ledger");
            if(active){fieldMin=Math.min(fieldMin,field);fieldMax=Math.max(fieldMax,field);fieldIntegral+=field*dt;fieldSquaredIntegral+=field*field*dt;fieldTime+=dt;for(int j=0;j<phases;j++){double emf=wires[j].k*midpointOmega;emfSquaredIntegral[j]+=emf*emf*dt;}}
            if(active){virtualOmega=omega1;double motion=.5*(omega0+omega1)*dt;tickAngle+=motion;angle=Math.IEEEremainder(angle+motion*poles*.5,2*Math.PI);angularImpulse+=electromagneticImpulse;reaction=angularImpulse/.05;shaftReferenceJ=.5*inertia*virtualOmega*virtualOmega;}
            for(int j=0;j<accepted.length;j++)driveWork[j]=driveWork[j].add(accepted[j]);
            driveSourceJ+=sourceWork;driveRotorJ+=rotorWork;clutchSlipJ+=slipWork;frictionJ+=brakeWork;tickFrictionJ+=brakeWork;
            // Sum actual absolute equation defects, not fictitious heat or output.
            // Only accepted substeps contribute; checkpoint retries restore this ledger.
            if(!Double.isFinite(armatureAuditJ+armatureError))throw new ArithmeticException("Nonfinite armature audit");
            System.arraycopy(nextCurrent,0,armatureCurrent,0,phases);armatureDampingJ+=magneticDamping;armatureAuditJ+=armatureError;
            kineticDeltaJ=deltaK;energyResidualJ=error;integrationLossJ+=numericLoss;shaftJ+=work;outputJ+=output;lossJ+=heat;temperature=nextTemperature;
            if(temperature>=160&&thermalTripSample.isEmpty()){
                thermalTripSample.putString("origin","solved_game_step");
                thermalTripSample.putDouble("temperatureBefore",oldTemperature);
                thermalTripSample.putDouble("temperatureAfter",temperature);
                thermalTripSample.putDouble("lossDeltaJ",heat);
                thermalTripSample.putDouble("lossTotalJ",lossJ);
                thermalTripSample.putDouble("stepSeconds",dt);
            }
        }
    }
    @Override void endTick(long tick){temperature=25+(temperature-25)*Math.exp(-.05/180);}
    @Override CompoundTag snapshot(){
        var n=new CompoundTag();n.putInt("poles",poles);n.putBoolean("enabled",enabled);n.putString("fault",fault);n.putDouble("angle",angle);n.putDouble("temperature",temperature);n.putDouble("shaftJ",shaftJ);n.putDouble("unresolvedJ",unresolvedJ);n.putDouble("integrationLossJ",integrationLossJ);n.putDouble("shaftSyncJ",shaftSyncJ);n.putDouble("driveSourceJ",driveSourceJ);n.putDouble("driveRotorJ",driveRotorJ);n.putDouble("clutchSlipJ",clutchSlipJ);n.putDouble("frictionJ",frictionJ);n.putDouble("shaftReferenceJ",shaftReferenceJ);n.putDouble("outputJ",outputJ);n.putDouble("lossJ",lossJ);n.putDouble("peakVoltage",peakVoltage);n.putDouble("peakCurrent",peakCurrent);
        n.putDouble("armatureL",armatureL);n.putDouble("armatureDampingJ",armatureDampingJ);n.putDouble("armatureStructureJ",armatureStructureJ);n.putDouble("armatureAuditJ",armatureAuditJ);for(int j=0;j<phases;j++)n.putDouble("armatureCurrent"+j,armatureCurrent[j]);
        n.put("tripSample",tripSample.copy());n.put("thermalTripSample",thermalTripSample.copy());saved.put("IEDGenerator",n);return saved.copy();
    }
    @Override CompoundTag apiPanel(){
        var n=new CompoundTag();n.putString("kind","generator_ac");n.putString("connection",phases==1?"1~":delta?"DELTA":"STAR");n.putString("fault",fault);n.putInt("poles",poles);n.putInt("phases",phases);n.putBoolean("enabled",enabled);n.putBoolean("active",active&&enabled&&fault.isEmpty());n.putDouble("rpm",rpm);n.putDouble("hz",AlternatorPhysics.hz(rpm,poles));n.putDouble("field",field);n.putDouble("angle",Math.toDegrees(angle));n.putDouble("reactionTorque",reaction);n.putDouble("resistance",resistance/phases);n.putDouble("temperature",temperature);n.putDouble("mechanicalJ",shaftJ);n.putDouble("electricalJ",outputJ);n.putDouble("lossJ",lossJ);n.putDouble("unresolvedJ",unresolvedJ);n.putDouble("integrationLossJ",integrationLossJ);n.putDouble("shaftSyncJ",shaftSyncJ);n.putDouble("driveSourceJ",driveSourceJ);n.putDouble("driveRotorJ",driveRotorJ);n.putDouble("clutchSlipJ",clutchSlipJ);n.putDouble("frictionJ",frictionJ);n.putDouble("virtualRpm",virtualOmega*30/Math.PI);n.putDouble("energyResidualJ",energyResidualJ);n.putDouble("peakVoltage",peakVoltage);n.putDouble("peakCurrent",peakCurrent);n.putString("sequence",rpm>=0?"ABC":"ACB");
        n.putBoolean("resolvedExcitation",resolvedExcitation);if(fieldTime>0){n.putDouble("fieldMin",fieldMin);n.putDouble("fieldMax",fieldMax);n.putDouble("fieldMean",fieldIntegral/fieldTime);n.putDouble("fieldRms",Math.sqrt(fieldSquaredIntegral/fieldTime));
            n.putBoolean("alternatingExcitation",fieldMin<0&&fieldMax>0);
            for(int j=0;j<phases;j++)n.putDouble("emfWindowRms"+j,Math.sqrt(emfSquaredIntegral[j]/fieldTime));
        }
        n.putDouble("armatureInductance",armatureL);n.putDouble("armatureStoredJ",armatureEnergy());n.putDouble("armatureDampingJ",armatureDampingJ);n.putDouble("armatureStructureJ",armatureStructureJ);n.putDouble("armatureAuditJ",armatureAuditJ);
        n.put("tripSample",tripSample.copy());n.put("thermalTripSample",thermalTripSample.copy());n.putDouble("openCircuitRms",Math.abs(field*AlternatorPhysics.omega(rpm))/phases);
        if(wires!=null)for(int j=0;j<wires.length;j++){var reading=readings[j];if(reading!=null){var m=reading.reading();n.putDouble("v"+j,m.rmsVolts());n.putDouble("i"+j,m.rmsAmps());n.putDouble("w"+j,m.activeWatts());if(Double.isFinite(reading.frequency()))n.putDouble("measuredHz"+j,reading.frequency());}}
        return n;
    }
}
