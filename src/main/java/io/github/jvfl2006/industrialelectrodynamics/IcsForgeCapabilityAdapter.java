package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.ics.IcsServerTelemetry;
import io.github.jvfl2006.industrialelectrodynamics.ics.IcsSignalBus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;

/** Read-only numeric Forge capabilities, including machines that expose only sided ports. */
public final class IcsForgeCapabilityAdapter {
    private IcsForgeCapabilityAdapter(){}
    public static void observe(ServerLevel level,BlockPos position){
        if(!level.getServer().isSameThread())return;
        var chunk=level.getChunkSource().getChunkNow(position.getX()>>4,position.getZ()>>4);
        if(chunk==null)return;
        BlockEntity target=chunk.getBlockEntity(position);
        if(target==null||target.isRemoved())return;
        var bus=IcsServerTelemetry.bus(level);long tick=level.getGameTime();
        // Prefer unsided capability; otherwise expose each accessible face separately.
        boolean energy=energy(target,null,"",bus,level,position,tick);
        boolean fluid=fluid(target,null,"",bus,level,position,tick);
        boolean items=items(target,null,"",bus,level,position,tick);
        if(!energy||!fluid||!items)for(Direction side:Direction.values()){
            String prefix=side.getName()+"_";
            if(!energy)energy(target,side,prefix,bus,level,position,tick);
            if(!fluid)fluid(target,side,prefix,bus,level,position,tick);
            if(!items)items(target,side,prefix,bus,level,position,tick);
        }
    }
    private static boolean energy(BlockEntity target,Direction side,String prefix,IcsSignalBus bus,ServerLevel level,BlockPos pos,long tick){
        try{
            var cap=target.getCapability(ForgeCapabilities.ENERGY,side).resolve();
            if(cap.isEmpty())return false;var value=cap.get();
            read(bus,level,pos,tick,prefix+"energy_fe",value.getEnergyStored(),"FE");
            read(bus,level,pos,tick,prefix+"energy_capacity_fe",value.getMaxEnergyStored(),"FE");
            return true;
        }catch(RuntimeException|LinkageError ignored){return false;}
    }
    private static boolean fluid(BlockEntity target,Direction side,String prefix,IcsSignalBus bus,ServerLevel level,BlockPos pos,long tick){
        try{
            var cap=target.getCapability(ForgeCapabilities.FLUID_HANDLER,side).resolve();
            if(cap.isEmpty())return false;var value=cap.get();int tanks=Math.max(0,value.getTanks());
            read(bus,level,pos,tick,prefix+"tank_count",tanks,"");
            for(int i=0;i<Math.min(8,tanks);i++){
                var content=value.getFluidInTank(i);int capacity=value.getTankCapacity(i);
                if(content!=null&&content.getAmount()>=0)read(bus,level,pos,tick,prefix+"tank"+i+"_mb",content.getAmount(),"mB");
                if(capacity>=0)read(bus,level,pos,tick,prefix+"tank"+i+"_capacity_mb",capacity,"mB");
            }
            return true;
        }catch(RuntimeException|LinkageError ignored){return false;}
    }
    private static boolean items(BlockEntity target,Direction side,String prefix,IcsSignalBus bus,ServerLevel level,BlockPos pos,long tick){
        try{
            var cap=target.getCapability(ForgeCapabilities.ITEM_HANDLER,side).resolve();
            if(cap.isEmpty())return false;var inventory=cap.get();int slots=Math.max(0,inventory.getSlots());
            read(bus,level,pos,tick,prefix+"inventory_slots",slots,"");
            int sampled=Math.min(64,slots);long count=0;int occupied=0;
            for(int i=0;i<sampled;i++){var stack=inventory.getStackInSlot(i);if(!stack.isEmpty()){count+=stack.getCount();occupied++;}}
            read(bus,level,pos,tick,prefix+(slots>sampled?"inventory_sampled_items":"inventory_items"),count,"items");
            read(bus,level,pos,tick,prefix+(slots>sampled?"inventory_sampled_occupied":"inventory_occupied"),occupied,"");
            return true;
        }catch(RuntimeException|LinkageError ignored){return false;}
    }
    private static void read(IcsSignalBus bus,ServerLevel level,BlockPos pos,long tick,String metric,double value,String unit){
        if(Double.isFinite(value)&&value>=0)bus.publish(IcsServerTelemetry.key(level,pos,metric),tick,value,unit);
    }
}
