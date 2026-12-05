package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import io.github.jvfl2006.industrialelectrodynamics.physics.RemoteCableThermal;
import io.github.jvfl2006.industrialelectrodynamics.visual.CableVisual;

/** Split a completed routed physical cable at a real interior point. Preserve
 * exact path, paid stock, conductor resistance, color and thermal capacity.
 * The junction is a single ideal MNA node with a persistent UUID. */
final class NativeCableSplit {
    final NativeCableViewState original,left,right;
    final EmbeddedPermanentGrid.Device junction;
    private NativeCableSplit(NativeCableViewState original,NativeCableViewState left,NativeCableViewState right,EmbeddedPermanentGrid.Device junction){
        this.original=original;this.left=left;this.right=right;this.junction=junction;
    }
    static NativeCableSplit prepare(NativeCableViewState old,int segment,double fraction){
        var route=old.visual().route();var install=old.installation();
        if(route.size()<2||segment<0||segment>=route.size()-1||!Double.isFinite(fraction)||fraction<=0||fraction>=1||install.count()<2||old.physical().thermal().conductorFailed())throw new IllegalArgumentException("invalid routed split");
        var point=route.get(segment).lerp(route.get(segment+1),fraction);
        if(point.distanceToSqr(route.get(segment))<1e-10||point.distanceToSqr(route.get(segment+1))<1e-10)throw new IllegalArgumentException("degenerate split point");
        var a=new ArrayList<>(route.subList(0,segment+1));a.add(point);
        var b=new ArrayList<Vec3>();b.add(point);b.addAll(route.subList(segment+1,route.size()));
        double lenA=NativeCableRoute.length(a),lenB=NativeCableRoute.length(b),total=lenA+lenB;
        if(total<=0||Math.abs(total-old.physical().thermal().length())>Math.max(1e-6,total*1e-6))throw new IllegalArgumentException("route/thermal length mismatch");
        int n=Math.max(1,Math.min(install.count()-1,(int)Math.round(install.count()*lenA/total)));
        var j=NativeCableJunction.device(UUID.randomUUID(),point);var endpoint=NativeCableJunction.endpoint(j);
        double ratio=old.physical().thermal().profile().legacy()?n/(double)install.count():lenA/total;
        double firstR=old.physical().resistance()*ratio;
        var first=part(old,install.a(),endpoint,a,n,lenA,firstR);
        var second=part(old,endpoint,install.b(),b,install.count()-n,lenB,old.physical().resistance()-firstR);
        return new NativeCableSplit(old,first,second,j);
    }
    record SegmentCut(NativeCableViewState original,NativeCableViewState left,NativeCableViewState right,EmbeddedPermanentGrid.Device leftEnd,EmbeddedPermanentGrid.Device rightEnd,int recovered){}
    /** Remove a positive interior interval. Each surviving stub has its own
     * ideal open node. Rounding never creates a paid cable item. */
    static SegmentCut cut(NativeCableViewState old,int first,double f,int last,double g){
        var route=old.visual().route();var install=old.installation();int count=install.count();
        if(first>last||(first==last&&f>g))return cut(old,last,g,first,f);
        if(route.size()<2||first<0||last>=route.size()-1||!Double.isFinite(f)||!Double.isFinite(g)||f<=0||f>=1||g<=0||g>=1||count<2||old.physical().thermal().conductorFailed())
            throw new IllegalArgumentException("invalid routed interval");
        var pa=route.get(first).lerp(route.get(first+1),f);var pb=route.get(last).lerp(route.get(last+1),g);
        var a=new ArrayList<>(route.subList(0,first+1));a.add(pa);
        var b=new ArrayList<Vec3>();b.add(pb);b.addAll(route.subList(last+1,route.size()));
        double lenA=NativeCableRoute.length(a),lenB=NativeCableRoute.length(b),total=NativeCableRoute.length(route),removed=total-lenA-lenB;
        if(lenA<1e-5||lenB<1e-5||removed<1e-5||Math.abs(total-old.physical().thermal().length())>Math.max(1e-6,total*1e-6))throw new IllegalArgumentException("degenerate cut interval");
        int recovered=Math.min(count-2,(int)Math.floor(count*removed/total+1e-9));
        int retained=count-recovered;int n=Math.max(1,Math.min(retained-1,(int)Math.round(retained*lenA/(lenA+lenB))));
        var ja=NativeCableJunction.device(UUID.randomUUID(),pa);var jb=NativeCableJunction.device(UUID.randomUUID(),pb);
        boolean legacy=old.physical().thermal().profile().legacy();double r=old.physical().resistance();
        var left=part(old,install.a(),NativeCableJunction.endpoint(ja),a,n,lenA,r*(legacy?n/(double)count:lenA/total));
        var right=part(old,NativeCableJunction.endpoint(jb),install.b(),b,retained-n,lenB,r*(legacy?(retained-n)/(double)count:lenB/total));
        return new SegmentCut(old,left,right,ja,jb,recovered);
    }
    private static NativeCableViewState part(NativeCableViewState old,CableSavedState.Endpoint a,CableSavedState.Endpoint b,List<Vec3> path,int count,double length,double resistance){
        var id=UUID.randomUUID();var i=old.installation();var heat=old.physical().thermal();var v=old.visual();
        double ratio=count/(double)i.count();
        var nextHeat=new RemoteCableThermal.State(heat.profile(),length,heat.temperature(),heat.capacity()*ratio,heat.cooling()*ratio,heat.ambient(),heat.threshold(),heat.overheatTicks(),heat.limit(),heat.insulationFailed(),false,heat.profile().legacy()?count:0);
        var pa=path.get(0);var pb=path.get(path.size()-1);
        var visual=new CableVisual(id,pa,pb,v.horizontal(),v.vertical(),v.thickness(),v.texture(),v.color(),path);
        var install=new CableSavedState(a,b,i.item(),count,i.color(),i.temperature(),i.overheatTicks(),i.insulationFailed(),false,BlockPos.containing((pa.x+pb.x)*.5,pa.y,(pa.z+pb.z)*.5),pa,pb);
        return new NativeCableViewState(id,install,new PhysicalCableSnapshot(id,resistance,nextHeat,visual));
    }
}
