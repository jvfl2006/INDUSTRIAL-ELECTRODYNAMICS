package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.ReactiveCompanion.Kind;
import io.github.jvfl2006.industrialelectrodynamics.physics.ReactiveCompanion.State;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.patryk3211.powergrid.electricity.base.IElectricEntity.CircuitBuilder;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
import org.patryk3211.powergrid.electricity.sim.solver.IOuterHook;
import java.util.*;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.HangingWireEntity;

/** One pole. Mutable electrical branches are updated only in the solver hook.
 * Ground uses Power Grid's reference node, not a free-energy source.
 */
public final class GridEntity extends IedElectricBlockEntity {
 private java.util.UUID gridToken;
 java.util.UUID persistentGridToken(){if(gridToken==null)gridToken=java.util.UUID.randomUUID();return gridToken;}
    @Override String nativeDeviceType(){return "grid:"+gridKind().name();}
    @Override java.util.UUID nativeDeviceToken(){return persistentGridToken();}
    @Override void writeNativeInitialState(CompoundTag t){if(gridKind()==GridKind.GROUND&&getLevel() instanceof net.minecraft.server.level.ServerLevel server)refreshGroundSample(server);writeGridState(t);}

 private java.util.List<MainBranch> mainBranches;
 private java.util.List<CoronaBranch> coronaBranches;
 private TrapezoidalReactiveWire instrumentMagnetizing;
 private volatile boolean requested, tripped, groundValid, contact, protectedContact, failed;
 private volatile double earthQuality;
 private volatile boolean earthSampled;
 private volatile int contactMask;
 private volatile boolean grounded,wet,boots,gloves,stepContact,weatherWet;
 private volatile double stepFactor,contactHz,coronaLoss,potentialPeak,insulationWear,suitContinuity;
 private volatile ContactPhysics.Path contactPath=ContactPhysics.Path.HAND_GROUND;
 private volatile double[] terminalPeak;
 private Map<BlockPos,NativeLink> neighbors;
 private MetalNetworkBridge metalBridge;
 
