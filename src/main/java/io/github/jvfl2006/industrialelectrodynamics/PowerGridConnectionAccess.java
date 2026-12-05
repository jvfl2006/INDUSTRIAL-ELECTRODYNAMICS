package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.api.ConnectionOperations;
import net.minecraft.server.level.ServerLevel;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.electricity.sim.AbstractElectricWire;
import org.patryk3211.powergrid.electricity.sim.ElectricalNetwork;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;

/** Existing ephemeral probe connection semantics, with no alternative topology. */
final class PowerGridConnectionAccess implements ConnectionOperations<BlockWireEndpoint,ElectricalNetwork,AbstractElectricWire> {
    private final ServerLevel level;
    private org.patryk3211.powergrid.electricity.WorldNetworks preparedGraph;
    PowerGridConnectionAccess(ServerLevel level){this.level=level;}
    @Override public ElectricalNetwork prepare(BlockWireEndpoint a,BlockWireEndpoint b){
        preparedGraph=GlobalElectricNetworks.getWorldNetworks(level);
        return preparedGraph.prepareForConnection(a,b);
    }
    @Override public void attachWire(ElectricalNetwork network,AbstractElectricWire wire){
        network.addWire(wire);preparedGraph.setDirty();
    }
    @Override public void detachWire(AbstractElectricWire wire){
        var network=wire.getNetwork();
        if(network!=null){wire.remove();var world=GlobalElectricNetworks.getWorldNetworks(level);world.scheduleIslandDiscovery(network);world.setDirty();}
    }
}
