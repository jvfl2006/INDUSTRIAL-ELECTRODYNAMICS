package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import net.minecraft.nbt.CompoundTag;

/** Averaged game converter. All mutable state belongs to the detached circuit. */
final class EmbeddedDcDcConverter extends EmbeddedPersistentGridDevice.Built {
    private final DcDcControl.Rating rating;
    private double target,amps,watts,stored,temp,lossJ,unresolvedJ,inputV,outputV,inputW,outputW;
    private boolean enabled, measured;
    private double efficiencyMeasured, activeLimit;
    private String mode="WAIT";
    private EmbeddedInverterPortWire output;
    EmbeddedDcDcConverter(DcDcControl.Rating rating,CompoundTag state){
        super(state);this.rating=rating;
        var n=state.getCompound("IEDDcDc");
        target=read(n,"target",24,1,rating.volts);
        amps=read(n,"amps",rating.amps,0,rating.amps);
        watts=read(n,"watts",rating.watts,0,rating.watts);
        stored=read(n,"stored",0,0,rating.capacity());
        temp=read(n,"temperature",20,-50,2000);
        lossJ=read(n,"lossJ",0,0,1e15);
        unresolvedJ=read(n,"unresolvedJ",0,0,1e15);
        enabled=n.getBoolean("enabled");
    }
    private static double read(CompoundTag n,String k,double fallback,double min,double max){
        double v=n.contains(k,99)?n.getDouble(k):fallback;
        return Double.isFinite(v)?Math.max(min,Math.min(max,v)):fallback;
    }
    @Override void configurePanel(CompoundTag n){
        double v=number(n,"target"),a=number(n,"amps"),w=number(n,"watts");
        if(v<1||v>rating.volts||a<0||a>rating.amps||w<0||w>rating.watts)throw new IllegalArgumentException("DC-DC rating");
        target=v;amps=a;watts=w;enabled=n.getBoolean("enabled");
    }
    @Override void build(EmbeddedCircuitAccess b){
        b.setTerminalCount(4);
        var p=b.terminalNode(0);var n=b.terminalNode(1);
        var op=b.terminalNode(2);var on=b.terminalNode(3);
        output=new EmbeddedInverterPortWire(op,on);
        b.addWire(output);
        b.addWire(new Input(p,n,op,on));
        b.connect(1e9f,n,on);
    }
    private final class Input extends EmbeddedInverterPortWire implements IOuterHook {
        private final IElectricNode p,n,op,on;
        private double dt,budget,reserved;
        Input(IElectricNode p,IElectricNode n,IElectricNode op,IElectricNode on){super(p,n);this.p=p;this.n=n;this.op=op;this.on=on;}
        @Override public void preSolve(){
            dt=getNetwork().getDeltaTime();budget=stored;reserved=0;
            var cmd=DcDcControl.command(rating,enabled,inputV,target,amps,watts,budget,outputW,temp,dt);
            double limit=cmd.outputLimit();activeLimit=limit;
            output.configureDirectional(limit>0?cmd.target():0,Math.max(.001,target*.005/rating.amps),limit,0);
            configureDirectional(0,Math.max(.001,inputV/Math.max(.001,cmd.inputLimit())),0,cmd.inputLimit());
            if(Double.isFinite(dt)&&dt>0)reserved=target*limit*dt;
        }
        private void unresolved(){
            double next=ConverterEnergy.afterUnresolvedExport(budget,reserved,rating.efficiency);
            unresolvedJ=Math.min(1e15,unresolvedJ+budget-next);stored=next;inputW=outputW=0;measured=false;mode="UNRESOLVED";
        }
        @Override public void postUpperSolve(){
            if(!Double.isFinite(dt)||dt<=0)return;
            if(!isConverged()){unresolved();return;}
            inputV=p.getVoltage()-n.getVoltage();outputV=op.getVoltage()-on.getVoltage();
            double in=internalPower(),out=output.internalPower();
            if(!Double.isFinite(in)||!Double.isFinite(out)||!Double.isFinite(inputV)||!Double.isFinite(outputV)){unresolved();enabled=false;return;}
            inputW=Math.max(0,in);outputW=Math.max(0,-out);
            double accepted=enabled&&inputV>0&&inputV<=rating.volts?inputW*dt:0;
            var step=ConverterEnergy.step(budget,rating.capacity(),accepted,outputW*dt,rating.efficiency);
            stored=step.storedJ();
            if(outputW*dt>step.deliveredJ()+1e-5){unresolvedJ+=outputW*dt-step.deliveredJ();enabled=false;}
            double heat=step.dissipatedJ()+Math.max(0,inputW*dt-accepted)+Math.max(0,out)*dt;
            lossJ=Math.min(1e15,lossJ+heat);
            temp=DcDcControl.temperature(rating,temp,heat,dt);
            measured=true;
            double available=inputW*dt+budget-stored;
            efficiencyMeasured=available>1e-6?100*step.deliveredJ()/available:Double.NaN;
            double actual=outputV>1e-6?outputW/outputV:0;
            mode=!enabled?"OFF":activeLimit<=1e-6?"WAIT":actual>=activeLimit*.98&&outputV<target*.99?"CC":Math.abs(outputV-target)<=target*.02?"CV":"LIMIT";
        }
    }
    @Override CompoundTag apiPanel(){
        var t=new CompoundTag();t.putString("kind","dc_dc");t.putString("rating",rating.name());
        t.putBoolean("enabled",enabled);t.putDouble("target",target);t.putDouble("amps",amps);t.putDouble("watts",watts);
        t.putDouble("stored",stored);t.putDouble("temperature",temp);t.putDouble("lossJ",lossJ);t.putDouble("unresolvedJ",unresolvedJ);
        t.putBoolean("measured",measured);t.putString("mode",mode);t.putDouble("nominalEfficiency",100*rating.efficiency);if(measured&&Double.isFinite(efficiencyMeasured))t.putDouble("efficiency",efficiencyMeasured);t.putDouble("activeLimit",activeLimit);t.putInt("modeCode",switch(mode){case "CV"->1;case "CC"->2;case "LIMIT"->3;case "WAIT"->4;case "UNRESOLVED"->5;default->0;});
        t.putDouble("inputV",inputV);t.putDouble("outputV",outputV);t.putDouble("inputW",inputW);t.putDouble("outputW",outputW);return t;
    }
    @Override CompoundTag snapshot(){saved.put("IEDDcDc",apiPanel());return saved.copy();}
}