 private BlockPos pilotTarget;
 private boolean flashFailure,flashLatched; private volatile int motionFrame;private volatile double physicalSwitchGap=1; private boolean restoreMotion; private final MotionTrack visual=new MotionTrack(); private volatile double bodyEnergy;
 private volatile double limit;
 private volatile double fuseHeat;
 private volatile double arcEnergy, contactEnergy, lastV,lastI,temperature, stress, totalLoss;
 private volatile boolean arcing, conducting;
 private volatile SignalSampler.Snapshot reading,auxReading,primaryVoltageReading,secondaryCurrentReading;
 private boolean dirty;
 private int ticks;
 private static final int CONTACT_SLOTS=3;
 private ContactSlot[] contacts;
 private record Spec(UUID id,int mask,boolean ground,ContactPhysics.Path path,double coupling,double earthQuality,ExposureProfile.Gear gear){}
 private record Sample(Spec spec,double energy,double body,double hz){}
 private static final class ContactSlot {
  private Spec spec;private double energy,body,hz;
  synchronized Spec spec(){return spec;}
  synchronized Sample drain(){var result=new Sample(spec,energy,body,hz);energy=body=0;return result;}
  synchronized void assign(Spec s){if(spec==null||s==null||!spec.id().equals(s.id())){energy=body=0;hz=Double.NaN;}spec=s;}
  synchronized void add(Spec solved,double j,double b,double f){if(spec==null||solved==null||!spec.id().equals(solved.id()))return;energy=Math.min(1e12,energy+j);body=Math.min(1e12,body+b);if(f!=-1)hz=Double.isFinite(f)&&f>=0?f:Double.NaN;}
 }
 public GridEntity(BlockPos p,BlockState s){super(LabRegistry.GRID_ENTITY.get(),p,s);}
 private GridKind kind(){return ((GridBlock)getBlockState().getBlock()).kind;}
 GridKind gridKind(){return kind();}
 void linkBreaker(BlockPos pos){if(level instanceof ServerLevel server&&NativeAuthorityRuntime.linkPilot(server,this,pos))return;pilotTarget=pos.immutable();setChanged();}
 void remoteTrip(){if(kind().breaker()&&!failed){requested=false;tripped=true;dirty=true;}}
 private void clearLinks(){if(metalBridge!=null){metalBridge.close();metalBridge=null;}if(neighbors!=null){neighbors.values().forEach(NativeLink::close);neighbors.clear();}}
 @Override public void paused(){clearLinks();contact=false;contactMask=0;if(contacts!=null)for(var s:contacts)s.assign(null);}
 @Override public void remove(){clearLinks();super.remove();}
 private double limit(){return limit>0?limit:kind().rating;}
 public void toggle(){
   if(!kind().switching)return;
   if(level instanceof ServerLevel server&&NativeAuthorityRuntime.suppressed(server)){
     var panel=NativeAuthorityRuntime.livePanel(server,this);
     if(panel.getBoolean("failed")||panel.getBoolean("tripped"))return;
     if(!NativeAuthorityRuntime.commandSwitch(server,this,!panel.getBoolean("requested"),false,panel.getDouble("limit")))throw new IllegalStateException("native authority lost");
     return;
   }
   if(failed||tripped)return;command(!requested,false,limit());
 }
 public void command(boolean close,boolean reset,double amps){
   if(level instanceof ServerLevel server&&NativeAuthorityRuntime.commandSwitch(server,this,close,reset,amps))return;
   if(!kind().switching||!Double.isFinite(amps)||amps<1||amps>kind().rating)throw new IllegalArgumentException();
   if(failed)throw new IllegalArgumentException("Damaged switch must be replaced");
   if(reset){requested=false;tripped=false;stress=0;}
   else {requested=close&&!tripped;}
   limit=amps;setChanged();
 }
 @Override public boolean isNoisy(){return false;}
 @Override public void buildCircuit(CircuitBuilder nativeBuilder){
        var b=new PowerGridCircuitAccess(nativeBuilder);
   var k=kind();b.setTerminalCount(k.terminals);terminalPeak=new double[k.terminals];mainBranches=new java.util.ArrayList<>();coronaBranches=new java.util.ArrayList<>();instrumentMagnetizing=null;
   var a=b.terminalNode(0);var z=k.terminals==1?null:b.terminalNode(1);
   if(k.currentTransformer()||k.voltageTransformer()){
      var externalS1=b.terminalNode(2);var s2=b.terminalNode(3);var s1=b.addInternalNode();var internal=b.addInternalNode();
      b.addWire(new InstrumentSense(1e-6,externalS1,s1,false));
      b.addWire(new InstrumentSense(GridProtection.OPEN_R,a,z,true));
      b.addWire(new MainBranch(k.currentTransformer()?k.resistance:.2,a,internal));
      // Real passive coupling, with finite magnetizing impedance and permanent CT burden.
      instrumentMagnetizing=new TrapezoidalReactiveWire(Kind.INDUCTOR,k.currentTransformer()?.01:20,.02,State.ZERO,internal,z);b.addWire(instrumentMagnetizing);
      b.couple(k.currentTransformer()?100f:.01f,.005f,internal,z,s1,s2);
      b.addWire(new AuxiliaryBranch(k.currentTransformer()?1:10000000,s1,s2));
   } else if(k.arrester()){
      b.addWire(new ArresterBranch(clampFor(k),a,z));
   } else if(k.junction()){
      var hub=b.addInternalNode();for(int j=0;j<k.terminals;j++)b.addWire(new MainBranch(k.resistance*.5,b.terminalNode(j),hub));
   } else b.addWire(new MainBranch((k.switching&&!k.pilot())||k.arrester()||k==GridKind.GROUND?GridProtection.OPEN_R:k.resistance,a,z));
   if(k.exposed()||k==GridKind.GROUND||k==GridKind.MESH){
      if(k==GridKind.GROUND||k==GridKind.MESH){
      contacts=new ContactSlot[CONTACT_SLOTS];
      for(int n=0;n<CONTACT_SLOTS;n++){
       var state=new ContactSlot();contacts[n]=state;var body=b.addInternalNode();var suit=b.addInternalNode();
       for(int j=0;j<k.terminals;j++){b.addWire(new TouchBranch(state,b.terminalNode(j),body,1<<j,false,false));b.addWire(new TouchBranch(state,b.terminalNode(j),suit,1<<j,false,true));}
       b.addWire(new TouchBranch(state,body,null,0,true,false));b.addWire(new TouchBranch(state,suit,null,0,true,true));
      }
      }
      for(int j=0;j<k.terminals;j++)if(k.exposed())b.addWire(new CoronaBranch(b.terminalNode(j),j));
   }
 }
 static SurgeClamp clampFor(GridKind k){return new SurgeClamp(k.voltage*1.7,k.resistance,1e-8,1e6*k.voltage/145000); }
 private final class ArresterBranch extends SurgeClampWire implements IOuterHook {
   final SignalSampler sampler=new SignalSampler(true);
   final SurgeClamp clamp;
   ArresterBranch(SurgeClamp clamp,IElectricNode a,IElectricNode z){super(clamp,a,z);this.clamp=clamp;}
   @Override protected boolean failed(){return GridEntity.this.failed;}
   @Override public void postUpperSolve(){
     if(network==null||!isConverged())return;
     double v=potentialDifference(),i=current(),dt=network.getDeltaTime();
     if(!Double.isFinite(v)||!Double.isFinite(i)||dt<=0)return;
     lastV=v;lastI=i;conducting=!failed&&Math.abs(v)>clamp.knee();
     double e=GridProtection.dissipated(v,i,dt);
     totalLoss=Math.min(1e15,totalLoss+e);
     temperature=Math.max(0,temperature+e/kind().thermalCapacity()-temperature*dt*.03);
     if(!failed&&(totalLoss>=clamp.energyLimit()||temperature>350)){failed=true;conducting=false;dirty=true;}
     var r=sampler.add(v,i,dt);if(r!=null)reading=r;
   }
 }
 private final class InstrumentSense extends MonitoredResistance implements IOuterHook {
   final SignalSampler sampler=new SignalSampler(true);final boolean primary;
   InstrumentSense(double r,IElectricNode a,IElectricNode z,boolean primary){super(r,a,z);this.primary=primary;}
   @Override public void postUpperSolve(){if(getNetwork()==null||!isConverged())return;var r=sampler.add(potentialDifference(),current(),getNetwork().getDeltaTime());if(r!=null){if(primary)primaryVoltageReading=r;else secondaryCurrentReading=r;}}
 }
 private final class AuxiliaryBranch extends MonitoredResistance implements IOuterHook {
    final SignalSampler sampler=new SignalSampler(true);
    AuxiliaryBranch(double r,IElectricNode a,IElectricNode z){super(r,a,z);}
    @Override public void postUpperSolve(){
      if(getNetwork()==null||!isConverged())return;
      var s=sampler.add(potentialDifference(),current(),getNetwork().getDeltaTime());if(s!=null)auxReading=s;
    }
 }
 private final class TouchBranch extends MonitoredResistance implements IOuterHook{
   final ContactSlot slot;final int mask;final boolean earth,suit;private SignalSampler sampler=new SignalSampler();private UUID sampleOwner;
   private Spec solved;
   TouchBranch(ContactSlot slot,IElectricNode a,IElectricNode b,int mask,boolean earth,boolean suit){super(GridProtection.OPEN_R,a,b);this.slot=slot;this.mask=mask;this.earth=earth;this.suit=suit;}
   @Override public void preSolve(){
      var s=slot.spec();solved=s!=null&&(earth?s.ground():(s.mask()&mask)!=0)?s:null;
      UUID owner=solved==null?null:solved.id();if(!Objects.equals(owner,sampleOwner)){sampler=new SignalSampler();sampleOwner=owner;}
      double r=GridProtection.OPEN_R;
      if(solved!=null){var g=solved.gear();double c=solved.coupling()*(earth?Math.sqrt(solved.earthQuality()):1);
       r=suit?ContactPhysics.suitResistance(new ContactPhysics.Gear(false,false,g.wet(),g.continuity()),c):ExposureProfile.resistance(g,earth,solved.path(),c);}
      if(getResistance()!=r)setResistance(r);
   }
   @Override public void postUpperSolve(){
      var s=solved;if(s!=null&&getNetwork()!=null&&isConverged()){
         double v=potentialDifference(),i=current(),dt=getNetwork().getDeltaTime(),e=GridProtection.dissipated(v,i,dt);
         double body=suit?0:ExposureProfile.bodyShare(e,s.gear(),earth,s.path());var snap=suit?null:sampler.add(v,i,dt);
         slot.add(s,e,body,snap==null?-1:snap.frequency());
      }
   }
 }
 private final class CoronaBranch extends MonitoredResistance implements IOuterHook{
   final int index;double previous,peak;
   CoronaBranch(IElectricNode node,int index){super(GridProtection.OPEN_R,node,null);this.index=index;coronaBranches.add(this);}
   @Override public void preSolve(){double r=InsulationPhysics.coronaResistance(previous,kind().voltage,weatherWet,insulationWear);if(Math.abs(Math.log(r/getResistance()))>.12)setResistance(r);}
   @Override public void postUpperSolve(){
      if(getNetwork()==null||!isConverged())return;
      previous=potentialDifference();double dt=getNetwork().getDeltaTime();peak=Math.max(Math.abs(previous),peak*Math.exp(-dt*5));
      var arr=terminalPeak;if(arr!=null&&index<arr.length)arr[index]=peak;potentialPeak=Math.max(peak,potentialPeak*Math.exp(-dt*5));
      if(getResistance()<GridProtection.OPEN_R*.9){double e=GridProtection.dissipated(previous,current(),dt);coronaLoss=Math.min(1e9,coronaLoss+e);insulationWear=InsulationPhysics.advanceWear(insulationWear,e,kind().voltage);}
   }
 }
 private GridBranchDynamics.State electricalState(){return new GridBranchDynamics.State(requested,tripped,failed,flashLatched,temperature,stress,fuseHeat,totalLoss,insulationWear);}
 private void electricalState(GridBranchDynamics.State s){
   if(requested!=s.requested()||tripped!=s.tripped()||failed!=s.failed()||flashLatched!=s.flashLatched())dirty=true;
   requested=s.requested();tripped=s.tripped();failed=s.failed();flashLatched=s.flashLatched();temperature=s.temperature();stress=s.stress();fuseHeat=s.fuseHeat();totalLoss=s.loss();insulationWear=s.wear();
 }
 private final class MainBranch extends MonitoredResistance implements IOuterHook{
   final SignalSampler sampler=new SignalSampler(true);
   final GridBranchDynamics dynamics=new GridBranchDynamics();
   MainBranch(double r,IElectricNode a,IElectricNode z){super(r,a,z);mainBranches.add(this);}
   ArcPhysics.Gap gap(){return GridBranchDynamics.gap(kind(),physicalSwitchGap,motionFrame,weatherWet,insulationWear);}
   @Override public void preSolve(){
      double target=dynamics.resistance(kind(),electricalState(),earthQuality,groundValid,motionFrame,gap());
      if(target!=getResistance())setResistance(target);
      arcing=dynamics.arcing();conducting=target<GridProtection.OPEN_R*.5;
   }
   @Override public void postUpperSolve(){
      if(getNetwork()==null||!isConverged())return;
      double dt=getNetwork().getDeltaTime(),v=potentialDifference(),i=current();
      if(!Double.isFinite(v)||!Double.isFinite(i)||dt<=0)return;
      lastI=i;lastV=v;
      var result=dynamics.advance(kind(),electricalState(),limit(),v,i,dt,gap());electricalState(result.state());
      arcEnergy=Math.min(1e12,arcEnergy+result.arcJ());arcing=dynamics.arcing();
      if(result.flash()){flashFailure=true;dirty=true;}
      var s=sampler.add(v,i,dt);if(s!=null)reading=s;
   }
 }
 /** Effective local heated mass, not the entire steel support. Game calibration in J/K. */
 private static double thermalCapacity(GridKind k){return k.thermalCapacity();}
 private void connectAdjacent(){
   if(!kind().bus()&&kind()!=GridKind.MESH)return;
   if(neighbors==null)neighbors=new HashMap<>();
   var own=(GridBlock)getBlockState().getBlock();Set<BlockPos> wanted=new HashSet<>();
   for(Direction dir:Direction.Plane.HORIZONTAL){
     var layout=LargeEquipmentAssembly.layout(getBlockState());int ownIndex=own.terminalTowards(getBlockState(),dir);if(ownIndex<0)continue;
     var edge=layout==null?worldPosition:layout.cell(worldPosition,getBlockState().getValue(GridBlock.HORIZONTAL_FACING),layout.portCell(ownIndex));
     var adjacent=edge.relative(dir);if(!level.hasChunkAt(adjacent))continue;var q=LargeEquipmentAssembly.master(level,adjacent);if(worldPosition.asLong()>=q.asLong())continue;
     var state=level.getBlockState(q);if(!(state.getBlock() instanceof GridBlock b))continue;
     boolean compatible=kind()==GridKind.MESH?b.kind==GridKind.MESH:b.kind.bus();
     int i=own.terminalTowards(getBlockState(),dir),j=b.terminalTowards(state,dir.getOpposite());if(!compatible||i<0||j<0)continue;
     var otherLayout=LargeEquipmentAssembly.layout(state);if(otherLayout!=null&&!otherLayout.cell(q,state.getValue(GridBlock.HORIZONTAL_FACING),otherLayout.portCell(j)).equals(adjacent))continue;
     wanted.add(q);var old=neighbors.get(q);if(old!=null&&old.valid(level)&&old.a.getTerminal()==i&&old.b.getTerminal()==j)continue;
     if(old!=null){old.close();neighbors.remove(q);}var link=NativeLink.create(level,new BlockWireEndpoint(worldPosition,i),new BlockWireEndpoint(q,j),.00005f);if(link!=null)neighbors.put(q,link);
   }
   var it=neighbors.entrySet().iterator();while(it.hasNext()){var entry=it.next();if(!wanted.contains(entry.getKey())||!entry.getValue().valid(level)){entry.getValue().close();it.remove();}}
 }
 /** Same terrain sampling rule as the original loaded electrode. */
 void refreshGroundSample(ServerLevel server){
   if(kind()!=GridKind.GROUND||!server.hasChunkAt(worldPosition))return;
   var layout=LargeEquipmentAssembly.layout(getBlockState());
   double q=EarthNetwork.at(server,worldPosition.below(layout==null?1:layout.height));
   if(layout!=null)for(int j=1;j<layout.height;j++)for(Direction dir:Direction.Plane.HORIZONTAL)
     q=Math.max(q,EarthNetwork.at(server,worldPosition.below(j).relative(dir)));
   earthQuality=q;earthSampled=true;groundValid=q>0;
 }
 /** Explicit active rod only; mesh and ordinary metal do not imply earth. */
 double groundQuality(){return earthQuality;}
 @Override double legacyElectrodeQuality(){return groundedElectrode()?groundQuality():0;}
 boolean groundedElectrode(){return kind()==GridKind.GROUND&&groundValid;}
 private Vec3 terminal(int j){return IElectric.getTerminalPos(level,worldPosition,j);}
 private boolean clearGap(Vec3 a,Vec3 b){
   var hit=level.clip(new net.minecraft.world.level.ClipContext(a,b,net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,null));
   return hit.getType()==net.minecraft.world.phys.HitResult.Type.MISS||hit.getLocation().distanceToSqr(a)<.04||hit.getLocation().distanceToSqr(b)<.04;
 }
 @Override public AABB getRenderBoundingBox(){
   var k=LargeEquipmentAssembly.layout(getBlockState());if(k==null)return new AABB(worldPosition).inflate(kind().airSwitch?1:0);
   var f=getBlockState().getValue(GridBlock.HORIZONTAL_FACING);return new AABB(worldPosition).minmax(new AABB(k.cell(worldPosition,f,k.cells()-1))).inflate(1);
 }
 @Override public void tick(){super.tick();if(level!=null&&level.isClientSide)visual.tick(getBlockState().getValue(GridBlock.MOTION));}
 float visualMotion(float partial){return visual.fraction(partial,getBlockState().getValue(GridBlock.MOTION));}
 @Override void nativeVisualTick(ServerLevel server,CompoundTag state){
   super.nativeVisualTick(server,state);var n=state.getCompound("IEDGrid");var bs=getBlockState();
   int motion=n.getInt("motion");boolean closed=kind()==GridKind.FUSE?!n.getBoolean("tripped"):MotionProfile.contactClosed(motion,n.getBoolean("closed")&&!n.getBoolean("tripped")&&!n.getBoolean("failed"));
   if(kind().switching||kind()==GridKind.FUSE){var next=bs.setValue(GridBlock.MOTION,motion).setValue(GridBlock.CLOSED,closed);if(next!=bs){server.setBlock(worldPosition,next,3);setChanged();}}
 }
 @Override public void electricalTick(){
   if(!(level instanceof ServerLevel server))return;
   var k=kind();ticks++;
   if(k==GridKind.FUSE&&getBlockState().getValue(GridBlock.CLOSED)==tripped)
     level.setBlock(worldPosition,getBlockState().setValue(GridBlock.CLOSED,!tripped),3);
   if(ticks%10==1){var layout=LargeEquipmentAssembly.layout(getBlockState());weatherWet=level.isRainingAt(worldPosition.above(layout==null||layout.down?1:layout.height));}
   if(k==GridKind.GROUND&&ticks%10==1)refreshGroundSample(server);
   if(k.switching){
     var state=getBlockState();boolean desired=requested&&!tripped&&!failed;
     int motion=state.getValue(GridBlock.MOTION),speed=k.airSwitch?1:k.breaker()?5:4;
     int next=MotionProfile.advance(restoreMotion&&k.airSwitch?motionFrame:motion,desired,speed);restoreMotion=false;motionFrame=next;
     var geometry=LargeEquipmentAssembly.layout(state);double f=next/(double)MotionProfile.STEPS;
     if(k.airSwitch)physicalSwitchGap=AirSwitchGeometry.of(geometry).gap(next);
     boolean closed=MotionProfile.contactClosed(next,desired);
     if(next!=motion||state.getValue(GridBlock.CLOSED)!=closed)level.setBlock(worldPosition,state.setValue(GridBlock.MOTION,next).setValue(GridBlock.CLOSED,closed),3);
   }
   if(ticks%5==1){connectAdjacent();if(metalBridge==null)metalBridge=new MetalNetworkBridge();metalBridge.refresh(server,this);}
   if(k.pilot()&&tripped&&pilotTarget!=null){if(level.hasChunkAt(pilotTarget)&&level.getBlockEntity(pilotTarget) instanceof GridEntity breaker)breaker.remoteTrip();else PersistentGridRuntime.remoteTrip(server,pilotTarget);}
   if(contacts!=null)updateContacts(server,k);
   if(k.airSwitch)ConventionalContacts.movingConductors(server,this);
   if(arcEnergy>0){
     double joules=arcEnergy;arcEnergy=0;
     var facing=getBlockState().getValue(GridBlock.HORIZONTAL_FACING);
     // In a healthy enclosed interrupter the internal arc is not an exposed flash.
     var layout=LargeEquipmentAssembly.layout(getBlockState());
     if(k.airSwitch&&layout!=null&&arcing){double f=motionFrame/(double)MotionProfile.STEPS;ArcEffects.emit(server,worldPosition,layout.world(worldPosition,facing,layout.bladeTip(0,f)),layout.world(worldPosition,facing,layout.bladeTip(1,f)),joules,ticks,true);}
     else if(k.airSwitch&&layout==null&&arcing)ArcEffects.emit(server,worldPosition,MechanismGeometry.tip(worldPosition,facing,motionFrame/(double)MotionProfile.STEPS),MechanismGeometry.jaw(worldPosition,facing),joules,ticks,true);
     else if(failed&&layout!=null)ArcEffects.emit(server,worldPosition,terminal(0),terminal(1),joules,ticks,true);
     else if(failed)ArcEffects.emit(server,worldPosition,MechanismGeometry.world(worldPosition,facing,4,8.8,8),MechanismGeometry.world(worldPosition,facing,12,8.8,8),joules,ticks,true);
   }
   if(coronaLoss>0){double joules=coronaLoss;coronaLoss=0;totalLoss=Math.min(1e15,totalLoss+joules);ArcEffects.corona(server,terminal(0),joules,ticks);}
   // External arcs are now owned by the level-wide discharge engine.
   if(flashFailure){flashFailure=false;Vec3 center=worldPosition.getCenter();server.sendParticles(ParticleTypes.SMOKE,center.x,center.y+.4,center.z,12,.3,.3,.3,.03);if(level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING))level.explode(null,worldPosition.getX()+.5,worldPosition.getY()+.8,worldPosition.getZ()+.5,1.1f,Level.ExplosionInteraction.BLOCK);}
   if(dirty||ticks%40==0){dirty=false;setChanged();}
   PersistentGridRuntime.checkpointLoaded(this);
 }
 private void updateContacts(ServerLevel server,GridKind k){
   for(var slot:contacts){var sample=slot.drain();var s=sample.spec();if(s==null||sample.energy()<=0)continue;
    totalLoss=Math.min(1e15,totalLoss+sample.energy());
    if(server.getEntity(s.id()) instanceof LivingEntity e)ElectricalContactEngine.contact(server,e,sample.energy(),sample.body(),sample.hz(),s.path(),s.gear());
   }
   var area=new AABB(worldPosition).inflate(k==GridKind.GROUND||k==GridKind.MESH?2.4:.55);
   var candidates=new ArrayList<>(server.getEntitiesOfClass(LivingEntity.class,area,EntityArcTarget::eligible));
   candidates.sort(Comparator.comparingDouble((LivingEntity e)->e.position().distanceToSqr(worldPosition.getCenter())).thenComparingInt(LivingEntity::getId));
   var wanted=new LinkedHashMap<UUID,Spec>();
   for(var e:candidates){if(wanted.size()>=CONTACT_SLOTS)break;if(e instanceof Player p&&p.getAbilities().flying)continue;
     int mask=0;boolean step=false;double factor=1;var box=e.getBoundingBox().inflate(.12);
     if(k.exposed()){for(int n=0;n<k.terminals;n++){Vec3 point=terminal(n);var peak=terminalPeak;
       boolean direct=box.contains(point),near=peak!=null&&n<peak.length&&e.onGround()&&box.inflate(.32).contains(point)&&GridProtection.flashover(peak[n],k.voltage,.55,weatherWet)&&clearGap(point,EntityArcTarget.point(e,point));
       if(direct||near)mask|=1<<n;}}
     else if(e.onGround()&&(k==GridKind.MESH||groundValid)){Vec3 c=worldPosition.getCenter(),p=e.position();double dx=p.x-c.x,dz=p.z-c.z;
       if(Math.hypot(dx,dz)<2.4){double yaw=Math.toRadians(e.getYRot()),stride=Math.max(.12,Math.min(.65,e.getBbWidth()*.45)),sx=stride*Math.cos(yaw),sz=stride*Math.sin(yaw);
        factor=GroundField.stepCoupling(Math.hypot(dx+sx,dz+sz),Math.hypot(dx-sx,dz-sz),1,k==GridKind.MESH);if(factor>1e-4){mask=1;step=true;}}}
     if(mask==0)continue;double soil=EarthNetwork.feet(server,e);if(soil<=0&&Integer.bitCount(mask)<2)continue;
     var path=step?ContactPhysics.Path.STEP:Integer.bitCount(mask)>1?ContactPhysics.Path.HAND_HAND:ContactPhysics.Path.HAND_GROUND;
     wanted.put(e.getUUID(),new Spec(e.getUUID(),mask,soil>0,path,factor,soil,SafetyGear.profile(e)));
   }
   for(var slot:contacts){var old=slot.spec();if(old!=null)slot.assign(wanted.remove(old.id()));}
   for(var slot:contacts)if(slot.spec()==null&&!wanted.isEmpty()){var it=wanted.values().iterator();slot.assign(it.next());it.remove();}
   contact=false;suitContinuity=0;stepFactor=0;stepContact=false;
   for(var slot:contacts){var s=slot.spec();if(s!=null){contact=true;suitContinuity=Math.max(suitContinuity,s.gear().continuity());if(s.path()==ContactPhysics.Path.STEP){stepContact=true;stepFactor=Math.max(stepFactor,s.coupling());}}}
 }
 @Override protected void read(CompoundTag t,boolean client){
   super.read(t,client);if(!client&&t.hasUUID("IEDGridToken"))gridToken=t.getUUID("IEDGridToken");readGridState(t);
 }
 void readGridState(CompoundTag t){
   var n=t.getCompound("IEDGrid");
   if(n.contains("pilotTarget"))pilotTarget=BlockPos.of(n.getLong("pilotTarget"));
   requested=n.getBoolean("closed");tripped=n.getBoolean("tripped");failed=n.getBoolean("failed");flashLatched=n.getBoolean("flashLatched");double l=n.getDouble("limit");if(Double.isFinite(l)&&l>=1&&l<=kind().rating)limit=l;
   double f=n.getDouble("fuseHeat");fuseHeat=Double.isFinite(f)?Math.max(0,Math.min(ThermalFuse.MELT,f)):0;
   double w=n.getDouble("insulationWear");insulationWear=Double.isFinite(w)?Math.max(0,Math.min(1,w)):0;
   double heat=n.getDouble("heat"),loss=n.getDouble("loss");temperature=Double.isFinite(heat)?Math.max(0,heat):0;totalLoss=Double.isFinite(loss)?Math.max(0,loss):0;
   stress=Double.isFinite(n.getDouble("stress"))?Math.max(0,Math.min(100,n.getDouble("stress"))):0;
   if(kind()==GridKind.GROUND){try{var ground=GroundElectrodeState.read(n);earthQuality=ground.quality();earthSampled=ground.sampled();groundValid=ground.valid();}catch(IllegalArgumentException invalid){earthQuality=0;earthSampled=false;groundValid=false;}}
   weatherWet=n.getBoolean("weatherWet");motionFrame=Math.max(0,Math.min(MotionProfile.STEPS,n.getInt("motion")));
   physicalSwitchGap=n.contains("gap")&&Double.isFinite(n.getDouble("gap"))?Math.max(.001,n.getDouble("gap")):1;
   if(kind().airSwitch){restoreMotion=n.contains("motion",99);physicalSwitchGap=AirSwitchGeometry.of(LargeEquipmentAssembly.layout(getBlockState())).gap(motionFrame);}
   var branches=n.getList("branches",10);if(mainBranches!=null)for(int j=0;j<Math.min(mainBranches.size(),branches.size());j++)mainBranches.get(j).dynamics.load(branches.getCompound(j));
   var corona=n.getList("corona",10);if(coronaBranches!=null)for(int j=0;j<Math.min(coronaBranches.size(),corona.size());j++){var c=corona.getCompound(j);var branch=coronaBranches.get(j);branch.previous=c.getDouble("V");branch.peak=c.getDouble("Peak");}
   if(instrumentMagnetizing!=null&&n.contains("magV")&&n.contains("magI"))instrumentMagnetizing.restoreHistory(new State(n.getDouble("magV"),n.getDouble("magI")));
 }
 @Override protected void write(CompoundTag t,boolean client){
   super.write(t,client);if(!client)t.putUUID("IEDGridToken",persistentGridToken());if(!writeNativeProjection(t,"IEDGrid"))writeGridState(t);
 }
 void writeGridState(CompoundTag t){
   var n=new CompoundTag();if(pilotTarget!=null)n.putLong("pilotTarget",pilotTarget.asLong());n.putBoolean("closed",requested);n.putBoolean("tripped",tripped);n.putBoolean("failed",failed);n.putBoolean("flashLatched",flashLatched);n.putDouble("limit",limit());n.putDouble("heat",temperature);n.putDouble("insulationWear",insulationWear);n.putDouble("fuseHeat",fuseHeat);n.putDouble("loss",totalLoss);
   if(kind()==GridKind.GROUND)new GroundElectrodeState(earthQuality,earthSampled).write(n);
   n.putDouble("stress",stress);n.putBoolean("weatherWet",weatherWet);n.putInt("motion",motionFrame);n.putDouble("gap",physicalSwitchGap);
   if(kind().airSwitch){var geometry=AirSwitchGeometry.of(LargeEquipmentAssembly.layout(getBlockState()));geometry.write(n);n.putDouble("gap",geometry.gap(motionFrame));}
   var branches=new net.minecraft.nbt.ListTag();if(mainBranches!=null)for(var branch:mainBranches)branches.add(branch.dynamics.save());n.put("branches",branches);
   var corona=new net.minecraft.nbt.ListTag();if(coronaBranches!=null)for(var branch:coronaBranches){var c=new CompoundTag();c.putDouble("V",branch.previous);c.putDouble("Peak",branch.peak);corona.add(c);}n.put("corona",corona);
   if(instrumentMagnetizing!=null){var h=instrumentMagnetizing.history();n.putDouble("magV",h.voltage());n.putDouble("magI",h.current());}
   t.put("IEDGrid",n);
 }
 /** API subset avoids the GUI's world and pilot-target lookups. */
 CompoundTag apiPanel(){
   var t=new CompoundTag();var k=kind();t.putString("kind","grid");
   t.putBoolean("requested",requested);t.putBoolean("tripped",tripped);t.putBoolean("failed",failed);
   t.putBoolean("closed",k.switching&&MotionProfile.contactClosed(motionFrame,requested&&!tripped&&!failed));
   t.putInt("motion",motionFrame);t.putBoolean("arc",arcing);t.putBoolean("conducting",conducting);
   t.putBoolean("earth",groundValid);t.putDouble("earthQuality",earthQuality);
   if(k.airSwitch)t.putDouble("gap",physicalSwitchGap);
   if(k==GridKind.GROUND){t.putBoolean("earthSampled",earthSampled);t.putDouble("earthResistance",new GroundElectrodeState(earthQuality,earthSampled).resistance());}
   t.putDouble("rating",k.rating);t.putDouble("voltage",k.voltage);t.putDouble("limit",limit());
   t.putDouble("heat",temperature);t.putDouble("loss",totalLoss);t.putDouble("insulationWear",insulationWear);t.putDouble("peak",potentialPeak);
   var r=reading;if(r!=null){PanelData.putReading(t,r.reading());t.putDouble("frequency",r.frequency());t.putDouble("instantV",r.instantaneousV());t.putDouble("instantI",r.instantaneousI());t.putDouble("dt",r.dt());}
   return t;
 }
 public CompoundTag panelData(){
   var t=new CompoundTag();var k=kind();t.putString("kind","grid");t.putString("device",k.id);t.putBoolean("switching",k.switching);t.putBoolean("protection",k.protection());t.putBoolean("requested",requested);t.putBoolean("closed",k.switching&&MotionProfile.contactClosed(motionFrame,requested&&!tripped&&!failed));t.putInt("motion",motionFrame);t.putBoolean("tripped",tripped);t.putBoolean("failed",failed);
   if(pilotTarget!=null){t.putString("pilotTarget",pilotTarget.toShortString());if(level!=null&&level.hasChunkAt(pilotTarget)&&level.getBlockEntity(pilotTarget) instanceof GridEntity br&&br.kind().breaker()){t.putBoolean("pilotAvailable",true);t.putBoolean("pilotClosed",br.requested&&!br.tripped&&!br.failed&&br.motionFrame>=MotionProfile.STEPS);t.putBoolean("pilotTripped",br.tripped);}}
   t.putBoolean("weatherWet",weatherWet);t.putDouble("earthResistance",groundValid?k.resistance/Math.max(.05,earthQuality):GridProtection.OPEN_R);
   if(k.arrester()){var clamp=clampFor(k);t.putDouble("clampKnee",clamp.knee());t.putDouble("energyLimit",clamp.energyLimit());}t.putDouble("peak",potentialPeak);t.putBoolean("arc",arcing||WorldDischargeEngine.active(level,worldPosition));t.putBoolean("conducting",conducting);t.putBoolean("earth",groundValid);t.putDouble("earthQuality",earthQuality);t.putDouble("rating",k.rating);t.putDouble("voltage",k.voltage);t.putDouble("limit",limit());t.putDouble("heat",temperature);t.putDouble("insulationWear",insulationWear);t.putDouble("suitContinuity",suitContinuity);int count=0;if(contacts!=null)for(var slot:contacts)if(slot.spec()!=null)count++;t.putInt("contactCount",count);t.putDouble("stepCoupling",stepContact?stepFactor:0);t.putDouble("loss",totalLoss);t.putDouble("stress",k==GridKind.FUSE?fuseHeat/ThermalFuse.MELT:stress);
   var r=reading;if(r!=null){PanelData.putReading(t,r.reading());t.putDouble("frequency",r.frequency());t.putDouble("instantV",r.instantaneousV());t.putDouble("instantI",r.instantaneousI());}
   var ar=auxReading;if(ar!=null){t.putBoolean("aux",true);t.putDouble("auxV",ar.reading().rmsVolts());t.putDouble("burdenI",ar.reading().rmsAmps());}
   var pv=primaryVoltageReading;if(pv!=null){t.putBoolean("primaryMeasured",true);t.putDouble("primaryV",pv.reading().rmsVolts());}
   var si=secondaryCurrentReading;if(si!=null){t.putBoolean("secondaryMeasured",true);t.putDouble("auxI",si.reading().rmsAmps());}
   return t;
 }
}
