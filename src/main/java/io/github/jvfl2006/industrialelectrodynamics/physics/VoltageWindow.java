package io.github.jvfl2006.industrialelectrodynamics.physics;
public final class VoltageWindow {
 private VoltageWindow(){}
 public static double peak(double[] a,double[] b,int count){double best=0;for(int i=0;i<Math.min(count,a.length);i++){if(b!=null&&i>=b.length)break;double v=a[i]-(b==null?0:b[i]);if(Double.isFinite(v)&&Math.abs(v)>Math.abs(best))best=v;}return best;}
}
