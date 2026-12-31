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
 private boolean formed,ready,groundLayout,generatedPart;
 private java.util.List<BlockPos> chunkSamples;private int sampleTurns=-1;
 private LeviathanWorldOperation operation;
 private double visualRpm,visualOpening,visualPhase,visualFlow,visualLoad,visualVent,visualInletVent;
 private boolean visualMaintenance,visualTripped;
 private long lastVisualSync=Long.MIN_VALUE;
 private LazyOptional<IFluidHandler> fluid=LazyOptional.of(()->new LeviathanGuardedPort(this::activeFluidPort,this::changedController,this::steamRecordingActive,this::recordSteamPort,this::exhaustAvailable,this::exhaustDrained));
 public LeviathanPartEntity(BlockEntityType<?> type,BlockPos pos,BlockState state){super(type,pos,state);}
 public LeviathanBlueprint.Part role(){return ((LeviathanPartBlock)getBlockState().getBlock()).role;}
 public boolean isSupervisor(){return role()==LeviathanBlueprint.Part.SUPERVISOR;}
 public boolean visualFormed(){return (isSupervisor()?formed:owner!=null)&&getBlockState().getValue(LeviathanPartBlock.FORMED);}
 public UUID visualOwner(){return isSupervisor()?identity:ownerIdentity;}
 public int visualAnchorX(){return owner==null?0:(worldPosition.getX()-owner.getX())*facing().getStepX()+(worldPosition.getZ()-owner.getZ())*facing().getStepZ();}
 @Override public net.minecraft.world.phys.AABB getRenderBoundingBox(){return new net.minecraft.world.phys.AABB(worldPosition).inflate(7);}
 public boolean visualTripped(){return visualTripped;}
 public boolean visualMaintenance(){return visualMaintenance;}
 public double visualRpm(){return visualRpm;}
 public double visualOpening(){return visualOpening;}
 public double visualPhase(){return visualPhase;}
 public double visualFlow(){return visualFlow;}
 public double visualLoad(){return visualLoad;}
 /** Authoritative sampled lift of the exhaust relief valve (0=closed,1=open). */
 public double visualVentOpening(){return visualVent;}
 public double visualInletVentOpening(){return visualInletVent;}
 public Direction facing(){return getBlockState().getValue(LeviathanPartBlock.FACING);}
 private int turns(){return switch(facing()){case EAST->0;case SOUTH->1;case WEST->2;default->3;};}
 void enableGroundLayout(){if(!isSupervisor()||formed)throw new IllegalStateException("cannot change formed layout");groundLayout=true;chunkSamples=null;setChanged();}
 private BlockPos position(LeviathanBlueprint.Cell cell){
  var origin=LeviathanBlueprint.origin(turns(),groundLayout);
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
 LeviathanWorldOperation operation(){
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
  return LeviathanBlueprint.inspect(turns(),groundLayout,new LeviathanBlueprint.WorldView(){
   public boolean loaded(LeviathanBlueprint.Cell cell){return level.hasChunkAt(position(cell));}
   public LeviathanBlueprint.Part part(LeviathanBlueprint.Cell cell){
    var e=resident(position(cell));if(e==null)return null;
    if(e==LeviathanPartEntity.this)return e.role();
    if(e.isSupervisor()||e.turns()!=turns()||(formed?!owns(e):!e.availableTo(LeviathanPartEntity.this)))return LeviathanBlueprint.Part.SUPERVISOR;
    return e.role();
   }
  });
 }
 private boolean operational(){return formed&&ready&&footprintLoaded()&&operation().available()&&!operation().maintenance();}
 private boolean footprintLoaded(){
  if(chunkSamples==null||sampleTurns!=turns()){
   var samples=new java.util.LinkedHashMap<Long,BlockPos>();
   for(var cell:LeviathanBlueprint.proxies(turns(),groundLayout)){var p=position(cell);samples.putIfAbsent(net.minecraft.world.level.ChunkPos.asLong(p.getX()>>4,p.getZ()>>4),p);}
   for(var r:LeviathanBlueprint.required(turns(),groundLayout)){var p=position(r.cell());samples.putIfAbsent(net.minecraft.world.level.ChunkPos.asLong(p.getX()>>4,p.getZ()>>4),p);}
   chunkSamples=List.copyOf(samples.values());sampleTurns=turns();
  }
  for(var p:chunkSamples)if(!level.hasChunkAt(p))return false;return true;
 }
 private int proxyProblems(boolean requireOwned){
  int bad=0;
  for(var cell:LeviathanBlueprint.proxies(turns(),groundLayout)){
   var p=position(cell);
   if(!level.hasChunkAt(p)){bad++;continue;}
   if(level.getBlockEntity(p) instanceof LeviathanProxyEntity proxy&&proxy.ownedBy(worldPosition,identity))continue;
   if(requireOwned||!level.getBlockState(p).isAir())bad++;
  }
  return bad;
 }
 private void markFormed(boolean value){
  var state=getBlockState();
  if(state.getValue(LeviathanPartBlock.FORMED)!=value)level.setBlock(worldPosition,state.setValue(LeviathanPartBlock.FORMED,value),2);
 }
 public boolean validProxyOwner(UUID id){return isSupervisor()&&formed&&identity.equals(id);}
 public void proxyBroken(UUID id,BlockPos broken){if(validProxyOwner(id))release(broken);}
 public boolean singleAssembly(){return groundLayout;}
 public LeviathanPartEntity assemblyController(){return controller();}
 public boolean pickUp(Player player){
  if(!isSupervisor()||!groundLayout||!formed||level==null||level.isClientSide||!player.mayBuild()||player.isSpectator())return false;
  if(!footprintLoaded()){message(player,"ied.leviathan.deploy_unloaded");return false;}
  for(var r:LeviathanBlueprint.required(turns(),groundLayout))if(!level.mayInteract(player,position(r.cell()))){message(player,"ied.leviathan.deploy_obstructed");return false;}
  for(var cell:LeviathanBlueprint.proxies(turns(),groundLayout))if(!level.mayInteract(player,position(cell))){message(player,"ied.leviathan.deploy_obstructed");return false;}
  // Discharge the rotor to the loss ledger before producing the one portable item.
  release();return level.destroyBlock(worldPosition,!player.getAbilities().instabuild,player);
 }

 private LeviathanFluidPort activeFluidPort(){
  if(level==null||level.isClientSide||isRemoved())return null;
  var c=controller();if(c==null||!c.operational())return null;
  return switch(role()){case INLET->c.operation().inlet();case EXHAUST->c.operation().exhaust();default->null;};
 }
 /** Structural x-coordinates of the three LP outlet housings: 17, 27, 37. */
 private int exhaustOutletIndex(){
  return switch(visualAnchorX()){case 17->0;case 27->1;case 37->2;default->-1;};
 }
 /** Find active output connections without scanning unloaded chunks. */
 private int connectedExhaustMask(){
  var c=controller();if(c==null||!c.isSupervisor()||c.level==null)return 0;
  int mask=0;
  for(int i=0;i<3;i++){
   BlockPos below=c.position(new LeviathanBlueprint.Cell(17+i*10,1,5).rotated(c.turns())).below();
   if(c.level.hasChunkAt(below)&&c.level.getBlockEntity(below)!=null)mask|=1<<i;
  }
  return mask;
 }
 private int exhaustAvailable(){
  if(role()!=LeviathanBlueprint.Part.EXHAUST)return Integer.MAX_VALUE;
  if(level==null||level.isClientSide)return 0;
  var c=controller();int index=exhaustOutletIndex();
  if(c==null||!c.operational()||index<0)return 0;
  return c.operation().exhaustAvailable(level.getGameTime(),index,connectedExhaustMask());
 }
 private void exhaustDrained(int mb){
  if(mb<=0||role()!=LeviathanBlueprint.Part.EXHAUST)return;
  var c=controller();int index=exhaustOutletIndex();
  if(c!=null&&index>=0&&level!=null&&!level.isClientSide)
   c.operation().exhaustDrained(level.getGameTime(),index,mb);
 }
 private void changedController(){var c=controller();if(c!=null)c.setChanged();}
 private boolean steamRecordingActive(){
  return io.github.jvfl2006.industrialelectrodynamics.ElectricalDiagnosticObserver.active(
   level,io.github.jvfl2006.industrialelectrodynamics.ElectricalDiagnosticObserver.Scope.STEAM);
 }
 private void recordSteamPort(String sample){
  io.github.jvfl2006.industrialelectrodynamics.ElectricalDiagnosticObserver.fluid(
    level,worldPosition,"port="+role()+" "+sample);
 }

 @Override public <T> LazyOptional<T> getCapability(Capability<T> cap,Direction side){
  if(cap==ForgeCapabilities.FLUID_HANDLER&&!isRemoved()&&(role()==LeviathanBlueprint.Part.INLET&&(side==null||side==Direction.UP)||role()==LeviathanBlueprint.Part.EXHAUST&&(side==null||side==Direction.DOWN)))return fluid.cast();
  return super.getCapability(cap,side);
 }
 @Override public void invalidateCaps(){super.invalidateCaps();fluid.invalidate();}
 @Override public void reviveCaps(){super.reviveCaps();fluid=LazyOptional.of(()->new LeviathanGuardedPort(this::activeFluidPort,this::changedController,this::steamRecordingActive,this::recordSteamPort,this::exhaustAvailable,this::exhaustDrained));}
 @Override public boolean accepts(Direction face){return role()==LeviathanBlueprint.Part.COUPLING&&face==facing();}
 @Override public Drive drive(){
  if(level==null||level.isClientSide||role()!=LeviathanBlueprint.Part.COUPLING)return Drive.OFF;
  var c=controller();return c!=null&&c.operational()?c.operation().offer(level.getGameTime()):Drive.OFF;
 }
 @Override public double coupledInertia(){
  if(level==null||level.isClientSide||role()!=LeviathanBlueprint.Part.COUPLING)return 0;
  var c=controller();return c!=null&&c.operational()?c.operation().shaftInertia(level.getGameTime()):0;
 }
 @Override public double coupledRpm(){
  if(level==null||role()!=LeviathanBlueprint.Part.COUPLING)return 0;
  var c=controller();return c!=null&&c.operational()?c.operation().coupledRpm():0;
 }
 @Override public void coupledTorque(double generatorTorqueNm,double sourceRpm,double dt){
  if(level==null||level.isClientSide||role()!=LeviathanBlueprint.Part.COUPLING)return;
  var c=controller();if(c!=null&&c.operational())try{
   c.operation().couple(level.getGameTime(),generatorTorqueNm,sourceRpm,dt);
   c.setChanged();
  }catch(RuntimeException ex){c.operation().fail(ex);c.setChanged();}
 }
 @Override public void draw(double torqueNm,double rpm){
  if(level==null||level.isClientSide||role()!=LeviathanBlueprint.Part.COUPLING)return;
  var c=controller();if(c!=null&&c.operational())try{c.operation().draw(level.getGameTime(),torqueNm,rpm);c.setChanged();}catch(RuntimeException ex){c.operation().fail(ex);c.setChanged();}
 }
 private NativeMechanicalTransmission.Link outputLink(){
  var port=position(new LeviathanBlueprint.Cell(42,5,5).rotated(turns()));
  return NativeMechanicalTransmission.resolve(level,port,facing());
 }
 void release(){release(null);}
 private void release(BlockPos skip){
  boolean removeMarkers=formed&&groundLayout;
  if(formed){
   var link=outputLink();if(link!=null)try{link.load(0,0);}catch(RuntimeException ignored){}
   operation().structureLost();
  }
  formed=false;ready=false;
  for(var cell:LeviathanBlueprint.proxies(turns(),groundLayout)){
   var p=position(cell);if(p.equals(skip)||!level.hasChunkAt(p))continue;
   if(level.getBlockEntity(p) instanceof LeviathanProxyEntity proxy&&proxy.ownedBy(worldPosition,identity))level.removeBlock(p,false);
  }
  if(!worldPosition.equals(skip))markFormed(false);
  for(var r:LeviathanBlueprint.required(turns(),groundLayout)){
   var e=resident(position(r.cell()));
   if(e!=null&&owns(e)&&!e.worldPosition.equals(skip)){e.owner=null;e.ownerIdentity=null;e.visualRpm=0;e.visualOpening=0;if(removeMarkers){level.removeBlock(e.worldPosition,false);}else{e.generatedPart=false;e.markFormed(false);e.notifyUpdate();}}
  }
  notifyUpdate();
 }
 /** Live radio reading: avoids building a GUI, inspecting the whole footprint,
  * or sampling history on every HBM Radio Torch Reader poll. */
 public CompoundTag rorTelemetry(){
  var result=new CompoundTag();
  if(level==null||level.isClientSide||isRemoved())return result;
  var c=controller();
  if(c==null||!c.formed||!c.ready)return result;
  var op=c.operation();
  var fluid=op.inlet().diagnosticSnapshot();
  result.putDouble("rpm",op.rpm());
  result.putDouble("target_rpm",op.targetRpm());
  result.putDouble("opening",op.opening()*100.0);
  result.putDouble("power_w",op.deliveredPowerW());
  result.putDouble("shaft_load",op.visualLoad()*100.0);
  result.putDouble("steam_flow",op.visualFlow()*100.0);
  result.putDouble("inlet_mb",fluid.inletMb());
  result.putDouble("exhaust_mb",fluid.exhaustMb());
  result.putDouble("inlet_capacity_mb",LeviathanWorldOperation.INLET_CAPACITY);
  result.putDouble("exhaust_capacity_mb",LeviathanWorldOperation.EXHAUST_CAPACITY);
  result.putDouble("tripped",op.tripped()?1:0);
  result.putDouble("maintenance",op.maintenance()?1:0);
  result.putDouble("shaft_brake",op.shaftBrake()?1:0);
  result.putDouble("vent_exhaust",op.venting()?1:0);
  result.putDouble("vent_inlet",op.inletVenting()?1:0);
  return result;
 }
 public boolean rorControlAllowed(){
  var c=controller();
  return c!=null&&c.formed&&c.ready;
 }
 /** Executes remote radio/control commands on the formed Leviathan turbine. */
 public boolean rorCommand(String action){return rorCommand(action,new String[0]);}
 public boolean rorCommand(String action,String[] params){
  if(level==null||level.isClientSide||isRemoved())return false;
  var c=controller();
  if(c==null||!c.formed||!c.ready)return false;
  var op=c.operation();
  boolean acted;
  switch(action){
   case "trip"->{op.emergencyStop();acted=true;}
   case "stop"->{op.stopForRadio();acted=true;}
   case "reset_trip"->{op.resetLocalFault();acted=true;}
   case "brake_on"->{op.brakeForRadio(true);acted=true;}
   case "brake_off"->{op.brakeForRadio(false);acted=true;}
   case "shaft_brake"->{
    if(params!=null&&params.length>0&&!params[0].isBlank()){
     String p=params[0].trim();
     op.brakeForRadio("1".equals(p)||"on".equalsIgnoreCase(p)||"true".equalsIgnoreCase(p));
    }else op.toggleShaftBrake();
    acted=true;
   }
   case "set_opening"->{
    if(params==null||params.length==0)return false;
    op.setOpeningForRadio(Double.parseDouble(params[0].trim()));
    acted=true;
   }
   case "set_target_rpm"->{
    if(params==null||params.length==0)return false;
    op.setTargetRpmForRadio(Double.parseDouble(params[0].trim()));
    acted=true;
   }
   case "governor_auto"->{
    op.setTargetRpmForRadio(1500.0);
    acted=true;
   }
   case "toggle_maintenance"->{
    op.toggleMaintenance();
    acted=true;
   }
   case "service"->{
    op.service();
    acted=true;
   }
   case "toggle_return_inlet"->{
    op.toggleReturnInlet();
    acted=true;
   }
   case "vent_inlet"->{
    acted=op.requestInletVent();
    if(acted&&level instanceof net.minecraft.server.level.ServerLevel server)
     io.github.jvfl2006.industrialelectrodynamics.LeviathanReliefEffects.open(
      server,c.position(new LeviathanBlueprint.Cell(7,11,5).rotated(c.turns())));
   }
   case "vent_exhaust"->{
    acted=op.requestVent();
    if(acted&&level instanceof net.minecraft.server.level.ServerLevel server)
     io.github.jvfl2006.industrialelectrodynamics.LeviathanReliefEffects.open(
      server,c.position(new LeviathanBlueprint.Cell(27,11,5).rotated(c.turns())));
   }
   default->{return false;}
  }
  if(acted){
   c.notifyUpdate();
   if(level instanceof net.minecraft.server.level.ServerLevel sl){
    io.github.jvfl2006.industrialelectrodynamics.ics.IcsLeviathanTelemetry.observe(sl,worldPosition);
    if(!c.getBlockPos().equals(worldPosition))
     io.github.jvfl2006.industrialelectrodynamics.ics.IcsLeviathanTelemetry.observe(sl,c.getBlockPos());
   }
  }
  return acted;
 }
 public CompoundTag panel(){
  var c=controller();if(c==null||level==null||level.isClientSide)throw new IllegalStateException("Leviathan controller unavailable");
  var s=c.inspect();var tag=new CompoundTag();tag.putString("kind","leviathan_structure");tag.putUUID("token",c.identity);
  tag.putBoolean("formed",c.formed);tag.putBoolean("complete",s.formed()&&c.proxyProblems(c.formed)==0);tag.putInt("obstructions",c.proxyProblems(c.formed));tag.putBoolean("ready",c.ready);
  tag.putInt("present",s.present());tag.putInt("missing",s.missing());tag.putInt("wrong",s.wrong());tag.putInt("unloaded",s.unloaded());
  var missing=new net.minecraft.nbt.ListTag();for(var r:s.unresolved().stream().limit(24).toList()){var p=c.position(r.cell());var row=new CompoundTag();row.putInt("x",p.getX());row.putInt("y",p.getY());row.putInt("z",p.getZ());row.putString("part",r.part().name());missing.add(row);}tag.put("unresolved",missing);c.operation().panel(tag);return tag;
 }
 public void configurePanel(Player player,CompoundTag tag){
  var c=controller();
  if(c==null||level==null||level.isClientSide||player.isSpectator()||!player.mayBuild()||!level.mayInteract(player,worldPosition)||!level.mayInteract(player,c.worldPosition)||!tag.hasUUID("token")||!c.identity.equals(tag.getUUID("token")))throw new IllegalArgumentException("invalid Leviathan command");
  switch(tag.getString("action")){
   case "form"->{if(!c.formed)c.deploy(player);}
   case "release"->{if(c.formed&&c.groundLayout){c.pickUp(player);return;}if(c.formed)c.release();}
   case "apply"->{if(!c.operational())throw new IllegalArgumentException("Leviathan not ready");c.operation().configure(tag);}
   case "trip"->c.operation().emergencyStop();
   case "ventInlet"->{
    // Purge trapped admission steam independently, even after TRIP or a local fault.
    boolean opened=c.operation().requestInletVent();
    if(opened&&level instanceof net.minecraft.server.level.ServerLevel server)
     io.github.jvfl2006.industrialelectrodynamics.LeviathanReliefEffects.open(
       server,c.position(new LeviathanBlueprint.Cell(7,11,5).rotated(c.turns())));
    player.displayClientMessage(Component.literal(opened
      ?"Leviathan: VALVULA DE ADMISSAO ABERTA; vapor sendo liberado gradualmente."
      :"Leviathan: admissao sem vapor ou valvula ja operando."),false);
   }
   case "ventExhaust"->{
    // Relief is allowed during TRIP/FAULT as long as the saved reservoir is valid.
    // The valve opens at the top of the low-pressure casing and drains over 80 ticks.
    boolean opened=c.operation().requestVent();
    if(opened&&level instanceof net.minecraft.server.level.ServerLevel server)
     io.github.jvfl2006.industrialelectrodynamics.LeviathanReliefEffects.open(
       server,c.position(new LeviathanBlueprint.Cell(27,11,5).rotated(c.turns())));
    player.displayClientMessage(Component.literal(opened
      ?"Leviathan: VALVULA DE ALIVIO ABERTA; vapor sendo liberado gradualmente."
      :"Leviathan: valvula de alivio sem vapor ou ja operando."),false);
   }
   case "resetFault"->c.operation().resetLocalFault();
   case "maintenance"->{if(!c.formed||!c.ready)throw new IllegalArgumentException("structure not ready");c.operation().toggleMaintenance();}
   case "service"->c.operation().service();
   case "returnInlet"->{if(!c.operational())throw new IllegalArgumentException("Leviathan not ready");c.operation().toggleReturnInlet();}
   case "shaftBrake"->{if(!c.operational())throw new IllegalArgumentException("Leviathan not ready");c.operation().toggleShaftBrake();}
   default->throw new IllegalArgumentException("unknown Leviathan command");
  }
  c.notifyUpdate();
 }
 /** Deploy from one supervisor. Existing correct markers are reused.
  * Creative is free; survival consumes exactly the missing construction items.
  * No forced chunk loading, no replacement of terrain, no partial structure on failure. */
 boolean deploy(Player player){
  if(level==null||level.isClientSide||!isSupervisor()||formed)return false;
  if(player!=null&&(!player.mayBuild()||player.isSpectator()))return false;
  if(!footprintLoaded()){message(player,"ied.leviathan.deploy_unloaded");return false;}
  var missing=new LinkedHashMap<BlockPos,LeviathanBlueprint.Part>();
  var cost=new EnumMap<LeviathanBlueprint.Part,Integer>(LeviathanBlueprint.Part.class);
  for(var r:LeviathanBlueprint.required(turns(),groundLayout)){
   var pos=position(r.cell());
   if(pos.equals(worldPosition))continue;
   if(!level.isInWorldBounds(pos)||!level.getWorldBorder().isWithinBounds(pos)||player!=null&&!level.mayInteract(player,pos)){
    message(player,"ied.leviathan.deploy_obstructed");return false;
   }
   var part=resident(pos);
   if(part!=null&&part.role()==r.part()&&part.turns()==turns()&&part.availableTo(this))continue;
   if(!level.getBlockState(pos).isAir()||player!=null&&player.getBoundingBox().intersects(new net.minecraft.world.phys.AABB(pos))){
    message(player,"ied.leviathan.deploy_obstructed");return false;
   }
   missing.put(pos,r.part());cost.merge(r.part(),1,Integer::sum);
  }
  for(var cell:LeviathanBlueprint.proxies(turns(),groundLayout)){
   var pos=position(cell);
   if(!level.isInWorldBounds(pos)||!level.getWorldBorder().isWithinBounds(pos)||player!=null&&(!level.mayInteract(player,pos)||player.getBoundingBox().intersects(new net.minecraft.world.phys.AABB(pos)))){
    message(player,"ied.leviathan.deploy_obstructed");return false;
   }
   if(level.getBlockEntity(pos) instanceof LeviathanProxyEntity proxy&&proxy.ownedBy(worldPosition,identity))continue;
   if(!level.getBlockState(pos).isAir()){message(player,"ied.leviathan.deploy_obstructed");return false;}
  }
  boolean pay=!groundLayout&&player!=null&&!player.getAbilities().instabuild;
  if(pay)for(var need:cost.entrySet()){
   var item=io.github.jvfl2006.industrialelectrodynamics.LeviathanRegistry.part(need.getKey()).asItem();
   int count=0;for(var stack:player.getInventory().items)if(stack.is(item))count+=stack.getCount();
   if(count<need.getValue()){
    player.displayClientMessage(Component.translatable("ied.leviathan.deploy_cost",need.getValue()-count,item.getDescription()),false);return false;
   }
  }
  var placed=new ArrayList<BlockPos>();
  try{
   for(var entry:missing.entrySet()){
    var pos=entry.getKey();var state=io.github.jvfl2006.industrialelectrodynamics.LeviathanRegistry.part(entry.getValue()).defaultBlockState().setValue(LeviathanPartBlock.FACING,facing());
    if(!level.getBlockState(pos).isAir()||!level.setBlock(pos,state,2))throw new IllegalStateException("construction cell changed");
    placed.add(pos);
   }
   form(player);if(!formed)throw new IllegalStateException("formation rejected");
   if(pay)for(var need:cost.entrySet()){
    var item=io.github.jvfl2006.industrialelectrodynamics.LeviathanRegistry.part(need.getKey()).asItem();
    int remaining=need.getValue();for(var stack:player.getInventory().items)if(stack.is(item)&&remaining>0){int n=Math.min(remaining,stack.getCount());stack.shrink(n);remaining-=n;}
   }
   if(pay)player.getInventory().setChanged();
   return true;
  }catch(RuntimeException ex){
   if(formed)release();
   for(var pos:placed)if(resident(pos)!=null)level.removeBlock(pos,false);
   message(player,"ied.leviathan.formation_failed");return false;
  }
 }
 private static void message(Player p,String key){if(p!=null)p.displayClientMessage(Component.translatable(key),false);}
 void form(Player player){
  var report=inspect();
  if(!report.formed()||!footprintLoaded()||proxyProblems(false)>0){
   if(player!=null)player.displayClientMessage(Component.translatable("ied.leviathan.structure",report.present(),report.missing(),report.wrong(),report.unloaded()),false);return;
  }
  var placed=new ArrayList<BlockPos>();
  try{
   for(var cell:LeviathanBlueprint.proxies(turns(),groundLayout)){
    var pos=position(cell);
    if(level.getBlockEntity(pos) instanceof LeviathanProxyEntity old&&old.ownedBy(worldPosition,identity))continue;
    if(!level.getBlockState(pos).isAir()||!level.setBlock(pos,io.github.jvfl2006.industrialelectrodynamics.LeviathanRegistry.PROXY.get().defaultBlockState(),2))throw new IllegalStateException("collision cell obstructed");
    placed.add(pos);
    if(!(level.getBlockEntity(pos) instanceof LeviathanProxyEntity proxy))throw new IllegalStateException("collision cell missing entity");
    proxy.claim(worldPosition,identity);
   }
   for(var r:LeviathanBlueprint.required(turns(),groundLayout)){
    var e=resident(position(r.cell()));if(e==null)throw new IllegalStateException("part unloaded during formation");
    if(e!=this){e.owner=worldPosition;e.ownerIdentity=identity;e.generatedPart=groundLayout;e.markFormed(true);e.notifyUpdate();}
   }
   formed=true;ready=false;markFormed(true);notifyUpdate();
  }catch(RuntimeException ex){
   for(var pos:placed)if(level.hasChunkAt(pos)&&level.getBlockState(pos).is(io.github.jvfl2006.industrialelectrodynamics.LeviathanRegistry.PROXY.get()))level.removeBlock(pos,false);
   release();if(player!=null)player.displayClientMessage(Component.translatable("ied.leviathan.formation_failed"),false);return;
  }
  if(player!=null)player.displayClientMessage(Component.translatable("ied.leviathan.formed_preview"),false);
 }
 public void interact(Player player){
  if(level==null||level.isClientSide)return;
  var c=controller();
  if(c==null){player.displayClientMessage(Component.translatable("ied.leviathan.unclaimed"),false);return;}
  if(isSupervisor()&&player.mayBuild()&&player.isShiftKeyDown()&&level.mayInteract(player,worldPosition)){if(formed&&groundLayout)pickUp(player);else if(formed)release();else deploy(player);return;}
  if(player instanceof net.minecraft.server.level.ServerPlayer sp)io.github.jvfl2006.industrialelectrodynamics.LabNetwork.open(sp,worldPosition);
 }
 public void onBroken(){
  if(isSupervisor())release(worldPosition);
  else {var c=controller();if(c!=null)c.release(worldPosition);}
 }
 @Override public void tick(){
  super.tick();
  if(level==null||level.isClientSide)return;
  if(!isSupervisor()){
   // Chunk presence is not proof that the controller BlockEntity has finished loading.
   // Never orphan or destroy a saved part solely because ownership lookup is transient.
   // Explicit block removal/pickup still tears down the machine through onBroken().
   if(owner!=null&&level.getGameTime()%20==Math.floorMod(worldPosition.asLong(),20)
      &&level.hasChunkAt(owner)&&controller()==null)return;
   if(level instanceof net.minecraft.server.level.ServerLevel server
      &&(role()==LeviathanBlueprint.Part.INLET||role()==LeviathanBlueprint.Part.EXHAUST))
     IedHbmBoxDuctBridge.tick(server,this);
   return;
  }
  if(!formed){ready=false;return;}
  var report=inspect();
  boolean loaded=report.unloaded()==0&&footprintLoaded();
  int invalidProxies=loaded&&report.formed()&&(!ready||level.getGameTime()%20==0)?proxyProblems(true):0;
  var status=LeviathanReloadGuard.inspect(loaded,report.missing(),report.wrong(),invalidProxies);
  if(status!=LeviathanReloadGuard.Status.READY){
   // A partially restored chunk/BE graph is not a player breaking the turbine.
   // Suspend mechanical output but preserve all owned parts, collision cells and NBT.
   if(ready){var link=outputLink();if(link!=null)try{link.load(0,0);}catch(RuntimeException ignored){}}
   ready=false;return;
  }
  ready=true;var op=operation();
  boolean trace=steamRecordingActive()||
   io.github.jvfl2006.industrialelectrodynamics.ElectricalDiagnosticObserver.active(level,
    io.github.jvfl2006.industrialelectrodynamics.ElectricalDiagnosticObserver.Scope.MECHANICAL)||
   io.github.jvfl2006.industrialelectrodynamics.ElectricalDiagnosticObserver.active(level,
    io.github.jvfl2006.industrialelectrodynamics.ElectricalDiagnosticObserver.Scope.THERMAL);
  var beforeState=trace?op.inlet().diagnosticSnapshot():null;
  try{
   if(op.available()&&!op.maintenance()){
    op.tick(level.getGameTime());var link=outputLink();if(link!=null)op.push(level.getGameTime(),link);
   }else{var link=outputLink();if(link!=null)link.load(0,0);}
  }catch(RuntimeException ex){op.fail(ex);var link=outputLink();if(link!=null)try{link.load(0,0);}catch(RuntimeException ignored){}}
  // Independent from trip/fault/maintenance: vent pressure can always be relieved.
  if(op.venting()){
   int expelled=op.ventStep();
   if(level instanceof net.minecraft.server.level.ServerLevel server){
    var nozzle=position(new LeviathanBlueprint.Cell(27,11,5).rotated(turns()));
    if(expelled>0)io.github.jvfl2006.industrialelectrodynamics.LeviathanReliefEffects.step(
      server,nozzle,expelled,op.ventTicksRemaining());
    if(!op.venting())io.github.jvfl2006.industrialelectrodynamics.LeviathanReliefEffects.close(server,nozzle);
   }
  }
  if(op.inletVenting()){
   int expelled=op.inletVentStep();
   if(level instanceof net.minecraft.server.level.ServerLevel server){
    var nozzle=position(new LeviathanBlueprint.Cell(7,11,5).rotated(turns()));
    if(expelled>0)io.github.jvfl2006.industrialelectrodynamics.LeviathanReliefEffects.step(
      server,nozzle,expelled,op.inletVentTicksRemaining());
    if(!op.inletVenting())io.github.jvfl2006.industrialelectrodynamics.LeviathanReliefEffects.close(server,nozzle);
   }
  }
  if(trace)io.github.jvfl2006.industrialelectrodynamics.ElectricalDiagnosticObserver.leviathan(
    level,worldPosition,op,beforeState,op.inlet().diagnosticSnapshot());
  // The ICS is an observer. Poll only the already-ticking supervisor, never force-load chunks.
  if(level instanceof net.minecraft.server.level.ServerLevel server&&level.getGameTime()%10==0)
   io.github.jvfl2006.industrialelectrodynamics.ics.IcsServerTelemetry.recordLeviathan(server,worldPosition,op);
  setChanged();
  long now=level.getGameTime();
  if(now%5==0&&(lastVisualSync==Long.MIN_VALUE||now-lastVisualSync>=40&&(op.rpm()>0||visualRpm>0)||now<lastVisualSync||
   visualTripped!=op.tripped()||visualMaintenance!=op.maintenance()||
   (visualRpm==0)!=(op.rpm()==0)||Math.abs(visualRpm-op.rpm())>.25||
   Math.abs(visualOpening-op.opening())>.002||Math.abs(visualFlow-op.visualFlow())>.005||
   Math.abs(visualLoad-op.visualLoad())>.005||Math.abs(visualVent-op.ventOpening())>.025||
   Math.abs(visualInletVent-op.inletVentOpening())>.025)){
   lastVisualSync=now;
   visualTripped=op.tripped();visualMaintenance=op.maintenance();visualRpm=op.rpm();visualOpening=op.opening();visualPhase=op.phase();visualFlow=op.visualFlow();visualLoad=op.visualLoad();visualVent=op.ventOpening();visualInletVent=op.inletVentOpening();sendData();
   for(var r:LeviathanBlueprint.required(turns(),groundLayout)){
    if(r.part()!=LeviathanBlueprint.Part.HP_ROTOR&&r.part()!=LeviathanBlueprint.Part.LP_ROTOR&&r.part()!=LeviathanBlueprint.Part.COUPLING&&r.part()!=LeviathanBlueprint.Part.INLET&&r.part()!=LeviathanBlueprint.Part.BEARING)continue;
    var e=resident(position(r.cell()));if(e!=null&&owns(e)){e.visualRpm=visualRpm;e.visualOpening=visualOpening;e.visualPhase=visualPhase;e.visualFlow=visualFlow;e.visualLoad=visualLoad;e.visualVent=visualVent;e.visualInletVent=visualInletVent;e.visualMaintenance=visualMaintenance;e.visualTripped=visualTripped;e.sendData();}
   }
  }
 }
 @Override protected void write(CompoundTag tag,boolean client){
  super.write(tag,client);tag.putUUID("Identity",identity);tag.putBoolean("Formed",formed);tag.putBoolean("GroundLayout",groundLayout);tag.putBoolean("GeneratedPart",generatedPart);
  if(owner!=null&&ownerIdentity!=null){tag.putLong("Owner",owner.asLong());tag.putUUID("OwnerIdentity",ownerIdentity);}
  if(client){tag.putBoolean("VisualTripped",visualTripped);tag.putBoolean("VisualMaintenance",visualMaintenance);tag.putDouble("VisualRpm",visualRpm);tag.putDouble("VisualOpening",visualOpening);tag.putDouble("VisualPhase",visualPhase);tag.putDouble("VisualFlow",visualFlow);tag.putDouble("VisualLoad",visualLoad);tag.putDouble("VisualVent",visualVent);tag.putDouble("VisualInletVent",visualInletVent);}
  else if(isSupervisor()&&operation!=null)tag.put("LeviathanOperation",operation.save());
 }
 @Override protected void read(CompoundTag tag,boolean client){
  super.read(tag,client);
  if(tag.hasUUID("Identity"))identity=tag.getUUID("Identity");
  formed=isSupervisor()&&tag.getBoolean("Formed");groundLayout=isSupervisor()&&tag.getBoolean("GroundLayout");generatedPart=!isSupervisor()&&tag.getBoolean("GeneratedPart");chunkSamples=null;ready=false;lastVisualSync=Long.MIN_VALUE;
  owner=tag.contains("Owner",4)&&tag.hasUUID("OwnerIdentity")?BlockPos.of(tag.getLong("Owner")):null;
  ownerIdentity=owner==null?null:tag.getUUID("OwnerIdentity");
  if(client){visualTripped=tag.getBoolean("VisualTripped");visualMaintenance=tag.getBoolean("VisualMaintenance");visualRpm=tag.getDouble("VisualRpm");visualOpening=tag.getDouble("VisualOpening");visualPhase=tag.getDouble("VisualPhase");visualFlow=Math.max(0,Math.min(1,tag.getDouble("VisualFlow")));visualLoad=Math.max(0,Math.min(1,tag.getDouble("VisualLoad")));visualVent=Math.max(0,Math.min(1,tag.getDouble("VisualVent")));visualInletVent=Math.max(0,Math.min(1,tag.getDouble("VisualInletVent")));}
  else if(isSupervisor()&&tag.contains("LeviathanOperation",10)){operation().load(tag.getCompound("LeviathanOperation"));if(!formed)operation().structureLost();}
 }
 @Override public net.minecraftforge.client.model.data.ModelData getModelData(){return io.github.jvfl2006.industrialelectrodynamics.LeviathanTerrainData.get(this);}
 public BlockPos visualOwnerPosition(){return owner;}
}
