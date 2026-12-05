package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.server.level.ServerLevel;

/** Optional legacy integration contract. The native owner never imports the
 * legacy backend or loads its implementation to perform a native solve. */
interface AuthorityCompatibility {
    AuthorityCompatibility NONE=new AuthorityCompatibility(){};
    default String request(ServerLevel level,int ticks,int substeps){throw new IllegalStateException("legacy authority unavailable");}
    default String status(ServerLevel level){return "No committed native graph; legacy compatibility unavailable";}
    default String cancel(ServerLevel level){return status(level);}
    default boolean suppressed(ServerLevel level){return false;}
    default EmbeddedPermanentGrid active(ServerLevel level){return null;}
    default NativeAuthoritySavedData commitSmoke(ServerLevel level){throw new IllegalStateException("legacy fixture unavailable");}
    default boolean overheating(){return true;}
    default void reconcileCables(ServerLevel level,NativeAuthoritySavedData owner){}
    default float wireCutThreshold(){return .2f;}
    default void topologyChanged(ServerLevel level){}
    default String topologyStatus(ServerLevel level){return "IED topology observation unavailable";}
    default void observeTopology(ServerLevel level){}
    default void sectionRemoved(ServerLevel level,net.minecraft.core.BlockPos master,net.minecraft.core.BlockPos section){}
    default void end(ServerLevel level){}
    default void unload(ServerLevel level){}
}
