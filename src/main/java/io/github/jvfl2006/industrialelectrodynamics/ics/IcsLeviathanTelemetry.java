package io.github.jvfl2006.industrialelectrodynamics.ics;
import io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.LeviathanPartEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Reads the already formed turbine via its narrow telemetry snapshot, from any linked part. */
public final class IcsLeviathanTelemetry {
    private IcsLeviathanTelemetry(){}
    public static void observe(ServerLevel level,BlockPos pos){
        if(!level.getServer().isSameThread())return;
        var chunk=level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        if(chunk==null||!(chunk.getBlockEntity(pos) instanceof LeviathanPartEntity turbine)||turbine.isRemoved())return;
        var tag=turbine.rorTelemetry();
        var bus=IcsServerTelemetry.bus(level);
        long now=level.getGameTime();
        for(String key:new String[]{"rpm","target_rpm","opening","power_w","shaft_load","steam_flow","inlet_mb","exhaust_mb","inlet_capacity_mb","exhaust_capacity_mb","tripped","maintenance","shaft_brake","vent_exhaust","vent_inlet"}){
            if(!tag.contains(key,99))continue;
            double value=tag.getDouble(key);
            if(!Double.isFinite(value))continue;
            String unit=key.endsWith("_mb")?"mB":key.equals("power_w")?"W":key.endsWith("rpm")?"rpm":
                key.equals("opening")||key.equals("shaft_load")||key.equals("steam_flow")?"%":"bool";
            bus.publish(IcsServerTelemetry.key(level,pos,key),now,value,unit);
        }
    }
}
