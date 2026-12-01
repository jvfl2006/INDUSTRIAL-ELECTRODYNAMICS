package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class RingingGuardTest {
 @Test void normal60HzNeverTriggers(){var g=new RingingGuard();for(int i=0;i<12800;i++){g.sample(48*Math.sqrt(2)*Math.sin(2*Math.PI*60*i/1280.0));assertFalse(g.damping());}}
 @Test void alternatingSamplesTriggerBriefDamping(){var g=new RingingGuard();for(int i=0;i<6;i++)g.sample(i%2==0?200:-200);assertTrue(g.damping());for(int i=0;i<8;i++){assertTrue(g.damping());g.sample(0);}assertFalse(g.damping());}
 @Test void backwardEulerRetainsCurrentAndDissipatesEnergy(){double l=.1,r=100,dt=1.0/1280,i0=2;double i=RingingGuard.inductorHistory(l,r,dt,i0);assertTrue(i>0&&i<i0);assertEquals(l*(i-i0)/dt,-r*i,1e-10);assertTrue(.5*l*i*i<.5*l*i0*i0);}
 @Test void tinyAlternationDoesNotReportFrequency(){var s=new SignalSampler();SignalSampler.Snapshot snap=null;for(int i=0;i<1280;i++)snap=s.add(i%2==0?.001:-.001,0,1.0/1280);assertNotNull(snap);assertTrue(Double.isNaN(snap.frequency()));}
}
