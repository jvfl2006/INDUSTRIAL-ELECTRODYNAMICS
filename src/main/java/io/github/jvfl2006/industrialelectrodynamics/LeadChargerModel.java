package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.ConverterEnergy;
import io.github.jvfl2006.industrialelectrodynamics.physics.LeadChargerControl;
import net.minecraft.nbt.CompoundTag;

/** Single charger controller shared by loaded, detached legacy and native ports.
 * Only converged input energy funds output. No electrical backend or world reference. */
final class LeadChargerModel {
    private volatile LeadChargerControl.Settings settings=new LeadChargerControl.Settings(14.4,13.6,20,false);
    private volatile double storedJ,lossJ,unresolvedJ;
    private volatile String fault="",status="OFF";
    private volatile Reading reading;
    private record Reading(double inV,double inA,double outV,double outA,double target,double limit){}

    private final LeadChargerControl.Stage stage=new LeadChargerControl.Stage();
    private LeadChargerControl.Settings last;
    private double bus,lastOut,budget,planned,target,limit;
    private boolean live;
    record Ports(double target,double limit,double inputResistance,double inputAmps){}
    private void resetTransient(){stage.reset();last=null;bus=lastOut=budget=planned=target=limit=0;live=false;reading=null;status=fault.isEmpty()?"OFF":"FAULT";}
    public void configure(CompoundTag t){
        if(t.getBoolean("reset")){fault="";var s=settings;settings=new LeadChargerControl.Settings(s.absorptionV(),s.floatV(),s.amps(),false);return;}
        var next=new LeadChargerControl.Settings(t.getDouble("volts"),t.getDouble("floatV"),t.getDouble("amps"),t.getBoolean("enabled")&&fault.isEmpty());
        if(!next.equals(settings))settings=next;
        
    }

    Ports prepare(double dt){
            var s=settings;if(last!=s){last=s;stage.reset();lastOut=0;}
            budget=storedJ;planned=0;target=limit=0;live=false;
            if(!Double.isFinite(dt)||dt<=0)return new Ports(0,0,1e9,0);
            live=s.enabled()&&fault.isEmpty()&&LeadChargerControl.validInput(bus);
            if(live){
                target=stage.floating()?s.floatV():s.absorptionV();
                limit=LeadChargerControl.outputLimit(budget,target,dt,s.amps());
                planned=target*limit*dt;
            }
            double a=live?LeadChargerControl.inputAmps(bus,budget,lastOut):0;
            status=!fault.isEmpty()?"FAULT":!s.enabled()?"OFF":!live?"WAITING FOR DC INPUT":limit<.01?"BUFFER RECOVERY":stage.floating()?"FLOAT":"CC / CV";
            return new Ports(target,limit,a>0?Math.max(.05,bus/a):1e9,a);
    }

    void finish(double dt,boolean converged,double v,double i,double ov,double oi){
        if(!Double.isFinite(dt)||dt<=0)return;
            if(!converged){
                storedJ=ConverterEnergy.afterUnresolvedExport(budget,planned,LeadChargerControl.EFFICIENCY);
                unresolvedJ+=Math.max(0,budget-storedJ);lastOut=0;reading=null;status="SOLVER RECOVERY";return;
            }
            if(!Double.isFinite(v)||!Double.isFinite(i)||!Double.isFinite(ov)||!Double.isFinite(oi)){
                storedJ=ConverterEnergy.afterUnresolvedExport(budget,planned,LeadChargerControl.EFFICIENCY);unresolvedJ+=Math.max(0,budget-storedJ);
                fault="INVALID SOLVER SAMPLE";reading=null;lastOut=0;return;
            }
            bus=v;
            double drawn=Math.max(0,v*i)*dt;
            double input=live&&LeadChargerControl.validInput(v)?drawn:0;
            double delivered=Math.max(0,-ov*oi)*dt, absorbed=Math.max(0,ov*oi)*dt;
            var step=ConverterEnergy.step(budget,LeadChargerControl.CAPACITY_J,input,delivered,LeadChargerControl.EFFICIENCY);
            storedJ=step.storedJ();lossJ+=step.dissipatedJ()+absorbed+Math.max(0,drawn-input);
            if(delivered>step.deliveredJ()+1e-5){fault="ENERGY DEFICIT";lossJ+=storedJ;storedJ=0;}
            if(fault.isEmpty()&&last.enabled()&&v<-1)fault="REVERSED INPUT";
            if(fault.isEmpty()&&last.enabled()&&v>LeadChargerControl.MAX_INPUT_V)fault="INPUT OVERVOLTAGE";
            if(fault.isEmpty()&&last.enabled()&&ov<-.5)fault="REVERSED BATTERY";
            if(fault.isEmpty()&&last.enabled()&&ov>last.absorptionV()+1)fault="OUTPUT OVERVOLTAGE";
            double chargeA=Math.max(0,-oi);
            if(live&&fault.isEmpty()&&limit>=last.amps()*.99){
                stage.sample(last,ov,chargeA,dt);
                status=stage.floating()?"FLOAT":chargeA>=limit*.98?"CONSTANT CURRENT":"CONSTANT VOLTAGE";
            }
            if(!fault.isEmpty())status="FAULT";
            lastOut=delivered/dt;reading=new Reading(v,i,ov,chargeA,target,limit);
    }

