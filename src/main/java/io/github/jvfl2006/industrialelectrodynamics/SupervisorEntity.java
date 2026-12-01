package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.ReactiveCompanion.Kind;
import io.github.jvfl2006.industrialelectrodynamics.physics.ReactiveCompanion.State;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.IElectricEntity.CircuitBuilder;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import java.util.*;

/** Closed single magnetic loop, arbitrary orientation, at most 16 independent winding ports.
 * Each coil has two real terminals. Series/parallel and polarity are external wiring,
 * not an assumed summation of sections. The supervisor owns one reciprocal passive circuit.
 */
public final class SupervisorEntity extends ElectricBlockEntity{
 static final int MAX_COILS=16,MAX_CORE=124;
 private record Coil(BlockPos pos,int sign,boolean secondary){}
 private record Layout(int segments,List<Coil> coils){}
 private Layout layout;
 private List<NativeLink> links;
 private int pTurns,sTurns,age;
 private boolean invalidated;
 private String diagnosis="Place beside one closed core";
 private volatile double flux,energy;
 private volatile boolean saturated;
 private volatile SignalSampler.Snapshot[] readings;
 public SupervisorEntity(BlockPos p,BlockState s){super(LabRegistry.SUPERVISOR_ENTITY.get(),p,s);}
 private int p(){return pTurns>0?pTurns:100;}private int s(){return sTurns>0?sTurns:100;}
 private int turns(Coil c){return c.secondary?s():p();}
 private boolean magnetic(BlockPos q){return level!=null&&level.hasChunkAt(q)&&(level.getBlockState(q).getBlock() instanceof MagneticCoreBlock||level.getBlockState(q).getBlock() instanceof LinkedCoilBlock);}
 private Layout fail(String why,BlockPos q){diagnosis=why+" @ "+q.toShortString();return null;}
 private Layout scan(){
   BlockPos start=null;
   for(Direction dir:Direction.values())if(magnetic(worldPosition.relative(dir))){
     if(start!=null)return fail("Supervisor must touch one segment",worldPosition);start=worldPosition.relative(dir);
   }
   if(start==null)return fail("No adjacent new core",worldPosition);
   Set<BlockPos> visited=new HashSet<>();List<Coil> coils=new ArrayList<>();
   BlockPos prev=null,cur=start;
   // Establish deterministic path direction from the first pair; sign is winding arrow vs path.
   while(true){
     if(!visited.add(cur)||visited.size()>MAX_CORE)return fail("Repeated or oversized core",cur);
     List<BlockPos> n=new ArrayList<>(2);for(Direction dir:Direction.values()){
       BlockPos q=cur.relative(dir);if(!level.hasChunkAt(q))return fail("Unloaded neighbor",q);
       if(magnetic(q))n.add(q);
       if(!q.equals(worldPosition)&&level.getBlockState(q).getBlock() instanceof SupervisorBlock)return fail("Second supervisor",q);
     }
     if(n.size()!=2)return fail(n.size()<2?"Open magnetic path":"Magnetic junction",cur);
     if(prev==null){n.sort(Comparator.comparingLong(BlockPos::asLong));prev=n.get(1);}
     BlockPos next=n.get(0).equals(prev)?n.get(1):n.get(0);
     if(!n.contains(prev))return fail("Broken traversal",cur);
     var bs=level.getBlockState(cur);
     if(bs.getBlock() instanceof LinkedCoilBlock c){
       Direction in=direction(prev,cur),out=direction(cur,next),axis=bs.getValue(LinkedCoilBlock.AXIS_DIRECTION);
       if(in==null||in!=out||out.getAxis()!=axis.getAxis())return fail("Coil axis must follow a straight core",cur);
       if(coils.size()>=MAX_COILS)return fail("Too many coils (16)",cur);
       coils.add(new Coil(cur.immutable(),out==axis?1:-1,c.secondary));
     }
     if(next.equals(start))break;
     prev=cur;cur=next;
   }
   if(visited.size()<8||coils.size()<2)return fail("Need at least 8 core cells and two coils",start);
   if(coils.stream().noneMatch(c->c.secondary)||coils.stream().allMatch(c->c.secondary))return fail("Need both winding types",start);
   // Stable slot order; retain sign computed along magnetic path.
   coils.sort(Comparator.comparingLong(c->c.pos.asLong()));
   diagnosis="Closed 3D loop: "+visited.size()+" segments / "+coils.size()+" independent coils";
   return new Layout(visited.size(),List.copyOf(coils));
 }
 private static Direction direction(BlockPos a,BlockPos b){for(Direction d:Direction.values())if(a.relative(d).equals(b))return d;return null;}
 private void detach(){
   if(links!=null){for(var l:links)l.close();links=null;}
   if(layout!=null&&level!=null)for(var c:layout.coils)if(level.hasChunkAt(c.pos)&&level.getBlockEntity(c.pos) instanceof LinkedCoilEntity e)e.release(worldPosition);
 }
 void invalidateTopology(){invalidated=true;detach();}
 @Override public void paused(){invalidateTopology();}
 @Override public void remove(){detach();super.remove();}
 @Override public boolean isNoisy(){return false;}
 private boolean wired(){
   if(layout==null||level==null)return false;
   for(var c:layout.coils)if(level.hasChunkAt(c.pos)&&level.getBlockEntity(c.pos) instanceof LinkedCoilEntity e&&e.getElectricBehaviour().getConnections().values().stream().anyMatch(v->!v.isEmpty()))return true;
   return false;
 }
 public void configure(double p,double s){
   if(!Double.isFinite(p)||!Double.isFinite(s)||p!=(int)p||s!=(int)s||p<10||s<10||p>800||s>800||wired()||energy>1e-4)throw new IllegalArgumentException();
   pTurns=(int)p;sTurns=(int)s;invalidated=true;setChanged();
 }
 private void rebuild(){flux=energy=0;saturated=false;readings=new SignalSampler.Snapshot[MAX_COILS];getElectricBehaviour().rebuildCircuit(false);notifyUpdate();}
 @Override public void electricalTick(){
   if(level==null||level.isClientSide||getElectricBehaviour().isPaused())return;
   if(links!=null&&links.stream().anyMatch(l->!l.valid(level))){invalidated=true;detach();}
   if(++age%10!=1&&!invalidated)return;
   Layout next=scan();
   if(invalidated||!Objects.equals(next,layout)){
     detach();layout=next;invalidated=false;rebuild();setChanged();
   }
   if(layout==null||links!=null)return;
   List<NativeLink> pending=new ArrayList<>();
   boolean ok=true;
   for(int j=0;j<layout.coils.size()&&ok;j++){
     var coil=layout.coils.get(j);
     if(!(level.getBlockEntity(coil.pos) instanceof LinkedCoilEntity e)||!e.claim(worldPosition,j)){ok=false;break;}
     for(int k=0;k<2;k++){
       var l=NativeLink.create(level,new BlockWireEndpoint(worldPosition,2*j+k),new BlockWireEndpoint(coil.pos,k),.00005f);
       if(l==null){ok=false;break;}pending.add(l);
     }
   }
   if(ok)links=pending;else{pending.forEach(NativeLink::close);detach();diagnosis="Coil port not ready / another supervisor";}
 }
 @Override public void buildCircuit(CircuitBuilder b){
   b.setTerminalCount(MAX_COILS*2);var l=layout;if(l==null)return;
   var ref=l.coils.get(0);int n=turns(ref);
   var commonA=b.addInternalNode();var commonB=b.terminalNode(1);
   var core=CoreMagnetics.forCore(n,l.segments);
   b.add(new SaturableCoreWire(core,commonA,commonB){
      @Override protected void onSample(double q,double e,boolean sat){flux=q/n;energy=e;saturated=sat;}
   });
   for(int j=0;j<l.coils.size();j++){
      var c=l.coils.get(j);int t=turns(c);
      var a=b.terminalNode(2*j);var z=b.terminalNode(2*j+1);var inner=j==0?commonA:b.addInternalNode();
      double r=1.72e-8*.4*t/6e-6;
      double leakage=Math.max(1e-6,core.inductance()*.005*Math.pow((double)t/n,2));
      b.add(new CoilPort(j,leakage,r,a,inner,z));
      if(j!=0)b.couple((float)((double)t/n*c.sign*ref.sign),.001f,commonA,commonB,inner,z);
   }
 }
 private final class CoilPort extends TrapezoidalReactiveWire{
   final int slot;final IElectricNode pos,neg;final SignalSampler sampler=new SignalSampler();
   CoilPort(int slot,double l,double r,IElectricNode a,IElectricNode b,IElectricNode neg){super(Kind.INDUCTOR,l,r,State.ZERO,a,b);this.slot=slot;pos=a;this.neg=neg;}
   @Override protected void onSolved(double v,double i,double dt,State s){var q=sampler.add(pos.getVoltage()-neg.getVoltage(),getNode1()==pos?i:-i,dt);var rs=readings;if(q!=null&&rs!=null)rs[slot]=q;}
 }
 @Override protected void read(CompoundTag t,boolean client){
   var n=t.getCompound("IEDSupervisor");pTurns=n.getInt("p");sTurns=n.getInt("s");
   if(pTurns<10||pTurns>800)pTurns=100;if(sTurns<10||sTurns>800)sTurns=100;
   if(client){
     long[] pos=n.getLongArray("coils");int[] signs=n.getIntArray("signs");int seg=n.getInt("segments");
     if(pos.length>=2&&pos.length<=MAX_COILS&&signs.length==pos.length&&seg>=8&&seg<=MAX_CORE){List<Coil> c=new ArrayList<>();for(int i=0;i<pos.length;i++)c.add(new Coil(BlockPos.of(pos[i]),signs[i]<0?-1:1,Math.abs(signs[i])==2));layout=new Layout(seg,List.copyOf(c));}else layout=null;
   }else invalidated=true;
   super.read(t,client);
 }
 @Override protected void write(CompoundTag t,boolean client){
   super.write(t,client);var n=new CompoundTag();n.putInt("p",p());n.putInt("s",s());
   if(layout!=null){n.putInt("segments",layout.segments);n.putLongArray("coils",layout.coils.stream().mapToLong(c->c.pos.asLong()).toArray());n.putIntArray("signs",layout.coils.stream().mapToInt(c->c.sign*(c.secondary?2:1)).toArray());}
   t.put("IEDSupervisor",n);
 }
 public CompoundTag panelData(){
   var t=new CompoundTag();t.putString("kind","supervisor");t.putString("diagnosis",diagnosis);t.putBoolean("formed",layout!=null&&links!=null);t.putBoolean("wired",wired());t.putInt("p",p());t.putInt("s",s());t.putDouble("flux",flux);t.putDouble("energy",energy);t.putBoolean("saturated",saturated);
   var list=new net.minecraft.nbt.ListTag();if(layout!=null)for(int j=0;j<layout.coils.size();j++){var c=layout.coils.get(j);var tag=new CompoundTag();tag.putString("pos",c.pos.toShortString());tag.putBoolean("secondary",c.secondary);tag.putInt("turns",turns(c));tag.putInt("sign",c.sign);var r=readings==null?null:readings[j];if(r!=null)PanelData.putReading(tag,r.reading());list.add(tag);}t.put("coils",list);return t;
 }
}
