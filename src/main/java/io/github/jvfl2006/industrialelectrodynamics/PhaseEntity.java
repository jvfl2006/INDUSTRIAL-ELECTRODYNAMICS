package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.ReactiveCompanion.Kind;
import io.github.jvfl2006.industrialelectrodynamics.physics.ReactiveCompanion.State;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.base.IElectricEntity.CircuitBuilder;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.node.*;
import org.patryk3211.powergrid.electricity.sim.solver.IOuterHook;

/** Balanced three-phase laboratory source, passive pi section, or ganged breaker.
 * The neutral is an explicit fourth conductor and may be grounded externally.
 */
public final class PhaseEntity extends ElectricBlockEntity{
 private record Config(double volts,double hz,double resistance,double trip,LineParameters line){}
 private static final Config DEFAULT=new Config(24,60,.05,100,LineParameters.DEFAULT);
 private volatile Config config;
 private volatile boolean requested,tripped;
 private volatile int motion; private volatile boolean sourceLive; private final MotionTrack visual=new MotionTrack();
 private volatile SignalSampler.Snapshot[] readings;
 private IElectricNode[] inputPhases;
 private ThreePhaseVoltageMeter lineMeter;
 private volatile ThreePhaseVoltageMeter.Reading lineReading;
 private volatile double[] arc;
 private double[] stresses;
 private int ticks;
 private boolean rebuildPending;
 public PhaseEntity(BlockPos p,BlockState s){super(LabRegistry.PHASE_ENTITY.get(),p,s);}
 private PhaseKind kind(){return ((PhaseBlock)getBlockState().getBlock()).kind;}
 private Config cfg(){return config!=null?config:DEFAULT;}
 private boolean wired(){return getElectricBehaviour()!=null&&getElectricBehaviour().getConnections().values().stream().anyMatch(v->!v.isEmpty());}
 public void configure(CompoundTag t){
   var c=cfg();double v=t.getDouble("volts"),hz=t.getDouble("hz"),r=t.getDouble("resistance"),trip=t.getDouble("trip");
   if(kind()==PhaseKind.LINE){
      if(wired())throw new IllegalArgumentException("Disconnect line before modifying its pi model");
      var line=new LineParameters(t.getDouble("length"),t.getDouble("rp"),t.getDouble("lp"),t.getDouble("cp"));
      config=new Config(c.volts,c.hz,c.resistance,c.trip,line);rebuildPending=true;
   }else{
      if(kind()==PhaseKind.SOURCE)new SourceSettings(false,0,v,hz,0,r,trip);
      else if(!Double.isFinite(trip)||trip<1||trip>10000)throw new IllegalArgumentException();
      if(kind()==PhaseKind.SOURCE)config=new Config(v,hz,r,trip,c.line);else config=new Config(c.volts,c.hz,c.resistance,trip,c.line);
      if(t.getBoolean("reset")){tripped=false;requested=false;if(stresses!=null)java.util.Arrays.fill(stresses,0);}else requested=t.getBoolean("enabled")&&!tripped;
   }setChanged();
 }
 @Override public boolean isNoisy(){return false;}
 @Override public void buildCircuit(CircuitBuilder b){
   var k=kind();b.setTerminalCount(k.count);readings=new SignalSampler.Snapshot[3];arc=new double[3];stresses=new double[3];
   inputPhases=new IElectricNode[]{b.terminalNode(0),b.terminalNode(1),b.terminalNode(2)};lineMeter=new ThreePhaseVoltageMeter();lineReading=null;
   if(k==PhaseKind.SOURCE){for(int j=0;j<3;j++)b.add(new SourcePhase(j,b.terminalNode(j),b.terminalNode(3)));return;}
   var n1=b.terminalNode(3);var n2=b.terminalNode(7);
   var l=cfg().line;
   b.connect((float)(k==PhaseKind.LINE?l.resistance():.0005),n1,n2);
   for(int j=0;j<3;j++){
     var a=b.terminalNode(j);var z=b.terminalNode(j+4);
     if(k==PhaseKind.LINE){
       b.add(new LineSeries(j,l,a,z,n1));
       b.add(new TrapezoidalReactiveWire(Kind.CAPACITOR,l.endCapacitance(),.001,State.ZERO,a,n1));
       b.add(new TrapezoidalReactiveWire(Kind.CAPACITOR,l.endCapacitance(),.001,State.ZERO,z,n2));
     }else b.add(new BreakerPhase(j,a,z,n1));
   }
 }
 private void sampleLineVoltages(double dt){
   if(lineMeter==null||inputPhases==null)return;
   var m=lineMeter.add(inputPhases[0].getVoltage(),inputPhases[1].getVoltage(),inputPhases[2].getVoltage(),dt);
   if(m!=null)lineReading=m;
 }
 private void sample(int j,SignalSampler sampler,double v,double i,double dt){var s=sampler.add(v,i,dt);if(s!=null&&readings!=null)readings[j]=s;}
 private final class SourcePhase extends ProvidedVoltageSourceCoupling{
   final int phase;final SignalSampler sampler=new SignalSampler();
   Config last;double angle,dt;boolean on;
   SourcePhase(int phase,IElectricNode p,IElectricNode n){super(p,n,.05f);this.phase=phase;}
   @Override public void preSolve(){
      var c=cfg();if(last!=c){last=c;angle=LineParameters.phaseOffset(phase);}
      dt=getNetwork()==null?0:getNetwork().getDeltaTime();on=requested&&!tripped&&dt>0&&c.hz*dt<=.050000001;
      float r=on?(float)c.resistance:1e6f;if(getResistance()!=r)setResistance(r);
      setVoltage(on?Math.sqrt(2)*c.volts*Math.sin(angle):0);
      angle=Math.IEEEremainder(angle+2*Math.PI*c.hz*dt,2*Math.PI);if(phase==0)sourceLive=on;
   }
   @Override public void postUpperSolve(){if(getNetwork()==null||!getNetwork().isConverged())return;if(phase==0)sampleLineVoltages(dt);if(!on)return;double i=-getCurrent();if(!Double.isFinite(i)||Math.abs(i)>cfg().trip){tripped=true;requested=false;return;}sample(phase,sampler,getPositive().getVoltage()-getNegative().getVoltage(),i,dt);}
 }
 private final class LineSeries extends TrapezoidalReactiveWire{
   final int phase;final IElectricNode positive,neutral;final SignalSampler sampler=new SignalSampler();
   LineSeries(int j,LineParameters l,IElectricNode a,IElectricNode z,IElectricNode n){super(Kind.INDUCTOR,l.inductance(),l.resistance(),State.ZERO,a,z);phase=j;positive=a;neutral=n;}
   @Override protected void onSolved(double v,double i,double dt,State s){if(phase==0)sampleLineVoltages(dt);sample(phase,sampler,positive.getVoltage()-neutral.getVoltage(),getNode1()==positive?i:-i,dt);}
 }
 private final class BreakerPhase extends MonitoredResistance implements IOuterHook{
   final int phase;final IElectricNode positive,neutral;final SignalSampler sampler=new SignalSampler();boolean closed,arcing;double age,previous,older,voltage;
   BreakerPhase(int j,IElectricNode a,IElectricNode z,IElectricNode n){super(GridProtection.OPEN_R,a,z);phase=j;positive=a;neutral=n;}
   @Override public void preSolve(){
      boolean next=requested&&!tripped&&motion>=MotionProfile.STEPS;
      if(closed&&!next&&(Math.abs(previous)>.2||readings[phase]!=null&&readings[phase].reading().rmsAmps()>.2)){arcing=true;age=0;}
      if(next||arcing&&GridProtection.extinguish(age,previous,older,voltage,145000,true))arcing=false;
      double target=next?.001:arcing?GridProtection.arcResistance(.08,age,true):GridProtection.OPEN_R;
      if(target!=getResistance())setResistance(target);closed=next;
   }
   @Override public void postUpperSolve(){
      if(getNetwork()==null||!isConverged())return;double i=current(),dt=getNetwork().getDeltaTime();if(!Double.isFinite(i)||dt<=0)return;
      if(phase==0)sampleLineVoltages(dt);older=previous;previous=i;voltage=potentialDifference();if(arcing){age+=dt;arc[phase]+=GridProtection.dissipated(voltage,i,dt);}
      if(closed){var s=GridProtection.overload(stresses[phase],i,cfg().trip,dt);stresses[phase]=s.stress();if(s.trip()){tripped=true;requested=false;}}
      sample(phase,sampler,positive.getVoltage()-neutral.getVoltage(),getNode1()==positive?i:-i,dt);
   }
 }
 @Override public void tick(){super.tick();if(level!=null&&level.isClientSide)visual.tick(getBlockState().getValue(GridBlock.MOTION));}
 float visualMotion(float partial){return visual.fraction(partial,getBlockState().getValue(GridBlock.MOTION));}
 @Override public void electricalTick(){
   if(!(level instanceof ServerLevel l))return;
   if(rebuildPending){rebuildPending=false;getElectricBehaviour().rebuildCircuit(false);notifyUpdate();}
   ticks++;motion=kind()==PhaseKind.SOURCE?(sourceLive&&requested&&!tripped?MotionProfile.STEPS:0):MotionProfile.advance(getBlockState().getValue(GridBlock.MOTION),requested&&!tripped,5);
   if(kind()!=PhaseKind.LINE&&getBlockState().getValue(GridBlock.MOTION)!=motion)level.setBlock(worldPosition,getBlockState().setValue(GridBlock.MOTION,motion),3);
   // Normal interruption is inside each sealed pole. No external arc or flash injury from healthy contacts.
   if(kind()==PhaseKind.BREAKER&&arc!=null)java.util.Arrays.fill(arc,0);
   if(ticks%20==0)setChanged();
 }
 @Override protected void read(CompoundTag t,boolean client){
   var n=t.getCompound("IEDPhase");try{config=new Config(n.getDouble("volts"),n.getDouble("hz"),n.getDouble("resistance"),n.getDouble("trip"),new LineParameters(n.getDouble("length"),n.getDouble("rp"),n.getDouble("lp"),n.getDouble("cp")));new SourceSettings(false,0,config.volts,config.hz,0,config.resistance,config.trip);}catch(IllegalArgumentException ex){config=null;}
   requested=n.getBoolean("enabled");tripped=n.getBoolean("tripped");if(!client)rebuildPending=true;super.read(t,client);
 }
 @Override protected void write(CompoundTag t,boolean client){super.write(t,client);t.put("IEDPhase",settings());}
 private CompoundTag settings(){var c=cfg();var n=new CompoundTag();n.putDouble("volts",c.volts);n.putDouble("hz",c.hz);n.putDouble("resistance",c.resistance);n.putDouble("trip",c.trip);n.putDouble("length",c.line.length());n.putDouble("rp",c.line.resistancePerM());n.putDouble("lp",c.line.inductancePerM());n.putDouble("cp",c.line.capacitancePerM());n.putBoolean("enabled",requested);n.putBoolean("tripped",tripped);return n;}
 public CompoundTag panelData(){var n=settings();n.putString("kind","phase");n.putString("device",kind().id);n.putBoolean("wired",wired());n.putBoolean("live",kind()==PhaseKind.SOURCE?sourceLive&&requested&&!tripped:motion==MotionProfile.STEPS&&requested&&!tripped);n.putInt("motion",motion);var list=new net.minecraft.nbt.ListTag();for(int j=0;j<3;j++){var t=new CompoundTag();var s=readings==null?null:readings[j];if(s!=null){PanelData.putReading(t,s.reading());t.putDouble("frequency",s.frequency());}list.add(t);}n.put("phases",list);var ll=lineReading;if(ll!=null){n.putBoolean("lineMeasured",true);n.putDouble("vab",ll.ab());n.putDouble("vbc",ll.bc());n.putDouble("vca",ll.ca());}return n;}
}
