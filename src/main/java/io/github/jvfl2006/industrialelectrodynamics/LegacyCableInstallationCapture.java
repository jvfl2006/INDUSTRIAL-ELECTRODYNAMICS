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
    /** A real incomplete routed entity has no legacy transmission part. Its
     * missing ends become distinct, stable open native nodes, never ground. */
    static EmbeddedWorldSnapshot.Endpoint openEnd(java.util.UUID cable,int side,net.minecraft.world.phys.Vec3 point){
        if(side<0||side>1)throw new IllegalArgumentException("open end side");
        var id=java.util.UUID.nameUUIDFromBytes(("IED:PG:open:"+cable+":"+side).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return new EmbeddedWorldSnapshot.Endpoint(net.minecraft.core.BlockPos.containing(point).asLong(),0,id,point);
    }
    static EmbeddedWorldSnapshot.Part stub(org.patryk3211.powergrid.electricity.wire.BaseWireEntity entity){
        if(!(entity instanceof BlockWireEntity wire)||wire.getWire()!=null||
            (wire.getEndpoint1()!=null&&wire.getEndpoint2()!=null))return null;
        var visual=LegacyRoutedGeometry.capture(wire);
        if(visual==null||IndustrialCableRuntime.captureProfile(wire)==null||!((Object)wire instanceof CableThermalView view))return null;
        var heat=view.ied$captureThermal();if(heat==null||heat.conductorFailed())return null;
        if(heat.insulationFailed())visual=visual.exposed();
        var a=wire.getEndpoint1()==null?openEnd(wire.getUUID(),0,visual.a()):endpoint(wire.getEndpoint1());
        var b=wire.getEndpoint2()==null?openEnd(wire.getUUID(),1,visual.b()):endpoint(wire.getEndpoint2());
        if(a==null||b==null)return null;
        var install=new CableSavedState(a.installation(),b.installation(),BuiltInRegistries.ITEM.getKey(wire.getItem()),
            wire.getWireCount(),wire.getColor(),wire.getTemperature(),heat.overheatTicks(),heat.insulationFailed(),false,wire.blockPosition(),visual.a(),visual.b());
        var part=new EmbeddedWorldSnapshot.Part(wire.getUUID(),a,b,heat.resistance(),true,heat,visual);
        return EmbeddedWorldSnapshot.withInstallation(part,install.write());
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
