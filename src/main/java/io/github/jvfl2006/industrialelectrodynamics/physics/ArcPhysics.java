package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Passive game discharge channel. Not a real breakdown or safety model. */
public final class ArcPhysics {
 public record Gap(double rating,double length,boolean wet,boolean enclosed,double condition){
  public Gap {if(!Double.isFinite(rating)||rating<=0||!Double.isFinite(length)||length<0||!Double.isFinite(condition))throw new IllegalArgumentException("gap");condition=Math.max(.1,Math.min(1,condition));}
  public double inception(){return DischargeDynamics.airInception(length,wet,condition);}
 }
 public static boolean canStrike(double v,Gap g){return DischargeDynamics.canStrike(v,g.inception());}
 public static final class Channel {
  private double ion,age,quiet,previousI,energy,unsupported;private boolean active;
  public record Snapshot(double ion,double age,double quiet,double previousI,double energy,double unsupported,boolean active){
   public Snapshot{if(!Double.isFinite(ion)||ion<0||ion>1||!Double.isFinite(age)||age<0||!Double.isFinite(quiet)||quiet<0||!Double.isFinite(previousI)||!Double.isFinite(energy)||energy<0||!Double.isFinite(unsupported)||unsupported<0)throw new IllegalArgumentException("arc state");}
  }
  public Snapshot snapshot(){return new Snapshot(ion,age,quiet,previousI,energy,unsupported,active);}
  public void restore(Snapshot s){ion=s.ion();age=s.age();quiet=s.quiet();previousI=s.previousI();energy=s.energy();unsupported=s.unsupported();active=s.active();}
  public boolean active(){return active;}public double energy(){return energy;}
  public void strike(){if(!active){active=true;ion=Math.max(.18,ion);age=quiet=previousI=unsupported=0;}}
  public void clear(){active=false;ion=age=quiet=previousI=unsupported=0;}
  public double resistance(Gap g){if(!active)return GridProtection.OPEN_R;
   double base=(.12+.3*g.length())/(.02+ion*ion);
   double floor=age>0&&Math.abs(previousI)>=.05?DischargeDynamics.holdingVoltage(g.length(),g.wet(),ion,g.enclosed())/Math.abs(previousI):0;
   return Math.max(.02,Math.min(1e6,Math.max(base,floor)));}
  public double sample(double v,double i,double dt,Gap g){
   if(!Double.isFinite(v)||!Double.isFinite(i)||!Double.isFinite(dt)||dt<=0)return 0;
   double cooling=g.enclosed()?.008:.06;
   if(!active){ion=DischargeDynamics.cool(ion,dt,cooling);return 0;}
   double e=GridProtection.dissipated(v,i,dt);energy=Math.min(1e15,energy+e);age+=dt;
   boolean holding=DischargeDynamics.canHold(v,i,g.length(),g.wet(),ion,g.enclosed());
   unsupported=holding?0:unsupported+dt;
   double drive=DischargeDynamics.channelDrive(e,dt);
   ion=DischargeDynamics.ionize(ion,drive,dt,cooling);
   quiet=drive<.005?quiet+dt:0;
   boolean zero=previousI*i<0||Math.abs(i)<.05;
   if(age>.002&&(unsupported>=.008||zero||quiet>cooling*2||ion<.015||g.enclosed()&&age>.12)){active=false;quiet=0;ion=0;}
   previousI=i;return e;
  }
 }
}
