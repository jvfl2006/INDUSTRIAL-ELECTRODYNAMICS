package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.LeviathanSteamCircuit;
import io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.LeviathanWorldOperation;
import io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.SteamGrade;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Read-only recording bridge for Forge fluid capabilities and Leviathan physics.
 * Never performs a transfer and never changes a simulation's state.
 * All calls occur on the owning server thread; a separate session belongs to each dimension.
 */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class ElectricalDiagnosticObserver {
    public enum Scope {
        ALL, STEAM, MECHANICAL, ELECTRICAL, THERMAL;
        boolean includes(Scope requested){return this==ALL||this==requested;}
    }
    private record Session(ElectricalTimeline timeline,Scope scope,boolean gridClock,long firstTick){}
    private static final Map<ServerLevel,Session> ACTIVE=new IdentityHashMap<>();
    private ElectricalDiagnosticObserver(){}
    static void begin(ServerLevel level,ElectricalTimeline timeline,Scope scope,boolean gridClock){
        if(isRunning(level))throw new IllegalStateException("diagnostic recording already running in dimension");
        ACTIVE.put(level,new Session(timeline,scope,gridClock,level.getGameTime()));
    }
    static boolean isRunning(ServerLevel level){
        Session old=ACTIVE.get(level);
        if(old==null)return false;
        if(old.timeline.closed()){ACTIVE.remove(level);return false;}
        return true;
    }
    public static boolean active(Level world,Scope desired){
        if(!(world instanceof ServerLevel level)||!level.getServer().isSameThread())return false;
        Session session=ACTIVE.get(level);
        return session!=null&&!session.timeline.closed()&&session.scope.includes(desired);
    }
    public static void fluid(Level world,BlockPos port,String details){
        if(!active(world,Scope.STEAM))return;
        ServerLevel level=(ServerLevel)world;
        Session session=ACTIVE.get(level);
        session.timeline.line("FLUID tick="+level.getGameTime()+" pos="+port.toShortString()+" "+details);
    }
    private static long mass(LeviathanSteamCircuit.Snapshot s){
        long inlet=s.inletGrade()==null?0:s.inletGrade().massUnits(s.inletMb());
        long exhaust=s.exhaustGrade()==null?0:s.exhaustGrade().massUnits(s.exhaustMb());
        return inlet+exhaust;
    }
    public static void leviathan(Level world,BlockPos pos,LeviathanWorldOperation turbine,
                                 LeviathanSteamCircuit.Snapshot before,LeviathanSteamCircuit.Snapshot after){
        if(!(world instanceof ServerLevel level)||!level.getServer().isSameThread())return;
        Session session=ACTIVE.get(level);
        if(session==null||session.timeline.closed()||
           !(session.scope.includes(Scope.STEAM)||session.scope.includes(Scope.MECHANICAL)||session.scope.includes(Scope.THERMAL)))return;
        long delta=mass(after)-mass(before);
        session.timeline.line("LEVIATHAN tick="+level.getGameTime()+" pos="+pos.toShortString()
                +" "+turbine.diagnosticSummary()
                +" inlet_before="+before.inletGrade()+":"+before.inletMb()
                +" inlet_after="+after.inletGrade()+":"+after.inletMb()
                +" exhaust_before="+before.exhaustGrade()+":"+before.exhaustMb()
                +" exhaust_after="+after.exhaustGrade()+":"+after.exhaustMb()
                +" mass_before="+mass(before)+" mass_after="+mass(after)
                +" mass_delta_units="+delta+" rev_before="+before.revision()+" rev_after="+after.revision());
        if(delta!=0&&session.scope.includes(Scope.STEAM))
            session.timeline.line("ALERT INTERNAL_STEAM_MASS_IMBALANCE tick="+level.getGameTime()
                    +" pos="+pos.toShortString()+" delta_units="+delta);
    }
    @SubscribeEvent public static void onWorldTick(TickEvent.LevelTickEvent event){
        if(event.phase!=TickEvent.Phase.END||!(event.level instanceof ServerLevel level))return;
        Session session=ACTIVE.get(level);
        if(session==null)return;
        if(session.timeline.closed()){ACTIVE.remove(level);return;}
        // Electrical grid owns its existing timeline clock; don't double-count ticks.
        if(!session.gridClock&&level.getGameTime()>=session.firstTick)
            session.timeline.tickEnd(level.getGameTime(),"scope="+session.scope.name());
        if(session.timeline.closed())ACTIVE.remove(level);
    }
    @SubscribeEvent public static void onUnload(LevelEvent.Unload event){
        if(!(event.getLevel() instanceof ServerLevel level))return;
        Session session=ACTIVE.remove(level);
        if(session!=null&&!session.timeline.closed())session.timeline.finish("PARTIAL: dimension unloaded");
    }
}
