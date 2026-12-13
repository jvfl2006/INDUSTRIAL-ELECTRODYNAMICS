package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ChunkRenderTypeSet;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.*;
import static io.github.jvfl2006.industrialelectrodynamics.LeviathanChunkGeometry.*;
import static io.github.jvfl2006.industrialelectrodynamics.LeviathanChunkMeshPlan.*;

/** Experimental terrain backend. All mutable state belongs to the client thread;
 * chunk workers see only immutable published ModelData and baked quads.
 * The original renderer remains available with the UI toggle. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class LeviathanTerrainRenderer {
 private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
 private static final ResourceLocation SPRITE=new ResourceLocation(IndustrialElectrodynamics.MOD_ID,"block/leviathan_terrain_atlas");
 private static final ModelProperty<List<BakedQuad>> QUADS=new ModelProperty<>();
 private static final ChunkRenderTypeSet TYPES=ChunkRenderTypeSet.of(RenderType.cutout());
 private record Entry(UUID owner,String mesh,Map<BlockPos,List<BakedQuad>> hosts,List<Group> remaining,int moved){}
 private record Snapshot(ClientLevel level,Map<BlockPos,ModelData> data){}
 private static volatile Snapshot snapshot=new Snapshot(null,Map.of());
 private static final Map<BlockPos,Entry> entries=new HashMap<>();
 private static final Set<BlockPos> dirty=new HashSet<>();
 private static final Map<BlockPos,Long> retry=new HashMap<>();
 private static final java.util.concurrent.atomic.LongAdder terrainQueries=new java.util.concurrent.atomic.LongAdder();
 static long terrainQueries(){return terrainQueries.sum();}
 static int activeSections(){return entries.size();}
 private static ClientLevel level;
 private static boolean enabled=Boolean.getBoolean("ied.leviathan.terrainRenderer");
 private static boolean wrapped;
 private LeviathanTerrainRenderer(){}
 static boolean enabled(){return enabled;}
 static void toggle(){enabled=!enabled;clear();}
 static void clear(){
  for(var e:entries.values())dirty.addAll(e.hosts.keySet());
  entries.clear();retry.clear();publish();
 }
 private static void world(){
  var current=Minecraft.getInstance().level;
  if(level!=current){entries.clear();dirty.clear();retry.clear();level=current;snapshot=new Snapshot(level,Map.of());}
 }
 @SubscribeEvent public static void models(ModelEvent.ModifyBakingResult event){
  int count=0;
  for(var e:event.getModels().entrySet()){
   if(e.getKey() instanceof ModelResourceLocation id&&id.getNamespace().equals(IndustrialElectrodynamics.MOD_ID)&&
      (id.getPath().equals("leviathan_proxy")||id.getPath().startsWith("leviathan_")&&id.getVariant().contains("formed=true"))){
    e.setValue(new TerrainModel(e.getValue()));count++;
   }
  }
  wrapped=count>0;LeviathanTerrainData.provider=LeviathanTerrainRenderer::data;
  LOG.info("IED_LEVIATHAN_TERRAIN_MODELS: wrapped={}",count);
 }
 private static ModelData data(BlockEntity e){
  var s=snapshot;return e.getLevel()==s.level?s.data.getOrDefault(e.getBlockPos(),ModelData.EMPTY):ModelData.EMPTY;
 }
 private static final class TerrainModel extends BakedModelWrapper<BakedModel>{
  TerrainModel(BakedModel original){super(original);}
  @Override public ModelData getModelData(BlockAndTintGetter world,BlockPos pos,BlockState state,ModelData data){
   var found=snapshot.data.get(pos);return found!=null?found:super.getModelData(world,pos,state,data);
  }
  @Override public List<BakedQuad> getQuads(BlockState state,Direction side,RandomSource rand,ModelData data,RenderType type){
   var q=data.get(QUADS);
   if(q==null)return super.getQuads(state,side,rand,data,type);
   if(side==null&&(type==null||type==RenderType.cutout())){terrainQueries.increment();return q;}
   return List.of();
  }
  @Override public ChunkRenderTypeSet getRenderTypes(BlockState state,RandomSource rand,ModelData data){
   return data.has(QUADS)?TYPES:super.getRenderTypes(state,rand,data);
  }
  @Override public boolean useAmbientOcclusion(){return false;}
 }
 private static int normal(double n){return ((int)Math.round(Math.max(-1,Math.min(1,n))*127))&255;}
 private static BakedQuad bake(LeviathanSectionMeshPlan.Quad q,TextureAtlasSprite sprite){
  int[] data=new int[32];int tile=q.material();
  double u0=(tile%8*64+1.5)/512,u1=(tile%8*64+62.5)/512,v0=(tile/8*64+1.5)/256,v1=(tile/8*64+62.5)/256;
  var verts=List.of(q.a(),q.b(),q.c(),q.d());int packed=normal(q.nx())|normal(q.ny())<<8|normal(q.nz())<<16;
  for(int i=0;i<4;i++){
   var v=verts.get(i);int k=i*8;
   data[k]=Float.floatToRawIntBits((float)v.x());data[k+1]=Float.floatToRawIntBits((float)v.y());data[k+2]=Float.floatToRawIntBits((float)v.z());
   data[k+3]=-1;data[k+4]=Float.floatToRawIntBits(sprite.getU((u0+(u1-u0)*v.u())*16));
   data[k+5]=Float.floatToRawIntBits(sprite.getV((v0+(v1-v0)*v.v())*16));data[k+6]=0;data[k+7]=packed;
  }
  return new BakedQuad(data,-1,Direction.getNearest(q.nx(),q.ny(),q.nz()),sprite,false);
 }
 private static boolean host(BlockPos p){
  if(level==null||!level.hasChunkAt(p))return false;
  var state=level.getBlockState(p);var block=state.getBlock();
  return (block instanceof LeviathanProxyBlock||block instanceof LeviathanPartBlock&&state.getValue(LeviathanPartBlock.FORMED))&&level.getBlockEntity(p)!=null;
 }
 private static void publish(){
  var combined=new HashMap<BlockPos,List<BakedQuad>>();
  for(var e:entries.values())for(var h:e.hosts.entrySet())combined.computeIfAbsent(h.getKey(),k->new ArrayList<>()).addAll(h.getValue());
  var data=new HashMap<BlockPos,ModelData>();
  combined.forEach((p,q)->data.put(p,ModelData.builder().with(QUADS,List.copyOf(q)).build()));
  snapshot=new Snapshot(level,Map.copyOf(data));
 }
 private static void remove(BlockPos p){
  var old=entries.remove(p);if(old!=null){dirty.addAll(old.hosts.keySet());publish();}
 }
 /** Returns null for original BER or a filtered immutable group list for the candidate. */
 static List<Group> remaining(LeviathanPartEntity e,String key,List<Group> source,boolean closed){
  world();var pos=e.getBlockPos();var previous=entries.get(pos);
  if(!enabled||!wrapped||!closed||level==null||e.visualOwner()==null){remove(pos);return null;}
  if(previous!=null&&previous.owner.equals(e.visualOwner())&&previous.mesh.equals(key))return previous.remaining;
  if(previous!=null)remove(pos);
  long now=level.getGameTime();if(retry.getOrDefault(pos,Long.MIN_VALUE)>now)return null;
  retry.put(pos.immutable(),now+20);
  // The rotation of a block cell differs by one from the rotation of a vertex.
  int turns=switch(e.facing()){case EAST->0;case SOUTH->1;case WEST->2;default->3;};
  var anchor=new LeviathanBlueprint.Cell(e.visualAnchorX(),5,5).rotated(turns);
  var base=pos.offset(-anchor.x(),-anchor.y(),-anchor.z());
  var groundOrigin=LeviathanBlueprint.origin(turns,true);
  boolean ground=base.offset(groundOrigin.x(),groundOrigin.y(),groundOrigin.z()).equals(e.visualOwnerPosition());
  var legacyOrigin=LeviathanBlueprint.origin(turns,false);
  if(!ground&&!base.offset(legacyOrigin.x(),legacyOrigin.y(),legacyOrigin.z()).equals(e.visualOwnerPosition()))return null;
  var aligned=new BlockPos(Math.floorDiv(base.getX(),16)*16,Math.floorDiv(base.getY(),16)*16,Math.floorDiv(base.getZ(),16)*16);
  var offset=new Cell(base.getX()-aligned.getX(),base.getY()-aligned.getY(),base.getZ()-aligned.getZ());
  try{
   var plan=LeviathanSectionMeshPlan.build(source,turns,ground,offset);
   var sprite=Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(SPRITE);
   if(!sprite.contents().name().equals(SPRITE))return null;
   var hosts=new HashMap<BlockPos,List<BakedQuad>>();
   for(var h:plan.hosts().entrySet()){
    var cell=h.getKey();var p=aligned.offset(cell.x(),cell.y(),cell.z());
    if(!host(p))return null; // do not suppress any source if any terrain host is missing
    var quads=new ArrayList<BakedQuad>();
    for(var face:h.getValue())quads.add(bake(face.quad(),sprite));
    hosts.put(p,List.copyOf(quads));
   }
   if(hosts.isEmpty())return null;
   var remaining=new ArrayList<Group>();
   for(var g:source){
    var a=g.data();int count=0;
    for(int i=0;i<a.length/15;i++)if(plan.fallback().contains(new Face(g.name(),g.material(),i)))count++;
    if(count==0)continue;if(count==a.length/15){remaining.add(g);continue;}
    float[] result=new float[count*15];int k=0;
    for(int i=0;i<a.length/15;i++)if(plan.fallback().contains(new Face(g.name(),g.material(),i))){System.arraycopy(a,i*15,result,k,15);k+=15;}
    remaining.add(new Group(g.name(),g.material(),result));
   }
   var entry=new Entry(e.visualOwner(),key,Map.copyOf(hosts),List.copyOf(remaining),plan.baked());
   entries.put(pos.immutable(),entry);retry.remove(pos);dirty.addAll(hosts.keySet());publish();
   LOG.info("IED_LEVIATHAN_TERRAIN_SECTION: {} source={} moved={} emitted={} hosts={}",key,source.stream().mapToInt(g->g.data().length/15).sum(),plan.baked(),plan.emitted(),hosts.size());
   return entry.remaining;
  }catch(RuntimeException ex){LOG.error("IED Leviathan terrain staging failed; using original renderer",ex);return null;}
 }
 @Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
 public static final class Events{
  @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
   if(event.phase!=TickEvent.Phase.END)return;world();if(level==null)return;
   // Remove stale entries on destruction, world/chunk unload or opening even if offscreen.
   for(var p:List.copyOf(entries.keySet())){
    var entry=entries.get(p);
    if(!level.hasChunkAt(p)||!(level.getBlockEntity(p) instanceof LeviathanPartEntity e)||!e.visualFormed()||!entry.owner.equals(e.visualOwner())||e.visualMaintenance()||!LeviathanMeshRenderer.inspection(entry.owner).isEmpty())remove(p);
   }
   if(level.getGameTime()%100==0)retry.entrySet().removeIf(r->r.getValue()<level.getGameTime());
   if(dirty.isEmpty())return;
   Set<Cell> sections=new HashSet<>();
   for(var p:dirty){
    if(level.hasChunkAt(p)){var be=level.getBlockEntity(p);if(be!=null)be.requestModelDataUpdate();}
    sections.add(new Cell(Math.floorDiv(p.getX(),16),Math.floorDiv(p.getY(),16),Math.floorDiv(p.getZ(),16)));
   }
   dirty.clear();for(var s:sections)Minecraft.getInstance().levelRenderer.setSectionDirtyWithNeighbors(s.x(),s.y(),s.z());
  }
 }
}
