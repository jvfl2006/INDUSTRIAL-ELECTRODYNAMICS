package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.battery.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.Locale;
import java.lang.management.ManagementFactory;
import com.sun.management.ThreadMXBean;

/** Branch-level synthetic mixed MNA fixture, not a Forge or integrated converter test.
 * Uses production stamps, accepted battery/core/reactive history, and real diode switching.
 * Independent source setpoints stand in for the outer converter and rotor controllers. */
public final class NonlinearMixedKernelBenchmark {
    static final class Battery implements EmbeddedBatteryPortWire.Host {
        EmbeddedBatteryPortWire.Pack pack=new EmbeddedBatteryPortWire.Pack(BatteryChemistry.LEAD_AGM,BatteryPhysics.fresh(.7));
        EmbeddedBatteryPortWire.Pack pending;
        long commits;
        public EmbeddedBatteryPortWire.Pack beginBatteryStep(){return pending=pack;}
        public void cancelBatteryStep(EmbeddedBatteryPortWire.Pack expected){if(pending==expected)pending=null;}
        public boolean acceptBatteryStep(EmbeddedBatteryPortWire.Pack expected,BatteryPhysics.Step step,double v,double i){
            if(expected!=pack||expected!=pending)throw new AssertionError("duplicate battery commit");
            pack=pack.withState(BatteryPhysics.advance(pack.profile(),step,v,i,25));pending=null;commits++;return true;
        }
    }
    static boolean stress;
    static final class Room {
        final EmbeddedInverterPortWire[] ports=new EmbeddedInverterPortWire[3];
        final EmbeddedSaturableCoreWire[] cores=new EmbeddedSaturableCoreWire[3];
        final Battery battery=new Battery();
        final ElectricWire load;
        final EmbeddedInverterPortWire generator;
        final ArrayList<EmbeddedPowerDiodeWire> diodes=new ArrayList<>();
        Room(ElectricalNetwork n,FloatingNode common){
            var secondaryNeutral=node(n);n.addWire(new ElectricWire(1e6,secondaryNeutral,common));
            var pos=node(n);var neg=node(n);var ac=new FloatingNode[3];
            for(int i=0;i<3;i++){
                var p=node(n);ac[i]=node(n);
                ports[i]=new EmbeddedInverterPortWire(p,common);n.addWire(ports[i]);
                n.addNode(TransformerCoupling.create(1.5,.1,p,common,ac[i],secondaryNeutral));
                cores[i]=new EmbeddedSaturableCoreWire(new CoreMagnetics(1,10,.05),p,common);n.addWire(cores[i]);
            }
            diodes.addAll(EmbeddedRectifierCircuit.bridge(EmbeddedRectifierCircuit.INDUSTRIAL_DIODE,pos,neg,ac));
            for(var diode:diodes)n.addWire(diode);
            load=new ElectricWire(50,pos,neg);n.addWire(load);
            n.addWire(new EmbeddedTrapezoidalReactiveWire(ReactiveCompanion.Kind.CAPACITOR,stress?.002:.0001,stress?.1:.5,ReactiveCompanion.State.ZERO,pos,neg));
            var cell=node(n);n.addWire(new EmbeddedBatteryPortWire(battery,cell,common));n.addWire(new ElectricWire(20,cell,common));
            var armature=node(n);generator=new EmbeddedInverterPortWire(armature,common);n.addWire(generator);n.addWire(new ElectricWire(20,armature,common));
        }
        void inputs(int k){
            double angle=2*Math.PI*60*k/2560;
            for(int j=0;j<3;j++)ports[j].configure(30*Math.sin(angle-j*2*Math.PI/3),.2,stress?4:20);
            generator.configureArmature(20*Math.sin(angle),.2,stress?4:20);
            if(k%128==0)load.setResistance((k/128)%2==0?50:20);
        }
        double outputPower(){return load.current()*load.potentialDifference();}
    }
    static FloatingNode node(ElectricalNetwork n){var x=new FloatingNode();n.addNode(x);return x;}
    static final class Rig {
        final ElectricalNetwork net=new ElectricalNetwork(true,true);
        final Room[] rooms;
        final JavaMNA engine;
        Rig(int count) throws ReflectiveOperationException {
            var common=node(net);net.addWire(new ElectricWire(1,common,null));
            rooms=new Room[count];for(int i=0;i<count;i++)rooms[i]=new Room(net,common);
            net.warmUp(-1);
            var field=ElectricalNetwork.class.getDeclaredField("mna");field.setAccessible(true);
            engine=(JavaMNA)field.get(net);
        }
        void step(int k){
            for(var r:rooms)r.inputs(k);
            net.prepare(128);net.singleTick();
            if(!net.lastSolveValid())throw new AssertionError("invalid sample "+k+" residual "+net.lastSolveResidual());
        }
    }
    public static void main(String[] args) throws Exception {
        stress=Boolean.getBoolean("ied.mixed.stress");
        int warm=512,samples=2048;
        var management=ManagementFactory.getThreadMXBean();
        ThreadMXBean allocation=management instanceof ThreadMXBean bean&&bean.isThreadAllocatedMemorySupported()?bean:null;
        if(allocation!=null&&!allocation.isThreadAllocatedMemoryEnabled())allocation.setThreadAllocatedMemoryEnabled(true);
        long thread=Thread.currentThread().getId();
        System.out.println("rooms,samples,p50_ns,p95_ns,p99_ns,max_ns,iterations,solves,factorizations,load_j,battery_commits,allocated_bytes_per_sample,thread_cpu_ns_per_sample");
        for(int count:args.length>0?new int[]{Integer.parseInt(args[0])}:new int[]{1,4,16}){
            var rig=new Rig(count);
            for(int k=0;k<warm;k++)rig.step(k);
            var start=rig.engine.matrixWork();
            long[] times=new long[samples];long iterations=0;double energy=0;
            long allocatedStart=allocation==null?-1:allocation.getThreadAllocatedBytes(thread);
            boolean cpuSupported=management.isCurrentThreadCpuTimeSupported()&&management.isThreadCpuTimeEnabled();
            long cpuStart=cpuSupported?management.getCurrentThreadCpuTime():-1;
            for(int k=0;k<samples;k++){
                long t=System.nanoTime();rig.step(warm+k);times[k]=System.nanoTime()-t;
                iterations+=rig.net.lastSolveIterations();
                for(var r:rig.rooms)energy+=r.outputPower()*rig.net.getDeltaTime();
            }
            long cpu=cpuSupported?(management.getCurrentThreadCpuTime()-cpuStart)/samples:-1;
            long allocated=allocation==null?-1:(allocation.getThreadAllocatedBytes(thread)-allocatedStart)/samples;
            long commits=0;
            for(var r:rig.rooms){
                commits+=r.battery.commits;
                if(r.battery.commits!=warm+samples)throw new AssertionError("lost/duplicated battery commit");
                if(!(r.battery.pack.state().soc()<.7))throw new AssertionError("battery did not supply energy");
            }
            var end=rig.engine.matrixWork();Arrays.sort(times);
            System.out.printf(Locale.ROOT,"%d,%d,%d,%d,%d,%d,%d,%d,%d,%.12g,%d,%d,%d%n",count,samples,times[samples/2],times[(int)(samples*.95)],times[(int)(samples*.99)],times[samples-1],iterations,end.solves()-start.solves(),end.factorizations()-start.factorizations(),energy,commits,allocated,cpu);
            try{System.err.println(rig.engine.getClass().getMethod("nonlinearWork").invoke(rig.engine));System.err.println(rig.engine.getClass().getMethod("refinementWork").invoke(rig.engine));}catch(NoSuchMethodException ignored){}
            rig.net.cleanup();
        }
    }
}
