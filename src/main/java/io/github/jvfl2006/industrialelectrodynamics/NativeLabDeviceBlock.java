package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.base.IedEntityBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
/** Original laboratory geometry, large assembly and properties; no PG block interface. */
class NativeLabDeviceBlock extends IedHorizontalDeviceBlock implements IedEntityBlock<IedDeviceBlockEntity>{
    final LabKind kind;
    NativeLabDeviceBlock(Properties p,LabKind kind){super(p);this.kind=kind;}
    @Override public Class<IedDeviceBlockEntity> getBlockEntityClass(){return IedDeviceBlockEntity.class;}
    @Override public BlockEntityType<? extends IedDeviceBlockEntity> getBlockEntityType(){return LabRegistry.DEVICE_ENTITY.get();}
    @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand hand,BlockHitResult hit){
        if(!player.getItemInHand(hand).isEmpty())return InteractionResult.PASS;
        if(!l.isClientSide&&player instanceof net.minecraft.server.level.ServerPlayer sp)LabNetwork.open(sp,p);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
    abstract static class Large extends NativeLabDeviceBlock{
        Large(Properties p,LabKind kind){super(p,kind);}
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(LargeEquipmentAssembly.LARGE);}
        @Override public BlockPos nativeTerminalCell(BlockPos master,BlockState s,int i){
            var l=LargeEquipmentAssembly.layout(s);if(l==null)return master;int cell=l.portCell(i);if(cell<0)throw new IllegalArgumentException("terminal outside equipment footprint");return l.cell(master,s.getValue(HORIZONTAL_FACING),cell);
        }
        @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){var k=LargeEquipmentAssembly.layout(s);return k==null?super.getShape(s,l,p,c):k.shape(0,s.getValue(HORIZONTAL_FACING));}
        @Override public BlockState getStateForPlacement(BlockPlaceContext c){return LargeEquipmentAssembly.placement(c,super.getStateForPlacement(c),LargeEquipmentLayout.of(kind.id));}
        @Override public void setPlacedBy(Level l,BlockPos p,BlockState s,LivingEntity e,ItemStack stack){super.setPlacedBy(l,p,s,e,stack);LargeEquipmentAssembly.place(l,p,s);}
        @Override public void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moving){LargeEquipmentAssembly.remove(l,p,s,next);super.onRemove(s,l,p,next,moving);}
        @Override public PushReaction getPistonPushReaction(BlockState s){return PushReaction.BLOCK;}
    }
    static final class Resistor extends Large{
        Resistor(Properties p,LabKind k){super(p,k);registerDefaultState(defaultBlockState().setValue(LargeEquipmentAssembly.LARGE,false).setValue(ResistorVisualProperties.HOT,false).setValue(ResistorVisualProperties.FAILED,false));}
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(ResistorVisualProperties.HOT,ResistorVisualProperties.FAILED);}
        @Override public IedTerminalBox nativeTerminal(BlockState s,int i){var l=LargeEquipmentAssembly.layout(s);return l==null?super.nativeTerminal(s,i):l.terminal(i,s.getValue(HORIZONTAL_FACING));}
    }
    static final class BatteryCase extends Large{
        BatteryCase(Properties p,LabKind k){super(p,k);registerDefaultState(defaultBlockState().setValue(LargeEquipmentAssembly.LARGE,false).setValue(BatteryVisualProperties.SEALED,false).setValue(BatteryVisualProperties.REVERSED,false));}
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(BatteryVisualProperties.SEALED,BatteryVisualProperties.REVERSED);}
        @Override public IedTerminalBox nativeTerminal(BlockState s,int i){var l=LargeEquipmentAssembly.layout(s);return l==null?super.nativeTerminal(s,i):l.batteryTerminal(i,s.getValue(HORIZONTAL_FACING),s.getValue(BatteryVisualProperties.REVERSED));}
    }
}
