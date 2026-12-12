package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
/** Real bundled gameplay profile; variable load, admission and simultaneous independent engines. */
final class LeviathanOperationalSweepTest {
 static final class Machine {
  final SteamGrade grade;final SteamProfile profile;final LeviathanSteamCircuit circuit=new LeviathanSteamCircuit(20_000_000,100_000_000);final LeviathanSimulation simulation;
  long totalIn,totalOut;double delivered;
  Machine(SteamGrade grade,SteamProfile profile){this.grade=grade;this.profile=profile;simulation=new LeviathanSimulation(circuit,profile,new LeviathanSimulation.Limits(2e6,1800,1e7));}
  void tick(int t){
   totalIn+=grade.massUnits(circuit.fill(grade,t%600<400?20000:0,false));
   if(t%500<350)totalOut+=SteamGrade.SPENT.massUnits(circuit.drain(SteamGrade.SPENT,100000,false));
   var settings=new LeviathanGovernor.Settings(t%600<400?LeviathanGovernor.Mode.SPEED:LeviathanGovernor.Mode.STOP,1500,.5,1,.15,.1);
   double demand=simulation.rpm()*Math.PI/30*.05*(t%200<100?1000:150000);
   var reading=simulation.tick(settings,demand,Math.min(simulation.kineticJ(),100),true,SteamGrade.SPENT,Math.min(1e7,1e7/grade.massUnitsPerMb),8e6);
   var fluid=reading.fluids();
   assertEquals(totalIn,totalOut+grade.massUnits(fluid.inletMb())+SteamGrade.SPENT.massUnits(fluid.exhaustMb()));
   double consumed=(totalOut+SteamGrade.SPENT.massUnits(fluid.exhaustMb()))*profile.kgPerMassUnit();
   double expected=consumed*profile.stage(grade).inlet().enthalpyJkg();
   assertEquals(expected,reading.energy().accountedJ(),Math.max(.1,expected*1e-8));
   assertTrue(Double.isFinite(reading.rpm())&&reading.rpm()>=0&&reading.rpm()<=1800.00001);
   delivered=reading.energy().deliveredJ();
  }
 }
 @Test void varyingLoadAndAdmissionAcrossOneTwoAndFourIndependentMachines()throws Exception{
  try(var input=getClass().getResourceAsStream("/assets/industrialelectrodynamics/leviathan/steam-profile.csv")){
   assertNotNull(input,"packaged nominal game profile");var profile=SteamProfileReader.read(input);
   for(int count:new int[]{1,2,4}){
    var machines=new ArrayList<Machine>();for(int k=0;k<count;k++)machines.add(new Machine(SteamGrade.values()[k],profile));
    for(int t=0;t<20000;t++)for(var machine:machines)machine.tick(t);
    for(var machine:machines)assertTrue(machine.delivered>0,"no useful work: "+machine.grade);
   }
  }
 }
}
