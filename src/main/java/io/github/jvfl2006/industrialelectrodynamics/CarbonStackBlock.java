package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.item.context.BlockPlaceContext;
/** Visual top flag; stack length is still solved from the same registered blocks. */
final class CarbonStackBlock extends Block {
    static final BooleanProperty TOP=BooleanProperty.create("top");
    CarbonStackBlock(Properties p){super(p);registerDefaultState(defaultBlockState().setValue(TOP,true));}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(TOP);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext c){return defaultBlockState().setValue(TOP,!c.getLevel().getBlockState(c.getClickedPos().above()).is(this));}
    @Override public BlockState updateShape(BlockState state,Direction direction,BlockState neighbor,LevelAccessor level,BlockPos pos,BlockPos other){
        return direction==Direction.UP?state.setValue(TOP,!neighbor.is(this)):state;
    }
}
