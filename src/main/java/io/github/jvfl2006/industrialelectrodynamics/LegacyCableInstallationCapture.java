package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.registries.BuiltInRegistries;
import org.patryk3211.powergrid.electricity.wire.HangingWireEntity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.sim.special.TransmissionLinePart;

/** Read-only migration boundary. Never spawns, drops, kills or registers a cable.
 * Unknown/routed cables are not guessed from wire length or resistance. */
public final class LegacyCableInstallationCapture {
    public static net.minecraft.nbt.CompoundTag capture(TransmissionLinePart part){
        if(!(part.owner instanceof HangingWireEntity h)||IndustrialCableRuntime.profile(h)==null||
            !(h.getEndpoint1() instanceof BlockWireEndpoint a)||!(h.getEndpoint2() instanceof BlockWireEndpoint b)||
            h.terminalPos1==null||h.terminalPos2==null||!(h instanceof CableThermalView view))return null;
        var heat=view.ied$captureThermal();if(heat==null)return null;
        try{
            return new CableSavedState(new CableSavedState.Endpoint(a.getPos(),a.getTerminal()),new CableSavedState.Endpoint(b.getPos(),b.getTerminal()),
                BuiltInRegistries.ITEM.getKey(h.getItem()),h.getWireCount(),h.getColor(),h.getTemperature(),heat.overheatTicks(),
                heat.insulationFailed(),heat.conductorFailed(),h.blockPosition(),h.terminalPos1,h.terminalPos2).write();
        }catch(RuntimeException invalid){return null;}
    }
}
