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
 private static void check(boolean v,String message){if(!v)throw new IllegalStateException(message);}
 @SubscribeEvent public static void login(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event){
  if(!"3".equals(System.getenv("IED_LEVIATHAN_FIXTURE"))||!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer p))return;
  p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
  p.getAbilities().flying=true;p.onUpdateAbilities();
  p.teleportTo(p.serverLevel(),149.5,119,170,180,22);
 }
 @SubscribeEvent public static void run(ServerStartedEvent event){
  String mode=System.getenv("IED_LEVIATHAN_FIXTURE");if(!"1".equals(mode)&&!"2".equals(mode)&&!"3".equals(mode))return;
  var server=event.getServer();var level=server.overworld();
  try{
   for(int turns=0;turns<(mode.equals("3")?1:4);turns++){
    var base=new BlockPos(128+turns*64,100,128);
    // Grounded photographic fixture; keep the three underside exhaust connections accessible.
    if(mode.equals("3"))for(int x=-2;x<=45;x++)for(int z=-2;z<=12;z++){
     if(z==5&&(x==17||x==27||x==37))continue;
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
     var obstruction=pos(base,LeviathanBlueprint.proxies(turns,true).get(0));level.setBlock(obstruction,Blocks.STONE.defaultBlockState(),3);check(!c.deploy(null)&&!c.visualFormed()&&level.getBlockState(obstruction).is(Blocks.STONE),"obstruction overwrite");
     for(var r:LeviathanBlueprint.required(turns,true))if(r.part()!=LeviathanBlueprint.Part.SUPERVISOR)check(level.isEmptyBlock(pos(base,r.cell())),"partial automatic deployment");
     level.removeBlock(obstruction,false);check(c.deploy(null),"single supervisor automatic deployment");
    }
    check(c.visualFormed(),"formation or restart failed "+turns);
    for(var r:LeviathanBlueprint.proxies(turns,true))check(level.getBlockState(pos(base,r)).is(LeviathanRegistry.PROXY.get()),"proxy absent");
    c.tick();var panel=c.panel();check(panel.getBoolean("ready"),"formed machine not ready");check(!panel.getBoolean("available"),"HBM absence must not create steam");
    if(mode.equals("2")){
     c.release();check(!c.visualFormed(),"release failed");
     for(var r:LeviathanBlueprint.proxies(turns,true))check(level.isEmptyBlock(pos(base,r)),"orphan proxy");
     for(var r:LeviathanBlueprint.required(turns,true))check(level.getBlockState(pos(base,r.cell())).is(LeviathanRegistry.part(r.part())),"lost marker");
    }
   }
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
   if(mode.equals("3")){LOG.info("IED_LEVIATHAN_GRAPHICAL_READY");return;}
   LOG.info("IED_LEVIATHAN_WORLD_PASS: mode={} orientations=4",mode);
  }catch(Throwable e){LOG.error("IED_LEVIATHAN_WORLD_FAIL",e);}
  finally{if(!mode.equals("3"))server.halt(false);}
 }
}
