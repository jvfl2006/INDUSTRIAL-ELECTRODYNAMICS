package io.github.jvfl2006.industrialelectrodynamics.physics;

/** Pure material recovery and energized cutting rule of the original wires. */
public record CableCut(int recovered,float damage) {
    public static CableCut calculate(int count,double current,float threshold,boolean correctTool){
        if(count<0||!Float.isFinite(threshold)||threshold<=0)
            throw new IllegalArgumentException("invalid cable cutting inputs");
        int recovered=correctTool?count:(int)(count*.75f);
        float effective=correctTool?threshold:threshold*.5f;
        double amps=Math.abs(current);
        // Unavailable current must not be presented as a verified live reading.
        float damage=Double.isFinite(amps)&&amps>=effective?(float)Math.min(Float.MAX_VALUE,amps/effective):0;
        return new CableCut(recovered,damage);
    }
}
