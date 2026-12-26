package io.github.jvfl2006.industrialelectrodynamics.ics;

import java.lang.reflect.Method;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.fml.ModList;

/** Adapter for the original HBM beta.2/beta.3 instrument entities. No cloned blocks or UI. */
public final class HbmNativePanelLink {
    private static final String RBMK="com.hbm_m.blockentity.machines.rbmk.RBMK";
    private static final String TORCH="com.hbm_m.blockentity.network.radio.RadioTorch";
    private static final String NETWORK="com.hbm_m.blockentity.network.radio.RTTYNetwork$RttyChannel";
    private static final Set<String> ARRAY_RECEIVERS=Set.of(RBMK+"GaugeBlockEntity",RBMK+"GraphBlockEntity",
        RBMK+"NumitronBlockEntity",RBMK+"IndicatorBlockEntity");
    private static final Set<String> SINGLE_RECEIVERS=Set.of(TORCH+"ReceiverBlockEntity",TORCH+"LogicBlockEntity");
    private static final Set<String> CONTROL_ARRAY_SENDERS=Set.of(RBMK+"KeyPadBlockEntity",RBMK+"LeverBlockEntity");
    private static final Set<String> CONTROL_SINGLE_SENDERS=Set.of(TORCH+"SenderBlockEntity");

    private static volatile java.lang.reflect.Constructor<?> ctor;
    private static volatile boolean hookSeen, hookBroadcastSeen;
    private static volatile java.lang.reflect.Field stamp,signal;
    private HbmNativePanelLink(){}

    public static int capacity(BlockEntity target){
        if(target==null||target.isRemoved()||!ModList.get().isLoaded("hbm_m"))return 0;
        String name=target.getClass().getName();
        if(SINGLE_RECEIVERS.contains(name)||CONTROL_SINGLE_SENDERS.contains(name))return 1;
        if(!ARRAY_RECEIVERS.contains(name)&&!CONTROL_ARRAY_SENDERS.contains(name))return 0;
        try{
            Object channels=target.getClass().getField("channel").get(target);
            return channels instanceof String[] array?Math.min(6,array.length):0;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){return 0;}
    }

    public static boolean isControlPanel(BlockEntity target){
        if(target==null||target.isRemoved())return false;
        String name=target.getClass().getName();
        return CONTROL_ARRAY_SENDERS.contains(name)||CONTROL_SINGLE_SENDERS.contains(name);
    }

    /** Invoke HBM's own server-side configuration and synchronization method for read instruments. */
    public static boolean bind(ServerLevel level,BlockEntity target,UUID owner,String name,int slot){
        if(!level.getServer().isSameThread()||target==null||target.getLevel()!=level||owner==null||name==null)return false;
        if(isControlPanel(target))return false;
        int count=capacity(target);if(slot<0||slot>=count)return false;
        boolean clear=name.isEmpty();
        if(!clear&&UniversalLinkChannels.get(level).ownedEntry(owner,name)==null)return false;
        String alias=clear?"":HbmVirtualChannelId.of(owner,name);
        if(!clear&&!hookSeen){
            // Probe native listen itself: an optional mixin not installed must not report a successful link.
            try{
                Class<?> network=Class.forName("com.hbm_m.blockentity.network.radio.RTTYNetwork",false,target.getClass().getClassLoader());
                network.getMethod("listen",Level.class,String.class).invoke(null,level,alias);
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){return false;}
            if(!hookSeen)return false;
        }
        try{
            var channel=target.getClass().getField("channel");
            boolean array=ARRAY_RECEIVERS.contains(target.getClass().getName());
            String previous=array?((String[])channel.get(target))[slot]:(String)channel.get(target);
            // Do not silently clear an unrelated native HBM frequency.
            if(clear&&!HbmVirtualChannelId.anyReserved(previous))return false;
            CompoundTag config=new CompoundTag();
            config.putString(array?"channel"+slot:"channel",alias);
            if(array&&!clear){
                config.putBoolean("active"+slot,true);
                var reading=UniversalLinkChannels.get(level).reading(owner,name,level.getGameTime());
                String unit=reading==null?"":reading.unit();
                config.putString("ulabel"+slot,unit.isEmpty()?name:name+" ["+unit+"]");
            }
            Method apply=target.getClass().getMethod("receiveControl",CompoundTag.class);
            apply.invoke(target,config);
            String actual=array?((String[])channel.get(target))[slot]:(String)channel.get(target);
            return alias.equals(actual);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){return false;}
    }

