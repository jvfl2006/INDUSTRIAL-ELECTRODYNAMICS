package io.github.jvfl2006.industrialelectrodynamics.visual;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.ChunkPos;
import org.patryk3211.powergrid.electricity.wire.CurveParameters;
import org.patryk3211.powergrid.electricity.wire.HangingWireEntity;

/** Immutable presentation snapshot. Native PG remains the electrical authority. */
public record CableVisual(UUID id, Vec3 a, Vec3 b, double horizontal, double vertical,
                          float thickness, ResourceLocation texture, int color) {
    public CableVisual {
        Objects.requireNonNull(id);Objects.requireNonNull(texture);
        if(!finite(a)||!finite(b)||a.distanceToSqr(b)<1e-10||a.distanceToSqr(b)>512*512
            ||!Double.isFinite(horizontal)||horizontal<1||horizontal>16
            ||!Double.isFinite(vertical)||vertical<1||vertical>16
            ||!Float.isFinite(thickness)||thickness<=0||thickness>1)
            throw new IllegalArgumentException("invalid cable visual");
    }
    private static boolean finite(Vec3 p){return p!=null&&Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z)&&Math.abs(p.x)<=3e7&&Math.abs(p.z)<=3e7&&Math.abs(p.y)<=4096;}
    public static CableVisual capture(HangingWireEntity h){
        var e=h.getWireEntry();
        if(e==null||h.terminalPos1==null||h.terminalPos2==null||h.curveParams==null)return null;
        try{return new CableVisual(h.getUUID(),h.terminalPos1,h.terminalPos2,e.horizontalCoefficient(),e.verticalCoefficient(),(float)e.wireThickness(),e.texture(),h.getColor()|0xff000000);}
        catch(IllegalArgumentException invalid){return null;}
    }
    public CableVisual exposed(){return new CableVisual(id,a,b,horizontal,vertical,thickness,new ResourceLocation("powergrid","textures/special/copper_wire.png"),-1);}
    public CompoundTag write(){
        var t=new CompoundTag();t.putInt("Schema",1);t.putUUID("Id",id);
        t.putDouble("AX",a.x);t.putDouble("AY",a.y);t.putDouble("AZ",a.z);
        t.putDouble("BX",b.x);t.putDouble("BY",b.y);t.putDouble("BZ",b.z);
        t.putDouble("H",horizontal);t.putDouble("V",vertical);t.putFloat("Thickness",thickness);
        t.putString("Texture",texture.toString());t.putInt("Color",color);return t;
    }
    public static CableVisual read(CompoundTag t){
        if(t.getInt("Schema")!=1||!t.hasUUID("Id"))throw new IllegalArgumentException("visual schema");
        for(String k:new String[]{"AX","AY","AZ","BX","BY","BZ","H","V","Thickness","Color"})if(!t.contains(k,99))throw new IllegalArgumentException(k);
        return new CableVisual(t.getUUID("Id"),new Vec3(t.getDouble("AX"),t.getDouble("AY"),t.getDouble("AZ")),
            new Vec3(t.getDouble("BX"),t.getDouble("BY"),t.getDouble("BZ")),t.getDouble("H"),t.getDouble("V"),
            t.getFloat("Thickness"),parseTexture(t.getString("Texture")),t.getInt("Color"));
    }
    private static ResourceLocation parseTexture(String value){
        var texture=ResourceLocation.tryParse(value);if(texture==null||value.isBlank())throw new IllegalArgumentException("texture");return texture;
    }
    public record Segment(Vec3 a,Vec3 b,float offset,float length){}
    public record Mesh(Vec3 cross1,Vec3 cross2,Map<Long,List<Segment>> columns){}
    /** Reuse PG's exact catenary; split every chord at chunk-column boundaries.
     * Cache once per immutable visual/LOD, not once per rendered frame. */
    public Mesh mesh(double step){
        var curve=new CurveParameters(a,b,horizontal,vertical,thickness);
        var origin=new Vec3((a.x+b.x)*.5,a.y,(a.z+b.z)*.5);
        var columns=new HashMap<Long,List<Segment>>();
        curve.runForSegments((x1,y1,z1,x2,y2,z2,offset,length)->{
            var p=origin.add(x1,y1,z1);var q=origin.add(x2,y2,z2);
            if(!finite(p)||!finite(q))return;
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
        },Math.max(.25,Math.min(4,step)));
        var out=new HashMap<Long,List<Segment>>();columns.forEach((k,v)->out.put(k,List.copyOf(v)));
        return new Mesh(curve.cross1,curve.cross2,Map.copyOf(out));
    }
    private static void boundaries(double a,double b,Set<Double> cuts){
        if(Math.abs(b-a)<1e-12)return;
        int min=(int)Math.floor(Math.min(a,b)/16),max=(int)Math.floor(Math.max(a,b)/16);
        for(int i=min+1;i<=max;i++){double t=(16d*i-a)/(b-a);if(t>1e-10&&t<1-1e-10)cuts.add(t);}
    }
}
