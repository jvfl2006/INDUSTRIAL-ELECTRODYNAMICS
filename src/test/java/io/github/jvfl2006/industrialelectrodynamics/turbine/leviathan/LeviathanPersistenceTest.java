package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class LeviathanPersistenceTest {
 @Test void preservesFluidAndEnergyAcrossNbtRoundTrip(){
  var c=new LeviathanSteamCircuit(1000,1000);c.fill(SteamGrade.ULTRA,10,false);
  var limits=new LeviathanSimulation.Limits(1000,1500,100);
  var sim=new LeviathanSimulation(c,null,limits);
  var saved=new LeviathanSimulation.Persistent(c.snapshot(),new LeviathanWorkLedger.Persistent(300,0,100,0,1000,0,10000),new LeviathanGovernor.State(0,0),true);
  sim.restore(saved);var before=sim.persist();
  var raw=LeviathanStateCodec.write(before);var c2=new LeviathanSteamCircuit(1000,1000);
  var loaded=new LeviathanSimulation(c2,null,limits);loaded.restore(LeviathanStateCodec.read(raw));
  assertEquals(before,loaded.persist());
  assertTrue(loaded.availableTorque(100,.05)>0);
  assertEquals(1000,loaded.drawWork(1000),1e-9);
  assertEquals(9000,loaded.kineticJ(),1e-9);assertEquals(1300,loaded.persist().energy().deliveredJ());
  assertEquals(10,c2.snapshot().inletMb());
  assertThrows(IllegalArgumentException.class,()->LeviathanStateCodec.read(new CompoundTag()));
 }
}
