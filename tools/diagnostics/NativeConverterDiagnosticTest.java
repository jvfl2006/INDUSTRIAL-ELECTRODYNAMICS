package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import java.nio.file.*;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import com.sun.management.ThreadMXBean;
import net.minecraft.nbt.*;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import org.ejml.data.*;
import org.ejml.dense.row.NormOps_DDRM;
import org.ejml.ops.DConvertMatrixStruct;

/** Only installed in diagnostic worktrees. Every case reports its own failures,
 * including insufficient load transfer. No passing assertion substitutes for physical acceptance. */
public class NativeConverterDiagnosticTest {
    static final int STEPS=128;
    static final String[] CASES={"battery_idle","battery_resistive","inv_single_idle","inv_three_idle","inv_balanced","inv_unbalanced",
        "inv_nominal","inv_current_limit","inv_transformer_idle","inv_transformer_load","rect_single","rect_three","rect_three_RL",
        "rect_mv_passive","rect_mv_regulated","rect_mv_disabled","room_245","room_short"};
    static UUID id(long n){return new UUID(0,n);}
    static CompoundTag tag(String key,CompoundTag n){var t=new CompoundTag();t.put(key,n);return t;}
    static Object field(Object o,String name)throws ReflectiveOperationException {
        Class<?> c=o.getClass();while(c!=null){try{Field f=c.getDeclaredField(name);f.setAccessible(true);return f.get(o);}catch(NoSuchFieldException e){c=c.getSuperclass();}}
        throw new NoSuchFieldException(name);
    }
    record Measure(String name,long device,int a,int b,long cable,boolean source){}
    static final class Circuit implements AutoCloseable {
        final EmbeddedPermanentGrid g=new EmbeddedPermanentGrid();
        final List<EmbeddedPermanentGrid.Device> devices=new ArrayList<>();
        final List<EmbeddedPermanentGrid.Cable> cables=new ArrayList<>();
        final Map<Long,CompoundTag> configs=new LinkedHashMap<>();
        final List<Measure> measures=new ArrayList<>();
        final List<Long> sources=new ArrayList<>(),loads=new ArrayList<>(),converters=new ArrayList<>(),coils=new ArrayList<>();
        final List<DiagnosticProbe.Tap> taps=new ArrayList<>();
        final List<Long> nexus=new ArrayList<>(),shortP=new ArrayList<>(),shortN=new ArrayList<>();
        final List<Long> shortCableIds=new ArrayList<>();
        long next=1,edge=1_000_000;int room;
        long device(String kind,CompoundTag state){
            long n=next++;devices.add(new EmbeddedPermanentGrid.Device(id(n),new BlockPos((int)n,64,room).asLong(),kind,state));return n;
        }
        long connect(long a,int ap,long b,int bp,double resistance){
            long n=edge++;cables.add(new EmbeddedPermanentGrid.Cable(id(n),new EmbeddedPermanentGrid.Terminal(id(a),ap),new EmbeddedPermanentGrid.Terminal(id(b),bp),resistance));return n;
        }
        long battery(){
            var t=new CompoundTag();t.putString("chemistry","LEAD_AGM");t.putDouble("soc",.7);t.putDouble("soh",1);t.putDouble("temperature",25);
            for(var key:List.of("polarization","cycles","damage","heatJ","terminalJ"))t.putDouble(key,0);
            long n=device("BATTERY_TEST",tag("IEDBattery",t));sources.add(n);return n;
        }
        long source(double dc,double rms,double phase){
            var t=new CompoundTag();t.putBoolean("Enabled",true);t.putBoolean("EarthReference",false);t.putDouble("DC",dc);
            t.putDouble("RMS",rms);t.putDouble("Hz",rms>0?60:0);t.putDouble("Phase",phase);t.putDouble("Resistance",.01);t.putDouble("TripAmps",10000);
            long n=device("source",tag("IEDSource",t));sources.add(n);return n;
        }
        long converter(String type,double volts,boolean enabled,boolean regulated){
            long n=device("converter:"+type,new CompoundTag());var t=new CompoundTag();t.putDouble("volts",volts);t.putDouble("hz",60);
            t.putBoolean("enabled",enabled);t.putBoolean("regulated",regulated);t.putDouble("dcTarget",80);
            configs.put(n,t);converters.add(n);return n;
        }
        long resistor(double r){
            var t=new CompoundTag();t.putDouble("temperature",20);t.putDouble("dissipated",0);t.putDouble("damage",0);t.putDouble("resistance",r);
            long n=device("RESISTOR_BANK",tag("IEDDevice",t));loads.add(n);return n;
        }
        long winding(double r){
            var t=new CompoundTag();t.putDouble("resistance",r);long n=device(EmbeddedGeneratorDevices.WINDING,tag("IEDGenerator",t));coils.add(n);return n;
        }
        long transformer(int p,int s){
            var t=new CompoundTag();t.putBoolean("formed",true);t.putString("assemblyClass","STANDARD");t.putInt("segments",18);t.putInt("p",p);t.putInt("s",s);
            var list=new ListTag();for(int k=0;k<2;k++){var c=new CompoundTag();c.putBoolean("secondary",k==1);c.putInt("sign",1);
                c.putLong("pos",new BlockPos((int)next,64,k+10).asLong());c.putInt("sections",1);list.add(c);}
            t.put("coils",list);return device("supervisor",tag("IEDSupervisor",t));
        }
        // Current entering a load is measured by its incoming cable; voltage across actual load terminals.
        void load(long a,int ap,long b,int bp,double r,boolean inductive,String label){
            long n=inductive?winding(r):resistor(r);long e=connect(a,ap,n,0,.025);connect(n,1,b,bp,.025);
            measures.add(new Measure(label+"_"+n,n,0,1,e,false));
        }
        void dcBank(int count,long inverter,int pos,int neg){
            long first=battery(),last=first;
            for(int j=1;j<count;j++){long n=battery();connect(last,1,n,0,.001);last=n;}
            long e=connect(first,0,inverter,pos,.025);connect(last,1,inverter,neg,.025);
            // Inverter DC input under load.
            measures.add(new Measure("dc_input_"+inverter,inverter,pos,neg,e,false));
        }
        void add(String scenario){
            room++;boolean single=scenario.startsWith("inv_single");
            if(scenario.startsWith("battery")){
                long b=battery();nexus.add(b);
                if(!scenario.endsWith("idle"))load(b,0,b,1,2,false,"battery_load");
                return;
            }
            if(scenario.startsWith("rect")){
                boolean one=scenario.equals("rect_single"),advanced=scenario.startsWith("rect_mv");
                int phases=one?1:3,ac=one?2:3;
                long r=converter(advanced?"MV_RECTIFIER_3K3":one?"RECTIFIER_SINGLE":"RECTIFIER_THREE",100,!scenario.endsWith("disabled"),scenario.endsWith("regulated"));
                long common=0;
                for(int j=0;j<phases;j++){
                    long src=source(0,100,j==2?120:-j*120);if(common==0){common=src;nexus.add(src);}else connect(src,1,common,1,.001);
                    long e=connect(src,0,r,j,.025);measures.add(new Measure("ac_source_"+src,src,0,1,e,true));
                }
                if(one)connect(common,1,r,1,.025);
                load(r,ac,r,ac+1,20,false,"rect_load");
                if(scenario.equals("rect_three_RL"))load(r,ac,r,ac+1,15,true,"rect_RL");
                return;
            }
            boolean full=scenario.startsWith("room"),tx=full||scenario.startsWith("inv_transformer");
            int phases=single?1:3,ac=phases+1;
            long inv=converter(single?"INVERTER_SINGLE":"INVERTER_THREE",full?80:80,true,false);
            if(full)dcBank(20,inv,ac,ac+1);
            else {
                long src=source(245,0,0);long e=connect(src,0,inv,ac,.025);connect(src,1,inv,ac+1,.025);
                measures.add(new Measure("dc_input_"+inv,inv,ac,ac+1,e,false));nexus.add(src);
            }
            if(full)nexus.add(inv); // common only via negative DC terminal below
            if(tx){
                long first=0,rect=full?converter("MV_RECTIFIER_3K3",100,true,false):0;
                for(int j=0;j<3;j++){
                    long t=transformer(full?18:100,full?261:300);long e=connect(inv,j,t,0,.025);connect(inv,3,t,1,.025);
                    measures.add(new Measure("primary_"+t,t,0,1,e,false));
                    if(full){
                        connect(t,2,rect,j,.025);if(first==0)first=t;else connect(first,3,t,3,.025);
                    }else if(!scenario.endsWith("idle"))load(t,2,t,3,50,false,"secondary");
                }
                if(full){for(int j=0;j<4;j++)load(rect,3,rect,4,7.5,true,"field");
                    shortP.add(rect);shortN.add(rect);}
            }else if(!scenario.endsWith("idle")){
                for(int j=0;j<phases;j++){
                    double r=switch(scenario){case "inv_nominal"->.72;case "inv_current_limit"->.1;case "inv_unbalanced"->j==0?5:j==1?15:60;default->20;};
                    load(inv,j,inv,ac-1,r,false,"phase");
                }
            }
        }
        void build(String scenario,int count,boolean shared){
            for(int j=0;j<count;j++)add(scenario);
            // One connected island: finite common-return links only, no forced phase equality.
            if(shared&&nexus.size()>1)for(int j=1;j<nexus.size();j++){
                int t=scenario.startsWith("room")?5:1;
                connect(nexus.get(0),t,nexus.get(j),t,.025);
            }
            g.importAll(devices,cables);for(var e:configs.entrySet())g.configureFamily(id(e.getKey()),e.getValue());
            for(int j=0;j<Math.min(32,measures.size());j++)g.monitorCable(id(measures.get(j).cable()));
        }
        @SuppressWarnings("unchecked") void registerTaps() throws Exception{
            DiagnosticProbe.clearTaps();
            Map<UUID,Object> index=(Map<UUID,Object>)field(g,"byDevice");
            for(var m:measures){
                var island=index.get(id(m.device()));if(island==null)continue;
                var nodes=(Map<EmbeddedPermanentGrid.Terminal,IElectricNode>)field(island,"nodes");
                var wires=(Map<UUID,ElectricWire>)field(island,"branches");var w=wires.get(id(m.cable()));if(w==null)continue;
                var a=nodes.get(new EmbeddedPermanentGrid.Terminal(id(m.device()),m.a()));
                var b=nodes.get(new EmbeddedPermanentGrid.Terminal(id(m.device()),m.b()));
                double sign=m.source()?(w.getNode1()==a?1:-1):(w.getNode2()==a?1:-1);
                var tap=new DiagnosticProbe.Tap(m.name()+"_segment"+taps.size(),a,b,w,sign);taps.add(tap);
                DiagnosticProbe.register((ElectricalNetwork)field(island,"network"),tap);
            }
        }
        void switching(boolean on){
            if(shortP.isEmpty())return;
            if(on){var added=new ArrayList<EmbeddedPermanentGrid.Cable>();
                for(long p:shortP){long e=edge++;shortCableIds.add(e);added.add(new EmbeddedPermanentGrid.Cable(id(e),new EmbeddedPermanentGrid.Terminal(id(p),3),new EmbeddedPermanentGrid.Terminal(id(p),4),.025));}
                g.editTopology(List.of(),List.of(),List.of(),added);
            }else g.editTopology(List.of(),shortCableIds.stream().map(NativeConverterDiagnosticTest::id).toList(),List.of(),List.of());
        }
        double[] ledger(){
            double src=0,load=0,stored=0,loss=0,batHeat=0;
            for(long n:sources){var s=g.deviceState(id(n));if(s.contains("IEDBattery")){
                    var b=s.getCompound("IEDBattery");src+=b.getDouble("terminalJ");batHeat+=b.getDouble("heatJ");
                }else {var a=s.getCompound("IEDSource");src+=a.getDouble("DeliveredJ");loss+=a.getDouble("InternalLossJ");}}
            for(long n:loads)load+=g.deviceState(id(n)).getCompound("IEDDevice").getDouble("dissipated");
            for(long n:converters){var a=g.deviceState(id(n)).getCompound("IEDConverter");stored+=a.getDouble("storedJ");loss+=a.getDouble("lossJ");}
            for(var d:devices)if(d.type().equals("supervisor")){var t=g.deviceState(d.id()).getCompound("IEDSupervisor");loss+=t.getDouble("copperLossJ")+t.getDouble("magnetizingLossJ");}
            return new double[]{src,load,stored,loss,batHeat};
        }
        String panels(){
            var b=new StringBuilder();for(var d:devices)try{b.append(d.id()).append(' ').append(d.type()).append(' ').append(g.livePanel(d.id())).append('\n');}catch(Exception e){b.append("unavailable ").append(d.id()).append(' ').append(e).append('\n');}
            return b.toString();
        }
        @SuppressWarnings("unchecked") String matrixStats() throws Exception{
            var out=new StringBuilder("island,devices,dimension,stored_nnz,condition_2_scaled\n");int i=0;
            for(Object island:(List<?>)field(g,"islands")){
                var n=(ElectricalNetwork)field(island,"network");
                var mna=field(n,"mna");var matrix=field(mna,"ScaledJ");
                int devices=((Map<?,?>)field(island,"specs")).size();
                if(matrix==null){out.append(++i+","+devices+",0,0,NaN\n");continue;}
                DMatrix a=(DMatrix)field(matrix,"matrix");int dim=a.getNumRows(),nnz=0;
                if(a instanceof DMatrixSparseCSC sparse)nnz=sparse.nz_length;
                else for(int r=0;r<dim;r++)for(int c=0;c<dim;c++)if(a.get(r,c)!=0)nnz++;
                double cond=Double.NaN;
                if(dim>0&&dim<=128)try{
                    DMatrixRMaj dense=a instanceof DMatrixSparseCSC sparse?DConvertMatrixStruct.convert(sparse,(DMatrixRMaj)null):new DMatrixRMaj(a);
                    cond=NormOps_DDRM.conditionP2(dense);
                }catch(RuntimeException ignored){}
                out.append(++i+","+devices+","+dim+","+nnz+","+cond+"\n");
            }return out.toString();
        }
        public void close(){g.close();}
    }
    static long percentile(long[] a,double q){if(a.length==0)return 0;var b=a.clone();Arrays.sort(b);return b[Math.min(b.length-1,(int)Math.ceil(q*b.length)-1)];}
    static long gcCount(){return ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(x->Math.max(0,x.getCollectionCount())).sum();}
    static long gcTime(){return ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(x->Math.max(0,x.getCollectionTime())).sum();}
    static String quote(String s){return '"'+s.replace("\"","'").replace("\n"," ").replace("\r"," ")+'"';}
    static String run(Path dir,String scenario,int count,boolean shared,boolean profile,int warm,int samples)throws Exception{
        String key=scenario+"_"+count+"_"+(shared?"joined":"independent")+"_"+(profile?"profile":"timing");
        try(var c=new Circuit()){
            c.build(scenario,count,shared);DiagnosticProbe.active=false;DiagnosticProbe.reset();
            for(int k=0;k<warm;k++)c.g.tick(k,STEPS);
            String before=c.panels();double[] ledger0=c.ledger();
            if(profile)c.registerTaps();
            long[] times=new long[samples];long substeps=0,persist=0;int badTicks=0,maxSuspended=0;
            var bean=ManagementFactory.getThreadMXBean();var alloc=bean instanceof ThreadMXBean b&&b.isThreadAllocatedMemorySupported()?b:null;
            if(alloc!=null&&!alloc.isThreadAllocatedMemoryEnabled())alloc.setThreadAllocatedMemoryEnabled(true);
            long thread=Thread.currentThread().getId(),a0=alloc==null?-1:alloc.getThreadAllocatedBytes(thread),cpu0=bean.getCurrentThreadCpuTime(),gc0=gcCount(),gt0=gcTime();
            var raw=new StringBuilder("tick,ns,substeps,suspended,stage\n");
            for(int j=0;j<samples;j++){
                if(scenario.equals("room_short")&&j==samples/3){DiagnosticProbe.active=false;c.switching(true);if(profile)c.registerTaps();}
                if(scenario.equals("room_short")&&j==2*samples/3){DiagnosticProbe.active=false;c.switching(false);if(profile)c.registerTaps();}
                DiagnosticProbe.active=profile;long t=System.nanoTime();c.g.tick(warm+j,STEPS);times[j]=System.nanoTime()-t;
                DiagnosticProbe.active=false;var w=c.g.lastWorkload();
                long attempted=w==null?0:w.attemptedSubsteps();substeps+=attempted;
                int suspended=c.g.suspendedIslandCount();if(suspended>0)badTicks++;maxSuspended=Math.max(maxSuspended,suspended);
                raw.append(j+","+times[j]+","+attempted+","+suspended+","+(scenario.equals("room_short")?(j<samples/3?"pre":j<2*samples/3?"short":"post"):"steady")+"\n");
                // Same persistence materialization frequency in both revisions, separate timer.
                t=System.nanoTime();c.g.save();persist+=System.nanoTime()-t;
            }
            long allocation=alloc==null?-1:alloc.getThreadAllocatedBytes(thread)-a0,cpu=bean.getCurrentThreadCpuTime()-cpu0,gc=gcCount()-gc0,gt=gcTime()-gt0;
            DiagnosticProbe.active=false;double[] finalLedger=c.ledger();double[] delta=new double[5];for(int i=0;i<5;i++)delta[i]=finalLedger[i]-ledger0[i];
            var waves=new StringBuilder("tap,seconds,v_rms,i_rms,v_last,i_last,v_peak,i_peak,p_w,q60_var,energy_j,phase60_deg\n");
            double fieldJ=0,otherLoadJ=0,maxCurrent=0,tapDuration=0;
            for(var tap:c.taps){waves.append(tap.csv()).append('\n');if(tap.name.startsWith("field")||tap.name.startsWith("rect_RL"))fieldJ+=tap.energy;
                if(tap.name.startsWith("phase")||tap.name.startsWith("secondary")||tap.name.startsWith("rect_load")||tap.name.startsWith("battery_load"))otherLoadJ+=tap.energy;
                maxCurrent=Math.max(maxCurrent,tap.maxI);tapDuration=Math.max(tapDuration,tap.time);}
            String panels=c.panels();
            boolean idle=scenario.endsWith("idle")||scenario.endsWith("disabled");
            boolean fault=false,allEnabled=true;for(long n:c.converters){var p=c.g.livePanel(id(n));fault|=p.getBoolean("fault")||!p.getString("faultCode").isEmpty();if(!scenario.endsWith("disabled")&&!scenario.equals("rect_single")&&!scenario.equals("rect_three")&&!scenario.equals("rect_three_RL"))allEnabled&=p.getBoolean("enabled");}
            String validity=badTicks>0?"SUSPENDED":fault?"EQUIPMENT_FAULT":!allEnabled?"NOT_ENABLED":idle?"IDLE_CONTROL":delta[1]+fieldJ<=.1?(profile?"NO_EFFECTIVE_TRANSFER":"CHECK_PROFILE"):"TRANSFER_OBSERVED";
            if(scenario.equals("room_short")&&profile)validity="SHORT_TRACE_"+validity;
            Files.writeString(dir.resolve(key+"-ticks.csv"),raw);
            Files.writeString(dir.resolve(key+"-wave.csv"),waves);
            var counters=new StringBuilder("counter,value\n");DiagnosticProbe.counters().forEach((k,v)->counters.append(k+","+v+"\n"));
            Files.writeString(dir.resolve(key+"-counts.csv"),counters);
            Files.writeString(dir.resolve(key+"-matrices.csv"),c.matrixStats());
            Files.writeString(dir.resolve(key+"-panels.log"),"BEFORE\n"+before+"\nAFTER\n"+panels);
            double mean=Arrays.stream(times).average().orElse(0);
            return String.join(",",key,scenario,""+count,""+shared,""+profile,validity,""+mean,""+percentile(times,.5),""+percentile(times,.95),""+percentile(times,.99),""+percentile(times,1),""+substeps,""+DiagnosticProbe.steps(),""+DiagnosticProbe.iterations(),""+DiagnosticProbe.invalid(),""+DiagnosticProbe.maxResidual(),
                ""+badTicks,""+maxSuspended,""+allocation,""+cpu,""+gc,""+gt,""+persist,""+delta[0],""+delta[1],""+fieldJ,""+otherLoadJ,""+delta[2],""+delta[3],""+delta[4],""+maxCurrent,""+tapDuration,""+c.g.status().islands(),"");
        }catch(Exception|AssertionError e){DiagnosticProbe.active=false;var w=new java.io.StringWriter();e.printStackTrace(new java.io.PrintWriter(w));Files.writeString(dir.resolve(key+"-error.log"),w.toString());
            return key+","+scenario+","+count+","+shared+","+profile+",ERROR,"+",".repeat(27)+quote(e.toString());}
    }
    @Test void diagnostics()throws Exception{
        Path dir=Path.of(Objects.requireNonNull(System.getenv("IED_DIAG_DIR")));Files.createDirectories(dir);
        int warm=Integer.parseInt(System.getenv().getOrDefault("IED_DIAG_WARM","160"));
        int samples=Integer.parseInt(System.getenv().getOrDefault("IED_DIAG_SAMPLES","80"));
        String selection=System.getenv().getOrDefault("IED_DIAG_CASES",String.join(",",CASES));
        int[] scales=Arrays.stream(System.getenv().getOrDefault("IED_DIAG_SCALES","1").split(",")).mapToInt(Integer::parseInt).toArray();
        var out=dir.resolve("summary.csv");
        Files.writeString(out,"key,scenario,sets,joined,profile,validity,mean_ns,p50_ns,p95_ns,p99_ns,max_ns,attempted_substeps,profile_substeps,iterations,invalid_solver_steps,max_raw_residual,bad_ticks,max_suspended,allocated_bytes,thread_cpu_ns,gc_count,gc_ms,persist_ns,source_terminal_j,load_resistor_j,field_tap_j,other_load_tap_j,converter_storage_delta_j,known_loss_j,battery_heat_j,max_tap_current_a,tap_duration_s,islands,error\n");
        for(String scenario:selection.split(","))for(int n:scales)for(boolean shared:n==1?new boolean[]{false}:new boolean[]{false,true})for(boolean profile:new boolean[]{false,true}){
            String line=run(dir,scenario,n,shared,profile,warm,samples);
            Files.writeString(out,line+"\n",StandardOpenOption.APPEND);System.out.println("DIAG "+line);
        }
    }
}
