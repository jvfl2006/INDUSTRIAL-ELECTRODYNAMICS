package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Current-backend adapter. No calls that create networks, terminals or chunk tickets. */
final class PowerGridReadAccess implements io.github.jvfl2006.industrialelectrodynamics.api.RuntimeReadAccess {
    private final ServerLevel level;
    PowerGridReadAccess(ServerLevel level) { this.level = Objects.requireNonNull(level); }

    private boolean matches(Location location){
        Objects.requireNonNull(location);
        if(!level.getServer().isSameThread())throw new IllegalStateException("IED reads require server thread");
        return level.dimension().location().toString().equals(location.dimension());
    }
    @Override public DeviceObservation device(Location location){
        if(!matches(location))return DeviceObservation.unavailable();
        if(NativeAuthorityRuntime.suppressed(level))return new NativeAuthorityReadAccess(NativeAuthorityRuntime.active(level)).device(location);
        var pos=new BlockPos(location.x(),location.y(),location.z());
        var detached=PersistentGridRuntime.readDetachedDevice(level,pos);
        if(detached.isPresent())return detached.get();
        var chunk=level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        if(chunk==null)return DeviceObservation.unavailable();
        var e=chunk.getBlockEntities().get(pos);
        if(e==null||e.isRemoved())return DeviceObservation.unavailable();
        if(e instanceof LeadChargerEntity d)return DeviceObservationMapper.panel("lead_charger",4,Residency.LOADED,d.panelData());
        if(e instanceof LabDeviceEntity d)return DeviceObservationMapper.panel(d.deviceKind().id,2,Residency.LOADED,d.apiPanel());
        if(e instanceof TransformerEntity d)return DeviceObservationMapper.panel(d.modular()?"transformer:modular":"transformer:compact",4,Residency.LOADED,d.apiPanel());
        if(e instanceof PhaseEntity d)return DeviceObservationMapper.panel(d.kind().id,d.kind().count,Residency.LOADED,d.apiPanel());
        if(e instanceof ConverterEntity d)return DeviceObservationMapper.panel(d.kind().id,d.kind().terminals(),Residency.LOADED,d.apiPanel());
        if(e instanceof ProtectionEntity d)return DeviceObservationMapper.panel(d.kind().id,d.kind().terminals(),Residency.LOADED,d.apiPanel());
        if(e instanceof GridEntity d)return DeviceObservationMapper.panel(d.gridKind().id,d.gridKind().terminals,Residency.LOADED,d.apiPanel());
        if(e instanceof TeslaEntity d)return DeviceObservationMapper.panel("tesla",2,Residency.LOADED,d.apiPanel());
        if(e instanceof ProgrammableSourceEntity d){
            var m=d.sourceModelIfPresent();
            if(m==null)return DeviceObservationMapper.panel("source",2,Residency.LOADED,null);
            return DeviceObservationMapper.source(SourceObservationMapper.observe(m,Residency.LOADED));
        }
        return DeviceObservation.unavailable();
    }
    @Override public TerminalObservation terminal(TerminalRef terminal){
        if(matches(terminal.location())&&NativeAuthorityRuntime.suppressed(level))return new NativeAuthorityReadAccess(NativeAuthorityRuntime.active(level)).terminal(terminal);
        var g=matches(terminal.location())?PersistentGridRuntime.apiGraph(level):null;
        return g==null?new TerminalObservation(terminal,TerminalState.NO_GRAPH,java.util.OptionalDouble.empty()):g.ied$apiTerminal(terminal);
    }
    @Override public CableList cables(Location location){
        if(matches(location)&&NativeAuthorityRuntime.suppressed(level))return new NativeAuthorityReadAccess(NativeAuthorityRuntime.active(level)).cables(location);
        var g=matches(location)?PersistentGridRuntime.apiGraph(level):null;
        return g==null?new CableList(false,0,java.util.List.of()):g.ied$apiCables(location);
    }
    @Override public GraphObservation graph(){
        if(!level.getServer().isSameThread())throw new IllegalStateException("IED reads require server thread");
        if(NativeAuthorityRuntime.suppressed(level))return new NativeAuthorityReadAccess(NativeAuthorityRuntime.active(level)).graph();
        var g=PersistentGridRuntime.apiGraph(level);
        return g==null?new GraphObservation(false,0,0,0,0,0):g.ied$apiGraph();
    }
    @Override public java.util.Optional<InstrumentReading> instrument(java.util.UUID player){
        if(!level.getServer().isSameThread())throw new IllegalStateException("IED reads require server thread");
        return NativeAuthorityRuntime.suppressed(level)?java.util.Optional.empty():RuntimeTelemetry.meter(level,player);
    }
    @Override public EventLog events(){
        if(!level.getServer().isSameThread())throw new IllegalStateException("IED reads require server thread");
        return RuntimeTelemetry.events(level);
    }
    @Override public SourceObservation source(Location location) {
        Objects.requireNonNull(location);
        if (!level.getServer().isSameThread()) throw new IllegalStateException("IED reads require server thread");
        if (!level.dimension().location().toString().equals(location.dimension())) return SourceObservation.unavailable();
        if(NativeAuthorityRuntime.suppressed(level))return new NativeAuthorityReadAccess(NativeAuthorityRuntime.active(level)).source(location);
        var pos = new BlockPos(location.x(), location.y(), location.z());
        // Detached owner has priority until normal lifecycle transfers its lease.
        var detached = PersistentGridRuntime.readDetachedSource(level, pos);
        if (detached.isPresent()) return detached.get();
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk != null && chunk.getBlockEntities().get(pos) instanceof ProgrammableSourceEntity source
                && !source.isRemoved()) {
            var model = source.sourceModelIfPresent();
            if (model != null) return SourceObservationMapper.observe(model, Residency.LOADED);
        }
        return SourceObservation.unavailable();
    }
}
