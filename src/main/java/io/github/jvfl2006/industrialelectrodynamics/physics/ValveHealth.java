package io.github.jvfl2006.industrialelectrodynamics.physics;
import java.util.Arrays;
/** Equivalent module thermal histories; equal series-arm current, not switching waveforms. */
public final class ValveHealth {
    private final double[] temperature,damage;
    public ValveHealth(int count){if(count<6||count>48||count%6!=0)throw new IllegalArgumentException("valve count");temperature=new double[count];Arrays.fill(temperature,25);damage=new double[count];}
    public int count(){return temperature.length;}
    public void restore(int j,double t,double d){if(!Double.isFinite(t)||t< -100||t>10000||!Double.isFinite(d)||d<0||d>1)throw new IllegalArgumentException("valve history");temperature[j]=t;damage[j]=d;}
    public double temperature(int j){return temperature[j];}
    public double damage(int j){return damage[j];}
    public int failed(){int n=0;for(double d:damage)if(d>=1)n++;return n;}
    public double maxTemperature(){return Arrays.stream(temperature).max().orElse(25);}
    public double maxDamage(){return Arrays.stream(damage).max().orElse(0);}
    public void step(double heatJ,double[] current,double rated,double dt,double thermalMass,double coolant){
        if(!Double.isFinite(heatJ)||heatJ<0||current.length!=6||rated<=0||dt<=0||thermalMass<=0||!Double.isFinite(coolant))throw new IllegalArgumentException("module sample");
        double weight=0;for(double i:current){if(!Double.isFinite(i))throw new IllegalArgumentException("module current");weight+=i*i;}
        int tiers=count()/6;
        for(int j=0;j<count();j++){
            double a=current[j/tiers]/rated;
            double q=heatJ*(weight>1e-9?current[j/tiers]*current[j/tiers]/weight/tiers:1.0/count());
            double next=coolant+(temperature[j]-coolant)*Math.exp(-dt/30)+q/thermalMass;
            temperature[j]=Math.min(10000,next);
            double stress=Math.max(0,temperature[j]-90)/30+Math.max(0,Math.abs(a)-1)*2;
            damage[j]=Math.min(1,damage[j]+stress*stress*dt/600);
            if(temperature[j]>=160)damage[j]=1;
        }
    }
}
