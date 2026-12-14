package io.github.jvfl2006.industrialelectrodynamics.ics;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** World bridge for the pure pathfinder. Loaded chunks only, max 512 nodes per probe. */
public final class IcsCableNetwork {
    private IcsCableNetwork(){}
    private static BlockPos pos(IcsNetworkRoutes.Node node){
        return new BlockPos(node.x(),node.y(),node.z());
    }
    private static IcsNetworkRoutes.Node node(BlockPos pos){
        return new IcsNetworkRoutes.Node(pos.getX(),pos.getY(),pos.getZ());
    }

    public static IcsNetworkRoutes.Status route(ServerLevel level,BlockPos controller,BlockPos target){
        if(!level.getServer().isSameThread())
            throw new IllegalStateException("ICS route evaluation requires server thread");
        if(controller.equals(target))return IcsNetworkRoutes.Status.DISCONNECTED;
        if(!level.getWorldBorder().isWithinBounds(controller)
                ||!level.getWorldBorder().isWithinBounds(target)
                ||controller.getY()<level.getMinBuildHeight() || controller.getY()>=level.getMaxBuildHeight()
                ||target.getY()<level.getMinBuildHeight() || target.getY()>=level.getMaxBuildHeight())
            return IcsNetworkRoutes.Status.DISCONNECTED;
        int distance=Math.abs(controller.getX()-target.getX())
                +Math.abs(controller.getY()-target.getY())
                +Math.abs(controller.getZ()-target.getZ());
        if(distance>IcsNetworkRoutes.MAX_NODES+1)return IcsNetworkRoutes.Status.DISCONNECTED;
        return IcsNetworkRoutes.route(node(controller),node(target),
                point->{
                    var p=pos(point);
                    return p.getY()>=level.getMinBuildHeight()&&p.getY()<level.getMaxBuildHeight()
                            &&level.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4)!=null;
                },
                point->{
                    var p=pos(point);
                    var chunk=level.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4);
                    return chunk!=null&&chunk.getBlockState(p).getBlock() instanceof IcsDataCableBlock;
                },IcsNetworkRoutes.MAX_NODES);
    }
}
