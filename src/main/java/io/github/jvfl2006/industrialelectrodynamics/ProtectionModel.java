package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.ProtectionLogic.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.IElectricEntity.CircuitBuilder;
import org.patryk3211.powergrid.electricity.sim.AbstractElectricWire;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
import org.patryk3211.powergrid.electricity.sim.solver.*;

/** All protected conductors are series branches. The differential detector
 * samples their signed currents after the same solved electrical timestep. */
final class ProtectionModel {
    private final ProtectionKind kind;
    private double[] pendingDynamics;
    private static final double CONTACT_R=.001,OPEN_R=1e8;
    private static final SurgeClamp CLAMP=new SurgeClamp(400,.2,1e-8,2000);
    private volatile Settings settings;
    private volatile boolean requested,tripped,closed,cabinetReady;
    private volatile double surgeEnergy,surgeV,surgeI,surgePower,lossJ;
    private volatile Reading reading;
    private volatile String cause;
    private volatile double testRemaining;
    private Monitor monitor;
    private double monitorSolvedSeconds;
    private double[] pendingHeat;
    private Cause pendingCause;
    private Pole[] poles;
    private IElectricNode[] inputs;
    private double[] volts,amps;
    ProtectionModel(ProtectionKind kind){this.kind=kind;}
    ProtectionKind kind(){return kind;}
    private Settings cfg(){return settings!=null?settings:new Settings(kind().rating>0?kind().rating:100,.03,220,.2,15,false);}
    void buildCircuit(CircuitBuilder b){buildCircuit(new PowerGridCircuitAccess(b));}
    void buildCircuit(io.github.jvfl2006.industrialelectrodynamics.api.CircuitConstruction<org.patryk3211.powergrid.electricity.sim.node.IElectricNode,org.patryk3211.powergrid.electricity.sim.AbstractElectricWire,org.patryk3211.powergrid.electricity.sim.node.INode> b){
        var k=kind();b.setTerminalCount(k.terminals());
        if(k.surge()){b.addWire(new ClampBranch(b.terminalNode(0),b.terminalNode(1)));return;}
        double[] oldHeat=new double[0];Cause oldCause=Cause.NONE;double[] dynamics=pendingDynamics;pendingDynamics=null;
        if(monitor!=null){synchronized(monitor){oldHeat=monitor.heatState();oldCause=monitor.cause();if(dynamics==null)dynamics=monitor.dynamicState();}}
        if(pendingHeat!=null){oldHeat=pendingHeat;oldCause=pendingCause;pendingHeat=null;pendingCause=null;}
        monitor=new Monitor(k.mode,k.poles);monitor.restore(oldHeat,oldCause);if(dynamics!=null)monitor.restoreDynamics(dynamics);poles=new Pole[k.poles];inputs=new IElectricNode[k.poles];volts=new double[k.poles];amps=new double[k.poles];
        for(int j=0;j<k.poles;j++)inputs[j]=b.terminalNode(j);
        for(int j=0;j<k.poles;j++){
            poles[j]=new Pole(j,inputs[j],b.terminalNode(j+k.poles));b.addWire(poles[j]);
            // Finite input sensing impedance keeps the conductor branches in one solved network.
            // It is upstream of the differential zone; it does not bridge open contacts.
            if(j>0)b.connect(1e8f,inputs[0],inputs[j]);
        }
        if(k.mode==Mode.DIFFERENTIAL)b.addWire(new TestBranch(inputs[0],b.terminalNode(2*k.poles-1)));
    }
    public void configure(CompoundTag t){
        if(kind().surge())return;
        if(t.getBoolean("test")){
            if(kind().mode!=Mode.DIFFERENTIAL||!closed||tripped)throw new IllegalArgumentException("Close RCD before testing");
            testRemaining=cfg().delay()+.4;return;
        }
        var next=new Settings(t.getDouble("amps"),t.getDouble("leakage"),t.getDouble("nominal"),t.getDouble("delay"),t.getDouble("imbalance"),t.getBoolean("reverse"));
        if(next.amps()>kind().rating)throw new IllegalArgumentException("Above nominal device current");
        if(monitor==null)throw new IllegalArgumentException("Protection circuit not initialized");
        synchronized(monitor){
            if(t.getBoolean("reset")){
                requested=false;
                if(!monitor.reset())throw new IllegalArgumentException("Thermal state must cool");
                tripped=false;cause="NONE";
            }else{
                requested=t.getBoolean("closed")&&!tripped;
            }
            settings=next;monitor.clearWindow();testRemaining=0;
        }
    }
    private final class Pole extends MonitoredResistance implements IOuterHook{
        final int index;final IElectricNode line;
        Pole(int j,IElectricNode a,IElectricNode z){super(OPEN_R,a,z);index=j;line=a;}
        double oriented(){return getNode1()==line?current():-current();}
        @Override public void preSolve(){
            double r=cabinetReady&&requested&&!tripped?CONTACT_R:OPEN_R;
            if(r!=getResistance())setResistance(r);
            if(index==0)closed=r==CONTACT_R;
        }
        @Override public void postUpperSolve(){
            if(index!=0)return;
            if(getNetwork()==null||!isConverged()){synchronized(monitor){monitor.clearWindow();reading=null;}return;}
            double dt=getNetwork().getDeltaTime();
            for(var w:poles)if(w.getNetwork()!=getNetwork()){synchronized(monitor){monitor.clearWindow();reading=null;}return;}
            if(!Double.isFinite(dt)||dt<=0)return;
            double reference=kind().poles==3?0:inputs[inputs.length-1].getVoltage(),loss=0;
            for(int j=0;j<poles.length;j++){
                volts[j]=inputs[j].getVoltage()-reference;amps[j]=poles[j].oriented();
                loss+=Math.max(0,poles[j].internalPower());
            }
            if(Double.isFinite(loss)&&dt>0)lossJ=Math.min(1e15,lossJ+loss*dt);
            synchronized(monitor){
                monitorSolvedSeconds+=dt;Cause c=monitor.sample(cfg(),volts,amps,dt,closed);
                reading=monitor.reading();
                if(c!=Cause.NONE){tripped=true;cause=c.name();requested=false;testRemaining=0;}
            }
        }
    }
    private final class TestBranch extends MonitoredResistance implements IOuterHook{
        TestBranch(IElectricNode a,IElectricNode b){super(OPEN_R,a,b);}
        @Override public void preSolve(){
            var r=reading;double v=r==null?cfg().nominal():Math.max(1,r.maxVoltage());
            double target=testRemaining>0&&requested&&!tripped?Math.max(.1,v/(2*cfg().leakage())):OPEN_R;
            if(target!=getResistance())setResistance(target);
        }
        @Override public void postUpperSolve(){
            if(network==null||!isConverged())return;
            double dt=network.getDeltaTime();if(Double.isFinite(dt)&&dt>0){
                testRemaining=Math.max(0,testRemaining-dt);
                double loss=internalPower();if(Double.isFinite(loss))lossJ=Math.min(1e15,lossJ+Math.max(0,loss)*dt);
            }
        }
    }
    private final class ClampBranch extends SurgeClampWire implements IOuterHook {
        ClampBranch(IElectricNode a,IElectricNode z){super(CLAMP,a,z);}
        @Override protected boolean failed(){return tripped;}
        @Override public void postUpperSolve(){
            if(network==null||!isConverged())return;
            double v=potentialDifference(),i=current(),dt=network.getDeltaTime();
            if(!Double.isFinite(v)||!Double.isFinite(i)||dt<=0)return;
            surgeV=v;surgeI=i;surgePower=Math.max(0,v*i);
            surgeEnergy=CLAMP.advance(surgeEnergy,v,i,dt);
            if(surgeEnergy>=CLAMP.energyLimit()){tripped=true;cause="SURGE_WEAR";}
        }
    }
    void endTick(){
        var m=monitor;if(m!=null)synchronized(m){
            if(monitorSolvedSeconds<=0){m.idle(.05);reading=null;}
            monitorSolvedSeconds=0;
        }
    }
    void readState(CompoundTag t){
        var n=t.getCompound("IEDProtection");
        cabinetReady=n.getBoolean("cabinetReady");closed=n.getBoolean("closed");testRemaining=Math.max(0,n.getDouble("testRemaining"));monitorSolvedSeconds=Math.max(0,n.getDouble("monitorSolvedSeconds"));tripped=n.getBoolean("tripped");requested=n.getBoolean("requested")&&!tripped;cause=n.getString("cause");
        surgeEnergy=Math.max(0,Math.min(CLAMP.energyLimit(),n.getDouble("surgeEnergy")));if(!Double.isFinite(surgeEnergy))surgeEnergy=0;
        lossJ=n.getDouble("lossJ");if(!Double.isFinite(lossJ)||lossJ<0)lossJ=0;
        try{settings=new Settings(n.getDouble("amps"),n.getDouble("leakage"),n.getDouble("nominal"),n.getDouble("delay"),n.getDouble("imbalance"),n.getBoolean("reverse"));if(!kind().surge()&&settings.amps()>kind().rating)settings=null;}catch(IllegalArgumentException ex){settings=null;}
        if(!kind().surge()){
            double[] h=new double[kind().poles];var a=n.getLongArray("thermal");for(int j=0;j<Math.min(a.length,h.length);j++)h[j]=Double.longBitsToDouble(a[j]);
            Cause c=Cause.NONE;try{c=Cause.valueOf(cause);}catch(IllegalArgumentException ignored){}
            if(monitor!=null){synchronized(monitor){monitor.restore(h,tripped?c:Cause.NONE);}}
            else{pendingHeat=h;pendingCause=tripped?c:Cause.NONE;}
            if(n.contains("dynamics",12)){var d=PersistentStateArrays.decode(n.getLongArray("dynamics"));if(monitor!=null)synchronized(monitor){monitor.restoreDynamics(d);}else pendingDynamics=d;}
        }
    }
    void writeState(CompoundTag t){
        var n=configData();n.putBoolean("requested",requested);n.putBoolean("tripped",tripped);n.putString("cause",cause==null?"NONE":cause);n.putDouble("surgeEnergy",surgeEnergy);n.putDouble("lossJ",lossJ);
        if(monitor!=null){double[] h;synchronized(monitor){h=monitor.heatState();}long[] a=new long[h.length];for(int j=0;j<h.length;j++)a[j]=Double.doubleToLongBits(h[j]);n.putLongArray("thermal",a);}
        n.putBoolean("cabinetReady",cabinetReady);n.putBoolean("closed",closed);n.putDouble("testRemaining",testRemaining);n.putDouble("monitorSolvedSeconds",monitorSolvedSeconds);if(monitor!=null)synchronized(monitor){n.putLongArray("dynamics",PersistentStateArrays.encode(monitor.dynamicState()));}else if(pendingDynamics!=null)n.putLongArray("dynamics",PersistentStateArrays.encode(pendingDynamics));t.put("IEDProtection",n);
    }
    private CompoundTag configData(){
        var s=cfg();var n=new CompoundTag();n.putDouble("amps",s.amps());n.putDouble("leakage",s.leakage());n.putDouble("nominal",s.nominal());n.putDouble("delay",s.delay());n.putDouble("imbalance",s.imbalance());n.putBoolean("reverse",s.reverse());return n;
    }
    void cabinetReady(boolean v){cabinetReady=v;}
    boolean tripped(){return tripped;}
    boolean closed(){return closed&&!tripped;}
    public CompoundTag panelData(){
        var n=configData();var k=kind();n.putString("kind","protection");n.putString("device",k.id);n.putString("mode",k.surge()?"SURGE":k.mode.name());n.putInt("poles",k.poles);n.putDouble("rating",k.rating);
        n.putBoolean("tripped",tripped);n.putBoolean("closed",closed&&!tripped);n.putBoolean("requested",requested);n.putString("cause",cause==null||cause.isEmpty()?"NONE":cause);n.putDouble("lossJ",lossJ);n.putBoolean("testing",testRemaining>0);
        var r=reading;if(r!=null){n.putBoolean("measured",true);n.putDouble("residual",r.residual());n.putDouble("current",r.maxCurrent());n.putDouble("minV",r.minVoltage());n.putDouble("maxV",r.maxVoltage());n.putDouble("unbalance",r.unbalance());n.putString("sequence",r.sequence());}
        if(monitor!=null){synchronized(monitor){n.putDouble("heat",monitor.heat());}}
        if(k.surge()){n.putDouble("surgeV",surgeV);n.putDouble("surgeI",surgeI);n.putDouble("surgeW",surgePower);n.putDouble("surgeEnergy",surgeEnergy);n.putDouble("energyLimit",CLAMP.energyLimit());n.putDouble("knee",CLAMP.knee());}
        return n;
    }
}
