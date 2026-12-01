package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.ArcPhysics;
import net.minecraft.world.level.Level;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
/** Ephemeral dynamic branch, with the same topology lifecycle as NativeLink.
 * Only already-connected candidates are considered by the owner. */
final class NativeArcLink implements AutoCloseable {
 final BlockWireEndpoint a,b;final IElectricNode na,nb;final ArcChannelWire wire;private final Level level;private boolean closed;
 private NativeArcLink(Level l,BlockWireEndpoint a,BlockWireEndpoint b,IElectricNode na,IElectricNode nb,ArcChannelWire w){level=l;this.a=a;this.b=b;this.na=na;this.nb=nb;wire=w;}
 static NativeArcLink create(Level l,BlockWireEndpoint a,BlockWireEndpoint b,ArcPhysics.Gap gap){
  if(l==null||l.isClientSide||!l.hasChunkAt(a.getPos())||!l.hasChunkAt(b.getPos()))return null;
  var ba=a.getElectricBehaviour(l);var bb=b.getElectricBehaviour(l);if(ba==null||bb==null||ba.isPaused()||bb.isPaused())return null;
  var x=a.getNode(l);var y=b.getNode(l);if(x==null||y==null||x==y||x.getNetwork()==null||x.getNetwork()!=y.getNetwork())return null;
  var world=GlobalElectricNetworks.getWorldNetworks(l);var network=world.prepareForConnection(a,b);
  if(network==null)return null;
  var w=new ArcChannelWire(x,y,gap);network.addWire(w);return new NativeArcLink(l,a,b,x,y,w);
 }
 boolean valid(Level l){
  if(closed||l!=level||!l.hasChunkAt(a.getPos())||!l.hasChunkAt(b.getPos())||wire.getNetwork()==null||a.getNode(l)!=na||b.getNode(l)!=nb||na.getNetwork()!=wire.getNetwork()||nb.getNetwork()!=wire.getNetwork())return false;
  var ba=a.getElectricBehaviour(l);var bb=b.getElectricBehaviour(l);return ba!=null&&bb!=null&&!ba.isPaused()&&!bb.isPaused();
 }
 @Override public void close(){if(closed)return;closed=true;var network=wire.getNetwork();if(network!=null){wire.remove();GlobalElectricNetworks.getWorldNetworks(level).scheduleIslandDiscovery(network);}}
}
