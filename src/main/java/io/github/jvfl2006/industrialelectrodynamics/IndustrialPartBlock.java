package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

/** Physical construction piece. Only core and winding modules are electrically interpreted by the controller. */
public class IndustrialPartBlock extends HorizontalDirectionalBlock {
    public final String part;
    public IndustrialPartBlock(Properties properties,String part){
        super(properties);this.part=part;registerDefaultState(stateDefinition.any().setValue(FACING,Direction.NORTH));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACING);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext c){return defaultBlockState().setValue(FACING,c.getHorizontalDirection().getOpposite());}
    @Override public BlockState rotate(BlockState s,Rotation r){return s.setValue(FACING,r.rotate(s.getValue(FACING)));}
    @Override public BlockState mirror(BlockState s,Mirror m){return rotate(s,m.getRotation(s.getValue(FACING)));}
    @Override public void onPlace(BlockState s,Level l,BlockPos p,BlockState old,boolean moving){
        super.onPlace(s,l,p,old,moving);
        if(!old.is(this)&&winding(s)!=0)NativeAuthorityRuntime.supervisorFootprintChanged(l,p);
    }
    @Override public void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moving){
        if(!next.is(this)&&winding(s)!=0)NativeAuthorityRuntime.supervisorFootprintChanged(l,p);
        super.onRemove(s,l,p,next,moving);
    }
    @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand h,BlockHitResult hit){
        if(!player.getItemInHand(h).isEmpty())return InteractionResult.PASS;
        if(!l.isClientSide&&player instanceof ServerPlayer sp)LabNetwork.open(sp,p);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
    public static boolean magnetic(BlockState s){
        return s.getBlock() instanceof MagneticCoreBlock || s.is(LabRegistry.LINKED_PRIMARY.get()) || s.is(LabRegistry.LINKED_SECONDARY.get()) || (s.getBlock() instanceof IndustrialPartBlock b && (b.part.equals("module_winding")||b.part.equals("module_secondary_winding")));
    }
    public static int winding(BlockState s){
        if(s.getBlock() instanceof IndustrialPartBlock b){if(b.part.equals("module_winding"))return 1;if(b.part.equals("module_secondary_winding"))return 2;}return 0;
    }
}
