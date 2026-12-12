package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraftforge.fml.ModList;
import java.lang.reflect.Method;

/** Optional shader API; never replaces the shader pack's render pipeline. */
final class LeviathanShaderPass {
 private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
 private static boolean probed;
 private static Object api;
 private static Method shadow;
 private static boolean optimize=!Boolean.getBoolean("ied.leviathan.disableShadowOptimization");
 static boolean optimized(){return optimize;}
 // Fixture runs paired A/B in the same process. No world/physics state is modified.
 static void benchmarkOptimization(boolean enabled){optimize=enabled;}
 static boolean shadow(){
  if(!probed){
   probed=true;
   if(!ModList.get().isLoaded("oculus")&&!ModList.get().isLoaded("iris"))return false;
   for(String name:new String[]{"net.irisshaders.iris.api.v0.IrisApi","net.coderbot.iris.api.v0.IrisApi"})try{
    Class<?> type=Class.forName(name);Object instance=type.getMethod("getInstance").invoke(null);
    Method method=type.getMethod("isRenderingShadowPass");api=instance;shadow=method;break;
   }catch(ReflectiveOperationException|LinkageError ignored){}
   if(shadow==null)LOG.warn("IED Leviathan: shadow-pass API unavailable; preserving original renderer");
  }
  if(shadow==null)return false;
  try{return Boolean.TRUE.equals(shadow.invoke(api));}
  catch(ReflectiveOperationException|RuntimeException ex){shadow=null;LOG.warn("IED Leviathan: shadow-pass probe failed; preserving original renderer",ex);return false;}
 }
 static int lod(int visual,LeviathanRenderPolicy.Quality quality,boolean inspection){
  if(quality==LeviathanRenderPolicy.Quality.HIGH||inspection)return visual;
  // Near shadows keep 24 radial segments, mid-distance 12; never alter the visible mesh.
  return Math.min(4,Math.max(visual,visual==0?1:visual+1));
 }
}
