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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

/** Minecraft redstone pause request for an adjacent advanced converter.
 * A gameplay automation convenience, not a protection device or a real
 * equipment interlock. No automatic start, reset, setting changes or power ports. */
final class ConverterPauseModuleBlock extends IndustrialPartBlock {
    private final VoxelShape[] outlines;
    ConverterPauseModuleBlock(Properties p){
        super(p,"converter_pause_module");
        outlines=MonumentalShapes.horizontal(new double[][]{{1,0,1,15,2,15},{2,2,3,14,13,15},{1,13,2,15,15,15},{3,4,1,13,12,3},{4,9,0,12,11,1},{4,5,0,12,8,1},{3,2,2,5,4,3},{7,2,2,9,4,3},{11,2,2,13,4,3},{2,4,14,14,11,16}});
    }
    @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){
        return outlines[MonumentalShapes.index(s.getValue(FACING))];
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c){
        var face=c.getClickedFace();
        return defaultBlockState().setValue(FACING,face.getAxis().isHorizontal()?face.getOpposite():c.getHorizontalDirection().getOpposite());
    }
    private IedDeviceBlockEntity target(ServerLevel level,BlockPos pos,BlockState state){
        var target=pos.relative(state.getValue(FACING));
        if(!(NativeLoadedWorld.entity(level,target) instanceof IedDeviceBlockEntity view))return null;
        if(!view.nativeDeviceType().startsWith("converter:"))return null;
        var owner=NativeAuthorityRuntime.durable(level);
        if(owner==null||!owner.healthy()||!NativeAuthorityRuntime.suppressed(level))return null;
        var grid=owner.grid();var id=grid.deviceAt(target.asLong()).orElse(null);
        if(id==null||!owner.deviceViews().matches(target.asLong(),id,view)||!view.matchesNativeIdentity(id,view.nativeDeviceType()))return null;
        return "advanced_converter".equals(grid.livePanel(id).getString("kind"))?view:null;
    }
    boolean requestPause(ServerLevel level,BlockPos pos,BlockState state){
        if(!level.hasNeighborSignal(pos))return false;
        var view=target(level,pos,state);
        if(view==null)return false;
        var panel=NativeAuthorityRuntime.livePanel(level,view);
        if(panel==null||!panel.getBoolean("enabled"))return false;
        var request=new CompoundTag();request.putBoolean("stop",true);
        return NativeAuthorityRuntime.configureFamily(level,view,request);
    }
    @Override public void onPlace(BlockState s,Level l,BlockPos p,BlockState old,boolean moved){
        super.onPlace(s,l,p,old,moved);
        if(!l.isClientSide&&!s.is(old.getBlock()))l.scheduleTick(p,this,1);
    }
    @Override public void neighborChanged(BlockState s,Level l,BlockPos p,Block b,BlockPos from,boolean moving){
        super.neighborChanged(s,l,p,b,from,moving);
        if(!l.isClientSide)l.scheduleTick(p,this,1);
    }
    @Override public void tick(BlockState s,ServerLevel l,BlockPos p,RandomSource random){
        requestPause(l,p,s);
        // Repeated requests are limited to a loaded, powered game module.
        if(l.hasNeighborSignal(p))l.scheduleTick(p,this,10);
    }
    @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand hand,BlockHitResult hit){
        if(!player.getItemInHand(hand).isEmpty())return InteractionResult.PASS;
        if(l instanceof ServerLevel server){
            var view=target(server,p,s);
            player.displayClientMessage(Component.translatable(view==null?"ied.pause.no_target":l.hasNeighborSignal(p)?"ied.pause.requesting":"ied.pause.idle"),true);
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}
