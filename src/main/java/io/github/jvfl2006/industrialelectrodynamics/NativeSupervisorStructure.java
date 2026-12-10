package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import io.github.jvfl2006.industrialelectrodynamics.physics.WindingGeometry;
import io.github.jvfl2006.industrialelectrodynamics.physics.CoreMagnetics;
import io.github.jvfl2006.industrialelectrodynamics.physics.CoreReluctanceNetwork;
import io.github.jvfl2006.industrialelectrodynamics.physics.GameCorePathGroups;
/** Bounded, non-loading discovery of closed cores. Every winding member
 * and its terminal orientation are captured before publishing a circuit. */
final class NativeSupervisorStructure {
 record Candidate(long root,int distance,CompoundTag layout,PersistentGridFootprint footprint){}
 record ScanResult(List<Candidate> choices,ListTag issues){}
 private NativeSupervisorStructure(){}
 private static BlockState state(ServerLevel l,BlockPos p){return NativeLoadedWorld.state(l,p);}
 /** Cache scoped strictly to a synchronous discovery call. Never retain
  * world or chunk references across ticks, and cache unloaded cells as null. */
 private static final class Scan {
  final ServerLevel level;
  final Map<Long,BlockState> states=new HashMap<>();
  final Map<Long,net.minecraft.world.level.chunk.LevelChunk> chunks=new HashMap<>();
  final List<PersistentGridFootprint> claimedStructures;
  final Map<Long,List<BlockPos>> adjacent=new HashMap<>();
  final Set<UUID> claimed;
  final ListTag issues=new ListTag();
  Candidate reject(BlockPos pos,String reason){
   if(issues.size()<16){var tag=new CompoundTag();tag.putString("reason",reason);tag.putString("pos",pos.toShortString());issues.add(tag);}
   return null;
  }
  Candidate requirements(BlockPos pos,SupervisorAssemblyClass family,int cells,int primary,int secondary,int packs){
   if(issues.size()<16){var tag=new CompoundTag();tag.putString("reason","requirements");tag.putString("pos",pos.toShortString());tag.putInt("cells",cells);tag.putInt("groups",primary+secondary);tag.putInt("primary",primary);tag.putInt("secondary",secondary);tag.putInt("packs",packs);tag.putInt("needCells",family.cells);tag.putInt("needGroups",family.groups);tag.putInt("needPacks",family.packs);issues.add(tag);}
   return null;
  }
  Scan(ServerLevel level,EmbeddedPermanentGrid grid,UUID owner){
   this.level=level;claimed=NativeWindingTopology.claimsExcept(grid,owner);
   claimedStructures=grid.deviceSpecs().stream().filter(d->d.type().equals("supervisor")&&!d.id().equals(owner)&&d.state().getCompound("IEDSupervisor").getBoolean("formed")&&d.state().contains("IEDFootprint",9)).map(d->PersistentGridFootprint.read(d.state())).toList();
  }
  BlockState state(BlockPos p){
   long key=p.asLong();if(!states.containsKey(key)){
    long ck=net.minecraft.world.level.ChunkPos.asLong(p.getX()>>4,p.getZ()>>4);
    if(!chunks.containsKey(ck))chunks.put(ck,NativeLoadedWorld.chunk(level,p));
    var chunk=chunks.get(ck);states.put(key,chunk==null?null:chunk.getBlockState(p));
   }return states.get(key);
  }
  boolean magnetic(BlockPos p){var s=state(p);return s!=null&&IndustrialPartBlock.magnetic(s);}
  List<BlockPos> neighbors(BlockPos p){
   return adjacent.computeIfAbsent(p.asLong(),key->{
    var out=new ArrayList<BlockPos>();for(var dir:Direction.values()){var q=p.relative(dir);if(magnetic(q))out.add(q);}
    out.sort(Comparator.comparingLong(BlockPos::asLong));return List.copyOf(out);
   });
  }
 }
 private static Direction direction(BlockPos a,BlockPos b){for(var d:Direction.values())if(a.relative(d).equals(b))return d;throw new IllegalArgumentException("nonadjacent core");}
 private static Candidate trace(Scan scan,EmbeddedPermanentGrid grid,BlockPos master,BlockPos seed,Set<BlockPos> seen){
  var l=scan.level;
  var cells=new HashSet<BlockPos>();var todo=new ArrayDeque<BlockPos>();cells.add(seed);seen.add(seed);todo.add(seed);
  while(!todo.isEmpty()){var p=todo.removeFirst();for(var q:scan.neighbors(p))if(cells.add(q)){seen.add(q);todo.add(q);}if(cells.size()>CoreMagnetics.MAX_SEGMENTS)return scan.reject(seed,"scan_limit");}
  if(cells.size()<8)return scan.reject(seed,"short_loop");
  var root=cells.stream().min(Comparator.comparingLong(BlockPos::asLong)).orElseThrow();
  var masterBlock=scan.state(master);if(masterBlock==null)return null;
  var family=WindingViewFactory.assemblyClass(masterBlock.getBlock());
  boolean branched=false;
  // Full ordinary-core cells have four times the nominal 8px cross-section.
  // Derive occupancy from the same square rule as the rendered block, not
  // from possibly stale blockstate properties in older chunks.
  var solidCells=new HashSet<BlockPos>();
  for(var p:cells)if(scan.state(p).getBlock() instanceof MagneticCoreBlock&&MagneticCoreGeometry.solidAt(p,q->cells.contains(q)&&scan.state(q).getBlock() instanceof MagneticCoreBlock))solidCells.add(p);
  int degreeSum=0;
  for(var p:cells){
   var s=scan.state(p);if(s==null||!(s.getBlock() instanceof MagneticCoreBlock||s.getBlock() instanceof NativeLinkedCoilBlock))return scan.reject(p,"incompatible_part");
   for(var dir:Direction.values())if(scan.state(p.relative(dir))==null)return scan.reject(p,"unloaded");
   int degree=scan.neighbors(p).size();
   if(degree<2||degree>2&&family==SupervisorAssemblyClass.STANDARD&&!solidCells.contains(p))return scan.reject(p,"open_or_branch");
   branched|=degree>2;
   degreeSum+=degree;
   if(s.getBlock() instanceof NativeLinkedCoilBlock){var axis=s.getValue(CoilGeometry.AXIS_DIRECTION);if(degree!=2||!scan.magnetic(p.relative(axis))||!scan.magnetic(p.relative(axis.getOpposite())))return scan.reject(p,"winding_axis");}
  }
  var path=new ArrayList<BlockPos>();
  if(branched){
   path.addAll(cells);path.sort(Comparator.comparingLong(BlockPos::asLong));
  }else{
   BlockPos prev=null,cur=root;
   do{path.add(cur);var n=scan.neighbors(cur);var next=n.get(0).equals(prev)?n.get(1):n.get(0);prev=cur;cur=next;if(path.size()>cells.size())return null;}while(!cur.equals(root));
   if(path.size()!=cells.size())return null;
  }
  var grouped=new HashSet<BlockPos>();var groups=new ArrayList<CompoundTag>();
  for(var q:path){
   var st=scan.state(q);if(!(st.getBlock() instanceof NativeLinkedCoilBlock coil)||grouped.contains(q))continue;
   var axis=st.getValue(CoilGeometry.AXIS_DIRECTION);BlockPos first=q;
   while(cells.contains(first.relative(axis.getOpposite()))&&NativeLinkedCoilBlock.joins(st,scan.state(first.relative(axis.getOpposite()))))first=first.relative(axis.getOpposite());
   var positions=new ArrayList<BlockPos>();var cursor=first;
   while(cells.contains(cursor)&&NativeLinkedCoilBlock.joins(st,scan.state(cursor))){if(!grouped.add(cursor))return null;positions.add(cursor);cursor=cursor.relative(axis);}
   if(groups.size()>=16||positions.isEmpty())return null;
   var members=new ListTag();
   for(int j=0;j<positions.size();j++){
    var pos=positions.get(j);var s=scan.state(pos);boolean start=j==0,end=j==positions.size()-1;
    if(s.getValue(CoilGeometry.START)!=start||s.getValue(CoilGeometry.END)!=end)return scan.reject(pos,"winding_join");
    var id=grid.deviceAt(pos.asLong()).orElse(null);
    if(id==null||!(NativeLoadedWorld.entity(l,pos) instanceof NativeLinkedCoilEntity view)||!view.nativeDeviceToken().equals(id))return scan.reject(pos,"winding_identity");
    if(scan.claimed.contains(id))return scan.reject(pos,"claimed");
    for(var cable:grid.incidentCables(id)){if(hidden(cable.a(),id,start,end)||hidden(cable.b(),id,start,end))return scan.reject(pos,"hidden_terminal");}
    var m=new CompoundTag();m.putUUID("id",id);m.putLong("pos",pos.asLong());m.putString("axis",axis.getName());m.putInt("spin",s.getValue(CoilGeometry.PORT_ROTATION));m.putBoolean("start",start);m.putBoolean("end",end);members.add(m);
   }
   var c=new CompoundTag();c.putLong("pos",first.asLong());c.putBoolean("secondary",coil.secondary);c.putInt("sections",positions.size());
   if(!branched){int i=path.indexOf(first);c.putInt("sign",direction(first,path.get((i+1)%path.size()))==axis?1:-1);}
   c.put("members",members);groups.add(c);
  }
  int secondaryGroups=(int)groups.stream().filter(c->c.getBoolean("secondary")).count();
  groups.sort(Comparator.comparingLong(c->c.getLong("pos")));
  var display=new ListTag();for(var q:path){var cell=new CompoundTag();cell.putInt("x",q.getX()-root.getX());cell.putInt("y",q.getY()-root.getY());cell.putInt("z",q.getZ()-root.getZ());cell.putInt("type",scan.state(q).getBlock() instanceof NativeLinkedCoilBlock c?(c.secondary?2:1):0);display.add(cell);}
  var volume=new LinkedHashSet<BlockPos>(cells);
  var outer=new ArrayDeque<BlockPos>(path);
  var depths=new HashMap<BlockPos,Integer>();
  var magneticOwner=new HashMap<BlockPos,BlockPos>();
  var magneticCounts=new HashMap<BlockPos,Integer>();
  for(var q:path){magneticOwner.put(q,q);magneticCounts.put(q,1);}
  int activeOuter=0;
  while(!outer.isEmpty()){
   var parent=outer.removeFirst();int depth=depths.getOrDefault(parent,0);
   for(var face:Direction.values()){
    var q=parent.relative(face);if(q.equals(master)||volume.contains(q))continue;
    var s=scan.state(q);if(s==null)return scan.reject(q,"unloaded");
    if(!UhvCorePackBlock.magneticPack(s)||s.getValue(UhvCorePackBlock.FACING)!=face.getOpposite())continue;
    boolean active=depth==0||s.is(LabRegistry.PARTS.get("uhv_magnetic_volume").get());
    var owner=magneticOwner.get(parent);
    if(active&&owner!=null){
     int count=magneticCounts.merge(owner,1,Integer::sum);
     if(count>CoreMagnetics.MAX_LANES)return scan.reject(q,"scan_limit");
     magneticOwner.put(q,owner);
     if(depth>0)activeOuter++;
    }
    if(volume.size()>=SupervisorVolumeMetadata.MAX_CELLS)return scan.reject(q,"scan_limit");
    volume.add(q);depths.put(q,depth+1);outer.addLast(q);
   }
  }
  // Each outer block points toward its parent. It remains in the
  // axial section of its original winding, never a magnetic core cell.
  var extensions=new ListTag();
  var extensionAxes=new HashMap<BlockPos,Direction.Axis>();
  var magneticVolume=new HashSet<BlockPos>(volume);
  // Physical winding occupancy is independent of the supervisor voltage class.
  {
   for(var group:groups){
    var members=group.getList("members",Tag.TAG_COMPOUND);
    var counts=new int[members.size()];Arrays.fill(counts,1);
    for(int i=0;i<members.size();i++){
     var anchor=BlockPos.of(members.getCompound(i).getLong("pos"));
     var axis=scan.state(anchor).getValue(CoilGeometry.AXIS_DIRECTION).getAxis();
     var queue=new ArrayDeque<BlockPos>();queue.add(anchor);extensionAxes.put(anchor,axis);
     while(!queue.isEmpty()){
      var parent=queue.removeFirst();
      for(var face:Direction.values()){
       if(face.getAxis()==axis)continue;
       var next=parent.relative(face);if(next.equals(master)||volume.contains(next))continue;
       var st=scan.state(next);if(st==null)return scan.reject(next,"unloaded");
       if(!st.is(LabRegistry.PARTS.get("uhv_winding_extension").get())||st.getValue(UhvCorePackBlock.FACING)!=face.getOpposite())continue;
       if(volume.size()>=SupervisorVolumeMetadata.MAX_CELLS)return scan.reject(next,"scan_limit");
       volume.add(next);extensionAxes.put(next,axis);queue.addLast(next);counts[i]++;
       var cell=new CompoundTag();cell.putInt("x",next.getX()-root.getX());cell.putInt("y",next.getY()-root.getY());cell.putInt("z",next.getZ()-root.getZ());cell.putInt("type",group.getBoolean("secondary")?2:1);
       cell.putLong("anchor",anchor.asLong());extensions.add(cell);
      }
     }
    }
    if(Arrays.stream(counts).sum()>members.size())group.putIntArray("windingCells",counts);
   }
  }
  var checked=new HashSet<BlockPos>(volume);for(var q:volume)for(var d:Direction.values())checked.add(q.relative(d));checked.remove(master);
  if(checked.size()>=PersistentGridFootprint.MAX_CELLS)return scan.reject(root,"scan_limit");
  var expected=new ArrayList<PersistentGridFootprint.Cell>();var masterState=scan.state(master);if(masterState==null)return null;
  expected.add(PersistentGridFootprint.Cell.expected(master,masterState.getBlock(),masterState.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING),-1,-1));
  var reinforcements=new ListTag();
  var sorted=new ArrayList<>(checked);sorted.sort(Comparator.comparingLong(BlockPos::asLong));for(var q:sorted){
   var s=scan.state(q);if(s==null)return null;
   boolean pack=UhvCorePackBlock.magneticPack(s);
   if(cells.contains(q)){expected.add(PersistentGridFootprint.Cell.expected(q,s.getBlock(),null,-1,-1));continue;}
   if(extensionAxes.containsKey(q)){
    expected.add(PersistentGridFootprint.Cell.expected(q,s.getBlock(),s.getValue(UhvCorePackBlock.FACING),-1,-1));continue;
   }
   // Original outer packs stay structural. Explicit magnetic-volume pieces
   // attached to an active parent contribute to the same virtual section.
   if(volume.contains(q)&&pack){
    expected.add(PersistentGridFootprint.Cell.expected(q,s.getBlock(),s.getValue(UhvCorePackBlock.FACING),-1,-1));
    var cell=new CompoundTag();cell.putInt("x",q.getX()-root.getX());cell.putInt("y",q.getY()-root.getY());cell.putInt("z",q.getZ()-root.getZ());cell.putInt("type",3);cell.putInt("depth",depths.get(q));if(depths.get(q)>1&&magneticOwner.containsKey(q))cell.putBoolean("activeOuter",true);reinforcements.add(cell);
    continue;
   }
   int mounts=0,extensionMounts=0;boolean nextToLoop=false;
   for(var dir:Direction.values()){
    var neighbor=q.relative(dir);
    if(magneticVolume.contains(neighbor))mounts|=1<<dir.ordinal();
    if(cells.contains(neighbor))nextToLoop=true;
    var axis=extensionAxes.get(neighbor);if(axis!=null&&dir.getAxis()!=axis)extensionMounts|=1<<dir.ordinal();
   }
   if(extensionMounts!=0||mounts==0)expected.add(PersistentGridFootprint.Cell.supervisorExtensionBoundary(q,mounts,extensionMounts,nextToLoop));else expected.add(nextToLoop?PersistentGridFootprint.Cell.supervisorMountBoundary(q,mounts):PersistentGridFootprint.Cell.supervisorShellBoundary(q,mounts));
  }
  // Each pack belongs to the segment its mounting face points toward.
  double reluctanceLength=0;
  int smallestSection=CoreMagnetics.MAX_LANES, reinforcementCount=0;
  var lanesByCell=new int[path.size()];
  var windingLanes=new HashMap<Long,Integer>();
  for(int i=0;i<path.size();i++){
   var segment=path.get(i);
   int physicalLanes=magneticCounts.get(segment);
   reinforcementCount+=physicalLanes-1;
   int lanes=physicalLanes+(solidCells.contains(segment)?3:0);
   if(lanes>CoreMagnetics.MAX_LANES)return scan.reject(segment,"scan_limit");
   reluctanceLength+=1.0/lanes;
   lanesByCell[i]=lanes;
   if(scan.state(segment).getBlock() instanceof NativeLinkedCoilBlock)windingLanes.put(segment.asLong(),lanes);
   smallestSection=Math.min(smallestSection,lanes);
  }
  if(!family.accepts(path.size(),groups.size()-secondaryGroups,secondaryGroups,reinforcementCount))return scan.requirements(root,family,path.size(),groups.size()-secondaryGroups,secondaryGroups,reinforcementCount);
  // Every winding uses its actual magnetic cross-section, including STANDARD.
  {
   for(var group:groups){
    var members=group.getList("members",Tag.TAG_COMPOUND);
    var crossSections=new int[members.size()];
    for(int i=0;i<members.size();i++)crossSections[i]=windingLanes.get(members.getCompound(i).getLong("pos"));
    group.putIntArray("windingLanes",crossSections);
   }
  }
  var layout=new CompoundTag();layout.putString("assemblyClass",family.name());layout.putInt("geometryScale",1);if(!solidCells.isEmpty())layout.putInt("solidCoreCells",solidCells.size());
  if(branched){
   var graph=coreGraph(scan,path,groups);
   var geometry=CoreReluctanceNetwork.reduce(lanesByCell,graph.edges(),graph.windings());
   if(geometry.isPresent()){
    var core=geometry.get();
    for(int i=0;i<groups.size();i++)groups.get(i).putInt("sign",core.windingSigns().get(i));
    for(int i=0;i<path.size();i++)display.getCompound(i).putFloat("fluxShare",core.fluxShares().get(i).floatValue());
    layout.putInt("magneticCycles",degreeSum/2-path.size()+1);
    layout.putDouble("branchedReluctance",core.reluctanceLength());
    layout.putDouble("fluxAreaLanes",core.fluxAreaLanes());
   }else{
    if(family!=SupervisorAssemblyClass.EXPERIMENTAL)return scan.reject(root,"split_winding_flux");
    boolean[] secondary=new boolean[groups.size()];
    for(int j=0;j<groups.size();j++)secondary[j]=groups.get(j).getBoolean("secondary");
    var independent=GameCorePathGroups.split(lanesByCell,graph.edges(),graph.windings(),secondary);
    if(independent.isEmpty()){
     var coupled=io.github.jvfl2006.industrialelectrodynamics.physics.GameCoupledCoreModes.reduce(lanesByCell,graph.edges(),graph.windings());
     if(coupled.isEmpty())return scan.reject(root,"split_winding_flux");
     var modes=new ListTag();
     for(var mode:coupled.get()){
      var tag=new CompoundTag();tag.putDouble("reluctance",mode.length());tag.putDouble("area",mode.area());
      var values=new ListTag();for(double value:mode.coefficients())values.add(DoubleTag.valueOf(value));
      tag.put("coefficients",values);modes.add(tag);
     }
     for(var group:groups)group.putInt("sign",1);
     layout.put("coupledModes",modes);
    }else{
    var paths=new ListTag();
    for(var g:independent.get()){
     var tag=new CompoundTag();
     tag.putIntArray("slots",g.slots().stream().mapToInt(Integer::intValue).toArray());
     tag.putDouble("reluctance",g.geometry().reluctanceLength());
     tag.putDouble("area",g.geometry().fluxAreaLanes());
     for(int j=0;j<g.slots().size();j++)groups.get(g.slots().get(j)).putInt("sign",g.geometry().windingSigns().get(j));
     paths.add(tag);
    }
    layout.put("independentPaths",paths);
    }
   }
  }
  var cs=new ListTag();cs.addAll(groups);
  layout.putDouble("effectiveSegments",reluctanceLength);
  layout.putInt("reinforcementCount",reinforcementCount);if(activeOuter>0)layout.putInt("activeOuterCells",activeOuter);
  layout.putInt("volumeCells",volume.size());layout.putInt("supportCells",volume.size()-cells.size()-reinforcementCount-extensions.size());if(!extensions.isEmpty())layout.put("windingExtensions",extensions);
  layout.putInt("minimumLanes",smallestSection);layout.putBoolean("formed",true);layout.putBoolean("bound",true);layout.putLong("root",root.asLong());layout.putInt("segments",path.size());layout.put("coils",cs);layout.put("path",display);layout.put("reinforcements",reinforcements);
  var footprint=new PersistentGridFootprint(expected);
  if(scan.claimedStructures.stream().anyMatch(footprint::overlaps))return scan.reject(root,"claimed");
  return new Candidate(root.asLong(),(int)Math.ceil(Math.sqrt(seed.distSqr(master))),layout,footprint);
 }
 private record CoreGraph(List<CoreReluctanceNetwork.Edge> edges,List<CoreReluctanceNetwork.Winding> windings){}
 private static CoreGraph coreGraph(Scan scan,List<BlockPos> path,List<CompoundTag> groups){
  var index=new HashMap<BlockPos,Integer>();
  for(int i=0;i<path.size();i++)index.put(path.get(i),i);
  var edges=new ArrayList<CoreReluctanceNetwork.Edge>();
  var edgeIndex=new HashMap<CoreReluctanceNetwork.Edge,Integer>();
  for(int i=0;i<path.size();i++)for(var neighbor:scan.neighbors(path.get(i))){
   int j=index.get(neighbor);
   if(i<j){var edge=new CoreReluctanceNetwork.Edge(i,j);edgeIndex.put(edge,edges.size());edges.add(edge);}
  }
  var windings=new ArrayList<CoreReluctanceNetwork.Winding>();
  for(var group:groups){
   var cell=BlockPos.of(group.getLong("pos"));
   var axis=scan.state(cell).getValue(CoilGeometry.AXIS_DIRECTION);
   int from=index.get(cell),to=index.get(cell.relative(axis));
   int edge=edgeIndex.get(new CoreReluctanceNetwork.Edge(Math.min(from,to),Math.max(from,to)));
   windings.add(new CoreReluctanceNetwork.Winding(edge,from<to?1:-1));
  }
  return new CoreGraph(List.copyOf(edges),List.copyOf(windings));
 }
 private static boolean hidden(EmbeddedPermanentGrid.Terminal t,UUID id,boolean start,boolean end){return t.device().equals(id)&&(t.index()==0&&!start||t.index()==1&&!end);}
 static List<Candidate> scan(ServerLevel l,EmbeddedPermanentGrid grid,UUID owner,BlockPos master){return scanDetailed(l,grid,owner,master).choices();}
 static ScanResult scanDetailed(ServerLevel l,EmbeddedPermanentGrid grid,UUID owner,BlockPos master){
  var scan=new Scan(l,grid,owner);
  var seeds=new ArrayList<BlockPos>();for(int x=-4;x<=4;x++)for(int y=-4;y<=4;y++)for(int z=-4;z<=4;z++){if(x*x+y*y+z*z>16)continue;var q=master.offset(x,y,z);if(scan.magnetic(q))seeds.add(q);}
  seeds.sort(Comparator.<BlockPos>comparingDouble(q->q.distSqr(master)).thenComparingLong(BlockPos::asLong));
  var seen=new HashSet<BlockPos>();var found=new ArrayList<Candidate>();
  for(var seed:seeds)if(!seen.contains(seed)){var c=trace(scan,grid,master,seed,seen);if(c!=null)found.add(c);}
  return new ScanResult(List.copyOf(found),scan.issues.copy());
 }
 static Candidate choose(List<Candidate> choices,CompoundTag n){
  if(n.contains("selected",4)){long selected=n.getLong("selected");return choices.stream().filter(c->c.root()==selected).findFirst().orElse(null);}
  return choices.size()==1?choices.get(0):null;
 }
 static boolean fits(Candidate c,CompoundTag n){
  var layout=SupervisorSettings.restore(n,c.layout());
  for(var tag:layout.getList("coils",10)){var coil=(CompoundTag)tag;if(NativeWindingTopology.configuredTurns(n,coil)>NativeWindingTopology.capacity(coil))return false;}return true;
 }
 static boolean matchesLoaded(ServerLevel l,CompoundTag n){
  for(var tag:n.getList("coils",10))for(var value:((CompoundTag)tag).getList("members",10)){
   var m=(CompoundTag)value;var pos=BlockPos.of(m.getLong("pos"));var s=state(l,pos);if(s==null)continue;
   if(!(s.getBlock() instanceof NativeLinkedCoilBlock)||!(NativeLoadedWorld.entity(l,pos) instanceof NativeLinkedCoilEntity view)||!view.nativeDeviceToken().equals(m.getUUID("id"))||!s.getValue(CoilGeometry.AXIS_DIRECTION).getName().equals(m.getString("axis"))||s.getValue(CoilGeometry.PORT_ROTATION)!=m.getInt("spin")||s.getValue(CoilGeometry.START)!=m.getBoolean("start")||s.getValue(CoilGeometry.END)!=m.getBoolean("end"))return false;
  }return true;
 }
 static String diagnosis(List<Candidate> choices,CompoundTag n,boolean suspended){
  if(suspended)return "solver_suspended";
  if(n.getBoolean("formed"))return "formed";
  if(choices.isEmpty())return "no_candidate";
  if(choices.size()>1&&!n.contains("selected",4))return "choose_candidate";
  var candidate=choose(choices,n);
  if(candidate==null)return "selection_missing";
  if(!fits(candidate,n))return "capacity_mismatch";
  return "awaiting_formation";
 }
 static ListTag choices(List<Candidate> cs){var list=new ListTag();for(var c:cs){var t=new CompoundTag();t.putLong("root",c.root());t.putString("pos",BlockPos.of(c.root()).toShortString());t.putInt("distance",c.distance());list.add(t);}return list;}
}
