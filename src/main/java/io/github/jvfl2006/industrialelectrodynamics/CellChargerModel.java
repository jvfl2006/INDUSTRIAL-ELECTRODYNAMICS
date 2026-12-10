package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.battery.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.ConverterEnergy;
import net.minecraft.nbt.CompoundTag;

final class CellChargerModel {
    static final String KEY="IEDCellCharger";
    enum Rating {
        BENCH(8,120,40,60,40,2700,500), INDUSTRIAL(100,1500,300,1200,300,120000,100000);
        final double inMin,inMax,inA,outV,outA,watts,buffer;
        Rating(double min,double max,double inA,double outV,double outA,double watts,double buffer){inMin=min;inMax=max;this.inA=inA;this.outV=outV;this.outA=outA;this.watts=watts;this.buffer=buffer;}
    }
    static final double EFFICIENCY=.92;
    private final Rating rating;
    private CellChargeControl.Settings settings=defaults(),last;
    private CellChargeControl.State stage=CellChargeControl.State.fresh();
    private double stored,loss,inputJ,outputJ,unresolved,bus,lastOut,budget,planned,target,limit;
    private boolean live,measured;
    private double inV,inA,outV,outA;
    private String fault="",status="OFF";
    CellChargerModel(Rating r){rating=r;}
    private static CellChargeControl.Settings defaults(){return new CellChargeControl.Settings(BatteryChemistry.LFP,4,1,20,false);}
    private void validate(CellChargeControl.Settings s){
        if(s.targetV()>rating.outV||s.amps()>rating.outA||s.targetV()*s.amps()>rating.watts)
            throw new IllegalArgumentException("Charger equipment voltage/current/power rating exceeded");
    }
    void configure(CompoundTag t){
        if(t.getBoolean("reset")){
            fault="";settings=new CellChargeControl.Settings(settings.chemistry(),settings.series(),settings.parallel(),settings.amps(),false);last=null;stage=CellChargeControl.State.fresh();return;
        }
        var s=new CellChargeControl.Settings(BatteryChemistry.valueOf(t.getString("chemistry")),t.getInt("series"),t.getInt("parallel"),CellPackNbt.number(t,"amps"),t.getBoolean("enabled")&&fault.isEmpty());
        validate(s);if(!s.equals(settings)){settings=s;last=null;stage=CellChargeControl.State.fresh();}
    }
    private boolean validInput(double v){return Double.isFinite(v)&&v>=rating.inMin&&v<=rating.inMax;}
    record Ports(double target,double limit,double inputResistance,double inputAmps){}
    Ports prepare(double dt){
        if(last!=settings){last=settings;stage=CellChargeControl.State.fresh();lastOut=0;}
        budget=stored;planned=target=limit=0;live=false;
        if(!Double.isFinite(dt)||dt<=0)return new Ports(0,0,1e9,0);
        live=settings.enabled()&&fault.isEmpty()&&validInput(bus)&&!stage.complete();
        if(live){target=settings.targetV();limit=Math.max(0,Math.min(Math.min(settings.amps(),rating.watts/target),budget*EFFICIENCY/(target*dt)));planned=target*limit*dt;}
        double watts=Math.max(0,lastOut/EFFICIENCY+(rating.buffer*.6-stored)/.25);
        double a=live?Math.min(rating.inA,Math.min(rating.watts,watts)/bus):0;
        status=!fault.isEmpty()?"FAULT":!settings.enabled()?"OFF":stage.complete()?"COMPLETE":!live?"WAITING FOR DC":limit<.001?"BUFFER RECOVERY":settings.mode().name();
        return new Ports(target,limit,a>0?Math.max(.05,bus/a):1e9,a);
    }
    void finish(double dt,boolean converged,double v,double i,double ov,double oi){
        if(!Double.isFinite(dt)||dt<=0)return;
        if(!converged||!Double.isFinite(v)||!Double.isFinite(i)||!Double.isFinite(ov)||!Double.isFinite(oi)){
            stored=ConverterEnergy.afterUnresolvedExport(budget,planned,EFFICIENCY);unresolved+=Math.max(0,budget-stored);lastOut=0;measured=false;status="SOLVER RECOVERY";return;
        }
        bus=v;double drawn=Math.max(0,v*i)*dt,input=live&&validInput(v)?drawn:0,delivered=Math.max(0,-ov*oi)*dt,absorbed=Math.max(0,ov*oi)*dt;
        var step=ConverterEnergy.step(budget,rating.buffer,input,delivered,EFFICIENCY);
        stored=step.storedJ();loss+=step.dissipatedJ()+absorbed+Math.max(0,drawn-input);inputJ+=drawn;outputJ+=delivered;
        if(delivered>step.deliveredJ()+1e-5){fault="ENERGY DEFICIT";loss+=stored;stored=0;}
        if(fault.isEmpty()&&settings.enabled()&&v<-1)fault="REVERSED INPUT";
        if(fault.isEmpty()&&settings.enabled()&&v>rating.inMax)fault="INPUT OVERVOLTAGE";
        if(fault.isEmpty()&&settings.enabled()&&ov<-.5)fault="REVERSED BATTERY";
        if(fault.isEmpty()&&settings.enabled()&&ov>settings.targetV()+Math.max(.5,settings.series()*.1))fault="OUTPUT OVERVOLTAGE";
        double charge=Math.max(0,-oi);
        if(live&&fault.isEmpty())stage=CellChargeControl.sample(settings,stage,ov,charge,dt,limit>=Math.min(settings.amps(),rating.watts/settings.targetV())*.99);
        if(!fault.isEmpty())status="FAULT";else if(stage.complete())status="COMPLETE";else if(live)status=charge>=limit*.98?"CONSTANT CURRENT":"VOLTAGE LIMITED";
        inV=v;inA=i;outV=ov;outA=charge;lastOut=delivered/dt;measured=true;
    }
    void read(CompoundTag root){
        var t=root.getCompound(KEY);if(!t.contains("chemistry",8))return;
        settings=new CellChargeControl.Settings(BatteryChemistry.valueOf(t.getString("chemistry")),t.getInt("series"),t.getInt("parallel"),CellPackNbt.number(t,"amps"),t.getBoolean("enabled"));validate(settings);
        stored=Math.max(0,Math.min(rating.buffer,CellPackNbt.number(t,"stored")));loss=Math.max(0,CellPackNbt.number(t,"loss"));
        inputJ=Math.max(0,CellPackNbt.number(t,"inputJ"));outputJ=Math.max(0,CellPackNbt.number(t,"outputJ"));unresolved=Math.max(0,CellPackNbt.number(t,"unresolved"));
        fault=t.getString("fault");var n=t.getCompound("control");
        stage=new CellChargeControl.State(n.getBoolean("loaded"),n.getBoolean("complete"),CellPackNbt.number(n,"elapsed"),CellPackNbt.number(n,"deliveredAh"),CellPackNbt.number(n,"peak"),CellPackNbt.number(n,"taper"));
        bus=CellPackNbt.number(n,"bus");lastOut=Math.max(0,CellPackNbt.number(n,"lastOut"));last=n.getBoolean("applied")?settings:null;
    }
    void write(CompoundTag root){
        var t=new CompoundTag();t.putString("chemistry",settings.chemistry().name());t.putInt("series",settings.series());t.putInt("parallel",settings.parallel());t.putDouble("amps",settings.amps());t.putBoolean("enabled",settings.enabled());
        t.putDouble("stored",stored);t.putDouble("loss",loss);t.putDouble("inputJ",inputJ);t.putDouble("outputJ",outputJ);t.putDouble("unresolved",unresolved);t.putString("fault",fault);
        var n=new CompoundTag();n.putBoolean("loaded",stage.loaded());n.putBoolean("complete",stage.complete());n.putDouble("elapsed",stage.elapsed());n.putDouble("deliveredAh",stage.deliveredAh());n.putDouble("peak",stage.peak());n.putDouble("taper",stage.taper());n.putDouble("bus",bus);n.putDouble("lastOut",lastOut);n.putBoolean("applied",last==settings);t.put("control",n);root.put(KEY,t);
    }
    CompoundTag panel(){
        var t=new CompoundTag();t.putString("kind","cell_charger");t.putString("rating",rating.name());t.putString("chemistry",settings.chemistry().name());
        t.putInt("series",settings.series());t.putInt("parallel",settings.parallel());t.putDouble("amps",settings.amps());t.putBoolean("enabled",settings.enabled());
        t.putString("mode",settings.mode().name());t.putString("status",status);t.putString("fault",fault);t.putBoolean("measured",measured);
        t.putDouble("inV",inV);t.putDouble("inA",inA);t.putDouble("outV",outV);t.putDouble("outA",outA);t.putDouble("inputW",inV*inA);t.putDouble("outputW",outV*outA);
        t.putDouble("stored",stored);t.putDouble("capacity",rating.buffer);t.putDouble("loss",loss);t.putDouble("inputJ",inputJ);t.putDouble("outputJ",outputJ);t.putDouble("unresolved",unresolved);
        t.putDouble("target",settings.targetV());t.putDouble("limit",limit);t.putDouble("deliveredAh",stage.deliveredAh());t.putBoolean("complete",stage.complete());
        t.putDouble("inputMin",rating.inMin);t.putDouble("inputMax",rating.inMax);t.putDouble("outputMax",rating.outV);t.putDouble("currentMax",rating.outA);t.putDouble("ratedW",rating.watts);return t;
    }
}
