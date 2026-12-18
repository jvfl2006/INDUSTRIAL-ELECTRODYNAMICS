package io.github.jvfl2006.industrialelectrodynamics;

// Embedded backend port of PersistentGridSeriesDevice; physics and callbacks unchanged.
import java.util.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import net.minecraft.nbt.*;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IElectricNode;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IOuterHook;

/** Detached grid components, with the same series dynamics and no terrain/entity callbacks. */
final class EmbeddedPersistentGridSeriesDevice extends EmbeddedPersistentGridDevice.Built {
    static final double DIVIDER_RATIO=1000;
    private static final double DIVIDER_OPEN_RESISTANCE=1e18;
    final GridKind kind; GridBranchDynamics.State state;
    double limit,physicalGap;final AirSwitchGeometry airGeometry;GroundElectrodeState electrode;int motion;boolean wet;
    final ArrayList<Series> branches=new ArrayList<>();final ArrayList<Corona> corona=new ArrayList<>();
    EmbeddedTrapezoidalReactiveWire magnetizing;
    final ListTag savedBranches,savedCorona;
    private SignalSampler.Snapshot primaryVoltageReading,secondaryCurrentReading,auxReading;
    private final VoltageExposure dividerExposure;
    private CompoundTag lastFailure=new CompoundTag();
    EmbeddedPersistentGridSeriesDevice(GridKind kind,CompoundTag payload){
        super(payload);this.kind=kind;var n=saved.getCompound("IEDGrid");
        state=new GridBranchDynamics.State(n.getBoolean("closed"),n.getBoolean("tripped"),n.getBoolean("failed"),n.getBoolean("flashLatched"),number(n,"heat"),n.getDouble("stress"),number(n,"fuseHeat"),number(n,"loss"),number(n,"insulationWear"));
        lastFailure=n.getCompound("lastFailure").copy();
        limit=number(n,"limit");motion=Math.max(0,Math.min(MotionProfile.STEPS,n.getInt("motion")));wet=n.getBoolean("weatherWet");physicalGap=n.contains("gap")?Math.max(.001,number(n,"gap")):1;
        airGeometry=kind.airSwitch?AirSwitchGeometry.read(kind,saved):null;
        if(airGeometry!=null)physicalGap=airGeometry.gap(motion);
        electrode=kind==GridKind.GROUND?GroundElectrodeState.read(n):GroundElectrodeState.UNKNOWN;
        savedBranches=n.getList("branches",10);savedCorona=n.getList("corona",10);
        dividerExposure=kind==GridKind.UHV_DIVIDER?new VoltageExposure(kind.electricalClass):null;
        if(dividerExposure!=null&&n.contains("dividerExposure",10)){
            var e=n.getCompound("dividerExposure");dividerExposure.restore(new VoltageExposure.State(e.getDouble("elapsed"),e.getDouble("squareSeconds"),e.getDouble("peak"),e.getDouble("rms"),e.getDouble("stress"),e.getBoolean("failed")));
        }
    }
    ArcPhysics.Gap gap(){return GridBranchDynamics.gap(kind,physicalGap,motion,wet,state.wear());}
    @Override void build(EmbeddedCircuitAccess b){
        b.setTerminalCount(kind.terminals);branches.clear();corona.clear();magnetizing=null;
        var a=b.terminalNode(0);var z=kind.terminals==1?null:b.terminalNode(1);
        if(kind==GridKind.UHV_DIVIDER){
            var output=b.terminalNode(2);
            var low=new InstrumentSense(kind.resistance/DIVIDER_RATIO,output,z,2);
            b.addWire(low);b.addWire(new DividerInput(a,output,z,low));
        }else if(kind.currentTransformer()||kind.voltageTransformer()){
            var externalS1=b.terminalNode(2);var s2=b.terminalNode(3);var s1=b.addInternalNode();var inner=b.addInternalNode();
            b.addWire(new InstrumentSense(1e-6,externalS1,s1,1));b.addWire(new InstrumentSense(GridProtection.OPEN_R,a,z,0));
            b.addWire(new Series(kind.currentTransformer()?kind.resistance:.2,a,inner));
            var n=saved.getCompound("IEDGrid");magnetizing=new EmbeddedTrapezoidalReactiveWire(ReactiveCompanion.Kind.INDUCTOR,kind.currentTransformer()?.01:20,.02,new ReactiveCompanion.State(n.getDouble("magV"),n.getDouble("magI")),inner,z);b.addWire(magnetizing);
            b.couple(kind.currentTransformer()?100:.01,.005,inner,z,s1,s2);b.addWire(new InstrumentSense(kind.currentTransformer()?1:10000000,s1,s2,2));
        }else if(kind.arrester()){
            b.addWire(new Arrester(a,z));
        }else if(kind.junction()){
            var hub=b.addInternalNode();for(int j=0;j<kind.terminals;j++)b.addWire(new Series(kind.resistance*.5,b.terminalNode(j),hub));
        }else b.addWire(new Series((kind.switching&&!kind.pilot())||kind==GridKind.GROUND?GridProtection.OPEN_R:kind.resistance,a,z));
        if(kind.exposed())for(int j=0;j<kind.terminals;j++)b.addWire(new Corona(b.terminalNode(j)));
    }
    private final class DividerInput extends EmbeddedMonitoredResistance implements IOuterHook{
        private final IElectricNode positive,common;
        private final InstrumentSense output;
        private final SignalSampler sampler=new SignalSampler(true);
        DividerInput(IElectricNode positive,IElectricNode tap,IElectricNode common,InstrumentSense output){
            super(dividerHighResistance(),positive,tap);
            this.positive=positive;this.common=common;this.output=output;
        }
        @Override public void preSolve(){
            double target=state.failed()?DIVIDER_OPEN_RESISTANCE:dividerHighResistance();
            if(target!=getResistance())setResistance(target);
        }
        @Override public void postUpperSolve(){
            if(getNetwork()==null||!isConverged()){sampler.reset();primaryVoltageReading=null;return;}
            double dt=getNetwork().getDeltaTime(),volts=positive.getVoltage()-common.getVoltage();
            double amps=getNode1()==positive?current():-current();
            double loss=(Math.max(0,internalPower())+Math.max(0,output.internalPower()))*dt;
            double total=state.loss()+loss;
            if(!Double.isFinite(volts)||!Double.isFinite(amps)||!Double.isFinite(total))throw new ArithmeticException("invalid voltage divider sample");
            var reading=sampler.add(volts,amps,dt);
            if(reading!=null)primaryVoltageReading=reading;
            boolean failed=state.failed()||dividerExposure.sample(volts,dt);
            if(failed&&!state.failed()){
                captureFailure("DIVIDER_INSULATION_FAILURE",volts,amps,dt);
                // Discard the pre-trip tap window; it is not a live post-trip measurement.
                output.sampler.reset();auxReading=null;
            }
            state=new GridBranchDynamics.State(state.requested(),state.tripped(),failed,state.flashLatched(),state.temperature(),state.stress(),state.fuseHeat(),total,state.wear());
        }
    }
    private double dividerHighResistance(){return kind.resistance*(1-1/DIVIDER_RATIO);}
    private final class InstrumentSense extends EmbeddedMonitoredResistance implements IOuterHook {
        final SignalSampler sampler=new SignalSampler(true);final int channel;
        InstrumentSense(double r,IElectricNode a,IElectricNode b,int channel){super(r,a,b);this.channel=channel;}
        @Override public void postUpperSolve(){
            if(getNetwork()==null||!isConverged()){sampler.reset();set(null);return;}
            var result=sampler.add(potentialDifference(),current(),getNetwork().getDeltaTime());if(result!=null)set(result);
        }
        private void set(SignalSampler.Snapshot result){switch(channel){case 0->primaryVoltageReading=result;case 1->secondaryCurrentReading=result;default->auxReading=result;}}
    }
    // Exact existing GridEntity.clampFor formula, without a BlockEntity dependency.
    private static SurgeClamp clampFor(GridKind k){return new SurgeClamp(k.voltage*1.7,k.resistance,1e-8,1e6*k.voltage/145000); }
    private final class Arrester extends EmbeddedSurgeClampWire implements IOuterHook{
        final SurgeClamp clamp=clampFor(kind);
        Arrester(IElectricNode a,IElectricNode z){super(clampFor(kind),a,z);}
        @Override protected boolean failed(){return state.failed();}
                @Override public void postUpperSolve(){
                    if(network==null||!isConverged())return;
                    double dt=network.getDeltaTime(),v=potentialDifference(),i=current();if(!Double.isFinite(v)||!Double.isFinite(i)||!Double.isFinite(dt)||dt<=0)return;
                    double e=GridProtection.dissipated(v,i,dt),loss=Math.min(1e15,state.loss()+e);
                    double t=Math.max(0,state.temperature()+e/kind.thermalCapacity()-state.temperature()*dt*.03);
                    boolean previouslyFailed=state.failed();
                    state=new GridBranchDynamics.State(state.requested(),state.tripped(),state.failed()||loss>=clamp.energyLimit()||t>350,state.flashLatched(),t,state.stress(),state.fuseHeat(),loss,state.wear());
                    if(!previouslyFailed&&state.failed())captureFailure(loss>=clamp.energyLimit()?"ARRESTER_ENERGY_LIMIT":"ARRESTER_THERMAL_FAILURE",v,i,dt);
                }
            
    }
    private final class Series extends EmbeddedMonitoredResistance implements IOuterHook{
        final GridBranchDynamics dynamics=new GridBranchDynamics();final SignalSampler sampler=new SignalSampler(true);SignalSampler.Snapshot reading;double pendingArc;boolean pendingFlash,conducting;
        Series(double r,IElectricNode a,IElectricNode z){super(r,a,z);int i=branches.size();branches.add(this);if(i<savedBranches.size())dynamics.load(savedBranches.getCompound(i));}
        @Override public void preSolve(){double r=dynamics.resistance(kind,state,electrode.quality(),electrode.valid(),motion,gap());if(r!=getResistance())setResistance(r);conducting=r<GridProtection.OPEN_R*.5;}
        @Override public void postUpperSolve(){if(getNetwork()!=null&&isConverged()){
            var before=state;
            double volts=potentialDifference(),amps=current(),dt=getNetwork().getDeltaTime();
            var result=dynamics.advance(kind,state,limit,volts,amps,dt,gap());state=result.state();
            if((!before.tripped()&&state.tripped())||(!before.failed()&&state.failed())||result.flash()){
                String reason=!before.failed()&&state.failed()?"THERMAL_FAILURE":!before.tripped()&&state.tripped()?(kind==GridKind.FUSE?"FUSE_MELT":"OVERCURRENT"):"ARC_FLASH";
                captureFailure(reason,volts,amps,dt);
            }
            pendingArc=Math.min(1e12,pendingArc+result.arcJ());pendingFlash|=result.flash();
            var next=sampler.add(potentialDifference(),current(),getNetwork().getDeltaTime());if(next!=null)reading=next;
        }else{sampler.reset();reading=null;}}
    }
    // Fictional gameplay envelope, independent of real electrode dimensions.
    // Corona is not the same event as insulation failure or gap flashover.
    private double coronaResistance(double volts){
        double shape=kind.compactConnector()?1.5:kind.bus()?1.25:kind.airSwitch?1.0:1.4;
        double envelope=Math.max(10000,kind.electricalClass.withstandPeak*shape);
        return InsulationPhysics.coronaResistance(volts,envelope,wet,state.wear());
    }
    private final class Corona extends EmbeddedMonitoredResistance implements IOuterHook{
        double previous,peak,pendingJ;
        Corona(IElectricNode a){super(GridProtection.OPEN_R,a,null);int i=corona.size();corona.add(this);if(i<savedCorona.size()){var c=savedCorona.getCompound(i);previous=c.getDouble("V");peak=c.getDouble("Peak");}}
        @Override public void preSolve(){double r=coronaResistance(previous);if((r==GridProtection.OPEN_R)!=(getResistance()==GridProtection.OPEN_R)||Math.abs(Math.log(r/getResistance()))>.12)setResistance(r);}
        @Override public void postUpperSolve(){
            if(getNetwork()==null||!isConverged())return;
            previous=potentialDifference();double dt=getNetwork().getDeltaTime();peak=Math.max(Math.abs(previous),peak*Math.exp(-dt*5));
            if(getResistance()<GridProtection.OPEN_R*.9){double e=GridProtection.dissipated(previous,current(),dt);if(coronaResistance(previous)<GridProtection.OPEN_R*.9)pendingJ=Math.min(1e9,pendingJ+e);
                state=new GridBranchDynamics.State(state.requested(),state.tripped(),state.failed(),state.flashLatched(),state.temperature(),state.stress(),state.fuseHeat(),Math.min(1e15,state.loss()+e),InsulationPhysics.advanceWear(state.wear(),e,kind.voltage));}
        }
    }
    List<EmbeddedPermanentGrid.DeviceEffect> drainEffects(UUID id){
        var result=new ArrayList<EmbeddedPermanentGrid.DeviceEffect>();
        for(int i=0;i<branches.size();i++){var b=branches.get(i);if(b.pendingArc>0||b.pendingFlash)result.add(new EmbeddedPermanentGrid.DeviceEffect(id,i,b.pendingArc,0,b.pendingFlash,motion));b.pendingArc=0;b.pendingFlash=false;}
        for(int i=0;i<corona.size();i++){var b=corona.get(i);if(b.pendingJ>0)result.add(new EmbeddedPermanentGrid.DeviceEffect(id,i,0,b.pendingJ,false,motion));b.pendingJ=0;}
        return List.copyOf(result);
    }
    @Override void endTick(long tick){if(kind.switching){motion=MotionProfile.advance(motion,state.requested()&&!state.tripped()&&!state.failed(),kind.airSwitch?1:kind.breaker()?5:4);if(airGeometry!=null)physicalGap=airGeometry.gap(motion);}}
    void command(boolean close,boolean reset,double amps){
        if(!kind.switching||!Double.isFinite(amps)||amps<1||amps>kind.rating)throw new IllegalArgumentException("invalid switch setting");
        if(state.failed())throw new IllegalArgumentException("Damaged switch must be replaced");
        var s=state;state=new GridBranchDynamics.State(!reset&&close&&!s.tripped(),!reset&&s.tripped(),s.failed(),s.flashLatched(),s.temperature(),reset?0:s.stress(),s.fuseHeat(),s.loss(),s.wear());limit=amps;
    }
    void weather(boolean raining){wet=raining;}
    private void captureFailure(String reason,double v,double i,double dt){
        var sample=new CompoundTag();sample.putString("reason",reason);
        if(Double.isFinite(v))sample.putDouble("instantV",v);
        if(Double.isFinite(i))sample.putDouble("instantA",i);
        if(Double.isFinite(dt))sample.putDouble("stepSeconds",dt);
        sample.putDouble("configuredLimitA",limit);sample.putDouble("ratedA",kind.rating);
        sample.putDouble("ratedV",kind.voltage);sample.putDouble("temperature",state.temperature());
        sample.putDouble("stress",state.stress());sample.putDouble("fuseHeat",state.fuseHeat());
        sample.putDouble("lossJ",state.loss());sample.putDouble("insulationWear",state.wear());
        sample.putInt("motion",motion);sample.putDouble("gap",physicalGap);
        lastFailure=sample;
    }
    void trip(){if(kind.breaker()&&!state.failed()&&!state.tripped()){
        state=new GridBranchDynamics.State(false,true,false,state.flashLatched(),state.temperature(),state.stress(),state.fuseHeat(),state.loss(),state.wear());
        captureFailure("EXTERNAL_PILOT_TRIP",Double.NaN,Double.NaN,Double.NaN);
    }}
    boolean pilotTripped(){return kind.pilot()&&state.tripped();}
    CompoundTag pilotLink(){return saved.getCompound("IEDGrid");}
    // GUI metadata is separate from the stable electrical observation API.
    CompoundTag livePanel(){
        var t=apiPanel();t.putString("device",kind.id);t.putBoolean("switching",kind.switching);t.putBoolean("protection",kind.protection());
        t.putDouble("stress",kind==GridKind.FUSE?state.fuseHeat()/ThermalFuse.MELT:state.stress());
        t.putBoolean("weatherWet",wet);t.putBoolean("conducting",branches.stream().anyMatch(b->b.conducting));
        if(kind.arrester()){var c=clampFor(kind);t.putDouble("clampKnee",c.knee());t.putDouble("energyLimit",c.energyLimit());}
        double peak=0;for(var c:corona)peak=Math.max(peak,c.peak);t.putDouble("peak",peak);
        for(var b:branches)if(b.reading!=null){var r=b.reading;PanelData.putReading(t,r.reading());t.putDouble("frequency",r.frequency());t.putDouble("instantV",r.instantaneousV());t.putDouble("instantI",r.instantaneousI());}
        return t;
    }
    @Override CompoundTag apiPanel(){
        var s=state;var t=new CompoundTag();t.putString("kind","grid");t.putBoolean("requested",s.requested());
        t.putBoolean("tripped",s.tripped());t.putBoolean("failed",s.failed());t.putInt("motion",motion);
        if(kind.switching){t.putBoolean("closed",MotionProfile.contactClosed(motion,s.requested()&&!s.tripped()&&!s.failed()));t.putBoolean("arc",branches.stream().anyMatch(b->b.dynamics.arcing()));}
        if(airGeometry!=null){t.putDouble("gap",physicalGap);t.putBoolean("weatherWet",wet);}
        t.putDouble("rating",kind.rating);t.putDouble("voltage",kind.voltage);t.putDouble("limit",limit);
        if(kind==GridKind.UHV_DIVIDER){t.putDouble("dividerRatio",DIVIDER_RATIO);var e=dividerExposure.state();t.putDouble("insulationPeak",e.peak());t.putDouble("insulationRms",e.rms());t.putDouble("insulationStress",e.stress());t.putDouble("withstandPeak",kind.electricalClass.withstandPeak);}
        if(kind==GridKind.GROUND){t.putBoolean("earth",electrode.valid());t.putBoolean("earthSampled",electrode.sampled());t.putDouble("earthQuality",electrode.quality());t.putDouble("earthResistance",electrode.resistance());}
        t.put("lastFailure",lastFailure.copy());
        t.putDouble("heat",s.temperature());t.putDouble("loss",s.loss());t.putDouble("insulationWear",s.wear());
        if(primaryVoltageReading!=null){t.putBoolean("primaryMeasured",true);t.putDouble("primaryV",primaryVoltageReading.reading().rmsVolts());}
        if(secondaryCurrentReading!=null){t.putBoolean("secondaryMeasured",true);t.putDouble("auxI",secondaryCurrentReading.reading().rmsAmps());}
        if(auxReading!=null){t.putBoolean("aux",true);t.putDouble("auxV",auxReading.reading().rmsVolts());t.putDouble("burdenI",auxReading.reading().rmsAmps());}
        return t;
    }
    @Override CompoundTag snapshot(){
        var n=saved.getCompound("IEDGrid");if(kind==GridKind.GROUND)electrode.write(n);n.putBoolean("closed",state.requested());n.putBoolean("tripped",state.tripped());n.putBoolean("failed",state.failed());n.putBoolean("flashLatched",state.flashLatched());n.putDouble("heat",state.temperature());n.putDouble("stress",state.stress());n.putDouble("fuseHeat",state.fuseHeat());n.putDouble("loss",state.loss());n.putDouble("insulationWear",state.wear());n.putInt("motion",motion);n.putDouble("limit",limit);n.putBoolean("weatherWet",wet);n.putDouble("gap",physicalGap);if(airGeometry!=null)airGeometry.write(n);
        if(!branches.isEmpty()){var list=new ListTag();for(var branch:branches)list.add(branch.dynamics.save());n.put("branches",list);}
        if(!corona.isEmpty()){var list=new ListTag();for(var branch:corona){var c=new CompoundTag();c.putDouble("V",branch.previous);c.putDouble("Peak",branch.peak);list.add(c);}n.put("corona",list);}
        if(magnetizing!=null){var h=magnetizing.history();n.putDouble("magV",h.voltage());n.putDouble("magI",h.current());}
        if(dividerExposure!=null){var e=dividerExposure.state();var t=new CompoundTag();t.putDouble("elapsed",e.elapsed());t.putDouble("squareSeconds",e.squareSeconds());t.putDouble("peak",e.peak());t.putDouble("rms",e.rms());t.putDouble("stress",e.stress());t.putBoolean("failed",e.failed());n.put("dividerExposure",t);}
        n.put("lastFailure",lastFailure.copy());saved.put("IEDGrid",n);return saved.copy();
    }
}
