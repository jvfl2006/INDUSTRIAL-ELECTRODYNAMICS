package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class GridFrequencyTest {
 @Test void tinyVoltageDropUsesCurrent(){var s=new SignalSampler(true);SignalSampler.Snapshot r=null;for(int n=0;n<1200;n++){double i=3*Math.sin(2*Math.PI*60*n/1200);var x=s.add(i*.0002,i,1.0/1200);if(x!=null)r=x;}assertNotNull(r);assertEquals(60,r.frequency(),.01);}
 @Test void dcAndIdleDiffer(){var dc=new SignalSampler(true);var off=new SignalSampler(true);SignalSampler.Snapshot d=null,o=null;for(int n=0;n<1000;n++){var a=dc.add(.001,3,.001);var b=off.add(0,0,.001);if(a!=null)d=a;if(b!=null)o=b;}assertNotNull(d);assertNotNull(o);assertEquals(0,d.frequency());assertTrue(Double.isNaN(o.frequency()));}
}
