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
    private Phase[] wires;
    EmbeddedAcGenerator(String type,CompoundTag root){
        super(root);this.type=type;phases=type.equals(EmbeddedGeneratorDevices.AC_SINGLE)?1:3;delta=type.equals(EmbeddedGeneratorDevices.AC_DELTA);
        var n=root.getCompound("IEDGenerator");
        if(n.contains("poles",3)){poles=n.getInt("poles");if(!AlternatorPhysics.validPoles(poles))throw new IllegalArgumentException("Invalid poles");}
        if(n.contains("enabled",1))enabled=n.getBoolean("enabled");
        angle=read(n,"angle",0);temperature=read(n,"temperature",25);shaftJ=read(n,"shaftJ",0);outputJ=read(n,"outputJ",0);lossJ=read(n,"lossJ",0);
        voltageLimit=read(n,"voltageLimit",36000);currentLimit=read(n,"currentLimit",800);fault=n.getString("fault");
        if(temperature< -100||lossJ<0||voltageLimit<1||voltageLimit>550000||currentLimit<1||currentLimit>4000)throw new IllegalArgumentException("Invalid armature state");
    }
    private static double read(CompoundTag n,String k,double fallback){if(!n.contains(k,99))return fallback;return number(n,k);}
    void clearMechanicalSample(){active=false;rpm=field=inertia=reaction=0;}
    void mechanicalSample(double rpm,double inertia,double field,double resistance){
        if(!Double.isFinite(rpm)||Math.abs(rpm)>30000||!Double.isFinite(inertia)||inertia<=0||!Double.isFinite(field)||Math.abs(field)>1e5||!Double.isFinite(resistance)||resistance<=0)throw new IllegalArgumentException("Invalid shaft sample");
        this.rpm=rpm;this.inertia=inertia;this.field=field;this.resistance=resistance;active=true;reaction=0;
    }
    double reactionTorque(){return reaction;}
    @Override int requiredSubsteps(){return active?Math.min(512,(int)Math.ceil(AlternatorPhysics.hz(rpm,poles)*1.00001)):1;}
    @Override void configurePanel(CompoundTag n){
        if(n.getBoolean("reset")){if(temperature>70||Math.abs(rpm)>1)throw new IllegalArgumentException("Stop and cool armature before reset");fault="";enabled=false;return;}
        int next=n.getInt("poles");double v=number(n,"voltageLimit"),i=number(n,"currentLimit");
        if(!AlternatorPhysics.validPoles(next)||v<1||v>550000||i<1||i>4000)throw new IllegalArgumentException("Invalid output configuration");
        if(next!=poles&&Math.abs(rpm)>1)throw new IllegalArgumentException("Stop shaft before changing pole count");
        poles=next;voltageLimit=v;currentLimit=i;enabled=n.getBoolean("enabled")&&fault.isEmpty();
    }
    @Override void build(EmbeddedCircuitAccess b){
        b.setTerminalCount(EmbeddedGeneratorDevices.terminals(type));wires=new Phase[phases];
        for(int j=0;j<phases;j++){var end=b.terminalNode(phases==1?1:delta?(j+1)%3:3);wires[j]=new Phase(j,b.terminalNode(j),end);b.addWire(wires[j]);}
    }
    private void trip(String reason){if(fault.isEmpty())fault=reason;enabled=false;}
    private final class Phase extends AbstractElectricWire implements IOuterHook,IStaticResidual,ITimeAwareWire {
        final int phase;double theta=angle,g=1e-9,history,k,r,dt;int orientation=1;boolean on;
        final SignalSampler sampler=new SignalSampler();SignalSampler.Snapshot reading;
        Phase(int phase,IElectricNode a,IElectricNode b){super(a,b);this.phase=phase;}
        @Override public boolean isSource(){return true;}
        @Override public double conductance(){return g;}
        @Override public void preSolve(){
            dt=getDeltaTime();double old=g;g=1e-9;history=0;on=false;
            if(active&&Double.isFinite(dt)&&dt>0){
                if(AlternatorPhysics.hz(rpm,poles)*dt>.05)trip("TIME STEP / FREQUENCY");
                theta=AlternatorPhysics.advance(theta,rpm,poles,dt);if(phase==0)angle=theta;
                if(enabled&&fault.isEmpty()){
                    k=AlternatorPhysics.coefficient(field,phases,phase,theta);
                    // Effective damping limits impulsive rotor acceleration in a discrete step.
                    r=Math.max(1e-6,resistance/phases)+k*k*dt/inertia;
                    g=1/r;history=-orientation*g*k*AlternatorPhysics.omega(rpm);on=true;
                }
            }
            if(network!=null&&old!=g)network.updateConductance(this,g-old);
        }
        @Override public void addStaticResidual(IResidualAdder rhs){if(node1.getIndex()>=0)rhs.add(node1.getIndex(),-history);if(node2.getIndex()>=0)rhs.add(node2.getIndex(),history);}
        @Override public double current(){return network==null||network.isLeaf(node1)||network.isLeaf(node2)?0:super.current()+history;}
        @Override public void flipNodes(){super.flipNodes();orientation=-orientation;history=-history;}
        @Override public void postUpperSolve(){
            if(!on||!isConverged()||network.isLeaf(node1)||network.isLeaf(node2)){sampler.reset();reading=null;return;}
            double i=orientation*current(),v=orientation*potentialDifference();
            if(!Double.isFinite(i)||!Double.isFinite(v)){trip("INVALID SOLVER SAMPLE");return;}
            var work=AlternatorPhysics.work(k,rpm,i,r,dt);
            shaftJ+=work.shaftJ();outputJ+=-v*i*dt;lossJ+=work.heatJ();reaction+=work.torque()*dt/.05;
            temperature+=work.heatJ()/12000;
            var next=sampler.add(v,-i,dt);if(next!=null)reading=next;
            if(Math.abs(v)>voltageLimit*Math.sqrt(2))trip("OVERVOLTAGE");
            else if(Math.abs(i)>currentLimit*Math.sqrt(2))trip("OVERCURRENT");
            else if(temperature>=160)trip("OVERHEAT");
        }
    }
    @Override void endTick(long tick){temperature=25+(temperature-25)*Math.exp(-.05/180);}
    @Override CompoundTag snapshot(){
        var n=new CompoundTag();n.putInt("poles",poles);n.putBoolean("enabled",enabled);n.putString("fault",fault);n.putDouble("angle",angle);n.putDouble("temperature",temperature);n.putDouble("shaftJ",shaftJ);n.putDouble("outputJ",outputJ);n.putDouble("lossJ",lossJ);n.putDouble("voltageLimit",voltageLimit);n.putDouble("currentLimit",currentLimit);
        saved.put("IEDGenerator",n);return saved.copy();
    }
    @Override CompoundTag apiPanel(){
        var n=new CompoundTag();n.putString("kind","generator_ac");n.putString("connection",phases==1?"1~":delta?"DELTA":"STAR");n.putString("fault",fault);n.putInt("poles",poles);n.putInt("phases",phases);n.putBoolean("enabled",enabled);n.putBoolean("active",active&&enabled&&fault.isEmpty());n.putDouble("rpm",rpm);n.putDouble("hz",AlternatorPhysics.hz(rpm,poles));n.putDouble("field",field);n.putDouble("angle",Math.toDegrees(angle));n.putDouble("reactionTorque",reaction);n.putDouble("resistance",resistance/phases);n.putDouble("temperature",temperature);n.putDouble("mechanicalJ",shaftJ);n.putDouble("electricalJ",outputJ);n.putDouble("lossJ",lossJ);n.putDouble("voltageLimit",voltageLimit);n.putDouble("currentLimit",currentLimit);n.putString("sequence",rpm>=0?"ABC":"ACB");
        if(wires!=null)for(int j=0;j<wires.length;j++){var reading=wires[j].reading;if(reading!=null){var m=reading.reading();n.putDouble("v"+j,m.rmsVolts());n.putDouble("i"+j,m.rmsAmps());n.putDouble("w"+j,m.activeWatts());if(Double.isFinite(reading.frequency()))n.putDouble("measuredHz"+j,reading.frequency());}}
        return n;
    }
}
