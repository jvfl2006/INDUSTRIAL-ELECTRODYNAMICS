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
final class ConverterModel {
    private final ConverterKind kind;
    private InverterInput inverterInput;
    private CompoundTag pendingInverter;
    private volatile boolean formed,fault,enabled,reverse;
    private volatile double requestedRms,frequency,storedJ;
    private volatile boolean inverterLive;
    private volatile String faultCode,startupStatus;
    private volatile double faultMeasured,faultLimit;
    private void trip(String code,double measured,double limit){if(!fault){faultCode=code;faultMeasured=measured;faultLimit=limit;}fault=true;enabled=false;inverterLive=false;}
    private static final double EFFICIENCY=.94;
    private double rms(){return requestedRms>0?requestedRms:24;}
    private double hz(){return frequency>0?frequency:60;}
    private double capacity(){return kind().ac==4?5000:2000;}
    private volatile double heat,lossJ,load,unresolvedJ;
    private double solvedThermalSeconds;
    private volatile Snapshot snapshot;
    private List<PowerDiodeWire> diodes;
    private IElectricNode[] ac;
    private IElectricNode positive,negative;
    private InverterPortWire[] outputs;
    private PowerDiodeWire inputDiode;
    private volatile double outputWatts;
    private volatile Currents currents;
    private record Currents(double[] rms,double[] peak){}
    private record Snapshot(MeasurementWindow.Reading dc,double ac1,double ac2,double ac3,double lossW,double inputW){}
    ConverterModel(ConverterKind kind){this.kind=kind;}
    ConverterKind kind(){return kind;}
    void buildCircuit(CircuitBuilder b){buildCircuit(new PowerGridCircuitAccess(b));}
    void buildCircuit(io.github.jvfl2006.industrialelectrodynamics.api.CircuitConstruction<org.patryk3211.powergrid.electricity.sim.node.IElectricNode,org.patryk3211.powergrid.electricity.sim.AbstractElectricWire,org.patryk3211.powergrid.electricity.sim.node.INode> b){
        if(inverterInput!=null)pendingInverter=inverterInput.saveDynamics();inverterInput=null;
        var k=kind();b.setTerminalCount(k.terminals());
        ac=new IElectricNode[k.ac];for(int j=0;j<k.ac;j++)ac[j]=b.terminalNode(j);
        positive=b.terminalNode(k.ac);negative=b.terminalNode(k.ac+1);
        var internal=b.addInternalNode();
        if(k.inverter){
            inputDiode=new PowerDiodeWire(RectifierCircuit.INDUSTRIAL_DIODE,positive,internal);b.addWire(inputDiode);
            outputs=new InverterPortWire[k.ac-1];
            var neutral=ac[k.ac-1];
            for(int j=0;j<outputs.length;j++){outputs[j]=new InverterPortWire(ac[j],neutral);b.addWire(outputs[j]);}
            // High resistance numerical reference link, not PE or a galvanic isolation claim.
            b.connect(1e8f,negative,neutral);
            inverterInput=new InverterInput(internal,negative);if(pendingInverter!=null){inverterInput.loadDynamics(pendingInverter);pendingInverter=null;}b.addWire(inverterInput);return;
        }
        diodes=RectifierCircuit.bridge(RectifierCircuit.INDUSTRIAL_DIODE,internal,negative,ac);
        for(var d:diodes)b.addWire(d);
        b.addWire(new OutputMeter(internal,positive));
    }
    public void configure(CompoundTag t){
        if(t.getBoolean("reset")){if(heat>=25)throw new IllegalArgumentException("Converter must cool before reset");fault=false;faultCode="";faultMeasured=0;faultLimit=0;enabled=false;return;}
        if(kind().inverter){
            double v=t.getDouble("volts"),f=t.getDouble("hz");
            if(!Double.isFinite(v)||v<1||v>1000)throw new IllegalArgumentException("Inverter RMS voltage must be 1-1000 V");
            if(!Double.isFinite(f)||f<1||f>200)throw new IllegalArgumentException("Inverter frequency must be 1-200 Hz");
            requestedRms=v;frequency=f;reverse=t.getBoolean("reverse");enabled=t.getBoolean("enabled")&&!fault;
        }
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
            if(getNetwork()==null||!isConverged()){dc.reset();elapsed=ab2=bc2=ca2=lossEnergy=0;snapshot=null;return;}
            double dt=getNetwork().getDeltaTime(),i=getNode1()==internal?current():-current();
            double v=positive.getVoltage()-negative.getVoltage();
            if(!Double.isFinite(i)||!Double.isFinite(v)||!Double.isFinite(dt)||dt<=0){dc.reset();elapsed=ab2=bc2=ca2=lossEnergy=0;snapshot=null;return;}
            double losses=Math.max(0,internalPower());
            for(var d:diodes)losses+=Math.max(0,d.internalPower());
            if(!Double.isFinite(losses))return;
            lossJ=Math.min(1e15,lossJ+losses*dt);
            load=Math.max(0,Math.min(1,load+(Math.min(1,Math.abs(i)/kind().amps)-load)*Math.min(1,dt*3)));
            updateHeat(losses*dt,dt);
            if(heat>=100)trip("RECT-001 OVERHEAT",heat,100);
            else if(Math.abs(i)>kind().amps*4)trip("RECT-002 OVERCURRENT A",Math.abs(i),kind().amps*4);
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
    private final class InverterInput extends InverterPortWire implements IOuterHook {
        private final SignalSampler dc=new SignalSampler();
        private double angle,lastBus,stepBudget,elapsed,ab2,bc2,ca2,lossEnergy,outEnergy,plannedExportJ;
        private final InverterStartup startup=new InverterStartup();
        private boolean activeStep;
        private final InverterProtection protection=new InverterProtection(outputs.length);
        private final double[] i2=new double[outputs.length],iPeak=new double[outputs.length];
        InverterInput(IElectricNode p,IElectricNode n){super(p,n);}
        CompoundTag saveDynamics(){var t=new CompoundTag();t.putDouble("angle",angle);t.putDouble("lastBus",lastBus);t.putLongArray("startup",PersistentStateArrays.encode(startup.state()));t.putLongArray("protection",PersistentStateArrays.encode(protection.state()));return t;}
        void loadDynamics(CompoundTag t){double a=t.getDouble("angle"),v=t.getDouble("lastBus");angle=Double.isFinite(a)?a:0;lastBus=Double.isFinite(v)?Math.max(0,v):0;startup.restore(PersistentStateArrays.decode(t.getLongArray("startup")));protection.restore(PersistentStateArrays.decode(t.getLongArray("protection")));}
        @Override public void preSolve(){
            if(getNetwork()==null)return;
            double dt=getNetwork().getDeltaTime();
            if(!Double.isFinite(dt)||dt<=0){
                activeStep=false;inverterLive=false;plannedExportJ=0;stepBudget=Math.max(0,storedJ);
                for(var w:outputs)w.configure(0,.05,0);
                configure(0,1e9,0);clearWindow();return;
            }
            boolean requested=formed&&enabled&&!fault;
            if(requested&&hz()*dt>.050000001)trip("INV-005 TIME STEP Hz",hz(),.05/dt);
            activeStep=formed&&enabled&&!fault;
            stepBudget=Math.max(0,storedJ);
            if(!activeStep)startup.reset();
            var cmd=activeStep?startup.command(lastBus,stepBudget,capacity(),rms(),outputs.length==3,kind().amps,EFFICIENCY,dt):
                    new InverterStartup.Command(0,0,formed?"OFF":"CABINET INCOMPLETE");
            startupStatus=cmd.status();
            double peak=cmd.peak();
            double limit=activeStep&&peak>.01?InverterProtection.budgetLimit(stepBudget,EFFICIENCY,dt,outputs.length,peak,kind().amps):0;
            inverterLive=activeStep&&peak>.01&&limit>.001;
            plannedExportJ=0;
            for(int j=0;j<outputs.length;j++){
                double offset=(reverse?1:-1)*j*2*Math.PI/3;
                double target=inverterLive?peak*Math.sin(angle+offset):0;
                outputs[j].configure(target,.05,inverterLive?limit:0);
                plannedExportJ+=(Math.abs(target)*limit+InverterProtection.CONDUCTION_R*limit*limit*EFFICIENCY)*dt;
            }
            angle=Math.IEEEremainder(angle+2*Math.PI*hz()*dt,2*Math.PI);
            double chargeA=cmd.chargeA();
            double resistance=chargeA>0?Math.max(.05,lastBus/chargeA):1e9;
            configure(0,resistance,chargeA>0?kind().amps:0);
        }
        private void clearWindow(){
            dc.reset();elapsed=ab2=bc2=ca2=lossEnergy=outEnergy=0;
            java.util.Arrays.fill(i2,0);java.util.Arrays.fill(iPeak,0);
            snapshot=null;currents=null;outputWatts=0;
        }
        private void abandonExport(){
            double next=ConverterEnergy.afterUnresolvedExport(stepBudget,plannedExportJ,EFFICIENCY);
            unresolvedJ=Math.min(1e15,unresolvedJ+Math.max(0,stepBudget-next));storedJ=next;
            inverterLive=false;clearWindow();
        }
        @Override public void postUpperSolve(){
            if(getNetwork()==null)return;
            double dt=getNetwork().getDeltaTime();
            if(!Double.isFinite(dt)||dt<=0){abandonExport();return;}
            if(!isConverged()){
                protection.clearShort();
                if(activeStep){
                    // Never credit an unresolved input. Reserve the maximum possible
                    // export of this step, so recovery cannot duplicate energy.
                    abandonExport();startupStatus="SOLVER RECOVERY";
                    if(startup.failed(dt))trip("INV-001 SOLVER TIMEOUT s",startup.failedSeconds(),InverterStartup.SOLVER_TIMEOUT);
                }else clearWindow();
                return;
            }
            double bus=positive.getVoltage()-negative.getVoltage(),i=orientedCurrent();
            if(!Double.isFinite(bus)||!Double.isFinite(i)){abandonExport();if(activeStep)trip("INV-006 INVALID DC SAMPLE",0,0);return;}
            lastBus=Math.max(0,bus);
            double delivered=0,absorbed=0,conduction=0;
            InverterProtection.Fault outputFault=null;
            for(int j=0;j<outputs.length;j++){
                var w=outputs[j];
                double power=w.internalPower();
                if(!Double.isFinite(power)){abandonExport();trip("INV-002 INVALID AC POWER",0,0);return;}
                delivered+=Math.max(0,-power)*dt;absorbed+=Math.max(0,power)*dt;
                double amps=w.orientedCurrent(),v=ac[j].getVoltage()-ac[ac.length-1].getVoltage();
                if(!Double.isFinite(amps)||!Double.isFinite(v)){abandonExport();trip("INV-002 INVALID AC POWER",0,0);return;}
                i2[j]+=amps*amps*dt;iPeak[j]=Math.max(iPeak[j],Math.abs(amps));
                if(inverterLive)conduction+=InverterProtection.conductionJ(Math.min(w.currentLimit(),Math.abs(amps)),dt);
                var f=protection.sample(j,w.target(),v,amps,w.currentLimit(),kind().amps,dt,inverterLive);
                if(outputFault==null&&f!=null)outputFault=f;
            }
            double inputPower=internalPower();
            if(!Double.isFinite(inputPower)){abandonExport();if(activeStep)trip("INV-006 INVALID DC SAMPLE",0,0);return;}
            double input=Math.max(0,inputPower)*dt,dumped=0;
            if(!formed||!enabled||fault){dumped=input;input=0;}
            var step=ConverterEnergy.step(stepBudget,capacity(),input,delivered,EFFICIENCY,conduction);
            storedJ=step.storedJ();
            if(activeStep)startup.solved(dt,(delivered+conduction*EFFICIENCY)/dt);
            if(delivered>step.deliveredJ()+1e-5){trip("INV-003 ENERGY DEFICIT J",delivered,step.deliveredJ());lossJ=Math.min(1e15,lossJ+storedJ);storedJ=0;}
            double losses=step.dissipatedJ()+absorbed+dumped+Math.max(0,inputDiode.internalPower())*dt;
            lossJ=Math.min(1e15,lossJ+losses);
            double maxI=0;for(var w:outputs)maxI=Math.max(maxI,Math.abs(w.current()));
            load=Math.max(0,Math.min(1,load+(Math.min(1,maxI/kind().amps)-load)*Math.min(1,dt*3)));
            updateHeat(losses,dt);
            if(outputFault!=null)trip(outputFault.code()+" "+(char)('A'+outputFault.phase()),outputFault.measured(),outputFault.limit());
            if(heat>=100)trip("INV-004 OVERHEAT",heat,100);
            double ab=ac[0].getVoltage()-ac[1].getVoltage();
            double bc=ac.length==4?ac[1].getVoltage()-ac[2].getVoltage():0;
            double ca=ac.length==4?ac[2].getVoltage()-ac[0].getVoltage():0;
            elapsed+=dt;ab2+=ab*ab*dt;bc2+=bc*bc*dt;ca2+=ca*ca*dt;lossEnergy+=losses;outEnergy+=delivered-absorbed;
            var s=dc.add(bus,i,dt);
            if(s!=null&&elapsed>0){
                outputWatts=outEnergy/elapsed;
                double[] rmsI=new double[outputs.length];
                for(int j=0;j<outputs.length;j++)rmsI[j]=Math.sqrt(i2[j]/elapsed);
                currents=new Currents(rmsI,iPeak.clone());
                java.util.Arrays.fill(i2,0);java.util.Arrays.fill(iPeak,0);
                snapshot=new Snapshot(s.reading(),Math.sqrt(ab2/elapsed),Math.sqrt(bc2/elapsed),Math.sqrt(ca2/elapsed),lossEnergy/elapsed,s.reading().activeWatts());
                elapsed=ab2=bc2=ca2=lossEnergy=outEnergy=0;
            }
        }
    }
    private synchronized void updateHeat(double joules,double dt){
        if(!Double.isFinite(joules)||joules<0||!Double.isFinite(dt)||dt<=0)return;
        double k=.03+.10*load,decay=-Math.expm1(-k*dt);
        heat=Math.max(0,Math.min(500,heat*(1-decay)+(joules/dt)/(250*k)*decay));
        solvedThermalSeconds+=dt;
    }
    void endTick(){
        synchronized(this){
            double missing=Math.max(0,.05-solvedThermalSeconds);
            if(missing>0){heat*=Math.exp(-(.03+.10*load)*missing);load*=Math.exp(-3*missing);}
            if(solvedThermalSeconds<=0){snapshot=null;currents=null;outputWatts=0;inverterLive=false;}
            solvedThermalSeconds=0;
        }
    }
    void readState(CompoundTag t){
        var n=t.getCompound("IEDConverter");fault=n.getBoolean("fault");faultCode=n.getString("faultCode");faultMeasured=n.getDouble("faultMeasured");faultLimit=n.getDouble("faultLimit");enabled=n.getBoolean("enabled")&&!fault;reverse=n.getBoolean("reverse");
        double v=n.getDouble("volts"),f=n.getDouble("hz"),j0=n.getDouble("storedJ");requestedRms=Double.isFinite(v)&&v>=1&&v<=1000?v:24;frequency=Double.isFinite(f)&&f>=1&&f<=200?f:60;storedJ=Double.isFinite(j0)?Math.max(0,Math.min(capacity(),j0)):0;
        double h=n.getDouble("heat"),j=n.getDouble("lossJ");heat=Double.isFinite(h)?Math.max(0,Math.min(500,h)):0;lossJ=Double.isFinite(j)?Math.max(0,j):0;double u=n.getDouble("unresolvedJ");unresolvedJ=Double.isFinite(u)?Math.max(0,u):0;
        formed=n.getBoolean("formed");double ld=n.getDouble("load"),st=n.getDouble("solvedThermalSeconds");load=Double.isFinite(ld)?Math.max(0,Math.min(1,ld)):0;solvedThermalSeconds=Double.isFinite(st)?Math.max(0,Math.min(.05,st)):0;if(n.contains("dynamics",10)){pendingInverter=n.getCompound("dynamics").copy();if(inverterInput!=null){inverterInput.loadDynamics(pendingInverter);pendingInverter=null;}}
    }
    void writeState(CompoundTag t){
        var n=new CompoundTag();n.putBoolean("fault",fault);n.putString("faultCode",faultCode==null?"":faultCode);n.putDouble("faultMeasured",faultMeasured);n.putDouble("faultLimit",faultLimit);n.putBoolean("enabled",enabled);n.putBoolean("reverse",reverse);n.putDouble("volts",rms());n.putDouble("hz",hz());n.putDouble("storedJ",storedJ);n.putDouble("heat",heat);n.putDouble("lossJ",lossJ);n.putDouble("unresolvedJ",unresolvedJ);n.putBoolean("formed",formed);n.putDouble("load",load);n.putDouble("solvedThermalSeconds",solvedThermalSeconds);if(inverterInput!=null)n.put("dynamics",inverterInput.saveDynamics());else if(pendingInverter!=null)n.put("dynamics",pendingInverter.copy());t.put("IEDConverter",n);
    }
    void formed(boolean value){formed=value;}
    boolean fault(){return fault;}
    int fan(){return formed?(int)Math.min(3,Math.ceil(Math.max(load,Math.min(1,heat/80))*3)):0;}
    public CompoundTag panelData(){
        var t=new CompoundTag();t.putString("kind","converter");t.putString("device",kind().id);t.putBoolean("formed",formed);t.putBoolean("fault",fault);t.putString("faultCode",faultCode==null?"":faultCode);t.putDouble("faultMeasured",faultMeasured);t.putDouble("faultLimit",faultLimit);t.putDouble("heat",heat);t.putDouble("load",load);t.putDouble("rating",kind().amps);t.putDouble("lossJ",lossJ);t.putDouble("unresolvedJ",unresolvedJ);t.putInt("phases",kind().inverter?(kind().ac==4?3:1):kind().ac);t.putBoolean("inverter",kind().inverter);t.putBoolean("enabled",enabled);t.putBoolean("live",inverterLive);t.putString("startupStatus",startupStatus==null?"WAITING FOR SAMPLES":startupStatus);t.putBoolean("reverse",reverse);t.putDouble("volts",rms());t.putDouble("hz",hz());t.putDouble("storedJ",storedJ);t.putDouble("capacityJ",capacity());t.putDouble("outputW",outputWatts);
        var c=currents;if(c!=null){t.putBoolean("acCurrentMeasured",true);for(int j=0;j<c.rms().length;j++){t.putDouble("acRms"+j,c.rms()[j]);t.putDouble("acPeak"+j,c.peak()[j]);}}
        var s=snapshot;if(s!=null){PanelData.putReading(t,s.dc());t.putDouble("ab",s.ac1());t.putDouble("bc",s.ac2());t.putDouble("ca",s.ac3());t.putDouble("lossW",s.lossW());t.putDouble("inputW",s.inputW());}return t;
    }
}
