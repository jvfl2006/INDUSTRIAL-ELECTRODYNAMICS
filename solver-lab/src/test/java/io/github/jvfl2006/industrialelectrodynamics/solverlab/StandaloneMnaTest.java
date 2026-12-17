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
        boolean nativePrecision,linearResponse;
        public boolean allowLinearResponseReuse(){return linearResponse;}
        int instrumentRow=-1;
        public double nativeAbsoluteResidualLimit(int row){return row==instrumentRow?1e-10:Double.POSITIVE_INFINITY;}
        public boolean scaleAwareResiduals(){return nativePrecision;}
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
    @Test void stationaryReuseRequiresIdenticalPhysicalEquations(){
        var h=new Host(2);h.nativePrecision=true;var e=h.engine;
        e.allocate(2);e.jacobianPrepareForWrite();
        e.jacobianAdd(0,0,2);e.jacobianAdd(1,1,1);e.finishJacobianWrite();
        e.zeroRHS();e.rhsAdd(0,12);e.singleTick();
        e.singleTick(); // verify the unchanged equations before enabling reuse
        long initialResiduals=e.nonlinearWork().residualEvaluations();
        e.zeroRHS();e.rhsAdd(0,12);e.singleTick();
        assertEquals(1,e.stationaryReuses());
        assertEquals(initialResiduals,e.nonlinearWork().residualEvaluations());
        assertEquals(6,e.stateVector().get(0,0),1e-9);
        e.zeroRHS();e.rhsAdd(0,16);e.singleTick();
        assertEquals(1,e.stationaryReuses());assertEquals(8,e.stateVector().get(0,0),1e-9);
        e.jacobianAdd(0,0,2);e.singleTick();
        assertEquals(1,e.stationaryReuses());assertEquals(4,e.stateVector().get(0,0),1e-9);
        e.stateVector().set(0,0,1);e.singleTick();
        assertEquals(1,e.stationaryReuses());assertEquals(4,e.stateVector().get(0,0),1e-9);
        h.instrumentRow=0;e.singleTick();
        assertEquals(1,e.stationaryReuses());assertTrue(e.lastSolveValid());
        h.hooks.add(new MnaHost.IterationHook(){
            @Override public void startIteration(int iteration){h.iterationCalls++;}
        });
        e.singleTick();assertTrue(h.iterationCalls>0);assertEquals(1,e.stationaryReuses());
    }
    @Test void stationaryReusePeriodicallyRevalidates(){
        var h=new Host(1);h.nativePrecision=true;var e=h.engine;
        e.allocate(1);e.jacobianPrepareForWrite();e.jacobianAdd(0,0,1);e.finishJacobianWrite();
        e.zeroRHS();e.rhsAdd(0,1);e.singleTick();
        e.singleTick();
        long start=e.nonlinearWork().residualEvaluations();
        for(int i=0;i<257;i++)e.singleTick();
        assertEquals(256,e.stationaryReuses());
        assertTrue(e.nonlinearWork().residualEvaluations()>start);
        assertTrue(e.isConverged());assertEquals(1,e.stateVector().get(0,0),1e-9);
    }
    @Test void stationaryReuseLinearResponseHandlesTwoExcitationModes(){
        var h=new Host(12);h.nativePrecision=true;h.linearResponse=true;var e=h.engine;
        e.allocate(12);e.jacobianPrepareForWrite();
        for(int row=0;row<12;row++)e.jacobianAdd(row,row,row+1);
        e.finishJacobianWrite();
        for(int i=0;i<20;i++){
            double a=120*Math.cos(i*.37),b=80*Math.sin(i*.37);
            e.zeroRHS();
            e.rhsAdd(0,a);e.rhsAdd(1,b);e.rhsAdd(2,a+b);
            e.singleTick();
            assertTrue(e.lastSolveValid());
            assertEquals(a,e.stateVector().get(0,0),1e-8);
            assertEquals(b/2,e.stateVector().get(1,0),1e-8);
            assertEquals((a+b)/3,e.stateVector().get(2,0),1e-8);
        }
        assertTrue(e.linearResponseReuses()>=16);
        long reuse=e.linearResponseReuses();
        e.jacobianAdd(0,0,1);e.zeroRHS();e.rhsAdd(0,70);e.singleTick();
        assertEquals(35,e.stateVector().get(0,0),1e-8);
        assertEquals(reuse,e.linearResponseReuses());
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
    @Test void denseAndSparseRowNormsAgreeAndAvoidSquareOverflow(){
        for(int size:new int[]{2,12}){
            var a=new DynamicallyTypedMatrix(size,size);
            a.set(0,0,3e200);a.set(0,1,4e200);
            a.set(1,0,-3);a.set(1,1,4);
            double[] out=new double[size];
            a.optimize();a.rowNorms(out);
            assertEquals(5e200,out[0],1e187);
            assertEquals(5,out[1],1e-12);
            for(int i=2;i<size;i++)assertEquals(0,out[i]);
        }
    }
    @Test void scalingRefreshesAcrossRepeatedMatrixUpdates() throws ReflectiveOperationException {
        var h=new Host(12);var e=h.engine;
        var age=JavaMNA.class.getDeclaredField("scalesAge");age.setAccessible(true);
        e.allocate(h.size);e.jacobianPrepareForWrite();
        for(int i=0;i<h.size;i++)e.jacobianAdd(i,i,1);
        e.finishJacobianWrite();
        for(int t=0;t<120;t++){
            e.zeroRHS();e.rhsAdd(0,t+1);e.singleTick();
            assertTrue(e.lastSolveValid());assertEquals(t+1,e.stateVector().get(0,0),1e-8);
            assertEquals(t%50+1,age.getInt(e));
        }
        e.jacobianPrepareForWrite();
        for(int i=0;i<h.size;i++)e.jacobianAdd(i,i,2);
        e.finishJacobianWrite();e.zeroRHS();e.rhsAdd(0,2);e.singleTick();
        assertTrue(e.lastSolveValid());assertEquals(1,e.stateVector().get(0,0),1e-8);
        assertEquals(1,age.getInt(e));
    }
    @Test void identicalPeriodicScaleRefreshRetainsFactorization(){
        for(int n:new int[]{2,12}){
            var h=new Host(n);h.nativePrecision=true;var e=h.engine;
            e.allocate(n);e.jacobianPrepareForWrite();
            for(int i=0;i<n;i++)e.jacobianAdd(i,i,2);
            e.finishJacobianWrite();
            for(int t=0;t<300;t++){
                e.zeroRHS();e.rhsAdd(0,t+1);e.singleTick();
                assertTrue(e.lastSolveValid());assertEquals((t+1)*.5,e.stateVector().get(0,0),1e-9);
            }
            assertEquals(1,e.matrixWork().factorizations());
            assertEquals(299,e.matrixWork().cacheHits());
            e.jacobianAdd(0,0,2);e.zeroRHS();e.rhsAdd(0,4);e.singleTick();
            assertTrue(e.lastSolveValid());assertEquals(1,e.stateVector().get(0,0),1e-9);
            assertEquals(2,e.matrixWork().factorizations());
        }
    }
    @Test void checkedFactorizationRejectsSingularAndNonfiniteCandidates(){
        for(int size:new int[]{2,12}){
            var a=new DynamicallyTypedMatrix(size,size,DynamicallyTypedMatrix.Solver.LU);
            var b=new org.ejml.data.DMatrixRMaj(size,1);
            var x=new org.ejml.data.DMatrixRMaj(size,1);
            for(int i=0;i<size-1;i++)a.set(i,i,1);
            a.optimize();b.set(size-1,0,1);
            assertFalse(a.trySolve(b,x),"singular size "+size);
            a.set(size-1,size-1,1);a.markRefactorize();
            assertTrue(a.trySolve(b,x));assertEquals(1,x.get(size-1,0),1e-12);
            b.set(0,0,Double.NaN);
            assertFalse(a.trySolve(b,x));
        }
    }
    @Test void mixedScaleLinearFixturesPreserveIndependentCoordinates(){
        // Dimensionless matrix fixture; not a physical equipment specification.
        for(int size:new int[]{2,12}){
            var h=new Host(size);var e=h.engine;
            e.allocate(size);e.jacobianPrepareForWrite();
            double[] expected=new double[size], diagonal=new double[size];
            for(int i=0;i<size;i++){
                diagonal[i]=i%2==0?1e-4:1e4;
                expected[i]=i%2==0?1e6:1e-2;
                e.jacobianAdd(i,i,diagonal[i]);
            }
            e.finishJacobianWrite();e.zeroRHS();
            for(int i=0;i<size;i++)e.rhsAdd(i,expected[i]*diagonal[i]);
            e.singleTick();assertTrue(e.lastSolveValid());
            for(int i=0;i<size;i++)
                assertEquals(expected[i],e.stateVector().get(i,0),Math.abs(expected[i])*1e-8,"row "+i);
        }
    }
    @Test void failedLinearSolveRetainsLastCandidateAndCanRecover(){
        var h=new Host(12);var e=h.engine;
        e.allocate(h.size);e.jacobianPrepareForWrite();
        for(int i=0;i<h.size;i++)e.jacobianAdd(i,i,1);
        e.finishJacobianWrite();e.zeroRHS();e.rhsAdd(0,3);e.singleTick();
        assertTrue(e.lastSolveValid());assertEquals(3,e.stateVector().get(0,0),1e-10);
        e.jacobianPrepareForWrite();
        for(int i=0;i<h.size-1;i++)e.jacobianAdd(i,i,1);
        e.finishJacobianWrite();e.zeroRHS();e.rhsAdd(h.size-1,1);e.singleTick();
        assertFalse(e.lastSolveValid());assertEquals(3,e.stateVector().get(0,0),1e-10);
        e.jacobianPrepareForWrite();
        for(int i=0;i<h.size;i++)e.jacobianAdd(i,i,1);
        e.finishJacobianWrite();e.zeroRHS();e.rhsAdd(0,4);e.singleTick();
        assertTrue(e.lastSolveValid());assertEquals(4,e.stateVector().get(0,0),1e-10);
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
    @Test void nativePrecisionDoesNotFreezeMicroampereInstrumentRows(){
        var h=new Host(2);h.nativePrecision=true;h.instrumentRow=0;var e=h.engine;
        e.allocate(2);e.jacobianPrepareForWrite();
        e.jacobianAdd(0,0,1e-6);e.jacobianAdd(1,1,1);e.finishJacobianWrite();
        e.zeroRHS();e.rhsAdd(0,23.5e-6);e.rhsAdd(1,24000);e.singleTick();
        assertTrue(e.lastSolveValid());assertEquals(23.5,e.stateVector().get(0,0),1e-4);
        e.zeroRHS();e.rhsAdd(0,24e-6);e.rhsAdd(1,24000);e.singleTick();
        assertTrue(e.lastSolveValid());assertEquals(24,e.stateVector().get(0,0),1e-4);
    }
    @Test void nativePrecisionKeepsIndependentSmallSignalsAtExtremeScale(){
        for(int size:new int[]{2,12}){
            var h=new Host(size);h.nativePrecision=true;var e=h.engine;
            e.allocate(size);e.jacobianPrepareForWrite();
            for(int i=0;i<size;i++)e.jacobianAdd(i,i,1);
            e.finishJacobianWrite();
            for(double voltage:new double[]{40_000,1_200_000,1e8,8.5e14,-8.5e14,0}){
                e.zeroRHS();e.rhsAdd(0,voltage);e.rhsAdd(1,.001);e.singleTick();
                assertTrue(e.lastSolveValid(),"native precision at "+voltage);
                assertEquals(voltage,e.stateVector().get(0,0),Math.max(1e-7,Math.ulp(voltage)*4));
                assertEquals(.001,e.stateVector().get(1,0),1e-8);
            }
        }
    }
    @Test void nativePrecisionDoesNotHideAnUnsolvableSmallRow(){
        var h=new Host(12);h.nativePrecision=true;var e=h.engine;
        e.allocate(12);e.jacobianPrepareForWrite();
        for(int i=0;i<11;i++)e.jacobianAdd(i,i,1);
        e.finishJacobianWrite();e.zeroRHS();e.rhsAdd(0,8.5e14);e.rhsAdd(11,.001);e.singleTick();
        assertFalse(e.lastSolveValid());
    }
    @Test void nativePrecisionRejectsNonfiniteResidual(){
        var h=new Host(2);h.nativePrecision=true;var e=h.engine;
        e.allocate(2);e.jacobianPrepareForWrite();e.jacobianAdd(0,0,1);e.jacobianAdd(1,1,1);e.finishJacobianWrite();
        e.zeroRHS();e.rhsAdd(0,Double.NaN);e.singleTick();assertFalse(e.lastSolveValid());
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

