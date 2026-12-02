package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import java.util.*;
/** Finite passive star of actual native endpoints touching a complete metal
 * component. No nodes for individual blocks. Only the canonical endpoint
 * creates links; invalid/truncated components fail closed (no new connection).
 * Game contact tolerance and resistance are not engineering specifications. */
final class MetalNetworkBridge {
 record Port(BlockPos pos,int terminal) implements Comparable<Port>{
  public int compareTo(Port p){int c=Long.compare(pos.asLong(),p.pos.asLong());return c!=0?c:Integer.compare(terminal,p.terminal);}
  BlockWireEndpoint endpoint(){return new BlockWireEndpoint(pos,terminal);}
 }
 record Edge(Port root,Port end){}
 private final Map<Edge,NativeLink> links=new HashMap<>();
 private static final int MAX_PORTS=16,MAX_COMPONENTS=8;
 static boolean touches(ServerLevel l,BlockPos metal,Vec3 terminal){
  Vec3 surface=DischargeTargetResolver.surface(l,metal,terminal);
  return surface!=null&&surface.distanceToSqr(terminal)<=.27*.27;
 }
 private static List<Port> ports(ServerLevel l,Set<BlockPos> cells){
  var result=new TreeSet<Port>();
  for(var p:cells)for(Direction d:Direction.values()){
   var q=LargeEquipmentAssembly.master(l,p.relative(d));if(!l.hasChunkAt(q)||!(l.getBlockEntity(q) instanceof GridEntity g)||!DischargeTargetResolver.exposed(g))continue;
   for(int i=0;i<g.gridKind().terminals;i++){
    if(touches(l,p,IElectric.getTerminalPos(l,q,i)))result.add(new Port(q.immutable(),i));
    if(result.size()>MAX_PORTS)return List.of();
   }
  }return new ArrayList<>(result);
 }
 void refresh(ServerLevel l,GridEntity owner){
  var pos=owner.getBlockPos();var wanted=new HashSet<Edge>();var visited=new HashSet<BlockPos>();int groups=0;
  if(DischargeTargetResolver.exposed(owner))for(int j=0;j<owner.gridKind().terminals;j++)for(Direction d:Direction.values()){
    var p=BlockPos.containing(IElectric.getTerminalPos(l,pos,j)).relative(d);if(!l.hasChunkAt(p)||visited.contains(p)||!ConductiveStructure.isMetal(l,p)||groups>=MAX_COMPONENTS)continue;
   boolean contact=false;for(int i=0;i<owner.gridKind().terminals;i++)if(touches(l,p,IElectric.getTerminalPos(l,pos,i))){contact=true;break;}
   if(!contact)continue;
   var c=ConductiveStructure.component(l,p);visited.addAll(c.cells());groups++;
   if(!c.complete())continue;
   var ports=ports(l,c.cells());if(ports.size()<2)continue;
   var first=ports.get(0);if(!first.pos().equals(pos))continue;
   for(int i=1;i<ports.size();i++)wanted.add(new Edge(first,ports.get(i)));
  }
  for(var it=links.entrySet().iterator();it.hasNext();){var e=it.next();if(!wanted.contains(e.getKey())||!e.getValue().valid(l)){e.getValue().close();it.remove();}}
  for(var e:wanted)if(!links.containsKey(e)){
   var link=NativeLink.create(l,e.root().endpoint(),e.end().endpoint(),.02f);
   if(link!=null)links.put(e,link);
  }
 }
 void close(){links.values().forEach(NativeLink::close);links.clear();}
}
