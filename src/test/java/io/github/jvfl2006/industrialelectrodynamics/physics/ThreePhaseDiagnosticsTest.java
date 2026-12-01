package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ThreePhaseDiagnosticsTest {
    private ThreePhaseDiagnostics.Reading run(boolean reverse,boolean missing,boolean unbalanced){
        var m=new ThreePhaseDiagnostics();ThreePhaseDiagnostics.Reading r=null;
        for(int j=0;j<1280;j++){
            double x=2*Math.PI*60*j/1280,peak=220*Math.sqrt(2);
            double a=peak*Math.sin(x),b=missing?0:peak*Math.sin(x+(reverse?1:-1)*2*Math.PI/3),c=peak*Math.sin(x+(reverse?-1:1)*2*Math.PI/3);
            double ia=a/22,ib=b/(unbalanced?44:22),ic=c/22;
            r=m.add(a,b,c,ia,ib,ic,-ia-ib-ic,1.0/1280);
        }
        assertNotNull(r);return r;
    }
    @Test void balanced(){
        var r=run(false,false,false);
        assertEquals("ABC",r.sequence());assertEquals(220*Math.sqrt(3),r.ab(),1e-8);
        assertEquals(6600,r.watts(),1e-8);assertEquals(6600,r.va(),1e-8);
        assertEquals(1,r.pf(),1e-9);assertEquals(0,r.neutral(),1e-8);assertEquals(0,r.unbalance(),1e-8);
    }
    @Test void reverseAndAsymmetricLoad(){
        var r=run(true,false,true);
        assertEquals("ACB",r.sequence());assertEquals(5,r.neutral(),1e-8);
        assertEquals(5500,r.watts(),1e-8);assertFalse(r.phaseLoss());
    }
    @Test void missingPhase(){
        var r=run(false,true,false);
        assertTrue(r.phaseLoss());assertEquals("UNKNOWN",r.sequence());assertTrue(r.unbalance()>10);
    }
}
