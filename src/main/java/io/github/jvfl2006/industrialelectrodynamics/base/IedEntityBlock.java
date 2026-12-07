package io.github.jvfl2006.industrialelectrodynamics.base;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
/** The small vanilla/Forge block entity contract needed by IED. */
public interface IedEntityBlock<T extends BlockEntity> extends EntityBlock {
    Class<T> getBlockEntityClass();
    BlockEntityType<? extends T> getBlockEntityType();
    default T getBlockEntity(BlockGetter level,BlockPos pos){
        if(level instanceof Level l&&!l.hasChunkAt(pos))return null;
        var be=level.getBlockEntity(pos);return getBlockEntityClass().isInstance(be)?getBlockEntityClass().cast(be):null;
    }
    default Optional<T> getBlockEntityOptional(BlockGetter level,BlockPos pos){return Optional.ofNullable(getBlockEntity(level,pos));}
    default void withBlockEntityDo(BlockGetter level,BlockPos pos,Consumer<T> f){getBlockEntityOptional(level,pos).ifPresent(f);}
    default InteractionResult onBlockEntityUse(BlockGetter level,BlockPos pos,Function<T,InteractionResult> f){
        return getBlockEntityOptional(level,pos).map(f).orElse(InteractionResult.PASS);
    }
    @Override default BlockEntity newBlockEntity(BlockPos pos,BlockState state){return getBlockEntityType().create(pos,state);}
    @Override default <S extends BlockEntity> BlockEntityTicker<S> getTicker(Level level,BlockState state,BlockEntityType<S> type){
        return type==getBlockEntityType()?(l,p,s,e)->{if(e instanceof IedBaseBlockEntity nativeEntity)nativeEntity.tick();}:null;
    }
    static void onRemove(BlockState state,Level level,BlockPos pos,BlockState next){
        if(state.hasBlockEntity()&&!state.is(next.getBlock())){
            if(level.getBlockEntity(pos) instanceof IedBaseBlockEntity entity)entity.destroy();
            level.removeBlockEntity(pos);
        }
    }
}
