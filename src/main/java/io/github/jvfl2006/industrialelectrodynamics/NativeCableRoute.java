package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Bounded axial cable paths. A draft owns no electrical edge or inventory.
 * Validate every completed leg against loaded blocks and player permission.
 * No legacy wire types and no forced chunk loads. */
final class NativeCableRoute {
    static final String KEY="IEDRouteDraft";
    private static final int MAX_POINTS=128;
    private static final int[][] ORDERS={{0,1,2},{0,2,1},{1,0,2},{1,2,0},{2,0,1},{2,1,0}};
    private NativeCableRoute(){}
    static Vec3 snap(Vec3 p){return new Vec3(Math.floor(p.x*16)/16+1d/32,Math.floor(p.y*16)/16+1d/32,Math.floor(p.z*16)/16+1d/32);}
    static double length(List<Vec3> points){double n=0;for(int i=1;i<points.size();i++)n+=points.get(i).distanceTo(points.get(i-1));return n;}
    static List<Vec3> plan(Vec3 a,Vec3 b,List<Vec3> waypoints,double limit,Predicate<Vec3> allowed){
        if(!Double.isFinite(limit)||limit<=0||limit>512||waypoints.size()>MAX_POINTS)throw new IllegalArgumentException("route limits");
        var targets=new ArrayList<Vec3>(waypoints);targets.add(b);var route=new ArrayList<Vec3>();route.add(a);
        double used=0;
        for(var target:targets){
            var start=route.get(route.size()-1);if(start.equals(target))continue;
            if(!finite(target)||!finite(start))throw new IllegalArgumentException("route coordinate");
            var d=target.subtract(start);double leg=Math.abs(d.x)+Math.abs(d.y)+Math.abs(d.z);
            if(used+leg>limit)throw new IllegalArgumentException("route exceeds cable length");
            List<Vec3> chosen=null;
            for(var order:ORDERS){
                var points=new ArrayList<Vec3>();var cursor=start;boolean ok=true;
                for(int axis:order){
                    var next=switch(axis){case 0->new Vec3(target.x,cursor.y,cursor.z);case 1->new Vec3(cursor.x,target.y,cursor.z);default->new Vec3(cursor.x,cursor.y,target.z);};
                    if(next.equals(cursor))continue;
                    int steps=Math.max(1,(int)Math.ceil(cursor.distanceTo(next)*32));
                    for(int k=0;k<=steps;k++)if(!allowed.test(cursor.lerp(next,(double)k/steps))){ok=false;break;}
                    if(!ok)break;points.add(next);cursor=next;
                }
                if(ok){chosen=points;break;}
            }
            if(chosen==null)throw new IllegalArgumentException("route blocked or unloaded");
            route.addAll(chosen);used+=leg;
        }
        if(route.size()<2)throw new IllegalArgumentException("empty route");
        return List.copyOf(route);
    }
    private static boolean finite(Vec3 p){return p!=null&&Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z)&&Math.abs(p.x)<=3e7&&Math.abs(p.z)<=3e7&&Math.abs(p.y)<=4096;}
    static Predicate<Vec3> accessible(ServerLevel level,Player player,BlockPos first,BlockPos last){
        return point->{
            var pos=BlockPos.containing(point);var state=NativeLoadedWorld.state(level,pos);
            if(state==null||!level.mayInteract(player,pos))return false;
            if(pos.equals(first)||pos.equals(last))return true;
            var local=point.subtract(pos.getX(),pos.getY(),pos.getZ());
            for(var box:state.getCollisionShape(level,pos).toAabbs())if(box.contains(local))return false;
            return true;
        };
    }
    static List<Vec3> read(CompoundTag stack){
        if(stack==null||!stack.contains(KEY))return List.of();
        if(!stack.contains(KEY,9))throw new IllegalArgumentException("route draft tag");
        var raw=(ListTag)stack.get(KEY);var points=stack.getList(KEY,10);
        if(raw.size()!=points.size()||points.size()>MAX_POINTS)throw new IllegalArgumentException("route draft limit");
        var result=new ArrayList<Vec3>();
        for(var entry:points){var t=(CompoundTag)entry;if(!t.contains("X",6)||!t.contains("Y",6)||!t.contains("Z",6))throw new IllegalArgumentException("route draft point");var point=new Vec3(t.getDouble("X"),t.getDouble("Y"),t.getDouble("Z"));if(!finite(point))throw new IllegalArgumentException("route draft coordinate");result.add(point);}
        return List.copyOf(result);
    }
    static void write(CompoundTag stack,List<Vec3> points){
        if(points.size()>MAX_POINTS)throw new IllegalArgumentException("route draft limit");
        var list=new ListTag();for(var p:points){if(!finite(p))throw new IllegalArgumentException("route draft point");var t=new CompoundTag();t.putDouble("X",p.x);t.putDouble("Y",p.y);t.putDouble("Z",p.z);list.add(t);}stack.put(KEY,list);
    }
}
