package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import net.minecraft.nbt.CompoundTag;

/** New family only. Rectifiers use actual six-pulse passive bridges. AC-AC uses
 * the same physical diode bridge at its input, a finite-energy averaged link
 * and an independently phased voltage port. No automatic earth reference.
 * DC link is an energy-equivalent buffer, not a switched semiconductor model. */
final class EmbeddedAdvancedConverter extends EmbeddedPersistentGridDevice.Built {
    private static final double EFF=.96,OPEN=1e9;
    private final ConverterKind kind;
    private boolean enabled,reverse,live,regulated;private double dcTarget;private EmbeddedInverterPortWire dcRegulator;
    private String fault="",status="OFF";
    private double volts,hz=60,angle,stored,loss,inputJ,outputJ,unresolved,temperature=25,lastBus,busEnvelope,lastOutputW;
    private double inV,inA,outV,outA,inputW,outputW,inputHz=Double.NaN,outputHz=Double.NaN,load;
    private boolean measured;private final ThreePhaseSync.Tracker firstTracker=new ThreePhaseSync.Tracker(),secondTracker=new ThreePhaseSync.Tracker();
    private boolean phaseShiftMeasured,sameSequence;private double phaseShift,phaseShiftError,secondaryFrequencyDifference,secondHz,secondV;
    private IElectricNode[] input,output;
    private List<EmbeddedPowerDiodeWire> diodes=List.of();
    private EmbeddedInverterPortWire[] ports;
    private final SignalSampler inMeter=new SignalSampler(true),outMeter=new SignalSampler(true);
    private double windowSeconds,windowInJ,windowOutJ;
    EmbeddedAdvancedConverter(ConverterKind kind,CompoundTag root){
        super(root);this.kind=kind;volts=Math.min(400,kind.acRating);dcTarget=kind.dcRating*.6;
        var t=root.getCompound("IEDConverter");
        if(t.contains("schema",3)){
            if(t.getInt("schema")!=1)throw new IllegalArgumentException("Unknown industrial converter state");
            enabled=t.getBoolean("enabled");reverse=t.getBoolean("reverse");regulated=kind.mode==ConverterKind.Mode.RECTIFY&&t.getBoolean("regulated");dcTarget=t.contains("dcTarget",99)?number(t,"dcTarget"):dcTarget;fault=t.getString("faultCode");
            volts=number(t,"volts");hz=number(t,"hz");angle=number(t,"angle");stored=number(t,"storedJ");loss=number(t,"lossJ");inputJ=number(t,"inputJ");outputJ=number(t,"outputJ");unresolved=number(t,"unresolvedJ");temperature=number(t,"temperature");
            lastBus=t.contains("lastBus",99)?number(t,"lastBus"):0;busEnvelope=t.contains("busEnvelope",99)?Math.max(0,number(t,"busEnvelope")):0;lastOutputW=t.contains("lastOutputW",99)?Math.max(0,number(t,"lastOutputW")):0;load=t.contains("load",99)?Math.max(0,Math.min(1,number(t,"load"))):0;
            if(volts<1||volts>kind.acRating||hz<1||hz>400||stored<0||stored>capacity()||dcTarget<1||dcTarget>kind.dcRating||loss<0||unresolved<0||temperature< -100)throw new IllegalArgumentException("Invalid industrial converter state");
        }
        if(!fault.isEmpty())enabled=false;
        status=idleStatus();
    }
    private String idleStatus(){return !fault.isEmpty()?"FAULT":enabled?"PRECHARGE":"OFF";}
    double capacity(){return IndustrialConversion.capacity(kind.watts);}
    private double resistance(){return Math.max(.002,kind.acRating*.005/kind.amps);}
    private void trip(String reason){if(fault.isEmpty())fault=reason;enabled=false;live=false;status="FAULT";}
    private void invalidateMeasurements(){
        measured=false;live=false;phaseShiftMeasured=false;firstTracker.reset();secondTracker.reset();
        inMeter.reset();outMeter.reset();windowSeconds=windowInJ=windowOutJ=0;load=0;
    }
    @Override void configurePanel(CompoundTag t){
        if(t.getBoolean("stop")){
            enabled=false;status=fault.isEmpty()?"OFF":"FAULT";invalidateMeasurements();return;
        }
        if(t.getBoolean("reset")){if(temperature>65)throw new IllegalArgumentException("Cool converter first");fault="";enabled=false;status="OFF";invalidateMeasurements();return;}
        double v=number(t,"volts"),f=number(t,"hz");
        if(v<1||v>kind.acRating||f<1||f>400)throw new IllegalArgumentException("Outside converter rating");
        boolean next=kind.mode==ConverterKind.Mode.RECTIFY&&t.getBoolean("regulated");
        if(next!=regulated&&(enabled||stored>1))throw new IllegalArgumentException("Disable and discharge before changing rectifier mode");
        double dc=t.contains("dcTarget",99)?number(t,"dcTarget"):dcTarget;
        if(dc<1||dc>kind.dcRating)throw new IllegalArgumentException("DC setpoint");
        boolean requested=t.getBoolean("enabled")&&fault.isEmpty(),rev=t.getBoolean("reverse");
        boolean changed=next!=regulated||dcTarget!=dc||volts!=v||hz!=f||reverse!=rev||enabled!=requested;
        if(changed)invalidateMeasurements();
        regulated=next;dcTarget=dc;volts=v;hz=f;reverse=rev;enabled=requested;
        if(changed||!enabled)status=idleStatus();
    }
    @Override int requiredSubsteps(){return enabled&&(kind.mode!=ConverterKind.Mode.RECTIFY||regulated)?(int)Math.ceil(hz*1.00001):1;}
    @Override void build(EmbeddedCircuitAccess b){
        b.setTerminalCount(kind.terminals());input=new IElectricNode[kind.inputCount()];output=new IElectricNode[kind.outputCount()];
        for(int j=0;j<input.length;j++)input[j]=b.terminalNode(j);
        for(int j=0;j<output.length;j++)output[j]=b.terminalNode(input.length+j);
        IElectricNode busP,busN;
        if(kind.mode!=ConverterKind.Mode.INVERT){
            busP=b.addInternalNode();busN=kind.mode==ConverterKind.Mode.RECTIFY?output[1]:b.addInternalNode();
            // Aggregate series semiconductor stacks. Ratings are gameplay
            // equivalent values rather than actual device switching ratings.
            var diode=new PowerDiode(Math.max(.8,kind.dcRating/1800),resistance(),1e-8);
            if(kind.twelvePulse()){
                var midpoint=b.addInternalNode();var both=new ArrayList<EmbeddedPowerDiodeWire>();
                both.addAll(EmbeddedRectifierCircuit.bridge(diode,busP,midpoint,input[0],input[1],input[2]));
                both.addAll(EmbeddedRectifierCircuit.bridge(diode,midpoint,busN,input[3],input[4],input[5]));
                diodes=List.copyOf(both);
            }else diodes=EmbeddedRectifierCircuit.bridge(diode,busP,busN,input);
            for(var d:diodes)b.addWire(d);
        }else{busP=input[0];busN=input[1];}
        if(kind.mode==ConverterKind.Mode.RECTIFY){
            dcRegulator=new EmbeddedInverterPortWire(output[0],output[1]);b.addWire(dcRegulator);
            var bypass=new EmbeddedMonitoredResistance(OPEN,busP,output[0]){};b.addWire(bypass);
            b.addWire(new Controller(busP,busN,busP,busN,true,bypass));return;
        }
        ports=new EmbeddedInverterPortWire[kind.phases];for(int j=0;j<ports.length;j++){ports[j]=new EmbeddedInverterPortWire(output[j],output[output.length-1]);b.addWire(ports[j]);}
        // Numerical reference, not a protective earth or certified insulation barrier.
        b.connect(1e8f,busN,output[output.length-1]);
        b.addWire(new Controller(busP,busN,busP,busN,false,null));
    }
    private double inputLineV(){return input[0].getVoltage()-input[1].getVoltage();}
    private double outputLineV(){return output[0].getVoltage()-output[1].getVoltage();}
    private double rectifierLoss(double dt){double sum=0;for(var d:diodes)sum+=Math.max(0,d.internalPower())*dt;return sum;}
    private double peakLine(IElectricNode[] nodes,int first,int count){double m=0;for(int j=first;j<first+count;j++)for(int k=j+1;k<first+count;k++)m=Math.max(m,Math.abs(nodes[j].getVoltage()-nodes[k].getVoltage()));return m;}
    private ThreePhaseSync.Vector vector(int start){return ThreePhaseSync.vector(input[start].getVoltage(),input[start+1].getVoltage(),input[start+2].getVoltage());}
    private void heat(double joules,double dt){
        loss+=joules;double thermal=Math.max(8000,kind.watts*.06),cooling=thermal/180;
        temperature=25+(temperature-25)*Math.exp(-dt/180)+joules/thermal;
        if(!Double.isFinite(temperature)||temperature>=120)trip("OVERHEAT");
    }
    private final class Controller extends AbstractElectricWire implements IOuterHook, ISolverHook {
        final IElectricNode positive,busP,busN;final boolean rectifier;final EmbeddedMonitoredResistance bypass;double budget,reserved,dt;boolean passive;
        private double requestedResistance=OPEN, currentCap=Double.MAX_VALUE, chord=1/OPEN;
        Controller(IElectricNode a,IElectricNode b,IElectricNode bp,IElectricNode bn,boolean rectifier,EmbeddedMonitoredResistance bypass){super(a,b);positive=a;busP=bp;busN=bn;this.rectifier=rectifier;this.bypass=bypass;}
        // Dissipative input branch: use a chord through the origin so the
        // solved current is bounded even when the rectified waveform rises
        // sharply between substeps. This branch never supplies energy.
        @Override public double conductance(){return chord;}
        @Override public double current(){
            if(network==null)return 0;
            double v=potentialDifference();
            return Math.copySign(Math.min(Math.abs(v)/requestedResistance,currentCap),v);
        }
        @Override public boolean reversibleTrialStamps(){return true;}
        @Override public void startIteration(int iteration){
            double v=potentialDifference();
            if(!Double.isFinite(v))return;
            double next=Math.min(1/requestedResistance,currentCap/Math.max(1e-30,Math.abs(v)));
            double previous=chord;chord=next;
            if(network!=null&&next!=previous)network.updateConductance(this,next-previous);
        }
        private void setInputResistance(double resistance,double cap){
            requestedResistance=resistance;currentCap=cap;startIteration(0);
        }
        @Override public void preSolve(){
            dt=network.getDeltaTime();live=false;budget=stored;reserved=0;
            if(!Double.isFinite(dt)||dt<=0)return;
            passive=rectifier&&!regulated;
            if(rectifier){
                bypass.setResistance(passive&&enabled&&fault.isEmpty()?resistance():OPEN);
                double target=Math.min(dcTarget,busEnvelope),limit=regulated&&enabled&&fault.isEmpty()?Math.min(kind.amps,IndustrialConversion.outputLimit(budget,EFF,dt,target,1,kind.amps,kind.watts)):0;
                dcRegulator.configure(limit>0?target:0,resistance(),limit);
                reserved=target*limit*dt;
            }
            if(passive){setInputResistance(OPEN,Double.MAX_VALUE);status=enabled?"RECTIFYING":idleStatus();return;}
            if(enabled&&hz*dt>.05)trip("FREQUENCY / TIME STEP");
            double targetPeak=IndustrialConversion.peak(volts,busEnvelope,kind.phases);
            double max=enabled&&fault.isEmpty()?IndustrialConversion.outputLimit(budget,EFF,dt,targetPeak,kind.phases,kind.amps,kind.watts):0;
            // Reserve strictly from the previous accepted link balance.
            if(!rectifier)for(int j=0;j<ports.length;j++){
                double target=targetPeak*Math.sin(angle+(reverse?1:-1)*j*2*Math.PI/3);
                ports[j].configure(max>0?target:0,resistance(),max);
                reserved+=Math.abs(target)*max*dt;
            }
            angle=Math.IEEEremainder(angle+2*Math.PI*hz*dt,2*Math.PI);
            live=rectifier?dcRegulator.currentLimit()>.001:max>.001;status=!enabled?idleStatus():live?"CONVERTING":"PRECHARGE";
            double desire=Math.min(kind.watts,Math.max(0,lastOutputW/EFF+(capacity()*.65-stored)/.2));
            // Instantaneous rectified voltage is a poor predictor around
            // zero crossings: a low sample followed by a rising waveform
            // previously produced excessive input current during precharge.
            boolean acInput=kind.mode!=ConverterKind.Mode.INVERT;
            double reference=acInput?busEnvelope:lastBus;
            double i=enabled&&fault.isEmpty()&&reference>1&&reference<=kind.dcRating?Math.min(kind.amps,desire/reference):0;
            setInputResistance(i>.001?Math.max(resistance(),reference/i):OPEN,
                acInput&&i>.001?i:Double.MAX_VALUE);
        }
        @Override public void postUpperSolve(){
            if(!Double.isFinite(dt)||dt<=0)return;
            if(!isConverged()){
                if(!passive){double next=ConverterEnergy.afterUnresolvedExport(budget,reserved,EFF);unresolved+=budget-next;stored=next;}
                invalidateMeasurements();status=fault.isEmpty()?"SOLVER RECOVERY":"FAULT";return;
            }
            double bus=busP.getVoltage()-busN.getVoltage(),i=getNode1()==positive?current():-current();
            double vi=inputLineV(),vo=outputLineV();
            if(!Double.isFinite(bus)||!Double.isFinite(i)||!Double.isFinite(vi)||!Double.isFinite(vo)){trip("INVALID SAMPLE");return;}
            lastBus=bus;busEnvelope=Math.max(Math.max(0,bus),busEnvelope*Math.exp(-dt/.12));
            double diodeLoss=rectifierLoss(dt),resLoss=Math.max(0,internalPower())*dt;
            double consumed,delivered,outputCurrent=i,inputCurrent=i;
            if(passive){
                double bypassI=bypass.getNode1()==busP?bypass.current():-bypass.current();
                outputCurrent=bypassI-dcRegulator.orientedCurrent();
                delivered=vo*outputCurrent*dt;double branchLoss=Math.max(0,bypass.internalPower())*dt+Math.max(0,dcRegulator.internalPower())*dt;
                consumed=delivered+diodeLoss+resLoss+branchLoss;
                heat(diodeLoss+resLoss+branchLoss,dt);live=enabled&&fault.isEmpty();
            }else{
                consumed=resLoss+diodeLoss;double absorbed=0;delivered=0;outputCurrent=rectifier?(bypass.getNode1()==busP?bypass.current():-bypass.current())-dcRegulator.orientedCurrent():-ports[0].orientedCurrent();
                for(var port:rectifier?new EmbeddedInverterPortWire[]{dcRegulator}:ports){double w=port.internalPower()*dt;delivered+=Math.max(0,-w);absorbed+=Math.max(0,w);}
                double bypassLoss=rectifier?Math.max(0,bypass.internalPower())*dt:0;
                consumed+=bypassLoss;
                // Actual drawn input is counted even when protection rejects it.
                double accepted=enabled&&fault.isEmpty()&&bus>0&&bus<=kind.dcRating?resLoss:0;
                var ledger=ConverterEnergy.step(budget,capacity(),accepted,delivered,EFF);
                stored=ledger.storedJ();if(delivered>ledger.deliveredJ()+1e-5){trip("ENERGY DEFICIT");unresolved+=delivered-ledger.deliveredJ();}
                heat(ledger.dissipatedJ()+diodeLoss+resLoss-accepted+absorbed+bypassLoss,dt);
                delivered-=absorbed;lastOutputW=Math.max(0,delivered/dt);
            }
            if(kind.mode!=ConverterKind.Mode.INVERT){
                // Actual AC terminal current: sum all connected bridge wires
                // with the terminal's passive sign convention.
                inputCurrent=0;double actual=0;for(var node:input){double phaseI=0;for(var d:diodes){if(d.getNode1()==node)phaseI+=d.current();else if(d.getNode2()==node)phaseI-=d.current();}
                    // Each secondary is electrically floating; do not subtract a reference on the other bridge.
                    int index=java.util.Arrays.asList(input).indexOf(node),reference=kind.twelvePulse()?index/3*3:0;
                    actual+=(node.getVoltage()-input[reference].getVoltage())*phaseI*dt;if(index==0)inputCurrent=phaseI;
                    if(Math.abs(phaseI)>kind.amps*Math.sqrt(2)*1.5)trip("AC INPUT OVERCURRENT");}
                consumed=actual;
                if(peakLine(input,0,kind.twelvePulse()?3:input.length)>kind.secondaryRating()*Math.sqrt(2)*1.1)trip("AC INPUT OVERVOLTAGE");
                if(kind.twelvePulse()){
                    if(peakLine(input,3,3)>kind.secondaryRating()*Math.sqrt(2)*1.1)trip("SECONDARY 2 OVERVOLTAGE");
                    var s1=firstTracker.sample(vector(0),dt);var s2=secondTracker.sample(vector(3),dt);
                    phaseShiftMeasured=s1.valid()&&s2.valid();
                    if(phaseShiftMeasured){
                        phaseShift=Math.toDegrees(ThreePhaseSync.delta(s2.angle(),s1.angle()));
                        // Each bridge repeats every 60 electrical degrees. An
                        // offset in the middle interleaves their ripple peaks.
                        phaseShiftError=Math.abs(Math.IEEEremainder(phaseShift-30,60));
                        secondHz=Math.abs(s2.hz());secondV=s2.volts();
                        secondaryFrequencyDifference=Math.abs(Math.abs(s1.hz())-secondHz);
                        sameSequence=Math.signum(s1.hz())==Math.signum(s2.hz());
                    }
                }
            }
            if(Math.abs(bus)>kind.dcRating*1.05)trip("DC OVERVOLTAGE");
            if(kind.mode==ConverterKind.Mode.INVERT&&bus< -kind.dcRating*.02)trip("DC INPUT POLARITY");
            if(Math.abs(i)>kind.amps*Math.sqrt(2)*1.5)trip("OVERCURRENT");
            if(rectifier&&Math.abs(vo*outputCurrent)>kind.watts*1.5)trip("OVERPOWER");
            if(rectifier&&Math.abs(outputCurrent)>kind.amps*1.1)trip("DC OVERCURRENT");
            if(rectifier&&Math.abs(vo)>kind.dcRating*1.05)trip("DC OUTPUT OVERVOLTAGE");
            if(!rectifier){
                if(peakLine(output,0,kind.phases==1?2:kind.phases)>kind.acRating*Math.sqrt(2)*1.1)trip("AC OUTPUT OVERVOLTAGE");
                for(var port:ports)if(Math.abs(port.current())>kind.amps*Math.sqrt(2)*1.05)trip("AC OVERCURRENT");
            }
            if(!Double.isFinite(inputJ+consumed)||!Double.isFinite(outputJ+delivered)||!Double.isFinite(loss)
                ||!Double.isFinite(stored)||!Double.isFinite(unresolved)||!Double.isFinite(temperature))
                throw new ArithmeticException("Nonfinite virtual converter energy ledger");
            inputJ+=consumed;outputJ+=delivered;windowInJ+=consumed;windowOutJ+=delivered;windowSeconds+=dt;
            var a=inMeter.add(vi,inputCurrent,dt);var z=outMeter.add(vo,outputCurrent,dt);
            if(a!=null&&z!=null&&windowSeconds>0){inV=a.reading().rmsVolts();inA=a.reading().rmsAmps();outV=z.reading().rmsVolts();outA=z.reading().rmsAmps();inputHz=a.frequency();outputHz=z.frequency();inputW=windowInJ/windowSeconds;outputW=windowOutJ/windowSeconds;load=Math.min(1,Math.abs(outputW)/kind.watts);measured=true;windowSeconds=windowInJ=windowOutJ=0;}
        }
    }
    @Override void endTick(long tick){if(!enabled&&stored>0){double j=stored*(1-Math.exp(-.05/1.5));stored-=j;heat(j,.05);}}
    @Override CompoundTag snapshot(){
        var t=new CompoundTag();t.putInt("schema",1);t.putBoolean("formed",true);t.putBoolean("enabled",enabled);t.putBoolean("reverse",reverse);t.putBoolean("regulated",regulated);t.putDouble("dcTarget",dcTarget);t.putBoolean("fault",!fault.isEmpty());t.putString("faultCode",fault);t.putDouble("volts",volts);t.putDouble("hz",hz);t.putDouble("angle",angle);t.putDouble("storedJ",stored);t.putDouble("lossJ",loss);t.putDouble("inputJ",inputJ);t.putDouble("outputJ",outputJ);t.putDouble("unresolvedJ",unresolved);t.putDouble("temperature",temperature);t.putDouble("heat",Math.max(0,temperature-25));t.putDouble("load",load);
        t.putDouble("lastBus",lastBus);t.putDouble("busEnvelope",busEnvelope);t.putDouble("lastOutputW",lastOutputW);
        saved.put("IEDConverter",t);return saved.copy();
    }
    @Override CompoundTag apiPanel(){
        var t=new CompoundTag();t.putString("kind","advanced_converter");t.putString("device",kind.id);t.putString("mode",kind.mode.name());t.putString("status",status);t.putString("faultCode",fault);t.putBoolean("enabled",enabled);t.putBoolean("reverse",reverse);t.putBoolean("regulated",regulated);t.putDouble("dcTarget",dcTarget);t.putBoolean("live",live);t.putBoolean("measured",measured);t.putInt("phases",kind.phases);t.putInt("pulses",kind.twelvePulse()?12:kind.mode==ConverterKind.Mode.RECTIFY?(kind.phases==1?2:6):0);t.putBoolean("extendedLab",kind.extendedLab());t.putDouble("secondaryRating",kind.secondaryRating());
        if(phaseShiftMeasured){
            t.putDouble("phaseShift",phaseShift);t.putDouble("secondHz",secondHz);t.putDouble("secondV",secondV);
            t.putDouble("phaseShiftError",phaseShiftError);t.putDouble("secondaryFrequencyDifference",secondaryFrequencyDifference);
            t.putBoolean("sameSequence",sameSequence);
        }
        t.putDouble("acRating",kind.acRating);t.putDouble("dcRating",kind.dcRating);t.putDouble("watts",kind.watts);t.putDouble("amps",kind.amps);t.putDouble("hz",hz);t.putDouble("volts",volts);t.putDouble("storedJ",stored);t.putDouble("capacityJ",capacity());t.putDouble("temperature",temperature);t.putDouble("lossJ",loss);t.putDouble("inputJ",inputJ);t.putDouble("outputJ",outputJ);t.putDouble("unresolvedJ",unresolved);t.putDouble("bus",lastBus);
        if(measured){t.putDouble("inV",inV);t.putDouble("inA",inA);t.putDouble("outV",outV);t.putDouble("outA",outA);t.putDouble("inputW",inputW);t.putDouble("outputW",outputW);if(Double.isFinite(inputHz))t.putDouble("inputHz",inputHz);if(Double.isFinite(outputHz))t.putDouble("outputHz",outputHz);}
        return t;
    }
}
