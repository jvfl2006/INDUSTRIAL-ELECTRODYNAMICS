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
    static boolean onset(long last,long now){return now-last>2;}
    static boolean canStrike(long last,long now){return now-last>=5;}
}
