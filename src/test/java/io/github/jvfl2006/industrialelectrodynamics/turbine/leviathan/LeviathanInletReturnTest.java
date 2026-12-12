package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class LeviathanInletReturnTest{
 @Test void unconvertedSteamReturnsOnlyItsOriginalGrade(){
  var c=new LeviathanSteamCircuit(10000,10000);
  assertEquals(500,c.fill(SteamGrade.ULTRA,500,false));
  assertEquals(0,c.returnInlet(SteamGrade.NORMAL,500,false));
  var before=c.snapshot();assertEquals(200,c.returnInlet(SteamGrade.ULTRA,200,true));assertEquals(before,c.snapshot());
  assertEquals(200,c.returnInlet(SteamGrade.ULTRA,200,false));assertEquals(300,c.snapshot().inletMb());
  assertEquals(0,c.snapshot().exhaustMb());assertEquals(300,c.returnInlet(SteamGrade.ULTRA,400,false));assertNull(c.snapshot().inletGrade());
 }
}
