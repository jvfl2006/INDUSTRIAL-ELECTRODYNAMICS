package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Occupies actual cabinet volume. No electrical terminal or independent loot. */
final class ConverterCabinetPart extends Block {
    static final DirectionProperty FACING=BlockStateProperties.HORIZONTAL_FACING;
    static final IntegerProperty CELL=IntegerProperty.create("cell",1,3);
    final ConverterKind kind;
    ConverterCabinetPart(Properties p,ConverterKind k){super(p);kind=k;registerDefaultState(defaultBlockState().setValue(FACING,Direction.NORTH).setValue(CELL,1));}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACING,CELL);}
    private BlockPos master(BlockPos p,BlockState s){
        int i=s.getValue(CELL);return p.relative(s.getValue(FACING).getCounterClockWise(),i%kind.width).below(i/kind.width);
    }
    @Override public void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moving){
        if(!s.is(next.getBlock())&&!l.isClientSide){
            var q=master(p,s);if(!NativeAuthorityRuntime.sectionRemoved(l,q,p,s))PersistentGridRuntime.sectionRemoved(l,q,p);if(l.hasChunkAt(q)){
                var m=l.getBlockState(q);
                if(m.getBlock() instanceof ConverterBlock b&&b.kind==kind&&m.getValue(ConverterBlock.HORIZONTAL_FACING)==s.getValue(FACING))l.destroyBlock(q,true);
            }
        }
        super.onRemove(s,l,p,next,moving);
    }
    @Override public net.minecraft.world.level.material.PushReaction getPistonPushReaction(BlockState s){return net.minecraft.world.level.material.PushReaction.BLOCK;}
    @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player pl,InteractionHand h,BlockHitResult hit){
        if(!pl.getItemInHand(h).isEmpty())return InteractionResult.PASS;
        if(!l.isClientSide&&pl instanceof ServerPlayer sp)LabNetwork.open(sp,master(p,s));
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}
