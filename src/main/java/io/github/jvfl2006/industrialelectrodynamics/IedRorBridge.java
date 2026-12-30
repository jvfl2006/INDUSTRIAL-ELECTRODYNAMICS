package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.base.IedBaseBlockEntity;
import io.github.jvfl2006.industrialelectrodynamics.mechanics.MechanicalEndpoint;
import io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.LeviathanPartEntity;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.capabilities.ForgeCapabilities;

/**
 * Original HBM ROR protocol, backed by ACTUAL IED state, no invented screens
 * or messages, no network broadcaster and no simulation-side reads/writes.
 * Called exclusively by the opt-in HBM interface mixin.
 */
public final class IedRorBridge {
    private static final String VALUE="VAL:", FUNCTION="FUN:";
    private static final int MAX_METRICS=96;
    private record Cached(long tick, CompoundTag values){}
    private static final Map<IedBaseBlockEntity,Cached> CACHE =
        Collections.synchronizedMap(new WeakHashMap<>());
    private static final Set<String> NOT_TELEMETRY=Set.of(
        "schema","version","revision","token","id","x","y","z",
        "maxx","minx","maxy","miny","maxz","minz","sourceTick"
    );
    private IedRorBridge(){}

    private static CompoundTag snapshot(IedBaseBlockEntity device){
        if(!(device.getLevel() instanceof ServerLevel server)
           ||device.isRemoved()||!server.getServer().isSameThread()
           ||!server.hasChunkAt(device.getBlockPos()))return new CompoundTag();
        long tick=server.getGameTime();
        Cached cached=CACHE.get(device);
        if(cached!=null&&cached.tick()==tick)return cached.values();
        CompoundTag values=new CompoundTag();
        try{
            if(device instanceof LeviathanPartEntity turbine){
                values=turbine.rorTelemetry();
            }else if(device instanceof IedDeviceBlockEntity view){
                String type=view.nativeDeviceType();
                if(type!=null&&!type.equals("supervisor")&&!type.startsWith("coil:")
                        &&!type.startsWith("conductor:")&&NativeAuthorityRuntime.suppressed(server)){
                    CompoundTag panel=NativeAuthorityRuntime.livePanel(server,view);
                    if(panel!=null&&!panel.getBoolean("numericalSuspended")){
                        values=numericSnapshot(panel);
                    }
                }
            }
            // For auxiliary machines that have a real Forge Energy / Fluid
            // capability but no native electrical panel, publish actual
            // quantities only. Never probe fill/drain or extract energy.
            if(values.isEmpty() && !(device instanceof LeviathanPartEntity)){
                values=capabilitySnapshot(device);
            }
            if(device instanceof MechanicalEndpoint shaft){
                double rpm=shaft.coupledRpm();
                if(Double.isFinite(rpm))values.putDouble("shaft_rpm",rpm);
            }
        }catch(RuntimeException|LinkageError exception){
            values=new CompoundTag(); // unloaded, failed or incompatible: no fake zero
        }
        CACHE.put(device,new Cached(tick,values));
        return values;
    }

    /** Numeric process tags only. Values are taken from current authoritative
     * native panels, never persisted seeds, static ratings or simulator copies. */
    static CompoundTag numericSnapshot(CompoundTag panel){
        CompoundTag result=new CompoundTag();
        String kind=panel.getString("kind");
        TreeSet<String> keys=new TreeSet<>(panel.getAllKeys());
        int count=0;
        for(String key:keys){
            if(count>=MAX_METRICS)break;
            if(!key.matches("[a-z][a-zA-Z0-9_]{0,47}")||NOT_TELEMETRY.contains(key))continue;
            if(!panel.contains(key,99))continue;
            if((kind.equals("grid")&&!panel.getBoolean("measured")
                 &&Set.of("vrms","irms","watts","frequency").contains(key))
                ||(kind.equals("transformer")&&key.matches("p[vipsf]|ppf")
                   &&!panel.getBoolean("pmeasured"))
                ||(kind.equals("transformer")&&key.matches("s[vipsf]|spf")
                   &&!panel.getBoolean("smeasured"))
                ||(kind.equals("phase")&&!panel.getBoolean("lineMeasured")
                   &&Set.of("vab","vbc","vca","totalW","totalVA","totalPF","neutral","unbalance").contains(key))
                ||(kind.equals("converter")&&!panel.getBoolean("measured")
                   &&Set.of("ab","bc","ca","outputW").contains(key)))continue;
            double value=panel.getDouble(key);
            if(Double.isFinite(value)){result.putDouble(key.toLowerCase(Locale.ROOT),value);count++;}
        }
        return result;
    }

