package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import java.util.Locale;
final class ThreePhaseObservationBlock extends IndustrialPartBlock {
    private final VoxelShape[] outlines;
    ThreePhaseObservationBlock(Properties p){
        super(p,"three_phase_observation_panel");
        outlines=MonumentalShapes.horizontal(new double[][]{{0,0,1,16,2,15},{1,2,4,15,15,15},{0,14,3,16,16,16},{1,8,1,15,14,4},{2,9,0,5,13,1},{6.5,9,0,9.5,13,1},{11,9,0,14,13,1},{2,4,2,14,7,4},{3,5,1,13,6,2},{2,2,2,5,3,4},{7,2,2,9,3,4},{11,2,2,14,3,4},{2,4,15,3,12,16},{6,4,15,7,12,16},{10,4,15,11,12,16}});
    }
    @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){
        return outlines[MonumentalShapes.index(s.getValue(FACING))];
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c){
        var face=c.getClickedFace();
        return defaultBlockState().setValue(FACING,face.getAxis().isHorizontal()?face.getOpposite():c.getHorizontalDirection().getOpposite());
    }
    CompoundTag observe(ServerLevel l,BlockPos p,BlockState s){
        var target=p.relative(s.getValue(FACING));var out=new CompoundTag();
        if(!NativeLoadedWorld.loaded(l,target)){out.putString("status","unloaded");return out;}
        if(!(NativeLoadedWorld.entity(l,target) instanceof IedDeviceBlockEntity view)||!view.nativeDeviceType().startsWith("phase:")){
            out.putString("status","unsupported");return out;
        }
        var owner=NativeAuthorityRuntime.durable(l);
        if(owner==null||!owner.healthy()||!NativeAuthorityRuntime.suppressed(l)){out.putString("status","unavailable");return out;}
        var grid=owner.grid();var id=grid.deviceAt(target.asLong()).orElse(null);
        if(id==null||!owner.deviceViews().matches(target.asLong(),id,view)||!view.matchesNativeIdentity(id,view.nativeDeviceType())){
            out.putString("status","unavailable");return out;
        }
        return ThreePhaseObservationPanel.project(grid.livePanel(id),grid.suspended(id));
    }
    @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand h,BlockHitResult hit){
        if(!player.getItemInHand(h).isEmpty())return InteractionResult.PASS;
        if(l instanceof ServerLevel server){
            var observed=observe(server,p,s);var rows=observed.getList("phases",10);
            player.displayClientMessage(Component.translatable("ied.phase_observer."+observed.getString("status")),false);
            for(int i=0;i<rows.size();i++){
                var row=rows.getCompound(i);String phase=String.valueOf((char)('A'+i));
                if(row.getBoolean("measured"))player.displayClientMessage(Component.translatable("ied.phase_observer.row",phase,
                    String.format(Locale.ROOT,"%.3g",row.getDouble("vrms")),String.format(Locale.ROOT,"%.3g",row.getDouble("irms"))),false);
                else player.displayClientMessage(Component.translatable("ied.phase_observer.missing",phase),false);
            }
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}
