package io.github.jvfl2006.industrialelectrodynamics.mechanics;
import io.github.jvfl2006.industrialelectrodynamics.base.IedEntityBlock;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import java.util.function.Supplier;

/** Axis-aligned modular transmission. FACING marks the declared output end. */
public final class MechanicalMachineBlock extends Block implements IedEntityBlock<MechanicalMachineEntity> {
    public enum Kind { SHAFT, GEARBOX, DRIVE, BRAKE, DISCONNECTED_PORT, GOVERNOR }
    public static final DirectionProperty FACING=BlockStateProperties.FACING;
    public final Kind kind;
    private final Supplier<BlockEntityType<? extends MechanicalMachineEntity>> type;
    public MechanicalMachineBlock(Properties p,Kind kind,Supplier<BlockEntityType<? extends MechanicalMachineEntity>> type){
        super(p);this.kind=kind;this.type=type;registerDefaultState(defaultBlockState().setValue(FACING,Direction.NORTH));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACING);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext c){
        return defaultBlockState().setValue(FACING,c.getClickedFace());
    }
    @Override public BlockState rotate(BlockState s,Rotation r){return s.setValue(FACING,r.rotate(s.getValue(FACING)));}
    @Override public BlockState mirror(BlockState s,Mirror m){return rotate(s,m.getRotation(s.getValue(FACING)));}
    @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){
        if(kind!=Kind.SHAFT)return Shapes.block();
        return switch(s.getValue(FACING).getAxis()){
            case X->box(0,5,5,16,11,11);case Y->box(5,0,5,11,16,11);case Z->box(5,5,0,11,11,16);
        };
    }
    @Override public Class<MechanicalMachineEntity> getBlockEntityClass(){return MechanicalMachineEntity.class;}
    @Override public BlockEntityType<? extends MechanicalMachineEntity> getBlockEntityType(){return type.get();}
    @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand hand,BlockHitResult hit){
        if(!player.getItemInHand(hand).isEmpty())return InteractionResult.PASS;
        if(!l.isClientSide&&l.getBlockEntity(p) instanceof MechanicalMachineEntity e){
            if(kind==Kind.GOVERNOR&&player instanceof net.minecraft.server.level.ServerPlayer sp){io.github.jvfl2006.industrialelectrodynamics.LabNetwork.open(sp,p);return InteractionResult.CONSUME;}
            if(player.mayBuild())e.adjust(player.isShiftKeyDown(),player.isCreative());
            player.displayClientMessage(Component.literal(e.report()),true);
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}
