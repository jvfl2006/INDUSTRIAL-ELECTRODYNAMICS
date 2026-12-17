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
    record Merge(NativeCableViewState first,NativeCableViewState second,CableSavedState.Endpoint junction,NativeCableViewState merged){}
    /** Join two series pieces without inventing cable items, resistance or heat.
     * Refuse different materials, insulation states or thermally incompatible
     * pieces instead of silently averaging away a fault. */
    static Merge merge(NativeCableViewState first,NativeCableViewState second,CableSavedState.Endpoint junction){
        if(first.id().equals(second.id())||junction.junction()==null)throw new IllegalArgumentException("invalid merge identity");
        var i=first.installation();var j=second.installation();var x=first.physical().thermal();var y=second.physical().thermal();
        var a=first.visual();var b=second.visual();
        if(!a.routed()||!b.routed()||!i.item().equals(j.item())||i.color()!=j.color()||a.color()!=b.color()||
            !a.texture().equals(b.texture())||a.thickness()!=b.thickness()||a.horizontal()!=b.horizontal()||a.vertical()!=b.vertical()||
            x.profile()!=y.profile()||x.conductorFailed()||y.conductorFailed()||x.insulationFailed()!=y.insulationFailed()||
            x.ambient()!=y.ambient()||x.threshold()!=y.threshold()||x.limit()!=y.limit()||x.overheatTicks()!=y.overheatTicks())
            throw new IllegalArgumentException("incompatible cable merge");
        boolean reverseA=i.a().equals(junction),reverseB=j.b().equals(junction);
        if(!(reverseA||i.b().equals(junction))||!(reverseB||j.a().equals(junction)))throw new IllegalArgumentException("merge endpoints");
        var start=reverseA?i.b():i.a();var end=reverseB?j.a():j.b();
        if(start.equals(end))throw new IllegalArgumentException("merge loop");
        var route=new ArrayList<>(a.route());if(reverseA)Collections.reverse(route);
        var next=new ArrayList<>(b.route());if(reverseB)Collections.reverse(next);
        if(!route.get(route.size()-1).equals(next.get(0)))throw new IllegalArgumentException("merge gap");
        route.addAll(next.subList(1,next.size()));
        double length=NativeCableRoute.length(route),capacity=x.capacity()+y.capacity(),resistance=first.physical().resistance()+second.physical().resistance();
        if(length>x.profile().maxSpan||Math.abs(length-x.length()-y.length())>Math.max(1e-6,length*1e-6))throw new IllegalArgumentException("merge length");
        int count=Math.addExact(i.count(),j.count());
        double temp=(x.capacity()*x.temperature()+y.capacity()*y.temperature())/capacity;
        var heat=new RemoteCableThermal.State(x.profile(),length,temp,capacity,x.cooling()+y.cooling(),x.ambient(),x.threshold(),x.overheatTicks(),x.limit(),x.insulationFailed(),false,x.profile().legacy()?count:0);
        if(Math.abs(heat.resistance()-resistance)>Math.max(1e-9,resistance*1e-6))throw new IllegalArgumentException("merge cannot preserve electrical and thermal state");
        var id=UUID.randomUUID();var pa=route.get(0);var pb=route.get(route.size()-1);
        var visual=new CableVisual(id,pa,pb,a.horizontal(),a.vertical(),a.thickness(),a.texture(),a.color(),route);
        var install=new CableSavedState(start,end,i.item(),count,i.color(),(float)temp,Math.min(127,heat.overheatTicks()),heat.insulationFailed(),false,BlockPos.containing((pa.x+pb.x)*.5,pa.y,(pa.z+pb.z)*.5),pa,pb);
        return new Merge(first,second,junction,new NativeCableViewState(id,install,new PhysicalCableSnapshot(id,resistance,heat,visual)));
    }
    private static void sameGeometry(NativeCableViewState expected,NativeCableViewState actual){
        var a=expected.installation();var b=actual.installation();
        if(!expected.id().equals(actual.id())||!expected.visual().equals(actual.visual())||
            !a.a().equals(b.a())||!a.b().equals(b.b())||!a.item().equals(b.item())||a.count()!=b.count()||
            actual.physical().thermal().conductorFailed())throw new IllegalArgumentException("cable geometry changed before edit");
    }
    private static NativeCableViewState rebasePart(NativeCableViewState actual,NativeCableViewState template,double resistance){
        var i=template.installation();return part(actual,i.a(),i.b(),template.visual().route(),i.count(),
            template.physical().thermal().length(),resistance,template.id());
    }
    static NativeCableSplit rebase(NativeCableSplit plan,NativeCableViewState actual){
        sameGeometry(plan.original,actual);var heat=actual.physical().thermal();
        double ratio=heat.profile().legacy()?plan.left.installation().count()/(double)actual.installation().count():plan.left.physical().thermal().length()/heat.length();
        double first=actual.physical().resistance()*ratio;
        return new NativeCableSplit(actual,rebasePart(actual,plan.left,first),rebasePart(actual,plan.right,actual.physical().resistance()-first),plan.junction);
    }
    static SegmentCut rebase(SegmentCut plan,NativeCableViewState actual){
        sameGeometry(plan.original(),actual);var heat=actual.physical().thermal();double r=actual.physical().resistance();
        double a=heat.profile().legacy()?plan.left().installation().count()/(double)actual.installation().count():plan.left().physical().thermal().length()/heat.length();
        double b=heat.profile().legacy()?plan.right().installation().count()/(double)actual.installation().count():plan.right().physical().thermal().length()/heat.length();
        return new SegmentCut(actual,rebasePart(actual,plan.left(),r*a),rebasePart(actual,plan.right(),r*b),plan.leftEnd(),plan.rightEnd(),plan.recovered());
    }
    static Merge rebase(Merge plan,NativeCableViewState first,NativeCableViewState second){
        sameGeometry(plan.first(),first);sameGeometry(plan.second(),second);var next=merge(first,second,plan.junction());
        var v=next.merged();var old=v.visual();var id=plan.merged().id();
        var visual=new CableVisual(id,old.a(),old.b(),old.horizontal(),old.vertical(),old.thickness(),old.texture(),old.color(),old.route());
        var view=new NativeCableViewState(id,v.installation(),new PhysicalCableSnapshot(id,v.physical().resistance(),v.physical().thermal(),visual));
        return new Merge(first,second,plan.junction(),view);
    }
    private static NativeCableViewState part(NativeCableViewState old,CableSavedState.Endpoint a,CableSavedState.Endpoint b,List<Vec3> path,int count,double length,double resistance){
        return part(old,a,b,path,count,length,resistance,UUID.randomUUID());
    }
    private static NativeCableViewState part(NativeCableViewState old,CableSavedState.Endpoint a,CableSavedState.Endpoint b,List<Vec3> path,int count,double length,double resistance,UUID id){
        var i=old.installation();var heat=old.physical().thermal();var v=old.visual();
        double ratio=heat.profile().legacy()?count/(double)i.count():length/heat.length();
        var nextHeat=new RemoteCableThermal.State(heat.profile(),length,heat.temperature(),heat.capacity()*ratio,heat.cooling()*ratio,heat.ambient(),heat.threshold(),heat.overheatTicks(),heat.limit(),heat.insulationFailed(),false,heat.profile().legacy()?count:0);
        var pa=path.get(0);var pb=path.get(path.size()-1);
        var visual=new CableVisual(id,pa,pb,v.horizontal(),v.vertical(),v.thickness(),v.texture(),v.color(),path);
        var install=new CableSavedState(a,b,i.item(),count,i.color(),i.temperature(),i.overheatTicks(),i.insulationFailed(),false,BlockPos.containing((pa.x+pb.x)*.5,pa.y,(pa.z+pb.z)*.5),pa,pb);
        return new NativeCableViewState(id,install,new PhysicalCableSnapshot(id,resistance,nextHeat,visual));
    }
}
