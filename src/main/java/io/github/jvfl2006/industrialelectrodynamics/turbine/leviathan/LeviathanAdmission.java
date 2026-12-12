package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
/** Game-tick allowance; no accumulated steam or energy. */
public final class LeviathanAdmission {
 private double carry; private SteamGrade last;
 public int allowance(SteamGrade grade,double opening,double maxMbPerTick){
  if(!Double.isFinite(opening)||opening<0||opening>1||!Double.isFinite(maxMbPerTick)||maxMbPerTick<0||maxMbPerTick>Integer.MAX_VALUE)throw new IllegalArgumentException("admission");
  if(last!=grade){carry=0;last=grade;}
  if(grade==null||grade.next()==null||opening==0){carry=0;return 0;}
  int batch=grade.inputPerBatch();double quota=carry+opening*maxMbPerTick;
  long count=(long)Math.floor(quota/batch);
  int result=(int)Math.min(count,(long)Integer.MAX_VALUE/batch)*batch;
  carry=quota-count*batch;return result;
 }
 public void reset(){carry=0;last=null;}
 public double carry(){return carry;}
}
