package io.github.jvfl2006.industrialelectrodynamics.physics;

/** Synchronous four-wire measurements; arithmetic apparent power sum, not
 * fundamental reactive power. Sequence from oriented AC voltage trajectory.
 * No assumption of balanced or sinusoidal loads for RMS or active power. */
public final class ThreePhaseDiagnostics {
    public record Reading(double a,double b,double c,double ab,double bc,double ca,
                          double neutral,double watts,double va,double pf,double unbalance,
                          String sequence,boolean phaseLoss,PhasePhasors.Reading phasors,double[] traceA,double[] traceB,double[] traceC){}
    private double elapsed,a2,b2,c2,ab2,bc2,ca2,ia2,ib2,ic2,n2,p;
    private double lastX,lastY,area,absArea;
    private boolean previous;
    private static final int PHASOR_SAMPLES=8192,DISPLAY_SAMPLES=128;
    private final double[][] ring=new double[3][PHASOR_SAMPLES];
    private int cursor,count;private double traceDt;
    public Reading add(double a,double b,double c,double ia,double ib,double ic,double in,double dt){
        if(!Double.isFinite(a)||!Double.isFinite(b)||!Double.isFinite(c)
            ||!Double.isFinite(ia)||!Double.isFinite(ib)||!Double.isFinite(ic)||!Double.isFinite(in)
            ||!Double.isFinite(dt)||dt<=0){reset();return null;}
        if(traceDt>0&&Math.abs(dt-traceDt)>Math.max(1e-12,traceDt*1e-6))cursor=count=0;
        traceDt=dt;
        double ab=a-b,bc=b-c,ca=c-a;
        a2+=a*a*dt;b2+=b*b*dt;c2+=c*c*dt;ab2+=ab*ab*dt;bc2+=bc*bc*dt;ca2+=ca*ca*dt;
        ia2+=ia*ia*dt;ib2+=ib*ib*dt;ic2+=ic*ic*dt;n2+=in*in*dt;p+=(a*ia+b*ib+c*ic)*dt;
        double x=(2*a-b-c)/3,y=(b-c)/Math.sqrt(3);
        if(previous){double cross=lastX*y-lastY*x;area+=cross;absArea+=Math.abs(cross);}
        previous=true;lastX=x;lastY=y;
        ring[0][cursor]=a;ring[1][cursor]=b;ring[2][cursor]=c;cursor=(cursor+1)%PHASOR_SAMPLES;count=Math.min(count+1,PHASOR_SAMPLES);
        if(!Double.isFinite(a2)||!Double.isFinite(b2)||!Double.isFinite(c2)||!Double.isFinite(ab2)
           ||!Double.isFinite(bc2)||!Double.isFinite(ca2)||!Double.isFinite(ia2)||!Double.isFinite(ib2)
           ||!Double.isFinite(ic2)||!Double.isFinite(n2)||!Double.isFinite(p)||!Double.isFinite(area)||!Double.isFinite(absArea))
            throw new ArithmeticException("nonfinite three-phase statistics");
        elapsed+=dt;if(elapsed<1-1e-9)return null;
        double ar=Math.sqrt(a2/elapsed),br=Math.sqrt(b2/elapsed),cr=Math.sqrt(c2/elapsed);
        double abr=Math.sqrt(ab2/elapsed),bcr=Math.sqrt(bc2/elapsed),car=Math.sqrt(ca2/elapsed);
        double max=Math.max(ar,Math.max(br,cr)),min=Math.min(ar,Math.min(br,cr));
        double mean=(abr+bcr+car)/3;
        double unbalance=mean>=.01?100*Math.max(Math.abs(abr-mean),Math.max(Math.abs(bcr-mean),Math.abs(car-mean)))/mean:0;
        boolean loss=max>=1&&(min<.3*max||Math.min(abr,Math.min(bcr,car))<.3*Math.max(abr,Math.max(bcr,car)));
        String seq=mean<1||loss||absArea<1e-6||Math.abs(area)<.7*absArea?"UNKNOWN":area>0?"ABC":"ACB";
        double watts=p/elapsed,va=(ar*Math.sqrt(ia2/elapsed)+br*Math.sqrt(ib2/elapsed)+cr*Math.sqrt(ic2/elapsed));
        double[] ta=trace(0,DISPLAY_SAMPLES),tb=trace(1,DISPLAY_SAMPLES),tc=trace(2,DISPLAY_SAMPLES);
        var phasors=PhasePhasors.estimate(trace(0,PHASOR_SAMPLES),trace(1,PHASOR_SAMPLES),trace(2,PHASOR_SAMPLES),dt);
        var result=new Reading(ar,br,cr,abr,bcr,car,Math.sqrt(n2/elapsed),watts,va,
            va>1e-9?Math.max(-1,Math.min(1,watts/va)):0,unbalance,seq,loss,phasors,ta,tb,tc);
        elapsed=a2=b2=c2=ab2=bc2=ca2=ia2=ib2=ic2=n2=p=area=absArea=0;previous=false;
        return result;
    }
    public void reset(){elapsed=a2=b2=c2=ab2=bc2=ca2=ia2=ib2=ic2=n2=p=area=absArea=traceDt=0;previous=false;cursor=count=0;}
    private double[] trace(int phase,int limit){
        int n=Math.min(count,limit);double[] out=new double[n];
        for(int j=0;j<n;j++)out[j]=ring[phase][(cursor-n+j+PHASOR_SAMPLES)%PHASOR_SAMPLES];
        return out;
    }
}
