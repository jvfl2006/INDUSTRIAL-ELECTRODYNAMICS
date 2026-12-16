package io.github.jvfl2006.industrialelectrodynamics.visual;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.ChunkPos;

/** Immutable IED presentation snapshot, independent of the legacy cable entity type. */
public record CableVisual(UUID id, Vec3 a, Vec3 b, double horizontal, double vertical,
                          float thickness, ResourceLocation texture, int color,List<Vec3> route) {
    public CableVisual(UUID id,Vec3 a,Vec3 b,double horizontal,double vertical,float thickness,ResourceLocation texture,int color){this(id,a,b,horizontal,vertical,thickness,texture,color,List.of());}
    public CableVisual {
        Objects.requireNonNull(id);Objects.requireNonNull(texture);
        if(!finite(a)||!finite(b)||a.distanceToSqr(b)<1e-10||a.distanceToSqr(b)>512*512
            ||!Double.isFinite(horizontal)||horizontal<1||horizontal>16
            ||!Double.isFinite(vertical)||vertical<1||vertical>16
            ||!Float.isFinite(thickness)||thickness<=0||thickness>1)
            throw new IllegalArgumentException("invalid cable visual");
        route=List.copyOf(route);
        if(!route.isEmpty()){
            if(route.size()<2||route.size()>4096||!route.get(0).equals(a)||!route.get(route.size()-1).equals(b))throw new IllegalArgumentException("invalid route endpoints");
            double length=0;
            for(int i=0;i<route.size();i++){
                var point=route.get(i);if(!finite(point))throw new IllegalArgumentException("invalid route point");if(i==0)continue;
                var d=point.subtract(route.get(i-1));int axes=(Math.abs(d.x)>1e-9?1:0)+(Math.abs(d.y)>1e-9?1:0)+(Math.abs(d.z)>1e-9?1:0);
                if(axes!=1)throw new IllegalArgumentException("route segments must be nonzero and axial");length+=d.length();
            }
            if(length>512)throw new IllegalArgumentException("route too long");
        }
    }
    /** Cable tints are RGB in saved/network records; cable surfaces are opaque. */
    public static int opaqueColor(int rgb){return rgb|0xff000000;}
    public int renderColor(){return opaqueColor(color);}
    public boolean routed(){return !route.isEmpty();}
    private static boolean finite(Vec3 p){return p!=null&&Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z)&&Math.abs(p.x)<=3e7&&Math.abs(p.z)<=3e7&&Math.abs(p.y)<=4096;}
    public CableVisual exposed(){return new CableVisual(id,a,b,horizontal,vertical,thickness,new ResourceLocation("industrialelectrodynamics","textures/special/copper_wire.png"),-1,route);}
    public CompoundTag write(){
        var t=new CompoundTag();t.putInt("Schema",1);t.putUUID("Id",id);
        t.putDouble("AX",a.x);t.putDouble("AY",a.y);t.putDouble("AZ",a.z);
        t.putDouble("BX",b.x);t.putDouble("BY",b.y);t.putDouble("BZ",b.z);
        t.putDouble("H",horizontal);t.putDouble("V",vertical);t.putFloat("Thickness",thickness);
        t.putString("Texture",texture.toString());t.putInt("Color",color);
        if(routed()){
            var points=new net.minecraft.nbt.ListTag();for(var p:route){var n=new CompoundTag();n.putDouble("X",p.x);n.putDouble("Y",p.y);n.putDouble("Z",p.z);points.add(n);}t.put("Route",points);
        }return t;
    }
    public static CableVisual read(CompoundTag t){
        if(t.getInt("Schema")!=1||!t.hasUUID("Id"))throw new IllegalArgumentException("visual schema");
        for(String k:new String[]{"AX","AY","AZ","BX","BY","BZ","H","V","Thickness","Color"})if(!t.contains(k,99))throw new IllegalArgumentException(k);
        var route=new ArrayList<Vec3>();
        if(t.contains("Route")){if(!t.contains("Route",9))throw new IllegalArgumentException("route tag");var points=t.getList("Route",10);if(points.size()>4096||points.size()!=((net.minecraft.nbt.ListTag)t.get("Route")).size())throw new IllegalArgumentException("route list");for(var value:points){var n=(CompoundTag)value;for(var k:List.of("X","Y","Z"))if(!n.contains(k,6))throw new IllegalArgumentException("route coordinate");route.add(new Vec3(n.getDouble("X"),n.getDouble("Y"),n.getDouble("Z")));}}
        return new CableVisual(t.getUUID("Id"),new Vec3(t.getDouble("AX"),t.getDouble("AY"),t.getDouble("AZ")),
            new Vec3(t.getDouble("BX"),t.getDouble("BY"),t.getDouble("BZ")),t.getDouble("H"),t.getDouble("V"),
            t.getFloat("Thickness"),parseTexture(t.getString("Texture")),t.getInt("Color"),route);
    }
    private static ResourceLocation parseTexture(String value){
        var texture=ResourceLocation.tryParse(value);if(texture==null||value.isBlank())throw new IllegalArgumentException("texture");return texture;
    }
    public record Segment(Vec3 a,Vec3 b,float offset,float length){}
    public record Mesh(Vec3 cross1,Vec3 cross2,Map<Long,List<Segment>> columns){}
    /** Use IED's port of the exact legacy catenary; split every chord at chunk-column boundaries.
     * Cache once per immutable visual/LOD, not once per rendered frame. */
    public Mesh mesh(double step){
        if(routed()){
            var columns=new HashMap<Long,List<Segment>>();double offset=0;
            for(int i=1;i<route.size();i++){
                var p=route.get(i-1);var q=route.get(i);append(columns,p,q,offset);offset+=p.distanceTo(q);
            }
            var out=new HashMap<Long,List<Segment>>();columns.forEach((k,v)->out.put(k,List.copyOf(v)));
            return new Mesh(Vec3.ZERO,Vec3.ZERO,Map.copyOf(out));
        }
        var curve=new CableCurve(a,b,horizontal,vertical,thickness);
        var origin=new Vec3((a.x+b.x)*.5,a.y,(a.z+b.z)*.5);
        var columns=new HashMap<Long,List<Segment>>();
        curve.runForSegments((x1,y1,z1,x2,y2,z2,offset,length)->{
            var p=origin.add(x1,y1,z1);var q=origin.add(x2,y2,z2);
            if(!finite(p)||!finite(q))return;
            append(columns,p,q,Math.abs(offset));
        },Math.max(.25,Math.min(4,step)));
        var out=new HashMap<Long,List<Segment>>();columns.forEach((k,v)->out.put(k,List.copyOf(v)));
        return new Mesh(curve.cross1,curve.cross2,Map.copyOf(out));
    }
    public Vec3 cross1(Segment s,Mesh mesh){if(!routed())return mesh.cross1();var d=s.b().subtract(s.a());var reference=Math.abs(d.y)>1e-9?new Vec3(1,0,0):new Vec3(0,1,0);return reference.cross(d).normalize().scale(thickness*.5*Math.sqrt(2));}
    public Vec3 cross2(Segment s,Mesh mesh){return routed()?cross1(s,mesh).cross(s.b().subtract(s.a())).normalize().scale(thickness*.5*Math.sqrt(2)):mesh.cross2();}
    private static void append(Map<Long,List<Segment>> columns,Vec3 p,Vec3 q,double offset){
            var cuts=new TreeSet<Double>();cuts.add(0d);cuts.add(1d);
            boundaries(p.x,q.x,cuts);boundaries(p.z,q.z,cuts);
            double last=0;double chord=p.distanceTo(q);
            for(double end:cuts){
                if(end<=last)continue;
                var start=p.lerp(q,last);var finish=p.lerp(q,end);var mid=start.lerp(finish,.5);
                long key=ChunkPos.asLong((int)Math.floor(mid.x/16),(int)Math.floor(mid.z/16));
                columns.computeIfAbsent(key,k->new ArrayList<>()).add(new Segment(start,finish,(float)(Math.abs(offset)+chord*last),(float)(chord*(end-last))));
                last=end;
            }
    }
    private static void boundaries(double a,double b,Set<Double> cuts){
        if(Math.abs(b-a)<1e-12)return;
        int min=(int)Math.floor(Math.min(a,b)/16),max=(int)Math.floor(Math.max(a,b)/16);
        for(int i=min+1;i<=max;i++){double t=(16d*i-a)/(b-a);if(t>1e-10&&t<1-1e-10)cuts.add(t);}
    }
}
