package io.github.jvfl2006.industrialelectrodynamics;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Direct interaction with the SINGLE 5x4x3 industrial collector.
 *
 * The Forge client consumes the action only when the ray crosses an actual
 * large-cabinet outer body (empty hand) or one of the four top copper lugs
 * (IED cable spool). One C2S packet carries the real master and selected A/B/C/N
 * terminal, then the server checks reach/LOS, native authority and permissions.
 *
 * Never forge an out-of-voxel vanilla BlockHitResult; the Minecraft server
 * otherwise rejects/hits the neighbour block. No remote phase blocks.
 */
final class IndustrialCollectorPickingClient {
    record Target(BlockPos master,int port,Vec3 hit,double distanceSq){}
    private IndustrialCollectorPickingClient(){}

    static boolean interact(Minecraft mc,InteractionHand hand,float partial) {
        if(mc.player==null||mc.level==null||mc.player.isSpectator()
            ||mc.screen!=null||mc.gameMode==null)return false;
        ItemStack stack=mc.player.getItemInHand(hand);
        boolean cable=stack.getItem() instanceof NativeIndustrialCableItem;
        if(!cable&&!stack.isEmpty())return false;
        // A vanilla use input triggers for both hands. Never open twice.
        if(hand==InteractionHand.OFF_HAND&&!cable)return false;
        if(!cable&&mc.player.getOffhandItem().getItem()
                instanceof NativeIndustrialCableItem)return false;

        var target=pick(mc,partial,cable);
        if(target==null)return false;
        IndustrialCollectorNetwork.send(target.master,target.port,hand,target.hit);
        return true;
    }

    private static Target pick(Minecraft mc,float partial,boolean cable) {
        var player=mc.player;
        double reach=player.getEntityReach();
        Vec3 eye=player.getEyePosition(partial);
        Vec3 end=eye.add(player.getViewVector(partial).scale(reach));
        // Never intercept an action behind a nearer block of a different kind.
        var vanilla=player.pick(reach,partial,false);
        double distanceLimit=reach*reach;
        if(vanilla instanceof BlockHitResult block
            &&vanilla.getType()==HitResult.Type.BLOCK) {
            var hitState=mc.level.getBlockState(block.getBlockPos());
            if(!(hitState.getBlock() instanceof GeneratorElectricalBlock.AcPickup pickup
                &&pickup.industrial))
                distanceLimit=Math.min(distanceLimit,eye.distanceToSqr(block.getLocation()));
        }
        Target best=null;
        Set<Long> visited=new HashSet<>();
        int intervals=(int)Math.ceil(reach/.9);
        for(int step=0;step<=intervals;step++){
            Vec3 curr=eye.lerp(end,Math.min(1,step*.9/reach));
            BlockPos centre=BlockPos.containing(curr);
            for(int dx=-3;dx<=3;dx++)for(int dy=-4;dy<=1;dy++)
                for(int dz=-3;dz<=3;dz++){
                    BlockPos master=centre.offset(dx,dy,dz);
                    if(!visited.add(master.asLong())||!mc.level.hasChunkAt(master))continue;
                    var state=mc.level.getBlockState(master);
                    if(!(state.getBlock() instanceof GeneratorElectricalBlock.AcPickup pickup)
                        ||!pickup.industrial)continue;
                    var axis=state.getValue(GeneratorElectricalBlock.AXIS);
                    if(cable) {
                        for(int phase=0;phase<4;phase++) {
                            var terminal=pickup.nativeTerminal(state,phase);
                            if(terminal==null)continue;
                            best=accept(best,master,phase,terminal.getOutline().move(master),
                                eye,end,distanceLimit);
                        }
                    } else {
                        best=accept(best,master,-1,IndustrialCollectorGeometry.bounds(axis)
                                .move(master),eye,end,distanceLimit);
                    }
                }
        }
        return best;
    }
    private static Target accept(Target current,BlockPos master,int port,AABB box,
                                 Vec3 eye,Vec3 end,double limit) {
        var intersect=box.clip(eye,end);
        if(intersect.isEmpty())return current;
        Vec3 p=intersect.get();
        double dist=eye.distanceToSqr(p);
        if(dist>limit+1e-6||current!=null&&dist>=current.distanceSq)return current;
        return new Target(master,port,p,dist);
    }
}
