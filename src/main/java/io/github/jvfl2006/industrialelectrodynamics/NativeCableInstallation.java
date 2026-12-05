package io.github.jvfl2006.industrialelectrodynamics;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import io.github.jvfl2006.industrialelectrodynamics.physics.CablePlacementPlan;
import io.github.jvfl2006.industrialelectrodynamics.physics.RemoteCableThermal;

/** Independent hanging cable factory. Permission, reach, inventory and endpoint
 * identity must be checked by the eventual live placement adapter. */
final class NativeCableInstallation {
    static NativeCableViewState routed(UUID id,CableSavedState.Endpoint a,CableSavedState.Endpoint b,java.util.List<Vec3> route,NativeCableMaterial material,int color){
        var profile=material.profile();double length=NativeCableRoute.length(route);
        if(!Double.isFinite(length)||length<=0||length>profile.maxSpan)throw new IllegalArgumentException("route length");
        int count=Math.max(1,(int)Math.ceil(length*material.itemsPerMetre()));
        var pa=route.get(0);var pb=route.get(route.size()-1);
        var heat=thermal(profile,material,length,count);
        var base=material.visual(id,pa,pb,color,false);
        var visual=new io.github.jvfl2006.industrialelectrodynamics.visual.CableVisual(id,pa,pb,base.horizontal(),base.vertical(),base.thickness(),base.texture(),base.color(),route);
        var pos=BlockPos.containing(pa.lerp(pb,.5));
        return new NativeCableViewState(id,new CableSavedState(a,b,material.item(),count,color,22,0,false,false,pos,pa,pb),new PhysicalCableSnapshot(id,heat.resistance(),heat,visual));
    }
    private static RemoteCableThermal.State thermal(io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile profile,NativeCableMaterial material,double length,int count){
        float mass=(float)material.massPerItem()*count;
        float cooling=(float)profile.nominalAmps*(float)profile.nominalAmps*(float)profile.resistance(2,20)/150f*count;
        return new RemoteCableThermal.State(profile,length,22,mass,cooling,22,175,0,2,false,false,profile.legacy()?count:0);
    }
    static NativeCableViewState create(UUID id,CableSavedState.Endpoint a,CableSavedState.Endpoint b,Vec3 pa,Vec3 pb,NativeCableMaterial material,int color){
        var profile=material.profile();var plan=CablePlacementPlan.plan(pa.distanceTo(pb),(float)profile.maxSpan,(float)material.itemsPerMetre());
        double length=profile.sagLength(Math.hypot(pb.x-pa.x,pb.z-pa.z),pb.y-pa.y,material.horizontal(),material.vertical());
        var heat=thermal(profile,material,length,plan.items());
        var pos=BlockPos.containing((pa.x+pb.x)*.5,pa.y,(pa.z+pb.z)*.5);
        var install=new CableSavedState(a,b,material.item(),plan.items(),color,22,0,false,false,pos,pa,pb);
        return new NativeCableViewState(id,install,new PhysicalCableSnapshot(id,heat.resistance(),heat,material.visual(id,pa,pb,color,false)));
    }
}
