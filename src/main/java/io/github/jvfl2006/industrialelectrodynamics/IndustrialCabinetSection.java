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
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;

final class IndustrialCabinetSection extends Block implements IedTerminalProvider {
    static final DirectionProperty FACING=BlockStateProperties.HORIZONTAL_FACING;
    static final IntegerProperty CELL=IntegerProperty.create("cell",1,71);
    final CabinetLayout layout;
    IndustrialCabinetSection(Properties p,CabinetLayout k){super(p);layout=k;registerDefaultState(defaultBlockState().setValue(FACING,Direction.NORTH).setValue(CELL,1));}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACING,CELL);}
    @Override public boolean canSurvive(BlockState s,net.minecraft.world.level.LevelReader l,BlockPos p){
        int i=s.getValue(CELL);if(i>=layout.cells())return false;
        var q=master(p,s);return CabinetAssembly.layout(l.getBlockState(q))==layout&&l.getBlockState(q).getValue(FACING)==s.getValue(FACING);
    }
    @Override public void onPlace(BlockState s,Level l,BlockPos p,BlockState old,boolean moving){
        super.onPlace(s,l,p,old,moving);if(!l.isClientSide)l.scheduleTick(p,this,40);
    }
    @Override public void tick(BlockState s,net.minecraft.server.level.ServerLevel l,BlockPos p,net.minecraft.util.RandomSource random){
        var q=master(p,s);
        if(l.hasChunkAt(q)&&!canSurvive(s,l,p)){l.removeBlock(p,false);return;}
        l.scheduleTick(p,this,200);
    }
    private BlockPos master(BlockPos p,BlockState s){return CabinetAssembly.master(p,s.getValue(FACING),layout,s.getValue(CELL));}
    @Override public BlockPos nativeMaster(BlockPos p,BlockState s){return master(p,s);}
    @Override public int terminalCount(){return layout==CabinetLayout.SYNC?6:0;}
    @Override public boolean acceptsNativeCable(BlockState s,NativeCableMaterial material){return layout==CabinetLayout.SYNC;}
    @Override public IedTerminalBox nativeTerminal(BlockState s,int index){
        if(layout!=CabinetLayout.SYNC||index<0||index>=6)return null;
        return s.getValue(CELL)==CabinetGeometry.syncBushingCellIndex(index)
            ?CabinetGeometry.syncBushingLocalTerminal(index,s.getValue(FACING)):null;
    }
    @Override public void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moving){
        if(!s.is(next.getBlock())&&!l.isClientSide){
            var q=master(p,s);NativeAuthorityRuntime.routeSectionRemoved(l,q,p,s);if(l.hasChunkAt(q)){
                var m=l.getBlockState(q);
                if(CabinetAssembly.layout(m)==layout&&m.getValue(FACING)==s.getValue(FACING))l.destroyBlock(q,true);
            }
        }
        super.onRemove(s,l,p,next,moving);
    }
    @Override public net.minecraft.world.level.material.PushReaction getPistonPushReaction(BlockState s){return net.minecraft.world.level.material.PushReaction.BLOCK;}
    @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player pl,InteractionHand h,BlockHitResult hit){
        if(!pl.getItemInHand(h).isEmpty())return InteractionResult.PASS;
        if(!l.isClientSide&&pl instanceof ServerPlayer sp){var q=master(p,s);if(l.hasChunkAt(q)&&CabinetAssembly.layout(l.getBlockState(q))==layout)LabNetwork.open(sp,q);}
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}
