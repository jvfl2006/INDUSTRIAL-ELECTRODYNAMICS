package io.github.jvfl2006.industrialelectrodynamics.ics;

import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.ModList;

/**
 * Passive, optional receiver for HBM RTTY numeric transmissions.
 * NOTHING in this class sends radio messages or invokes HBM controllers.
 *
 * The public FFA source exposes RTTYNetwork.listen(Level,String) returning
 * an object with timeStamp and signal. We check this API at runtime to avoid
 * a hard dependency on any specific HBM beta.2 binary.
 */
public final class IcsHbmRttyTelemetry {
    private static final String NETWORK="com.hbm_m.blockentity.network.radio.RTTYNetwork";
    private static volatile Method listen;
    private static volatile boolean attempted;
    private IcsHbmRttyTelemetry(){}

    public record NumericSample(long tick,double value) {}
    public static NumericSample numeric(long now,long signalTick,Object raw) {
        var decoded=IcsRadioNumber.decode(now,signalTick,raw);
        return decoded==null?null:new NumericSample(decoded.tick(),decoded.value());
    }

    private static Method listen(ClassLoader loader) {
        if(attempted)return listen;
        synchronized(IcsHbmRttyTelemetry.class) {
            if(!attempted){
                try{
                    Class<?> clazz=Class.forName(NETWORK,false,loader);
                    Method method=clazz.getMethod("listen",Level.class,String.class);
                    if(method.getReturnType().getName().equals(NETWORK+"$RttyChannel"))
                        listen=method;
                }catch(ReflectiveOperationException|LinkageError|SecurityException ignored){}
                attempted=true;
            }
        }
        return listen;
    }

    /** A real radio channel updates only at its original HBM transmission tick. */
    public static boolean observe(ServerLevel level,BlockPos receiver,String channel) {
        NumericSample number=readNumeric(level,channel);
        return number!=null && IcsServerTelemetry.bus(level).publish(
                IcsServerTelemetry.key(level,receiver,"rtty_value"),number.tick(),number.value(),"");
    }

    /** Per-frequency read without sharing a receiver-position key between instruments. */
    public static NumericSample readNumeric(ServerLevel level,String channel) {
        if(!level.getServer().isSameThread()||!ModList.get().isLoaded("hbm_m")
                ||channel==null||!channel.matches("[A-Za-z0-9_./:-]{1,48}"))return null;
        try{
            Method method=listen(level.getClass().getClassLoader());
            if(method==null)return null;
            Object entry=method.invoke(null,level,channel);
            if(entry==null)return null;
            var clazz=entry.getClass();
            long timestamp=clazz.getField("timeStamp").getLong(entry);
            Object signal=clazz.getField("signal").get(entry);
            NumericSample number=numeric(level.getGameTime(),timestamp,signal);
            return number;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){
            return null;
        }
    }
}
