package io.github.jvfl2006.industrialelectrodynamics;

/** Client-only interpolation driven by the synchronized fan speed, in degrees per game tick. */
final class FanMotionTrack {
    private float angle,previous,step;
    void tick(int speed){
        if(speed<0||speed>3)throw new IllegalArgumentException("fan speed");
        previous=angle;step=12f*speed;angle=(angle+step)%360f;
    }
    float angle(float partial){return previous+step*Math.max(0,Math.min(1,partial));}
}
