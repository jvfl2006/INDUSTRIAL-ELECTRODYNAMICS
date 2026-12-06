package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.*;
import io.github.jvfl2006.industrialelectrodynamics.visual.CableVisual;

/** Loaded-world geometry shared by native contact, arc and clamp adapters. */
final class NativeWorldConductors {
    record Port(EmbeddedPermanentGrid.Terminal terminal,Vec3 point,BlockPos anchor){}
    private NativeWorldConductors(){}
    static Port terminal(ServerLevel level,BlockPos pos,int index){
        try{
            var t=NativeTerminalResolver.resolve(level,new CableSavedState.Endpoint(pos,index));
            return new Port(new EmbeddedPermanentGrid.Terminal(t.device().id(),index),t.point(),t.anchor());
        }catch(IllegalArgumentException ex){return null;}
    }
    static List<CableVisual.Segment> segments(ServerLevel level,NativeCableViewState state){
        if(state==null||state.physical().thermal().conductorFailed())return List.of();
        var result=new ArrayList<CableVisual.Segment>();
        for(var entry:state.visual().mesh(.25).columns().entrySet()){
            for(var s:entry.getValue()){
                if(result.size()>=2048)return result;
                if(NativeLoadedWorld.loaded(level,BlockPos.containing(s.a()))&&NativeLoadedWorld.loaded(level,BlockPos.containing(s.b())))result.add(s);
            }
        }return result;
    }
    static boolean exposed(NativeCableViewState state){
        var heat=state.physical().thermal();
        return !heat.conductorFailed()&&(!heat.profile().insulated||heat.insulationFailed());
    }
    static Vec3 closest(Vec3 a,Vec3 b,Vec3 p){
        var d=b.subtract(a);return a.add(d.scale(d.lengthSqr()<1e-12?0:Math.max(0,Math.min(1,p.subtract(a).dot(d)/d.lengthSqr()))));
    }
    static EmbeddedPermanentGrid.Terminal cableTerminal(EmbeddedPermanentGrid.Cable cable,CableVisual visual,Vec3 p){
        return p.distanceToSqr(visual.a())<=p.distanceToSqr(visual.b())?cable.a():cable.b();
    }
    static boolean intersects(CableVisual.Segment s,AABB box){
        return box.contains(s.a())||box.contains(s.b())||box.clip(s.a(),s.b()).isPresent();
    }
    static NativeCableViewState cable(ServerLevel level,EmbeddedPermanentGrid grid,UUID id){
        if(!(level.getEntity(id) instanceof NativeHangingCableEntity e)||!e.attached()||e.isRemoved())return null;
        return grid.cableView(id).orElse(null);
    }
}
