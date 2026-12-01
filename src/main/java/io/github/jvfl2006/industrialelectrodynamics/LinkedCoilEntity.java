package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.IElectricEntity.CircuitBuilder;

/** All magnetically coupled branches live at the supervisor; an unassembled coil has no hidden supply. */
public final class LinkedCoilEntity extends ElectricBlockEntity{
 private BlockPos owner;
 private int slot;
 public LinkedCoilEntity(BlockPos p,BlockState s){super(LabRegistry.COIL_ENTITY.get(),p,s);}
 @Override public void buildCircuit(CircuitBuilder b){b.setTerminalCount(2);}
 @Override public boolean isNoisy(){return false;}
 boolean claim(BlockPos p,int index){if(owner!=null&&!owner.equals(p))return false;owner=p.immutable();slot=index;return true;}
 void release(BlockPos p){if(p.equals(owner))owner=null;}
 String description(){return owner==null?"Unassembled winding | two isolated terminals":"Winding #"+(slot+1)+" | supervisor "+owner.toShortString()+" | dot terminal 1";}
 private void invalidateOwner(){
   if(owner!=null&&level!=null&&!level.isClientSide&&level.hasChunkAt(owner)&&level.getBlockEntity(owner) instanceof SupervisorEntity s)s.invalidateTopology();
   owner=null;
 }
 @Override public void paused(){invalidateOwner();}
 @Override public void remove(){invalidateOwner();super.remove();}
}
