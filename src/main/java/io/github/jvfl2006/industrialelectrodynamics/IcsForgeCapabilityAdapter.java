package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.ics.IcsServerTelemetry;
import io.github.jvfl2006.industrialelectrodynamics.ics.IcsSignalBus;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;

/**
 * Optional mod-neutral bridge for ordinary Forge energy and fluid capabilities.
 * It is genuinely read-only: there are no insert/extract, fill/drain or mutation
 * calls. It works with third-party mods when they *actually expose* capabilities,
 * but does not pretend to expose HBM RBMK ROR/RTTY-specific telemetry.
 */
public final class IcsForgeCapabilityAdapter {
    private IcsForgeCapabilityAdapter() {}

    public static void observe(ServerLevel level, BlockPos position) {
        if (!level.getServer().isSameThread())return;
        var chunk=level.getChunkSource().getChunkNow(position.getX()>>4,position.getZ()>>4);
        if(chunk==null)return;
        BlockEntity target=chunk.getBlockEntity(position);
        if(target==null||target.isRemoved())return;
        var bus=IcsServerTelemetry.bus(level);
        long tick=level.getGameTime();
        target.getCapability(ForgeCapabilities.ENERGY).ifPresent(energy->{
            // FE is a stored energy unit, never label it as watts or joules.
            read(bus,level,position,tick,"energy_fe",energy.getEnergyStored(),"FE");
            read(bus,level,position,tick,"energy_capacity_fe",energy.getMaxEnergyStored(),"FE");
        });
        target.getCapability(ForgeCapabilities.FLUID_HANDLER).ifPresent(fluid->{
            // Bound worst-case per-target sampling; empty tanks still count as
            // actual zero only if a real Forge fluid handler reported them.
            int count=Math.min(8,Math.max(0,fluid.getTanks()));
            for(int i=0;i<count;i++){
                var contents=fluid.getFluidInTank(i);
                int capacity=fluid.getTankCapacity(i);
                if(contents!=null && contents.getAmount()>=0)
                    read(bus,level,position,tick,"tank"+i+"_mb",contents.getAmount(),"mB");
                if(capacity>=0)
                    read(bus,level,position,tick,"tank"+i+"_capacity_mb",capacity,"mB");
            }
        });
    }

    private static void read(IcsSignalBus bus,ServerLevel level,BlockPos pos,long tick,
                             String metric,double value,String unit){
        if(Double.isFinite(value))
            bus.publish(IcsServerTelemetry.key(level,pos,metric),tick,value,unit);
    }
}
