package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;

/** Visual-only projection of committed thermal state. No second thermal integrator. */
final class NativeCableBurnEffects {
    private NativeCableBurnEffects(){}
    static void emit(ServerLevel level,PhysicalCableSnapshot cable){
        var visual=cable.visual();if(visual==null)return;
        boolean failed=cable.thermal().conductorFailed();
        var mesh=visual.mesh(2);
        for(var column:mesh.columns().values()){
            int remaining=failed?12:3;
            for(var segment:column){
                if(remaining<=0)break;
                var q=segment.a().lerp(segment.b(),.5);
                if(!NativeLoadedWorld.loaded(level,BlockPos.containing(q)))continue;
                level.sendParticles(ParticleTypes.SMOKE,q.x,q.y,q.z,failed?5:1,.035,.035,.035,.02);
                if(failed)level.sendParticles(ParticleTypes.FLAME,q.x,q.y,q.z,2,.035,.035,.035,.015);
                remaining--;
            }
        }
    }
}
