package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.server.level.ServerLevel;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.sim.node.OwnedFloatingNode;
import org.patryk3211.powergrid.electricity.wire.BaseWireEntity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;

/**
 * Active behaviour of IED block entities. IED owns the persistence lifecycle
 * and terminal queries. The inherited PG storage, circuit builder, sync and
 * network operations remain the compatibility backend until the graph handoff.
 * In particular, never create a parallel terminal/node list here.
 */
public final class IedElectricBehaviour extends ElectricBehaviour {
    private final IedElectricBlockEntity device;
    private boolean destroying;
    private boolean breakingConnections;
    public IedElectricBehaviour(IedElectricBlockEntity device){
        super(device);this.device=device;
    }
    private boolean nativeOwned(){return NativeAuthorityRuntime.durableOwns(device.getLevel());}
    @Override public void initialize(){
        if(nativeOwned())return;
        PersistentGridRuntime.resume(device);
        super.initialize();
    }
    @Override public void unpause(){
        if(nativeOwned())return;
        if(!destroying)PersistentGridRuntime.resume(device);
        super.unpause();
    }
    @Override public void pause(){
        if(nativeOwned())return;
        super.pause();
        if(!destroying)PersistentGridRuntime.pause(device);
    }
    @Override public void remove(){
        destroying=true;
        if(nativeOwned())return;
        PersistentGridRuntime.removed(device);
        super.remove();
    }
    @Override public OwnedFloatingNode getTerminal(int index){
        var terminals=getExternalNodes();
        return index<0||index>=terminals.size()?null:terminals.get(index);
    }
    @Override public boolean hasTerminal(int index){return getTerminal(index)!=null;}
    @Override public boolean hasConnection(BlockWireEndpoint from,BlockWireEndpoint to){
        var connections=getConnections().get(from);
        if(connections==null)return false;
        for(var wire:connections)
            if(wire.isConnectedTo(to.getPos(),to.getTerminal()))return true;
        return false;
    }
    private void topologyChanged(){
        if(device.getLevel() instanceof ServerLevel level)WorldTopologyRuntime.changed(level);
    }
    @Override public void rebuildCircuit(boolean rebuildExternal){
        if(nativeOwned())return;
        super.rebuildCircuit(rebuildExternal);
        if(rebuildExternal)topologyChanged();
    }
    @Override public void addConnection(BlockWireEndpoint endpoint,BaseWireEntity wire){
        if(nativeOwned())return;
        if(ConnectionIndex.attach(getConnections(),endpoint,wire,BaseWireEntity::isRemoved))topologyChanged();
    }
    @Override public void breakConnections(){
        if(breakingConnections||nativeOwned())return;
        var world=device.getLevel();
        if(world==null||world.isClientSide)return;
        breakingConnections=true;
        try{
            // Call the original physical removal protocol on a stable copy.
            // Endpoint removal may reenter connection callbacks.
            for(var binding:ConnectionIndex.snapshot(getConnections()))
                binding.connection().endpointRemoved(binding.endpoint());
            getConnections().clear();
        }finally{
            breakingConnections=false;
            topologyChanged();
        }
    }
    @Override public void removeConnection(BlockWireEndpoint endpoint,BaseWireEntity wire){
        if(nativeOwned())return;
        if(!breakingConnections&&ConnectionIndex.detach(getConnections(),endpoint,wire))topologyChanged();
    }
}
