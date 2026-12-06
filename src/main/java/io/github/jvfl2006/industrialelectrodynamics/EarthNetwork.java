package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.EarthPath;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import java.util.*;
/** On-demand local ground reference. No terrain graph, tick scan or chunk loads.
 * Cache lasts one game tick; only queried positions are retained. */
final class EarthNetwork {
 private static TagKey<Block> tag(String n){return TagKey.create(Registries.BLOCK,new ResourceLocation(IndustrialElectrodynamics.MOD_ID,n));}
 private static final TagKey<Block> SOIL=tag("earth_soil"),ROCK=tag("earth_rock"),MOIST=tag("earth_moist");
 private static final Map<ServerLevel,Cache> CACHE=new WeakHashMap<>();
 private static final class Cache {long tick=Long.MIN_VALUE;final Map<BlockPos,Double> values=new HashMap<>(),metal=new HashMap<>();}
 private static double material(ServerLevel l,BlockPos p){
  if(!l.hasChunkAt(p)||p.getY()<l.getMinBuildHeight()||p.getY()>=l.getMaxBuildHeight())return 0;
  var s=l.getBlockState(p);
  if(s.is(MOIST))return .9;
  if(s.is(SOIL))return l.isRainingAt(p.above())?.8:.6;
  if(s.is(ROCK))return .3;
  return 0;
 }
 static double at(ServerLevel l,BlockPos p){
  if(material(l,p)<=0)return 0;
  var cache=CACHE.computeIfAbsent(l,k->new Cache());long now=l.getGameTime();
  if(cache.tick!=now){cache.tick=now;cache.values.clear();cache.metal.clear();}
  var old=cache.values.get(p);if(old!=null)return old;
  double q=EarthPath.quality(n->material(l,p.below(n)),n->{var x=p.below(n);return x.getY()<=l.getMinBuildHeight()+1&&l.hasChunkAt(x)&&l.getBlockState(x).is(Blocks.BEDROCK);},n->{
   int sides=0;for(Direction d:Direction.Plane.HORIZONTAL)if(material(l,p.below(n).relative(d))>0)sides++;return sides>=3;
  });
  if(cache.values.size()<4096)cache.values.put(p.immutable(),q);return q;
 }
 static double metal(ServerLevel l,BlockPos p){
  double best=0;for(Direction d:Direction.values()){
   var q=p.relative(d);double earth=at(l,q);if(earth<=0)continue;
   if(ConductiveStructure.faceContact(l,p,q))best=Math.max(best,earth);
  }return best;
 }
 static double electrodeQuality(ServerLevel l,BlockPos p){
  if(!NativeLoadedWorld.loaded(l,p))return 0;
  if(NativeAuthorityRuntime.durableOwns(l)){
   var data=NativeAuthorityRuntime.durable(l);if(data==null||!data.healthy())return 0;
   var grid=data.grid();var id=grid.deviceAt(p.asLong()).orElse(null);
   if(id==null||!grid.deviceSpec(id).orElseThrow().type().equals("grid:GROUND"))return 0;
   var electrode=GroundElectrodeState.read(grid.deviceState(id).getCompound("IEDGrid"));return electrode.valid()?electrode.quality():0;
  }
  return l.getBlockEntity(p) instanceof GridEntity g&&g.groundedElectrode()?g.groundQuality():0;
 }
 static double electrodeContact(ServerLevel l,BlockPos metal,BlockPos electrode){
  double quality=electrodeQuality(l,electrode);if(quality<=0)return 0;
  Vec3 terminal;
  if(NativeAuthorityRuntime.durableOwns(l)){var p=NativeWorldConductors.terminal(l,electrode,0);terminal=p==null?null:p.point();}
  else terminal=org.patryk3211.powergrid.electricity.base.IElectric.getTerminalPos(l,electrode,0);
  return terminal!=null&&MetalNetworkBridge.touches(l,metal,terminal)?quality:0;
 }
 static double connectedMetal(ServerLevel l,BlockPos p){
  var c=CACHE.computeIfAbsent(l,k->new Cache());long now=l.getGameTime();
  if(c.tick!=now){c.tick=now;c.values.clear();c.metal.clear();}
  var old=c.metal.get(p);if(old!=null)return old;
  double quality=metal(l,p);var component=ConductiveStructure.component(l,p);
  if(component.complete())for(var cell:component.cells()){
   quality=Math.max(quality,metal(l,cell));
   for(Direction d:Direction.values()){var adjacent=cell.relative(d);if(!l.hasChunkAt(adjacent))continue;var q=LargeEquipmentAssembly.master(l,adjacent);
    quality=Math.max(quality,electrodeContact(l,cell,q));}
  }
  if(c.metal.size()<4096){c.metal.put(p.immutable(),quality);if(component.complete())for(var q:component.cells())c.metal.put(q,quality);}
  return quality;
 }
 static double feet(ServerLevel l,LivingEntity e){
  if(!e.onGround())return 0;var b=e.getBoundingBox();double y=b.minY-.04,best=0;
  for(double x:new double[]{b.minX+.02,(b.minX+b.maxX)*.5,b.maxX-.02})for(double z:new double[]{b.minZ+.02,(b.minZ+b.maxZ)*.5,b.maxZ-.02})best=Math.max(best,at(l,BlockPos.containing(x,y,z)));
  return best;
 }
}
