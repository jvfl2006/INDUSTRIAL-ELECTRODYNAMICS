package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
import java.util.*;
/** Client-ready immutable readings, bounded server history and shared visual phase.
 * Rendering consumes this data; it never advances the physics. */
public final class LeviathanTelemetry {
 public record Sample(long tick,double rpm,double opening,double outputW,LeviathanSimulation.Status status){
  public Sample{
   if(tick<0||!Double.isFinite(rpm)||rpm<0||!Double.isFinite(opening)||opening<0||opening>1||!Double.isFinite(outputW)||outputW<0||status==null)throw new IllegalArgumentException("telemetry");
  }
 }
 private final int capacity,period;
 private final ArrayDeque<Sample> samples=new ArrayDeque<>();
 private long lastTick=-1;private double phase,previousPhase;
 public LeviathanTelemetry(int capacity,int period){
  if(capacity<1||capacity>72000||period<1)throw new IllegalArgumentException("history bounds");this.capacity=capacity;this.period=period;
 }
 public void record(long tick,LeviathanSimulation.Reading reading){
  if(tick<=lastTick)throw new IllegalArgumentException("nonmonotonic tick");
  var sample=new Sample(tick,reading.rpm(),reading.opening(),reading.deliveredJ()*20,reading.status());
  // Integrate only one simulated tick, not elapsed unloaded wall time.
  previousPhase=phase;phase=wrap(phase+sample.rpm()/1200.0);
  if(samples.isEmpty()||tick-samples.getLast().tick()>=period){
   samples.addLast(sample);while(samples.size()>capacity)samples.removeFirst();
  }
  lastTick=tick;
 }
 public double phaseTurns(){return phase;}
 public double previousPhaseTurns(){return previousPhase;}
 public List<Sample> history(){return List.copyOf(samples);}
 private static double wrap(double value){return value-Math.floor(value);}
}
