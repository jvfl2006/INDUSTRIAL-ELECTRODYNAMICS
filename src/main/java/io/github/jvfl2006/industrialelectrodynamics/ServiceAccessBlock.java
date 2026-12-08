package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

/** Minecraft traversal parts, never electrical graph devices. Climbing is
 * provided by the vanilla climbable block tag, not a per-tick simulation. */
final class ServiceAccessBlock extends IndustrialPartBlock {
    private final VoxelShape[] outlines;
    static boolean supports(String id){return "uhv_access_ladder".equals(id)||"uhv_guarded_catwalk".equals(id);}
    ServiceAccessBlock(Properties p,String id){
        super(p,id);
        double[][] boxes=switch(id){
            case "uhv_access_ladder" -> new double[][]{{3,0,12,5,16,15},{11,0,12,13,16,15},{5,1,12,11,2.5,14},{5,5,12,11,6.5,14},{5,9,12,11,10.5,14},{5,13,12,11,14.5,14},{2,0,15,6,3,16},{10,0,15,14,3,16},{2,13,15,6,16,16},{10,13,15,14,16,16}};
            case "uhv_guarded_catwalk" -> new double[][]{{0,0,0,16,2,16},{0,2,0,2,3,16},{14,2,0,16,3,16},{0,3,1,2,16,3},{0,3,13,2,16,15},{14,3,1,16,16,3},{14,3,13,16,16,15},{0,14,0,2,16,16},{14,14,0,16,16,16},{0,8,0,2,9,16},{14,8,0,16,9,16},{3,2,3,13,2.5,4},{3,2,7,13,2.5,8},{3,2,11,13,2.5,12}};
            default -> throw new IllegalArgumentException(id);
        };
        outlines=MonumentalShapes.horizontal(boxes);
    }
    @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){
        return outlines[MonumentalShapes.index(s.getValue(FACING))];
    }
    @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand h,BlockHitResult hit){
        return InteractionResult.PASS;
    }
}
