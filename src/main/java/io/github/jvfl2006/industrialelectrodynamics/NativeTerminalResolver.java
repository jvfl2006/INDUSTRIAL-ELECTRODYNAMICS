package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** One logical terminal, one persistent device, regardless of which physical
 * multiblock cell a player or instrument touches. No legacy wire types or
 * chunk loading; verify the resident master and its checkpoint footprint. */
final class NativeTerminalResolver {
    record Resolved(EmbeddedPermanentGrid.Device device,CableSavedState.Endpoint endpoint,
                    IedTerminalBox terminal,Vec3 point,BlockPos anchor){}
    private NativeTerminalResolver(){}
    static Resolved resolve(ServerLevel level,CableSavedState.Endpoint requested){
        var pos=requested.pos();var data=NativeAuthorityRuntime.durable(level);
        if(data==null||!data.healthy()||!NativeLoadedWorld.loaded(level,pos))throw new IllegalArgumentException("native endpoint unavailable");
        var state=NativeLoadedWorld.state(level,pos);
        if(!(state.getBlock() instanceof IedTerminalProvider provider))throw new IllegalArgumentException("not a terminal provider");
        var master=provider.nativeMaster(pos,state);
        if(!NativeLoadedWorld.loaded(level,master)||!(NativeLoadedWorld.entity(level,master) instanceof IedDeviceBlockEntity view))
            throw new IllegalArgumentException("native terminal master unavailable");
        var spec=NativeAuthorityRuntime.controlTarget(level,view);
        var footprint=PersistentGridFootprint.read(spec.state());
        if(!footprint.matchesCell(pos.asLong(),state)||footprint.verify(level)==PersistentGridFootprint.Status.BROKEN)
            throw new IllegalArgumentException("native terminal footprint changed");
        int index=requested.terminal();
        if(index>=provider.terminalCount()||index>=EmbeddedPersistentGridDevice.terminals(spec.type()))
            throw new IllegalArgumentException("terminal outside native device");
        var local=provider.nativeTerminal(state,index);
        if(local==null)throw new IllegalArgumentException("missing native terminal geometry");
        var masterState=NativeLoadedWorld.state(level,master);
        if(!(masterState.getBlock() instanceof IedTerminalProvider owner))throw new IllegalArgumentException("native master terminal provider missing");
        var canonical=owner.nativeTerminal(masterState,index);
        if(canonical==null)throw new IllegalArgumentException("canonical terminal geometry missing");
        var anchor=owner.nativeTerminalCell(master,masterState,index);
        if(!NativeLoadedWorld.loaded(level,anchor))throw new IllegalArgumentException("physical terminal cell unloaded");
        var anchorState=NativeLoadedWorld.state(level,anchor);
        if(!footprint.matchesCell(anchor.asLong(),anchorState)||!(anchorState.getBlock() instanceof IedTerminalProvider anchorProvider))
            throw new IllegalArgumentException("physical terminal cell absent");
        var anchorTerminal=anchorProvider.nativeTerminal(anchorState,index);
        if(anchorTerminal==null||!anchorProvider.nativeMaster(anchor,anchorState).equals(master))
            throw new IllegalArgumentException("physical terminal does not belong to device");
        Vec3 point=local.getOrigin().add(pos.getX(),pos.getY(),pos.getZ());
        Vec3 expected=canonical.getOrigin().add(master.getX(),master.getY(),master.getZ());
        Vec3 actual=anchorTerminal.getOrigin().add(anchor.getX(),anchor.getY(),anchor.getZ());
        if(point.distanceToSqr(expected)>1e-12||actual.distanceToSqr(expected)>1e-12)
            throw new IllegalArgumentException("section/master terminal geometry disagrees");
        return new Resolved(spec,new CableSavedState.Endpoint(master,index),local,expected,anchor);
    }
}
