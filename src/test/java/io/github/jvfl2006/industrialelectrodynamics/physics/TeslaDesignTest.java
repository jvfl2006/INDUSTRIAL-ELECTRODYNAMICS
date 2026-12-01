package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class TeslaDesignTest {
 @Test void modularSizeChangesPowerNotConfiguredTurns(){
  var a=new TeslaDesign(1,2,50,200,1);var b=new TeslaDesign(2,8,50,200,1);
  assertTrue(b.ratingW()>a.ratingW());assertTrue(b.capacityJ()>a.capacityJ());
  assertEquals(a.ratio(),b.ratio());assertEquals(a.tuning(),b.tuning());assertEquals(a.primaryTurns(),b.primaryTurns());assertEquals(a.secondaryTurns(),b.secondaryTurns());
  assertEquals(3,a.width());assertEquals(5,b.width());assertEquals(10,b.height());
 }
 @Test void windingDistributionUsesSharedGeometry(){
  var a=new TeslaDesign(1,3,51,203,1);int p=0,s=0;
  for(int i=0;i<a.primarySections();i++)p+=a.primarySectionTurns(i);
  for(int i=0;i<a.secondarySections();i++)s+=a.secondarySectionTurns(i);
  assertEquals(51,p);assertEquals(203,s);assertThrows(IllegalArgumentException.class,()->new TeslaDesign(1,1,50,401,1));
 }
 @Test void tuningAndPowerIndependent(){var a=new TeslaDesign(1,2,50,200,1);var b=new TeslaDesign(1,2,50,300,1);
  assertEquals(a.ratingW(),b.ratingW());assertNotEquals(a.tuning(),b.tuning());assertEquals(a.ratingW()*.5,a.config(.5).inputLimitW());
 }
}
