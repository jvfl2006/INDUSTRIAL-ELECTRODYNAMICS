package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import net.minecraft.nbt.CompoundTag;
/** Averaged two-direction VSC equivalent. Input conducts through a real balanced
 * resistive admittance; output uses current-limited voltage ports. This is not
 * a switch-level MMC, PLL, or independently controlled reactive-power model. */
final class EmbeddedHvdcConverter extends EmbeddedPersistentGridDevice.Built {
    private static final double EFF=.97,OPEN=1e9;
    final HvdcRating rating;
    private boolean formed,enabled,acToDc=true,measured;private int compensation;private final ValveHealth valves;private final ReactiveCompanion.State[] reactiveHistory=new ReactiveCompanion.State[6];private EmbeddedTrapezoidalReactiveWire[] reactive;private double reactiveLoss,reactiveVar,reactiveEnergy;
    private String fault="",status="UNFORMED";
    private double acTarget,dcTarget,hz=60,angle,stored,loss,inputJ,outputJ,unresolved,temp=25;
    private double acV,dcV,acI,dcI,inputW,outputW,lastDemand,acInputEnvelope,dcInputEnvelope,elapsed;
    private IElectricNode[] ac;private IElectricNode dcP,dcN,neutral;
    private EmbeddedInverterPortWire[] acPorts;private EmbeddedInverterPortWire dcPort;
    private EmbeddedMonitoredResistance[] acLoads;private EmbeddedMonitoredResistance dcLoad;
    EmbeddedHvdcConverter(HvdcRating r,CompoundTag root){
        super(root);rating=r;acTarget=r.ac;dcTarget=r.dc;valves=new ValveHealth(r.valves());java.util.Arrays.fill(reactiveHistory,ReactiveCompanion.State.ZERO);
        var n=root.getCompound("IEDHvdc");if(n.contains("schema",3)){
            if(n.getInt("schema")!=1)throw new IllegalArgumentException("Unknown HVDC schema");
            formed=n.getBoolean("formed");enabled=formed&&n.getBoolean("enabled");acToDc=n.getBoolean("acToDc");fault=n.getString("fault");
            acTarget=number(n,"acTarget");dcTarget=number(n,"dcTarget");hz=number(n,"hz");angle=number(n,"angle");stored=number(n,"storedJ");
            compensation=n.getInt("compensation");if(compensation< -1||compensation>1)throw new IllegalArgumentException("Compensation");
            reactiveLoss=n.contains("reactiveLoss",99)?number(n,"reactiveLoss"):0;
            if(n.contains("valveHistory",9)){var list=n.getList("valveHistory",10);if(list.size()!=valves.count())throw new IllegalArgumentException("Valve count");for(int j=0;j<list.size();j++){var m=list.getCompound(j);valves.restore(j,number(m,"temperature"),number(m,"damage"));}}
            if(n.contains("reactiveHistory",9)){var list=n.getList("reactiveHistory",10);if(list.size()!=6)throw new IllegalArgumentException("Reactive bank count");for(int j=0;j<6;j++){var m=list.getCompound(j);reactiveHistory[j]=new ReactiveCompanion.State(number(m,"voltage"),number(m,"current"));}}
            loss=number(n,"lossJ");inputJ=number(n,"inputJ");outputJ=number(n,"outputJ");unresolved=number(n,"unresolvedJ");temp=number(n,"temperature");
            if(acTarget<1||acTarget>r.ac||dcTarget<1||dcTarget>r.dc||hz<1||hz>400||stored<0||stored>r.capacity()||loss<0||inputJ<0||outputJ<0||unresolved<0)throw new IllegalArgumentException("HVDC state out of range");
        }
    }
    private void trip(String why){if(fault.isEmpty())fault=why;enabled=false;status="TRIPPED";}
    @Override void configurePanel(CompoundTag n){
        if(n.contains("replaceValve",3)){
            int j=n.getInt("replaceValve");
            if(!formed||enabled||stored>1||j<0||j>=valves.count()||valves.temperature(j)>60||valves.damage(j)<=0)throw new IllegalArgumentException("Stop, discharge and cool a worn valve first");
            valves.restore(j,25,0);return;
        }
        if(n.getBoolean("reset")){if(valves.failed()>0)throw new IllegalArgumentException("Failed valve modules require replacement");if(temp>60||valves.maxTemperature()>70)throw new IllegalArgumentException("Cool station first");enabled=false;fault="";return;}
        if(n.getBoolean("stop")){enabled=false;return;}
        if(n.contains("compensation",3)){int q=n.getInt("compensation");if(q< -1||q>1)throw new IllegalArgumentException("Compensation");if(!formed)throw new IllegalArgumentException("Unformed station");compensation=q;return;}
        if(!formed)throw new IllegalArgumentException("Complete physical valve hall first");if(valves.failed()>0)throw new IllegalArgumentException("Failed valve modules");
        boolean dir=n.getBoolean("acToDc");double a=number(n,"acTarget"),d=number(n,"dcTarget"),f=number(n,"hz");
        if(a<1||a>rating.ac||d<1||d>rating.dc||f<1||f>400)throw new IllegalArgumentException("Station rating exceeded");
        if(dir!=acToDc&&(enabled||stored>1))throw new IllegalArgumentException("Stop and discharge before reversing power flow");
        acToDc=dir;acTarget=a;dcTarget=d;hz=f;enabled=n.getBoolean("enabled")&&fault.isEmpty();
    }
    @Override int requiredSubsteps(){return enabled?(int)Math.ceil(hz*1.00001):1;}
    @Override void build(EmbeddedCircuitAccess b){
        b.setTerminalCount(5);ac=new IElectricNode[3];neutral=b.addInternalNode();dcP=b.terminalNode(3);dcN=b.terminalNode(4);
        acPorts=new EmbeddedInverterPortWire[3];acLoads=new EmbeddedMonitoredResistance[3];
        for(int j=0;j<3;j++){ac[j]=b.terminalNode(j);acPorts[j]=new EmbeddedInverterPortWire(ac[j],neutral);b.addWire(acPorts[j]);acLoads[j]=new EmbeddedMonitoredResistance(OPEN,ac[j],neutral){};b.addWire(acLoads[j]);}
        dcPort=new EmbeddedInverterPortWire(dcP,dcN);b.addWire(dcPort);dcLoad=new Controller(dcP,dcN);b.addWire(dcLoad);
        b.connect(1e9f,neutral,dcN);
        reactive=new EmbeddedTrapezoidalReactiveWire[6];
        for(int j=0;j<6;j++){
            final int index=j;var k=j<3?ReactiveCompanion.Kind.CAPACITOR:ReactiveCompanion.Kind.INDUCTOR;
            double value=reactiveValue(j),r=OPEN;
            reactive[j]=new EmbeddedTrapezoidalReactiveWire(k,value,r,reactiveHistory[j],ac[j%3],neutral,true){
                @Override protected void onSolved(double v,double i,double dt,ReactiveCompanion.State s){reactiveHistory[index]=getNode1()==ac[index%3]?s:new ReactiveCompanion.State(-s.voltage(),-s.current());reactiveLoss+=Math.max(0,(v-s.voltage())*i*dt);}
            };
            b.addWire(reactive[j]);
        }
    }
    private double reactiveValue(int j){return j<3?ReactiveBankSizing.capacitance(rating.ac,60,rating.watts*.10):ReactiveBankSizing.inductance(rating.ac,60,rating.watts*.10);}
    private double bankResistance(){return Math.max(.01,rating.ac*rating.ac/(rating.watts*.1)*.005);}
    private double line(){double a=ac[0].getVoltage(),b=ac[1].getVoltage(),c=ac[2].getVoltage();return Math.sqrt(((a-b)*(a-b)+(b-c)*(b-c)+(c-a)*(c-a))/3);}
    private double res(double volts,double power){return Math.max(.001,volts*volts/Math.max(.001,power));}
    private final class Controller extends EmbeddedMonitoredResistance implements IOuterHook {
        double dt,budget,reserved;
        Controller(IElectricNode a,IElectricNode b){super(OPEN,a,b);}
        @Override public void preSolve(){
            dt=network.getDeltaTime();if(!(dt>0)||!Double.isFinite(dt))return;
            budget=stored;reserved=0;
            boolean run=formed&&enabled&&fault.isEmpty();
            if(run&&hz*dt>.05){trip("TIME STEP");run=false;}
            double desired=Math.min(rating.watts,Math.max(0,lastDemand/EFF+(rating.capacity()*.65-stored)/.25));
            double acR=OPEN,dcR=OPEN;
            if(run&&acToDc&&acInputEnvelope>rating.ac*.05)acR=Math.max(res(acInputEnvelope,desired),acInputEnvelope/(Math.sqrt(3)*rating.amps));
            if(run&&!acToDc&&dcInputEnvelope>rating.dc*.05)dcR=Math.max(res(dcInputEnvelope,desired),dcInputEnvelope/rating.amps);
            for(var l:acLoads)l.setResistance(acR);setResistance(dcR);
            for(int j=0;j<6;j++){boolean selected=run&&(j<3?compensation==1:compensation==-1);reactive[j].configureBranch(reactiveValue(j),selected?bankResistance():OPEN);}
            double acPeak=acTarget*Math.sqrt(2.0/3),dcPeak=dcTarget;
            double acLimit=run&&!acToDc?IndustrialConversion.outputLimit(budget,EFF,dt,acPeak,3,rating.amps,rating.watts):0;
            double dcLimit=run&&acToDc?Math.min(rating.amps,IndustrialConversion.outputLimit(budget,EFF,dt,dcPeak,1,rating.amps,rating.watts)):0;
            for(int j=0;j<3;j++){double target=acPeak*Math.sin(angle-j*2*Math.PI/3);acPorts[j].configure(acLimit>0?target:0,Math.max(.01,rating.ac*.005/rating.amps),acLimit);reserved+=Math.abs(target)*acLimit*dt;}
            dcPort.configure(dcLimit>0?dcPeak:0,Math.max(.01,rating.dc*.005/rating.amps),dcLimit);reserved+=dcPeak*dcLimit*dt;
            angle=Math.IEEEremainder(angle+2*Math.PI*hz*dt,2*Math.PI);
            status=!formed?"UNFORMED":!fault.isEmpty()?"TRIPPED":!run?"STOPPED":stored<1?"PRECHARGE":"TRANSFER";
        }
        @Override public void postUpperSolve(){
            if(!(dt>0)||!Double.isFinite(dt))return;elapsed+=dt;
            if(!isConverged()){double next=ConverterEnergy.afterUnresolvedExport(budget,reserved,EFF);unresolved+=budget-next;stored=next;measured=false;return;}
            double vdc=dcP.getVoltage()-dcN.getVoltage(),vac=line();
            if(!Double.isFinite(vdc)||!Double.isFinite(vac)){trip("INVALID SOLUTION");return;}
            dcInputEnvelope=Math.max(0,vdc);acInputEnvelope=Math.max(vac,acInputEnvelope*Math.exp(-dt/.05));
            double acLoad=0,acAbsorb=0,acExport=0,dcLoadW=Math.max(0,internalPower()),dcOut=dcPort.internalPower(),maxI=0;
            for(int j=0;j<3;j++){acLoad+=Math.max(0,acLoads[j].internalPower());double w=acPorts[j].internalPower();acAbsorb+=Math.max(0,w);acExport+=Math.max(0,-w);maxI=Math.max(maxI,Math.abs(acPorts[j].orientedCurrent())+Math.abs(acLoads[j].current()));}
            double drawn=(acLoad+dcLoadW+acAbsorb+Math.max(0,dcOut))*dt;
            double exported=(acExport+Math.max(0,-dcOut))*dt;
            boolean run=formed&&enabled&&fault.isEmpty();
            double accepted=run?(acToDc?acLoad:dcLoadW)*dt:0;
            var step=ConverterEnergy.step(budget,rating.capacity(),accepted,exported,EFF);
            stored=step.storedJ();if(exported>step.deliveredJ()+1e-4){unresolved+=exported-step.deliveredJ();trip("ENERGY DEFICIT");}
            double heat=step.dissipatedJ()+Math.max(0,drawn-accepted);
            double[] armCurrent=new double[6];for(int j=0;j<3;j++){double i=acPorts[j].orientedCurrent()+(acLoads[j].getNode1()==ac[j]?acLoads[j].current():-acLoads[j].current());armCurrent[j]=Math.max(0,i);armCurrent[j+3]=Math.max(0,-i);}
            valves.step(heat,armCurrent,rating.amps*Math.sqrt(2),dt,Math.max(1000,rating.watts*.06/valves.count()),temp);
            reactiveVar=run?-compensation*rating.watts*.1*Math.pow(vac/rating.ac,2):0;
            loss+=heat;inputJ+=drawn;outputJ+=exported;
            // Separate coolant mass and valve mass; heat enters valve histories only.
            temp+=(valves.maxTemperature()-temp)*Math.min(1,dt/15);
            acV=vac;dcV=vdc;acI=maxI;dcI=Math.abs(dcPort.orientedCurrent()+(getNode1()==dcP?current():-current()));inputW=drawn/dt;outputW=exported/dt;measured=true;lastDemand=outputW;
            if(vac>rating.ac*1.15||Math.abs(vdc)>rating.dc*1.05||vdc< -rating.dc*.02)trip("VOLTAGE / POLARITY");
            if(maxI>rating.amps*Math.sqrt(2)*1.2||dcI>rating.amps*1.2||exported/dt>rating.watts*1.1)trip("OVERCURRENT");
            if(temp>105||valves.maxTemperature()>125)trip("VALVE TEMPERATURE");if(valves.failed()>0)trip("VALVE MODULE FAILED");
        }
    }
    @Override void endTick(long tick){
        // Bleed the stopped buffer; losses are explicitly booked.
        if(!enabled||!formed){double bleed=stored*(1-Math.exp(-.05/1.5));stored-=bleed;loss+=bleed;temp+=bleed/Math.max(10000,rating.watts*.06);}
        temp=25+(temp-25)*Math.exp(-.05/(formed?30:180));if(elapsed<.05)valves.step(0,new double[6],rating.amps,.05-elapsed,Math.max(1000,rating.watts*.06/valves.count()),temp);reactiveEnergy=0;for(int j=0;j<6;j++)reactiveEnergy+=ReactiveCompanion.energy(j<3?ReactiveCompanion.Kind.CAPACITOR:ReactiveCompanion.Kind.INDUCTOR,reactiveValue(j),reactiveHistory[j]);elapsed=0;
    }
    @Override CompoundTag snapshot(){var n=saved.getCompound("IEDHvdc");n.putInt("schema",1);n.putBoolean("formed",formed);n.putBoolean("enabled",enabled);n.putBoolean("acToDc",acToDc);n.putString("fault",fault);n.putDouble("acTarget",acTarget);n.putDouble("dcTarget",dcTarget);n.putDouble("hz",hz);n.putDouble("angle",angle);n.putDouble("storedJ",stored);n.putDouble("lossJ",loss);n.putDouble("inputJ",inputJ);n.putDouble("outputJ",outputJ);n.putDouble("unresolvedJ",unresolved);n.putDouble("temperature",temp);n.putInt("compensation",compensation);n.putDouble("reactiveLoss",reactiveLoss);
        var list=new net.minecraft.nbt.ListTag();for(int j=0;j<valves.count();j++){var m=new CompoundTag();m.putDouble("temperature",valves.temperature(j));m.putDouble("damage",valves.damage(j));list.add(m);}n.put("valveHistory",list);
        var history=new net.minecraft.nbt.ListTag();for(var s:reactiveHistory){var m=new CompoundTag();m.putDouble("voltage",s.voltage());m.putDouble("current",s.current());history.add(m);}n.put("reactiveHistory",history);
        saved.put("IEDHvdc",n);return saved.copy();}
    @Override CompoundTag apiPanel(){var n=saved.getCompound("IEDHvdc").copy();n.remove("IEDFootprint");n.remove("reactiveHistory");n.putBoolean("formed",formed);n.putBoolean("enabled",enabled);n.putBoolean("acToDc",acToDc);n.putString("fault",fault);n.putDouble("acTarget",acTarget);n.putDouble("dcTarget",dcTarget);n.putDouble("hz",hz);n.putDouble("storedJ",stored);n.putDouble("lossJ",loss);n.putDouble("inputJ",inputJ);n.putDouble("outputJ",outputJ);n.putDouble("unresolvedJ",unresolved);n.putDouble("temperature",temp);n.putInt("compensation",compensation);n.putDouble("reactiveLoss",reactiveLoss);n.putDouble("reactiveEnergy",reactiveEnergy);n.putDouble("estimatedVar",reactiveVar);n.putDouble("valveMaxT",valves.maxTemperature());n.putDouble("valveMaxDamage",valves.maxDamage());n.putInt("failedValves",valves.failed());
        var list=new net.minecraft.nbt.ListTag();for(int j=0;j<valves.count();j++){var m=new CompoundTag();m.putDouble("temperature",valves.temperature(j));m.putDouble("damage",valves.damage(j));list.add(m);}n.put("valveHistory",list);n.putString("kind","hvdc");n.putString("status",status);n.putString("device",rating.id);n.putDouble("acRating",rating.ac);n.putDouble("dcRating",rating.dc);n.putDouble("watts",rating.watts);n.putDouble("amps",rating.amps);n.putDouble("capacityJ",rating.capacity());n.putInt("valves",rating.valves());n.putInt("capacitors",rating.capacitors());n.putInt("coolers",rating.coolers);n.putInt("tiers",rating.tiers);n.putBoolean("measured",measured);if(measured){n.putDouble("acV",acV);n.putDouble("dcV",dcV);n.putDouble("acI",acI);n.putDouble("dcI",dcI);n.putDouble("inputW",inputW);n.putDouble("outputW",outputW);}return n;}
}
