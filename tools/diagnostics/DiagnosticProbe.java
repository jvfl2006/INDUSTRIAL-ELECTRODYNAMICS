package io.github.jvfl2006.industrialelectrodynamics.solverlab;
import java.util.*;
/** Diagnostic-only. Installed into detached worktrees, never production. One benchmark thread. */
public final class DiagnosticProbe {
    public static boolean active;
    private static final Map<String,Long> counts=new TreeMap<>();
    private static final IdentityHashMap<Object,Integer> ids=new IdentityHashMap<>();
    private static final IdentityHashMap<ElectricalNetwork,List<Tap>> taps=new IdentityHashMap<>();
    private static double maxResidual;
    private static String context="unattributed";
    private static long totalIterations,steps,invalid;
    public static void reset(){counts.clear();ids.clear();taps.clear();context="unattributed";maxResidual=0;totalIterations=steps=invalid=0;}
    public static void hit(String key){if(active)counts.merge(key,1L,Long::sum);}
    public static long start(){return active?System.nanoTime():0;}
    public static void end(String key,long t){if(t!=0)counts.merge(key+".ns",System.nanoTime()-t,Long::sum);}
    public static void stamp(Object wire,double delta){
        if(!active)return;
        String cls=wire.getClass().getName();
        counts.merge("stamp."+cls,1L,Long::sum);
        // Stamped conductance change; not synonymous with a distinct LU invalidation.
        if(cls.contains("PowerDiode")||cls.contains("InverterPort")){
            int id=ids.computeIfAbsent(wire,k->ids.size()+1);
            counts.merge("wire."+cls+"."+id,1L,Long::sum);
            if(Math.abs(delta)<1e-12)hit("stamp.tiny."+cls);
        }
    }
    public static void enter(Object wire){if(active)context=wire.getClass().getName();}
    public static void leave(){context="unattributed";}
    public static void invalidation(boolean alreadyDirty){if(active){hit("invalidate.request."+context);if(!alreadyDirty)hit("invalidate.clean_to_dirty."+context);}}
    public static void trial(Object wire,boolean tangent){if(active)hit(tangent?"inverter.tangent":"inverter.chord");}
    public static void clearTaps(){taps.clear();}
    public static void register(ElectricalNetwork network,Tap tap){taps.computeIfAbsent(network,k->new ArrayList<>()).add(tap);}
    public static void afterStep(ElectricalNetwork n){
        if(!active)return;steps++;totalIterations+=Math.max(0,n.lastSolveIterations());
        double r=n.lastSolveResidual();if(Double.isFinite(r))maxResidual=Math.max(maxResidual,Math.abs(r));
        if(!n.lastSolveValid()){invalid++;return;}
        if(!n.isConverged())return;
        var list=taps.get(n);if(list!=null)for(Tap tap:list)tap.add(n.getDeltaTime());
    }
    public static Map<String,Long> counters(){return new TreeMap<>(counts);}
    public static long steps(){return steps;}
    public static long iterations(){return totalIterations;}
    public static long invalid(){return invalid;}
    public static double maxResidual(){return maxResidual;}
    /** Per-port/circuit waveform. Passive sign convention; fundamental at reference 60 Hz. */
    public static final class Tap {
        public final String name; final IElectricNode a,b; final AbstractElectricWire wire; final double sign;
        public double time,v2,i2,energy,vLast,iLast,maxV,maxI,vc,vs,ic,is;
        public Tap(String name,IElectricNode a,IElectricNode b,AbstractElectricWire wire,double sign){
            this.name=name;this.a=a;this.b=b;this.wire=wire;this.sign=sign;
        }
        void add(double dt){
            double v=a.getVoltage()-b.getVoltage(),i=wire.current()*sign;
            if(!Double.isFinite(v)||!Double.isFinite(i))return;
            time+=dt;double angle=2*Math.PI*60*time;
            vLast=v;iLast=i;v2+=v*v*dt;i2+=i*i*dt;energy+=v*i*dt;
            maxV=Math.max(maxV,Math.abs(v));maxI=Math.max(maxI,Math.abs(i));
            vc+=v*Math.cos(angle)*dt;vs+=v*Math.sin(angle)*dt;ic+=i*Math.cos(angle)*dt;is+=i*Math.sin(angle)*dt;
        }
        public String csv(){
            double p=energy/time,q=2*(vc*is-vs*ic)/(time*time);
            return String.format(Locale.ROOT,"%s,%.12g,%.12g,%.12g,%.12g,%.12g,%.12g,%.12g,%.12g,%.12g,%.12g,%.12g",
                name,time,Math.sqrt(v2/time),Math.sqrt(i2/time),vLast,iLast,maxV,maxI,p,q,energy,Math.toDegrees(Math.atan2(vs,vc)-Math.atan2(is,ic)));
        }
    }
}
