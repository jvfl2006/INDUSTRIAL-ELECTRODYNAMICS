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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.IElectricEntity.CircuitBuilder;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
import org.patryk3211.powergrid.electricity.sim.solver.IOuterHook;
import java.util.List;
import java.util.UUID;

/** One pole. Mutable electrical branches are updated only in the solver hook.
 * Ground uses Power Grid's reference node, not a free-energy source.
 */
public final class GridEntity extends ElectricBlockEntity {
 private volatile boolean requested, tripped, groundValid, contact, protectedContact, failed;
 private volatile int contactMask;
 private volatile double limit;
 private volatile double arcEnergy, contactEnergy, lastV,lastI,temperature, stress, totalLoss;
 private volatile boolean arcing, conducting;
 private volatile SignalSampler.Snapshot reading,auxReading;
 private boolean dirty;
 private int ticks;
 private UUID touching;
 public GridEntity(BlockPos p,BlockState s){super(LabRegistry.GRID_ENTITY.get(),p,s);}
 private GridKind kind(){return ((GridBlock)getBlockState().getBlock()).kind;}
 private double limit(){return limit>0?limit:kind().rating;}
 public void toggle(){if(!kind().switching||failed||tripped)return;command(!requested,false,limit());}
 public void command(boolean close,boolean reset,double amps){
   if(!kind().switching||!Double.isFinite(amps)||amps<1||amps>kind().rating)throw new IllegalArgumentException();
   if(failed)throw new IllegalArgumentException("Damaged switch must be replaced");
   if(reset){requested=false;tripped=false;stress=0;}
   else {requested=close&&!tripped;}
   limit=amps;setChanged();
 }
 @Override public boolean isNoisy(){return false;}
 @Override public void buildCircuit(CircuitBuilder b){
   var k=kind();b.setTerminalCount(k.terminals);
   var a=b.terminalNode(0);var z=k.terminals==1?null:b.terminalNode(1);
   if(k==GridKind.CT||k==GridKind.PT){
      var s1=b.terminalNode(2);var s2=b.terminalNode(3);var internal=b.addInternalNode();
      b.add(new MainBranch(k==GridKind.CT?k.resistance:.2,a,internal));
      // Real passive coupling, with finite magnetizing impedance and permanent CT burden.
      b.add(new TrapezoidalReactiveWire(Kind.INDUCTOR,k==GridKind.CT?.01:20,.02,State.ZERO,internal,z));
      b.couple(k==GridKind.CT?100f:.01f,.005f,internal,z,s1,s2);
      b.add(new AuxiliaryBranch(k==GridKind.CT?1:10000000,s1,s2));
   } else {
      b.add(new MainBranch(k.switching||k==GridKind.ARRESTER||k==GridKind.GROUND?GridProtection.OPEN_R:k.resistance,a,z));
   }
   if(k.exposed()){
      // The explicit simulated earth reference supplies a return only if the circuit actually has one.
      // Individual contact branches are electrically passive and normally high-impedance.
      b.add(new TouchBranch(a,1));
      if(z!=null)b.add(new TouchBranch(z,2));
   }
 }
 private final class AuxiliaryBranch extends ElectricWire implements IOuterHook {
    final SignalSampler sampler=new SignalSampler();
    AuxiliaryBranch(double r,IElectricNode a,IElectricNode z){super(r,a,z);}
    @Override public void postUpperSolve(){
      if(getNetwork()==null||!isConverged())return;
      var s=sampler.add(potentialDifference(),current(),getNetwork().getDeltaTime());if(s!=null)auxReading=s;
    }
 }
 private final class TouchBranch extends ElectricWire implements IOuterHook{
   final int mask;
   TouchBranch(IElectricNode a,int mask){super(GridProtection.OPEN_R,a,null);this.mask=mask;}
   @Override public void preSolve(){
      double r=(contactMask&mask)!=0?(protectedContact?1e7:1000):GridProtection.OPEN_R;
      if(getResistance()!=r)setResistance(r);
   }
   @Override public void postUpperSolve(){
      if((contactMask&mask)!=0&&getNetwork()!=null&&isConverged()){
         contactEnergy=Math.min(1e12,contactEnergy+GridProtection.dissipated(potentialDifference(),current(),getNetwork().getDeltaTime()));
      }
   }
 }
 private final class MainBranch extends ElectricWire implements IOuterHook{
   final SignalSampler sampler=new SignalSampler();
   double elapsed,previousI,oldV;boolean wasClosed,localArc,clamping;
   MainBranch(double r,IElectricNode a,IElectricNode z){super(r,a,z);}
   @Override public void preSolve(){
      var k=kind();double target=k.resistance;
      if(k==GridKind.GROUND)target=groundValid?k.resistance:GridProtection.OPEN_R;
      else if(k==GridKind.ARRESTER){
         double v=Math.abs(oldV);clamping=v>k.voltage*1.7||(clamping&&v>k.voltage*1.2);
         target=clamping?k.resistance:GridProtection.OPEN_R;
      }else if(k.switching){
         boolean close=requested&&!tripped&&!failed;
         if(wasClosed&&!close&&(Math.abs(previousI)>.25||(reading!=null&&reading.reading().rmsAmps()>.25))){localArc=true;elapsed=0;}
         if(!close&&!localArc&&k.airSwitch&&Math.abs(oldV)>k.voltage*1.8){localArc=true;elapsed=0;}
         if(close){localArc=false;elapsed=0;}
         if(localArc&&GridProtection.extinguish(elapsed,previousI,lastI,oldV,k.voltage,!k.airSwitch))localArc=false;
         target=close?k.resistance:localArc?GridProtection.arcResistance(.08,elapsed,!k.airSwitch):GridProtection.OPEN_R;
         wasClosed=close;
      }
      if(target!=getResistance())setResistance(target);
      arcing=localArc;conducting=target<GridProtection.OPEN_R*.5;
   }
   @Override public void postUpperSolve(){
      if(getNetwork()==null||!isConverged())return;
      double dt=getNetwork().getDeltaTime(),v=potentialDifference(),i=current();
      if(!Double.isFinite(v)||!Double.isFinite(i)||dt<=0)return;
      lastI=previousI;previousI=i;oldV=v;lastV=v;
      double e=GridProtection.dissipated(v,i,dt);totalLoss=Math.min(1e15,totalLoss+e);
      temperature=Math.max(0,Math.min(1e6,temperature+e/800-temperature*dt*.03));
      if(localArc){elapsed+=dt;arcEnergy=Math.min(1e12,arcEnergy+e);}
      if(kind().switching&&temperature>350&&!failed){failed=true;requested=false;tripped=true;dirty=true;}
      if(kind().protection()&&requested&&!tripped){
         var step=GridProtection.overload(stress,i,limit(),dt);stress=step.stress();
         if(step.trip()){tripped=true;requested=false;dirty=true;}
      }
      var s=sampler.add(v,i,dt);if(s!=null)reading=s;
   }
 }
 @Override public void electricalTick(){
   if(!(level instanceof ServerLevel server))return;
   var k=kind();ticks++;
   if(k==GridKind.GROUND&&ticks%10==1)groundValid=level.getBlockState(worldPosition.below()).isSolidRender(level,worldPosition.below())&&level.getBlockState(worldPosition.below(2)).isSolidRender(level,worldPosition.below(2));
   if(k.switching&&getBlockState().getValue(GridBlock.CLOSED)!=(requested&&!tripped))level.setBlock(worldPosition,getBlockState().setValue(GridBlock.CLOSED,requested&&!tripped),3);
   // Only sample close to exposed hardware; creative/spectator players never add a load.
   if(k.exposed()){
      AABB area=new AABB(worldPosition).move(0,.75,0).inflate(.16,.2,.16);
      List<Player> candidates=level.getEntitiesOfClass(Player.class,area,p->!p.isCreative()&&!p.isSpectator());
      Player victim=touching==null?null:server.getPlayerByUUID(touching);
      if(contact&&victim!=null&&contactEnergy>0){
         float damage=GridProtection.gameDamage(contactEnergy,protectedContact);
         if(damage>.25f){victim.hurt(level.damageSources().lightningBolt(),damage);if(damage>10)victim.setSecondsOnFire(2);}
      }
      contactEnergy=0;
      // Select one nearby exposed contact rather than shorting every terminal.
      // A grounded player must have an actual solver return path; floating sources do not magically supply earth current.
      Player next=null;int mask=0;
      var facing=getBlockState().getValue(GridBlock.HORIZONTAL_FACING);
      var right=facing.getClockWise();
      var center=worldPosition.getCenter().add(0,.43,0);
      var pa=center.add(-right.getStepX()*.32,0,-right.getStepZ()*.32);
      var pb=center.add(right.getStepX()*.32,0,right.getStepZ()*.32);
      for(Player candidate:candidates){
         if(!candidate.onGround()||candidate.getAbilities().flying)continue;
         var box=candidate.getBoundingBox().inflate(.14);
         boolean ca=box.contains(pa),cb=box.contains(pb);
         if(ca||cb){next=candidate;mask=ca?1:2;break;}
      }
      touching=next==null?null:next.getUUID();contact=next!=null;contactMask=mask;
      protectedContact=next!=null&&next.getOffhandItem().is(LabRegistry.INSULATING_SHIELD.get());
   }
   if(arcEnergy>0){
      double e=arcEnergy;arcEnergy=0;var p=worldPosition.getCenter().add(0,.38,0);
      server.sendParticles(ParticleTypes.ELECTRIC_SPARK,p.x,p.y,p.z,(int)Math.min(70,5+Math.log1p(e)*4),.27,.14,.27,.12);
      server.sendParticles(ParticleTypes.FLASH,p.x,p.y,p.z,1,0,0,0,0);
      if(e>1000&&ticks%4==0){
         // Gameplay-only thermal flash, not a calibrated arc injury model.
         for(Player victim:level.getEntitiesOfClass(Player.class,new AABB(worldPosition).inflate(1.3),p0->!p0.isCreative()&&!p0.isSpectator())){
            float damage=GridProtection.gameDamage(e,victim.getOffhandItem().is(LabRegistry.INSULATING_SHIELD.get()))*.35f;
            if(damage>0.25f)victim.hurt(level.damageSources().lightningBolt(),damage);
         }
      }
      if(ticks%4==0)server.playSound(null,worldPosition,SoundEvents.LIGHTNING_BOLT_IMPACT,SoundSource.BLOCKS,(float)Math.min(2,.1+Math.log1p(e)/10),1.3f);
   }
   if(dirty||ticks%40==0){dirty=false;setChanged();}
 }
 @Override protected void read(CompoundTag t,boolean client){
   super.read(t,client);var n=t.getCompound("IEDGrid");
   requested=n.getBoolean("closed");tripped=n.getBoolean("tripped");failed=n.getBoolean("failed");double l=n.getDouble("limit");if(Double.isFinite(l)&&l>=1&&l<=kind().rating)limit=l;
   double heat=n.getDouble("heat"),loss=n.getDouble("loss");temperature=Double.isFinite(heat)?Math.max(0,heat):0;totalLoss=Double.isFinite(loss)?Math.max(0,loss):0;
 }
 @Override protected void write(CompoundTag t,boolean client){
   super.write(t,client);var n=new CompoundTag();n.putBoolean("closed",requested);n.putBoolean("tripped",tripped);n.putBoolean("failed",failed);n.putDouble("limit",limit());n.putDouble("heat",temperature);n.putDouble("loss",totalLoss);t.put("IEDGrid",n);
 }
 public CompoundTag panelData(){
   var t=new CompoundTag();var k=kind();t.putString("kind","grid");t.putString("device",k.id);t.putBoolean("switching",k.switching);t.putBoolean("protection",k.protection());t.putBoolean("closed",requested);t.putBoolean("tripped",tripped);t.putBoolean("failed",failed);
   t.putBoolean("arc",arcing);t.putBoolean("conducting",conducting);t.putBoolean("earth",groundValid);t.putDouble("rating",k.rating);t.putDouble("voltage",k.voltage);t.putDouble("limit",limit());t.putDouble("heat",temperature);t.putDouble("loss",totalLoss);t.putDouble("stress",stress);
   var r=reading;if(r!=null){PanelData.putReading(t,r.reading());t.putDouble("frequency",r.frequency());t.putDouble("instantV",r.instantaneousV());t.putDouble("instantI",r.instantaneousI());}
   var ar=auxReading;if(ar!=null){t.putBoolean("aux",true);t.putDouble("auxV",ar.reading().rmsVolts());t.putDouble("auxI",ar.reading().rmsAmps());}
   return t;
 }
}
