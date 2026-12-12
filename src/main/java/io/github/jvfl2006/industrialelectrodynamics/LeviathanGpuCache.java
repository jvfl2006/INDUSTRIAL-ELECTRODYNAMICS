package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraftforge.fml.ModList;
import java.util.*;
import java.util.function.Consumer;

/** Render-thread-only LRU of immutable entity-format meshes. No ownership by a world or a machine.
 * Light and overlay are draw uniforms: no buffer duplication across differently lit machines.
 * All instances share buffers; only matrices vary with rotor/cover/valve motion. */
final class LeviathanGpuCache {
 private LeviathanGpuCache(){}
 private record Key(String mesh,int batch){}
 private record Entry(VertexBuffer buffer,long bytes){}
 private static final LinkedHashMap<Key,Entry> CACHE=new LinkedHashMap<>(32,.75f,true);
 private static final long MAX_BYTES=96L*1024*1024;
 private static final int MAX_ENTRIES=256;
 private static long bytes,uploads,draws;
 private static BufferBuilder scratch;
 private static boolean failed;
 private static ShaderInstance shader;
 static void installShader(ShaderInstance next){shader=next;failed=false;}
 private static final boolean LEGACY=Boolean.getBoolean("ied.leviathan.legacyRenderer");
 private static java.lang.reflect.Method shaderActive;
 private static Object shaderApi;
 private static boolean shaderProbeFailed;
 private static boolean shaderProbeDone;
 private static boolean shaderPackActive(){
  if(!ModList.get().isLoaded("oculus")&&!ModList.get().isLoaded("iris"))return false;
  if(!shaderProbeDone){
   shaderProbeDone=true;
   for(String name:new String[]{"net.irisshaders.iris.api.v0.IrisApi","net.coderbot.iris.api.v0.IrisApi"})try{
    Class<?> api=Class.forName(name);shaderApi=api.getMethod("getInstance").invoke(null);
    shaderActive=api.getMethod("isShaderPackInUse");break;
   }catch(ReflectiveOperationException|LinkageError ignored){}
   shaderProbeFailed=shaderActive==null;
  }
  if(shaderProbeFailed)return true;
  try{return Boolean.TRUE.equals(shaderActive.invoke(shaderApi));}
  catch(ReflectiveOperationException|RuntimeException ex){shaderProbeFailed=true;return true;}
 }
 static boolean enabled(){return shader!=null&&!LEGACY&&!failed&&!ModList.get().isLoaded("optifine")&&!shaderPackActive();}
 static long uploads(){return uploads;}
 static long draws(){return draws;}
 static void clear(){
  if(!RenderSystem.isOnRenderThread()){RenderSystem.recordRenderCall(LeviathanGpuCache::clear);return;}
  RenderSystem.assertOnRenderThread();
  for(var value:CACHE.values())value.buffer().close();
  CACHE.clear();bytes=0;BufferUploader.reset();
 }
 static void fail(RuntimeException e){
  if(!failed)com.mojang.logging.LogUtils.getLogger().error("IED Leviathan VBO disabled; using compatibility renderer",e);
  failed=true;clear();
 }
 private static Entry get(String mesh,int batch,int quads,Consumer<BufferBuilder> write){
  Key key=new Key(mesh,batch);Entry found=CACHE.get(key);if(found!=null)return found;
  // NEW_ENTITY stores 36 bytes per vertex. Shared sequential indices are not charged per batch.
  long cost=(long)quads*4*DefaultVertexFormat.NEW_ENTITY.getVertexSize();
  while(!CACHE.isEmpty()&&(bytes+cost>MAX_BYTES||CACHE.size()>=MAX_ENTRIES)){
   var it=CACHE.entrySet().iterator();var oldest=it.next().getValue();it.remove();bytes-=oldest.bytes();oldest.buffer().close();
  }
  if(scratch==null)scratch=new BufferBuilder(262144);
  scratch.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.NEW_ENTITY);
  try{write.accept(scratch);}catch(RuntimeException ex){scratch.discard();throw ex;}
  var rendered=scratch.end();
  VertexBuffer buffer=null;
  try{
   BufferUploader.reset();
   buffer=new VertexBuffer(VertexBuffer.Usage.STATIC);buffer.bind();buffer.upload(rendered);
   Entry entry=new Entry(buffer,cost);CACHE.put(key,entry);bytes+=cost;uploads++;return entry;
  }catch(RuntimeException ex){if(buffer!=null)buffer.close();throw ex;}
  finally{VertexBuffer.unbind();BufferUploader.reset();}
 }
 static void draw(String mesh,int batch,int light,int overlay,int quads,PoseStack.Pose pose,Consumer<BufferBuilder> write){
  Entry e=get(mesh,batch,quads,write);
  BufferUploader.reset();
  try{
   if(shader==null)throw new IllegalStateException("missing Leviathan GPU shader");
   var matrix=shader.getUniform("LeviathanPose");var normal=shader.getUniform("LeviathanNormal");
   if(matrix==null||normal==null)throw new IllegalStateException("missing rigid-pose shader uniforms");
   matrix.set(pose.pose());normal.set(pose.normal());
   var packedLight=shader.getUniform("LeviathanLight");var packedOverlay=shader.getUniform("LeviathanOverlay");
   if(packedLight==null||packedOverlay==null)throw new IllegalStateException("missing per-draw illumination uniforms");
   packedLight.set((float)(light&65535),(float)(light>>>16));
   packedOverlay.set((float)(overlay&65535),(float)(overlay>>>16));
   e.buffer().bind();e.buffer().drawWithShader(RenderSystem.getModelViewMatrix(),RenderSystem.getProjectionMatrix(),shader);draws++;
  }finally{VertexBuffer.unbind();BufferUploader.reset();}
 }
}
