package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.api.DeviceReadAccess.*;
import io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.Location;
import java.util.*;
import net.minecraft.core.BlockPos;
import org.patryk3211.powergrid.electricity.WorldNetworks;
import org.patryk3211.powergrid.electricity.sim.special.TransmissionLinePart;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.IWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.HangingWireEntity;

/** Queries existing native objects only. No trace, resolve, chunk or graph creation. */
public final class PowerGridGraphReader {
    private PowerGridGraphReader(){}
    static OptionalDouble finite(double value){return Double.isFinite(value)?OptionalDouble.of(value):OptionalDouble.empty();}
    public static GraphObservation graph(WorldNetworks graph,Collection<TransmissionLinePart> parts){
        int resolved=0,loaded=0,bound=0;
        for(var p:parts){if(p.getLine()!=null)resolved++;if(p.owner!=null)loaded++;}
        for(var n:graph.globalExternalNodes.values())if(n.getNetwork()!=null)bound++;
        return new GraphObservation(true,parts.size(),resolved,loaded,graph.globalExternalNodes.size(),bound);
    }
    public static TerminalObservation terminal(WorldNetworks graph,TerminalRef terminal){
        var l=terminal.location();
        var n=graph.globalExternalNodes.get(new BlockWireEndpoint(new BlockPos(l.x(),l.y(),l.z()),terminal.index()));
        if(n==null)return new TerminalObservation(terminal,TerminalState.ABSENT,OptionalDouble.empty());
        var network=n.getNetwork();
        if(network==null)return new TerminalObservation(terminal,TerminalState.UNBOUND,OptionalDouble.empty());
        return new TerminalObservation(terminal,TerminalState.BOUND,network.isConverged()?finite(n.getVoltage()):OptionalDouble.empty());
    }
    private static Optional<TerminalRef> endpoint(String dimension,IWireEndpoint endpoint){
        if(!(endpoint instanceof BlockWireEndpoint b)||b.getTerminal()<0)return Optional.empty();
        var p=b.getPos();return Optional.of(new TerminalRef(new Location(dimension,p.getX(),p.getY(),p.getZ()),b.getTerminal()));
    }
    private static boolean at(BlockPos p,IWireEndpoint e){return e instanceof BlockWireEndpoint b&&p.equals(b.getPos());}
    public static CableList cables(Location location,Collection<TransmissionLinePart> parts){
        var p=new BlockPos(location.x(),location.y(),location.z());int count=0;
        var list=new ArrayList<CableObservation>();
        for(var part:parts){
            if(!at(p,part.getEndpoint1())&&!at(p,part.getEndpoint2()))continue;
            count++;if(list.size()==64)continue;
            list.add(cable(location.dimension(),part));
        }
        return new CableList(true,count,list);
    }
    private static CableObservation cable(String dimension,TransmissionLinePart part){
        boolean resolved=part.getLine()!=null,converged=resolved&&part.isConverged();
        var owner=part.owner;boolean loaded=owner!=null;
        OptionalDouble temp=OptionalDouble.empty(),length=OptionalDouble.empty();
        Optional<String> profile=Optional.empty();Optional<Boolean> insulation=Optional.empty(),conductor=Optional.empty();
        if(loaded){
            var p=IndustrialCableRuntime.profile(owner);
            if(p!=null){
                temp=finite(owner.getTemperature());profile=Optional.of(p.id);
                // Only use already initialized geometry; no endpoint validity/terrain lookups.
                if(owner instanceof HangingWireEntity h&&h.terminalPos1!=null&&h.terminalPos2!=null&&h.getWireEntry()!=null)
                    length=finite(IndustrialCableRuntime.length(owner,p));
                else if(owner instanceof org.patryk3211.powergrid.electricity.wire.BlockWireEntity b&&b.getTotalLength()>0)
                    length=finite(b.getTotalLength());
            }
        }else if(part instanceof PersistentCablePart view){
            var state=view.ied$apiThermal();
            if(state!=null){
                temp=finite(state.temperature());length=finite(state.length());profile=Optional.of(state.profile().id);
                insulation=Optional.of(state.insulationFailed());conductor=Optional.of(state.conductorFailed());
            }
        }
        return new CableObservation(endpoint(dimension,part.getEndpoint1()),endpoint(dimension,part.getEndpoint2()),
            loaded,resolved,converged,finite(part.getResistance()),converged?finite(part.current()):OptionalDouble.empty(),
            converged?finite(part.potentialDifference()):OptionalDouble.empty(),temp,length,profile,insulation,conductor);
    }
}
