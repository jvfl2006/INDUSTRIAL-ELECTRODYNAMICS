package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A distinct physical envelope backed by the ordinary programmable source model. */
final class NativeWideSourceBlock extends NativeProgrammableSourceBlock {
    NativeWideSourceBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LargeEquipmentAssembly.LARGE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LargeEquipmentAssembly.LARGE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return LargeEquipmentAssembly.placement(context, super.getStateForPlacement(context), LargeEquipmentLayout.WIDE_SOURCE);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity actor, ItemStack stack) {
        super.setPlacedBy(level, pos, state, actor, stack);
        LargeEquipmentAssembly.place(level, pos, state);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        LargeEquipmentAssembly.remove(level, pos, state, next);
        super.onRemove(state, level, pos, next, moved);
    }

    @Override
    public BlockPos nativeTerminalCell(BlockPos master, BlockState state, int index) {
        var layout = LargeEquipmentAssembly.layout(state);
        return layout == null ? master : layout.cell(master, LargeEquipmentAssembly.facing(state), layout.portCell(index));
    }

    @Override
    public IedTerminalBox nativeTerminal(BlockState state, int index) {
        var layout = LargeEquipmentAssembly.layout(state);
        return layout == null ? super.nativeTerminal(state, index) : layout.terminal(index, LargeEquipmentAssembly.facing(state));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        var layout = LargeEquipmentAssembly.layout(state);
        return layout == null ? super.getShape(state, level, pos, context) : layout.shape(0, LargeEquipmentAssembly.facing(state));
    }

    @Override
    public PushReaction getPistonPushReaction(BlockState state) {
        return state.getValue(LargeEquipmentAssembly.LARGE) ? PushReaction.BLOCK : super.getPistonPushReaction(state);
    }
}
