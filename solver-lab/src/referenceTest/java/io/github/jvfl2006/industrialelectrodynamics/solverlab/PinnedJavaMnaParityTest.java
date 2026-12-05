package io.github.jvfl2006.industrialelectrodynamics.solverlab;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.patryk3211.powergrid.electricity.sim.ElectricalNetwork;
import org.patryk3211.powergrid.electricity.sim.node.FloatingNode;
import org.patryk3211.powergrid.electricity.sim.node.VoltageSourceCoupling;
import org.patryk3211.powergrid.electricity.sim.solver.ISolverHook;
import static org.junit.jupiter.api.Assertions.*;

/** Compare the actual pinned PG binary JavaMNA against the extracted source.
 * This deliberately tests stamped numerical systems, not Minecraft topology.
 */
class PinnedJavaMnaParityTest {
    private record Stamp(int row,int col,double value){}
    private static final class Host implements MnaHost {
        int size;
        boolean counting=true;
        final List<IterationHook> hooks=new ArrayList<>();
        final JavaMNA mna=new JavaMNA(this);
        Host(int size){this.size=size;}
        public int nodeCount(){return size;}
        public boolean isCouplingNode(int index){return index==size-1;}
        public double previousValue(int index){double v=mna.stateVector().safe_get(index,0);return Double.isFinite(v)?v:0;}
        public void countUpdates(boolean enabled){counting=enabled;}
        public Iterable<IterationHook> innerHooks(){return hooks;}
        public boolean hasHooks(){return !hooks.isEmpty();}
        public int maxIterations(boolean hasHooks){return 200;}
        public void convergenceProblems(double n,IMatrixAccess r){}
        public Logger logger(){return LoggerFactory.getLogger(PinnedJavaMnaParityTest.class);}
        public boolean logsEnabled(){return false;}
    }
    private static List<Stamp> matrix(int size,double g){
        var list=new ArrayList<Stamp>();int source=size-1;
        for(int i=0;i<source;i++)list.add(new Stamp(i,i,g));
        for(int i=0;i<source-1;i++){
            list.add(new Stamp(i,i,.5));list.add(new Stamp(i+1,i+1,.5));
            list.add(new Stamp(i,i+1,-.5));list.add(new Stamp(i+1,i,-.5));
        }
        list.add(new Stamp(0,source,1));list.add(new Stamp(source,0,1));list.add(new Stamp(source,source,-.25));
        return list;
    }
    private static void scenario(int size,boolean nonlinear){
        var ref=new AtomicReference<org.patryk3211.powergrid.electricity.sim.solver.JavaMNA>();
        var pg=new ElectricalNetwork(false,n->{var m=new org.patryk3211.powergrid.electricity.sim.solver.JavaMNA(n);ref.set(m);return m;});
        var first=new FloatingNode();pg.addNode(first);
        for(int i=1;i<size-1;i++)pg.addNode(new FloatingNode());
        pg.addNode(new VoltageSourceCoupling(first,null,.25f,0));
        var nativeMna=ref.get();
        var host=new Host(size);var own=host.mna;
        if(nonlinear){
            pg.innerHooks.add(new ISolverHook(){
                public java.util.Collection<org.patryk3211.powergrid.electricity.sim.node.IElectricNode> coupledNodes(){return List.of(first);}
                public void addResidual(org.patryk3211.powergrid.electricity.sim.solver.IResidualAdder r){
                    r.add(0,.02*Math.tanh(nativeMna.stateVector().get(0,0)/20));
                }
            });
            host.hooks.add(new MnaHost.IterationHook(){
                public void addResidual(IResidualAdder r){r.add(0,.02*Math.tanh(own.stateVector().get(0,0)/20));}
            });
        }
        // Match exact settings, including the original default float precision.
        nativeMna.setPrecision(1e-7f,1e-14f,1e-6f,.99f);
        own.setPrecision(1e-7f,1e-14f,1e-6f,.99f);
        nativeMna.allocate(size);own.allocate(size);
        nativeMna.warmUp(5);own.warmUp(5);
        int settled=0;
        for(int t=0;t<500;t++){
            if(t==0||t==250){
                nativeMna.jacobianPrepareForWrite();own.jacobianPrepareForWrite();
                for(var s:matrix(size,t==0?.02:.03)){
                    nativeMna.jacobianAdd(s.row,s.col,s.value);own.jacobianAdd(s.row,s.col,s.value);
                }
                nativeMna.finishJacobianWrite();own.finishJacobianWrite();
            }
            double v=24+120*Math.sin(2*Math.PI*60*t/6000);
            nativeMna.zeroRHS();own.zeroRHS();nativeMna.rhsAdd(size-1,v);own.rhsAdd(size-1,v);
            nativeMna.singleTick();own.singleTick();
            assertEquals(nativeMna.isConverged(),own.isConverged(),"convergence step "+t);
            if(own.isConverged())settled++;
            for(int i=0;i<size;i++){
                double a=nativeMna.stateVector().get(i,0),b=own.stateVector().get(i,0);
                assertTrue(Double.isFinite(a)&&Double.isFinite(b),"non-finite step "+t);
                assertEquals(Double.doubleToLongBits(a),Double.doubleToLongBits(b),"size="+size+" step="+t+" row="+i);
            }
        }
        assertTrue(settled>450,"comparison must converge, not merely match bad solutions");
    }
    @Test void denseJavaMna(){scenario(2,false);}
    @Test void sparseJavaMna(){scenario(12,false);}
    @Test void nonlinearResidualJavaMna(){scenario(12,true);}
}
