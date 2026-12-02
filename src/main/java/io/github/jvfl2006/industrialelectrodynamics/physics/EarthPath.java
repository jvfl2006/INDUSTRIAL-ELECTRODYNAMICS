package io.github.jvfl2006.industrialelectrodynamics.physics;
import java.util.function.IntToDoubleFunction;
/** Bounded game terrain heuristic, never a real soil-resistance calculation. */
public final class EarthPath {
 private EarthPath(){}
 public static final int MAX_DEPTH=12;
 /** Each entry represents a contiguous conductive soil layer. A broad
  * layer at depth, or the actual world-bottom foundation, supports a return. */
 public static double quality(IntToDoubleFunction layer,java.util.function.IntPredicate foundation,java.util.function.IntPredicate broad){
  double q=1;int depth=0,wide=0;
  for(int n=0;n<MAX_DEPTH;n++){
   if(foundation.test(n)&&depth>=1)return q;
   double material=DischargeDynamics.clamp01(layer.applyAsDouble(n));
   if(material<=0)return 0;
   q=Math.min(q,material);depth++;if(broad.test(n))wide++;
   if(depth>=8&&wide>=3)return q;
  }
  return 0;
 }
}
