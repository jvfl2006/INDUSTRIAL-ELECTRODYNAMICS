package io.github.jvfl2006.industrialelectrodynamics.physics;
public final class WindingGeometry {
 public static final int CAPACITY_PER_SECTION=400,MAX_TURNS=CoreMagnetics.MAX_SEGMENTS*CAPACITY_PER_SECTION;
 private WindingGeometry(){}
 public static int capacity(int sections){return Math.min(CoreMagnetics.MAX_SEGMENTS,Math.max(0,sections))*CAPACITY_PER_SECTION;}
 public static int sectionTurns(int total,int sections,int index){
   if(sections<1||index<0||index>=sections||total<0||total>capacity(sections))throw new IllegalArgumentException();
   return total/sections+(index<total%sections?1:0);
 }
 public static int bands(int turns){return Math.min(24,Math.max(3,3+(int)Math.round(21*Math.min(400,Math.max(0,turns))/400.0)));}
 public static double radius(int turns){return 4.9+2.1*Math.sqrt(Math.min(400,Math.max(0,turns))/400.0);}
}
