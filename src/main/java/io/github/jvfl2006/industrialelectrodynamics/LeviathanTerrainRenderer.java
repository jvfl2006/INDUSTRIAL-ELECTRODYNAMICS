package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import java.util.concurrent.*;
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
 private static final Set<BlockPos> dirty=new LinkedHashSet<>();
 private static final Map<BlockPos,Request> requests=new LinkedHashMap<>();
 private static final Map<BlockPos,Long> stableSince=new HashMap<>();
 private record Request(UUID owner,String key,List<Group> source,int turns,boolean ground,BlockPos aligned,Cell offset,TextureAtlasSprite sprite){}
 private record Work(BlockPos pos,Request request,CompletableFuture<Entry> result){}
 private static Work work;
 private static final ExecutorService WORKER=Executors.newSingleThreadExecutor(r->{var t=new Thread(r,"IED-Leviathan-mesh");t.setDaemon(true);t.setPriority(Thread.NORM_PRIORITY-1);return t;});
 private static boolean changed;
 private static long builds,invalidations;
 static long builds(){return builds;}
 static long invalidations(){return invalidations;}
 static int queued(){return requests.size()+(work==null?0:1)+dirty.size();}
 private static final Map<BlockPos,Long> retry=new HashMap<>();
 private static final java.util.concurrent.atomic.LongAdder terrainQueries=new java.util.concurrent.atomic.LongAdder();
 static long terrainQueries(){return terrainQueries.sum();}
 static int activeSections(){return entries.size();}
 private static ClientLevel level;
 // Prefer the native chunk VBO path on shader clients; explicit property overrides.
 private static boolean enabled=initialEnabled();
 private static boolean initialEnabled(){
  String override=System.getProperty("ied.leviathan.terrainRenderer");
  if(override!=null)return Boolean.parseBoolean(override);
  return net.minecraftforge.fml.ModList.get().isLoaded("oculus")||net.minecraftforge.fml.ModList.get().isLoaded("iris");
 }
 private static boolean wrapped;
 private LeviathanTerrainRenderer(){}
 static boolean enabled(){return enabled;}
 static void toggle(){enabled=!enabled;clear();}
 static void clear(){
  for(var e:entries.values())dirty.addAll(e.hosts.keySet());
  entries.clear();retry.clear();requests.clear();stableSince.clear();changed=true;publish();
 }
 private static void world(){
  var current=Minecraft.getInstance().level;
  if(level!=current){
   LeviathanGpuCache.clear();LeviathanOculusCache.clear();
   entries.clear();dirty.clear();retry.clear();requests.clear();stableSince.clear();changed=false;level=current;snapshot=new Snapshot(level,Map.of());
  }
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
  requests.remove(p);stableSince.remove(p);retry.remove(p);
  var old=entries.remove(p);if(old!=null){dirty.addAll(old.hosts.keySet());changed=true;}
 }
 static void clearOwner(UUID owner){for(var p:List.copyOf(entries.keySet()))if(entries.get(p).owner.equals(owner))remove(p);requests.entrySet().removeIf(e->e.getValue().owner.equals(owner));}
 /** Returns null for original BER or a filtered immutable group list for the candidate. */
 static List<Group> remaining(LeviathanPartEntity e,String key,List<Group> source,boolean closed){
  world();var pos=e.getBlockPos();var previous=entries.get(pos);
  if(!enabled||!wrapped||!closed||level==null||e.visualOwner()==null){remove(pos);return null;}
  if(previous!=null&&!previous.owner.equals(e.visualOwner())){remove(pos);previous=null;}
  if(previous!=null&&previous.mesh.equals(key)){requests.remove(pos);stableSince.remove(pos);return previous.remaining;}
  long now=level.getGameTime();
  if(retry.getOrDefault(pos,Long.MIN_VALUE)>now)return previous==null?null:previous.remaining;
  var existing=requests.get(pos);
  if(existing!=null&&existing.owner.equals(e.visualOwner())&&existing.key.equals(key))return previous==null?null:previous.remaining;
  if(requests.size()>=64&&!requests.containsKey(pos))return previous==null?null:previous.remaining;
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
  var sprite=Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(SPRITE);
  if(!sprite.contents().name().equals(SPRITE))return previous==null?null:previous.remaining;
  var req=new Request(e.visualOwner(),key,source,turns,ground,aligned,offset,sprite);
  requests.put(pos.immutable(),req);stableSince.put(pos.immutable(),now);
  return previous==null?null:previous.remaining;
 }
 // Pure CPU preparation: no Level, Minecraft, GL calls, or client world reads.
 private static Entry prepare(Request r){
   var plan=LeviathanSectionMeshPlan.build(r.source,r.turns,r.ground,r.offset);
   var hosts=new HashMap<BlockPos,List<BakedQuad>>();
   for(var h:plan.hosts().entrySet()){
    var cell=h.getKey();var p=r.aligned.offset(cell.x(),cell.y(),cell.z());
    var quads=new ArrayList<BakedQuad>(h.getValue().size());
    for(var face:h.getValue())quads.add(bake(face.quad(),r.sprite));
    hosts.put(p,List.copyOf(quads));
   }
   var remaining=new ArrayList<Group>();
   for(var g:r.source){
    var a=g.data();int count=0;
    for(int i=0;i<a.length/15;i++)if(plan.fallback().contains(new Face(g.name(),g.material(),i)))count++;
    if(count==0)continue;if(count==a.length/15){remaining.add(g);continue;}
    float[] result=new float[count*15];int k=0;
    for(int i=0;i<a.length/15;i++)if(plan.fallback().contains(new Face(g.name(),g.material(),i))){System.arraycopy(a,i*15,result,k,15);k+=15;}
    remaining.add(new Group(g.name(),g.material(),result));
   }
   return new Entry(r.owner,r.key,Map.copyOf(hosts),List.copyOf(remaining),plan.baked());
 }
 private static boolean valid(BlockPos pos,UUID owner){
  return level.hasChunkAt(pos)&&level.getBlockEntity(pos) instanceof LeviathanPartEntity e&&e.visualFormed()&&owner.equals(e.visualOwner())&&!e.visualMaintenance()&&LeviathanMeshRenderer.inspection(owner).isEmpty();
 }
 private static void process(){
  long now=level.getGameTime();
  if(work!=null&&work.result.isDone()){
   var done=work;work=null;
   if(requests.get(done.pos)==done.request){
    requests.remove(done.pos);stableSince.remove(done.pos);
    try{
     var entry=done.result.join();
     if(enabled&&valid(done.pos,entry.owner)&&!entry.hosts.isEmpty()&&entry.hosts.keySet().stream().allMatch(LeviathanTerrainRenderer::host)){
      var old=entries.put(done.pos,entry);if(old!=null)dirty.addAll(old.hosts.keySet());
      dirty.addAll(entry.hosts.keySet());changed=true;builds++;
      LOG.info("IED_LEVIATHAN_TERRAIN_SECTION: {} moved={} hosts={} builds={}",entry.mesh,entry.moved,entry.hosts.size(),builds);
     }else retry.put(done.pos,now+200);
    }catch(RuntimeException ex){retry.put(done.pos,now+200);LOG.warn("IED terrain preparation failed; retained original/previous geometry",ex);}
   }
  }
  if(work==null&&dirty.isEmpty()&&enabled){
   for(var pending:requests.entrySet()){
    var pos=pending.getKey();var r=pending.getValue();
    if(!valid(pos,r.owner)||now-stableSince.getOrDefault(pos,now)<20)continue;
    work=new Work(pos,r,CompletableFuture.supplyAsync(()->prepare(r),WORKER));break;
   }
  }
 }
 @Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
 public static final class Events{
  @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
   if(event.phase!=TickEvent.Phase.END)return;world();if(level==null)return;
   for(var p:List.copyOf(entries.keySet()))if(!valid(p,entries.get(p).owner))remove(p);
   for(var p:List.copyOf(requests.keySet()))if(!valid(p,requests.get(p).owner)){requests.remove(p);stableSince.remove(p);}
   if(level.getGameTime()%100==0)retry.entrySet().removeIf(r->r.getValue()<level.getGameTime());
   process();
   if(changed){publish();changed=false;}
   // Limit invalidation to two distinct chunk sections per tick.
   Set<Cell> sections=new LinkedHashSet<>();
   for(var it=dirty.iterator();it.hasNext();){
    var p=it.next();var sec=new Cell(Math.floorDiv(p.getX(),16),Math.floorDiv(p.getY(),16),Math.floorDiv(p.getZ(),16));
    if(!sections.contains(sec)&&sections.size()>=2)continue;
    sections.add(sec);
    if(level.hasChunkAt(p)){var be=level.getBlockEntity(p);if(be!=null)be.requestModelDataUpdate();}
    it.remove();
   }
   for(var sec:sections){Minecraft.getInstance().levelRenderer.setSectionDirtyWithNeighbors(sec.x(),sec.y(),sec.z());invalidations++;}
  }
 }
}
