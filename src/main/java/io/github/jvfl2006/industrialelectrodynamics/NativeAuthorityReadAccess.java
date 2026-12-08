package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import net.minecraft.core.BlockPos;
import io.github.jvfl2006.industrialelectrodynamics.api.DeviceReadAccess.*;
import io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.*;

/** Read-only mapping of exclusive native authority. No fallback to frozen
 * legacy samples, no absolute reference invented for floating networks. */
final class NativeAuthorityReadAccess {
    private final EmbeddedPermanentGrid grid;
    NativeAuthorityReadAccess(EmbeddedPermanentGrid grid){this.grid=grid;}
    private Optional<UUID> id(Location l){return grid==null||grid.status().faulted()?Optional.empty():grid.deviceAt(new BlockPos(l.x(),l.y(),l.z()).asLong());}
    DeviceObservation device(Location l){return id(l).map(v->grid.observeDevice(v)).orElseGet(DeviceObservation::unavailable);}
    Optional<NumericalDiagnostic> numericalDiagnostic(Location l){return id(l).flatMap(v->grid.numericalDiagnostic(v));}
    SourceObservation source(Location l){return id(l).map(v->grid.observeSource(v)).orElseGet(SourceObservation::unavailable);}
    TerminalObservation terminal(TerminalRef t){
        if(grid==null||grid.status().faulted())return new TerminalObservation(t,TerminalState.NO_GRAPH,OptionalDouble.empty());
        var id=id(t.location());if(id.isEmpty()||t.index()>=grid.observeDevice(id.get()).terminalCount())return new TerminalObservation(t,TerminalState.ABSENT,OptionalDouble.empty());
        return new TerminalObservation(t,TerminalState.BOUND,OptionalDouble.empty());
    }
    CableList cables(Location l){
        if(grid==null||grid.status().faulted())return new CableList(false,0,List.of());
        var id=id(l);if(id.isEmpty())return new CableList(true,0,List.of());
        var list=grid.incidentCables(id.get());var out=new ArrayList<CableObservation>();
        for(var c:list.stream().limit(64).toList()){
            var view=grid.cableView(c.id());var h=grid.cableThermal(c.id());var current=grid.cableCurrent(c.id());
            var a=view.map(v->ref(l.dimension(),v.installation().a()));var b=view.map(v->ref(l.dimension(),v.installation().b()));
            out.add(new CableObservation(a,b,false,true,current.isPresent(),OptionalDouble.of(c.resistance()),current,
                current.isPresent()?OptionalDouble.of(current.getAsDouble()*c.resistance()):OptionalDouble.empty(),
                h.isPresent()?OptionalDouble.of(h.get().temperature()):OptionalDouble.empty(),
                h.isPresent()?OptionalDouble.of(h.get().length()):OptionalDouble.empty(),
                h.map(v->v.profile().id),h.map(v->v.insulationFailed()),h.map(v->v.conductorFailed())));
        }
        return new CableList(true,list.size(),out);
    }
    private static TerminalRef ref(String dimension,CableSavedState.Endpoint e){var p=e.pos();return new TerminalRef(new Location(dimension,p.getX(),p.getY(),p.getZ()),e.terminal());}
    GraphObservation graph(){
        if(grid==null||grid.status().faulted())return new GraphObservation(false,0,0,0,0,0);
        var s=grid.status();int terminals=grid.terminalCount();
        return new GraphObservation(true,s.cables(),s.cables(),0,terminals,terminals);
    }
}
