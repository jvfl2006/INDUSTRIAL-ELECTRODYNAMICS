package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
final class LargeEquipmentAssembly {
 static final BooleanProperty LARGE=BooleanProperty.create("industrial_large");
 private static final Set<Level> REMOVING=Collections.newSetFromMap(new IdentityHashMap<>());
 private LargeEquipmentAssembly(){}
 static LargeEquipmentLayout layout(BlockState s){
  if(!s.hasProperty(LARGE)||!s.getValue(LARGE))return null;
  if(s.getBlock() instanceof NativeLabDeviceBlock b)return LargeEquipmentLayout.of(b.kind.id);
  if(s.getBlock() instanceof NativeGridBlock g)return LargeEquipmentLayout.of(g.kind);
  if(s.getBlock() instanceof GridBlock g)return LargeEquipmentLayout.of(g.kind);
  if(s.getBlock() instanceof BatteryCaseBlock b)return LargeEquipmentLayout.of(b.kind.id);
  if(s.getBlock() instanceof ResistorBlock r)return LargeEquipmentLayout.of(r.kind.id);
  if(s.getBlock() instanceof LargeTowerBlock p)return LargeEquipmentLayout.of(p.part);return null;
 }
 static Direction facing(BlockState s){return s.getValue(BlockStateProperties.HORIZONTAL_FACING);}
 static BlockPos master(Level l,BlockPos p){
  if(!l.hasChunkAt(p))return p;var s=l.getBlockState(p);
  if(s.getBlock() instanceof IedLargeEquipmentSection part){var q=part.master(p,s);if(l.hasChunkAt(q)&&layout(l.getBlockState(q))==part.layout&&facing(l.getBlockState(q))==facing(s))return q;}
  return p;
 }
 static boolean owns(BlockState s,LargeEquipmentLayout k,Direction f,int i){return s.getBlock() instanceof IedLargeEquipmentSection p&&p.layout==k&&facing(s)==f&&s.getValue(p.cellProperty())==i;}
 static BlockState placement(BlockPlaceContext c,BlockState s,LargeEquipmentLayout k){
  if(s==null||k==null)return s;Level l=c.getLevel();BlockPos p=c.getClickedPos();Direction f=facing(s);
  for(int i=1;i<k.cells();i++){BlockPos q=k.cell(p,f,i);if(l.isOutsideBuildHeight(q)||!l.getWorldBorder().isWithinBounds(q)||!l.hasChunkAt(q)||!l.isEmptyBlock(q))return null;}return s.setValue(LARGE,true);
 }
 static void place(Level l,BlockPos p,BlockState s){
  var k=layout(s);if(k==null||l.isClientSide)return;Direction f=facing(s);
  var section=LabRegistry.LARGE_SECTIONS.get(k);if(k.cells()<=1)return;var part=section.get();
  for(int i=1;i<k.cells();i++){BlockPos q=k.cell(p,f,i);if(!l.isEmptyBlock(q)||!l.setBlock(q,part.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,f).setValue(part.cellProperty(),i),3)){l.destroyBlock(p,true);return;}}
 }
 static void remove(Level l,BlockPos p,BlockState s,BlockState next){
  var k=layout(s);if(k==null||l.isClientSide||s.is(next.getBlock())||!REMOVING.add(l))return;
  try{var f=facing(s);for(int i=1;i<k.cells();i++){BlockPos q=k.cell(p,f,i);if(l.hasChunkAt(q)&&owns(l.getBlockState(q),k,f,i))l.removeBlock(q,false);}}finally{REMOVING.remove(l);}
 }
 static boolean removing(Level l){return REMOVING.contains(l);}
 static boolean nearby(Level l,BlockPos p,double x,double y,double z){
  if(p.distToCenterSqr(x,y,z)<=64)return true;var s=l.getBlockState(p);var k=layout(s);if(k==null)return false;
  for(int i=1;i<k.cells();i++){var q=k.cell(p,facing(s),i);if(l.hasChunkAt(q)&&owns(l.getBlockState(q),k,facing(s),i)&&q.distToCenterSqr(x,y,z)<=64)return true;}return false;
 }
}
