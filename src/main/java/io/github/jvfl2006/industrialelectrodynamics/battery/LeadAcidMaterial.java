package io.github.jvfl2006.industrialelectrodynamics.battery;

/** Bulk material accounting in game units; no crafting or charging energy is implicit. */
public enum LeadAcidMaterial {
    POSITIVE("lead_positive_plate_stock","Positive plates","10 kg",10),
    NEGATIVE("lead_negative_plate_stock","Negative plates","10 kg",10),
    SEPARATOR("lead_separator_stock","Separators","5 m2",5),
    ELECTROLYTE("lead_electrolyte_stock","Electrolyte","10 L",10),
    PARTITION("lead_partition_stock","Dividers","5 m2",5),
    COPPER("lead_busbar_stock","Copper","10 kg",10);
    public final String id,label,unit;public final double quantity;
    LeadAcidMaterial(String id,String label,String unit,double quantity){this.id=id;this.label=label;this.unit=unit;this.quantity=quantity;}
    public static final int STOCK_LIMIT=1_000_000;
    public static int[] requirements(LeadAcidLayout l,LeadAcidDesign.Case c){
        var r=l.compile(c);var d=l.design();var g=r.grid();var geom=r.geometry();int cells=d.series()*d.parallel();
        double area=d.widthCm()*.01*d.heightCm()*.01;
        double separators=2.0*d.positivePlates()*area*cells;
        double partitions=2.0*(g.widthM()*g.depthM()+g.widthM()*g.heightM()+g.depthM()*g.heightM())*cells;
        double[] required={geom.positiveKg(),geom.negativeKg(),separators,geom.electrolyteLitres(),partitions,r.copperKg()};
        int[] stock=new int[values().length];
        for(var m:values()){
            double n=Math.ceil(required[m.ordinal()]/m.quantity);
            if(!Double.isFinite(n)||n<0||n>STOCK_LIMIT)throw new IllegalArgumentException("Material requirement out of range");
            stock[m.ordinal()]=(int)n;
        }
        return stock;
    }
    public static int[] restore(int[] stock){
        if(stock.length!=values().length)throw new IllegalArgumentException("Invalid material stock size");
        int[] s=stock.clone();for(int n:s)if(n<0||n>STOCK_LIMIT)throw new IllegalArgumentException("Invalid material stock count");
        return s;
    }
    public static int[] consume(int[] stock,int[] need){
        int[] s=restore(stock),n=restore(need);
        for(var m:values())if(s[m.ordinal()]<n[m.ordinal()])throw new IllegalArgumentException("Missing "+m.label+": "+(n[m.ordinal()]-s[m.ordinal()])+" bundles");
        for(int i=0;i<s.length;i++)s[i]-=n[i];
        return s;
    }
}
