package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
import java.util.*;
import io.github.jvfl2006.industrialelectrodynamics.base.IedBaseBlockEntity;
import io.github.jvfl2006.industrialelectrodynamics.mechanics.MechanicalEndpoint;
import io.github.jvfl2006.industrialelectrodynamics.mechanics.NativeMechanicalTransmission;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.capability.IFluidHandler;
/** Server-owned construction and operational routing. Never advances unloaded structures. */
public final class LeviathanPartEntity extends IedBaseBlockEntity implements MechanicalEndpoint {
 private UUID identity=UUID.randomUUID(),ownerIdentity;
 private BlockPos owner;
 private boolean formed,ready;
 private LeviathanWorldOperation operation;
 private double visualRpm,visualOpening,visualPhase;
 private LazyOptional<IFluidHandler> fluid=LazyOptional.of(()->new LeviathanGuardedPort(this::activeFluidPort,this::changedController));
 public LeviathanPartEntity(BlockEntityType<?> type,BlockPos pos,BlockState state){super(type,pos,state);}
 public LeviathanBlueprint.Part role(){return ((LeviathanPartBlock)getBlockState().getBlock()).role;}
 public boolean isSupervisor(){return role()==LeviathanBlueprint.Part.SUPERVISOR;}
 public boolean visualFormed(){return isSupervisor()?formed:owner!=null;}
 public double visualRpm(){return visualRpm;}
 public double visualOpening(){return visualOpening;}
 public double visualPhase(){return visualPhase;}
 public Direction facing(){return getBlockState().getValue(LeviathanPartBlock.FACING);}
 private int turns(){return switch(facing()){case EAST->0;case SOUTH->1;case WEST->2;default->3;};}
 private BlockPos position(LeviathanBlueprint.Cell cell){
  var origin=new LeviathanBlueprint.Cell(0,1,5).rotated(turns());
  return worldPosition.offset(cell.x()-origin.x(),cell.y()-origin.y(),cell.z()-origin.z());
 }
 private LeviathanPartEntity resident(BlockPos pos){
  if(level==null||!level.hasChunkAt(pos))return null;
  if(level instanceof net.minecraft.server.level.ServerLevel s){
   var chunk=s.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
   return chunk!=null&&chunk.getBlockEntity(pos) instanceof LeviathanPartEntity part?part:null;
  }
  return level.getBlockEntity(pos) instanceof LeviathanPartEntity part?part:null;
 }
 private LeviathanPartEntity controller(){
  if(isSupervisor())return this;
  if(owner==null)return null;
  var c=resident(owner);
  return c!=null&&c.isSupervisor()&&c.formed&&c.identity.equals(ownerIdentity)?c:null;
 }
 public boolean hasPanel(){return controller()!=null;}
 private LeviathanWorldOperation operation(){
  if(!isSupervisor())throw new IllegalStateException("not supervisor");
  if(operation==null)operation=new LeviathanWorldOperation();
  return operation;
 }
 private boolean owns(LeviathanPartEntity e){return worldPosition.equals(e.owner)&&identity.equals(e.ownerIdentity);}
 private boolean availableTo(LeviathanPartEntity c){
  if(owner==null)return true;
  if(c.owns(this))return true;
  if(!level.hasChunkAt(owner))return false;
  var existing=resident(owner);
  return existing==null||!existing.isSupervisor()||!existing.identity.equals(ownerIdentity)||!existing.formed;
 }
 private LeviathanBlueprint.Inspection inspect(){
  return LeviathanBlueprint.inspect(turns(),new LeviathanBlueprint.WorldView(){
   public boolean loaded(LeviathanBlueprint.Cell cell){return level.hasChunkAt(position(cell));}
   public LeviathanBlueprint.Part part(LeviathanBlueprint.Cell cell){
    var e=resident(position(cell));if(e==null)return null;
    if(e==LeviathanPartEntity.this)return e.role();
    if(e.isSupervisor()||e.turns()!=turns()||(formed?!owns(e):!e.availableTo(LeviathanPartEntity.this)))return LeviathanBlueprint.Part.SUPERVISOR;
    return e.role();
   }
  });
 }
 private boolean operational(){return formed&&ready&&operation().available();}
 private LeviathanFluidPort activeFluidPort(){
  if(level==null||level.isClientSide||isRemoved())return null;
  var c=controller();if(c==null||!c.operational())return null;
  return switch(role()){case INLET->c.operation().inlet();case EXHAUST->c.operation().exhaust();default->null;};
 }
 private void changedController(){var c=controller();if(c!=null)c.setChanged();}
 @Override public <T> LazyOptional<T> getCapability(Capability<T> cap,Direction side){
  if(cap==ForgeCapabilities.FLUID_HANDLER&&!isRemoved()&&(role()==LeviathanBlueprint.Part.INLET&&(side==null||side==Direction.UP)||role()==LeviathanBlueprint.Part.EXHAUST&&(side==null||side==Direction.DOWN)))return fluid.cast();
  return super.getCapability(cap,side);
 }
 @Override public void invalidateCaps(){super.invalidateCaps();fluid.invalidate();}
 @Override public void reviveCaps(){super.reviveCaps();fluid=LazyOptional.of(()->new LeviathanGuardedPort(this::activeFluidPort,this::changedController));}
 @Override public boolean accepts(Direction face){return role()==LeviathanBlueprint.Part.COUPLING&&face==facing();}
 @Override public Drive drive(){
  if(level==null||level.isClientSide||role()!=LeviathanBlueprint.Part.COUPLING)return Drive.OFF;
  var c=controller();return c!=null&&c.operational()?c.operation().offer(level.getGameTime()):Drive.OFF;
 }
 @Override public void draw(double torqueNm,double rpm){
  if(level==null||level.isClientSide||role()!=LeviathanBlueprint.Part.COUPLING)return;
  var c=controller();if(c!=null&&c.operational())try{c.operation().draw(level.getGameTime(),torqueNm,rpm);c.setChanged();}catch(RuntimeException ex){c.operation().fail(ex);c.setChanged();}
 }
 private NativeMechanicalTransmission.Link outputLink(){
  var port=position(new LeviathanBlueprint.Cell(42,5,5).rotated(turns()));
  return NativeMechanicalTransmission.resolve(level,port,facing());
 }
 private void release(){
  if(formed){
   var link=outputLink();if(link!=null)try{link.load(0,0);}catch(RuntimeException ignored){}
   operation().structureLost();
  }
  formed=false;ready=false;
  for(var r:LeviathanBlueprint.required(turns())){
   var e=resident(position(r.cell()));
   if(e!=null&&owns(e)){e.owner=null;e.ownerIdentity=null;e.visualRpm=0;e.visualOpening=0;e.notifyUpdate();}
  }
  notifyUpdate();
 }
 public CompoundTag panel(){
  var c=controller();if(c==null||level==null||level.isClientSide)throw new IllegalStateException("Leviathan controller unavailable");
  var s=c.inspect();var tag=new CompoundTag();tag.putString("kind","leviathan_structure");tag.putUUID("token",c.identity);
  tag.putBoolean("formed",c.formed);tag.putBoolean("complete",s.formed());tag.putBoolean("ready",c.ready);
  tag.putInt("present",s.present());tag.putInt("missing",s.missing());tag.putInt("wrong",s.wrong());tag.putInt("unloaded",s.unloaded());
  c.operation().panel(tag);return tag;
 }
 public void configurePanel(Player player,CompoundTag tag){
  var c=controller();
  if(c==null||level==null||level.isClientSide||player.isSpectator()||!player.mayBuild()||!level.mayInteract(player,worldPosition)||!level.mayInteract(player,c.worldPosition)||!tag.hasUUID("token")||!c.identity.equals(tag.getUUID("token")))throw new IllegalArgumentException("invalid Leviathan command");
  switch(tag.getString("action")){
   case "form"->{if(!c.formed)c.form(player);}
   case "release"->{if(c.formed)c.release();}
   case "apply"->{if(!c.operational())throw new IllegalArgumentException("Leviathan not ready");c.operation().configure(tag);}
   case "trip"->c.operation().emergencyStop();
   case "resetFault"->c.operation().resetLocalFault();
   default->throw new IllegalArgumentException("unknown Leviathan command");
  }
  c.notifyUpdate();
 }
 private void form(Player player){
  var report=inspect();
  if(!report.formed()){
   player.displayClientMessage(Component.translatable("ied.leviathan.structure",report.present(),report.missing(),report.wrong(),report.unloaded()),false);return;
  }
  for(var r:LeviathanBlueprint.required(turns())){
   var e=resident(position(r.cell()));
   if(e!=this){e.owner=worldPosition;e.ownerIdentity=identity;e.notifyUpdate();}
  }
  formed=true;ready=false;notifyUpdate();
  player.displayClientMessage(Component.translatable("ied.leviathan.formed_preview"),false);
 }
 public void interact(Player player){
  if(level==null||level.isClientSide)return;
  var c=controller();
  if(c==null){player.displayClientMessage(Component.translatable("ied.leviathan.unclaimed"),false);return;}
  if(isSupervisor()&&player.mayBuild()&&player.isShiftKeyDown()&&level.mayInteract(player,worldPosition)){if(formed)release();else form(player);return;}
  if(player instanceof net.minecraft.server.level.ServerPlayer sp)io.github.jvfl2006.industrialelectrodynamics.LabNetwork.open(sp,worldPosition);
 }
 public void onBroken(){
  if(isSupervisor())release();
  else {var c=controller();if(c!=null)c.release();}
 }
 @Override public void tick(){
  super.tick();
  if(level==null||level.isClientSide||!isSupervisor())return;
  if(!formed){ready=false;return;}
  var report=inspect();
  if(report.unloaded()>0){
   if(ready){var link=outputLink();if(link!=null)try{link.load(0,0);}catch(RuntimeException ignored){}}
   ready=false;return;
  }
  if(!report.formed()){release();return;}
  ready=true;var op=operation();
  try{
   if(op.available()){
    op.tick(level.getGameTime());var link=outputLink();if(link!=null)op.push(level.getGameTime(),link);
   }else{var link=outputLink();if(link!=null)link.load(0,0);}
  }catch(RuntimeException ex){op.fail(ex);var link=outputLink();if(link!=null)try{link.load(0,0);}catch(RuntimeException ignored){}}
  setChanged();
  if(level.getGameTime()%5==0){
   visualRpm=op.rpm();visualOpening=op.opening();visualPhase=op.phase();sendData();
   for(var r:LeviathanBlueprint.required(turns())){
    if(r.part()!=LeviathanBlueprint.Part.HP_ROTOR&&r.part()!=LeviathanBlueprint.Part.LP_ROTOR&&r.part()!=LeviathanBlueprint.Part.COUPLING&&r.part()!=LeviathanBlueprint.Part.INLET)continue;
    var e=resident(position(r.cell()));if(e!=null&&owns(e)){e.visualRpm=visualRpm;e.visualOpening=visualOpening;e.visualPhase=visualPhase;e.sendData();}
   }
  }
 }
 @Override protected void write(CompoundTag tag,boolean client){
  super.write(tag,client);tag.putUUID("Identity",identity);tag.putBoolean("Formed",formed);
  if(owner!=null&&ownerIdentity!=null){tag.putLong("Owner",owner.asLong());tag.putUUID("OwnerIdentity",ownerIdentity);}
  if(client){tag.putDouble("VisualRpm",visualRpm);tag.putDouble("VisualOpening",visualOpening);tag.putDouble("VisualPhase",visualPhase);}
  else if(isSupervisor()&&operation!=null)tag.put("LeviathanOperation",operation.save());
 }
 @Override protected void read(CompoundTag tag,boolean client){
  super.read(tag,client);
  if(tag.hasUUID("Identity"))identity=tag.getUUID("Identity");
  formed=isSupervisor()&&tag.getBoolean("Formed");ready=false;
  owner=tag.contains("Owner",4)&&tag.hasUUID("OwnerIdentity")?BlockPos.of(tag.getLong("Owner")):null;
  ownerIdentity=owner==null?null:tag.getUUID("OwnerIdentity");
  if(client){visualRpm=tag.getDouble("VisualRpm");visualOpening=tag.getDouble("VisualOpening");visualPhase=tag.getDouble("VisualPhase");}
  else if(isSupervisor()&&tag.contains("LeviathanOperation",10)){operation().load(tag.getCompound("LeviathanOperation"));if(!formed)operation().structureLost();}
 }
}
