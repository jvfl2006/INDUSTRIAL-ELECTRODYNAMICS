package io.github.jvfl2006.industrialelectrodynamics.solverlab;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import static org.junit.jupiter.api.Assertions.*;

class StandaloneMnaTest {
    private static final class Host implements MnaHost {
        int size;
        boolean countUpdates=true;
        int iterationCalls;
        int iterations=200;
        final List<IterationHook> hooks=new ArrayList<>();
        final JavaMNA engine=new JavaMNA(this);
        Host(int size){this.size=size;}
        public int nodeCount(){return size;}
        public boolean isCouplingNode(int index){return index==size-1;}
        public double previousValue(int index){return engine.stateVector().safe_get(index,0);}
        public void countUpdates(boolean value){countUpdates=value;}
        public Iterable<IterationHook> innerHooks(){return hooks;}
        public boolean hasHooks(){return !hooks.isEmpty();}
        public int maxIterations(boolean hasHooks){return iterations;}
        public void convergenceProblems(double norm,IMatrixAccess residual){}
        public Logger logger(){return LoggerFactory.getLogger(StandaloneMnaTest.class);}
        public boolean logsEnabled(){return false;}
    }
    @Test void dcVoltageSourceAndResistiveLoad(){
        var h=new Host(2);var e=h.engine;
        e.allocate(2);e.jacobianPrepareForWrite();
        e.jacobianAdd(0,0,.1);e.jacobianAdd(0,1,1);
        e.jacobianAdd(1,0,1);e.jacobianAdd(1,1,-.25);
        e.finishJacobianWrite();
        for(int i=0;i<10;i++){e.zeroRHS();e.rhsAdd(1,120);e.singleTick();}
        assertTrue(e.isConverged());
        assertEquals(120/1.025,e.stateVector().get(0,0),1e-6);
        assertEquals(-120/1.025/10,e.stateVector().get(1,0),1e-6);
        assertTrue(h.countUpdates);
    }
    @Test void sparseNetworkAndAlternatingExcitation(){
        var h=new Host(12);var e=h.engine;int source=h.size-1;
        e.allocate(h.size);e.jacobianPrepareForWrite();
        for(int i=0;i<source;i++)e.jacobianAdd(i,i,.02);
        for(int i=0;i<source-1;i++){
            e.jacobianAdd(i,i,.5);e.jacobianAdd(i+1,i+1,.5);
            e.jacobianAdd(i,i+1,-.5);e.jacobianAdd(i+1,i,-.5);
        }
        e.jacobianAdd(0,source,1);e.jacobianAdd(source,0,1);e.jacobianAdd(source,source,-.25);
        e.finishJacobianWrite();
        for(int t=0;t<200;t++){
            double v=120*Math.sin(2*Math.PI*60*t/6000);
            e.zeroRHS();e.rhsAdd(source,v);e.singleTick();
            assertTrue(e.isConverged(),"step "+t);
            var x=e.stateVector();
            assertEquals(v,x.get(0,0)-.25*x.get(source,0),1e-5);
            for(int i=1;i<source;i++){
                double balance=.02*x.get(i,0)+.5*(x.get(i,0)-x.get(i-1,0));
                if(i<source-1)balance+=.5*(x.get(i,0)-x.get(i+1,0));
                assertEquals(0,balance,1e-5,"KCL row "+i);
            }
        }
    }
    @Test void finiteStateAcrossEightOrdersOfMagnitude(){
        var h=new Host(2);var e=h.engine;
        e.allocate(2);e.jacobianPrepareForWrite();e.jacobianAdd(0,0,1);e.jacobianAdd(1,1,1);e.finishJacobianWrite();
        // Dimensionless linear algebra fixture: this is not an equipment rating.
        for(double scale:new double[]{1,1e3,1e6,1e8,-1e8,0}){
            e.zeroRHS();e.rhsAdd(0,scale);e.rhsAdd(1,1e-4);e.singleTick();
            assertTrue(e.lastSolveValid(),"scale "+scale);assertTrue(e.isConverged());
            assertEquals(scale,e.stateVector().get(0,0),Math.max(1e-10,Math.abs(scale)*1e-12));
            assertEquals(1e-4,e.stateVector().get(1,0),1e-12);
        }
    }
    @Test void nonfiniteResidualNeverConverges(){
        var h=new Host(2);var e=h.engine;
        e.allocate(2);e.jacobianPrepareForWrite();e.jacobianAdd(0,0,1);e.jacobianAdd(1,1,1);e.finishJacobianWrite();
        h.hooks.add(new MnaHost.IterationHook(){
            public void startIteration(int i){}
            public void addResidual(IResidualAdder r){r.add(1,Double.NaN);}
        });
        e.zeroRHS();e.rhsAdd(0,10);e.singleTick();
        assertFalse(e.isConverged());assertFalse(e.lastSolveValid());
        h.hooks.clear();e.zeroRHS();e.rhsAdd(0,10);e.singleTick();
        assertTrue(e.isConverged());assertEquals(10,e.stateVector().get(0,0),1e-7);
    }
    @Test void finalIterationValidatesAcceptedState(){
        var h=new Host(2);h.iterations=1;var e=h.engine;
        e.allocate(2);e.jacobianPrepareForWrite();e.jacobianAdd(0,0,1);e.jacobianAdd(1,1,1);e.finishJacobianWrite();
        e.zeroRHS();e.rhsAdd(0,10);e.singleTick();
        assertTrue(e.isConverged());assertEquals(10,e.stateVector().get(0,0),1e-7);
    }
    @Test void warmupAndInnerHooksRetainExecutionOrder(){
        var h=new Host(2);var e=h.engine;
        h.hooks.add(new MnaHost.IterationHook(){
            public void startIteration(int i){assertFalse(h.countUpdates);h.iterationCalls++;}
            public void addResidual(IResidualAdder r){assertTrue(h.countUpdates);}
        });
        e.allocate(2);e.jacobianPrepareForWrite();e.jacobianAdd(0,0,1);e.jacobianAdd(1,1,1);e.finishJacobianWrite();
        e.warmUp(2);
        for(int i=0;i<3;i++){e.zeroRHS();e.rhsAdd(0,10);e.singleTick();assertEquals(i>=2,e.isConverged());assertTrue(e.lastSolveValid());}
        assertTrue(h.iterationCalls>=3);assertEquals(10,e.stateVector().get(0,0),1e-7);
    }
}
