package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Visual compression only. Exact low counts, increasingly compact high counts;
 * no coupling or electrical parameters are changed by the renderer. */
public final class TeslaWindingVisual {
 private TeslaWindingVisual(){}
 public static int bands(int turns){
  int t=Math.max(0,Math.min(WindingGeometry.CAPACITY_PER_SECTION,turns));
  if(t<=6)return t;
  return Math.min(16,6+(int)Math.ceil(10*Math.log(t/6.0)/Math.log(400/6.0)));
 }
}
