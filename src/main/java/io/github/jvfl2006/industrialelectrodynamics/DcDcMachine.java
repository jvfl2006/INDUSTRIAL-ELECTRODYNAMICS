package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.nbt.CompoundTag;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IElectricNode;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IOuterHook;
import io.github.jvfl2006.industrialelectrodynamics.physics.AveragedInverterPort;

/** Averaged four-terminal game converter: independently regulated DC ports with a high-impedance common-mode reference.
 * The buffer is the sole active energy source. */
final class DcDcMachine extends EmbeddedPersistentGridDevice.Built {
    enum Rating{
        COMPACT(400,32,2400,240,.93),INDUSTRIAL(12000,250,250000,25000,.96);
        final double volts,amps,watts,joules,eff;
        Rating(double v,double a,double p,double j,double e){volts=v;amps=a;watts=p;joules=j;eff=e;}
    }
    final Rating rating;
    private boolean enabled;
    private double target,amps,watts,buffer,inputJ,outputJ,lossJ,extraOutputAbsorbedJ;
    private double lastVin,lastVout,lastIin,lastIout,stepBudget,stepExportLimit;
    private Input input;
    private EmbeddedInverterPortWire output;
    DcDcMachine(Rating rating,CompoundTag state){
        super(state);this.rating=rating;var n=saved.getCompound("IEDDcDc");
        enabled=n.getBoolean("enabled");target=number(n,"target",24,.1,rating.volts);
        amps=number(n,"amps",Math.min(10,rating.amps),.01,rating.amps);
        watts=number(n,"watts",rating.watts,1,rating.watts);
        buffer=number(n,"buffer",0,0,rating.joules);
        inputJ=number(n,"inputJ",0,0,Double.MAX_VALUE);outputJ=number(n,"outputJ",0,0,Double.MAX_VALUE);
        lossJ=number(n,"lossJ",0,0,Double.MAX_VALUE);extraOutputAbsorbedJ=number(n,"absorbedJ",0,0,Double.MAX_VALUE);
        lastVin=number(n,"lastVin",0,-1e12,1e12);
    }
    private static double number(CompoundTag n,String key,double fallback,double min,double max){
        double v=n.contains(key,99)?n.getDouble(key):fallback;
        if(!Double.isFinite(v)||v<min||v>max)throw new IllegalArgumentException("invalid DC converter "+key);return v;
    }
    @Override void build(EmbeddedCircuitAccess b){
        b.setTerminalCount(4);
        input=new Input(b.terminalNode(0),b.terminalNode(1));
        output=new EmbeddedInverterPortWire(b.terminalNode(2),b.terminalNode(3));
        b.addWire(input);b.addWire(output);
        // The two DC circuits share an MNA island but otherwise have independent
        // floating common-mode voltages. Without this reference the matrix has
        // an unanchored nullspace and factorization can fail as the load changes.
        // Same reference as existing inverter ports; not PE or galvanic isolation.
        b.connect(1e8,b.terminalNode(1),b.terminalNode(3));
    }
    private final class Input extends EmbeddedInverterPortWire implements IOuterHook {
        Input(IElectricNode p,IElectricNode n){super(p,n);}
        @Override public void preSolve(){
            double dt=getNetwork().getDeltaTime();
            stepBudget=buffer;
            boolean active=enabled&&Double.isFinite(dt)&&dt>0&&lastVin>=0&&lastVin<=rating.volts;
            double targetW=active?Math.min(watts,Math.max(0,(rating.joules*.5-buffer)/Math.max(dt,.05))):0;
            // Use a bounded passive input conductance and source-side current ceiling.
            double v=lastVin>1?lastVin:Math.max(1,target);double draw=Math.min(rating.amps,targetW/v);
            double resistance=draw>0?Math.max(.05,v/draw):1e9;
            // Bootstrap with a passive, bounded conductance before enabling current limiting.
            if(lastVin<=1 && active){ resistance=Math.max(1,v*v/Math.max(1,targetW)); draw=rating.amps; }
            configureDirectional(0,resistance,0,active?draw:0);
            stepExportLimit=active?AveragedInverterPort.limit(buffer,rating.eff,dt,1,target,Math.min(amps,watts/target)):0;
            output.configureDirectional(active?target:0,.025,stepExportLimit,0);
        }
        @Override public void postUpperSolve(){
            double dt=getNetwork().getDeltaTime();
            if(!isConverged()||!output.isConverged()||!Double.isFinite(dt)||dt<=0)return;
            double vin=referencePositive.getVoltage()-(getNode1()==referencePositive?getNode2():getNode1()).getVoltage();
            var op=output.referencePositive;double vout=op.getVoltage()-(output.getNode1()==op?output.getNode2():output.getNode1()).getVoltage();
            double ii=orientedCurrent(),io=output.orientedCurrent();
            double in=Math.max(0,vin*ii)*dt,out=Math.max(0,-vout*io)*dt,absorbed=Math.max(0,vout*io)*dt;
            if(!Double.isFinite(in+out+absorbed)||out>stepBudget*rating.eff+1e-6)throw new ArithmeticException("DC converter energy boundary");
            // Output backfeed is dissipated locally; it never charges the input buffer.
            double accepted=enabled&&vin>0&&vin<=rating.volts?in:0;
            double used=out/rating.eff,next=Math.max(0,stepBudget-used)+accepted;
            double overflow=Math.max(0,next-rating.joules);
            buffer=Math.min(rating.joules,next);
            inputJ+=in;outputJ+=out;extraOutputAbsorbedJ+=absorbed;lossJ+=used-out+overflow+absorbed+in-accepted;
            if(!Double.isFinite(inputJ+outputJ+extraOutputAbsorbedJ+lossJ))throw new ArithmeticException("DC converter energy ledger overflow");
            lastVin=vin;lastVout=vout;lastIin=ii;lastIout=-io;
        }
    }
    @Override void configurePanel(CompoundTag t){
        if(!t.contains("enabled",1)||!t.contains("target",99)||!t.contains("amps",99)||!t.contains("watts",99))
            throw new IllegalArgumentException("incomplete DC converter settings");
        double v=number(t,"target",target,.1,rating.volts),i=number(t,"amps",amps,.01,rating.amps),p=number(t,"watts",watts,1,rating.watts);
        target=v;amps=i;watts=p;enabled=t.getBoolean("enabled");
    }
    @Override CompoundTag apiPanel(){
        var t=new CompoundTag();t.putString("kind","dc_dc");t.putString("rating",rating.name());t.putBoolean("enabled",enabled);
        t.putDouble("target",target);t.putDouble("amps",amps);t.putDouble("watts",watts);
        t.putDouble("maxVolts",rating.volts);t.putDouble("maxAmps",rating.amps);t.putDouble("maxWatts",rating.watts);
        t.putDouble("buffer",buffer);t.putDouble("inputJ",inputJ);t.putDouble("outputJ",outputJ);t.putDouble("lossJ",lossJ);t.putDouble("absorbedJ",extraOutputAbsorbedJ);
        t.putDouble("vin",lastVin);t.putDouble("vout",lastVout);t.putDouble("iin",lastIin);t.putDouble("iout",lastIout);
        t.putString("mode",!enabled?"OFF":lastVin<0||lastVin>rating.volts?"INPUT LIMIT":buffer<=1e-6?"PRECHARGE":lastIout>=stepExportLimit*.99&&stepExportLimit>0?"CC":"CV");
        return t;
    }
    @Override CompoundTag snapshot(){var t=new CompoundTag();t.putBoolean("enabled",enabled);t.putDouble("target",target);t.putDouble("amps",amps);t.putDouble("watts",watts);t.putDouble("buffer",buffer);t.putDouble("inputJ",inputJ);t.putDouble("outputJ",outputJ);t.putDouble("lossJ",lossJ);t.putDouble("absorbedJ",extraOutputAbsorbedJ);t.putDouble("lastVin",lastVin);saved.put("IEDDcDc",t);return saved.copy();}
}