    private static CompoundTag capabilitySnapshot(IedBaseBlockEntity device){
        var result=new CompoundTag();
        device.getCapability(ForgeCapabilities.ENERGY).ifPresent(energy->{
            result.putDouble("energy_fe",energy.getEnergyStored());
            result.putDouble("energy_capacity_fe",energy.getMaxEnergyStored());
        });
        device.getCapability(ForgeCapabilities.FLUID_HANDLER).ifPresent(fluid->{
            for(int i=0;i<Math.min(8,Math.max(0,fluid.getTanks()));i++){
                var stack=fluid.getFluidInTank(i);
                int cap=fluid.getTankCapacity(i);
                if(stack!=null&&!stack.isEmpty())result.putDouble("tank"+i+"_mb",stack.getAmount());
                else if(stack!=null)result.putDouble("tank"+i+"_mb",0);
                if(cap>=0)result.putDouble("tank"+i+"_capacity_mb",cap);
            }
        });
        return result;
    }

    private static boolean radioControlEnabled(IedBaseBlockEntity device){
        return device instanceof LeviathanPartEntity turbine
            ? turbine.rorControlAllowed() : device.rorControlEnabled();
    }

    public static String[] functions(IedBaseBlockEntity device){
        CompoundTag values=snapshot(device);
        ArrayList<String> list=new ArrayList<>();
        for(String metric:new TreeSet<>(values.getAllKeys())){
            if(metric.matches("[a-z][a-z0-9_]{0,47}")&&values.contains(metric,99))
                list.add(VALUE+metric);
        }
        if(radioControlEnabled(device)){
            if(device instanceof LeviathanPartEntity){
                list.addAll(Arrays.asList(
                    FUNCTION+"trip",FUNCTION+"stop",FUNCTION+"reset_trip",
                    FUNCTION+"shaft_brake!on|off",FUNCTION+"vent_inlet",FUNCTION+"vent_exhaust",
                    FUNCTION+"set_opening!percent (0-100)",FUNCTION+"set_target_rpm!rpm (0-1600)",
                    FUNCTION+"brake_on",FUNCTION+"brake_off"));
            }else if(device instanceof GeneratorElectricalEntity gen){
                String type=gen.nativeDeviceType();
                if(EmbeddedGeneratorDevices.acOutput(type)){
                    list.add(FUNCTION+"enable");
                    list.add(FUNCTION+"disable");
                    list.add(FUNCTION+"reset_trip");
                }else if(EmbeddedGeneratorDevices.RHEOSTAT.equals(type)){
                    list.add(FUNCTION+"step_rheostat");
                }else if(EmbeddedGeneratorDevices.CARBON.equals(type)){
                    list.add(FUNCTION+"step_trim");
                }
            }else if(device instanceof NativeCabinetEntity cab&&"protection:SYNC".equals(cab.nativeDeviceType())){
                list.add(FUNCTION+"arm");
                list.add(FUNCTION+"close");
                list.add(FUNCTION+"open");
                list.add(FUNCTION+"reset");
            }else if(device instanceof IedSourceControl){
                list.add(FUNCTION+"enable");
                list.add(FUNCTION+"disable");
            }else if(device instanceof NativeGridEntity grid
                   &&NativeAuthorityRuntime.supportsSwitchControl(grid.nativeDeviceType())){
                list.add(FUNCTION+"open");
                list.add(FUNCTION+"close");
            }
        }
        return list.toArray(String[]::new);
    }

    public static String read(IedBaseBlockEntity device,String requested){
        if(requested==null||!requested.regionMatches(true,0,VALUE,0,VALUE.length()))
            return null;
        String key=requested.substring(VALUE.length()).toLowerCase(Locale.ROOT);
        if(!key.matches("[a-z][a-z0-9_]{0,47}"))return null;
        CompoundTag values=snapshot(device);
        if(!values.contains(key,99))return null;
        double value=values.getDouble(key);
        return Double.isFinite(value)?Double.toString(value):null;
    }

