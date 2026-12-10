package io.github.jvfl2006.industrialelectrodynamics;

// Embedded backend port of TrapezoidalReactiveWire; physics and callbacks unchanged.

import io.github.jvfl2006.industrialelectrodynamics.physics.ReactiveCompanion;
import io.github.jvfl2006.industrialelectrodynamics.physics.ReactiveCompanion.Kind;
import io.github.jvfl2006.industrialelectrodynamics.physics.ReactiveCompanion.State;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.AbstractElectricWire;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IElectricNode;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.ITimeAwareWire;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IOuterHook;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IResidualAdder;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IStaticResidual;

/** Adapter of our own Norton companion equations to the Power Grid 0.6.2 MNA API. */
public class EmbeddedTrapezoidalReactiveWire extends AbstractElectricWire implements ITimeAwareWire, IStaticResidual, IOuterHook {
    private final Kind kind;
    private double value, resistance, historyCurrent;
    private State previous;
    private final io.github.jvfl2006.industrialelectrodynamics.physics.RingingGuard guard;
    private boolean backwardEuler;
    public EmbeddedTrapezoidalReactiveWire(Kind kind, double value, double resistance, State initial, IElectricNode a, IElectricNode b) {
        this(kind,value,resistance,initial,a,b,false);
    }
    protected EmbeddedTrapezoidalReactiveWire(Kind kind,double value,double resistance,State initial,IElectricNode a,IElectricNode b,boolean dampRinging){
        super(a,b);
        this.guard=dampRinging&&kind==Kind.INDUCTOR?new io.github.jvfl2006.industrialelectrodynamics.physics.RingingGuard():null;
        this.kind=kind; this.value=value; this.resistance=resistance; this.previous=ReactiveCompanion.initialState(initial);
    }
    // A charged passive branch can supply energy to an otherwise unpowered network.
    // This flag also prevents graph leaf pruning of its history source.
    @Override public boolean isSource() { return true; }
    @Override public double conductance() {
        return backwardEuler?io.github.jvfl2006.industrialelectrodynamics.physics.RingingGuard.inductorConductance(value,resistance,getDeltaTime()):ReactiveCompanion.conductance(kind,value,resistance,getDeltaTime());
    }
    @Override public void preSolve(){
        if(guard==null)return;
        boolean next=guard.damping();
        if(next==backwardEuler)return;
        double old=conductance();backwardEuler=next;
        if(network!=null)network.updateConductanceExactly(this,conductance()-old);
    }
    public final State history() { return previous; }
    protected final double seriesResistance() { return resistance; }
    protected final void updateSeriesResistance(double next) {
        if(!Double.isFinite(next)||next<=0)throw new ArithmeticException("invalid virtual series resistance");
        if(next==resistance)return;
        double old=conductance();
        // The stored voltage is across L or C alone. A temperature-driven
        // change of the separate series R leaves both history variables intact.
        resistance=next;
        if(network!=null)network.updateConductanceExactly(this,conductance()-old);
    }
    /** Restore saved state before the next RHS assembly, without reusing a stale Norton source. */
    public final void restoreHistory(State state) {
        previous=ReactiveCompanion.initialState(state);
        historyCurrent=0;
        if(network!=null)network.warmUp(1);
    }
    public final void configureBranch(double nextValue,double nextResistance) {
        if(value==nextValue){
            if(resistance!=nextResistance){
                if(!Double.isFinite(nextResistance)||nextResistance<0)throw new ArithmeticException("invalid series resistance");
                double old=conductance();resistance=nextResistance;
                if(network!=null)network.updateConductanceExactly(this,conductance()-old);
            }
            return;
        }
        double old=conductance();
        value=nextValue; resistance=nextResistance;
        // Configuration is a lab operation, not a physical time-varying L or C.
        // Preserve the primary stored variable and clear its old derivative history.
        previous=kind==Kind.INDUCTOR?new State(0,previous.current()):new State(previous.voltage(),0);
        historyCurrent=0;
        if(network!=null){ network.updateConductanceExactly(this,conductance()-old); network.warmUp(1); }
    }
    private boolean active() {
        return network!=null && (node1==null||(!network.isLeaf(node1)&&node1.getIndex()>=0))
            && (node2==null||(!network.isLeaf(node2)&&node2.getIndex()>=0));
    }
    @Override public double current() {
        return active()?super.current()+historyCurrent:0;
    }
    @Override public void addStaticResidual(IResidualAdder rhs) {
        historyCurrent=backwardEuler?io.github.jvfl2006.industrialelectrodynamics.physics.RingingGuard.inductorHistory(value,resistance,getDeltaTime(),ReactiveCompanion.initialState(previous).current()):ReactiveCompanion.historyCurrent(kind,value,resistance,getDeltaTime(),ReactiveCompanion.initialState(previous));
        if(node1!=null)rhs.add(node1.getIndex(),-historyCurrent);
        if(node2!=null)rhs.add(node2.getIndex(),historyCurrent);
    }
    @Override public void postUpperSolve() {
        if(!active()||!isConverged()){onInvalid();return;}
        double v=potentialDifference(),i=current(),dt=getDeltaTime();
        State next=ReactiveCompanion.advance(v,i,resistance);
        if(!Double.isFinite(v)||!next.finite()||!Double.isFinite(dt)||dt<=0){onInvalid();throw new ArithmeticException("invalid virtual reactive history");}
        // Do not recompute the Norton source after committing the state: current()
        // remains the just-solved current until the next RHS is assembled.
        previous=next;
        if(guard!=null)guard.sample(next.voltage());
        onSolved(v,i,dt,next);
    }
    protected void onSolved(double v,double i,double dt,State state) {}
    protected void onInvalid() {}
    @Override public void flipNodes() {
        super.flipNodes();
        State h=ReactiveCompanion.initialState(previous);
        previous=new State(-h.voltage(),-h.current());
        historyCurrent=-historyCurrent;
    }
}
