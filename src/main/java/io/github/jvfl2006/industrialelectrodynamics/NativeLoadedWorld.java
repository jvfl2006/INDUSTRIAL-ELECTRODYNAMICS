package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** Read already-resident full chunks, never request a chunk or refresh UNKNOWN
 * tickets via Level.getBlockState/getBlockEntity in a recurring grid check. */
final class NativeLoadedWorld {
    private NativeLoadedWorld(){}
    static LevelChunk chunk(ServerLevel level,BlockPos pos){
        return level.hasChunkAt(pos)?level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4):null;
    }
    static boolean loaded(ServerLevel level,BlockPos pos){return chunk(level,pos)!=null;}
    static BlockState state(Level level,BlockPos pos){
        if(level instanceof ServerLevel server){
            var chunk=chunk(server,pos);return chunk==null?null:chunk.getBlockState(pos);
        }
        return level.hasChunkAt(pos)?level.getBlockState(pos):null;
    }
    static BlockEntity entity(ServerLevel level,BlockPos pos){
        var chunk=chunk(level,pos);return chunk==null?null:chunk.getBlockEntity(pos);
    }
}
