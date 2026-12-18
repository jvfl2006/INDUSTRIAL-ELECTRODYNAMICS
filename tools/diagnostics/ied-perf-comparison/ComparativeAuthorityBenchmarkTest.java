package io.github.jvfl2006.industrialelectrodynamics;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Identical synthetic game-model workload for both historical revisions. */
class ComparativeAuthorityBenchmarkTest {
    static UUID id(long n){return new UUID(0,n);}
    static CompoundTag wrap(String name,CompoundTag value){var t=new CompoundTag();t.put(name,value);return t;}
    static CompoundTag source(double dc,double ac,double phase){
        var n=new CompoundTag();n.putBoolean("Enabled",true);n.putBoolean("EarthReference",false);
        n.putDouble("DC",dc);n.putDouble("RMS",ac);n.putDouble("Hz",ac>0?60:0);n.putDouble("Phase",phase);
        n.putDouble("Resistance",.01);n.putDouble("TripAmps",10000);return wrap("IEDSource",n);
    }
    static CompoundTag battery(){
        var n=new CompoundTag();n.putString("chemistry","LEAD_AGM");n.putDouble("soc",.7);n.putDouble("soh",1);n.putDouble("temperature",25);
        for(var k:List.of("polarization","cycles","damage","heatJ","terminalJ"))n.putDouble(k,0);return wrap("IEDBattery",n);
    }
    static CompoundTag resistor(double ohms){
        var n=new CompoundTag();n.putDouble("temperature",20);n.putDouble("dissipated",0);n.putDouble("damage",0);n.putDouble("resistance",ohms);
        return wrap("IEDDevice",n);
    }
    static CompoundTag transformer(int offset,int j){
        var tx=new CompoundTag();tx.putBoolean("formed",true);tx.putString("assemblyClass","STANDARD");tx.putInt("segments",18);tx.putInt("p",100);tx.putInt("s",300);
        var coils=new ListTag();
        for(int k=0;k<2;k++){var c=new CompoundTag();c.putBoolean("secondary",k==1);c.putInt("sign",1);
            c.putLong("pos",new BlockPos(offset+j*3+k,64,5).asLong());c.putInt("sections",1);coils.add(c);}
        tx.put("coils",coils);return wrap("IEDSupervisor",tx);
    }
    static final class Fixture {
        final ArrayList<EmbeddedPermanentGrid.Device> devices=new ArrayList<>();
        final ArrayList<EmbeddedPermanentGrid.Cable> cables=new ArrayList<>();
        final Map<UUID,Double> converters=new LinkedHashMap<>();
        final List<UUID> loads=new ArrayList<>(),batteries=new ArrayList<>(),panels=new ArrayList<>();
        void device(int n,String type,CompoundTag state){
            devices.add(new EmbeddedPermanentGrid.Device(id(n),new BlockPos(n,64,0).asLong(),type,state));
            if(type.equals("BATTERY_TEST"))batteries.add(id(n));
            if(type.equals("RESISTOR_BANK"))loads.add(id(n));
            if(panels.size()<4)panels.add(id(n));
        }
        void wire(int a,int ap,int b,int bp){cables.add(new EmbeddedPermanentGrid.Cable(id(1_000_000+cables.size()),new EmbeddedPermanentGrid.Terminal(id(a),ap),new EmbeddedPermanentGrid.Terminal(id(b),bp),.025));}
        void bank(int o){for(int i=1;i<=4;i++)device(o+i,"BATTERY_TEST",battery());for(int i=1;i<4;i++)wire(o+i,1,o+i+1,0);}
        void converter(int n,String kind,double volts){device(n,"converter:"+kind,new CompoundTag());converters.put(id(n),volts);}
        void load(int n,double r,int a,int ap,int b,int bp){device(n,"RESISTOR_BANK",resistor(r));wire(a,ap,n,0);wire(n,1,b,bp);}
        void room(int o,boolean loaded){
            bank(o);int inv=o+5,rect=o+9;
            converter(inv,"INVERTER_THREE",10);wire(o+1,0,inv,4);wire(o+4,1,inv,5);
            for(int j=0;j<3;j++){
                int t=o+6+j;device(t,"supervisor",transformer(o,j));
                wire(inv,j,t,0);wire(inv,3,t,1);wire(t,2,rect,j);
                if(j>0)wire(o+6,3,t,3);
            }
            converter(rect,"MV_RECTIFIER_3K3",30);
            if(loaded)load(o+10,100,rect,3,rect,4);
        }
        CompoundTag initial(){
            try(var g=new EmbeddedPermanentGrid()){
                g.importAll(devices,cables);
                converters.forEach((uuid,volts)->{var c=new CompoundTag();c.putDouble("volts",volts);c.putDouble("hz",60);c.putBoolean("enabled",true);g.configureFamily(uuid,c);});
                return g.save();
            }
        }
    }
    static Fixture fixture(String scenario,int copies){
        var f=new Fixture();
        for(int i=0;i<copies;i++){
            int o=100*i;
            if(scenario.startsWith("room")){f.room(o,!scenario.equals("room_open"));continue;}
            if(scenario.startsWith("rectifier")){
                boolean three=scenario.contains("three");int phases=three?3:1,rect=o+5;
                for(int j=0;j<phases;j++){
                    f.device(o+1+j,"source",source(0,24,Math.IEEEremainder(-120*j,360)));
                    f.wire(o+1+j,0,rect,j);
                    if(j>0)f.wire(o+1,1,o+1+j,1);
                }
                if(!three)f.wire(o+1,1,rect,1);
                f.converter(rect,three?"RECTIFIER_THREE":"RECTIFIER_SINGLE",24);
                int out=three?3:2;f.load(o+6,100,rect,out,rect,out+1);continue;
            }
            f.bank(o);
            if(scenario.equals("battery_idle"))continue;
            if(scenario.equals("battery_load")){f.load(o+5,100,o+1,0,o+4,1);continue;}
            boolean three=!scenario.contains("single");int inv=o+5,neutral=three?3:1,dc=neutral+1;
            f.converter(inv,three?"INVERTER_THREE":"INVERTER_SINGLE",10);
            f.wire(o+1,0,inv,dc);f.wire(o+4,1,inv,dc+1);
            if(!scenario.endsWith("idle")){
                for(int j=0;j<(three?3:1);j++)f.load(o+6+j,scenario.contains("unbalanced")?100*(j+1):scenario.contains("heavy")?1:100,inv,j,inv,neutral);
            }
        }
        return f;
    }
    static double percentile(long[] values,double p){var a=values.clone();Arrays.sort(a);return a[Math.min(a.length-1,(int)Math.ceil(a.length*p)-1)]/1e6;}
    static long gcMillis(){return java.lang.management.ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(b->Math.max(0,b.getCollectionTime())).sum();}
    static long allocated(){var bean=java.lang.management.ManagementFactory.getThreadMXBean();
        if(bean instanceof com.sun.management.ThreadMXBean x&&x.isThreadAllocatedMemorySupported()&&x.isThreadAllocatedMemoryEnabled())return x.getThreadAllocatedBytes(Thread.currentThread().getId());return -1;}
    static void read(NativeAuthoritySavedData a,Fixture f){
        a.grid().status();for(var panel:f.panels)a.grid().livePanel(panel);
        if(!f.converters.isEmpty())a.grid().livePanel(f.converters.keySet().iterator().next());
        if(!f.loads.isEmpty())a.grid().livePanel(f.loads.get(0));
    }
    static String run(String scenario,int copies,int warm,int measured,boolean paced) throws Exception {
        var f=fixture(scenario,copies);
        try(var a=new NativeAuthoritySavedData()){
            a.commit(f.initial(),id(99999999),0);
            var driver=new ComparativeAuthorityDriver(a,f);
            for(int i=1;i<=warm;i++)driver.interval(i);
            long[] wall=new long[measured],busy=new long[measured];long before=a.totalTicks(),alloc=allocated(),gc=gcMillis(),start=System.nanoTime(),maxLag=0;
            for(int i=0;i<measured;i++){
                long t=warm+i+1,begin=System.nanoTime();
                if(paced){
                    long active=0;
                    for(int phase=0;phase<3;phase++){
                        long due=start+i*50_000_000L+phase*20_000_000L;
                        long left;while((left=due-System.nanoTime())>0)LockSupport.parkNanos(left);
                        long b=System.nanoTime();driver.phase(t,phase);active+=System.nanoTime()-b;
                    }
                    busy[i]=active;
                }else busy[i]=driver.interval(t);
                wall[i]=System.nanoTime()-begin;
                maxLag=Math.max(maxLag,Math.max(0,t-a.totalTicks()));
                assertTrue(a.healthy(),a::failure);
            }
            long elapsed=System.nanoTime()-start,accepted=a.totalTicks()-before,afterAlloc=allocated(),gcDelta=gcMillis()-gc;
            long lag=Math.max(0,measured-accepted),forced=driver.forcedWaits();
            // Read checkpoint only AFTER the measured window; drain separately.
            driver.drain();
            if(!paced)assertEquals(measured,accepted,"Electrical intervals lost");
            if(paced)assertTrue(accepted<=measured,"Duplicated electrical intervals");
            var grid=a.grid();double energy=0,minSoc=1;int suspended=0,faults=0;
            for(var d:f.devices)if(grid.suspended(d.id()))suspended++;
            for(var k:f.loads)energy+=grid.deviceState(k).getCompound("IEDDevice").getDouble("dissipated");
            for(var k:f.batteries)minSoc=Math.min(minSoc,grid.livePanel(k).getDouble("soc"));
            for(var k:f.converters.keySet()){var p=grid.livePanel(k);if(p.getBoolean("fault")||!p.getString("faultCode").isEmpty())faults++;}
            assertTrue(Double.isFinite(energy)&&Double.isFinite(minSoc));
            return String.format(Locale.ROOT,"%s,%d,%s,%d,%d,%d,%d,%d,%d,%d,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%d,%d,%d,%.12g,%.12g,%d,%d,%d",
                scenario,copies,paced?"paced":"throughput",warm,measured,accepted,lag,maxLag,suspended,faults,
                elapsed/1e6,percentile(wall,.5),percentile(wall,.95),percentile(wall,.99),percentile(busy,.5),percentile(busy,.95),percentile(busy,.99),
                Arrays.stream(busy).sum(),alloc<0||afterAlloc<0?-1:afterAlloc-alloc,gcDelta,energy,minSoc,forced,a.totalTicks(),f.devices.size());
        }
    }
    private static void record(List<String> lines,String scenario,int copies,int warm,int measured,boolean paced) throws Exception {
        String result;
        try{result=run(scenario,copies,warm,measured,paced)+",";}
        catch(RuntimeException|AssertionError error){
            error.printStackTrace(System.err);
            var row=new ArrayList<String>(List.of(scenario,Integer.toString(copies),paced?"paced":"throughput",Integer.toString(warm),Integer.toString(measured)));
            // Preserve the failed case, never substitute timing numbers for missing data.
            for(int j=5;j<25;j++)row.add("NaN");
            row.add(error.getClass().getSimpleName()+": "+String.valueOf(error.getMessage()).replace(',',';').replaceAll("[\\r\\n]+"," "));
            result=String.join(",",row);
        }
        System.out.println(result);lines.add(result);
        Files.write(Path.of(System.getenv("IED_PERF_RESULT")),lines);
    }
    @Test void compare() throws Exception {
        String mode=System.getenv().getOrDefault("IED_PERF_MODE","quick");
        int warm=mode.equals("full")?160:40,measured=mode.equals("full")?200:40;
        var lines=new ArrayList<String>();
        lines.add("scenario,copies,mode,warm,requested,accepted,lag,max_lag,suspended_devices,converter_faults,elapsed_ms,wall_p50_ms,wall_p95_ms,wall_p99_ms,coordinator_p50_ms,coordinator_p95_ms,coordinator_p99_ms,coordinator_total_ns,coordinator_alloc_bytes,gc_ms,load_j,min_soc,forced_waits,final_ticks,devices,error");
        for(var scenario:List.of("battery_idle","battery_load","inverter_single_idle","inverter_three_idle","inverter_three_balanced","inverter_three_unbalanced","inverter_three_heavy","rectifier_single","rectifier_three","room_open","room_loaded")){
            record(lines,scenario,1,warm,measured,false);
        }
        for(int copies:mode.equals("full")?new int[]{4,16}:new int[]{4}){
            record(lines,"room_loaded",copies,warm,measured,false);
        }
        record(lines,"room_loaded",mode.equals("full")?4:1,warm,measured,true);
        Files.write(Path.of(System.getenv("IED_PERF_RESULT")),lines);
    }
}
