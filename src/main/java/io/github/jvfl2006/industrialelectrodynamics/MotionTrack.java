package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.MotionProfile;
 /** Client interpolation between server-authoritative blockstate samples. No wall clock. */
final class MotionTrack{
 private int previous,current;private boolean initialized;
 void tick(int frame){if(!initialized){previous=current=frame;initialized=true;}else{previous=current;current=frame;}}
 float fraction(float partial,int fallback){if(!initialized)return (float)MotionProfile.clamp(fallback/(double)MotionProfile.STEPS);return (float)MotionProfile.clamp(MotionProfile.lerp(previous,current,partial)/MotionProfile.STEPS);}
}
