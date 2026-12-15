package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
/** Non-ticking collision cell; no item and no resource duplication. */
public final class LeviathanProxyEntity extends BlockEntity {
 private BlockPos controller;private UUID identity;
 public LeviathanProxyEntity(BlockEntityType<?> t,BlockPos pos,BlockState state){super(t,pos,state);}
 public void claim(BlockPos pos,UUID id){controller=pos.immutable();identity=id;setChanged();}
 public boolean ownedBy(BlockPos pos,UUID id){return pos.equals(controller)&&id.equals(identity);}
 public LeviathanPartEntity assemblyController(){
  if(level==null||controller==null||identity==null||!level.hasChunkAt(controller))return null;
  return level.getBlockEntity(controller) instanceof LeviathanPartEntity e&&e.validProxyOwner(identity)?e:null;
 }
 public void broken(){
  if(level==null||level.isClientSide||controller==null||!level.hasChunkAt(controller))return;
  if(level.getBlockEntity(controller) instanceof LeviathanPartEntity e)e.proxyBroken(identity,worldPosition);
 }
 public boolean checkOwner(){
  if(level==null||level.isClientSide||controller==null||identity==null||!level.hasChunkAt(controller))return false;
  // A loaded chunk can still be waiting for its controller BlockEntity/NBT.
  // Return false to schedule another check, but NEVER delete this proxy here:
  // onRemove() would notify the supervisor and dismantle the entire turbine.
  var be=level.getBlockEntity(controller);
  return be instanceof LeviathanPartEntity e&&e.validProxyOwner(identity);
 }
 @Override public void onLoad(){
  super.onLoad();if(level!=null&&!level.isClientSide)level.scheduleTick(worldPosition,getBlockState().getBlock(),20+(int)Math.floorMod(worldPosition.asLong(),80));
 }
 @Override protected void saveAdditional(CompoundTag tag){
  super.saveAdditional(tag);if(controller!=null&&identity!=null){tag.putLong("Controller",controller.asLong());tag.putUUID("Identity",identity);}
 }
 @Override public void load(CompoundTag tag){
  super.load(tag);controller=tag.contains("Controller",4)&&tag.hasUUID("Identity")?BlockPos.of(tag.getLong("Controller")):null;identity=controller==null?null:tag.getUUID("Identity");
 }
 @Override public net.minecraftforge.client.model.data.ModelData getModelData(){return io.github.jvfl2006.industrialelectrodynamics.LeviathanTerrainData.get(this);}
}
