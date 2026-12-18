package io.github.jvfl2006.industrialelectrodynamics;

/** Client presentation only: does not change electrical topology or solver state. */
final class CoronaPresentation {
    private CoronaPresentation(){}
    static float intensity(double joules){
        return !Double.isFinite(joules)||joules<=0?0:(float)Math.min(1,Math.log1p(joules)/8);
    }
    static float fade(double age){
        if(!Double.isFinite(age))return 0;
        return (float)Math.max(0,Math.min(1,(32-age)/16));
    }
    static float gain(float intensity,double age){
        if(!Float.isFinite(intensity)||intensity<=0)return 0;
        return .06f*Math.min(1,intensity)*fade(age);
    }
}
