package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class GridProtectionTest {
 @Test void nominalAndTrip(){assertFalse(GridProtection.overload(0,100,100,.05).trip());double s=0;for(int i=0;i<20;i++)s=GridProtection.overload(s,200,100,.01).stress();assertTrue(s>=.3);assertTrue(GridProtection.overload(0,900,100,.001).trip());}
 @Test void energyIsPassive(){assertEquals(20,GridProtection.dissipated(100,2,.1),1e-10);assertEquals(20,GridProtection.dissipated(-100,-2,.1),1e-10);assertEquals(0,GridProtection.dissipated(-100,2,.1));}
 @Test void arcAndGameProtection(){assertTrue(GridProtection.arcResistance(.08,.1,true)>GridProtection.arcResistance(.08,0,true));assertTrue(GridProtection.extinguish(.02,-1,1,200,145000,true));assertTrue(GridProtection.gameDamage(1000,false)>GridProtection.gameDamage(1000,true));assertEquals(0,GridProtection.gameDamage(0,false));}
 @Test void missingHistory(){assertEquals(0,ReactiveCompanion.historyCurrent(ReactiveCompanion.Kind.INDUCTOR,.1,.05,.001,null));}
}
