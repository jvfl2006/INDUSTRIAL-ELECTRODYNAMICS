package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import net.minecraft.nbt.CompoundTag;
/** Actual three-pole series synch-check breaker. No synthetic frequency or
 * phase lock; both phasors are derived from the same converged substep. */
final class EmbeddedSynchronizer extends EmbeddedPersistentGridDevice.Built{
    private static final double OPEN=1e9,CLOSED=.001,RATED_V=36000,RATED_A=1000;
    private ThreePhaseSync.Limits limits=new ThreePhaseSync.Limits(.05,.1,10,.10);
    private final ThreePhaseSync.Tracker genTracker=new ThreePhaseSync.Tracker(),busTracker=new ThreePhaseSync.Tracker();
    private ThreePhaseSync.Sample gen,bus;private boolean closed,armed,automatic,ready;private double stable,loss,angle,deltaHz,deltaV;private String fault="";
    private IElectricNode[] a,b;private Pole[] poles;
    EmbeddedSynchronizer(CompoundTag root){super(root);var n=root.getCompound("IEDProtection");
        if(n.contains("syncSchema",3)){if(n.getInt("syncSchema")!=1)throw new IllegalArgumentException("Sync schema");limits=new ThreePhaseSync.Limits(number(n,"vLimit"),number(n,"hzLimit"),number(n,"angleLimit"),number(n,"stableLimit"));loss=number(n,"lossJ");fault=n.getString("fault");closed=n.getBoolean("closed")&&fault.isEmpty();}
        // Armed close commands and phasor samples are never persisted.
    }
    @Override void configurePanel(CompoundTag n){
        if(n.getBoolean("open")){armed=closed=false;stable=0;return;}
        if(n.getBoolean("reset")){armed=closed=false;fault="";stable=0;return;}
        if(n.getBoolean("close")){if(!fault.isEmpty()||closed||!ready)throw new IllegalArgumentException("No valid synchronism permissive");armed=true;automatic=false;return;}
        if(n.getBoolean("arm")){if(!fault.isEmpty()||closed)throw new IllegalArgumentException("Open healthy breaker required");armed=true;automatic=true;return;}
        limits=new ThreePhaseSync.Limits(number(n,"vLimit"),number(n,"hzLimit"),number(n,"angleLimit"),number(n,"stableLimit"));armed=false;stable=0;ready=false;
    }
    @Override void build(EmbeddedCircuitAccess c){
        c.setTerminalCount(6);a=new IElectricNode[3];b=new IElectricNode[3];poles=new Pole[3];
        for(int j=0;j<3;j++){a[j]=c.terminalNode(j);b[j]=c.terminalNode(j+3);poles[j]=new Pole(j,a[j],b[j]);c.addWire(poles[j]);}
    }
    private ThreePhaseSync.Vector vector(IElectricNode[] n){return ThreePhaseSync.vector(n[0].getVoltage(),n[1].getVoltage(),n[2].getVoltage());}
    private void trip(String reason){fault=reason;closed=armed=ready=false;stable=0;}
    private final class Pole extends EmbeddedMonitoredResistance implements IOuterHook{
        final int j;Pole(int j,IElectricNode a,IElectricNode b){super(OPEN,a,b);this.j=j;}
        @Override public void preSolve(){setResistance(closed?CLOSED:OPEN);}
        @Override public void postUpperSolve(){
            if(j!=0)return;double dt=network.getDeltaTime();
            if(!isConverged()||!Double.isFinite(dt)||dt<=0){genTracker.reset();busTracker.reset();gen=bus=null;ready=false;stable=0;if(!automatic)armed=false;return;}
            gen=genTracker.sample(vector(a),dt);bus=busTracker.sample(vector(b),dt);
            angle=Math.toDegrees(ThreePhaseSync.delta(gen.angle(),bus.angle()));deltaHz=gen.hz()-bus.hz();deltaV=gen.volts()-bus.volts();
            boolean overCurrent=false;double energy=0;
            for(var p:poles){energy+=GridProtection.dissipated(p.potentialDifference(),p.current(),dt);overCurrent|=closed&&Math.abs(p.current())>RATED_A*Math.sqrt(2)*1.3;}
            if(!Double.isFinite(loss+energy))throw new ArithmeticException("Nonfinite synchronizer loss");loss+=energy;
            if(gen.volts()>RATED_V*1.10||bus.volts()>RATED_V*1.10){trip("OVERVOLTAGE");return;}
            if(overCurrent){trip("OVERCURRENT");return;}
            if(closed){ready=false;stable=0;return;}
            if(ThreePhaseSync.ready(gen,bus,limits)&&fault.isEmpty())stable+=dt;else stable=0;
            ready=stable>=limits.seconds();
            if(armed&&ready){closed=true;armed=false;ready=false;stable=0;}else if(armed&&!automatic&&!ready)armed=false;
        }
    }
    @Override CompoundTag snapshot(){var n=new CompoundTag();n.putInt("syncSchema",1);n.putBoolean("closed",closed);n.putBoolean("tripped",!fault.isEmpty());n.putString("fault",fault);n.putDouble("vLimit",limits.voltageFraction());n.putDouble("hzLimit",limits.hz());n.putDouble("angleLimit",limits.degrees());n.putDouble("stableLimit",limits.seconds());n.putDouble("lossJ",loss);saved.put("IEDProtection",n);return saved.copy();}
    @Override CompoundTag apiPanel(){var n=new CompoundTag();n.putString("kind","synchronizer");n.putBoolean("closed",closed);n.putBoolean("armed",armed);n.putBoolean("ready",ready);n.putString("fault",fault);n.putDouble("vLimit",limits.voltageFraction());n.putDouble("hzLimit",limits.hz());n.putDouble("angleLimit",limits.degrees());n.putDouble("stableLimit",limits.seconds());n.putDouble("stable",stable);n.putDouble("lossJ",loss);n.putDouble("ratedV",RATED_V);n.putDouble("ratedA",RATED_A);
        if(gen!=null&&bus!=null&&gen.valid()&&bus.valid()){n.putBoolean("measured",true);n.putDouble("generatorV",gen.volts());n.putDouble("busV",bus.volts());n.putDouble("generatorHz",Math.abs(gen.hz()));n.putDouble("busHz",Math.abs(bus.hz()));n.putDouble("angle",angle);n.putDouble("deltaHz",deltaHz);n.putDouble("deltaV",deltaV);n.putBoolean("sequenceMatch",Math.signum(gen.hz())==Math.signum(bus.hz()));}
        return n;}
}
