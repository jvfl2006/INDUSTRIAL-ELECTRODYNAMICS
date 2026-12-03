package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class DM300SpectralTest {
    @Test void fundamentalPhaseAndReactivePower(){
        int n=4000;double[] v=new double[n],i=new double[n],dt=new double[n];double f=50,step=1d/20000;
        for(int k=0;k<n;k++){double a=2*Math.PI*f*k*step;v[k]=230*Math.sqrt(2)*Math.sin(a);i[k]=10*Math.sqrt(2)*Math.sin(a-Math.PI/6);dt[k]=step;}
        var r=DM300Spectral.analyze(v,i,dt,n,f,step,20,false);
        assertEquals(30,r.phaseDegrees(),1e-6);assertEquals(1150,r.fundamentalVar(),1e-6);assertEquals(0,r.thdPercent(),1e-6);
    }
    @Test void distortedVoltageAndDuty(){
        int n=4000;double[] v=new double[n],i=new double[n],dt=new double[n];double f=50,step=1d/20000;
        for(int k=0;k<n;k++){double a=2*Math.PI*f*k*step;v[k]=100*Math.sin(a)+10*Math.sin(3*a);dt[k]=step;}
        var r=DM300Spectral.analyze(v,i,dt,n,f,step,20,true);assertEquals(10,r.thdPercent(),1e-6);assertTrue(Double.isNaN(r.duty()));
        for(int k=0;k<n;k++)v[k]=k%400<100?24:0;
        r=DM300Spectral.analyze(v,i,dt,n,f,step,0,true);assertEquals(25,r.duty(),1e-6);
    }
    @Test void insufficientBandwidthIsUnavailable(){
        double[] x=new double[100];var r=DM300Spectral.analyze(x,x,x,x.length,60,.01,20,true);
        assertTrue(Double.isNaN(r.phaseDegrees()));assertEquals(0,r.harmonics());
    }
}
