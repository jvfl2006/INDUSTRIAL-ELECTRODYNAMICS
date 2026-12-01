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
 private record Coil(BlockPos pos,BlockPos end,int sign,boolean secondary,List<BlockPos> sections){}
 private record Layout(BlockPos root,List<BlockPos> path,List<Coil> coils){int segments(){return path.size();}}
 private record Candidate(Layout layout,int distance){}
 private List<Candidate> candidates=List.of();
 private BlockPos selected;
 private static final int SEARCH=4;
 private Layout layout;
 private List<NativeLink> links;
 private int pTurns,sTurns,age;
 private boolean invalidated;
 private String diagnosis="Searching within 4 blocks";
 private volatile double flux,energy;
 private volatile boolean saturated;
 private volatile SignalSampler.Snapshot[] readings;
 public SupervisorEntity(BlockPos p,BlockState s){super(LabRegistry.SUPERVISOR_ENTITY.get(),p,s);}
 private int p(){return pTurns>0?pTurns:100;}private int s(){return sTurns>0?sTurns:100;}
 private int turns(Coil c){return c.secondary?s():p();}
 private boolean magnetic(BlockPos q){return level!=null&&level.hasChunkAt(q)&&IndustrialPartBlock.magnetic(level.getBlockState(q));}
 private Layout fail(String why,BlockPos q){diagnosis=why+" @ "+q.toShortString();return null;}
 private List<BlockPos> neighbors(BlockPos p){
   var n=new ArrayList<BlockPos>(2);for(Direction d:Direction.values()){var q=p.relative(d);if(magnetic(q))n.add(q);}
   n.sort(Comparator.comparingLong(BlockPos::asLong));return n;
 }
 private Layout trace(BlockPos seed,Set<BlockPos> seen){
   var cells=new HashSet<BlockPos>();var todo=new ArrayDeque<BlockPos>();todo.add(seed);cells.add(seed);seen.add(seed);
   while(!todo.isEmpty()){
     var p=todo.removeFirst();
     for(var q:neighbors(p))if(cells.add(q)){seen.add(q);todo.add(q);}
     if(cells.size()>MAX_CORE)return fail("Core exceeds 124 cells",p);
   }
   BlockPos root=cells.stream().min(Comparator.comparingLong(BlockPos::asLong)).orElseThrow();
   for(var p:cells){
     for(Direction d:Direction.values())if(!level.hasChunkAt(p.relative(d)))return fail("Core near unloaded chunk",p);
     var st=level.getBlockState(p);
     if(st.getBlock() instanceof IndustrialPartBlock)return fail("Legacy winding: replace with linked winding",p);
     int degree=neighbors(p).size();if(degree!=2)return fail(degree<2?"Open magnetic path":"Magnetic junction",p);
     if(st.getBlock() instanceof LinkedCoilBlock){
       Direction a=st.getValue(LinkedCoilBlock.AXIS_DIRECTION);
       if(!magnetic(p.relative(a))||!magnetic(p.relative(a.getOpposite())))return fail("Winding axis must follow straight core",p);
     }
   }
   if(cells.size()<8)return fail("Need at least 8 core cells",root);
   var path=new ArrayList<BlockPos>();BlockPos prev=null,cur=root;
   do{
     path.add(cur);var n=neighbors(cur);var next=n.get(0).equals(prev)?n.get(1):n.get(0);
     prev=cur;cur=next;
     if(path.size()>cells.size())return fail("Invalid magnetic loop",cur);
   }while(!cur.equals(root));
   if(path.size()!=cells.size())return fail("Invalid magnetic component",root);
   var groups=new ArrayList<Coil>();var grouped=new HashSet<BlockPos>();
   for(var q:path){
     var st=level.getBlockState(q);
     if(!(st.getBlock() instanceof LinkedCoilBlock c)||grouped.contains(q))continue;
     Direction axis=st.getValue(LinkedCoilBlock.AXIS_DIRECTION);BlockPos first=q;
     while(LinkedCoilBlock.joins(st,level.getBlockState(first.relative(axis.getOpposite()))))first=first.relative(axis.getOpposite());
     var sections=new ArrayList<BlockPos>();BlockPos end=first;
     while(LinkedCoilBlock.joins(st,level.getBlockState(end))){
       sections.add(end.immutable());grouped.add(end);end=end.relative(axis);
       if(sections.size()>MAX_CORE)return fail("Winding too long",q);
     }
     end=end.relative(axis.getOpposite());
     int i=path.indexOf(first);Direction out=direction(first,path.get((i+1)%path.size()));
     if(groups.size()>=MAX_COILS)return fail("Too many winding groups (16)",first);
     for(int j=0;j<sections.size();j++){
       var p=sections.get(j);var state=level.getBlockState(p);
       if(state.getValue(LinkedCoilBlock.START)!=(j==0)||state.getValue(LinkedCoilBlock.END)!=(j==sections.size()-1))
         return fail("Replace old winding section to update end terminals",p);
       if(!(level.getBlockEntity(p) instanceof LinkedCoilEntity e))return fail("Winding not loaded",p);
       if(e.getElectricBehaviour().getConnections().entrySet().stream().anyMatch(entry->!entry.getValue().isEmpty()&&((entry.getKey().getTerminal()==0&&!state.getValue(LinkedCoilBlock.START))||(entry.getKey().getTerminal()==1&&!state.getValue(LinkedCoilBlock.END)))))return fail("Disconnect hidden legacy wire",p);
     }
     groups.add(new Coil(first,end,out==axis?1:-1,c.secondary,List.copyOf(sections)));
   }
   if(groups.stream().noneMatch(c->c.secondary)||groups.stream().allMatch(c->c.secondary))return fail("Need primary and secondary linked windings",root);
   groups.sort(Comparator.comparingLong(c->c.pos.asLong()));
   return new Layout(root,List.copyOf(path),List.copyOf(groups));
 }
 private static boolean hasWires(LinkedCoilEntity e){return e.getElectricBehaviour().getConnections().values().stream().anyMatch(v->!v.isEmpty());}
 private Layout scan(){
   var seeds=new ArrayList<BlockPos>();
   for(int x=-SEARCH;x<=SEARCH;x++)for(int y=-SEARCH;y<=SEARCH;y++)for(int z=-SEARCH;z<=SEARCH;z++){
     if(x*x+y*y+z*z>SEARCH*SEARCH)continue;var q=worldPosition.offset(x,y,z);if(magnetic(q))seeds.add(q);
   }
   seeds.sort(Comparator.<BlockPos>comparingDouble(q->q.distSqr(worldPosition)).thenComparingLong(BlockPos::asLong));
   var seen=new HashSet<BlockPos>();var found=new ArrayList<Candidate>();String firstError=null;
   for(var seed:seeds){
     if(seen.contains(seed))continue;
     var l=trace(seed,seen);
     if(l==null){if(firstError==null)firstError=diagnosis;continue;}
     found.add(new Candidate(l,(int)Math.ceil(Math.sqrt(seed.distSqr(worldPosition)))));
   }
   candidates=List.copyOf(found);
   if(found.isEmpty()){diagnosis=firstError==null?"No magnetic core within 4 blocks":firstError;return null;}
   Layout next=null;
   if(selected!=null){for(var c:found)if(c.layout.root.equals(selected))next=c.layout;if(next==null){diagnosis="Selected core unavailable; choose Auto or another core";return null;}}
   else if(layout!=null){for(var c:found)if(c.layout.root.equals(layout.root))next=c.layout;}
   if(next==null&&found.size()==1)next=found.get(0).layout;
   if(next==null){diagnosis="Multiple cores found; select one";return null;}
   for(var c:next.coils){
     if(turns(c)>WindingGeometry.capacity(c.sections.size()))return fail("Too many turns for winding; add sections or reduce turns",c.pos);
     for(var p:c.sections)if(level.getBlockEntity(p) instanceof LinkedCoilEntity e&&e.owner()!=null&&!e.owner().equals(worldPosition))return fail("Winding claimed by another controller",p);
   }
   diagnosis="Closed core: "+next.segments()+" cells / "+next.coils.size()+" windings";
   return next;
 }
 private static Direction direction(BlockPos a,BlockPos b){for(Direction d:Direction.values())if(a.relative(d).equals(b))return d;return null;}
 private void detach(){
   if(links!=null){for(var l:links)l.close();links=null;}
   if(layout!=null&&level!=null)for(var c:layout.coils)for(var p:c.sections)if(level.hasChunkAt(p)&&level.getBlockEntity(p) instanceof LinkedCoilEntity e)e.release(worldPosition);
 }
 void invalidateTopology(){invalidated=true;detach();}
 @Override public void paused(){invalidateTopology();}
 @Override public void remove(){detach();super.remove();}
 @Override public boolean isNoisy(){return false;}
 private boolean wired(){
   if(layout==null||level==null)return false;
   for(var c:layout.coils)for(var p:c.sections)if(level.hasChunkAt(p)&&level.getBlockEntity(p) instanceof LinkedCoilEntity e&&hasWires(e))return true;
   return false;
 }
 public void selectCore(CompoundTag t){
   if(wired()||energy>1e-4)throw new IllegalArgumentException();
   if(t.getBoolean("auto"))selected=null;
   else{var q=BlockPos.of(t.getLong("root"));if(candidates.stream().noneMatch(c->c.layout.root.equals(q)))throw new IllegalArgumentException();selected=q;}
   detach();layout=null;invalidated=true;setChanged();
 }
 public void configure(double p,double s){
   if(!Double.isFinite(p)||!Double.isFinite(s)||p!=(int)p||s!=(int)s||p<10||s<10||p>800||s>800||wired()||energy>1e-4)throw new IllegalArgumentException();
   if(layout!=null)for(var c:layout.coils)if((c.secondary?s:p)>WindingGeometry.capacity(c.sections.size()))throw new IllegalArgumentException();
   pTurns=(int)p;sTurns=(int)s;invalidated=true;setChanged();
 }
 private void rebuild(){flux=energy=0;saturated=false;readings=new SignalSampler.Snapshot[MAX_COILS];getElectricBehaviour().rebuildCircuit(false);notifyUpdate();}
 @Override public void electricalTick(){
   if(level==null||level.isClientSide||getElectricBehaviour().isPaused())return;
   if(links!=null&&links.stream().anyMatch(l->!l.valid(level))){invalidated=true;detach();}
   if(++age%20!=1&&!invalidated)return;
   Layout next=scan();
   if(invalidated||!Objects.equals(next,layout)){
     detach();layout=next;invalidated=false;rebuild();setChanged();
   }
   if(layout==null||links!=null)return;
   List<NativeLink> pending=new ArrayList<>();
   boolean ok=true;
   for(int j=0;j<layout.coils.size()&&ok;j++){
     var coil=layout.coils.get(j);
     for(var q:coil.sections){if(!(level.getBlockEntity(q) instanceof LinkedCoilEntity e)||!e.claim(worldPosition,j)){ok=false;break;}}
     if(!ok)break;
     for(int k=0;k<2;k++){
       var q=k==0?coil.pos:coil.end;
       int index=k==0?0:LinkedCoilBlock.returnIndex(level.getBlockState(q));
       var l=NativeLink.create(level,new BlockWireEndpoint(worldPosition,2*j+k),new BlockWireEndpoint(q,index),.00005f);
       if(l==null){ok=false;break;}pending.add(l);
     }
   }
   if(ok){
     links=pending;
     for(var c:layout.coils)for(int i=0;i<c.sections.size();i++)
       if(level.getBlockEntity(c.sections.get(i)) instanceof LinkedCoilEntity e)e.setVisualTurns(WindingGeometry.sectionTurns(turns(c),c.sections.size(),i));
   }else{pending.forEach(NativeLink::close);detach();diagnosis="Winding ports not ready / another controller";}
 }
 @Override public void buildCircuit(CircuitBuilder b){
   b.setTerminalCount(MAX_COILS*2);var l=layout;if(l==null)return;
   var ref=l.coils.get(0);int n=turns(ref);
   var commonA=b.addInternalNode();var commonB=b.terminalNode(1);
   var core=CoreMagnetics.forCore(n,l.segments());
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
   CoilPort(int slot,double l,double r,IElectricNode a,IElectricNode b,IElectricNode neg){super(Kind.INDUCTOR,l,r,State.ZERO,a,b,true);this.slot=slot;pos=a;this.neg=neg;}
   @Override protected void onSolved(double v,double i,double dt,State s){var q=sampler.add(pos.getVoltage()-neg.getVoltage(),getNode1()==pos?i:-i,dt);var rs=readings;if(q!=null&&rs!=null)rs[slot]=q;}
 }
 @Override protected void read(CompoundTag t,boolean client){
   var n=t.getCompound("IEDSupervisor");pTurns=n.getInt("p");sTurns=n.getInt("s");
   if(pTurns<10||pTurns>800)pTurns=100;if(sTurns<10||sTurns>800)sTurns=100;
   if(!client){selected=n.contains("selected")?BlockPos.of(n.getLong("selected")):null;invalidated=true;}
   super.read(t,client);
 }
 @Override protected void write(CompoundTag t,boolean client){
   super.write(t,client);var n=new CompoundTag();n.putInt("p",p());n.putInt("s",s());
   if(selected!=null)n.putLong("selected",selected.asLong());
   t.put("IEDSupervisor",n);
 }
 public CompoundTag panelData(){
   var t=new CompoundTag();t.putString("kind","supervisor");t.putString("diagnosis",diagnosis);t.putBoolean("formed",layout!=null&&links!=null);t.putBoolean("wired",wired());t.putInt("p",p());t.putInt("s",s());t.putDouble("flux",flux);t.putDouble("energy",energy);t.putBoolean("saturated",saturated);
   var choices=new net.minecraft.nbt.ListTag();for(var c:candidates){var tag=new CompoundTag();tag.putLong("root",c.layout.root.asLong());tag.putString("pos",c.layout.root.toShortString());tag.putInt("distance",c.distance);choices.add(tag);}t.put("choices",choices);if(selected!=null)t.putLong("selected",selected.asLong());if(layout!=null){t.putLong("root",layout.root.asLong());t.putInt("segments",layout.segments());var path=new net.minecraft.nbt.ListTag();for(var q:layout.path){var cell=new CompoundTag();cell.putInt("x",q.getX()-layout.root.getX());cell.putInt("y",q.getY()-layout.root.getY());cell.putInt("z",q.getZ()-layout.root.getZ());var st=level.getBlockState(q);cell.putInt("type",st.getBlock() instanceof LinkedCoilBlock c?(c.secondary?2:1):0);path.add(cell);}t.put("path",path);}
   var list=new net.minecraft.nbt.ListTag();if(layout!=null)for(int j=0;j<layout.coils.size();j++){var c=layout.coils.get(j);var tag=new CompoundTag();tag.putString("pos",c.pos.toShortString());tag.putBoolean("secondary",c.secondary);tag.putInt("turns",turns(c));tag.putInt("sections",c.sections.size());tag.putInt("capacity",WindingGeometry.capacity(c.sections.size()));tag.putInt("sign",c.sign);var r=readings==null?null:readings[j];if(r!=null){PanelData.putReading(tag,r.reading());tag.putDouble("hz",r.frequency());}list.add(tag);}t.put("coils",list);return t;
 }
}
