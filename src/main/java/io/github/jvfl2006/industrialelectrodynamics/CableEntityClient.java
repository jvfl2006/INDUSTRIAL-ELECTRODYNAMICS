package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.client.Minecraft;

/** Reject packets for reused IDs, a different dimension or an old revision.
 * Forge spawn data contains the current complete frame for new trackers. */
final class CableEntityClient {
    static void accept(CableEntityNetwork.Update message){
        var level=Minecraft.getInstance().level;
        if(level==null||!level.dimension().location().equals(message.dimension()))return;
        var entity=level.getEntity(message.entityId());
        if(entity==null||!entity.getUUID().equals(message.identity()))return;
        if(entity instanceof IedHangingCableEntity cable)cable.acceptFrame(message.frame());
        else if(entity instanceof NativeHangingCableEntity cable)cable.acceptFrame(message.frame());
    }
}
