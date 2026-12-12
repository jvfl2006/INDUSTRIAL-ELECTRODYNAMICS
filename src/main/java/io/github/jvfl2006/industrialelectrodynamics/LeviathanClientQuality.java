package io.github.jvfl2006.industrialelectrodynamics;
import java.nio.file.*;
import net.minecraftforge.fml.loading.FMLPaths;
/** Client-only preference. A JVM override takes precedence for reproducible benchmarks. */
final class LeviathanClientQuality {
 private static final String OVERRIDE=System.getProperty("ied.leviathan.renderQuality");
 private static LeviathanRenderPolicy.Quality current=load();
 private static Path path(){return FMLPaths.CONFIGDIR.get().resolve("ied-leviathan-quality.txt");}
 private static LeviathanRenderPolicy.Quality load(){
  if(OVERRIDE!=null)return LeviathanRenderPolicy.parse(OVERRIDE);
  try{return LeviathanRenderPolicy.parse(Files.readString(path()));}
  catch(java.io.IOException|RuntimeException ignored){return LeviathanRenderPolicy.Quality.BALANCED;}
 }
 static LeviathanRenderPolicy.Quality get(){return current;}
 static boolean locked(){return OVERRIDE!=null;}
 static void cycle(){
  if(locked())return;
  var values=LeviathanRenderPolicy.Quality.values();
  current=values[(current.ordinal()+1)%values.length];
  try{Files.createDirectories(path().getParent());Files.writeString(path(),current.name());}
  catch(java.io.IOException|RuntimeException e){com.mojang.logging.LogUtils.getLogger().warn("Unable to persist Leviathan graphics preference",e);}
 }
}
