package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import net.minecraft.nbt.CompoundTag;

/** Electrical state of the RF envelope. No terrain or discharge target is
 * assumed in a detached circuit. Legacy eviction retains its stop-on-pause
 * behavior; isolated native validation can enable a verified formed design. */
final class TeslaGridModel {
    static TeslaController.Config defaults(){return new TeslaDesign(1,1,50,200,1).config(.25);}
    final TeslaController controller=new TeslaController(defaults());
    final TeslaInputModel input=new TeslaInputModel(controller);
    final CompoundTag settings;
    final boolean formed;
    private boolean rfArmed,rfReady;
    TeslaGridModel(CompoundTag root,boolean nativeCandidate){
        settings=root.getCompound("IEDTesla").copy();
        formed=settings.getBoolean("formed")&&!root.getBoolean("IEDStructureInvalidated");
        restore(controller,input,settings);
        if(formed){
            var d=new TeslaDesign(settings.getInt("radius"),settings.getInt("sections"),settings.getInt("p"),settings.getInt("s"),settings.getDouble("trim"));
            if(!controller.config().equals(d.config(settings.getDouble("power"))))throw new IllegalArgumentException("Tesla formed design/config mismatch");
        }
        controller.enable(nativeCandidate&&formed&&settings.getBoolean("enabled"));
    }
    static void restore(TeslaController c,TeslaInputModel input,CompoundTag n){
        TeslaController.Config config=defaults();
        if(n.contains("Config",10)){
            var t=n.getCompound("Config");
            config=new TeslaController.Config(new TeslaResonator.Settings(t.getDouble("Capacity"),t.getDouble("Efficiency"),t.getDouble("Tuning"),t.getDouble("Bandwidth"),t.getDouble("Decay")),t.getDouble("Limit"),t.getDouble("Cooling"),t.getDouble("HeatLimit"));
        }else try{
            config=new TeslaDesign(n.getInt("radius"),n.getInt("sections"),n.getInt("p"),n.getInt("s"),n.getDouble("trim")).config(n.getDouble("power"));
        }catch(IllegalArgumentException ignored){}
        TeslaController.Fault fault;try{fault=TeslaController.Fault.valueOf(n.getString("fault"));}catch(IllegalArgumentException e){fault=TeslaController.Fault.NONE;}
        c.restore(config,n.getDouble("stored"),n.getDouble("heat"),n.getDouble("loss"),fault);
        input.load(n.getCompound("Input"));
    }
    static void writeElectrical(CompoundTag n,TeslaController c,TeslaInputModel input){
        var s=c.snapshot();var cfg=c.config();var r=cfg.resonator();var t=new CompoundTag();
        t.putDouble("Capacity",r.capacityJ());t.putDouble("Efficiency",r.efficiency());t.putDouble("Tuning",r.tuning());t.putDouble("Bandwidth",r.bandwidth());t.putDouble("Decay",r.decaySeconds());
        t.putDouble("Limit",cfg.inputLimitW());t.putDouble("Cooling",cfg.coolingSeconds());t.putDouble("HeatLimit",cfg.heatLimitJ());n.put("Config",t);
        n.putDouble("stored",s.storedJ());n.putDouble("heat",s.heatJ());n.putDouble("loss",s.lossJ());n.putString("fault",s.fault().name());
        n.put("Input",input.save());
    }
    void configurePanel(CompoundTag t){
        if(t.getBoolean("reset")){
            if(!controller.reset())throw new IllegalArgumentException("TESLA: cool down before resetting");
            command(false);return;
        }
        double p=t.getDouble("p"),s=t.getDouble("s"),trim=t.getDouble("trim"),power=t.getDouble("power");
        if(!Double.isFinite(p)||!Double.isFinite(s)||p!=(int)p||s!=(int)s||p<10||s<10||p>800||s>800||!Double.isFinite(trim)||trim<.5||trim>1.5||!Double.isFinite(power)||power<.05||power>1)throw new IllegalArgumentException("Invalid Tesla settings");
        boolean changed=settings.getInt("p")!=(int)p||settings.getInt("s")!=(int)s||settings.getDouble("trim")!=trim||settings.getDouble("power")!=power;
        if(t.getBoolean("enabled")&&(!formed||controller.fault()!=TeslaController.Fault.NONE))throw new IllegalArgumentException("Tesla unavailable");
        if(changed){
            if(controller.enabled()||controller.snapshot().storedJ()>1e-3)throw new IllegalArgumentException("Switch off and discharge before changing winding or power settings");
            if(formed){var design=new TeslaDesign(settings.getInt("radius"),settings.getInt("sections"),(int)p,(int)s,trim);if(!controller.reconfigure(design.config(power)))throw new IllegalArgumentException("Tesla must be discharged");}
            settings.putInt("p",(int)p);settings.putInt("s",(int)s);settings.putDouble("trim",trim);settings.putDouble("power",power);
        }
        command(t.getBoolean("enabled"));
    }
    CompoundTag livePanel(){
        var t=panel();var s=controller.snapshot();t.putDouble("trim",settings.getDouble("trim"));t.putDouble("power",settings.getDouble("power"));
        t.putDouble("amplitude",s.amplitude());t.putDouble("heatLimit",controller.config().heatLimitJ());t.putDouble("internalAvg",controller.internalW());t.putDouble("externalAvg",controller.externalW());t.putDouble("commandW",controller.commandW());
        t.putDouble("field",RFDischarge.field(s.storedJ()));t.putString("targetReturn","--");t.putString("channelMode","NO WORLD TARGET");
        if(formed){var d=new TeslaDesign(settings.getInt("radius"),settings.getInt("sections"),settings.getInt("p"),settings.getInt("s"),settings.getDouble("trim"));t.putInt("radius",d.radius());t.putInt("sections",d.secondarySections());t.putDouble("rating",d.ratingW());t.putDouble("capacity",d.capacityJ());t.putDouble("ratio",d.ratio());t.putDouble("tuning",d.tuning());}
        var m=controller.reading();if(m!=null){t.putBoolean("meter",true);t.putDouble("inputAvg",m.inputW());t.putDouble("arcAvg",m.arcW());t.putDouble("lossAvg",m.lossW());t.putDouble("reserveAvg",m.reserveW());t.putDouble("residual",m.residualW());}return t;
    }
    void command(boolean enabled){
        if(enabled&&!formed)throw new IllegalArgumentException("Tesla structure not formed");
        if(enabled&&controller.fault()!=TeslaController.Fault.NONE)throw new IllegalArgumentException("Tesla fault latched");
        controller.enable(enabled);if(!enabled){input.demandW(0);input.rejectPending();rfArmed=rfReady=false;}
    }
    /** One-tick reservation, only requested by an adapter with a verified path.
     * A stale/unclaimed budget becomes loss before the next solve. */
    void armRF(double demandW){
        if(!formed||!controller.enabled()||!Double.isFinite(demandW)||demandW<0||demandW>controller.config().inputLimitW())
            throw new IllegalArgumentException("invalid RF reservation");
        if(!rfArmed){input.rejectPending();rfReady=false;}
        rfArmed=true;input.demandW(demandW);
    }
    void cancelRF(){input.demandW(0);if(rfReady||rfArmed)input.rejectPending();rfReady=rfArmed=false;}
    void beginTick(){
        if(rfReady){input.rejectPending();rfReady=false;}
        // A restored pending reserve has no surviving world target lease.
        if(!rfArmed){input.rejectPending();input.demandW(0);}
    }
    void endTick(){
        if(!rfArmed){input.endWithoutWorld();return;}
        if(!input.takeSampled())controller.sample(0,0,.05,0);
        rfReady=true;rfArmed=false;input.demandW(0);
    }
    double settleRF(boolean validTarget){
        if(!rfReady)return 0;
        rfReady=false;
        if(!validTarget||!controller.enabled()){input.rejectPending();return 0;}
        return input.drain();
    }
    CompoundTag snapshot(CompoundTag root){
        var n=settings.copy();n.putBoolean("formed",formed);n.putBoolean("enabled",controller.enabled());writeElectrical(n,controller,input);root.put("IEDTesla",n);return root.copy();
    }
    CompoundTag panel(){
        var n=new CompoundTag();var s=controller.snapshot();
        n.putString("kind","tesla");n.putBoolean("formed",formed);n.putBoolean("enabled",controller.enabled());
        n.putString("fault",s.fault().name());n.putString("diagnosis",formed?"FORMED / NO WORLD TARGET":"BUILD STRUCTURE");
        n.putInt("p",settings.getInt("p"));n.putInt("s",settings.getInt("s"));n.putDouble("stored",s.storedJ());n.putDouble("heat",s.heatJ());n.putDouble("loss",s.lossJ());n.putDouble("input",s.inputW());
        n.putDouble("emittedW",0);n.putDouble("discharge",0);n.putString("arcMode","NO WORLD TARGET");
        return n;
    }
}
