package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import io.github.jvfl2006.industrialelectrodynamics.battery.*;
import java.util.*;
import java.nio.file.*;
import java.lang.management.ManagementFactory;
import com.sun.management.ThreadMXBean;

/** Differential stamp-isolation benchmark. No outer converter controls, no Forge.
 * Its power sources are independent mathematical ports; the native suite tests the complete actual models. */
public final class KernelAttributionBenchmark {
    static final int STEPS=128;
    static final String[] CASES={"battery_idle","battery_resistive","single_idle","three_idle","balanced","unbalanced","nominal","limited",
        "tx_idle","tx_load","rect_single","rect_three","rect_RL","chain"};
    static class Battery implements EmbeddedBatteryPortWire.Host{
        EmbeddedBatteryPortWire.Pack pack=new EmbeddedBatteryPortWire.Pack(BatteryChemistry.LEAD_AGM,BatteryPhysics.fresh(.7)),pending;
        long commits;
        public EmbeddedBatteryPortWire.Pack beginBatteryStep(){return pending=pack;}
        public void cancelBatteryStep(EmbeddedBatteryPortWire.Pack expected){if(pending==expected)pending=null;}
        public boolean acceptBatteryStep(EmbeddedBatteryPortWire.Pack expected,BatteryPhysics.Step step,double v,double i){
            if(expected!=pack||expected!=pending)throw new IllegalStateException("duplicate battery commit");
            pack=pack.withState(BatteryPhysics.advance(pack.profile(),step,v,i,25));pending=null;commits++;return true;
        }
    }
    static FloatingNode node(ElectricalNetwork n){var x=new FloatingNode();n.addNode(x);return x;}
    static class Room {
        final ElectricalNetwork n;
        final ArrayList<EmbeddedInverterPortWire> inverters=new ArrayList<>();
        final ArrayList<VoltageSourceCoupling> ideal=new ArrayList<>();
        final ArrayList<DiagnosticProbe.Tap> taps=new ArrayList<>();
        final ArrayList<EmbeddedSaturableCoreWire> cores=new ArrayList<>();
        final ArrayList<EmbeddedPowerDiodeWire> diodes=new ArrayList<>();
        Battery battery;double amplitude=30,limit=20;final String kind;final int room;
        Room(ElectricalNetwork network,FloatingNode common,String scenario,int room){
            n=network;kind=scenario;this.room=room;
            if(scenario.startsWith("battery")){
                var p=node(n);battery=new Battery();var w=new EmbeddedBatteryPortWire(battery,p,common);n.addWire(w);
                tap("battery",p,common,w);
                if(scenario.endsWith("resistive"))load(p,common,10,"load");
                return;
            }
            boolean rect=scenario.startsWith("rect"),tx=scenario.startsWith("tx")||scenario.equals("chain");
            int phases=scenario.equals("single_idle")||scenario.equals("rect_single")?1:3;
            FloatingNode[] ac=new FloatingNode[phases];
            var secondaryNeutral=tx?node(n):common;if(tx)n.addWire(new ElectricWire(1e6,secondaryNeutral,common));
            for(int j=0;j<phases;j++){
                var p=node(n);
                if(rect){var src=new VoltageSourceCoupling(p,common,.01f,0);n.addNode(src);ideal.add(src);}
                else {var port=new EmbeddedInverterPortWire(p,common);n.addWire(port);inverters.add(port);tap("inverter"+j,p,common,port);}
                if(tx){ac[j]=node(n);n.addNode(TransformerCoupling.create(1.5,.1,p,common,ac[j],secondaryNeutral));
                    var core=new EmbeddedSaturableCoreWire(new CoreMagnetics(1,10,.05),p,common);n.addWire(core);cores.add(core);
                }else ac[j]=p;
            }
            if(rect||scenario.equals("chain")){
                var pos=node(n);var neg=node(n);
                IElectricNode[] input=phases==1?new IElectricNode[]{ac[0],common}:ac;
                diodes.addAll(EmbeddedRectifierCircuit.bridge(EmbeddedRectifierCircuit.INDUSTRIAL_DIODE,pos,neg,input));
                for(var d:diodes)n.addWire(d);
                load(pos,neg,50,"load");
                if(scenario.equals("rect_RL")){var l=new EmbeddedTrapezoidalReactiveWire(ReactiveCompanion.Kind.INDUCTOR,.05,10,ReactiveCompanion.State.ZERO,pos,neg);n.addWire(l);tap("RL",pos,neg,l);}
                if(scenario.equals("chain")){var c=new EmbeddedTrapezoidalReactiveWire(ReactiveCompanion.Kind.CAPACITOR,.0001,.5,ReactiveCompanion.State.ZERO,pos,neg);n.addWire(c);tap("cap",pos,neg,c);}
            }else if(!scenario.endsWith("idle")){
                for(int j=0;j<phases;j++){
                    double r=switch(scenario){case "unbalanced"->j==0?5:j==1?15:60;case "nominal"->1.4;case "limited"->.5;default->20;};
                    load(ac[j],secondaryNeutral,r,"load"+j);
                }
            }
        }
        void tap(String label,IElectricNode a,IElectricNode b,AbstractElectricWire w){
            // Reference node orientation is checked after network attachment.
            double sign=w.getNode1()==a?1:-1;
            taps.add(new DiagnosticProbe.Tap(room+"_"+label,a,b,w,sign));
        }
        void load(IElectricNode p,IElectricNode m,double r,String label){var w=new ElectricWire(r,p,m);n.addWire(w);tap(label,p,m,w);}
        void input(int k){
            double angle=2*Math.PI*60*k*.05/STEPS;
            for(int j=0;j<inverters.size();j++)inverters.get(j).configure(amplitude*Math.sin(angle-j*2*Math.PI/3),.2,limit);
            for(int j=0;j<ideal.size();j++)ideal.get(j).setVoltage(amplitude*Math.sin(angle-j*2*Math.PI/3));
        }
        void register(){for(var tap:taps)DiagnosticProbe.register(n,tap);}
    }
    static long pct(long[] sample,double q){var x=sample.clone();Arrays.sort(x);return x[Math.min(x.length-1,(int)Math.ceil(q*x.length)-1)];}
    static long gcCount(){return ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(x->Math.max(0,x.getCollectionCount())).sum();}
    static long gcTime(){return ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(x->Math.max(0,x.getCollectionTime())).sum();}
    static String run(Path dir,String scenario,int sets,boolean joined,boolean profile,int warm,int samples)throws Exception{
        String key=scenario+"_"+sets+"_"+(joined?"joined":"independent")+"_"+(profile?"profile":"timing");
        var networks=new ArrayList<ElectricalNetwork>();var rooms=new ArrayList<Room>();
        try{
            DiagnosticProbe.active=false;DiagnosticProbe.reset();ElectricalNetwork shared=null;FloatingNode common=null;
            for(int j=0;j<sets;j++){
                if(shared==null||!joined){shared=new ElectricalNetwork(true,true);networks.add(shared);common=node(shared);shared.addWire(new ElectricWire(1,common,null));}
                rooms.add(new Room(shared,common,scenario,j));
            }
            for(var n:networks)n.warmUp(-1);
            var bean=ManagementFactory.getThreadMXBean();var alloc=bean instanceof ThreadMXBean b&&b.isThreadAllocatedMemorySupported()?b:null;
            if(alloc!=null&&!alloc.isThreadAllocatedMemoryEnabled())alloc.setThreadAllocatedMemoryEnabled(true);
            long[] ts=new long[samples];long errors=0,firstError=-1,cpu0=0,a0=0,gc0=0,gt0=0;int attempted=0;
            for(int tick=0;tick<warm+samples;tick++){
                if(tick==warm){for(var r:rooms)if(profile)r.register();DiagnosticProbe.active=profile;
                    cpu0=bean.getCurrentThreadCpuTime();a0=alloc==null?-1:alloc.getThreadAllocatedBytes(Thread.currentThread().getId());gc0=gcCount();gt0=gcTime();}
                long start=System.nanoTime();for(var n:networks)n.prepare(STEPS);
                for(int k=0;k<STEPS;k++){
                    for(var room:rooms)room.input(tick*STEPS+k);
                    for(var n:networks){n.singleTick();if(tick>=warm)attempted++;
                        if(!n.lastSolveValid()){errors++;if(firstError<0)firstError=(long)tick*STEPS+k;}}
                    if(errors>0)break;
                }
                if(tick>=warm)ts[tick-warm]=System.nanoTime()-start;
                if(errors>0)break;
            }
            DiagnosticProbe.active=false;
            long allocated=alloc==null||a0<0?-1:alloc.getThreadAllocatedBytes(Thread.currentThread().getId())-a0;
            long cpu=bean.getCurrentThreadCpuTime()-cpu0,gc=gcCount()-gc0,gt=gcTime()-gt0;
            double load=0,source=0,peak=0,seconds=0;var wave=new StringBuilder("tap,seconds,v_rms,i_rms,v_last,i_last,v_peak,i_peak,p_w,q60_var,energy_j,phase60_deg\n");
            for(var room:rooms)for(var tap:room.taps){wave.append(tap.csv()).append('\n');if(tap.name.contains("_load")||tap.name.contains("_RL"))load+=tap.energy;
                if(tap.name.contains("_inverter")||tap.name.contains("_battery"))source-=tap.energy;peak=Math.max(peak,tap.maxI);seconds=Math.max(seconds,tap.time);}
            String status=errors>0?"INVALID_SOLVE":scenario.endsWith("idle")?"IDLE_CONTROL":profile&&load<=.001?"NO_EFFECTIVE_TRANSFER":profile?"TRANSFER_OBSERVED":"CHECK_PROFILE";
            var raw=new StringBuilder("tick,ns\n");for(int j=0;j<ts.length;j++)if(ts[j]>0)raw.append(j+","+ts[j]+"\n");
            Files.writeString(dir.resolve(key+"-ticks.csv"),raw);Files.writeString(dir.resolve(key+"-wave.csv"),wave);
            var counts=new StringBuilder("counter,value\n");DiagnosticProbe.counters().forEach((k,v)->counts.append(k+","+v+"\n"));Files.writeString(dir.resolve(key+"-counts.csv"),counts);
            long[] valid=Arrays.stream(ts).filter(x->x>0).toArray();if(valid.length==0)valid=new long[]{0};
            return String.join(",",key,scenario,""+sets,""+joined,""+profile,status,""+warm,""+samples,""+attempted,""+Arrays.stream(valid).average().orElse(0),
                ""+pct(valid,.5),""+pct(valid,.95),""+pct(valid,.99),""+pct(valid,1),""+DiagnosticProbe.iterations(),""+DiagnosticProbe.steps(),""+errors,""+firstError,""+DiagnosticProbe.maxResidual(),""+allocated,""+cpu,""+gc,""+gt,""+load,""+source,""+peak,""+seconds,""+networks.size());
        }finally{DiagnosticProbe.active=false;for(var n:networks)n.cleanup();}
    }
    public static void main(String[] args)throws Exception{
        Path dir=Path.of(args[0]);Files.createDirectories(dir);
        String cases=args.length>1?args[1]:String.join(",",CASES);int sets=args.length>2?Integer.parseInt(args[2]):1;
        int warm=args.length>3?Integer.parseInt(args[3]):16,samples=args.length>4?Integer.parseInt(args[4]):32;
        boolean both=sets>1;var out=dir.resolve("kernel-"+sets+".csv");
        Files.writeString(out,"key,scenario,sets,joined,profile,status,warm_ticks,requested_ticks,attempted_substeps,mean_ns,p50_ns,p95_ns,p99_ns,max_ns,iterations,profile_steps,invalid_steps,first_invalid_substep,max_raw_residual,allocated_bytes,cpu_ns,gc_count,gc_ms,load_j,source_j,peak_a,seconds,islands\n");
        for(String scenario:cases.split(","))for(boolean joined:both?new boolean[]{false,true}:new boolean[]{false})for(boolean profile:new boolean[]{false,true}){
            String line=run(dir,scenario,sets,joined,profile,warm,samples);Files.writeString(out,line+"\n",StandardOpenOption.APPEND);System.out.println(line);
        }
    }
}
