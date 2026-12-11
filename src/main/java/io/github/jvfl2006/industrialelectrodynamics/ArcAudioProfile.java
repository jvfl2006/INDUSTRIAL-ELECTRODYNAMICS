package io.github.jvfl2006.industrialelectrodynamics;
final class ArcAudioProfile {
    private ArcAudioProfile(){}
    static float clamp(double v){return Double.isFinite(v)?(float)Math.max(0,Math.min(1,v)):0;}
    static float strength(double j){return Double.isFinite(j)&&j>0?clamp((Math.log10(1+j)-.25)/5.5):0;}
    static float near(double distance){return clamp(1-distance/48);}
    static float score(double j,double distance){return strength(j)*near(distance);}
    static float duckTarget(double j,double distance){return clamp((strength(j)-.28)/.72)*near(distance);}
    static float envelope(float old,float target){float n=target>=old?target:old+(target-old)*.15f;return n<.005f?0:n;}
    static float gain(float envelope,float minimum){return 1-clamp(envelope)*(1-clamp(minimum));}
    static float limit(float gain,int simultaneous){return clamp(gain/Math.sqrt(Math.max(1,simultaneous)));}
    static float smooth(double lo,double hi,double x){float u=clamp((x-lo)/(hi-lo));return u*u*(3-2*u);}
    static float spark(double length){return 1-smooth(.055,.10,length);}
    static float plasma(double length){return smooth(.055,.22,length);}
    static float scale(double length,double j){return .52f*strength(j)+.48f*smooth(.08,2.6,length);}
    static float roar(double length,double j){return smooth(.20,1.65,length)*(.35f+.65f*smooth(1,4.7,Math.log10(1+Math.max(0,j))));}
    static float spatial(double distance){return 1-smooth(2,96,distance);}
    static float threat(double length,double j,double distance){return smooth(.06,.70,length)*(.68f+.32f*strength(j))*spatial(distance);}
    static boolean onset(long last,long now){return now-last>2;}
    static boolean thunderOnset(long last,long now){return now-last>7;}
    static boolean canStrike(long last,long now){return now-last>=5;}
}
