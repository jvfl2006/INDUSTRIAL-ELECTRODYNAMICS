package io.github.jvfl2006.industrialelectrodynamics.physics;

/** One 20 TPS loaded cable step. Float operations and the pre-step burnout
 * latch deliberately match the pinned legacy entity behavior. No entity or
 * electrical-network dependencies. Unavailable input retains the last state. */
public final class LoadedCableThermal {
    private LoadedCableThermal(){}
    public record Sample(float temperature,int overheatTicks,boolean overheated){}
    public static Sample step(float temperature,int ticks,int limit,float amps,float resistance,
                              float cooling,float ambient,float capacity,float threshold){
        boolean overheated=ticks>=limit;
        var prior=new Sample(temperature,ticks,overheated);
        if(overheated||limit<1||ticks<0||!Float.isFinite(temperature)||!Float.isFinite(amps)
            ||!Float.isFinite(resistance)||resistance<=0||!Float.isFinite(cooling)||cooling<0
            ||!Float.isFinite(ambient)||!Float.isFinite(capacity)||capacity<=0||!Float.isFinite(threshold))
            return prior;
        float energy=0;
        energy+=amps*amps*resistance/20f;
        energy-=cooling*(temperature-ambient)/20f;
        float next=temperature+energy/capacity;
        if(!Float.isFinite(next)||!Float.isFinite(energy))return prior;
        if(next>threshold&&energy>0)ticks++;
        else if(energy<=0){ticks=0;if(next>threshold+10)next=threshold+10;}
        return new Sample(next,ticks,overheated);
    }
}
