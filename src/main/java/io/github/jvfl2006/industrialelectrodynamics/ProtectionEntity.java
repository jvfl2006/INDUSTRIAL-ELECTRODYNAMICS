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
public final class ProtectionEntity extends ElectricBlockEntity {
    private static final double CONTACT_R=.001,OPEN_R=1e8;
    private static final SurgeClamp CLAMP=new SurgeClamp(400,.2,1e-8,2000);
    private volatile Settings settings;
    private volatile boolean requested,tripped,closed;
    private volatile double surgeEnergy,surgeV,surgeI,surgePower,lossJ;
    private volatile Reading reading;
    private volatile String cause;
    private Monitor monitor;
    private Pole[] poles;
    private IElectricNode[] inputs;
    private double[] volts,amps;
    private int ticks;
    private final MotionTrack visual=new MotionTrack();
    public ProtectionEntity(BlockPos p,BlockState s){super(LabRegistry.PROTECTION_ENTITY.get(),p,s);}
    ProtectionKind kind(){return ((ProtectionBlock)getBlockState().getBlock()).kind;}
    private Settings cfg(){return settings!=null?settings:new Settings(kind().rating>0?kind().rating:100,.03,220,.2,15,false);}
    @Override public boolean isNoisy(){return false;}
    @Override public void buildCircuit(CircuitBuilder b){
        var k=kind();b.setTerminalCount(k.terminals());
        if(k.surge()){b.add(new ClampBranch(b.terminalNode(0),b.terminalNode(1)));return;}
        double[] oldHeat=new double[0];Cause oldCause=Cause.NONE;
        if(monitor!=null){synchronized(monitor){oldHeat=monitor.heatState();oldCause=monitor.cause();}}
        monitor=new Monitor(k.mode,k.poles);monitor.restore(oldHeat,oldCause);poles=new Pole[k.poles];inputs=new IElectricNode[k.poles];volts=new double[k.poles];amps=new double[k.poles];
        for(int j=0;j<k.poles;j++)inputs[j]=b.terminalNode(j);
        for(int j=0;j<k.poles;j++){
            poles[j]=new Pole(j,inputs[j],b.terminalNode(j+k.poles));b.add(poles[j]);
            // Finite input sensing impedance keeps the conductor branches in one solved network.
            // It is upstream of the differential zone; it does not bridge open contacts.
            if(j>0)b.connect(1e8f,inputs[0],inputs[j]);
        }
    }
    public void configure(CompoundTag t){
        if(kind().surge())return;
        var next=new Settings(t.getDouble("amps"),t.getDouble("leakage"),t.getDouble("nominal"),t.getDouble("delay"),t.getDouble("imbalance"),t.getBoolean("reverse"));
        if(next.amps()>kind().rating)throw new IllegalArgumentException("Above nominal device current");
        synchronized(monitor){
            if(t.getBoolean("reset")){
                requested=false;
                if(!monitor.reset())throw new IllegalArgumentException("Thermal state must cool");
                tripped=false;cause="NONE";
            }else{
                requested=t.getBoolean("closed")&&!tripped;
            }
            settings=next;monitor.clearWindow();
        }setChanged();
    }
    private final class Pole extends MonitoredResistance implements IOuterHook{
        final int index;final IElectricNode line;
        Pole(int j,IElectricNode a,IElectricNode z){super(OPEN_R,a,z);index=j;line=a;}
        double oriented(){return getNode1()==line?current():-current();}
        @Override public void preSolve(){
            double r=requested&&!tripped?CONTACT_R:OPEN_R;
            if(r!=getResistance())setResistance(r);
            if(index==0)closed=r==CONTACT_R;
        }
        @Override public void postUpperSolve(){
            if(index!=0||getNetwork()==null||!isConverged())return;
            double dt=getNetwork().getDeltaTime();
            for(var w:poles)if(w.getNetwork()!=getNetwork())return;
            double reference=kind().poles==3?0:inputs[inputs.length-1].getVoltage(),loss=0;
            for(int j=0;j<poles.length;j++){
                volts[j]=inputs[j].getVoltage()-reference;amps[j]=poles[j].oriented();
                loss+=Math.max(0,poles[j].internalPower());
            }
            if(Double.isFinite(loss)&&dt>0)lossJ=Math.min(1e15,lossJ+loss*dt);
            synchronized(monitor){
                Cause c=monitor.sample(cfg(),volts,amps,dt,closed);
                reading=monitor.reading();
                if(c!=Cause.NONE){tripped=true;cause=c.name();requested=false;}
            }
        }
    }
    private final class ClampBranch extends AbstractElectricWire implements ISolverHook,IOuterHook {
        private double g=1e-8,intercept;
        ClampBranch(IElectricNode a,IElectricNode z){super(a,z);}
        @Override public double conductance(){return g;}
        @Override public double current(){return network==null?0:CLAMP.current(potentialDifference(),tripped);}
        @Override public void startIteration(int iteration){
            if(network==null)return;double v=potentialDifference();if(!Double.isFinite(v))return;
            var t=CLAMP.tangent(v,tripped);double old=g;g=t.conductance();intercept=t.intercept();
            if(g!=old)network.updateConductance(this,g-old);
        }
        @Override public void addResidual(IResidualAdder r){
            if(node1.getIndex()>=0)r.add(node1.getIndex(),intercept);
            if(node2.getIndex()>=0)r.add(node2.getIndex(),-intercept);
        }
        @Override public void flipNodes(){super.flipNodes();intercept=-intercept;}
        @Override public void postUpperSolve(){
            if(network==null||!isConverged())return;
            double v=potentialDifference(),i=current(),dt=network.getDeltaTime();
            if(!Double.isFinite(v)||!Double.isFinite(i)||dt<=0)return;
            surgeV=v;surgeI=i;surgePower=Math.max(0,v*i);
            surgeEnergy=CLAMP.advance(surgeEnergy,v,i,dt);
            if(surgeEnergy>=CLAMP.energyLimit()){tripped=true;cause="SURGE_WEAR";}
        }
    }
    @Override public void tick(){super.tick();if(level!=null&&level.isClientSide)visual.tick(getBlockState().getValue(GridBlock.MOTION));}
    float visualMotion(float partial){return visual.fraction(partial,getBlockState().getValue(GridBlock.MOTION));}
    @Override public void electricalTick(){
        if(!(level instanceof ServerLevel l))return;
        var s=getBlockState();int next=MotionProfile.advance(s.getValue(GridBlock.MOTION),closed&&!tripped,5);
        if(s.getValue(ProtectionBlock.TRIPPED)!=tripped||s.getValue(GridBlock.MOTION)!=next){
            l.setBlock(worldPosition,s.setValue(ProtectionBlock.TRIPPED,tripped).setValue(GridBlock.MOTION,next),3);setChanged();
        }
        if(++ticks%20==0)setChanged();
    }
    @Override protected void read(CompoundTag t,boolean client){
        super.read(t,client);var n=t.getCompound("IEDProtection");
        tripped=n.getBoolean("tripped");requested=n.getBoolean("requested")&&!tripped;cause=n.getString("cause");
        surgeEnergy=Math.max(0,Math.min(CLAMP.energyLimit(),n.getDouble("surgeEnergy")));if(!Double.isFinite(surgeEnergy))surgeEnergy=0;
        lossJ=n.getDouble("lossJ");if(!Double.isFinite(lossJ)||lossJ<0)lossJ=0;
        try{settings=new Settings(n.getDouble("amps"),n.getDouble("leakage"),n.getDouble("nominal"),n.getDouble("delay"),n.getDouble("imbalance"),n.getBoolean("reverse"));if(!kind().surge()&&settings.amps()>kind().rating)settings=null;}catch(IllegalArgumentException ex){settings=null;}
        if(monitor!=null){
            double[] h=new double[kind().poles];var a=n.getLongArray("thermal");for(int j=0;j<Math.min(a.length,h.length);j++)h[j]=Double.longBitsToDouble(a[j]);
            Cause c=Cause.NONE;try{c=Cause.valueOf(cause);}catch(IllegalArgumentException ignored){}
            synchronized(monitor){monitor.restore(h,tripped?c:Cause.NONE);}
        }
    }
    @Override protected void write(CompoundTag t,boolean client){
        super.write(t,client);var n=configData();n.putBoolean("requested",requested);n.putBoolean("tripped",tripped);n.putString("cause",cause==null?"NONE":cause);n.putDouble("surgeEnergy",surgeEnergy);n.putDouble("lossJ",lossJ);
        if(monitor!=null){double[] h;synchronized(monitor){h=monitor.heatState();}long[] a=new long[h.length];for(int j=0;j<h.length;j++)a[j]=Double.doubleToLongBits(h[j]);n.putLongArray("thermal",a);}
        t.put("IEDProtection",n);
    }
    private CompoundTag configData(){
        var s=cfg();var n=new CompoundTag();n.putDouble("amps",s.amps());n.putDouble("leakage",s.leakage());n.putDouble("nominal",s.nominal());n.putDouble("delay",s.delay());n.putDouble("imbalance",s.imbalance());n.putBoolean("reverse",s.reverse());return n;
    }
    public CompoundTag panelData(){
        var n=configData();var k=kind();n.putString("kind","protection");n.putString("device",k.id);n.putString("mode",k.surge()?"SURGE":k.mode.name());n.putInt("poles",k.poles);n.putDouble("rating",k.rating);
        n.putBoolean("tripped",tripped);n.putBoolean("closed",closed&&!tripped);n.putBoolean("requested",requested);n.putString("cause",cause==null||cause.isEmpty()?"NONE":cause);n.putDouble("lossJ",lossJ);
        var r=reading;if(r!=null){n.putBoolean("measured",true);n.putDouble("residual",r.residual());n.putDouble("current",r.maxCurrent());n.putDouble("minV",r.minVoltage());n.putDouble("maxV",r.maxVoltage());n.putDouble("unbalance",r.unbalance());n.putString("sequence",r.sequence());}
        if(monitor!=null){synchronized(monitor){n.putDouble("heat",monitor.heat());}}
        if(k.surge()){n.putDouble("surgeV",surgeV);n.putDouble("surgeI",surgeI);n.putDouble("surgeW",surgePower);n.putDouble("surgeEnergy",surgeEnergy);n.putDouble("energyLimit",CLAMP.energyLimit());n.putDouble("knee",CLAMP.knee());}
        return n;
    }
}
