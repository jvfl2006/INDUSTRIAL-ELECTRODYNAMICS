package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
/** Game-tick allowance; no accumulated steam or energy. */
public final class LeviathanAdmission {
 private double carry; private SteamGrade last,lastTarget;
 public int allowance(SteamGrade grade,double opening,double maxMbPerTick){
  return allowance(grade,grade==null?null:grade.next(),opening,maxMbPerTick);
 }
 public int allowance(SteamGrade grade,SteamGrade target,double opening,double maxMbPerTick){
  if(!Double.isFinite(opening)||opening<0||opening>1||!Double.isFinite(maxMbPerTick)||maxMbPerTick<0||maxMbPerTick>Integer.MAX_VALUE)throw new IllegalArgumentException("admission");
  if(last!=grade||lastTarget!=target){carry=0;last=grade;lastTarget=target;}
  if(grade==null||grade.batchTo(target)==0||opening==0){carry=0;return 0;}
  int batch=grade.batchTo(target);double quota=carry+opening*maxMbPerTick;
  long count=(long)Math.floor(quota/batch);
  int result=(int)Math.min(count,(long)Integer.MAX_VALUE/batch)*batch;
  carry=quota-count*batch;return result;
 }
 public void reset(){carry=0;last=null;lastTarget=null;}
 public double carry(){return carry;}
}
