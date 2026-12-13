package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Opt-in A/B test in a disposable client; keeps the same camera and shader pack. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class LeviathanTerrainSmoke {
 private static final boolean ENABLED="1".equals(System.getenv("IED_LEVIATHAN_TERRAIN_BENCH"));
 private static final int MACHINES=Integer.parseInt(System.getenv().getOrDefault("IED_LEVIATHAN_BENCH_COUNT","1"));
 private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
 private static final Set<UUID> OWNERS=new HashSet<>();
 private static final ArrayList<Long> TIMES=new ArrayList<>();
 private static int phase,age,settle,warm,variant;
 private static long previous,queries,settledBuilds,settledInvalidations;
 private static boolean measured;
 private static final String[] LABELS={"original","terrain","original-recheck"};
 static void observe(UUID id){if(ENABLED&&id!=null)OWNERS.add(id);}
 private static void check(boolean v,String msg){if(!v)throw new IllegalStateException(msg);}
 private static boolean shader()throws Exception{
  for(String name:List.of("net.irisshaders.iris.api.v0.IrisApi","net.coderbot.iris.api.v0.IrisApi"))try{
   Class<?> type=Class.forName(name);Object api=type.getMethod("getInstance").invoke(null);
   return Boolean.TRUE.equals(type.getMethod("isShaderPackInUse").invoke(api));
  }catch(ClassNotFoundException ignored){}
  throw new IllegalStateException("Oculus shader API missing");
 }
 private static void start(int n){
  variant=n;boolean wanted=n==1;if(LeviathanTerrainRenderer.enabled()!=wanted)LeviathanTerrainRenderer.toggle();
  queries=LeviathanTerrainRenderer.terrainQueries();TIMES.clear();previous=0;warm=0;measured=false;phase=2;
 }
 @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
  if(!ENABLED||e.phase!=TickEvent.Phase.END||phase==9)return;
  var mc=Minecraft.getInstance();
  try{
   check(++age<12000,"timeout phase="+phase+" owners="+OWNERS.size());
   if(phase==0){if(mc.getOverlay()!=null||mc.screen==null||++settle<40)return;
    ConnectScreen.startConnecting(new TitleScreen(),mc,ServerAddress.parseString("127.0.0.1:25571"),new ServerData("Leviathan terrain benchmark","127.0.0.1:25571",false),false);phase=1;settle=0;return;}
   check(!(mc.screen instanceof DisconnectedScreen),"client disconnected");
   if(mc.level==null||mc.player==null)return;mc.getToasts().clear();
   if(phase==1&&OWNERS.size()>=MACHINES&&++settle>=80){check(shader(),"Complementary shader inactive");start(0);}
  }catch(Throwable ex){LOG.error("IED_LEVIATHAN_TERRAIN_BENCH_FAIL",ex);phase=9;mc.stop();}
 }
 @SubscribeEvent public static void frame(TickEvent.RenderTickEvent e){
  if(!ENABLED||e.phase!=TickEvent.Phase.END||phase!=2)return;
  var mc=Minecraft.getInstance();
  try{
   long now=System.nanoTime(),elapsed=previous==0?0:now-previous;previous=now;
   if(++warm<=100)return;
   if(!measured){
    if(variant==1&&(LeviathanTerrainRenderer.activeSections()<MACHINES*9||LeviathanTerrainRenderer.queued()!=0)){check(warm<1800,"terrain did not stabilize");return;}
    settledBuilds=LeviathanTerrainRenderer.builds();settledInvalidations=LeviathanTerrainRenderer.invalidations();measured=true;return;
   }
   if(elapsed>0)TIMES.add(elapsed);if(TIMES.size()<240)return;
   check(shader(),"shader disabled during benchmark");
   int active=LeviathanTerrainRenderer.activeSections();long used=LeviathanTerrainRenderer.terrainQueries()-queries;
   if(variant==1){check(active>=MACHINES*9,"insufficient terrain sections "+active);check(used>0,"terrain model never queried");check(LeviathanTerrainRenderer.builds()==settledBuilds,"stationary terrain rebuilt");check(LeviathanTerrainRenderer.invalidations()==settledInvalidations,"stationary chunks invalidated");}
   else check(active==0,"stale terrain sections in original mode");
   var sorted=TIMES.stream().sorted().toList();
   LOG.info("IED_LEVIATHAN_TERRAIN_BENCH variant={} machines={} p50_ms={} p95_ms={} sections={} queries={}",LABELS[variant],MACHINES,sorted.get(119)/1e6,sorted.get(227)/1e6,active,used);
   LOG.info("IED_LEVIATHAN_STABILITY variant={} p99_ms={} max_ms={} frames_over_1000ms={} rebuilds={} invalidations={}",LABELS[variant],sorted.get(237)/1e6,sorted.get(239)/1e6,sorted.stream().filter(t->t>1000000000L).count(),LeviathanTerrainRenderer.builds()-settledBuilds,LeviathanTerrainRenderer.invalidations()-settledInvalidations);
   Screenshot.grab(mc.gameDirectory,"leviathan-terrain-"+LABELS[variant]+".png",mc.getMainRenderTarget(),msg->LOG.info("Terrain screenshot: {}",msg.getString()));
   if(variant<2){start(variant+1);return;}
   LOG.info("IED_LEVIATHAN_TERRAIN_BENCH_PASS machines={}",MACHINES);phase=9;mc.stop();
  }catch(Throwable ex){LOG.error("IED_LEVIATHAN_TERRAIN_BENCH_FAIL",ex);phase=9;mc.stop();}
 }
}
