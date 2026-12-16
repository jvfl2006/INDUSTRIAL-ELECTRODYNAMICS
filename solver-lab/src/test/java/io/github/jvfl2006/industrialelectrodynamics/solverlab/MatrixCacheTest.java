package io.github.jvfl2006.industrialelectrodynamics.solverlab;

import org.ejml.data.DMatrixRMaj;
import org.junit.jupiter.api.Test;
import java.util.Arrays;
import static org.junit.jupiter.api.Assertions.*;

class MatrixCacheTest {
    @Test void exactMutationsAndRepeatedRhs() {
        for (int n : new int[]{2, 12}) {
            var a = diagonal(n, 2);
            var b = new DMatrixRMaj(n,1);
            var x = new DMatrixRMaj(n,1);
            b.set(0,0,4);
            assertTrue(a.trySolve(b,x));
            assertEquals(2,x.get(0,0),1e-12);
            a.set(0,0,2);
            a.add(0,0,Double.MIN_VALUE);
            a.setTo(diagonal(n,2));
            b.set(0,0,6);
            assertTrue(a.trySolve(b,x));
            assertEquals(3,x.get(0,0),1e-12);
            assertEquals(1,a.work().factorizations());
            assertEquals(1,a.work().cacheHits());
            a.add(0,0,1);
            assertTrue(a.trySolve(b,x));
            assertEquals(2,x.get(0,0),1e-12);
            assertEquals(2,a.work().factorizations());
            assertEquals(a.work().numericVersion(),a.work().factorVersion());
            double[] scales = new double[n];
            Arrays.fill(scales,2);
            a.multRows(scales,null);
            assertTrue(a.trySolve(b,x));
            assertEquals(1,x.get(0,0),1e-12);
            a.multColumns(scales,null);
            assertTrue(a.trySolve(b,x));
            assertEquals(.5,x.get(0,0),1e-12);
            a.denseZero();
            assertFalse(a.trySolve(b,x));
            a.setTo(diagonal(n,6));
            assertTrue(a.trySolve(b,x));
            assertEquals(1,x.get(0,0),1e-12);
        }
    }
    @Test void denseSnapshotCannotMutateFactorizedMatrix() {
        var a=diagonal(2,2);
        var b=new DMatrixRMaj(2,1);
        var x=new DMatrixRMaj(2,1);
        b.set(0,0,4);
        assertTrue(a.trySolve(b,x));
        a.getDense().set(0,0,4);
        assertTrue(a.trySolve(b,x));
        assertEquals(2,x.get(0,0),1e-12);
    }
    @Test void matrixOutputsInvalidatePriorFactors() {
        for(int n:new int[]{2,12}) {
            var a=diagonal(n,2);
            var b=diagonal(n,3);
            var out=diagonal(n,1);
            var rhs=new DMatrixRMaj(n,1);
            var x=new DMatrixRMaj(n,1);
            rhs.set(0,0,6);
            assertTrue(out.trySolve(rhs,x));
            a.mult(b,out);
            assertTrue(out.trySolve(rhs,x));
            assertEquals(1,x.get(0,0),1e-12);
            b.subtract(a,out);
            assertTrue(out.trySolve(rhs,x));
            assertEquals(6,x.get(0,0),1e-12);
            out.convert(n==2?DynamicallyTypedMatrix.State.SPARSE:DynamicallyTypedMatrix.State.DENSE);
            assertTrue(out.trySolve(rhs,x));
            assertEquals(6,x.get(0,0),1e-12);
        }
    }
    @Test void orderedAsymmetricHubPreservesVectorCoordinatesAndMutations(){
        int n=100;
        var a=new DynamicallyTypedMatrix(n,n,DynamicallyTypedMatrix.Solver.LU);
        a.enableStableOrdering();
        a.set(0,0,2*n);
        for(int i=1;i<n;i++){
            a.set(i,i,4+i*.01);a.set(0,i,-.5);a.set(i,0,-.25);
        }
        a.optimize();
        var expected=new DMatrixRMaj(n,1);
        for(int i=0;i<n;i++)expected.set(i,0,Math.sin(i));
        var b=new DMatrixRMaj(n,1);var x=new DMatrixRMaj(n,1);
        a.mult(expected,b);
        assertTrue(a.trySolve(b,x));assertTrue(a.hasStableOrdering());
        for(int i=0;i<n;i++)assertEquals(expected.get(i,0),x.get(i,0),1e-11);
        a.add(37,37,.2);a.set(2,77,.1);
        a.mult(expected,b);assertTrue(a.trySolve(b,x));
        for(int i=0;i<n;i++)assertEquals(expected.get(i,0),x.get(i,0),1e-11);
        // Dense conversion must discard ordered factors and vector mapping.
        a.convert(DynamicallyTypedMatrix.State.DENSE);assertTrue(a.trySolve(b,x));
        assertFalse(a.hasStableOrdering());
        for(int i=0;i<n;i++)assertEquals(expected.get(i,0),x.get(i,0),1e-11);
    }
    @Test void refinementUsesCurrentCoefficientsAndExactFallback(){
        for(int n:new int[]{2,64}){
            var a=diagonal(n,2);var b=new DMatrixRMaj(n,1);var x=new DMatrixRMaj(n,1);
            b.set(0,0,4);assertTrue(a.trySolve(b,x));
            a.add(0,0,1e-5);assertTrue(a.trySolveDirection(b,x));
            assertEquals(4/(2+1e-5),x.get(0,0),1e-9);
            assertEquals(1,a.refinementWork().accepted());assertEquals(1,a.work().factorizations());
            // Exact public solve must still refactor despite accepted trial direction.
            assertTrue(a.trySolve(b,x));assertEquals(2,a.work().factorizations());
            a.set(0,0,0);assertFalse(a.trySolveDirection(b,x));
        }
    }
    private static DynamicallyTypedMatrix diagonal(int n,double d){
        var a=new DynamicallyTypedMatrix(n,n,DynamicallyTypedMatrix.Solver.LU);
        for(int i=0;i<n;i++)a.set(i,i,d);
        a.optimize();
        return a;
    }
}
