package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class TeslaWindingVisualTest {
 @Test void exactLowCountsAndMonotonicCompression(){
  for(int n=0;n<=6;n++)assertEquals(n,TeslaWindingVisual.bands(n));
  int prev=0;for(int n=0;n<=400;n++){int v=TeslaWindingVisual.bands(n);assertTrue(v>=prev&&v<=16);prev=v;}
  assertEquals(16,TeslaWindingVisual.bands(400));
 }
 @Test void sharedDistributionChangesAppearance(){
  var a=new TeslaDesign(2,5,50,200,1);var b=new TeslaDesign(2,5,300,800,1);
  assertTrue(TeslaWindingVisual.bands(b.primarySectionTurns(0))>TeslaWindingVisual.bands(a.primarySectionTurns(0)));
  assertTrue(TeslaWindingVisual.bands(b.secondarySectionTurns(0))>TeslaWindingVisual.bands(a.secondarySectionTurns(0)));
  assertEquals(a.ratingW(),b.ratingW());
 }
}
