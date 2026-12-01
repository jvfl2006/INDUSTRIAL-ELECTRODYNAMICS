package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.IElectricEntity.CircuitBuilder;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;

/** Two public PG terminals and a passive resistance. Only touching matching axial ends autojoin. */
public final class TransformerConductorEntity extends ElectricBlockEntity {
 private Map<BlockPos,NativeLink> joints;
 private int age;
 public TransformerConductorEntity(BlockPos p,BlockState s){super(LabRegistry.TRANSFORMER_CONDUCTOR_ENTITY.get(),p,s);}
 private TransformerConductorBlock part(){return (TransformerConductorBlock)getBlockState().getBlock();}
 @Override public void buildCircuit(CircuitBuilder b){b.setTerminalCount(2);b.add(new ElectricWire(part().conductorResistance(),b.terminalNode(0),b.terminalNode(1)));}
 @Override public boolean isNoisy(){return false;}
 private void clearJoints(){if(joints!=null){joints.values().forEach(NativeLink::close);joints.clear();}}
 @Override public void paused(){clearJoints();}
 @Override public void remove(){clearJoints();super.remove();}
 @Override public void electricalTick(){
   if(level==null||level.isClientSide||getElectricBehaviour().isPaused()||++age%5!=1)return;
   if(joints==null)joints=new HashMap<>();
   var state=getBlockState();var own=part();var axis=state.getValue(TransformerConductorBlock.FACING);
   Set<BlockPos> wanted=new HashSet<>();
   for(Direction d:new Direction[]{axis,axis.getOpposite()}){
     BlockPos q=worldPosition.relative(d);
     if(worldPosition.asLong()>=q.asLong()||!level.hasChunkAt(q))continue;
     BlockState otherState=level.getBlockState(q);
     if(!(otherState.getBlock() instanceof TransformerConductorBlock other)||own.bushing&&other.bushing)continue;
     int i=own.terminalTowards(state,d),j=other.terminalTowards(otherState,d.getOpposite());
     if(i<0||j<0||!(level.getBlockEntity(q) instanceof TransformerConductorEntity))continue;
     wanted.add(q);
     var old=joints.get(q);
     if(old!=null&&old.valid(level)&&old.a.getTerminal()==i&&old.b.getTerminal()==j)continue;
     if(old!=null){old.close();joints.remove(q);}
     var link=NativeLink.create(level,new BlockWireEndpoint(worldPosition,i),new BlockWireEndpoint(q,j),.00005f);
     if(link!=null)joints.put(q,link);
   }
   var it=joints.entrySet().iterator();
   while(it.hasNext()){var e=it.next();if(!wanted.contains(e.getKey())||!e.getValue().valid(level)){e.getValue().close();it.remove();}}
 }
 String description(){return (part().bushing?"Feedthrough | inner / outer":"Single-pole busbar | A / B")+" | R = "+part().conductorResistance()+" ohm | wire either end";}
}
