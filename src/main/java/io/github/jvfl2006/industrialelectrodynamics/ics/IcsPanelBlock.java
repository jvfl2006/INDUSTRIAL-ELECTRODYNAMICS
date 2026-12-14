package io.github.jvfl2006.industrialelectrodynamics.ics;

import io.github.jvfl2006.industrialelectrodynamics.LabNetwork;
import io.github.jvfl2006.industrialelectrodynamics.LabRegistry;
import io.github.jvfl2006.industrialelectrodynamics.base.IedEntityBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.BlockHitResult;

/** Two physical instrument faces sharing one type-safe and persistent ICS endpoint. */
public final class IcsPanelBlock extends Block implements IedEntityBlock<IcsPanelEntity> {
    public enum Form { MONITOR, GAUGE, INDICATOR, NUMITRON, GRAPH, BUTTON, RADIO, MATRIX }
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private final Form form;

    public IcsPanelBlock(Properties props, Form form) {
        super(props);
        this.form = form;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    public Form form() { return form; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }
    @Override public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }
    @Override public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }
    @Override public Class<IcsPanelEntity> getBlockEntityClass() { return IcsPanelEntity.class; }
    @Override public BlockEntityType<IcsPanelEntity> getBlockEntityType() {
        return LabRegistry.ICS_PANEL_ENTITY.get();
    }
    @Override public void setPlacedBy(Level level,BlockPos pos,BlockState state,
                                     net.minecraft.world.entity.LivingEntity placer,
                                     net.minecraft.world.item.ItemStack stack){
        super.setPlacedBy(level,pos,state,placer,stack);
        if(!level.isClientSide&&placer instanceof ServerPlayer player
                &&level.getBlockEntity(pos) instanceof IcsPanelEntity panel)panel.claim(player);
    }
    @Override public boolean isSignalSource(BlockState state){return true;}
    @Override public int getSignal(BlockState state,net.minecraft.world.level.BlockGetter level,
                                   BlockPos pos,Direction side){
        return level.getBlockEntity(pos) instanceof IcsPanelEntity ics?ics.redstoneOutput():0;
    }
    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos,
                                            Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer)
            LabNetwork.open(serverPlayer, pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public void onRemove(BlockState state, Level level, BlockPos pos,
                                   BlockState replacement, boolean moving) {
        if (!state.is(replacement.getBlock())) IedEntityBlock.onRemove(state, level, pos, replacement);
        super.onRemove(state, level, pos, replacement, moving);
    }
}
