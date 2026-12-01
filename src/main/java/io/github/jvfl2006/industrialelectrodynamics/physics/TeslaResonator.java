package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Averaged game RF energy envelope. No carrier-frequency source in MNA.
 * Only converged input joules may enter the reservoir. */
public final class TeslaResonator {
 public record Settings(double capacityJ,double efficiency,double tuning,double bandwidth,double decaySeconds){
  public Settings{if(!Double.isFinite(capacityJ)||capacityJ<=0||capacityJ>1e9||!Double.isFinite(efficiency)||efficiency<=0||efficiency>1||!Double.isFinite(tuning)||tuning<.1||tuning>10||!Double.isFinite(bandwidth)||bandwidth<.01||bandwidth>1||!Double.isFinite(decaySeconds)||decaySeconds<.01||decaySeconds>100)throw new IllegalArgumentException("TESLA settings");}
 }
 public record Step(double storedJ,double dischargeJ,double lossJ,double amplitude,double tuningFactor){}
 public static double tuningFactor(Settings s){double x=(s.tuning()-1)/s.bandwidth();return 1/(1+x*x);}
 public static Step advance(Settings s,double storedJ,double actualInputJ,double requestedDischargeJ,double dt,boolean enabled){
  if(!Double.isFinite(storedJ)||storedJ<0||storedJ>s.capacityJ()||!Double.isFinite(actualInputJ)||actualInputJ<0||!Double.isFinite(requestedDischargeJ)||requestedDischargeJ<0||!Double.isFinite(dt)||dt<=0)throw new IllegalArgumentException("TESLA sample");
  double total=storedJ+actualInputJ;if(!Double.isFinite(total))throw new IllegalArgumentException("TESLA overflow");
  double tune=tuningFactor(s),accepted=enabled?actualInputJ*s.efficiency()*tune:0;
  double available=Math.min(s.capacityJ(),storedJ+accepted),retained=available*Math.exp(-dt/s.decaySeconds());
  double discharged=Math.min(retained,requestedDischargeJ),next=retained-discharged;
  return new Step(next,discharged,Math.max(0,total-next-discharged),Math.sqrt(next/s.capacityJ()),tune);
 }
}
