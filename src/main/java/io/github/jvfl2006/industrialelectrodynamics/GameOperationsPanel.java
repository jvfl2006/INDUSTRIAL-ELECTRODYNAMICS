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
        if("conversion_operations_console".equals(console))
            return type.startsWith("converter:")||type.startsWith("hvdc:")||EmbeddedGeneratorDevices.acOutput(type);
        if("substation_operations_console".equals(console))
            return type.startsWith("grid:")||type.startsWith("protection:")||type.startsWith("transformer:")||type.equals("supervisor");
        return false;
    }
    static String status(CompoundTag p,boolean suspended){
        if(suspended)return "suspended";
        if(p.getBoolean("failed"))return "failed";
        if(p.getBoolean("tripped")||p.getBoolean("fault")||!p.getString("fault").isEmpty()||!p.getString("faultCode").isEmpty())return "fault";
        if(p.contains("formed",1)&&!p.getBoolean("formed"))return "incomplete";
        if(p.contains("enabled",1)&&!p.getBoolean("enabled"))return "disabled";
        if(p.getBoolean("active")||p.getBoolean("live"))return "active";
        if(p.contains("closed",1))return p.getBoolean("closed")?"closed":"open";
        if(p.contains("enabled",1))return "pending";
        return "registered";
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
        int count=0;
        for(var binding:authority.deviceViews().residentViews()){
            var view=binding.identity();var pos=view.getBlockPos();
            if(!accepts(console,view.nativeDeviceType())||pos.distSqr(origin)>RADIUS*RADIUS||view.isRemoved())continue;
            if(NativeLoadedWorld.entity(level,pos)!=view||!grid.deviceAt(pos.asLong()).equals(Optional.of(binding.device())))continue;
            count++;
            var entry=new Entry(binding.device(),pos,BuiltInRegistries.BLOCK.getKey(view.getBlockState().getBlock()).getPath(),pos.distSqr(origin));
            if(nearest.size()<LIMIT)nearest.add(entry);
            else if(order.compare(entry,nearest.peek())<0){nearest.poll();nearest.add(entry);}
        }
        var sorted=new ArrayList<>(nearest);sorted.sort(order);var list=new ListTag();
        for(var e:sorted){
            var p=grid.livePanel(e.id());var row=new CompoundTag();
            row.putString("device",e.device());row.putString("pos",e.pos().toShortString());
            row.putString("status",status(p,grid.suspended(e.id())));list.add(row);
        }
        out.putInt("count",count);out.put("entries",list);return out;
    }
}
