package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
public final class LeviathanGovernor {
 public enum Mode{MANUAL,SPEED,STOP,TRIP}
 public record Settings(Mode mode,double targetRpm,double manualOpening,double kp,double ki,double rampPerSecond){
  public Settings{if(mode==null||!valid(targetRpm)||!valid(manualOpening)||manualOpening>1||!valid(kp)||!valid(ki)||!valid(rampPerSecond)||rampPerSecond<=0)throw new IllegalArgumentException("governor settings");}
 }
 public record State(double opening,double integral){
  public State{if(!valid(opening)||opening>1||!Double.isFinite(integral)||Math.abs(integral)>1)throw new IllegalArgumentException("governor state");}
 }
 private static boolean valid(double v){return Double.isFinite(v)&&v>=0;}
 private static double clamp(double x,double lo,double hi){return Math.max(lo,Math.min(hi,x));}
 public static State step(Settings s,State old,double rpm,double dt){
  if(!valid(rpm)||!valid(dt)||dt<=0||dt>1)throw new IllegalArgumentException("tick");
  if(s.mode()==Mode.TRIP)return new State(0,0);
  double integral=0,target=0;
  if(s.mode()==Mode.MANUAL)target=s.manualOpening();
  if(s.mode()==Mode.SPEED&&s.targetRpm()>0){
   double error=clamp((s.targetRpm()-rpm)/s.targetRpm(),-1,1);
   double candidate=clamp(old.integral()+s.ki()*error*dt,-1,1);
   double proposed=s.kp()*error+candidate;
   integral=(proposed>1&&error>0||proposed<0&&error<0)?old.integral():candidate;
   target=clamp(s.kp()*error+integral,0,1);
  }
  double delta=s.rampPerSecond()*dt;
  return new State(clamp(target,Math.max(0,old.opening()-delta),Math.min(1,old.opening()+delta)),integral);
 }
}
