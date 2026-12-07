package io.github.jvfl2006.industrialelectrodynamics.battery;

import java.util.*;

/** Geometry-dependent, energy-conserving heat exchange between series groups.
 * All members of a parallel group share one temperature and heat capacity.
 * Conductances are gameplay estimates rather than material safety predictions. */
public final class CellPackThermal {
    private record Link(int a,int b,double wattsPerKelvin){}
    private final List<Link> links;
    private final int groups;
    private final double capacity;
    public CellPackThermal(CellPackDesign design,CellPackDesign.Compiled pack){
        groups=design.series();capacity=pack.group().heatCapacity;
        var grid=pack.grid();int[] slots=design.slots();
        Map<Integer,Integer> occupied=new HashMap<>();
        for(int i=0;i<slots.length;i++)occupied.put(slots[i],i/design.parallel());
        Map<Long,Double> conductance=new TreeMap<>();
        var size=CellPackDesign.cellSize(design.chemistry());
        double gap=design.clearanceMm()*.001;
        double k= switch(size.form()){case CYLINDRICAL->.045;case PRISMATIC->.10;case VENTED->.06;};
        for(int i=0;i<slots.length;i++){
            int slot=slots[i],a=i/design.parallel();
            if(grid.ix(slot)+1<grid.columns())connect(occupied,conductance,a,slot+1,k*size.y()*size.z()/gap);
            if(grid.iz(slot)+1<grid.rows())connect(occupied,conductance,a,slot+grid.columns(),k*size.x()*size.y()/gap);
            if(grid.iy(slot)+1<grid.decks())connect(occupied,conductance,a,slot+grid.columns()*grid.rows(),k*size.x()*size.z()/(gap+.025));
        }
        var result=new ArrayList<Link>();
        conductance.forEach((key,value)->result.add(new Link((int)(key>>>32),(int)(long)key,value)));
        links=List.copyOf(result);
    }
    private static void connect(Map<Integer,Integer> occupied,Map<Long,Double> result,int a,int neighbor,double g){
        Integer b=occupied.get(neighbor);if(b==null||a==b)return;
        long key=((long)Math.min(a,b)<<32)|(Math.max(a,b)&0xffffffffL);
        result.merge(key,g,Double::sum);
    }
    public int connections(){return links.size();}
    public CellPackPhysics.State exchange(CellPackPhysics.State state,double dt,double supplementalHeatJ,double failureC){
        if(!Double.isFinite(dt)||dt<0||!Double.isFinite(supplementalHeatJ)||supplementalHeatJ<0)throw new IllegalArgumentException("Invalid heat exchange");
        var cells=state.groups();if(cells.length!=groups)throw new IllegalArgumentException("Thermal topology mismatch");
        double[] t=new double[groups];
        for(int i=0;i<groups;i++)t[i]=cells[i].celsius()+supplementalHeatJ/(groups*capacity);
        // Pairwise exact exponential exchange, positivity-preserving even at large dt.
        for(var e:links){
            double delta=(t[e.a]-t[e.b])*.5*-Math.expm1(-2*e.wattsPerKelvin*dt/capacity);
            t[e.a]-=delta;t[e.b]+=delta;
        }
        for(int i=0;i<groups;i++){
            var g=cells[i];cells[i]=BatteryPhysics.restore(g.soc(),g.soh(),g.polarization(),t[i],g.cycles(),g.damage(),g.heatJ(),g.terminalJ(),g.failed()||t[i]>=failureC);
        }
        // Supplemental heat is already recorded as busbar/BMS loss in the electrical ledger.
        // Heat exchange is not additional generation, and must not increment cumulative heatJ.
        return new CellPackPhysics.State(cells,state.busbarHeatJ(),state.terminalJ(),state.balanceHeatJ());
    }
}
