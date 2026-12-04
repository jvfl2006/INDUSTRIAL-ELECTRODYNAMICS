package io.github.jvfl2006.industrialelectrodynamics;
final class PersistentStateArrays{
    private PersistentStateArrays(){}
    static long[] encode(double[] a){long[] r=new long[a.length];for(int i=0;i<a.length;i++)r[i]=Double.doubleToLongBits(a[i]);return r;}
    static double[] decode(long[] a){double[] r=new double[a.length];for(int i=0;i<a.length;i++)r[i]=Double.longBitsToDouble(a[i]);return r;}
}
