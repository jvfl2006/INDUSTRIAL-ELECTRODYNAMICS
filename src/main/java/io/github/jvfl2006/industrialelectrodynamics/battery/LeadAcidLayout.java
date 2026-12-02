package io.github.jvfl2006.industrialelectrodynamics.battery;

import java.util.HashSet;

/**
 * Ordered locations of isolated, identical electrochemical compartments.
 * Slot index is X + columns*(Z + rows*deck). Each consecutive series-length
 * group forms a string. Electrical bridges are estimated by rectilinear routing.
 * Independent imbalance and explicit wire crossing/clearance are not yet modeled.
 */
public record LeadAcidLayout(LeadAcidDesign design,int busbarMm2,int[] slots) {
    public LeadAcidLayout { slots=slots.clone(); }
    @Override public int[] slots(){return slots.clone();}
    public record Grid(int columns,int rows,int decks,double widthM,double depthM,double heightM){
        public int size(){return columns*rows*decks;}
        public int slot(int x,int z,int y){return x+columns*(z+rows*y);}
        public int x(int slot){return slot%columns;}
        public int z(int slot){return slot/columns%rows;}
        public int y(int slot){return slot/(columns*rows);}
    }
    public record Compiled(LeadAcidDesign.Result geometry,BatteryProfile profile,Grid grid,double bridgeMetres,double copperKg){}
    public static Grid grid(LeadAcidDesign d,LeadAcidDesign.Case c){
        var r=d.calculate(c);double w=r.compartmentWidthM(),z=r.compartmentDepthM(),h=d.heightCm()*.01+.06;
        return new Grid((int)Math.floor(LeadAcidDesign.usableWidth(c)/w),(int)Math.floor(LeadAcidDesign.usableDepth(c)/z),(int)Math.floor(LeadAcidDesign.usableHeight(c)/h),w,z,h);
    }
    public static LeadAcidLayout auto(LeadAcidDesign d,LeadAcidDesign.Case c,int busbar){
        Grid g=grid(d,c);int count=d.series()*d.parallel();int[] slots=new int[count];
        // Serpentine packing keeps adjacent series links short.
        for(int i=0;i<count;i++){int y=i/(g.columns*g.rows),z=i/g.columns%g.rows,x=i%g.columns;slots[i]=g.slot(z%2==0?x:g.columns-1-x,z,y);}
        return new LeadAcidLayout(d,busbar,slots);
    }
    public LeadAcidLayout move(int index,int destination){
        if(index<0||index>=slots.length||destination<0)throw new IllegalArgumentException("Invalid compartment location");
        int[] next=slots.clone();int old=next[index];for(int j=0;j<next.length;j++)if(next[j]==destination){next[j]=old;break;}next[index]=destination;
        return new LeadAcidLayout(design,busbarMm2,next);
    }
    private static double distance(Grid g,int a,int b){return Math.abs(g.x(a)-g.x(b))*g.widthM+Math.abs(g.z(a)-g.z(b))*g.depthM+Math.abs(g.y(a)-g.y(b))*g.heightM;}
    private static double terminalDistance(Grid g,int a,LeadAcidDesign.Case c,boolean right){
        double x=.08+(g.x(a)+.5)*g.widthM,z=.08+(g.z(a)+.5)*g.depthM,y=.12+(g.y(a)+.5)*g.heightM;
        return Math.abs(x-(right?c.width-.25:.25))+Math.abs(z-.4375)+Math.abs(y-(c.height-.12));
    }
    public Compiled compile(LeadAcidDesign.Case c){
        var r=design.calculate(c);Grid g=grid(design,c);
        if(busbarMm2<10||busbarMm2>10000)throw new IllegalArgumentException("Busbar area 10..10000 mm2");
        if(slots.length!=design.series()*design.parallel())throw new IllegalArgumentException("Missing compartments");
        var seen=new HashSet<Integer>();for(int a:slots)if(a<0||a>=g.size()||!seen.add(a))throw new IllegalArgumentException("Overlapping or out-of-bounds compartment");
        double total=0,conductance=0,area=busbarMm2*1e-6;
        double perStringR=r.profile().r0*design.parallel();
        for(int branch=0;branch<design.parallel();branch++){
            int first=branch*design.series(),last=first+design.series()-1;
            // Slot order is negative to positive. A is left; reversed makes A negative.
            double length=terminalDistance(g,slots[first],c,!design.reversed())+terminalDistance(g,slots[last],c,design.reversed());
            for(int j=first;j<last;j++)length+=distance(g,slots[j],slots[j+1]);
            total+=length;conductance+=1/(perStringR+1.724e-8*length/area);
        }
        double copper=total*area*8960;
        double gross=(double)c.width*c.height*c.depth;
        if(r.volumeM3()+total*area>gross*.97||r.massKg()+copper>gross*4500)throw new IllegalArgumentException("Busbar volume or structural mass limit exceeded");
        // Conservative common terminal rating. It is an abuse threshold, not a clamp.
        double ratedA=2.5*busbarMm2;
        var profile=r.profile().withBusbar(1/conductance,ratedA,copper);
        return new Compiled(r,profile,g,total,copper);
    }
}
