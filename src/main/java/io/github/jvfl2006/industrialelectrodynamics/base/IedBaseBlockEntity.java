package io.github.jvfl2006.industrialelectrodynamics.base;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Native server/client tick and NBT lifecycle; existing device save keys stay unchanged. */
public abstract class IedBaseBlockEntity extends BlockEntity {
    private final Map<IedBehaviourType<?>,IedEntityBehaviour> behaviours=new LinkedHashMap<>();
    private boolean initialized,chunkUnloaded;
    protected IedBaseBlockEntity(BlockEntityType<?> type,BlockPos pos,BlockState state){
        super(type,pos,state);
        var list=new ArrayList<IedEntityBehaviour>();
        addBehaviours(list);
        for(var b:list)behaviours.put(b.getType(),b);
    }
    public void addBehaviours(List<IedEntityBehaviour> behaviours){}
    public void initialize(){behaviours.values().forEach(IedEntityBehaviour::initialize);}
    public void tick(){
        if(level==null||isRemoved())return;
        if(!initialized){initialized=true;initialize();}
        for(var b:behaviours.values())b.tick();
    }
    @SuppressWarnings("unchecked")
    public <T extends IedEntityBehaviour> T getBehaviour(IedBehaviourType<T> type){return (T)behaviours.get(type);}
    protected void write(CompoundTag tag,boolean client){
        if(!client)super.saveAdditional(tag);
        for(var b:behaviours.values())b.write(tag,client);
    }
    protected void read(CompoundTag tag,boolean client){
        if(!client)super.load(tag);
        for(var b:behaviours.values())b.read(tag,client);
    }
    @Override protected final void saveAdditional(CompoundTag tag){write(tag,false);}
    @Override public final void load(CompoundTag tag){read(tag,false);}
    @Override public CompoundTag getUpdateTag(){var tag=new CompoundTag();write(tag,true);return tag;}
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
    @Override public void handleUpdateTag(CompoundTag tag){read(tag,true);}
    @Override public void onDataPacket(Connection connection,ClientboundBlockEntityDataPacket packet){
        if(packet.getTag()!=null)handleUpdateTag(packet.getTag());
    }
    public void sendData(){if(level!=null&&!level.isClientSide){var state=getBlockState();level.sendBlockUpdated(worldPosition,state,state,2);}}
    public void notifyUpdate(){setChanged();sendData();}
    public void remove(){}
    public void destroy(){for(var b:behaviours.values())b.destroy();}
    @Override public void onChunkUnloaded(){chunkUnloaded=true;super.onChunkUnloaded();}
    @Override public void setRemoved(){
        boolean wasRemoved=isRemoved();
        super.setRemoved();
        if(!wasRemoved){if(!chunkUnloaded)remove();for(var b:behaviours.values())b.unload();}
    }
    @Override public void clearRemoved(){super.clearRemoved();chunkUnloaded=false;initialized=false;}
    public boolean isVirtual(){return false;}
}