    public static String command(IedBaseBlockEntity device,String name,String[] params){
        if(name==null||!name.regionMatches(true,0,FUNCTION,0,FUNCTION.length()))
            return "Exception: Invalid ROR function";
        if(!radioControlEnabled(device))return "Exception: IED radio control is disabled";
        if(!(device.getLevel() instanceof ServerLevel server)
           ||device.isRemoved()||!server.getServer().isSameThread()
           ||!server.hasChunkAt(device.getBlockPos()))
            return "Exception: Offline IED machine";
        if(params==null||(params.length!=0&&!(device instanceof LeviathanPartEntity&&params.length<=1)))
            return "Exception: Unexpected ROR parameters";
        String action=name.substring(FUNCTION.length()).trim().toLowerCase(Locale.ROOT);
        try{
            boolean handled;
            if(device instanceof LeviathanPartEntity turbine){
                handled=turbine.rorCommand(action,params);
            }else if(device instanceof GeneratorElectricalEntity gen){
                String type=gen.nativeDeviceType();
                if(EmbeddedGeneratorDevices.acOutput(type)){
                    handled=switch(action){
                        case "enable","disable"->configureAcCollector(server,gen,"enable".equals(action),false);
                        case "reset_trip"->configureAcCollector(server,gen,false,true);
                        default->false;
                    };
                }else if(EmbeddedGeneratorDevices.RHEOSTAT.equals(type)&&"step_rheostat".equals(action)){
                    gen.adjustRheostat(server);
                    handled=true;
                }else if(EmbeddedGeneratorDevices.CARBON.equals(type)&&"step_trim".equals(action)){
                    gen.adjustTrim(server);
                    handled=true;
                }else handled=false;
            }else if(device instanceof NativeCabinetEntity cab&&"protection:SYNC".equals(cab.nativeDeviceType())){
                if(NativeAuthorityRuntime.suppressed(server)&&(action.equals("arm")||action.equals("close")||action.equals("open")||action.equals("reset"))){
                    CompoundTag cfg=new CompoundTag();
                    cfg.putBoolean(action,true);
                    handled=NativeAuthorityRuntime.configureFamily(server,cab,cfg);
                }else handled=false;
            }else if(device instanceof IedSourceControl source){
                handled=switch(action){
                    case "enable"->{source.setEnabled(true);yield true;}
                    case "disable"->{source.setEnabled(false);yield true;}
                    default->false;
                };
            }else if(device instanceof NativeGridEntity grid
                    &&NativeAuthorityRuntime.supportsSwitchControl(grid.nativeDeviceType())){
                handled=switch(action){
                    case "open"->{grid.rorSetClosed(false);yield true;}
                    case "close"->{grid.rorSetClosed(true);yield true;}
                    default->false;
                };
            }else handled=false;
            if(!handled)return "Exception: Unsupported or refused IED radio operation";
            CACHE.remove(device);
            device.setChanged();
            return "OK";
        }catch(RuntimeException|LinkageError error){
            return "Exception: IED machine rejected "+action;
        }
    }

    private static boolean configureAcCollector(ServerLevel server,GeneratorElectricalEntity gen,boolean enable,boolean reset){
        if(!NativeAuthorityRuntime.suppressed(server))return false;
        CompoundTag panel=NativeAuthorityRuntime.livePanel(server,gen);
        if(panel==null||panel.getBoolean("numericalSuspended"))return false;
        CompoundTag cfg=new CompoundTag();
        if(reset){
            cfg.putBoolean("reset",true);
        }else{
            cfg.putInt("poles",panel.contains("poles",99)?panel.getInt("poles"):4);
            cfg.putDouble("voltageLimit",panel.contains("voltageLimit",99)?panel.getDouble("voltageLimit"):25000);
            cfg.putDouble("currentLimit",panel.contains("currentLimit",99)?panel.getDouble("currentLimit"):2000);
            if(panel.contains("temperatureLimit",99))cfg.putDouble("temperatureLimit",panel.getDouble("temperatureLimit"));
            cfg.putBoolean("enabled",enable);
        }
        return NativeAuthorityRuntime.configureFamily(server,gen,cfg);
    }
}
