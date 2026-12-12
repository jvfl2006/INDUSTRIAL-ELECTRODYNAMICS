package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class LeviathanGraphicalSmoke {
 private static final boolean ENABLED="1".equals(System.getenv("IED_LEVIATHAN_CLIENT"));
 private static final int EXPECTED=Integer.parseInt(System.getenv().getOrDefault("IED_LEVIATHAN_BENCH_COUNT","1"));
 private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
 private static final Map<UUID,Set<String>> SEEN=new HashMap<>();
 private static final List<Long> INTERVAL=new ArrayList<>(),QUADS=new ArrayList<>();
 private static final String[] MODES={"","lp_a","all","","all","lp_a","","all"};
 private static final boolean NEAR="near".equals(System.getenv("IED_LEVIATHAN_BENCH_CAMERA"));
 private static final boolean COMPAT=Boolean.getBoolean("ied.leviathan.legacyRenderer");
 private static long lastWarmUploads,peakUsed;private static int changes;
 private static int phase,age,settle,mode,frames;
 private static long previous,submitted,startDraws,startUploads;
 static void drawn(UUID id,String section){if(ENABLED&&id!=null)SEEN.computeIfAbsent(id,k->new HashSet<>()).add(section);}
 static void submitted(long count){if(ENABLED)submitted+=count;}
 private static void nextMode(){for(UUID id:SEEN.keySet())LeviathanMeshRenderer.setInspection(id,MODES[mode]);frames=0;previous=0;INTERVAL.clear();QUADS.clear();startDraws=LeviathanGpuCache.draws();startUploads=LeviathanGpuCache.uploads();}
 private static double percentile(List<Long> list,double p){var sorted=list.stream().sorted().toList();return sorted.get((int)Math.ceil(p*sorted.size())-1);}
 @SubscribeEvent public static void frame(TickEvent.RenderTickEvent event){
  if(!ENABLED||event.phase!=TickEvent.Phase.END)return;
  long count=submitted;submitted=0;
  if(phase!=2)return;
  long now=System.nanoTime();long elapsed=previous==0?0:now-previous;previous=now;
  if(++frames<=60){lastWarmUploads=LeviathanGpuCache.uploads();return;}
  peakUsed=Math.max(peakUsed,Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory());
  if(elapsed>0){INTERVAL.add(elapsed);QUADS.add(count);}
  if(INTERVAL.size()<180)return;
  double p50=percentile(INTERVAL,.50)/1e6,p95=percentile(INTERVAL,.95)/1e6,p99=percentile(INTERVAL,.99)/1e6;
  double avg=INTERVAL.stream().mapToLong(Long::longValue).average().orElseThrow()/1e6;
  if(EXPECTED>0&&percentile(QUADS,.50)==0){LOG.error("IED_LEVIATHAN_BENCH_FAIL: no geometry submitted");phase=9;Minecraft.getInstance().stop();return;}
  if(EXPECTED>0&&(COMPAT?(LeviathanGpuCache.enabled()||LeviathanGpuCache.draws()!=startDraws):(!LeviathanGpuCache.enabled()||LeviathanGpuCache.draws()==startDraws))){LOG.error("IED_LEVIATHAN_BENCH_FAIL: accelerated backend inactive");phase=9;Minecraft.getInstance().stop();return;}
  LOG.info("IED_LEVIATHAN_GPU_BENCH: machines={} mode={} draws={} uploads={}",EXPECTED,MODES[mode],LeviathanGpuCache.draws()-startDraws,LeviathanGpuCache.uploads()-startUploads);
  LOG.info("IED_LEVIATHAN_BENCH: machines={} view={} samples={} avg_ms={} p50_ms={} p95_ms={} p99_ms={} quads_p50={}",EXPECTED,mode==0?"closed":MODES[mode],INTERVAL.size(),avg,p50,p95,p99,percentile(QUADS,.50));
  LOG.info("IED_LEVIATHAN_STRESS: quality={} camera={} compat={} cycle={} measured_uploads={} peak_used_bytes={}",LeviathanRenderPolicy.QUALITY,NEAR?"near":"overview",COMPAT,mode,LeviathanGpuCache.uploads()-lastWarmUploads,peakUsed);
  if(++mode<(EXPECTED==0?1:MODES.length)){changes++;nextMode();return;}
  LOG.info("IED_LEVIATHAN_BENCH_PASS: machines={} transitions={}",EXPECTED,changes);phase=9;Minecraft.getInstance().stop();
 }
 @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
  if(!ENABLED||event.phase!=TickEvent.Phase.END||phase==9)return;
  var mc=Minecraft.getInstance();
  if(++age>12000||mc.screen instanceof DisconnectedScreen){LOG.error("IED_LEVIATHAN_BENCH_FAIL: timeout/disconnect owners={}",SEEN);phase=9;mc.stop();return;}
  if(phase==0){if(mc.getOverlay()!=null||mc.screen==null||++settle<40)return;ConnectScreen.startConnecting(new TitleScreen(),mc,ServerAddress.parseString("127.0.0.1:25571"),new ServerData("Leviathan benchmark","127.0.0.1:25571",false),false);phase=1;settle=0;return;}
  if(mc.level==null||mc.player==null)return;
  mc.getToasts().clear();
  if(phase==1&&SEEN.size()==EXPECTED&&SEEN.values().stream().allMatch(s->s.size()==9)&&++settle>=100){if(NEAR){var entity=net.minecraft.world.entity.EntityType.ARMOR_STAND.create(mc.level);if(entity==null)throw new IllegalStateException("camera");entity.moveTo(145,110,145,180,22);entity.setYHeadRot(180);mc.setCameraEntity(entity);}
   phase=2;nextMode();}
 }
}
