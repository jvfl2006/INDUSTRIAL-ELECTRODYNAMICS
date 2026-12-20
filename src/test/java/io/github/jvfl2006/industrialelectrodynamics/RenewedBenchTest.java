package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class RenewedBenchTest {
    static UUID id(long n){return new UUID(0,n);}
    static EmbeddedPermanentGrid.Device source(long n,int z){
        var c=new CompoundTag(); c.putBoolean("Enabled",true);c.putBoolean("EarthReference",false);
        c.putDouble("DC",240);c.putDouble("RMS",0);c.putDouble("Hz",0);c.putDouble("Phase",0);
        c.putDouble("Resistance",.25);c.putDouble("TripAmps",1000);
        var s=new CompoundTag();s.put("IEDSource",c);
        return new EmbeddedPermanentGrid.Device(id(n),new BlockPos(0,64,z).asLong(),"source",s);
    }
    static EmbeddedPermanentGrid.Device resistor(long n,int z){
        var c=new CompoundTag();c.putDouble("temperature",20);c.putDouble("dissipated",0);c.putDouble("damage",0);c.putDouble("resistance",100);
        var s=new CompoundTag();s.put("IEDDevice",c);
        return new EmbeddedPermanentGrid.Device(id(n),new BlockPos(0,64,z).asLong(),"RESISTOR_BENCH",s);
    }
    static EmbeddedPermanentGrid.Cable cable(long n,long a,int at,long b,int bt,double r){
        return new EmbeddedPermanentGrid.Cable(id(n),new EmbeddedPermanentGrid.Terminal(id(a),at),new EmbeddedPermanentGrid.Terminal(id(b),bt),r);
    }
    static void five(EmbeddedPermanentGrid g){
        var ds=new ArrayList<EmbeddedPermanentGrid.Device>();
        var cs=new ArrayList<EmbeddedPermanentGrid.Cable>();
        for(int i=0;i<5;i++){
            long a=1+2*i,b=a+1;
            ds.add(source(a,20*i));ds.add(resistor(b,20*i+4));
            cs.add(cable(101+2*i,a,0,b,0,.25));cs.add(cable(102+2*i,a,1,b,1,.25));
        }
        g.importAll(ds,cs);
        assertEquals(5,g.status().islands());
    }
    static double joules(CompoundTag cp,long n){
        for(var t:cp.getList("Devices",10)){
            var d=(CompoundTag)t;
            if(d.getUUID("Id").equals(id(n)))return d.getCompound("State").getCompound("IEDSource").getDouble("DeliveredJ");
        }
        throw new AssertionError("missing source "+n);
    }
    @Test void comparison(){
        for(int workers:new int[]{0,4})try(var g=new EmbeddedPermanentGrid(workers)){
            five(g);
            for(int i=1;i<=9;i+=2){
                g.configureSource(id(i),new io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings(true,24,0,0,0,.25,100));
                g.configureResistor(id(i+1),1000);
            }
            var watched=new HashSet<EmbeddedPermanentGrid.Terminal>();
            for(int k=1;k<=10;k++)for(int j=0;j<2;j++)watched.add(new EmbeddedPermanentGrid.Terminal(id(k),j));
            g.monitorEffectTerminals(watched);
            long[] ns=new long[5000];
            for(int t=0;t<6000;t++){
                long start=System.nanoTime();g.tick(t,32);
                if(t>=1000)ns[t-1000]=System.nanoTime()-start;
                assertEquals(0,g.suspendedIslandCount());
            }
            Arrays.sort(ns);double j=joules(g.save(),9);assertTrue(j>165&&j<180&&Double.isFinite(j));
            System.out.println("IED_COMPARE workers="+workers+" p50us="+ns[2499]/1000+" p95us="+ns[4749]/1000+" p99us="+ns[4949]/1000+" J="+j);
        }
    }
}
