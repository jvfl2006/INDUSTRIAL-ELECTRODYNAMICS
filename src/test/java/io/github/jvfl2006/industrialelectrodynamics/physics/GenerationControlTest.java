package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;
class GenerationControlTest{
 @Test void governorCannotBoostSpeedOrTorque(){var s=new GovernorControl.Settings(1800,false,.04,2,1,2);var g=GovernorControl.step(s,GovernorControl.State.fresh(),true,100,900,100,0,.05);assertEquals(900,g.targetRpm());assertTrue(g.torqueLimit()<=100);assertTrue(g.limited());assertTrue(GovernorControl.step(s,g.state(),true,2200,3000,100,0,.05).state().tripped());}
 @Test void phaseSequenceAndVoltageAreMandatory(){var limits=new ThreePhaseSync.Limits(.05,.1,10,.1);var a=new ThreePhaseSync.Sample(1000,60,0,true);assertTrue(ThreePhaseSync.ready(a,new ThreePhaseSync.Sample(1010,60.01,.02,true),limits));assertFalse(ThreePhaseSync.ready(a,new ThreePhaseSync.Sample(1000,-60,0,true),limits));assertFalse(ThreePhaseSync.ready(a,new ThreePhaseSync.Sample(2000,60,0,true),limits));assertFalse(ThreePhaseSync.ready(a,new ThreePhaseSync.Sample(1000,60,Math.PI,true),limits));}
 @Test void clarkeVectorRejectsCommonMode(){var a=ThreePhaseSync.vector(10,-5,-5);var b=ThreePhaseSync.vector(1010,995,995);assertEquals(a.lineRms(),b.lineRms(),1e-9);assertEquals(a.angle(),b.angle(),1e-9);}
}
