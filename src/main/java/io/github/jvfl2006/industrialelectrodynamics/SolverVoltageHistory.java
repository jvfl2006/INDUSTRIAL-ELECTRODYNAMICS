package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import org.patryk3211.powergrid.electricity.sim.ElectricalNetwork;
import org.patryk3211.powergrid.electricity.sim.node.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.VoltageWindow;
public final class SolverVoltageHistory {
 private static final int SAMPLES=64,MAX_NODES=4096;
 private static final Map<ElectricalNetwork,Sweep> sweeps=new WeakHashMap<>();
 private static final Map<IElectricNode,Trace> traces=new WeakHashMap<>();
 private static final class Sweep {Object token=new Object();int step,count,stride=1;}
 private static final class Trace {Object token;int count;final double[] values=new double[SAMPLES];}
 private SolverVoltageHistory(){}
 public static synchronized void begin(ElectricalNetwork n,int steps){var s=sweeps.computeIfAbsent(n,k->new Sweep());s.token=new Object();s.step=s.count=0;s.stride=Math.max(1,(steps+SAMPLES-1)/SAMPLES);}
 public static synchronized void sample(ElectricalNetwork n){
  var s=sweeps.get(n);if(s==null||s.count>=SAMPLES||s.step++%s.stride!=0||!n.isConverged())return;
  int seen=0;for(var x:n.getNodes())if(x instanceof OwnedFloatingNode v){if(++seen>MAX_NODES)break;capture(v,s);}
  for(var x:n.getLeafs())if(x instanceof OwnedFloatingNode v){if(++seen>MAX_NODES)break;capture(v,s);}s.count++;
 }
 private static void capture(IElectricNode v,Sweep s){var t=traces.computeIfAbsent(v,k->new Trace());if(t.token!=s.token){t.token=s.token;t.count=0;}t.values[s.count]=v.getVoltage();t.count=s.count+1;}
 public static synchronized double peak(IElectricNode a,IElectricNode b){
  double instant=a.getVoltage()-(b==null?0:b.getVoltage());var s=sweeps.get(a.getNetwork());var x=traces.get(a);var y=b==null?null:traces.get(b);
  if(s==null||x==null||x.token!=s.token||b!=null&&(a.getNetwork()!=b.getNetwork()||y==null||y.token!=s.token))return instant;
  double v=VoltageWindow.peak(x.values,y==null?null:y.values,y==null?x.count:Math.min(x.count,y.count));return Math.abs(v)>Math.abs(instant)?v:instant;
 }
}
