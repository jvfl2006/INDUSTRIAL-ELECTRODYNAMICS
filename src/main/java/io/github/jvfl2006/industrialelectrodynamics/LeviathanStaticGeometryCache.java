package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import java.util.LinkedHashMap;

/** Render-thread cache. Translation, light, overlay and UV submission remain live.
 * No world/entity ownership; no unsafe memory or shader-format assumptions. */
final class LeviathanStaticGeometryCache {
 private static final long MAX_BYTES=48L*1024*1024;
 private record Key(float[] source,boolean shadow,int linearHash){}
 private record Prepared(Matrix4f linear,Matrix3f normal,float[] data){}
 private static final LinkedHashMap<Key,Prepared> CACHE=new LinkedHashMap<>(128,.75f,true);
 private static long bytes,hits,misses;
 private static boolean enabled=!Boolean.getBoolean("ied.leviathan.disableStaticCache");
 static boolean enabled(){return enabled;}
 static void benchmarkEnabled(boolean value){enabled=value;}
 static long hits(){return hits;}
 static long misses(){return misses;}
 static void clear(){CACHE.clear();bytes=0;}
 private static boolean sameLinear(Matrix4f a,Matrix4f b){
  return a.m00()==b.m00()&&a.m01()==b.m01()&&a.m02()==b.m02()
   &&a.m10()==b.m10()&&a.m11()==b.m11()&&a.m12()==b.m12()
   &&a.m20()==b.m20()&&a.m21()==b.m21()&&a.m22()==b.m22();
 }
 // Retain distinct rigid orientations instead of replacing the cache entry
 // every time differently oriented machines are rendered in the same frame.
 // Translation remains excluded; exact matrices still verify hash collisions.
 private static int linearHash(Matrix4f m,Matrix3f n){
  int h=1;
  h=31*h+Float.floatToIntBits(m.m00());h=31*h+Float.floatToIntBits(m.m01());h=31*h+Float.floatToIntBits(m.m02());
  h=31*h+Float.floatToIntBits(m.m10());h=31*h+Float.floatToIntBits(m.m11());h=31*h+Float.floatToIntBits(m.m12());
  h=31*h+Float.floatToIntBits(m.m20());h=31*h+Float.floatToIntBits(m.m21());h=31*h+Float.floatToIntBits(m.m22());
  return 31*h+n.hashCode();
 }
 static float[] prepare(float[] source,PoseStack.Pose pose,boolean shadow){
  var matrix=pose.pose();var normal=pose.normal();var key=new Key(source,shadow,linearHash(matrix,normal));
  var prior=CACHE.get(key);
  if(prior!=null&&sameLinear(prior.linear(),matrix)&&prior.normal().equals(normal)){hits++;return prior.data();}
  misses++;
  long cost=4L*source.length;if(cost>MAX_BYTES)return null;
  if(prior!=null){CACHE.remove(key);bytes-=4L*prior.data().length;}
  while(!CACHE.isEmpty()&&bytes+cost>MAX_BYTES){var it=CACHE.entrySet().iterator();var e=it.next();bytes-=4L*e.getValue().data().length;it.remove();}
  float[] data=new float[source.length];
  for(int i=0;i<source.length;i+=15){
   for(int j=0;j<12;j+=3){
    int k=i+j;float x=source[k],y=source[k+1],z=source[k+2];
    data[k]=matrix.m00()*x+matrix.m10()*y+matrix.m20()*z;
    data[k+1]=matrix.m01()*x+matrix.m11()*y+matrix.m21()*z;
    data[k+2]=matrix.m02()*x+matrix.m12()*y+matrix.m22()*z;
   }
   float x=source[i+12],y=source[i+13],z=source[i+14];
   data[i+12]=normal.m00()*x+normal.m10()*y+normal.m20()*z;
   data[i+13]=normal.m01()*x+normal.m11()*y+normal.m21()*z;
   data[i+14]=normal.m02()*x+normal.m12()*y+normal.m22()*z;
  }
  CACHE.put(key,new Prepared(new Matrix4f(matrix),new Matrix3f(normal),data));bytes+=cost;
  return data;
 }
}
