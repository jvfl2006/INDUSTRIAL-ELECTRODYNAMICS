package io.github.jvfl2006.industrialelectrodynamics.battery;

import java.util.HashSet;

/** Manufacturable-cell pack geometry, SI units. Slots are ordered by series group,
 * then by parallel member; each member occupies one physical slot. */
public record CellPackDesign(BatteryChemistry chemistry, LeadAcidDesign.Case enclosure,
    int series,int parallel,int clearanceMm,int busbarMm2,boolean reversed,int[] slots) {
    public static final int MAX_CELLS=4096;
    public enum Form { CYLINDRICAL, PRISMATIC, VENTED }
    public record CellSize(Form form,double x,double y,double z) {}
    public record Grid(int columns,int rows,int decks,double x,double y,double z) {
        public int size(){return Math.multiplyExact(Math.multiplyExact(columns,rows),decks);}
        public int ix(int i){return i%columns;}
        public int iz(int i){return i/columns%rows;}
        public int iy(int i){return i/(columns*rows);}
    }
    public record Compiled(Grid grid,BatteryProfile group,double nominalV,double ah,
        double copperM,double copperKg,double busbarR,double massKg,double occupiedFraction,
        double continuousA,double chargeA,int cells) {}
    public CellPackDesign {
        if(chemistry==null||enclosure==null||slots==null)throw new IllegalArgumentException("Missing pack design");
        slots=slots.clone();
    }
    @Override public int[] slots(){return slots.clone();}
    public static CellSize cellSize(BatteryChemistry c){
        return switch(c){
            case LI_ION -> new CellSize(Form.CYLINDRICAL,.0216,.0708,.0216);
            case NMC -> new CellSize(Form.PRISMATIC,.1206,.0691,.0126);
            case LFP -> new CellSize(Form.PRISMATIC,.1742,.208,.073);
            case LTO -> new CellSize(Form.PRISMATIC,.116,.106,.022);
            case NICD -> new CellSize(Form.VENTED,.195,.411,.0395); // conservative half of 79 mm two-cell block
            case NIMH -> new CellSize(Form.CYLINDRICAL,.01435,.0504,.01435);
            case SODIUM_ION -> new CellSize(Form.CYLINDRICAL,.0334,.1403,.0334);
            default -> throw new IllegalArgumentException("Use flooded lead-acid design for lead");
        };
    }
    private static void limits(int s,int p,int clearance,int busbar){
        if(s<1||s>256||p<1||p>128||(long)s*p>MAX_CELLS||clearance<2||clearance>100||busbar<10||busbar>10000)
            throw new IllegalArgumentException("Invalid series/parallel, clearance or busbar");
    }
    public static Grid grid(BatteryChemistry c,LeadAcidDesign.Case box,int clearance){
        if(clearance<2||clearance>100)throw new IllegalArgumentException("Cell clearance 2..100 mm");
        var cell=cellSize(c);double gap=clearance*.001;
        double x=cell.x+gap,y=cell.y+gap+.025,z=cell.z+gap;
        return new Grid((int)Math.floor(LeadAcidDesign.usableWidth(box)/x),
            (int)Math.floor(LeadAcidDesign.usableDepth(box)/z),
            (int)Math.floor(LeadAcidDesign.usableHeight(box)/y),x,y,z);
    }
    public static CellPackDesign auto(BatteryChemistry c,LeadAcidDesign.Case box,int s,int p,int clearance,int busbar,boolean reversed){
        limits(s,p,clearance,busbar);var g=grid(c,box,clearance);
        if(g.size()<s*p)throw new IllegalArgumentException("Cells do not fit");
        int[] slots=new int[s*p];
        for(int i=0;i<slots.length;i++){
            int y=i/(g.columns*g.rows),z=i/g.columns%g.rows,x=i%g.columns;
            slots[i]=(z%2==0?x:g.columns-1-x)+g.columns*(z+g.rows*y);
        }
        return new CellPackDesign(c,box,s,p,clearance,busbar,reversed,slots);
    }
    public CellPackDesign move(int index,int to){
        if(index<0||index>=slots.length||to<0||to>=grid(chemistry,enclosure,clearanceMm).size())
            throw new IllegalArgumentException("Invalid slot");
        int[] n=slots.clone();for(int j=0;j<n.length;j++)if(n[j]==to){n[j]=n[index];break;}
        n[index]=to;return new CellPackDesign(chemistry,enclosure,series,parallel,clearanceMm,busbarMm2,reversed,n);
    }
    private static double distance(Grid g,int a,int b){
        return Math.abs(g.ix(a)-g.ix(b))*g.x+Math.abs(g.iy(a)-g.iy(b))*g.y+Math.abs(g.iz(a)-g.iz(b))*g.z;
    }
    private static double terminal(Grid g,int a,LeadAcidDesign.Case box,boolean right){
        return Math.abs(.08+(g.ix(a)+.5)*g.x-(right?box.width-.25:.25))+
          Math.abs(.12+(g.iy(a)+.5)*g.y-(box.height-.12))+
          Math.abs(.08+(g.iz(a)+.5)*g.z-.4375);
    }
    public Compiled compile(){
        limits(series,parallel,clearanceMm,busbarMm2);var g=grid(chemistry,enclosure,clearanceMm);
        if(slots.length!=series*parallel||g.size()<slots.length)throw new IllegalArgumentException("Invalid cell count");
        var seen=new HashSet<Integer>();for(int i:slots)if(i<0||i>=g.size()||!seen.add(i))throw new IllegalArgumentException("Cell overlap or outside case");
        double seriesM=terminal(g,slots[0],enclosure,!reversed)+terminal(g,slots[(series-1)*parallel],enclosure,reversed);
        double parallelM=0,parallelEffectiveM=0;
        for(int s=0;s<series;s++){
            int first=s*parallel;
            if(s+1<series)seriesM+=distance(g,slots[first],slots[first+parallel]);
            for(int j=1;j<parallel;j++){
                double length=2*distance(g,slots[first+j-1],slots[first+j]);parallelM+=length;
                // Symmetric members draw equal current; the upstream busbar
                // segment carries all members downstream. I^2 weighting is
                // distinct from the physical copper volume and mass.
                double fraction=(double)(parallel-j)/parallel;
                parallelEffectiveM+=length*fraction*fraction;
            }
        }
        // Equivalent loss with equal cell current sharing. Explicit unequal branch
        // currents and exact routed conductor crossings are outside this model.
        double copperM=seriesM+parallelM,area=busbarMm2*1e-6,copperKg=copperM*area*8960;
        double surface=2.0*(enclosure.width*enclosure.height+enclosure.width*enclosure.depth+enclosure.height*enclosure.depth);
        var group=BatteryProfile.cellGroup(chemistry,parallel,Math.max(.01,4*surface/series));
        double gross=(double)enclosure.width*enclosure.height*enclosure.depth;
        double occupied=(g.x*g.y*g.z*slots.length+copperM*area)/gross;
        double mass=group.massKg*series+copperKg;
        if(occupied>.97||mass>4500*gross)throw new IllegalArgumentException("Case volume or mass exceeded");
        return new Compiled(g,group,group.nominalV*series,group.ah,copperM,copperKg,
            Math.max(1e-9,1.724e-8*(seriesM+parallelEffectiveM)/area),mass,occupied,
            Math.min(group.continuous,2.5*busbarMm2),Math.min(group.maxCharge,2.5*busbarMm2),slots.length);
    }
}
