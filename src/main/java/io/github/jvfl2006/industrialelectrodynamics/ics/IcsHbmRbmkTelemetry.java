package io.github.jvfl2006.industrialelectrodynamics.ics;

import java.lang.reflect.Field;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.fml.ModList;

/**
 * Optional, read-only inspection of the official HBM 0.3.0-beta.2 RBMK
 * console's *already scanned* column snapshot.
 *
 * The HBM console decides what reactor columns are visible. We do not walk
 * HBM reactor chunks, simulate heat/flux, activate an RBMK or send controls.
 * It is safe for beta variants lacking these public fields to simply return.
 */
public final class IcsHbmRbmkTelemetry {
    private static final String CLASS =
            "com.hbm_m.blockentity.machines.MachineRbmkConsoleBlockEntity";
    private record Binding(Class<?> console,Field columns,Field reactorOrigin,
                           Field fluxBuffer,Field data){}
    private static volatile Binding binding;
    private static volatile boolean attempted;
    private IcsHbmRbmkTelemetry(){}

    private static Binding binding(ClassLoader loader){
        if(attempted)return binding;
        synchronized(IcsHbmRbmkTelemetry.class){
            if(!attempted){
                try{
                    Class<?> console=Class.forName(CLASS,false,loader);
                    Field columns=console.getField("columns");
                    Field reactorOrigin=console.getField("reactorOrigin");
                    Field fluxBuffer=console.getField("fluxBuffer");
                    Class<?> column=columns.getType().getComponentType();
                    Field data=column.getField("data");
                    if(columns.getType().isArray()
                            &&data.getType().equals(CompoundTag.class)
                            &&fluxBuffer.getType().equals(int[].class)
                            &&reactorOrigin.getType().equals(BlockPos.class))
                        binding=new Binding(console,columns,reactorOrigin,fluxBuffer,data);
                }catch(ReflectiveOperationException|LinkageError|RuntimeException ignored){}
                attempted=true;
            }
        }
        return binding;
    }

    public static int observe(ServerLevel level,BlockPos pos){
        if(!level.getServer().isSameThread()||!ModList.get().isLoaded("hbm_m"))
            return 0;
        var chunk=level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        if(chunk==null)return 0;
        var entity=chunk.getBlockEntity(pos);
        if(entity==null||entity.isRemoved())return 0;
        var api=binding(entity.getClass().getClassLoader());
        if(api==null||!api.console().isInstance(entity))return 0;
        try{
            if(!(api.reactorOrigin().get(entity) instanceof BlockPos))return 0;
            Object raw=api.columns().get(entity);
            if(!(raw instanceof Object[] columns))return 0;
            double maximum=Double.NEGATIVE_INFINITY,mean=0;
            int scanned=0,heatCount=0,rods=0;
            for(int i=0;i<Math.min(columns.length,225);i++){
                Object column=columns[i];
                if(column==null)continue;
                scanned++;
                Object payload=api.data().get(column);
                if(!(payload instanceof CompoundTag data))continue;
                if(data.contains("heat",99)){
                    double value=data.getDouble("heat");
                    if(Double.isFinite(value)){
                        maximum=Math.max(maximum,value);
                        mean+=value;
                        heatCount++;
                    }
                }
                if(data.contains("level",99))rods++;
            }
            IcsSignalBus bus=IcsServerTelemetry.bus(level);
            long tick=level.getGameTime();
            int written=0;
            if(publish(bus,level,pos,tick,"hbm_console_columns",scanned))written++;
            if(publish(bus,level,pos,tick,"hbm_console_control_rods",rods))written++;
            if(heatCount>0){
                if(publish(bus,level,pos,tick,"hbm_console_max_heat",maximum))written++;
                if(publish(bus,level,pos,tick,"hbm_console_mean_heat",mean/heatCount))written++;
            }
            if(api.fluxBuffer().get(entity) instanceof int[] flux && flux.length>0){
                if(publish(bus,level,pos,tick,"hbm_console_flux",flux[flux.length-1]))written++;
            }
            return written;
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ignored){
            return 0;
        }
    }
    private static boolean publish(IcsSignalBus bus,ServerLevel level,BlockPos position,
                                   long tick,String metric,double value){
        return Double.isFinite(value)&&bus.publish(
                IcsServerTelemetry.key(level,position,metric),tick,value,"");
    }
}
