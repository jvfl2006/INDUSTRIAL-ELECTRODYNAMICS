package io.github.jvfl2006.industrialelectrodynamics;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Client-only cable targeting for oversized terminal lugs of a SINGLE block.
 *
 * Vanilla clip() walks voxel positions and can miss geometry drawn 2-4m
 * outside the anchor voxel. During a cable click, trace against the four
 * world-space lug AABBs and redirect the hit to the actual master BlockPos
 * without spawning a surrogate block, entity or electrical device.
 *
 * The vanilla server still validates the named physical terminal, current
 * native owner, permissions, reach, and both endpoints in NativeCablePlacement.
 */
final class IndustrialCollectorPickingClient {
    private IndustrialCollectorPickingClient(){}

    static void pickTerminal(Minecraft mc,float partial) {
        if(mc.player==null||mc.level==null||mc.player.isSpectator())return;
        if(!(mc.player.getMainHandItem().getItem() instanceof NativeIndustrialCableItem)
                &&!(mc.player.getOffhandItem().getItem() instanceof NativeIndustrialCableItem))return;
        // Do not steal a pick from an independent hanging cable.
        if(mc.hitResult instanceof EntityHitResult entity
                && entity.getEntity() instanceof NativeHangingCableEntity)return;
        var player=mc.player;
        double reach=player.getEntityReach();
        Vec3 eye=player.getEyePosition(partial);
        Vec3 end=eye.add(player.getViewVector(partial).scale(reach));
        double limit=eye.distanceToSqr(end);
        if(mc.hitResult instanceof BlockHitResult hit) {
            var state=mc.level.getBlockState(hit.getBlockPos());
            // Ignore the overly large outline of THIS collector (not other blocks).
            if(!(state.getBlock() instanceof GeneratorElectricalBlock.AcPickup master&&master.industrial))
                limit=Math.min(limit,eye.distanceToSqr(hit.getLocation()));
        }
        Vec3 bestPoint=null;
        BlockPos bestMaster=null;
        // Only on interaction, never per frame. Each candidate is examined once.
        Set<Long> examined=new HashSet<>();
        int steps=(int)Math.ceil(reach/.75);
        for(int step=0;step<=steps;step++) {
            var along=eye.lerp(end,Math.min(1,(step*.75)/reach));
            var center=BlockPos.containing(along);
            for(int dx=-3;dx<=3;dx++)for(int dy=-4;dy<=1;dy++)for(int dz=-3;dz<=3;dz++){
                var masterPos=center.offset(dx,dy,dz);
                if(!examined.add(masterPos.asLong())||!mc.level.hasChunkAt(masterPos))continue;
                var state=mc.level.getBlockState(masterPos);
                if(!(state.getBlock() instanceof GeneratorElectricalBlock.AcPickup pickup)
                        ||!pickup.industrial)continue;
                var axis=state.getValue(GeneratorElectricalBlock.AXIS);
                for(int i=0;i<4;i++) {
                    var box=IndustrialCollectorGeometry.terminal(axis,i).getOutline().move(masterPos);
                    var intersection=box.clip(eye,end);
                    if(intersection.isEmpty())continue;
                    var point=intersection.get();
                    double distance=eye.distanceToSqr(point);
                    if(distance>limit+1e-8)continue;
                    if(bestPoint==null||distance<eye.distanceToSqr(bestPoint)){
                        bestMaster=masterPos;
                        bestPoint=point;
                    }
                }
            }
        }
        if(bestPoint!=null) {
            mc.hitResult=new BlockHitResult(bestPoint,Direction.UP,bestMaster,false);
            mc.crosshairPickEntity=null;
        }
    }
}
