package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.*;
final class LargeTowerBlock extends IndustrialPartBlock {
 LargeTowerBlock(Properties p,String id){super(p,id);registerDefaultState(defaultBlockState().setValue(LargeEquipmentAssembly.LARGE,false));}
 @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(LargeEquipmentAssembly.LARGE);}
 @Override public BlockState getStateForPlacement(BlockPlaceContext c){return LargeEquipmentAssembly.placement(c,super.getStateForPlacement(c),LargeEquipmentLayout.of(part));}
 @Override public void setPlacedBy(Level l,BlockPos p,BlockState s,LivingEntity e,ItemStack stack){super.setPlacedBy(l,p,s,e,stack);LargeEquipmentAssembly.place(l,p,s);}
 @Override public void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moving){LargeEquipmentAssembly.remove(l,p,s,next);super.onRemove(s,l,p,next,moving);}
 @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){var k=LargeEquipmentAssembly.layout(s);return k==null?super.getShape(s,l,p,c):k.shape(0,s.getValue(FACING));}
 @Override public PushReaction getPistonPushReaction(BlockState s){return s.getValue(LargeEquipmentAssembly.LARGE)?PushReaction.BLOCK:super.getPistonPushReaction(s);}
}
