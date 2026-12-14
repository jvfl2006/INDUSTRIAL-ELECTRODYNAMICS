package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
import io.github.jvfl2006.industrialelectrodynamics.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
/** Only runs in explicitly requested disposable CI worlds. Never auto-build in player saves. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class LeviathanServerFixture{
 private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
 private static BlockPos pos(BlockPos base,LeviathanBlueprint.Cell c){return base.offset(c.x(),c.y(),c.z());}
 private static void validateHbm(ServerLevel level,BlockPos base,LeviathanPartEntity c)throws Exception{
  var op=c.operation();var fluidType=net.minecraft.world.level.material.Fluid.class;
  var adapter=Class.forName("com.hbm_m.api.fluids.ForgeFluidHandlerAdapter");
  var constructor=adapter.getConstructor(net.minecraft.world.level.Level.class,BlockPos.class,Direction.class,fluidType);
  var registry=net.minecraftforge.registries.ForgeRegistries.FLUIDS;
  var normal=registry.getValue(new net.minecraft.resources.ResourceLocation(SteamGrade.NORMAL.fluidId()));
  var dense=registry.getValue(new net.minecraft.resources.ResourceLocation(SteamGrade.DENSE.fluidId()));
  check(normal!=null&&dense!=null,"missing steam grades");
  var inlet=constructor.newInstance(level,base.offset(5,10,5),Direction.UP,normal);
  var other=constructor.newInstance(level,base.offset(5,10,5),Direction.UP,dense);
  var demand=adapter.getMethod("getDemand",fluidType,int.class);
  var transfer=adapter.getMethod("transferFluid",fluidType,int.class,long.class);
  var available=adapter.getMethod("getFluidAvailable",fluidType,int.class);
  var consume=adapter.getMethod("useUpFluid",fluidType,int.class,long.class);
  check(((Number)demand.invoke(inlet,normal,0)).longValue()>0,"HBM admission demand");
  check(((Number)demand.invoke(inlet,normal,1)).longValue()==0,"nonzero HBM pressure class");
  check(((Number)transfer.invoke(inlet,normal,0,100000L)).longValue()==0,"HBM fill remainder");
  check(((Number)transfer.invoke(other,dense,0,1000L)).longValue()==1000,"grade substitution or mixing");
  check(c.panel().getInt("inletMb")==100000,"admission inventory");
  op.toggleReturnInlet();check(((Number)available.invoke(inlet,normal,0)).longValue()==100000,"HBM original grade return availability");
  consume.invoke(inlet,normal,0,100000L);check(c.panel().getInt("inletMb")==0,"HBM return drain");op.toggleReturnInlet();
  check(((Number)transfer.invoke(inlet,normal,0,10000000L)).longValue()==0,"operational fill remainder");
  var settings=c.panel();settings.putString("mode","MANUAL");settings.putDouble("manualOpening",1);settings.putDouble("ramp",1);op.configure(settings);
  for(long t=1;t<=400;t++){op.tick(t);var drive=op.offer(t);if(op.rpm()>1)op.draw(t,Math.min(1000,drive.torqueLimitNm()),drive.rpm());}
  var reading=c.panel();check(reading.getDouble("rpm")>0&&reading.getDouble("deliveredJ")>0,"loaded rotor work");
  var spent=registry.getValue(new net.minecraft.resources.ResourceLocation(SteamGrade.SPENT.fluidId()));
  // Three Forge/HBM exhaust adapters publicly expose ONE tank. Their SIMULATE
  // results must sum to exactly one reservoir without claiming a winning nozzle.
  Object[] exhaustPorts=new Object[3];
  long[] quotas=new long[3];long exhausted=0;
  for(int i=0;i<3;i++){
   exhaustPorts[i]=constructor.newInstance(level,base.offset(17+i*10,1,5),Direction.DOWN,spent);
   quotas[i]=((Number)available.invoke(exhaustPorts[i],spent,0)).longValue();
   check(quotas[i]>=0,"HBM cannot advertise negative exhaust");
   check(((Number)available.invoke(exhaustPorts[i],spent,0)).longValue()==quotas[i],
       "HBM SIMULATE must not reserve or drain steam");
   exhausted+=quotas[i];
  }
  check(exhausted>0,"HBM exhaust availability");
  check(exhausted==reading.getInt("exhaustMb"),
      "HBM must advertise exactly ONE tank across all three nozzles");
  check((long)reading.getInt("inletMb")+exhausted*SteamGrade.SPENT.massUnitsPerMb==10000000L,
      "HBM grade-equivalent mass conservation");
  for(int i=0;i<3;i++){
   if(quotas[i]>0)consume.invoke(exhaustPorts[i],spent,0,quotas[i]);
   check(((Number)available.invoke(exhaustPorts[i],spent,0)).longValue()==0,
       "HBM EXECUTE must debit each nozzle's promise exactly once");
  }
  check(c.panel().getInt("exhaustMb")==0,"HBM combined consumption must drain shared exhaust");
 }
 /** Validate THREE physically formed Leviathans through actual HBM Forge adapters.
  * Receiver is credited before provider debit, matching HBM FluidNet ordering.
  */
 private static void validateThreeHbm(ServerLevel level,BlockPos[] bases,LeviathanPartEntity[] machines)throws Exception {
  var cls=Class.forName("com.hbm_m.api.fluids.ForgeFluidHandlerAdapter");
  var ctor=cls.getConstructor(net.minecraft.world.level.Level.class,BlockPos.class,
      Direction.class,net.minecraft.world.level.material.Fluid.class);
  var fluidClass=net.minecraft.world.level.material.Fluid.class;
  var demand=cls.getMethod("getDemand",fluidClass,int.class);
  var available=cls.getMethod("getFluidAvailable",fluidClass,int.class);
  var transfer=cls.getMethod("transferFluid",fluidClass,int.class,long.class);
  var debit=cls.getMethod("useUpFluid",fluidClass,int.class,long.class);
  var registry=net.minecraftforge.registries.ForgeRegistries.FLUIDS;
  SteamGrade[] in={SteamGrade.ULTRA,SteamGrade.SUPER,SteamGrade.DENSE};
  SteamGrade[] out={SteamGrade.SUPER,SteamGrade.DENSE,SteamGrade.NORMAL};
  int[] need={1_000,10_000,100_000},produced={10_000,100_000,1_000_000};
  var ultra=registry.getValue(new net.minecraft.resources.ResourceLocation(in[0].fluidId()));
  Object initial=ctor.newInstance(level,bases[0].offset(5,10,5),Direction.UP,ultra);
  check(((Number)transfer.invoke(initial,ultra,0,1_000L)).longValue()==0,
      "HBM actual adapter ULTRA inlet refused");
  for(int stage=0;stage<3;stage++){
   var c=machines[stage];
   var op=c.operation();
   var settings=c.panel();
   settings.putString("mode","MANUAL");
   settings.putString("targetGrade",out[stage].name());
   settings.putDouble("manualOpening",1);
   settings.putDouble("ramp",10);
   op.configure(settings);
   for(long t=1;t<=40 && c.panel().getInt("exhaustMb")<produced[stage];t++)op.tick(t);
   check(c.panel().getInt("inletMb")==0,
       "HBM Leviathan "+stage+" left unconverted input");
   check(c.panel().getInt("exhaustMb")==produced[stage],
       "HBM Leviathan "+stage+" produced wrong exhaust amount");
   check(c.panel().getString("exhaustGrade").equals(out[stage].name()),
       "HBM Leviathan "+stage+" produced wrong grade");
   check(in[stage].massUnits(need[stage])==out[stage].massUnits(produced[stage]),
       "HBM three-stage mass equivalence mismatch");
   if(stage==2)continue;
   var steam=registry.getValue(new net.minecraft.resources.ResourceLocation(out[stage].fluidId()));
   var receiver=ctor.newInstance(level,bases[stage+1].offset(5,10,5),Direction.UP,steam);
   long offered=0,moved=0;
   for(int nozzle=0;nozzle<3;nozzle++){
    var provider=ctor.newInstance(level,bases[stage].offset(17+10*nozzle,1,5),
        Direction.DOWN,steam);
    long quota=((Number)available.invoke(provider,steam,0)).longValue();
    check(quota>=0,"HBM adapter negative exhaust amount");
    check(quota==((Number)available.invoke(provider,steam,0)).longValue(),
        "HBM adapter SIMULATE not idempotent");
    offered+=quota;
    if(quota<=0)continue;
    check(((Number)demand.invoke(receiver,steam,0)).longValue()>=quota,
        "HBM recipient did not request available supply");
    check(((Number)transfer.invoke(receiver,steam,0,quota)).longValue()==0,
        "HBM receiver credit failed");
    debit.invoke(provider,steam,0,quota);
    check(((Number)available.invoke(provider,steam,0)).longValue()==0,
        "HBM used exhaust nozzle twice");
    moved+=quota;
   }
   check(offered==produced[stage]&&moved==produced[stage],
       "HBM shared provider was advertised more/less than real inventory");
   check(c.panel().getInt("exhaustMb")==0,
       "HBM provider not debited after receiver credit");
   check(machines[stage+1].panel().getInt("inletMb")==need[stage+1],
       "HBM next turbine received wrong steam volume");
  }
  check(machines[2].panel().getInt("exhaustMb")==1_000_000,
      "HBM third turbine failed NORMAL steam output");
 }
 private static final boolean RENDER_BENCH="1".equals(System.getenv("IED_LEVIATHAN_TERRAIN_BENCH"));
 private static final int BENCH_COUNT=Integer.parseInt(System.getenv().getOrDefault("IED_LEVIATHAN_BENCH_COUNT","1"));
 private static void check(boolean v,String message){if(!v)throw new IllegalStateException(message);}
 @SubscribeEvent public static void login(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event){
  if(!"3".equals(System.getenv("IED_LEVIATHAN_FIXTURE"))||!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer p))return;
  p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
  p.getAbilities().flying=true;p.onUpdateAbilities();
  if(RENDER_BENCH&&BENCH_COUNT>4){
   p.teleportTo(p.serverLevel(),BENCH_COUNT>8?175.5:149.5,221,79.5,180,90);
  }else p.teleportTo(p.serverLevel(),149.5,119,170,180,22);
 }
 @SubscribeEvent public static void run(ServerStartedEvent event){
  String mode=System.getenv("IED_LEVIATHAN_FIXTURE");if(!"1".equals(mode)&&!"2".equals(mode)&&!"3".equals(mode)&&!"4".equals(mode)&&!"5".equals(mode))return;
  var server=event.getServer();var level=server.overworld();
  try{
   int count=mode.equals("3")?BENCH_COUNT:mode.equals("4")?1:mode.equals("5")?3:4;
   LeviathanPartEntity[] chain=mode.equals("5")?new LeviathanPartEntity[3]:null;
   BlockPos[] chainBases=mode.equals("5")?new BlockPos[3]:null;
   if(mode.equals("3")&&RENDER_BENCH){
    level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false,server);
    level.setDayTime(6000);
   }
   for(int machine=0;machine<count;machine++){
    boolean wide=mode.equals("3")&&RENDER_BENCH&&count>4;
    int turns=mode.equals("5")?0:mode.equals("3")?(wide?(machine%2)*2:0):machine;
    var base=mode.equals("5")?new BlockPos(128+machine*64,100,128):mode.equals("3")?new BlockPos(128+(wide?machine/8*52:0),100,128-(wide?machine%8:machine)*16):new BlockPos(128+turns*64,100,128);
    // Grounded photographic fixture; keep the three underside exhaust connections accessible.
    if(mode.equals("3"))for(int x=-2;x<=45;x++)for(int z=-2;z<=12;z++){
     int fixtureX=turns==2?LeviathanGeometry.LENGTH-1-x:x;
     if(z==5&&(fixtureX==17||fixtureX==27||fixtureX==37))continue;
     var floor=base.offset(x,-1,z);level.getChunk(floor);
     check(level.isEmptyBlock(floor),"graphical floor occupied");
     check(level.setBlock(floor,Blocks.SMOOTH_STONE.defaultBlockState(),3),"graphical floor placement");
    }
    var origin=pos(base,LeviathanBlueprint.origin(turns,true));
    var facing=new Direction[]{Direction.EAST,Direction.SOUTH,Direction.WEST,Direction.NORTH}[turns];
    for(var r:LeviathanBlueprint.required(turns,true)){var p=pos(base,r.cell());level.getChunk(p);if(!mode.equals("2")){check(level.isEmptyBlock(p),"fixture cell occupied");if(r.part()==LeviathanBlueprint.Part.SUPERVISOR)check(level.setBlock(p,LeviathanRegistry.part(r.part()).defaultBlockState().setValue(LeviathanPartBlock.FACING,facing),3),"supervisor placement");}}
    for(var r:LeviathanBlueprint.proxies(turns,true))level.getChunk(pos(base,r));
    check(level.getBlockEntity(origin) instanceof LeviathanPartEntity,"supervisor missing");var c=(LeviathanPartEntity)level.getBlockEntity(origin);
    if(!mode.equals("2")){
     c.enableGroundLayout();
     var obstruction=pos(base,LeviathanBlueprint.proxies(turns,true).get(0));level.setBlock(obstruction,Blocks.STONE.defaultBlockState(),3);check(LeviathanAssemblyItem.footprintProblem(level,origin,turns,null)!=null,"item preflight must reject obstruction");check(!c.deploy(null)&&!c.visualFormed()&&level.getBlockState(obstruction).is(Blocks.STONE),"obstruction overwrite");
     for(var r:LeviathanBlueprint.required(turns,true))if(r.part()!=LeviathanBlueprint.Part.SUPERVISOR)check(level.isEmptyBlock(pos(base,r.cell())),"partial automatic deployment");
     level.removeBlock(obstruction,false);check(LeviathanAssemblyItem.footprintProblem(level,origin,turns,null)==null,"item preflight must accept clear footprint");check(c.deploy(null),"single supervisor automatic deployment");
    }
    check(c.visualFormed(),"formation or restart failed "+turns);
    for(var r:LeviathanBlueprint.proxies(turns,true))check(level.getBlockState(pos(base,r)).is(LeviathanRegistry.PROXY.get()),"proxy absent");
    c.tick();var panel=c.panel();check(panel.getBoolean("ready"),"formed machine not ready");if(mode.equals("4")){check(panel.getBoolean("available"),"exact HBM runtime required");validateHbm(level,base,c);LOG.info("IED_LEVIATHAN_HBM_ADAPTER_PASS");return;}if(mode.equals("5")){check(panel.getBoolean("available"),"HBM beta.2 required for full chain");chain[machine]=c;chainBases[machine]=base;continue;}
    check(!panel.getBoolean("available"),"HBM absence must not create steam");
    if(mode.equals("2")){
     c.release();check(!c.visualFormed(),"release failed");
     for(var r:LeviathanBlueprint.proxies(turns,true))check(level.isEmptyBlock(pos(base,r)),"orphan proxy");
     for(var r:LeviathanBlueprint.required(turns,true))if(r.part()!=LeviathanBlueprint.Part.SUPERVISOR)check(level.isEmptyBlock(pos(base,r.cell())),"orphan generated marker");
     check(level.destroyBlock(origin,false),"cabinet removal");check(level.isEmptyBlock(origin),"cabinet orphan");
     check(level.setBlock(origin,LeviathanRegistry.part(LeviathanBlueprint.Part.SUPERVISOR).defaultBlockState().setValue(LeviathanPartBlock.FACING,facing),3),"reposition fixture");
     var replacement=(LeviathanPartEntity)level.getBlockEntity(origin);replacement.enableGroundLayout();check(replacement.deploy(null),"redeployment after clean removal");
     check(level.destroyBlock(origin,false),"complete root break");
     for(var r:LeviathanBlueprint.required(turns,true))check(level.isEmptyBlock(pos(base,r.cell())),"root break left marker");
     for(var cell:LeviathanBlueprint.proxies(turns,true))check(level.isEmptyBlock(pos(base,cell)),"root break left proxy");
     // Exercise the actual survival item and mining-event path, not only the administrative deployment.
     var fake=net.minecraftforge.common.util.FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes(("ied-leviathan-"+turns).getBytes(java.nio.charset.StandardCharsets.UTF_8)),"IEDFixture"+turns));
     fake.setPos(origin.getX()+30,origin.getY()+30,origin.getZ()+30);
     fake.setYRot(facing.toYRot());
     fake.getAbilities().instabuild=false;
     var item=LeviathanRegistry.part(LeviathanBlueprint.Part.SUPERVISOR).asItem();
     var stack=new net.minecraft.world.item.ItemStack(item);fake.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,stack);
     level.setBlock(origin.below(),Blocks.STONE.defaultBlockState(),3);
     var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(origin.below()),Direction.UP,origin.below(),false);
     var ctx=new net.minecraft.world.item.context.BlockPlaceContext(fake,net.minecraft.world.InteractionHand.MAIN_HAND,stack,hit);
     check(((net.minecraft.world.item.BlockItem)item).place(ctx).consumesAction(),"survival item placement rejected");
     check(stack.isEmpty(),"survival placement must consume exactly one item");
     check(level.getBlockEntity(origin) instanceof LeviathanPartEntity placedEntity&&placedEntity.visualFormed(),"survival deployment did not form");
     var anchor=pos(base,LeviathanBlueprint.required(turns,true).stream().filter(r->r.part()==LeviathanBlueprint.Part.HP_ROTOR).findFirst().orElseThrow().cell());
     var breakEvent=new net.minecraftforge.event.level.BlockEvent.BreakEvent(level,anchor,level.getBlockState(anchor),fake);
     LeviathanPickupEvents.breakMachine(breakEvent);
     check(breakEvent.isCanceled(),"component mining not intercepted");
     for(var r:LeviathanBlueprint.required(turns,true))check(level.isEmptyBlock(pos(base,r.cell())),"pickup left marker");
     for(var cell:LeviathanBlueprint.proxies(turns,true))check(level.isEmptyBlock(pos(base,cell)),"pickup left collision proxy");
     var drops=level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(origin).inflate(2),e->e.getItem().is(item));
     check(drops.stream().mapToInt(e->e.getItem().getCount()).sum()==1,"pickup must return exactly one turbine item");
     drops.forEach(net.minecraft.world.entity.Entity::discard);
     level.removeBlock(origin.below(),false);
     LOG.info("IED_LEVIATHAN_SINGLE_ITEM_PASS: orientation={} removal, survival deployment and one-item pickup",turns);
    }
   }
   if(mode.equals("5")){validateThreeHbm(level,chainBases,chain);LOG.info("IED_LEVIATHAN_THREE_STAGE_HBM_PASS: 1000->10000->100000->1000000");}
   if(mode.equals("1")){
    var commandBase=new BlockPos(400,100,128);
    for(var cell:LeviathanBlueprint.proxies(0,true))level.getChunk(pos(commandBase,cell));
    for(var cell:LeviathanBlueprint.required(0,true))level.getChunk(pos(commandBase,cell.cell()));
    var obstruction=pos(commandBase,LeviathanBlueprint.proxies(0,true).get(0));
    check(level.setBlock(obstruction,Blocks.STONE.defaultBlockState(),3),"command test obstruction placement");
    var command="ied leviathan spawn 400 100 128 east";
    var source=server.createCommandSourceStack().withLevel(level);
    server.getCommands().performPrefixedCommand(source,command);
    check(level.isEmptyBlock(commandBase)&&level.getBlockState(obstruction).is(Blocks.STONE),"command rollback failed");
    level.removeBlock(obstruction,false);
    server.getCommands().performPrefixedCommand(source,command);
    check(level.getBlockEntity(commandBase) instanceof LeviathanPartEntity commandEntity&&commandEntity.visualFormed(),"administrative command formation failed");
    LOG.info("IED_LEVIATHAN_COMMAND_PASS: explicit orientation and rejected deployment rollback");
   }
   if(mode.equals("3")){
    int index=0;for(var role:LeviathanBlueprint.Part.values()){
     var p=new BlockPos(128+4*index++,100,151);level.getChunk(p);level.getChunk(p.below());
     check(level.isEmptyBlock(p)&&level.isEmptyBlock(p.below()),"component gallery occupied");
     check(level.setBlock(p.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3),"gallery floor");
     check(level.setBlock(p,LeviathanRegistry.part(role).defaultBlockState().setValue(LeviathanPartBlock.FACING,Direction.EAST),3),"gallery component "+role);
    }
    LOG.info("IED_LEVIATHAN_GRAPHICAL_READY");return;
   }
   LOG.info("IED_LEVIATHAN_WORLD_PASS: mode={} orientations=4",mode);
  }catch(Throwable e){LOG.error("IED_LEVIATHAN_WORLD_FAIL",e);}
  finally{if(!mode.equals("3"))server.halt(false);}
 }
}
