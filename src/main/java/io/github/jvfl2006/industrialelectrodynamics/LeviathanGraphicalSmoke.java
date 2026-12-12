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
 private static final List<Long> INTERVAL=new ArrayList<>(),QUADS=new ArrayList<>(),MAIN_QUADS=new ArrayList<>(),SHADOW_QUADS=new ArrayList<>(),MAIN_NS=new ArrayList<>(),SHADOW_NS=new ArrayList<>();
 private static final int SAMPLES=180,WARMUP=60;
 private static boolean candidate;
 private static final String[] MODES={"","lp_a","all","all"};
 static double visualRpm(double actual){return ENABLED&&phase==2&&mode==3?1500:actual;}
 private static final boolean SHADERS="true".equals(System.getenv("IED_SHADER_ACTIVE"));
 private static final boolean REQUIRE_MODS="1".equals(System.getenv("IED_SHADER_FIXTURE"));
 private static java.lang.reflect.Method shaderCheck;
 private static Object shaderApi;
 private static boolean shaderVerified;
 private static boolean shaderActive() throws ReflectiveOperationException {
  if(shaderCheck==null){
   for(String name:List.of("net.irisshaders.iris.api.v0.IrisApi","net.coderbot.iris.api.v0.IrisApi"))try{
    Class<?> type=Class.forName(name);shaderApi=type.getMethod("getInstance").invoke(null);shaderCheck=type.getMethod("isShaderPackInUse");break;
   }catch(ClassNotFoundException ignored){}
   if(shaderCheck==null)throw new ClassNotFoundException("Oculus Iris API");
  }
  return Boolean.TRUE.equals(shaderCheck.invoke(shaderApi));
 }
 private static int phase,age,settle,mode,frames;
 private static long previous,submitted,startDraws,startUploads,mainQuads,shadowQuads,mainNs,shadowNs,startCacheHits,startCacheMisses;
 static boolean profiling(){return ENABLED;}
 static void renderTime(boolean shadow,long nanos){if(ENABLED){if(shadow)shadowNs+=nanos;else mainNs+=nanos;}}
 static void drawn(UUID id,String section){if(ENABLED&&id!=null)SEEN.computeIfAbsent(id,k->new HashSet<>()).add(section);}
 static void submitted(long count,boolean shadow){if(ENABLED){submitted+=count;if(shadow)shadowQuads+=count;else mainQuads+=count;}}
 private static void nextMode(){LeviathanShaderPass.benchmarkOptimization(false);LeviathanStaticGeometryCache.benchmarkEnabled(candidate);for(UUID id:SEEN.keySet())LeviathanMeshRenderer.setInspection(id,MODES[mode]);frames=0;previous=0;INTERVAL.clear();QUADS.clear();MAIN_QUADS.clear();SHADOW_QUADS.clear();MAIN_NS.clear();SHADOW_NS.clear();startDraws=LeviathanGpuCache.draws();startUploads=LeviathanGpuCache.uploads();startCacheHits=LeviathanStaticGeometryCache.hits();startCacheMisses=LeviathanStaticGeometryCache.misses();}
 private static double percentile(List<Long> list,double p){var sorted=list.stream().sorted().toList();return sorted.get((int)Math.ceil(p*sorted.size())-1);}
 @SubscribeEvent public static void frame(TickEvent.RenderTickEvent event){
  if(!ENABLED||event.phase!=TickEvent.Phase.END)return;
  long count=submitted,mq=mainQuads,sq=shadowQuads,mn=mainNs,sn=shadowNs;submitted=mainQuads=shadowQuads=mainNs=shadowNs=0;
  if(phase!=2)return;
  long now=System.nanoTime();long elapsed=previous==0?0:now-previous;previous=now;
  if(++frames<=WARMUP)return;
  if(elapsed>0){INTERVAL.add(elapsed);QUADS.add(count);MAIN_QUADS.add(mq);SHADOW_QUADS.add(sq);MAIN_NS.add(mn);SHADOW_NS.add(sn);}
  if(INTERVAL.size()<SAMPLES)return;
  double p50=percentile(INTERVAL,.50)/1e6,p95=percentile(INTERVAL,.95)/1e6,p99=percentile(INTERVAL,.99)/1e6;
  double avg=INTERVAL.stream().mapToLong(Long::longValue).average().orElseThrow()/1e6;
  if(EXPECTED>0&&percentile(QUADS,.50)==0){LOG.error("IED_LEVIATHAN_BENCH_FAIL: no geometry submitted");phase=9;Minecraft.getInstance().stop();return;}
  if(EXPECTED>0&&!SHADERS&&(!LeviathanGpuCache.enabled()||LeviathanGpuCache.draws()==startDraws)){LOG.error("IED_LEVIATHAN_BENCH_FAIL: accelerated backend inactive");phase=9;Minecraft.getInstance().stop();return;}
  if(REQUIRE_MODS)try{
   if(shaderActive()!=SHADERS||SHADERS&&LeviathanGpuCache.enabled())throw new IllegalStateException("unexpected active shader or backend");
  }catch(Exception ex){LOG.error("IED_LEVIATHAN_BENCH_FAIL: shader state changed",ex);phase=9;Minecraft.getInstance().stop();return;}
  var mc=Minecraft.getInstance();
  String label=mode==0?"closed":mode==3?"all_synthetic_1500rpm":MODES[mode];
  String variant=candidate?"optimized":"reference";
  net.minecraft.client.Screenshot.grab(mc.gameDirectory,"leviathan-"+variant+"-"+label+".png",mc.getMainRenderTarget(),msg->LOG.info("Shader evidence: {}",msg.getString()));
  LOG.info("IED_LEVIATHAN_SHADER_MODE: active={} accelerated={} machines={} mode={}",SHADERS,LeviathanGpuCache.enabled(),EXPECTED,label);
  LOG.info("IED_LEVIATHAN_GPU_BENCH: machines={} mode={} draws={} uploads={}",EXPECTED,MODES[mode],LeviathanGpuCache.draws()-startDraws,LeviathanGpuCache.uploads()-startUploads);
  LOG.info("IED_LEVIATHAN_BENCH: machines={} view={} samples={} avg_ms={} p50_ms={} p95_ms={} p99_ms={} quads_p50={}",EXPECTED,mode==0?"closed":mode==3?"all_synthetic_1500rpm":MODES[mode],INTERVAL.size(),avg,p50,p95,p99,percentile(QUADS,.50));
  LOG.info("IED_LEVIATHAN_PAIRED: variant={} machines={} shaders={} view={} p50_ms={} p95_ms={} p99_ms={} main_quads={} shadow_quads={} main_cpu_ms={} shadow_cpu_ms={}",variant,EXPECTED,SHADERS,label,p50,p95,p99,percentile(MAIN_QUADS,.50),percentile(SHADOW_QUADS,.50),percentile(MAIN_NS,.50)/1e6,percentile(SHADOW_NS,.50)/1e6);
  LOG.info("IED_LEVIATHAN_STATIC_CACHE: variant={} hits={} misses={}",variant,LeviathanStaticGeometryCache.hits()-startCacheHits,LeviathanStaticGeometryCache.misses()-startCacheMisses);
  if(candidate&&EXPECTED>0&&SHADERS&&LeviathanStaticGeometryCache.hits()==startCacheHits){LOG.error("IED_LEVIATHAN_BENCH_FAIL: static cache unused");phase=9;mc.stop();return;}
  // Counterbalance pair ordering by mode to reduce thermal/cache drift.
  if(EXPECTED>0&&SHADERS&&candidate==(mode%2==1)){candidate=!candidate;nextMode();return;}
  if(++mode<(EXPECTED==0?1:MODES.length)){candidate=EXPECTED>0&&SHADERS&&mode%2==1;nextMode();return;}
  LOG.info("IED_LEVIATHAN_BENCH_PASS: machines={}",EXPECTED);phase=9;Minecraft.getInstance().stop();
 }
 @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
  if(!ENABLED||event.phase!=TickEvent.Phase.END||phase==9)return;
  var mc=Minecraft.getInstance();
  if(++age>12000||mc.screen instanceof DisconnectedScreen){LOG.error("IED_LEVIATHAN_BENCH_FAIL: timeout/disconnect owners={}",SEEN);phase=9;mc.stop();return;}
  if(phase==0){if(mc.getOverlay()!=null||mc.screen==null||++settle<40)return;ConnectScreen.startConnecting(new TitleScreen(),mc,ServerAddress.parseString("127.0.0.1:25571"),new ServerData("Leviathan benchmark","127.0.0.1:25571",false),false);phase=1;settle=0;return;}
  if(mc.level==null||mc.player==null)return;
  mc.getToasts().clear();
  if(REQUIRE_MODS&&!shaderVerified){
   try{
    var mods=net.minecraftforge.fml.ModList.get();
    if(!mods.isLoaded("oculus")||!mods.isLoaded("embeddium"))throw new IllegalStateException("missing Oculus or Embeddium");
    if(shaderActive()!=SHADERS)throw new IllegalStateException("Oculus actual shader state differs from requested "+SHADERS);
    shaderVerified=true;
    LOG.info("IED_SHADER_STATE_PASS: active={} oculus={} embeddium={}",SHADERS,mods.getModContainerById("oculus").orElseThrow().getModInfo().getVersion(),mods.getModContainerById("embeddium").orElseThrow().getModInfo().getVersion());
   }catch(Exception ex){LOG.error("IED_LEVIATHAN_BENCH_FAIL: shader validation",ex);phase=9;mc.stop();return;}
  }
  if(phase==1&&SEEN.size()==EXPECTED&&SEEN.values().stream().allMatch(s->s.size()==9)&&++settle>=100){phase=2;nextMode();}
 }
}
