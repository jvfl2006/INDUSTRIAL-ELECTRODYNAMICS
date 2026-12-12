package io.github.jvfl2006.industrialelectrodynamics;
import java.nio.file.Files;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.LeviathanPartEntity;
/** Explicit opt-in disposable graphical fixture; never connects during normal play. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class LeviathanGraphicalSmoke{
 private static final boolean ENABLED="1".equals(System.getenv("IED_LEVIATHAN_CLIENT"));
 private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
 private static final Set<String> DRAWN=new HashSet<>();
 private static UUID owner;private static int phase,age,settle,tab,view;private static boolean galleryDone;
 private record View(String name,double x,double y,double z,float yaw,float pitch,boolean cut){}
 private static List<View> views(){
  var out=new ArrayList<View>();
  out.add(new View("machine-hp-detail",135,108,146,180,16,false));
  out.add(new View("machine-lp-detail",155,108,146,180,16,false));
  out.add(new View("machine-coupling",176,105,136,90,0,false));
  out.add(new View("machine-opposite",149,118,104,0,22,false));
  out.add(new View("machine-top",149,143,133,0,90,false));
  out.add(new View("machine-rotor-detail",145,110,145,180,22,true));
  int i=0;for(var part:io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.LeviathanBlueprint.Part.values()){
   double x=128+4*i+++.5;String name=part.name().toLowerCase(Locale.ROOT);
   out.add(new View("part-"+name+"-front",x+2.6,100.6,154.1,135,27,false));
   out.add(new View("part-"+name+"-rear",x-2.6,100.6,148.9,-45,27,false));
  }
  return List.copyOf(out);
 }
 private static final List<View> VIEWS=views();
 private static void camera(Minecraft mc,View v){
  var entity=net.minecraft.world.entity.EntityType.ARMOR_STAND.create(mc.level);require(entity!=null,"fixture camera creation");
  entity.moveTo(v.x(),v.y(),v.z(),v.yaw(),v.pitch());entity.setYHeadRot(v.yaw());mc.setCameraEntity(entity);
  LeviathanMeshRenderer.setInspection(owner,v.cut()?"all":"");
 }
 private static final ArrayList<Long> FRAME_NS=new ArrayList<>();private static long previousFrame;private static int framePhase=-1;
 @SubscribeEvent public static void frame(TickEvent.RenderTickEvent event){
  if(!ENABLED||event.phase!=TickEvent.Phase.END||(phase!=1&&phase!=3)||settle<5)return;
  if(framePhase!=phase){FRAME_NS.clear();previousFrame=0;framePhase=phase;}
  long now=System.nanoTime();if(previousFrame!=0&&FRAME_NS.size()<10000)FRAME_NS.add(now-previousFrame);previousFrame=now;
 }
 private static void reportFrames(String label){
  require(FRAME_NS.size()>=2,"insufficient rendered frames for "+label);
  var sorted=FRAME_NS.stream().sorted().toList();double p50=sorted.get((sorted.size()-1)/2)/1e6,p95=sorted.get((int)Math.floor((sorted.size()-1)*.95))/1e6;
  LOG.info("IED_LEVIATHAN_FRAME_TIMING: view={} samples={} p50_ms={} p95_ms={} (client frame interval, not GPU timing)",label,sorted.size(),p50,p95);
 }
 static void drawn(UUID id,String section){if(ENABLED&&id!=null){owner=id;DRAWN.add(section);}}
 private static void require(boolean value,String message){if(!value)throw new IllegalStateException(message);}
 private static void shot(Minecraft mc,String name){Screenshot.grab(mc.gameDirectory,"leviathan-"+name+".png",mc.getMainRenderTarget(),msg->LOG.info("Leviathan screenshot: {}",msg.getString()));}
 private static boolean exists(Minecraft mc,String name)throws Exception{var p=mc.gameDirectory.toPath().resolve("screenshots/leviathan-"+name+".png");return Files.isRegularFile(p)&&Files.size(p)>1024;}
 @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
  if(!ENABLED||event.phase!=TickEvent.Phase.END||phase==9)return;var mc=Minecraft.getInstance();
  try{
   require(++age<6000,"graphical timeout phase "+phase+" drawn="+DRAWN);
   if(phase==0){if(mc.getOverlay()!=null||mc.screen==null)return;if(++settle<40)return;ConnectScreen.startConnecting(new TitleScreen(),mc,ServerAddress.parseString("127.0.0.1:25571"),new ServerData("Leviathan graphical fixture","127.0.0.1:25571",false),false);phase=1;settle=0;return;}
   if(mc.screen instanceof DisconnectedScreen)throw new IllegalStateException("fixture disconnected");
   if(mc.level==null||mc.player==null)return;
   // Suppress first-run tutorial and unsigned-chat toasts in disposable evidence only.
   mc.getToasts().clear();
   if(phase==1){
    if(owner==null||!DRAWN.containsAll(List.of("hp_ip","lp_a","lp_b","lp_c")))return;
    if(++settle<50)return;
    net.minecraft.world.item.CreativeModeTabs.tryRebuildTabContents(mc.level.enabledFeatures(),true,mc.level.registryAccess());
    var hbm=LabRegistry.HBM_TAB.get();
    require(net.minecraft.world.item.CreativeModeTabs.tabs().contains(hbm),"HBM tab not visible in actual client");
    require(hbm.getDisplayItems().size()==1,"HBM tab must expose exactly one complete turbine");
    for(var part:io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.LeviathanBlueprint.Part.values()){
     var item=LeviathanRegistry.part(part).asItem();
     require(hbm.getDisplayItems().stream().anyMatch(s->s.is(item))==(part==io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.LeviathanBlueprint.Part.SUPERVISOR),"unexpected creative visibility "+part);
     var model=mc.getItemRenderer().getModel(new net.minecraft.world.item.ItemStack(item),mc.level,mc.player,0);
     require(model!=mc.getModelManager().getMissingModel(),"missing component model "+part);
     require(model.getQuads(null,null,net.minecraft.util.RandomSource.create()).size()>6,"placeholder cube "+part);
    }
    LOG.info("IED_LEVIATHAN_CATALOG_PASS: one complete turbine in HBM tab and ten compatible non-placeholder internal models");
    reportFrames("external");shot(mc,"external");phase=2;settle=0;return;
   }
   if(phase==2){if(!exists(mc,"external"))return;LeviathanMeshRenderer.setInspection(owner,"all");phase=3;settle=0;return;}
   if(phase==3){if(++settle<30)return;reportFrames("cutaway");shot(mc,"cutaway");phase=4;settle=0;return;}
   if(phase==10){if(++settle<12)return;shot(mc,VIEWS.get(view).name());phase=11;return;}
   if(phase==11){if(!exists(mc,VIEWS.get(view).name()))return;if(++view<VIEWS.size()){camera(mc,VIEWS.get(view));settle=0;phase=10;return;}
    mc.setCameraEntity(mc.player);LeviathanMeshRenderer.setInspection(owner,"");galleryDone=true;phase=4;settle=0;return;}
   if(phase==4){if(!exists(mc,"cutaway"))return;
    if(!galleryDone){view=0;camera(mc,VIEWS.get(view));phase=10;settle=0;return;}
    // Exercise the actual seven tab renderer from synchronized structure identity.
    // The screenshot payload is explicitly read-only: operational controls are disabled.
    var p=new BlockPos(128,100,128);if(!(mc.level.getBlockEntity(p) instanceof LeviathanPartEntity))return;
    var n=new CompoundTag();n.putUUID("token",owner);n.putString("kind","leviathan_structure");n.putBoolean("formed",true);n.putBoolean("ready",true);n.putString("mode","STOP");n.putString("targetGrade","SPENT");
    LeviathanStructureScreen.receive(new LabNetwork.Panel(p,true,n));phase=5;tab=0;settle=0;return;
   }
   if(phase==5){require(mc.screen instanceof LeviathanStructureScreen,"panel did not open");if(++settle<20)return;shot(mc,"tab-"+tab);phase=6;return;}
   if(phase==6){if(!exists(mc,"tab-"+tab))return;if(++tab<7){((LeviathanStructureScreen)mc.screen).fixtureTab(tab);phase=5;settle=0;return;}
    mc.setScreen(new net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen(mc.player,mc.level.enabledFeatures(),true));
    var method=net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen.class.getDeclaredMethod("selectTab",net.minecraft.world.item.CreativeModeTab.class);
    method.setAccessible(true);method.invoke(mc.screen,LabRegistry.HBM_TAB.get());phase=7;settle=0;return;}
   if(phase==7){if(++settle<30)return;shot(mc,"creative-hbm");phase=8;return;}
   if(phase==8){if(!exists(mc,"creative-hbm"))return;
    require(LeviathanGpuCache.enabled()&&LeviathanGpuCache.draws()>0&&LeviathanGpuCache.uploads()>0,"GPU cache never executed");
    LOG.info("IED_LEVIATHAN_GPU_PASS: draws={} uploads={}",LeviathanGpuCache.draws(),LeviathanGpuCache.uploads());
    LOG.info("IED_LEVIATHAN_GRAPHICAL_PASS: drawn={} external, cutaway, seven read-only tabs and creative inventory",DRAWN);phase=9;mc.stop();}
  }catch(Throwable e){LOG.error("IED_LEVIATHAN_GRAPHICAL_FAIL",e);phase=9;mc.stop();}
 }
}
