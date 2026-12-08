package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

/** Records only the already-observed state of one adjacent Minecraft beacon.
 * Interaction is read-only; normal click shows latest, sneak-click lists history. */
final class StationEventLoggerBlock extends IndustrialPartBlock implements EntityBlock {
    private final VoxelShape[] outlines;
    StationEventLoggerBlock(Properties p){
        super(p,"station_event_logger");
        outlines=MonumentalShapes.horizontal(new double[][]{{1,0,2,15,2,15},{2,2,4,14,15,14},{1,14,3,15,16,15},{3,9,2,13,14,4},{4,10,1,12,13,2},{3,5,2,13,8,4},{4,6,1,12,7,2},{3,2,3,5,4,4},{7,2,3,9,4,4},{11,2,3,13,4,4},{2,4,14,14,13,15},{3,5,15,4,12,16},{6,5,15,7,12,16},{9,5,15,10,12,16},{12,5,15,13,12,16}});
    }
    @Override public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new StationEventLoggerEntity(p,s);}
    @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){
        return outlines[MonumentalShapes.index(s.getValue(FACING))];
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c){
        var face=c.getClickedFace();
        return defaultBlockState().setValue(FACING,face.getAxis().isHorizontal()?face.getOpposite():c.getHorizontalDirection().getOpposite());
    }
    int observedState(ServerLevel level,BlockPos pos,BlockState state){
        var adjacent=NativeLoadedWorld.state(level,pos.relative(state.getValue(FACING)));
        if(adjacent==null)return StationEventLoggerEntity.UNKNOWN;
        return adjacent.getBlock() instanceof StationAlarmBeacon?adjacent.getValue(StationAlarmBeacon.MODE):StationEventLoggerEntity.ABSENT;
    }
    void sample(ServerLevel level,BlockPos pos,BlockState state){
        if(NativeLoadedWorld.entity(level,pos) instanceof StationEventLoggerEntity recorder)
            recorder.record(level.getGameTime(),observedState(level,pos,state));
    }
    @Override public void onPlace(BlockState s,Level l,BlockPos p,BlockState old,boolean moved){
        super.onPlace(s,l,p,old,moved);
        if(!l.isClientSide&&!s.is(old.getBlock()))l.scheduleTick(p,this,1);
    }
    @Override public void tick(BlockState s,ServerLevel l,BlockPos p,RandomSource random){
        sample(l,p,s);l.scheduleTick(p,this,20);
    }
    private static Component status(int state){
        if(state==StationEventLoggerEntity.UNKNOWN)return Component.translatable("ied.station_log.unloaded");
        if(state==StationEventLoggerEntity.ABSENT)return Component.translatable("ied.station_log.absent");
        return Component.translatable("ied.ops.beacon."+state);
    }
    @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand hand,BlockHitResult hit){
        if(!player.getItemInHand(hand).isEmpty())return InteractionResult.PASS;
        if(!l.isClientSide&&l.getBlockEntity(p) instanceof StationEventLoggerEntity recorder){
            var latest=recorder.latest();
            if(latest==null)player.displayClientMessage(Component.translatable("ied.station_log.empty"),true);
            else if(player.isShiftKeyDown()){
                var events=recorder.events();
                player.displayClientMessage(Component.translatable("ied.station_log.header",events.size(),StationEventLoggerEntity.CAPACITY),false);
                for(var e:events)player.displayClientMessage(Component.translatable("ied.station_log.event",Long.toString(e.tick()),status(e.state())),false);
            }else player.displayClientMessage(Component.translatable("ied.station_log.latest",status(latest.state())),true);
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}
