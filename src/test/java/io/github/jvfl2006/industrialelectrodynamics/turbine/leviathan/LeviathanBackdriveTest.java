package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;

import io.github.jvfl2006.industrialelectrodynamics.solverlab.RotationalDynamics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Regression: an electric generator rotor can mechanically back-drive a steam turbine. */
class LeviathanBackdriveTest {
 @Test void backdriveFromStopIsFiniteConservativeAndPersistsInNbt(){
  var tank=new LeviathanSteamCircuit(1000,1000);
  var sim=new LeviathanSimulation(tank,null,new LeviathanSimulation.Limits(2e6,1800,10));
  double sourceJ=2e6,genJ=250000,dt=.05;
  double turbineOmega=0,generatorOmega=RotationalDynamics.radiansPerSecond(500);
  double oldEnergy=.5*genJ*generatorOmega*generatorOmega;
  for(int i=0;i<120;i++){
   double t=RotationalDynamics.coupledTorque(turbineOmega,generatorOmega,sourceJ,genJ,500000,dt);
   double nextGen=generatorOmega+t*dt/genJ;
   sim.shaftTorque(t,dt);
   turbineOmega=RotationalDynamics.radiansPerSecond(sim.rpm());
   generatorOmega=nextGen;
   double energy=sim.kineticJ()+.5*genJ*nextGen*nextGen;
   assertTrue(energy<=oldEnergy+Math.max(1,oldEnergy)*1e-9,"clutch may only dissipate kinetic energy");
   oldEnergy=energy;
  }
  assertTrue(sim.rpm()>0,"electric generator must start the steam rotor");
  assertTrue(sim.persist().energy().shaftInputJ()>0);
  assertEquals(0,sim.persist().energy().deliveredJ(),1e-8);
  assertEquals(0,sim.persist().energy().shaftInputJ()-sim.kineticJ(),1e-5);
  assertEquals(0,sim.persist().energy().shaftInputJ()-sim.persist().energy().kineticJ(),1e-5);
  var saved=LeviathanStateCodec.write(sim.persist());
  var copy=new LeviathanSimulation(new LeviathanSteamCircuit(1000,1000),null,
          new LeviathanSimulation.Limits(2e6,1800,10));
  copy.restore(LeviathanStateCodec.read(saved));
  assertEquals(sim.persist(),copy.persist());
 }
 @Test void directDriveTransfersBothWaysAndSteamAccountingExcludesMotorInput(){
  var turbine=new LeviathanSimulation(new LeviathanSteamCircuit(1000,1000),null,
          new LeviathanSimulation.Limits(2e6,1800,10));
  turbine.shaftTorque(-500000,.05);
  assertTrue(turbine.rpm()>0);
  assertEquals(0,turbine.persist().energy().shaftInputJ()-turbine.kineticJ(),1e-6);
  var before=turbine.kineticJ();
  turbine.shaftTorque(500000,.05);
  assertTrue(turbine.kineticJ()<before);
  assertEquals(0,turbine.persist().energy().shaftInputJ()-turbine.persist().energy().deliveredJ()-turbine.kineticJ(),1e-6);
  assertEquals(0,turbine.persist().energy().shaftInputJ()-turbine.persist().energy().deliveredJ()-turbine.kineticJ(),1e-6);
  var legacy=new net.minecraft.nbt.CompoundTag();
  var original=LeviathanStateCodec.write(turbine.persist());
  original.remove("ShaftInput");original.remove("ShaftInputCorrection");
  var migrated=LeviathanStateCodec.read(original);
  assertEquals(0,migrated.energy().shaftInputJ());
 }
}
