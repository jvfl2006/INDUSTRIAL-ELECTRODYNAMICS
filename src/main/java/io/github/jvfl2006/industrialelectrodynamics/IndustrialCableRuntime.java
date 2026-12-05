package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;
import org.patryk3211.powergrid.electricity.wire.BaseWireEntity;
import org.patryk3211.powergrid.electricity.wire.HangingWireEntity;
import org.patryk3211.powergrid.electricity.wire.WireEntity;
import org.patryk3211.powergrid.electricity.sim.special.TransmissionLinePart;

/** Bridge between IED physical cable profiles and the existing PG graph.
 * Only new IED items are affected. Original wires and saved IDs remain unchanged. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class IndustrialCableRuntime {
    private static final Map<ServerLevel,Map<Integer,BaseWireEntity>> LOADED=new WeakHashMap<>();
    @SubscribeEvent public static void join(EntityJoinLevelEvent ev){
        if(ev.getLevel() instanceof ServerLevel l&&ev.getEntity() instanceof BaseWireEntity w&&captureProfile(w)!=null)
            LOADED.computeIfAbsent(l,k->new HashMap<>()).put(w.getId(),w);
    }
    @SubscribeEvent public static void leave(EntityLeaveLevelEvent ev){
        if(ev.getLevel() instanceof ServerLevel l&&ev.getEntity() instanceof BaseWireEntity){
            var m=LOADED.get(l);if(m!=null)m.remove(ev.getEntity().getId());
        }
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload ev){
        if(ev.getLevel() instanceof ServerLevel l)LOADED.remove(l);
    }
    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent ev){
        if(ev.phase!=TickEvent.Phase.END||!(ev.level instanceof ServerLevel l))return;
        if(NativeAuthorityRuntime.suppressed(l))return;
        var m=LOADED.get(l);if(m==null)return;
        for(var cable:List.copyOf(m.values()))update(cable);
    }
    static java.util.List<BaseWireEntity> residentLegacyCables(ServerLevel l){var m=LOADED.get(l);return m==null?List.of():List.copyOf(m.values());}
    /** Read-only diagnostics for the in-world acceptance test. */
    static java.util.List<String> report(ServerLevel level,Vec3 origin){
        var map=LOADED.get(level);
        if(map==null)return List.of("No loaded IED cables.");
        var nearby=map.values().stream().filter(w->w.isAlive()&&w.getWireEntry()!=null&&profile(w)!=null)
            .filter(w->w.position().distanceToSqr(origin)<=128*128)
            .sorted(Comparator.comparingDouble(w->w.position().distanceToSqr(origin))).limit(8).toList();
        if(nearby.isEmpty())return List.of("No IED cable midpoints within 128 blocks.");
        var lines=new ArrayList<String>();
        for(var cable:nearby){
            var p=profile(cable);var wire=cable instanceof WireEntity entity?entity.getWire():null;
            double expected=resistance(cable,p);
            String solved=wire==null?"disconnected":!wire.isConverged()?"not converged":
                String.format(Locale.ROOT,"I=%+.4f A | drop=%+.5f V | P=%.5f W",wire.current(),wire.potentialDifference(),wire.current()*wire.current()*wire.getResistance());
            lines.add(String.format(Locale.ROOT,"%s #%d | %.3f m | %.2f C | model R=%.7f ohm | solver R=%s | %s | %s",
                p.id,cable.getId(),length(cable,p),cable.getTemperature(),expected,
                wire==null?"n/a":String.format(Locale.ROOT,"%.7f",wire.getResistance()),
                p.insulated?(failed(cable)?"insulation FAILED":"insulated"):"bare",solved));
        }
        return lines;
    }
    public static final String FAILED="ied_cable_insulation_failed";
    public static final String CONDUCTOR_FAILED="ied_cable_conductor_failed";
    private IndustrialCableRuntime(){}
    public static CableProfile profile(BaseWireEntity cable){
        return cable.getItem() instanceof IndustrialCableItem item?item.profile:null;
    }
    /** Read old IED variants without enabling industrial resistance overrides. */
    public static CableProfile captureProfile(BaseWireEntity cable){
        var p=profile(cable);if(p!=null)return p;
        if(cable.getItem()==null)return null;
        var id=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(cable.getItem());
        for(var legacy:CableProfile.values())if(legacy.legacy()&&id.getNamespace().equals("industrialelectrodynamics")&&id.getPath().equals(legacy.id))return legacy;
        return null;
    }
    public static double length(BaseWireEntity cable,CableProfile profile){
        if(cable instanceof HangingWireEntity h){
            Vec3 a=h.terminalPos1,b=h.terminalPos2;
            // makeWire may run before the hanging entity has initialised its geometry.
            if((a==null||b==null)&&h.getEndpoint1()!=null&&h.getEndpoint2()!=null
                &&h.getEndpoint1().isValid(h.level())&&h.getEndpoint2().isValid(h.level())){
                a=h.getEndpoint1().getExactPosition(h.level());b=h.getEndpoint2().getExactPosition(h.level());
            }
            if(a!=null&&b!=null){
                double horizontal=Math.hypot(b.x-a.x,b.z-a.z);
                var entry=cable.getWireEntry();
                if(entry!=null){
                    double value=profile.sagLength(horizontal,b.y-a.y,entry.horizontalCoefficient(),entry.verticalCoefficient());
                    if(Double.isFinite(value)&&value>0)return value;
                }
            }
        }
        if(cable instanceof org.patryk3211.powergrid.electricity.wire.BlockWireEntity routed&&routed.getTotalLength()>0)return routed.getTotalLength();
        // Fallback if geometry is not yet available. Exact routed geometry
        // is a separate adapter milestone; one item currently represents two metres.
        var entry=cable.getWireEntry();
        double itemsPerMeter=entry==null?.5:entry.itemsPerMeter();
        return Math.max(0.01,Math.max(1,cable.getWireCount())/Math.max(.001,itemsPerMeter));
    }
    public static float resistance(BaseWireEntity cable,CableProfile profile){
        if(cable.getPersistentData().getBoolean(CONDUCTOR_FAILED))return (float)io.github.jvfl2006.industrialelectrodynamics.physics.RemoteCableThermal.OPEN_R;
        double temp=cable.getTemperature();
        if(!Double.isFinite(temp))temp=20;
        return (float)profile.resistance(length(cable,profile),temp);
    }
    public static boolean failed(BaseWireEntity cable){
        return cable.getPersistentData().getBoolean(FAILED);
    }
    public static void update(BaseWireEntity cable){
        if(cable.level().isClientSide||!cable.isAlive())return;
        CableProfile profile=profile(cable);
        if(profile==null||cable.getWireEntry()==null)return;
        if(cable.getPersistentData().getBoolean(CONDUCTOR_FAILED)){PowerGridCableAccess.INSTANCE.removeFailedConductor(cable);return;}
        if(profile==CableProfile.IED_COPPER_16_INSULATED&&(failed(cable)||io.github.jvfl2006.industrialelectrodynamics.physics.CableInsulationState.failedAfterHeating(profile,false,cable.getTemperature()))){
            // Distinct bare item identity persists across drops, cuts and reinstallation.
            // Same section and resistance; no replacement of the installed graph edge.
            var bare=LabRegistry.GRID_ITEMS.get(CableProfile.IED_COPPER_16_BARE.id).get();
            cable.setItem(bare,cable.getWireCount());
            cable.getPersistentData().putBoolean(FAILED,true);
            cable.sendExtraData();
            profile=CableProfile.IED_COPPER_16_BARE;
        }
        var selectedProfile=profile;
        PowerGridCableAccess.INSTANCE.updateResistance(cable,()->resistance(cable,selectedProfile));
    }
}
