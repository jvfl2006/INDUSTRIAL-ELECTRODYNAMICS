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
    private static DynamicallyTypedMatrix diagonal(int n,double d){
        var a=new DynamicallyTypedMatrix(n,n,DynamicallyTypedMatrix.Solver.LU);
        for(int i=0;i<n;i++)a.set(i,i,d);
        a.optimize();
        return a;
    }
}
