package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
import java.util.*;
import io.github.jvfl2006.industrialelectrodynamics.base.IedBaseBlockEntity;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
/** Resident-only construction authority. A formed frame is not yet an operational turbine. */
public final class LeviathanPartEntity extends IedBaseBlockEntity {
 private UUID identity=UUID.randomUUID(),ownerIdentity;
 private BlockPos owner;
 private boolean formed;
 public LeviathanPartEntity(BlockEntityType<?> type,BlockPos pos,BlockState state){super(type,pos,state);}
 private LeviathanBlueprint.Part role(){return ((LeviathanPartBlock)getBlockState().getBlock()).role;}
 private boolean supervisor(){return role()==LeviathanBlueprint.Part.SUPERVISOR;}
 private int turns(){return switch(getBlockState().getValue(LeviathanPartBlock.FACING)){case EAST->0;case SOUTH->1;case WEST->2;default->3;};}
 private BlockPos position(LeviathanBlueprint.Cell cell){
  var origin=new LeviathanBlueprint.Cell(0,1,5).rotated(turns());
  return worldPosition.offset(cell.x()-origin.x(),cell.y()-origin.y(),cell.z()-origin.z());
 }
 private LeviathanPartEntity resident(BlockPos pos){
  return level!=null&&level.hasChunkAt(pos)&&level.getBlockEntity(pos) instanceof LeviathanPartEntity part?part:null;
 }
 private boolean availableTo(LeviathanPartEntity controller){
  if(owner==null)return true;
  if(owner.equals(controller.worldPosition)&&controller.identity.equals(ownerIdentity))return true;
  if(!level.hasChunkAt(owner))return false;
  var existing=resident(owner);
  return existing==null||!existing.supervisor()||!existing.identity.equals(ownerIdentity)||!existing.formed;
 }
 private LeviathanBlueprint.Inspection inspect(){
  return LeviathanBlueprint.inspect(turns(),new LeviathanBlueprint.WorldView(){
   public boolean loaded(LeviathanBlueprint.Cell cell){return level.hasChunkAt(position(cell));}
   public LeviathanBlueprint.Part part(LeviathanBlueprint.Cell cell){
    var e=resident(position(cell));if(e==null)return null;
    if(e==LeviathanPartEntity.this)return e.role();
    if(e.supervisor()||e.turns()!=turns()||!e.availableTo(LeviathanPartEntity.this))return LeviathanBlueprint.Part.SUPERVISOR;
    return e.role();
   }
  });
 }
 private void release(){
  formed=false;
  for(var r:LeviathanBlueprint.required(turns())){
   var e=resident(position(r.cell()));
   if(e!=null&&worldPosition.equals(e.owner)&&identity.equals(e.ownerIdentity)){
    e.owner=null;e.ownerIdentity=null;e.notifyUpdate();
   }
  }
  notifyUpdate();
 }
 public boolean isSupervisor(){return supervisor();}
 public CompoundTag panel(){
  if(!supervisor()||level==null||level.isClientSide)throw new IllegalStateException("not a supervisor");
  var s=inspect();var tag=new CompoundTag();tag.putString("kind","leviathan_structure");tag.putUUID("token",identity);
  tag.putBoolean("formed",formed);tag.putBoolean("complete",s.formed());tag.putInt("present",s.present());tag.putInt("missing",s.missing());
  tag.putInt("wrong",s.wrong());tag.putInt("unloaded",s.unloaded());return tag;
 }
 public void configurePanel(Player player,CompoundTag tag){
  if(!supervisor()||level==null||level.isClientSide||player.isSpectator()||!player.mayBuild()||!level.mayInteract(player,worldPosition)||!tag.hasUUID("token")||!identity.equals(tag.getUUID("token")))throw new IllegalArgumentException("invalid Leviathan structure command");
  switch(tag.getString("action")){case "form"->{if(!formed)form(player);}case "release"->{if(formed)release();}default->throw new IllegalArgumentException("unknown Leviathan command");}
 }
 private void form(Player player){
  var report=inspect();
  if(!report.formed()){
   if(formed&&report.unloaded()==0)release();
   player.displayClientMessage(Component.translatable("ied.leviathan.structure",report.present(),report.missing(),report.wrong(),report.unloaded()),false);return;
  }
  for(var r:LeviathanBlueprint.required(turns())){
   var e=resident(position(r.cell()));
   if(e!=this){e.owner=worldPosition;e.ownerIdentity=identity;e.notifyUpdate();}
  }
  formed=true;notifyUpdate();
  player.displayClientMessage(Component.translatable("ied.leviathan.formed_preview"),false);
 }
 public void interact(Player player){
  if(level==null||level.isClientSide)return;
  if(supervisor()){
   if(player.mayBuild()&&player.isShiftKeyDown()){if(formed)release();else form(player);return;}
   if(player instanceof net.minecraft.server.level.ServerPlayer sp){io.github.jvfl2006.industrialelectrodynamics.LabNetwork.open(sp,worldPosition);return;}
   var s=inspect();player.displayClientMessage(Component.translatable("ied.leviathan.structure",s.present(),s.missing(),s.wrong(),s.unloaded()),false);
   if(formed)player.displayClientMessage(Component.translatable("ied.leviathan.formed_preview"),false);
  }else{
   var controller=owner==null?null:resident(owner);
   if(controller!=null&&controller.supervisor()&&controller.identity.equals(ownerIdentity))controller.interact(player);
   else player.displayClientMessage(Component.translatable("ied.leviathan.unclaimed"),false);
  }
 }
 public void onBroken(){
  if(supervisor())release();
  else if(owner!=null){var controller=resident(owner);if(controller!=null&&controller.supervisor()&&controller.identity.equals(ownerIdentity))controller.release();}
 }
 @Override public void tick(){
  super.tick();
  if(level!=null&&!level.isClientSide&&supervisor()&&formed&&level.getGameTime()%20==0){
   var r=inspect();if(r.unloaded()==0&&!r.formed())release();
  }
 }
 @Override protected void write(CompoundTag tag,boolean client){
  super.write(tag,client);tag.putUUID("Identity",identity);tag.putBoolean("Formed",formed);
  if(owner!=null&&ownerIdentity!=null){tag.putLong("Owner",owner.asLong());tag.putUUID("OwnerIdentity",ownerIdentity);}
 }
 @Override protected void read(CompoundTag tag,boolean client){
  super.read(tag,client);
  if(tag.hasUUID("Identity"))identity=tag.getUUID("Identity");
  formed=supervisor()&&tag.getBoolean("Formed");
  owner=tag.contains("Owner",4)&&tag.hasUUID("OwnerIdentity")?BlockPos.of(tag.getLong("Owner")):null;
  ownerIdentity=owner==null?null:tag.getUUID("OwnerIdentity");
 }
}
