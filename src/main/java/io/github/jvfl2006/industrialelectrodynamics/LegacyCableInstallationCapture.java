package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.registries.BuiltInRegistries;
import org.patryk3211.powergrid.electricity.wire.HangingWireEntity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEntity;
import org.patryk3211.powergrid.electricity.wire.WireEntity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.sim.special.TransmissionLinePart;

/** Read-only migration boundary. Never spawns, drops, kills or registers a cable.
 * Unknown/routed cables are not guessed from wire length or resistance. */
public final class LegacyCableInstallationCapture {
    static EmbeddedWorldSnapshot.Endpoint endpoint(org.patryk3211.powergrid.electricity.wire.IWireEndpoint e){
        if(e instanceof BlockWireEndpoint b)return new EmbeddedWorldSnapshot.Endpoint(b.getPos().asLong(),b.getTerminal());
        if(e instanceof org.patryk3211.powergrid.electricity.wire.JunctionWireEndpoint j){
            var tag=new net.minecraft.nbt.CompoundTag();j.write(tag);
            if(!tag.hasUUID("Id"))return null;
            var point=j.getExactPosition(null);
            return new EmbeddedWorldSnapshot.Endpoint(net.minecraft.core.BlockPos.containing(point).asLong(),0,tag.getUUID("Id"),point);
        }
        return null;
    }
    public static net.minecraft.nbt.CompoundTag capture(TransmissionLinePart part){
        if(!(part.owner instanceof WireEntity h)||IndustrialCableRuntime.captureProfile(h)==null||
            !(h instanceof CableThermalView view))return null;
        var a=endpoint(h.getEndpoint1());var b=endpoint(h.getEndpoint2());
        if(a==null||b==null)return null;
        net.minecraft.world.phys.Vec3 pa,pb;
        if(h instanceof HangingWireEntity hanging){pa=hanging.terminalPos1;pb=hanging.terminalPos2;}
        else if(h instanceof BlockWireEntity routed){var visual=LegacyRoutedGeometry.capture(routed);if(visual==null)return null;pa=visual.a();pb=visual.b();}
        else return null;
        if(pa==null||pb==null)return null;
        var heat=view.ied$captureThermal();if(heat==null)return null;
        try{
            return new CableSavedState(a.installation(),b.installation(),
                BuiltInRegistries.ITEM.getKey(h.getItem()),h.getWireCount(),h.getColor(),h.getTemperature(),heat.overheatTicks(),
                heat.insulationFailed(),heat.conductorFailed(),h.blockPosition(),pa,pb).write();
        }catch(RuntimeException invalid){return null;}
    }
}
