package io.github.jvfl2006.industrialelectrodynamics.physics;

/** Game-scale protection algorithms, not real-device certification curves.
 * All currents use the same signed line-to-load convention. */
public final class ProtectionLogic {
    private ProtectionLogic(){}
    public enum Mode { BREAKER, DIFFERENTIAL, VOLTAGE, THERMAL, PHASE }
    public enum Cause { NONE, SHORT_CIRCUIT, OVERLOAD, LEAKAGE, UNDERVOLTAGE, OVERVOLTAGE, PHASE_LOSS, PHASE_REVERSED, PHASE_UNBALANCE }
    public record Settings(double amps,double leakage,double nominal,double delay,double imbalance,boolean reverse){
        public Settings{
            if(!Double.isFinite(amps)||amps<1||amps>10000||!Double.isFinite(leakage)||leakage<.01||leakage>10||
               !Double.isFinite(nominal)||nominal<1||nominal>100000||!Double.isFinite(delay)||delay<.04||delay>10||
               !Double.isFinite(imbalance)||imbalance<2||imbalance>50)throw new IllegalArgumentException("Invalid game protection settings");
        }
        public static final Settings DEFAULT=new Settings(100,.03,220,.2,15,false);
    }
    public record Reading(double residual,double maxCurrent,double minVoltage,double maxVoltage,double unbalance,double heat,String sequence,Cause cause){}
    public static final class Monitor {
        private final Mode mode;
        private final int poles;
        private final double[] i2,v2,thermal;
        private double elapsed,residual2,badTime,lastX,lastY,area,absArea,ab2,bc2,ca2;
        private boolean prior;
        private Cause pending=Cause.NONE,latched=Cause.NONE;
        private Reading reading;
        public Monitor(Mode mode,int poles){
            if(poles<2||poles>4||mode==Mode.PHASE&&poles!=4)throw new IllegalArgumentException();
            this.mode=mode;this.poles=poles;i2=new double[poles];v2=new double[poles];thermal=new double[poles];
            reading=new Reading(0,0,0,0,0,0,"UNKNOWN",Cause.NONE);
        }
        public Cause cause(){return latched;}
        public Reading reading(){return reading;}
        public double heat(){double h=0;for(double x:thermal)h=Math.max(h,x);return h;}
        public double[] heatState(){return thermal.clone();}
        public void restore(double[] h,Cause c){for(int j=0;j<poles;j++)thermal[j]=j<h.length&&Double.isFinite(h[j])?Math.max(0,Math.min(100,h[j])):0;latched=c==null?Cause.NONE:c;clearWindow();}
        public double[] dynamicState(){
            double[] a=new double[3*poles+13];System.arraycopy(i2,0,a,0,poles);System.arraycopy(v2,0,a,poles,poles);System.arraycopy(thermal,0,a,2*poles,poles);
            double[] tail={elapsed,residual2,badTime,lastX,lastY,area,absArea,ab2,bc2,ca2,prior?1:0,pending.ordinal(),latched.ordinal()};System.arraycopy(tail,0,a,3*poles,tail.length);return a;
        }
        public void restoreDynamics(double[] a){
            if(a.length!=3*poles+13)return;for(double v:a)if(!Double.isFinite(v))return;int j=3*poles;int p=(int)a[j+11],l=(int)a[j+12];if(p<0||p>=Cause.values().length||l<0||l>=Cause.values().length)return;
            for(int k=0;k<poles;k++){i2[k]=Math.max(0,a[k]);v2[k]=Math.max(0,a[poles+k]);thermal[k]=Math.max(0,Math.min(100,a[2*poles+k]));}
            elapsed=Math.max(0,a[j]);residual2=Math.max(0,a[j+1]);badTime=Math.max(0,a[j+2]);lastX=a[j+3];lastY=a[j+4];area=a[j+5];absArea=Math.max(0,a[j+6]);ab2=Math.max(0,a[j+7]);bc2=Math.max(0,a[j+8]);ca2=Math.max(0,a[j+9]);prior=a[j+10]==1;pending=Cause.values()[p];latched=Cause.values()[l];
        }
        public boolean reset(){
            if((mode==Mode.BREAKER||mode==Mode.THERMAL)&&heat()>.85)return false;
            latched=Cause.NONE;clearWindow();return true;
        }
        public void clearWindow(){java.util.Arrays.fill(i2,0);java.util.Arrays.fill(v2,0);elapsed=residual2=area=absArea=ab2=bc2=ca2=badTime=0;prior=false;pending=Cause.NONE;}
        /** No solved current: cool the thermal memory, without inventing a measurement. */
        public void idle(double dt){
            if(!Double.isFinite(dt)||dt<=0)return;
            if(mode==Mode.BREAKER||mode==Mode.THERMAL){
                double decay=Math.exp(-dt/(mode==Mode.THERMAL?8:2));
                for(int j=0;j<poles;j++)thermal[j]*=decay;
            }
            clearWindow();
        }
        private void nextWindow(){java.util.Arrays.fill(i2,0);java.util.Arrays.fill(v2,0);elapsed=residual2=area=absArea=ab2=bc2=ca2=0;prior=false;}
        private Cause latch(Cause c){if(latched==Cause.NONE&&c!=Cause.NONE)latched=c;return latched;}
        public Cause sample(Settings s,double[] volts,double[] amps,double dt,boolean closed){
            if(volts.length!=poles||amps.length!=poles||!Double.isFinite(dt)||dt<=0){clearWindow();return latched;}
            for(int j=0;j<poles;j++)if(!Double.isFinite(volts[j])||!Double.isFinite(amps[j])){clearWindow();return latched;}
            double sum=0;int phases=mode==Mode.PHASE?3:mode==Mode.VOLTAGE?1:poles;
            for(int j=0;j<poles;j++){
                double i=amps[j],v=volts[j];sum+=i;i2[j]+=i*i*dt;v2[j]+=v*v*dt;
                if(mode==Mode.BREAKER||mode==Mode.THERMAL){
                    double x=closed?Math.min(100,Math.abs(i)/s.amps()):0;
                    double tau=mode==Mode.THERMAL?8:2;
                    thermal[j]=Math.max(0,Math.min(100,thermal[j]+(x*x-thermal[j])*(-Math.expm1(-dt/tau))));
                    if(closed&&mode==Mode.BREAKER&&x>=8*Math.sqrt(2))latch(Cause.SHORT_CIRCUIT);
                    if(closed&&thermal[j]>=1.44)latch(Cause.OVERLOAD);
                }
            }
            residual2+=sum*sum*dt;
            if(mode==Mode.PHASE){
                double a=volts[0],b=volts[1],c=volts[2];
                ab2+=(a-b)*(a-b)*dt;bc2+=(b-c)*(b-c)*dt;ca2+=(c-a)*(c-a)*dt;
                double x=(2*a-b-c)/3,y=(b-c)/Math.sqrt(3);
                if(prior){double cross=lastX*y-lastY*x;area+=cross;absArea+=Math.abs(cross);}
                prior=true;lastX=x;lastY=y;
            }
            elapsed+=dt;double window=mode==Mode.DIFFERENTIAL?.04:.2;
            if(elapsed+1e-10<window)return latched;
            double residual=Math.sqrt(residual2/elapsed),maxI=0,minV=Double.POSITIVE_INFINITY,maxV=0;
            for(int j=0;j<poles;j++){maxI=Math.max(maxI,Math.sqrt(i2[j]/elapsed));if(j<phases){double v=Math.sqrt(v2[j]/elapsed);minV=Math.min(minV,v);maxV=Math.max(maxV,v);}}
            double imbalance=0;String seq="UNKNOWN";Cause candidate=Cause.NONE;
            if(mode==Mode.DIFFERENTIAL&&residual>=s.leakage())candidate=Cause.LEAKAGE;
            if(mode==Mode.VOLTAGE){
                if(maxV>s.nominal()*1.15)candidate=Cause.OVERVOLTAGE;
                else if(minV<s.nominal()*.8)candidate=Cause.UNDERVOLTAGE;
            }
            if(mode==Mode.PHASE){
                double ab=Math.sqrt(ab2/elapsed),bc=Math.sqrt(bc2/elapsed),ca=Math.sqrt(ca2/elapsed),mean=(ab+bc+ca)/3;
                imbalance=mean>.01?100*Math.max(Math.abs(ab-mean),Math.max(Math.abs(bc-mean),Math.abs(ca-mean)))/mean:0;
                if(minV<s.nominal()*.3||Math.min(ab,Math.min(bc,ca))<s.nominal()*.3)candidate=Cause.PHASE_LOSS;
                else if(absArea>1e-6&&Math.abs(area)>=.7*absArea){
                    seq=area>0?"ABC":"ACB";
                    if(!seq.equals(s.reverse()?"ACB":"ABC"))candidate=Cause.PHASE_REVERSED;
                }
                if(candidate==Cause.NONE&&imbalance>s.imbalance())candidate=Cause.PHASE_UNBALANCE;
                if(candidate==Cause.NONE&&maxV>s.nominal()*1.15)candidate=Cause.OVERVOLTAGE;
                if(candidate==Cause.NONE&&minV<s.nominal()*.8)candidate=Cause.UNDERVOLTAGE;
            }
            if(closed&&candidate!=Cause.NONE){
                if(candidate!=pending){pending=candidate;badTime=0;}
                badTime+=elapsed;
                if(badTime+1e-9>=s.delay())latch(candidate);
            }else{pending=Cause.NONE;badTime=0;}
            reading=new Reading(residual,maxI,minV,maxV,imbalance,heat(),seq,latched);
            nextWindow();return latched;
        }
    }
}
