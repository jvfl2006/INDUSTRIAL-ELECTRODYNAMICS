package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.client.Minecraft;

/** Reject packets for reused IDs, a different dimension or an old revision.
 * Forge spawn data contains the current complete frame for new trackers. */
final class CableEntityClient {
    static void accept(CableEntityNetwork.Update message){
        var level=Minecraft.getInstance().level;
        if(level==null||!level.dimension().location().equals(message.dimension()))return;
        if(level.getEntity(message.entityId()) instanceof IedHangingCableEntity cable&&cable.getUUID().equals(message.identity()))
            cable.acceptFrame(message.frame());
    }
}
