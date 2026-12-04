package io.github.jvfl2006.industrialelectrodynamics.nativegrid;

import io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile;
import io.github.jvfl2006.industrialelectrodynamics.physics.PersistentSourceModel;
import io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings;
import java.util.*;

/** Native acceptance fixture: actual individual overhead spans and a closed two-pole circuit. */
public final class NativeBench {
    public record Circuit(UUID source,UUID load,List<UUID> cables,CableGeometry.Point end){}
    private NativeBench(){}
    public static Circuit install(NativeGrid grid,CableGeometry.Point start,int metres,boolean ac){
        if(metres<1||metres>50_000)throw new IllegalArgumentException("Bench length");
        int spans=(metres+79)/80;
        var cables=new ArrayList<UUID>();UUID a0=null,b0=null,a=null,b=null;
        for(int i=0;i<=spans;i++){
            double x=start.x()+Math.min(i*80,metres);
            UUID pa=UUID.randomUUID(),pb=UUID.randomUUID();
            grid.addTerminal(new NativeGrid.Terminal(pa,new CableGeometry.Point(x,start.y(),start.z())));
            grid.addTerminal(new NativeGrid.Terminal(pb,new CableGeometry.Point(x,start.y(),start.z()+3)));
            if(i==0){a0=pa;b0=pb;}
            else{
                var first=UUID.randomUUID();var second=UUID.randomUUID();
                grid.addCable(new NativeGrid.Cable(first,a,pa,CableProfile.IED_ALUMINIUM_240,20,false,false,0));
                grid.addCable(new NativeGrid.Cable(second,b,pb,CableProfile.IED_ALUMINIUM_240,20,false,false,0));
                cables.add(first);cables.add(second);
            }
            a=pa;b=pb;
        }
        var source=UUID.randomUUID();var load=UUID.randomUUID();
        var cfg=new SourceSettings(true,ac?0:240,ac?240:0,ac?60:0,0,.1,100);
        var model=new PersistentSourceModel();model.configure(cfg);
        grid.addSource(new NativeGrid.Source(source,a0,b0,model.snapshot()));
        grid.addLoad(new NativeGrid.Load(load,a,b,100));
        return new Circuit(source,load,List.copyOf(cables),new CableGeometry.Point(start.x()+metres,start.y(),start.z()));
    }
}
