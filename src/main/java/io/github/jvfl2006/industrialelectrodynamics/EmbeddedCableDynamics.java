package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.CableLinePhysics;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import net.minecraft.nbt.CompoundTag;
/** One passive RL series branch and two capacitive earth shunts. Backward Euler
 * prevents unresolved high-frequency ringing; numerical dissipation is logged
 * separately from physical conductor I²R losses. */
final class EmbeddedCableDynamics {
    record State(double current,double va,double vb,double seriesNumerical,double aNumerical,double bNumerical){
        static final State ZERO=new State(0,0,0,0,0,0);
        State{for(double d:new double[]{current,va,vb,seriesNumerical,aNumerical,bNumerical})if(!Double.isFinite(d))throw new IllegalArgumentException("invalid cable history");
            if(seriesNumerical<0||aNumerical<0||bNumerical<0)throw new IllegalArgumentException("negative numerical loss");}
        CompoundTag save(){var n=new CompoundTag();n.putDouble("i",current);n.putDouble("va",va);n.putDouble("vb",vb);n.putDouble("nl",seriesNumerical);n.putDouble("na",aNumerical);n.putDouble("nb",bNumerical);return n;}
        static State load(CompoundTag n){for(String k:new String[]{"i","va","vb","nl","na","nb"})if(!n.contains(k,99))throw new IllegalArgumentException("incomplete cable history");return new State(n.getDouble("i"),n.getDouble("va"),n.getDouble("vb"),n.getDouble("nl"),n.getDouble("na"),n.getDouble("nb"));}
    }
    final CableLinePhysics parameters;
    final Series series;
    private final Shunt a,b;
    EmbeddedCableDynamics(CableLinePhysics p,double r,IElectricNode from,IElectricNode to,State state){
        parameters=p;series=new Series(r,p.inductanceH(),from,to,state.current(),state.seriesNumerical());
        a=new Shunt(p.capacitanceF()/2,from,state.va(),state.aNumerical());b=new Shunt(p.capacitanceF()/2,to,state.vb(),state.bNumerical());
    }
    void bind(ElectricalNetwork n){n.addWire(series);n.addWire(a);n.addWire(b);}
    State state(){return new State(series.orientedHistory(),a.orientedHistory(),b.orientedHistory(),series.numerical,a.numerical,b.numerical);}
    void restore(State s){series.restore(s.current(),s.seriesNumerical());a.restore(s.va(),s.aNumerical());b.restore(s.vb(),s.bNumerical());}
    double energy(){var s=state();return parameters.energy(s.current(),s.va(),s.vb());}
    String diagnostic(){var s=state();return " L_H="+parameters.inductanceH()+" C_F="+parameters.capacitanceF()+" reactive_J="+energy()+" numerical_J="+(s.seriesNumerical()+s.aNumerical()+s.bNumerical())+" shuntA_A="+a.current()+" shuntB_A="+b.current();}
    static final class Series extends ElectricWire implements ITimeAwareWire,IStaticResidual,IOuterHook{
        private final double l;
        private final IElectricNode from;
        private double previous,history,numerical;
        Series(double r,double l,IElectricNode from,IElectricNode to,double current,double numerical){super(r,from,to);this.l=l;this.from=from;this.previous=current;this.numerical=numerical;}
        @Override public boolean isSource(){return true;}
        @Override public double conductance(){return 1/(resistance+l/getDeltaTime());}
        @Override public void setResistance(double r){if(!Double.isFinite(r)||r<=0)throw new IllegalArgumentException("invalid cable R");double old=conductance();resistance=r;if(network!=null)network.updateConductanceExactly(this,conductance()-old);}
        @Override public void addStaticResidual(IResidualAdder rhs){history=conductance()*l/getDeltaTime()*previous;if(node1.getIndex()>=0)rhs.add(node1.getIndex(),-history);if(node2.getIndex()>=0)rhs.add(node2.getIndex(),history);}
        @Override public double current(){return network==null?0:super.current()+history;}
        @Override public void postUpperSolve(){if(!isConverged())return;double i=current(),di=i-previous;double loss=.5*l*di*di;if(!Double.isFinite(i)||!Double.isFinite(numerical+loss))throw new ArithmeticException("invalid cable inductance history");numerical+=loss;previous=i;}
        double orientedHistory(){return node1==from?previous:-previous;}
        void restore(double i,double num){previous=node1==from?i:-i;numerical=num;history=0;}
        @Override public void flipNodes(){super.flipNodes();previous=-previous;history=-history;}
    }
    private static final class Shunt extends AbstractElectricWire implements ITimeAwareWire,IStaticResidual,IOuterHook{
        private final double c;
        private final IElectricNode from;
        private double previous,history,numerical;
        Shunt(double c,IElectricNode from,double v,double numerical){super(from,null);this.c=c;this.from=from;previous=v;this.numerical=numerical;}
        @Override public boolean isSource(){return true;}
        @Override public double conductance(){return c/getDeltaTime();}
        @Override public void addStaticResidual(IResidualAdder rhs){history=-conductance()*previous;if(node1!=null&&node1.getIndex()>=0)rhs.add(node1.getIndex(),-history);if(node2!=null&&node2.getIndex()>=0)rhs.add(node2.getIndex(),history);}
        @Override public double current(){return network==null?0:super.current()+history;}
        @Override public void postUpperSolve(){if(!isConverged())return;double v=potentialDifference(),dv=v-previous;double loss=.5*c*dv*dv;if(!Double.isFinite(v)||!Double.isFinite(numerical+loss))throw new ArithmeticException("invalid cable capacitance history");numerical+=loss;previous=v;}
        double orientedHistory(){return node1==from?previous:-previous;}
        void restore(double v,double num){previous=node1==from?v:-v;numerical=num;history=0;}
        @Override public void flipNodes(){super.flipNodes();previous=-previous;history=-history;}
    }
}
