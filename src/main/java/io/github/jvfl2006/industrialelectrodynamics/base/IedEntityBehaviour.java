package io.github.jvfl2006.industrialelectrodynamics.base;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
/** Native lifecycle, independent of any kinetic or rendering library. */
public abstract class IedEntityBehaviour {
    public final IedBaseBlockEntity blockEntity;
    private int lazyRate=10, counter=0;
    protected IedEntityBehaviour(IedBaseBlockEntity host){blockEntity=host;}
    public abstract IedBehaviourType<?> getType();
    public void initialize(){}
    public void tick(){if(counter--<=0){counter=lazyRate;lazyTick();}}
    public void lazyTick(){}
    public void setLazyTickRate(int ticks){lazyRate=Math.max(1,ticks);counter=lazyRate;}
    public void read(CompoundTag tag,boolean client){}
    public void write(CompoundTag tag,boolean client){}
    public void unload(){}
    public void destroy(){}
    public Level getWorld(){return blockEntity.getLevel();}
    public BlockPos getPos(){return blockEntity.getBlockPos();}
    public static <T extends IedEntityBehaviour> T get(BlockGetter world,BlockPos pos,IedBehaviourType<T> type){
        if(world==null||world instanceof Level l&&!l.hasChunkAt(pos))return null;
        return get(world.getBlockEntity(pos),type);
    }
    public static <T extends IedEntityBehaviour> T get(BlockEntity entity,IedBehaviourType<T> type){
        return entity instanceof IedBaseBlockEntity host&&!host.isRemoved()?host.getBehaviour(type):null;
    }
}
