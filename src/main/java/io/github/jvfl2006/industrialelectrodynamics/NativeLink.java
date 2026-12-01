package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.world.level.Level;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;

/** An ephemeral finite-resistance connection using PG's graph/merge mechanism.
 * Never serialised: the owner reconstructs it from loaded physical topology.
 * The owner must close it before rebuilding, removal or chunk pause.
 */
final class NativeLink implements AutoCloseable {
 final BlockWireEndpoint a,b; final IElectricNode na,nb; final ElectricWire wire; private final Level level; private boolean closed;
 private NativeLink(Level level,BlockWireEndpoint a,BlockWireEndpoint b,IElectricNode na,IElectricNode nb,ElectricWire w){this.level=level;this.a=a;this.b=b;this.na=na;this.nb=nb;wire=w;}
 static NativeLink create(Level level,BlockWireEndpoint a,BlockWireEndpoint b,float r){
   if(level==null||level.isClientSide||!level.hasChunkAt(a.getPos())||!level.hasChunkAt(b.getPos()))return null;
   var ba=a.getElectricBehaviour(level);var bb=b.getElectricBehaviour(level);
   if(ba==null||bb==null||ba.isPaused()||bb.isPaused())return null;
   var x=a.getNode(level);var y=b.getNode(level);
   if(x==null||y==null||x==y)return null;
   var w=GlobalElectricNetworks.makeSimpleConnection(level,a,b,r);
   return w==null?null:new NativeLink(level,a,b,x,y,w);
 }
 boolean valid(Level level){
   return !closed&&level!=null&&level.hasChunkAt(a.getPos())&&level.hasChunkAt(b.getPos())&&wire.getNetwork()!=null
     &&a.getNode(level)==na&&b.getNode(level)==nb&&na.getNetwork()==wire.getNetwork()&&nb.getNetwork()==wire.getNetwork()
     &&a.getElectricBehaviour(level)!=null&&b.getElectricBehaviour(level)!=null
     &&!a.getElectricBehaviour(level).isPaused()&&!b.getElectricBehaviour(level).isPaused();
 }
 double joules(double seconds){if(wire.getNetwork()==null||!wire.isConverged())return 0;double p=wire.power();return Double.isFinite(p)?Math.max(0,p*seconds):0;}
 @Override public void close(){if(closed)return;closed=true;var network=wire.getNetwork();if(network!=null){wire.remove();GlobalElectricNetworks.getWorldNetworks(level).scheduleIslandDiscovery(network);}}
}
