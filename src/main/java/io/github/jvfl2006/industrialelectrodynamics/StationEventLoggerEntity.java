package io.github.jvfl2006.industrialelectrodynamics;

import java.util.ArrayDeque;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Bounded history of observed Minecraft beacon states, not electrical events.
 * No native electrical device, chunk tickets, or control output. */
final class StationEventLoggerEntity extends BlockEntity {
    static final int CAPACITY=16, UNKNOWN=-2, ABSENT=-1;
    record Event(long tick,int state){}
    private final ArrayDeque<Event> history=new ArrayDeque<>();
    StationEventLoggerEntity(BlockPos pos,BlockState state){super(LabRegistry.STATION_EVENT_ENTITY.get(),pos,state);}
    List<Event> events(){return List.copyOf(history);}
    Event latest(){return history.peekLast();}
    boolean record(long tick,int state){
        if(state<UNKNOWN||state>3)return false;
        var last=latest();
        if(last!=null&&last.state()==state)return false;
        while(history.size()>=CAPACITY)history.removeFirst();
        history.addLast(new Event(Math.max(0,tick),state));setChanged();return true;
    }
    @Override public void onLoad(){
        super.onLoad();
        if(level instanceof ServerLevel server)server.scheduleTick(worldPosition,getBlockState().getBlock(),1);
    }
    @Override protected void saveAdditional(CompoundTag nbt){
        super.saveAdditional(nbt);
        var list=new ListTag();
        for(var event:history){
            var row=new CompoundTag();row.putLong("tick",event.tick());row.putInt("state",event.state());list.add(row);
        }
        nbt.put("StationEvents",list);
    }
    @Override public void load(CompoundTag nbt){
        super.load(nbt);history.clear();
        var list=nbt.getList("StationEvents",Tag.TAG_COMPOUND);
        for(int i=Math.max(0,list.size()-CAPACITY);i<list.size();i++){
            var row=list.getCompound(i);
            if(!row.contains("tick",Tag.TAG_LONG)||!row.contains("state",Tag.TAG_INT))continue;
            long tick=row.getLong("tick");int state=row.getInt("state");
            if(tick<0||state<UNKNOWN||state>3)continue;
            if(latest()!=null&&latest().state()==state)continue;
            history.addLast(new Event(tick,state));
        }
    }
}
