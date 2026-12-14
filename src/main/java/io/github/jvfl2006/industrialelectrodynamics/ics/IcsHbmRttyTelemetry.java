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
        if(now<0 || signalTick<0 || signalTick>now || now-signalTick>IcsSignalBus.STALE_AFTER_TICKS
                || raw==null) return null;
        String text=String.valueOf(raw);
        if(text.length()==0 || text.length()>48) return null;
        try{
            double value=Double.parseDouble(text.trim());
            return Double.isFinite(value)?new NumericSample(signalTick,value):null;
        }catch(NumberFormatException ignored){return null;}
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
        if(!level.getServer().isSameThread()||!ModList.get().isLoaded("hbm_m")
                ||channel==null||!channel.matches("[A-Za-z0-9_./:-]{1,48}"))return false;
        try{
            Method method=listen(level.getClass().getClassLoader());
            if(method==null)return false;
            Object entry=method.invoke(null,level,channel);
            if(entry==null)return false;
            var clazz=entry.getClass();
            long timestamp=clazz.getField("timeStamp").getLong(entry);
            Object signal=clazz.getField("signal").get(entry);
            NumericSample number=numeric(level.getGameTime(),timestamp,signal);
            return number!=null && IcsServerTelemetry.bus(level).publish(
                    IcsServerTelemetry.key(level,receiver,"rtty_value"),
                    number.tick(),number.value(),"");
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){
            // No fake zero or synthetic keepalive for absent or stale channel.
            return false;
        }
    }
}
