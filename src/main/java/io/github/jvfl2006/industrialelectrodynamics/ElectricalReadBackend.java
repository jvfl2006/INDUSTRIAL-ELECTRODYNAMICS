package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.api.RuntimeReadAccess;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** Commands and native diagnostics have no linkage to the optional comparative backend. */
final class ElectricalReadBackend {
    interface Legacy {
        RuntimeReadAccess read(ServerLevel l);
        List<String> cables(ServerLevel l,Vec3 origin);
        String contacts(ServerLevel l);
    }
    private static Legacy legacy;
    private ElectricalReadBackend(){}
    static void installLegacy(Legacy adapter){
        if(legacy!=null)throw new IllegalStateException("duplicate legacy read backend");
        legacy=Objects.requireNonNull(adapter);
    }
    static String name(ServerLevel l){return NativeAuthorityRuntime.suppressed(l)?"IED native":legacy!=null?"Power Grid (legacy)":"IED native (not initialized)";}
    static RuntimeReadAccess open(ServerLevel l){
        if(!l.getServer().isSameThread())throw new IllegalStateException("IED reads require server thread");
        if(legacy!=null&&!NativeAuthorityRuntime.suppressed(l))return legacy.read(l);
        return new NativeRead(l);
    }
    private record NativeRead(ServerLevel level) implements RuntimeReadAccess {
        private boolean matches(Location loc){return level.dimension().location().toString().equals(loc.dimension());}
        private NativeAuthorityReadAccess access(boolean matches){
            return new NativeAuthorityReadAccess(matches?NativeAuthorityRuntime.active(level):null);
        }
        public DeviceObservation device(Location loc){return access(matches(loc)).device(loc);}
        public Optional<NumericalDiagnostic> numericalDiagnostic(Location loc){return access(matches(loc)).numericalDiagnostic(loc);}
        public SourceObservation source(Location loc){return access(matches(loc)).source(loc);}
        public TerminalObservation terminal(TerminalRef ref){return access(matches(ref.location())).terminal(ref);}
        public CableList cables(Location loc){return access(matches(loc)).cables(loc);}
        public GraphObservation graph(){return access(true).graph();}
        public Optional<InstrumentReading> instrument(UUID player){return RuntimeTelemetry.meter(level,player);}
        public EventLog events(){return RuntimeTelemetry.events(level);}
    }
    static List<String> cables(ServerLevel l,Vec3 origin){
        if(legacy!=null&&!NativeAuthorityRuntime.suppressed(l))return legacy.cables(l,origin);
        var grid=NativeAuthorityRuntime.active(l);
        if(grid==null)return List.of("IED native cable graph unavailable.");
        var nearby=grid.physicalCableIds().stream().map(grid::cableView).flatMap(Optional::stream)
            .filter(v->v.visual().a().lerp(v.visual().b(),.5).distanceToSqr(origin)<=128*128)
            .sorted(Comparator.comparingDouble(v->v.visual().a().lerp(v.visual().b(),.5).distanceToSqr(origin)))
            .limit(8).toList();
        if(nearby.isEmpty())return List.of("No IED cable midpoints within 128 blocks.");
        var lines=new ArrayList<String>();
        for(var v:nearby){
            var heat=v.physical().thermal();var current=grid.cableCurrent(v.id());
            lines.add(String.format(Locale.ROOT,"%s %s | %.3f m | %.2f C | I=%s A | %s",
                heat.profile().id,v.id(),heat.length(),heat.temperature(),
                current.isPresent()?String.format(Locale.ROOT,"%+.4f",current.getAsDouble()):"unavailable",
                heat.conductorFailed()?"conductor FAILED":heat.insulationFailed()?"insulation FAILED":heat.profile().insulated?"insulated":"bare"));
        }return lines;
    }
    static String contacts(ServerLevel l){
        if(legacy!=null&&!NativeAuthorityRuntime.suppressed(l))return legacy.contacts(l);
        if(NativeAuthorityRuntime.active(l)==null)return "IED native contact graph unavailable.";
        var frame=NativeWorldEffects.lastFrame(l);
        return String.format(Locale.ROOT,"IED native | latest contact samples %d | solved contact energy %.4f J | arc samples %d",
            frame.contacts().size(),frame.contacts().stream().mapToDouble(s->s.joules()).sum(),frame.arcs().size());
    }
}
