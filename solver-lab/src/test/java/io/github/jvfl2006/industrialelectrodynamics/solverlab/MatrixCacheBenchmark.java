package io.github.jvfl2006.industrialelectrodynamics.solverlab;

import java.util.Arrays;
import java.util.List;
import org.slf4j.Logger;

/** Linear MNA kernel microbenchmark, NOT a full game tick benchmark. */
public final class MatrixCacheBenchmark {
    private static final class Host implements MnaHost {
        final int n;
        final JavaMNA engine = new JavaMNA(this);
        Host(int n){this.n=n;}
        public int nodeCount(){return n;}
        public boolean isCouplingNode(int index){return index==n-1;}
        public double previousValue(int index){return 0;}
        public void countUpdates(boolean value){}
        public Iterable<IterationHook> innerHooks(){return List.of();}
        public boolean hasHooks(){return false;}
        public boolean scaleAwareResiduals(){return true;}
        public int maxIterations(boolean hasHooks){return 200;}
        public void convergenceProblems(double norm,IMatrixAccess residual){}
        public Logger logger(){return null;}
        public boolean logsEnabled(){return false;}
    }
    public static void main(String[] args){
        int warm=1000, count=5000;
        System.out.println("nodes,samples,solves,factorizations,cache_hits,p50_ns,p95_ns,p99_ns,max_ns,checksum");
        for(int n:new int[]{12,100,500,1000}){
            var e=new Host(n).engine;
            int source=n-1;
            e.allocate(n);e.jacobianPrepareForWrite();
            for(int i=0;i<source;i++)e.jacobianAdd(i,i,.02);
            for(int i=0;i<source-1;i++){
                e.jacobianAdd(i,i,.5); e.jacobianAdd(i+1,i+1,.5);
                e.jacobianAdd(i,i+1,-.5);e.jacobianAdd(i+1,i,-.5);
            }
            e.jacobianAdd(0,source,1);e.jacobianAdd(source,0,1);e.jacobianAdd(source,source,-.25);
            e.finishJacobianWrite();
            for(int t=0;t<warm;t++)step(e,source,t);
            var start=e.matrixWork();
            long[] times=new long[count];double checksum=0;
            for(int t=0;t<count;t++){
                int k=t+warm;
                long before=System.nanoTime();
                step(e,source,k);
                times[t]=System.nanoTime()-before;
                checksum+=Math.abs(e.stateVector().get(0,0));
            }
            var end=e.matrixWork();
            Arrays.sort(times);
            System.out.printf(java.util.Locale.ROOT,"%d,%d,%d,%d,%d,%d,%d,%d,%d,%.12g%n",n,count,
                end.solves()-start.solves(),end.factorizations()-start.factorizations(),end.cacheHits()-start.cacheHits(),
                times[count/2],times[(int)(count*.95)],times[(int)(count*.99)],times[count-1],checksum);
        }
    }
    private static void step(JavaMNA e,int source,int t){
        double v=120*Math.sin(2*Math.PI*60*t/2560);
        e.zeroRHS();e.rhsAdd(source,v);e.singleTick();
        if(!e.lastSolveValid() || Math.abs(v-e.stateVector().get(0,0)+.25*e.stateVector().get(source,0))>1e-5)
            throw new AssertionError("Invalid MNA solution at "+t);
    }
}
