package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.base.IElectricEntity.CircuitBuilder;

/** All magnetically coupled branches live at the supervisor; an unassembled coil has no hidden supply. */
public final class LinkedCoilEntity extends ElectricBlockEntity{
 private BlockPos owner;
 private int slot;
 private int visualTurns=100;
 public LinkedCoilEntity(BlockPos p,BlockState s){super(LabRegistry.COIL_ENTITY.get(),p,s);}
 @Override public void buildCircuit(CircuitBuilder b){b.setTerminalCount(2);}
 @Override public boolean isNoisy(){return false;}
 boolean claim(BlockPos p,int index){if(owner!=null&&!owner.equals(p))return false;owner=p.immutable();slot=index;return true;}
 void release(BlockPos p){if(p.equals(owner)){owner=null;setVisualTurns(100);}}
 int visualTurns(){return visualTurns;}
 BlockPos owner(){return owner;}
 void setVisualTurns(int n){if(visualTurns!=n){visualTurns=n;setChanged();notifyUpdate();}}
 @Override protected void read(CompoundTag t,boolean client){super.read(t,client);if(t.contains("IEDVisualTurns"))visualTurns=Math.max(0,Math.min(400,t.getInt("IEDVisualTurns")));}
 @Override protected void write(CompoundTag t,boolean client){super.write(t,client);t.putInt("IEDVisualTurns",visualTurns);}
 String description(){return owner==null?"Unassembled winding section":"Winding #"+(slot+1)+" | supervisor "+owner.toShortString()+" | "+visualTurns+" turns in this section";}
 private void invalidateOwner(){
   if(owner!=null&&level!=null&&!level.isClientSide&&level.hasChunkAt(owner)&&level.getBlockEntity(owner) instanceof SupervisorEntity s)s.invalidateTopology();
   owner=null;
 }
 @Override public void paused(){invalidateOwner();}
 @Override public void remove(){invalidateOwner();super.remove();}
}
