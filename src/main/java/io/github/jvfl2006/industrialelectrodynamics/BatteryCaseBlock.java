package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.shapes.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Closed case, two physically fixed bushings A/B; their electrical polarity is a design choice. */
public final class BatteryCaseBlock extends LabDeviceBlock {
 static final BooleanProperty SEALED=BooleanProperty.create("sealed"), REVERSED=BooleanProperty.create("reversed");
 public BatteryCaseBlock(BlockBehaviour.Properties p,LabKind k){super(p,k);registerDefaultState(defaultBlockState().setValue(LargeEquipmentAssembly.LARGE,false).setValue(SEALED,false).setValue(REVERSED,false));}
 @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(LargeEquipmentAssembly.LARGE,SEALED,REVERSED);}
 @Override public BlockPos nativeTerminalCell(BlockPos master,BlockState s,int i){
  var layout=LargeEquipmentAssembly.layout(s);if(layout==null)return master;
  int cell=layout.portCell(i);if(cell<0)throw new IllegalArgumentException("terminal outside equipment footprint");
  return layout.cell(master,s.getValue(HORIZONTAL_FACING),cell);
 }
 @Override public IedTerminalBox nativeTerminal(BlockState s,int i){var k=LargeEquipmentAssembly.layout(s);return k==null?super.nativeTerminal(s,i):k.batteryTerminal(i,s.getValue(HORIZONTAL_FACING),s.getValue(REVERSED));}
 @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){var k=LargeEquipmentAssembly.layout(s);return k==null?super.getShape(s,l,p,c):k.shape(0,s.getValue(HORIZONTAL_FACING));}
 @Override public BlockState getStateForPlacement(BlockPlaceContext c){return LargeEquipmentAssembly.placement(c,super.getStateForPlacement(c),LargeEquipmentLayout.of(kind.id));}
 @Override public void setPlacedBy(Level l,BlockPos p,BlockState s,LivingEntity e,ItemStack stack){super.setPlacedBy(l,p,s,e,stack);LargeEquipmentAssembly.place(l,p,s);}
 @Override public void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moving){LargeEquipmentAssembly.remove(l,p,s,next);super.onRemove(s,l,p,next,moving);}
 @Override public PushReaction getPistonPushReaction(BlockState s){return PushReaction.BLOCK;}
 @Override public InteractionResult onWrenched(BlockState s,UseOnContext c){return InteractionResult.FAIL;}
 @Override public boolean accepts(ItemStack stack){return LabRegistry.isIndustrialWire(stack)||super.accepts(stack);}
}
