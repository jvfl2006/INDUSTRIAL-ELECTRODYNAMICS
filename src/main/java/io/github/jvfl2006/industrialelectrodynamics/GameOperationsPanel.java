package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import java.util.*;

/** Bounded read-only projection of the native GAME graph. It never builds,
 * energizes, configures, force-loads or retains a device reference. */
final class GameOperationsPanel {
    static final int RADIUS=24, LIMIT=24;
    private GameOperationsPanel(){}
    static boolean accepts(String console,String type){
        if(type==null)return false;
        if("conversion_operations_console".equals(console))
            return type.startsWith("converter:")||type.startsWith("hvdc:")||EmbeddedGeneratorDevices.acOutput(type);
        if("substation_operations_console".equals(console))
            return type.startsWith("grid:")||type.startsWith("protection:")||type.startsWith("transformer:")||type.equals("supervisor")||type.equals("QUALITY_RECORDER")||type.equals("EXPERIMENTAL_RECORDER");
        return false;
    }
    static String status(CompoundTag p,boolean suspended){
        if(suspended)return "suspended";
        if(p.getBoolean("failed"))return "failed";
        if("OVERRANGE".equals(p.getString("state")))return "fault";
        if(p.getBoolean("tripped")||p.getBoolean("fault")||!p.getString("fault").isEmpty()||!p.getString("faultCode").isEmpty())return "fault";
        if("PENDING".equals(p.getString("state")))return "pending";
        if(p.contains("formed",1)&&!p.getBoolean("formed"))return "incomplete";
        if(p.contains("enabled",1)&&!p.getBoolean("enabled"))return "disabled";
        if(p.getBoolean("active")||p.getBoolean("live"))return "active";
        if(p.contains("closed",1))return p.getBoolean("closed")?"closed":"open";
        if(p.contains("enabled",1))return "pending";
        return "registered";
    }
    static int alarmMode(CompoundTag p){
        var rows=p.getList("entries",10);
        if(!p.getBoolean("available"))return 0;
        boolean partial=p.getInt("count")>rows.size()||p.getInt("missingChunks")>0;
        if(rows.isEmpty())return partial?2:0;
        int result=partial?2:1;
        for(int i=0;i<rows.size();i++){
            String s=rows.getCompound(i).getString("status");
            if(s.equals("suspended")||s.equals("fault")||s.equals("failed"))return 3;
            if(s.equals("incomplete")||s.equals("pending"))result=2;
        }
        return result;
    }
    private record Entry(UUID id,BlockPos pos,String device,double distance){}
    static CompoundTag read(ServerLevel level,BlockPos origin,String console){
        var out=new CompoundTag();out.putString("kind","operations_console");out.putString("part",console);
        out.putInt("radius",RADIUS);out.put("entries",new ListTag());
        if(!GameOperationsConsole.supports(console))return out;
        var authority=NativeAuthorityRuntime.durable(level);
        if(authority==null||!authority.healthy())return out;
        out.putBoolean("available",true);
        var grid=authority.grid();
        var order=Comparator.comparingDouble(Entry::distance).thenComparingLong(e->e.pos().asLong());
        var nearest=new PriorityQueue<Entry>(order.reversed());
        int count=0,checkedChunks=0,missingChunks=0;
        // Visit only resident chunks intersecting the game's local display radius.
        // Do not allocate or walk the full dimension's resident-device list.
        var views=authority.deviceViews();
        for(int cx=(origin.getX()-RADIUS)>>4;cx<=(origin.getX()+RADIUS)>>4;cx++)
            for(int cz=(origin.getZ()-RADIUS)>>4;cz<=(origin.getZ()+RADIUS)>>4;cz++){
                var chunk=level.getChunkSource().getChunkNow(cx,cz);
                if(chunk==null){missingChunks++;continue;}
                checkedChunks++;
                for(var entity:chunk.getBlockEntities().values()){
                    if(!(entity instanceof IedDeviceBlockEntity view)||view.isRemoved())continue;
                    var pos=view.getBlockPos();
                    if(pos.distSqr(origin)>RADIUS*RADIUS||!accepts(console,view.nativeDeviceType()))continue;
                    var id=grid.deviceAt(pos.asLong()).orElse(null);
                    if(id==null||!views.matches(pos.asLong(),id,view))continue;
                    count++;
                    var entry=new Entry(id,pos,BuiltInRegistries.BLOCK.getKey(view.getBlockState().getBlock()).getPath(),pos.distSqr(origin));
                    if(nearest.size()<LIMIT)nearest.add(entry);
                    else if(order.compare(entry,nearest.peek())<0){nearest.poll();nearest.add(entry);}
                }
            }
        var sorted=new ArrayList<>(nearest);sorted.sort(order);var list=new ListTag();
        for(var e:sorted){
            var p=grid.livePanel(e.id());var row=new CompoundTag();
            row.putString("device",e.device());row.putString("pos",e.pos().toShortString());
            row.putString("status",status(p,grid.suspended(e.id())));list.add(row);
        }
        out.putInt("count",count);out.putInt("loadedChunks",checkedChunks);out.putInt("missingChunks",missingChunks);
        out.putLong("observedTick",authority.totalTicks());out.put("entries",list);return out;
    }
}
