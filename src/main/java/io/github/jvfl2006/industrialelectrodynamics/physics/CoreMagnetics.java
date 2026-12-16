package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Piecewise-linear anhysteretic magnetic curve, calibrated for the block game.
 * Flux linkage is volt-second, current is ampere; energy is integral i d(lambda).
 * No real steel grade or hysteresis fit is implied.
 */
public record CoreMagnetics(double inductance,double knee,double saturatedInductance){
 private static final double PATH_PER_CELL=.12,AREA_PER_LANE=.004;
 public static final double BLOCK_METERS=1.0, METRIC_AREA_PER_LANE=.25;
 public static final double SATURATION_TESLA=1.45;
 private static final double IRON_DENSITY=7870,IRON_SPECIFIC_HEAT=450;
 public CoreMagnetics{
  if(!Double.isFinite(inductance)||!Double.isFinite(knee)||!Double.isFinite(saturatedInductance)||inductance<=0||knee<=0||saturatedInductance<=0||saturatedInductance>inductance)throw new IllegalArgumentException();
 }
 public double current(double flux){
  double a=Math.abs(flux);double i=a<=knee?a/inductance:knee/inductance+(a-knee)/saturatedInductance;
  return Math.copySign(i,flux);
 }
 public double incremental(double flux){return Math.abs(flux)<knee?inductance:saturatedInductance;}
 public double energy(double flux){double x=Math.abs(flux);if(x<=knee)return x*x/(2*inductance);double d=x-knee;return knee*knee/(2*inductance)+knee/inductance*d+d*d/(2*saturatedInductance);}
 /** Implicit piecewise-linear magnetic companion. The knee is evaluated at the
  * candidate end-state, rather than frozen at the previous flux.
  * q=lambda_n+h*R*i(lambda_n), h=theta*dt. Each segment is solved analytically.
  * The current linearization is exactly consistent with the candidate flux.
  */
 public record Companion(double flux,double current,double conductance,double intercept,double inductance){}
 /** Owned per branch; updated only after the entire calculation validates. */
 public static final class CompanionWorkspace {
  private double flux,current,conductance,intercept,inductance;
  public double flux(){return flux;}
  public double current(){return current;}
  public double conductance(){return conductance;}
  public double intercept(){return intercept;}
  public double inductance(){return inductance;}
 }
 public Companion companion(double previousFlux,double previousVoltage,double terminalVoltage,double dt,double theta,double resistance){
  var out=new CompanionWorkspace();
  companionInto(previousFlux,previousVoltage,terminalVoltage,dt,theta,resistance,out);
  return new Companion(out.flux,out.current,out.conductance,out.intercept,out.inductance);
 }
 public void companionInto(double previousFlux,double previousVoltage,double terminalVoltage,double dt,double theta,double resistance,CompanionWorkspace out){
  if(!Double.isFinite(previousFlux)||!Double.isFinite(previousVoltage)||!Double.isFinite(terminalVoltage)
     ||!Double.isFinite(dt)||dt<=0||!Double.isFinite(theta)||theta<.5||theta>1
     ||!Double.isFinite(resistance)||resistance<0)throw new ArithmeticException("invalid magnetic companion input");
  double h=theta*dt,base=previousFlux+dt*(1-theta)*previousVoltage;
  double q=base+h*terminalVoltage,limit=knee*(1+h*resistance/inductance);
  boolean saturated=Math.abs(q)>limit;
  double l=saturated?saturatedInductance:inductance;
  double denominator=l+h*resistance;
  double next=saturated?Math.copySign(knee+(Math.abs(q)-limit)*l/denominator,q):q*l/denominator;
  double offset=saturated?Math.copySign(knee*(1-l/inductance),q):0;
  double g=h/denominator,intercept=(base-offset)/denominator;
  double i=current(next);
  if(!Double.isFinite(next)||!Double.isFinite(i)||!Double.isFinite(g)||!Double.isFinite(intercept)||!Double.isFinite(energy(next)))
   throw new ArithmeticException("nonfinite implicit magnetic companion");
  out.flux=next;out.current=i;out.conductance=g;out.intercept=intercept;out.inductance=l;
 }
 public static final int MAX_SEGMENTS=384,MAX_LANES=64,MAX_VOLUME_CELLS=2048;
 public static CoreMagnetics forCore(int turns,int segments){
  return forCore(turns,segments,segments,1);
 }
 public static CoreMagnetics forCore(int turns,int segments,double effectiveSegments,int minimumLanes){
  return forCore(turns,segments,effectiveSegments,minimumLanes,false);
 }
 public static CoreMagnetics forCore(int turns,int segments,double effectiveSegments,int minimumLanes,boolean metric){
  if(turns<=0||segments<1||segments>MAX_SEGMENTS||minimumLanes<1||minimumLanes>MAX_LANES
     ||!Double.isFinite(effectiveSegments)||effectiveSegments<segments/(double)MAX_LANES-1e-9
     ||effectiveSegments>segments/(double)minimumLanes+1e-9)throw new IllegalArgumentException("invalid core geometry");
  return normalizedPath(turns,effectiveSegments,minimumLanes,metric);
 }
 public static CoreMagnetics forEquivalentPath(int turns,double reluctanceLength,double fluxAreaLanes){
  return forEquivalentPath(turns,reluctanceLength,fluxAreaLanes,false);
 }
 public static CoreMagnetics forEquivalentPath(int turns,double reluctanceLength,double fluxAreaLanes,boolean metric){
  if(turns<=0||!Double.isFinite(reluctanceLength)||reluctanceLength<1.0/MAX_LANES||reluctanceLength>MAX_SEGMENTS
     ||!Double.isFinite(fluxAreaLanes)||fluxAreaLanes<1||fluxAreaLanes>MAX_LANES)throw new IllegalArgumentException("invalid equivalent core geometry");
  return normalizedPath(turns,reluctanceLength,fluxAreaLanes,metric);
 }
 private static CoreMagnetics normalizedPath(int turns,double reluctanceLength,double fluxAreaLanes,boolean metric){
  double area=metric?METRIC_AREA_PER_LANE:AREA_PER_LANE;
  double path=metric?BLOCK_METERS:PATH_PER_CELL;
  double l=4*Math.PI*1e-7*1200*area/(path*reluctanceLength)*turns*turns;
  return new CoreMagnetics(l,turns*area*fluxAreaLanes*SATURATION_TESLA,l*.035);
 }
 /** Heat capacity from the same calibrated Minecraft geometry as the core equation. */
 public static double thermalCapacity(int magneticCells){return thermalCapacity(magneticCells,false);}
 public static double thermalCapacity(int magneticCells,boolean metric){
  return thermalCapacity(magneticCells,metric,0);
 }
 public static double thermalCapacity(int magneticCells,boolean metric,int solidCoreCells){
  if(magneticCells<1||magneticCells>MAX_VOLUME_CELLS||solidCoreCells<0||solidCoreCells>magneticCells||!metric&&solidCoreCells!=0)throw new IllegalArgumentException("invalid magnetic volume");
  return (magneticCells+3.0*solidCoreCells)*(metric?METRIC_AREA_PER_LANE:AREA_PER_LANE)*(metric?BLOCK_METERS:PATH_PER_CELL)*IRON_DENSITY*IRON_SPECIFIC_HEAT;
 }
}
