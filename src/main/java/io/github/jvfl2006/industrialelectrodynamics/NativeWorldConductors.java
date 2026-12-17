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
    /** Moving electrode positions use the existing baked mechanism geometry. */
    static List<Vec3> movingPoints(ServerLevel l,BlockPos pos,int index,int motion){
        var bs=NativeLoadedWorld.state(l,pos);if(bs==null||!(bs.getBlock() instanceof NativeGridBlock g)||!g.kind.airSwitch||index>1)return List.of();
        var facing=LargeEquipmentAssembly.facing(bs);var layout=LargeEquipmentAssembly.layout(bs);
        double t=motion/(double)io.github.jvfl2006.industrialelectrodynamics.physics.MotionProfile.STEPS;
        Vec3 root,tip;
        if(layout!=null){root=layout.world(pos,facing,layout.portPoint(index));tip=layout.world(pos,facing,layout.bladeTip(index,t));}
        else if(index==0){root=MechanismGeometry.world(pos,facing,io.github.jvfl2006.industrialelectrodynamics.physics.MotionProfile.PIVOT_X,io.github.jvfl2006.industrialelectrodynamics.physics.MotionProfile.PIVOT_Y,io.github.jvfl2006.industrialelectrodynamics.physics.MotionProfile.PIVOT_Z);tip=MechanismGeometry.tip(pos,facing,t);}
        else return List.of(MechanismGeometry.jaw(pos,facing));
        return List.of(root,root.lerp(tip,.25),root.lerp(tip,.5),root.lerp(tip,.75),tip);
    }
    static void deliverDeviceEffects(ServerLevel l,EmbeddedPermanentGrid grid){
        var detached=new java.util.ArrayList<PositionedEffect>();
        for(var sample:grid.drainDeviceEffects())
            grid.deviceSpec(sample.device()).ifPresent(d->detached.add(new PositionedEffect(d.position(),sample)));
        deliverDetachedDeviceEffects(l,detached);
    }
    record PositionedEffect(long position,EmbeddedPermanentGrid.DeviceEffect sample){}
    static void deliverDetachedDeviceEffects(ServerLevel l,java.util.List<PositionedEffect> effects){
        for(var effect:effects){
            var sample=effect.sample();
            var pos=BlockPos.of(effect.position());var bs=NativeLoadedWorld.state(l,pos);if(bs==null||!(bs.getBlock() instanceof NativeGridBlock g))continue;
            var p=terminal(l,pos,sample.terminal());if(p==null)continue;
            if(sample.coronaJ()>0)ArcEffects.corona(l,p.point(),sample.coronaJ(),(int)l.getGameTime());
            if(sample.arcJ()>0){
                var a=terminal(l,pos,0);var b=terminal(l,pos,1);
                if(a!=null&&b!=null){
                    var aa=movingPoints(l,pos,0,sample.solvedMotion());var bb=movingPoints(l,pos,1,sample.solvedMotion());
                    Vec3 from=aa.isEmpty()?a.point():aa.get(aa.size()-1),to=bb.isEmpty()?b.point():bb.get(bb.size()-1);
                    if(g.kind.airSwitch||sample.flash())ArcEffects.emit(l,pos,from,to,sample.arcJ(),(int)l.getGameTime(),true);
                }
            }
            if(sample.flash()){
                var c=pos.getCenter();l.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE,c.x,c.y+.4,c.z,12,.3,.3,.3,.03);
                // Do not create a second electrical source. Block destruction
                // follows the same game-rule guard as the legacy flash.
                if(l.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING))
                    l.explode(null,pos.getX()+.5,pos.getY()+.8,pos.getZ()+.5,1.1f,net.minecraft.world.level.Level.ExplosionInteraction.BLOCK);
            }
        }
    }
    static NativeCableViewState cable(ServerLevel level,EmbeddedPermanentGrid grid,UUID id){
        if(!(level.getEntity(id) instanceof NativeHangingCableEntity e)||!e.attached()||e.isRemoved())return null;
        return grid.cableView(id).orElse(null);
    }
}