    /** Bind a native HBM KeyPad, Lever, or RadioTorchSender to a virtual control channel (iedc.*). */
    public static boolean bindControl(ServerLevel level,BlockEntity target,UUID owner,String name,int slot){
        if(!level.getServer().isSameThread()||target==null||target.getLevel()!=level||owner==null||name==null)return false;
        if(!isControlPanel(target))return false;
        int count=capacity(target);if(slot<0||slot>=count)return false;
        boolean clear=name.isEmpty();
        if(!clear&&UniversalLinkChannels.get(level).ownedControl(owner,name)==null)return false;
        String alias=clear?"":HbmVirtualChannelId.controlOf(owner,name);
        if(!clear&&!hookBroadcastSeen){
            try{
                Class<?> network=Class.forName("com.hbm_m.blockentity.network.radio.RTTYNetwork",false,target.getClass().getClassLoader());
                network.getMethod("broadcast",Level.class,String.class,Object.class).invoke(null,level,alias,"__probe__");
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){return false;}
            if(!hookBroadcastSeen)return false;
        }
        try{
            String clsName=target.getClass().getName();
            var channel=target.getClass().getField("channel");
            boolean array=CONTROL_ARRAY_SENDERS.contains(clsName);
            String previous=array?((String[])channel.get(target))[slot]:(String)channel.get(target);
            if(clear&&!HbmVirtualChannelId.anyReserved(previous))return false;
            CompoundTag config=new CompoundTag();
            config.putString(array?"channel"+slot:"channel",alias);
            if(array&&!clear){
                config.putBoolean("active"+slot,true);
                config.putString("ulabel"+slot,name);
                if(clsName.endsWith("KeyPadBlockEntity")){
                    config.putString("command"+slot,"1");
                    config.putBoolean("polling"+slot,false);
                }else if(clsName.endsWith("LeverBlockEntity")){
                    config.putString("commandOn"+slot,"1");
                    config.putString("commandOff"+slot,"0");
                    config.putBoolean("lpolling"+slot,false);
                }
            }else if(!array&&!clear){
                config.putBoolean("polling",false);
            }
            Method apply=target.getClass().getMethod("receiveControl",CompoundTag.class);
            apply.invoke(target,config);
            String actual=array?((String[])channel.get(target))[slot]:(String)channel.get(target);
            return alias.equals(actual);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){return false;}
    }

    /** Called only by the optional native RTTY listen hook. A null is offline, never a fake zero. */
    public static Object radio(Level world,String alias){
        if(!(world instanceof ServerLevel level)||!level.getServer().isSameThread())return null;
        hookSeen=true;
        try{
            var reading=UniversalLinkChannels.get(level).radioReading(level,alias);
            if(reading==null||reading.quality()!=IcsSignalBus.Quality.GOOD||reading.value().isEmpty())return null;
            double value=reading.value().getAsDouble();if(!Double.isFinite(value))return null;
            if(ctor==null){
                Class<?> type=Class.forName(NETWORK,false,HbmNativePanelLink.class.getClassLoader());
                var c=type.getConstructor();var t=type.getField("timeStamp");var s=type.getField("signal");
                stamp=t;signal=s;ctor=c;
            }
            Object row=ctor.newInstance();
            // This is delivery time for a quality-checked cached observation, not a new measurement.
            stamp.setLong(row,level.getGameTime());
            signal.set(row,HbmVirtualChannelId.wireValue(value));
            return row;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){return null;}
    }

    /** Called only by the optional native RTTY broadcast hook for reserved iedc.* control aliases. */
    public static void controlBroadcast(Level world,String alias,Object payload){
        if(!(world instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        hookBroadcastSeen=true;
        if("__probe__".equals(payload))return;
        try{
            UniversalLinkChannels.get(level).dispatchControlAlias(level,alias,payload);
        }catch(RuntimeException|LinkageError ignored){}
    }

    /** The native buttons' actual current state is cheap to read, so a short press
     * need not wait for a full 256-channel telemetry sweep at a display poll. */
    static IcsSignalBus.Reading inputReading(ServerLevel level,BlockPos pos,String metric){
        if(!metric.matches("(button|lever)_[1-6]"))return null;
        var chunk=level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        if(chunk==null)return null;
        var target=chunk.getBlockEntity(pos);if(target==null||target.isRemoved())return null;
        boolean button=metric.startsWith("button_");
        if(!target.getClass().getName().equals(RBMK+(button?"KeyPadBlockEntity":"LeverBlockEntity")))return null;
        int index=metric.charAt(metric.length()-1)-'1';
        try{
            boolean[] values=(boolean[])target.getClass().getField(button?"isPressed":"state").get(target);
            boolean[] active=(boolean[])target.getClass().getField("unitActive").get(target);
            if(index>=values.length||index>=active.length||!active[index])return null;
            return new IcsSignalBus.Reading(level.getGameTime(),java.util.OptionalDouble.of(values[index]?1:0),"bool",IcsSignalBus.Quality.GOOD);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){return null;}
    }

    /** Original HBM buttons/levers are SOURCES, not numerical receivers.
     * Their own native click/command behavior is never intercepted. */
    public static void observeInputs(ServerLevel level,BlockPos pos){
        if(!ModList.get().isLoaded("hbm_m")||!level.getServer().isSameThread())return;
        var chunk=level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        if(chunk==null)return;
        BlockEntity target=chunk.getBlockEntity(pos);if(target==null||target.isRemoved())return;
        String type=target.getClass().getName();
        String field,metric;
        if(type.equals(RBMK+"KeyPadBlockEntity")){field="isPressed";metric="button";}
        else if(type.equals(RBMK+"LeverBlockEntity")){field="state";metric="lever";}
        else return;
        try{
            boolean[] values=(boolean[])target.getClass().getField(field).get(target);
            boolean[] active=(boolean[])target.getClass().getField("unitActive").get(target);
            var bus=IcsServerTelemetry.bus(level);
            for(int i=0;i<Math.min(6,Math.min(values.length,active.length));i++)if(active[i])
                bus.publish(IcsServerTelemetry.key(level,pos,metric+"_"+(i+1)),level.getGameTime(),values[i]?1:0,"bool");
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
    }
}
