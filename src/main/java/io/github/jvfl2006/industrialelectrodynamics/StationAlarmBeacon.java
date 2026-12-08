package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

/** Minecraft status light and redstone output only. No electrical graph terminals
 * or automatic commands. Samples a single adjacent, oriented operations console. */
final class StationAlarmBeacon extends IndustrialPartBlock {
    static final IntegerProperty MODE=IntegerProperty.create("mode",0,3);
    private static final int[] SIGNAL={0,1,7,15};
    private final VoxelShape[] outlines;
    StationAlarmBeacon(Properties p){
        super(p,"station_alarm_beacon");registerDefaultState(defaultBlockState().setValue(MODE,0));
        outlines=MonumentalShapes.horizontal(new double[][]{{2,0,2,14,2,14},{3,2,3,13,5,13},{6,5,6,10,9,10},{3,9,3,13,10,13},{4,10,4,12,14,12},{3,14,3,13,15,13},{7,15,7,9,16,9},{4,3,2,12,4,3}});
    }
    static int light(BlockState s){return s.getValue(MODE)==0?0:8;}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(MODE);}
    @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){return outlines[MonumentalShapes.index(s.getValue(FACING))];}
    @Override public BlockState getStateForPlacement(BlockPlaceContext c){
        var face=c.getClickedFace();
        return defaultBlockState().setValue(FACING,face.getAxis().isHorizontal()?face.getOpposite():c.getHorizontalDirection().getOpposite());
    }
    static int mode(CompoundTag p){
        var rows=p.getList("entries",10);
        if(!p.getBoolean("available")||rows.isEmpty())return 0;
        int result=p.getInt("count")>rows.size()||p.getInt("missingChunks")>0?2:1;
        for(int i=0;i<rows.size();i++){
            String s=rows.getCompound(i).getString("status");
            if(s.equals("suspended")||s.equals("fault")||s.equals("failed"))return 3;
            if(s.equals("incomplete")||s.equals("pending"))result=2;
        }
        return result;
    }
    int sample(ServerLevel l,BlockPos p,BlockState s){
        var target=p.relative(s.getValue(FACING));var state=NativeLoadedWorld.state(l,target);
        return state!=null&&state.getBlock() instanceof GameOperationsConsole console?
            mode(GameOperationsPanel.read(l,target,console.part)):0;
    }
    @Override public void onPlace(BlockState s,Level l,BlockPos p,BlockState old,boolean moved){
        super.onPlace(s,l,p,old,moved);
        if(!l.isClientSide&&!s.is(old.getBlock()))l.scheduleTick(p,this,1);
    }
    @Override public void tick(BlockState s,ServerLevel l,BlockPos p,RandomSource random){
        int next=sample(l,p,s);
        if(s.getValue(MODE)!=next)l.setBlock(p,s.setValue(MODE,next),3);
        l.scheduleTick(p,this,40);
    }
    @Override public boolean isSignalSource(BlockState s){return true;}
    @Override public int getSignal(BlockState s,BlockGetter l,BlockPos p,Direction face){return SIGNAL[s.getValue(MODE)];}
    @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand h,BlockHitResult hit){
        if(!player.getItemInHand(h).isEmpty())return InteractionResult.PASS;
        if(!l.isClientSide)player.displayClientMessage(Component.translatable("ied.ops.beacon."+s.getValue(MODE)),true);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}
