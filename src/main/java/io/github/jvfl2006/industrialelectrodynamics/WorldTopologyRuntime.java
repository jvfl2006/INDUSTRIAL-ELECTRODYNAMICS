package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Backend-neutral topology entry point. Committed IED topology never queries
 * the compatibility observer or overwrites the old migration catalogue. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class WorldTopologyRuntime {
    public static void changed(ServerLevel level){
        if(!level.getServer().isSameThread()||NativeAuthorityRuntime.durableOwns(level))return;
        NativeAuthorityRuntime.legacyTopologyChanged(level);
    }
    static String status(ServerLevel level){
        if(!level.getServer().isSameThread())throw new IllegalStateException("server thread required");
        if(NativeAuthorityRuntime.suppressed(level)){
            var grid=NativeAuthorityRuntime.active(level);
            if(grid==null)return "IED native world topology unavailable (legacy fenced)";
            var state=grid.status();return "IED native world topology | devices="+state.devices()+" | cables="+state.cables()+" | islands="+state.islands()+" | resident views="+state.residentViews()+" | native authoritative";
        }
        return NativeAuthorityRuntime.legacyTopologyStatus(level);
    }
    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent ev){
        if(ev.phase==TickEvent.Phase.END&&ev.level instanceof ServerLevel level
            &&level.getServer().isSameThread()&&!NativeAuthorityRuntime.suppressed(level))
            NativeAuthorityRuntime.observeLegacyTopology(level);
    }
    private WorldTopologyRuntime(){}
}
