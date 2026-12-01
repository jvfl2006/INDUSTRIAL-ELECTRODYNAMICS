package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class PhasePhasorsTest {
    @Test void actualAmplitudeAngleAndDCOffset(){
        double[] a=new double[128],b=a.clone(),c=a.clone();
        for(int j=0;j<a.length;j++){
            double x=2*Math.PI*60*j/1280.0;
            a[j]=311.1269837*Math.sin(x)+20;
            b[j]=200*Math.sqrt(2)*Math.sin(x-2*Math.PI/3)-11;
            c[j]=180*Math.sqrt(2)*Math.sin(x+2*Math.PI/3);
        }
        var r=PhasePhasors.estimate(a,b,c,1.0/1280);assertNotNull(r);
        assertEquals(60,r.hz(),.1);assertEquals(220,r.a(),.5);assertEquals(200,r.b(),.5);
        assertEquals(180,r.c(),.5);assertEquals(-120,r.angleB(),.5);assertEquals(120,r.angleC(),.5);
        assertNull(PhasePhasors.estimate(new double[128],b,c,1.0/1280));
    }
}
