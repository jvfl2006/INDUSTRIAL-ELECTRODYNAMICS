package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class MotionProfileTest{
 @Test void rigidBladeAndContact(){for(int i=0;i<=MotionProfile.STEPS;i++){double f=i/(double)MotionProfile.STEPS;var p=MotionProfile.bladeTip(f);assertEquals(MotionProfile.BLADE_LENGTH,Math.hypot(p.x()-MotionProfile.PIVOT_X,p.y()-MotionProfile.PIVOT_Y),1e-10);assertEquals(i==MotionProfile.STEPS,MotionProfile.contactClosed(i,true));}var p=MotionProfile.bladeTip(1);assertEquals(13,p.x(),1e-10);assertEquals(13.65,p.y(),1e-10);}
 @Test void reversalAndClamping(){int p=0;for(int i=0;i<7;i++)p=MotionProfile.advance(p,true,1);assertEquals(7,p);for(int i=0;i<10;i++)p=MotionProfile.advance(p,false,1);assertEquals(0,p);assertEquals(20,MotionProfile.advance(19,true,5));assertFalse(MotionProfile.contactClosed(20,false));assertEquals(.5,MotionProfile.lerp(0,1,.5),1e-10);}
}