    void readState(CompoundTag t){
        var n=t.getCompound("IEDLeadCharger");
        try{settings=new LeadChargerControl.Settings(n.getDouble("volts"),n.getDouble("floatV"),n.getDouble("amps"),n.getBoolean("enabled"));}
        catch(IllegalArgumentException e){settings=new LeadChargerControl.Settings(14.4,13.6,20,false);}
        double j=n.getDouble("storedJ"),l=n.getDouble("lossJ");
        storedJ=Double.isFinite(j)?Math.max(0,Math.min(LeadChargerControl.CAPACITY_J,j)):0;
        lossJ=Double.isFinite(l)?Math.max(0,l):0;double u=n.getDouble("unresolvedJ");unresolvedJ=Double.isFinite(u)?Math.max(0,u):0;fault=n.getString("fault");
        resetTransient();
        if(n.contains("Control",10)){
            var c=n.getCompound("Control");
            try{
                double v=c.getDouble("bus"),w=c.getDouble("lastOut");
                if(!Double.isFinite(v)||!Double.isFinite(w)||w<0)throw new IllegalArgumentException("invalid charger history");
                stage.restore(new LeadChargerControl.Stage.Snapshot(c.getBoolean("floating"),c.getBoolean("seenLoad"),c.getDouble("taper"),c.getDouble("restart")));
                bus=v;lastOut=w;last=c.getBoolean("settingsApplied")?settings:null;
            }catch(IllegalArgumentException invalid){resetTransient();}
        }
    }

    void writeState(CompoundTag t){
        var n=new CompoundTag();var s=settings;n.putDouble("volts",s.absorptionV());n.putDouble("floatV",s.floatV());n.putDouble("amps",s.amps());n.putBoolean("enabled",s.enabled());n.putDouble("storedJ",storedJ);n.putDouble("lossJ",lossJ);n.putDouble("unresolvedJ",unresolvedJ);n.putString("fault",fault);
        var c=new CompoundTag();var stageState=stage.snapshot();c.putBoolean("floating",stageState.floating());c.putBoolean("seenLoad",stageState.seenLoad());c.putDouble("taper",stageState.taper());c.putDouble("restart",stageState.restart());c.putDouble("bus",bus);c.putDouble("lastOut",lastOut);c.putBoolean("settingsApplied",last==settings);n.put("Control",c);t.put("IEDLeadCharger",n);
    }

    CompoundTag panelData(){
        var t=new CompoundTag();var s=settings;t.putString("kind","lead_charger");t.putDouble("volts",s.absorptionV());t.putDouble("floatV",s.floatV());t.putDouble("amps",s.amps());
        t.putBoolean("enabled",s.enabled()&&fault.isEmpty());t.putString("status",status);t.putString("fault",fault);t.putDouble("storedJ",storedJ);t.putDouble("lossJ",lossJ);t.putDouble("unresolvedJ",unresolvedJ);
        var r=reading;t.putBoolean("measured",r!=null);if(r!=null){t.putDouble("inV",r.inV());t.putDouble("inA",r.inA());t.putDouble("outV",r.outV());t.putDouble("outA",r.outA());t.putDouble("target",r.target());t.putDouble("limit",r.limit());}
        return t;
    }

}
