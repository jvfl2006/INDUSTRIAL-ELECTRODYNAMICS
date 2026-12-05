package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.solverlab.JavaMNA;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.MnaHost;
import org.patryk3211.powergrid.config.CSolver;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.patryk3211.powergrid.PowerGrid;
import org.patryk3211.powergrid.electricity.sim.ElectricalNetwork;
import org.patryk3211.powergrid.electricity.sim.node.ICouplingNode;
import org.patryk3211.powergrid.electricity.sim.solver.IMNA;
import org.patryk3211.powergrid.electricity.sim.solver.IMatrixAccess;
import java.util.Iterator;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;

/** Live transitional adapter. Exactly one MNA instance owns a native network.
 * Native topology and hooks are unchanged; all numerical work runs in IED JavaMNA. */
public final class EmbeddedLiveMna implements IMNA {
    public static final boolean ENABLED=Boolean.getBoolean("ied.embeddedLiveJava");
    private static final AtomicLong CREATED=new AtomicLong(),ACTIVE=new AtomicLong(),STEPS=new AtomicLong();
    private final JavaMNA engine;
    private boolean closed;
    public static String status(){
        return "IED live Java opt-in="+ENABLED+" | created="+CREATED.get()+" active="+ACTIVE.get()+" substeps="+STEPS.get()
            +" | PG topology still required; native backend not replaced";
    }
    public EmbeddedLiveMna(ElectricalNetwork host){
        engine=new JavaMNA(new MnaHost(){
            public int nodeCount(){return host.getNodes().size();}
            public boolean isCouplingNode(int i){return host.getNodes().get(i) instanceof ICouplingNode;}
            public double previousValue(int i){return host.getValue(host.getNodes().get(i));}
            public void countUpdates(boolean value){host.countUpdates=value;}
            public Iterable<? extends IterationHook> innerHooks(){
                return ()->new Iterator<IterationHook>(){
                    private final Iterator<org.patryk3211.powergrid.electricity.sim.solver.ISolverHook> it=host.innerHooks.iterator();
                    public boolean hasNext(){return it.hasNext();}
                    public IterationHook next(){
                        var hook=it.next();
                        return new IterationHook(){
                            public void startIteration(int iteration){hook.startIteration(iteration);}
                            public void addResidual(io.github.jvfl2006.industrialelectrodynamics.solverlab.IResidualAdder residual){hook.addResidual(residual::add);}
                        };
                    }
                };
            }
            public boolean hasHooks(){return host.hasHooks();}
            public int maxIterations(boolean hooks){return host.maxIterations.apply(hooks);}
            public void convergenceProblems(double residual,io.github.jvfl2006.industrialelectrodynamics.solverlab.IMatrixAccess vector){host.convergenceProblems(residual,wrap(vector));}
            public Logger logger(){return PowerGrid.LOGGER;}
            public boolean logsEnabled(){return ModdedConfigs.logsEnabled();}
        });
        CREATED.incrementAndGet();ACTIVE.incrementAndGet();
    }
    private static IMatrixAccess wrap(io.github.jvfl2006.industrialelectrodynamics.solverlab.IMatrixAccess matrix){
        return new IMatrixAccess(){
            public void set(int r,int c,double value){matrix.set(r,c,value);}
            public double get(int r,int c){return matrix.get(r,c);}
            public int numRows(){return matrix.numRows();}
            public int numCols(){return matrix.numCols();}
        };
    }
    @Override public CSolver.SolverBackend type(){return CSolver.SolverBackend.JAVA;}
    @Override public void cleanup(){if(!closed){closed=true;try{engine.cleanup();}finally{ACTIVE.decrementAndGet();}}}
    @Override public void setPrecision(double a,double r,double m,double s){engine.setPrecision(a,r,m,s);}
    @Override public void warmUp(int ticks){engine.warmUp(ticks);}
    @Override public void jacobianAdd(int r,int c,double v){engine.jacobianAdd(r,c,v);}
    @Override public void rhsAdd(int r,double v){engine.rhsAdd(r,v);}
    @Override public void allocate(int size){engine.allocate(size);}
    @Override public void singleTick(){engine.singleTick();STEPS.incrementAndGet();}
    @Override public void hooksChanged(){engine.hooksChanged();}
    @Override public void zeroRHS(){engine.zeroRHS();}
    @Override public void zeroState(){engine.zeroState();}
    @Override public void jacobianPrepareForWrite(){engine.jacobianPrepareForWrite();}
    @Override public void finishJacobianWrite(){engine.finishJacobianWrite();}
    @Override public void rowExchange(boolean state){engine.rowExchange(state);}
    @Override public boolean rowExchange(){return engine.rowExchange();}
    @Override public IMatrixAccess stateVector(){return wrap(engine.stateVector());}
    @Override public boolean isConverged(){return engine.isConverged();}
}
