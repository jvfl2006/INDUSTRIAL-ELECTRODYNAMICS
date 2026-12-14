package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The user's actual 3-turbine complaint: 1000 ULTRA, 10000 SUPER,
 * 100000 DENSE, then 1000000 NORMAL. Synthetic thermodynamic parameters
 * test steam inventory; this is NOT a live HBM/Forge integration test.
 */
class LeviathanThreeTurbineSteamTransferTest {
 private static final SteamExpansion.State IN=
   new SteamExpansion.State(1_000_000,600,3_000_000,6500);
 private static final SteamExpansion.State OUT=
   new SteamExpansion.State(100_000,400,2_600_000,7000);

 private static void convert(LeviathanSteamCircuit turbine,int mb){
  var plan=turbine.prepare(mb,.001,IN,OUT,2_400_000,.8,.9);
  assertNotNull(plan,"steam conversion should be possible");
  assertEquals(mb,plan.transfer().consumedMb());
  assertTrue(turbine.commit(plan));
 }
 private static int transfer(LeviathanSteamCircuit source,
                              LeviathanSteamCircuit receiver,
                              SteamGrade outputGrade,int mask,long tick){
  int sourceStock=source.snapshot().exhaustMb();
  var quotas=new LeviathanExhaustBudget();
  int moved=0;
  int[] simulated=new int[3];
  for(int i=0;i<3;i++){
   simulated[i]=quotas.available(tick,i,mask,sourceStock);
   assertEquals(simulated[i],quotas.available(tick,i,mask,sourceStock),
       "SIMULATE must be pure and stable");
  }
  for(int i=0;i<3;i++){
   int n=simulated[i];if(n==0)continue;
   // Real HBM order: receiver credited before provider debited.
   assertEquals(n,receiver.fill(outputGrade,n,true));
   assertEquals(n,receiver.fill(outputGrade,n,false));
   assertEquals(n,source.drain(outputGrade,n,false),
       "HBM may not credit a receiver without consuming equal real mass");
   quotas.consumed(tick,i,n);
   moved+=n;
  }
  assertEquals(sourceStock,moved);
  assertEquals(0,source.snapshot().exhaustMb());
  return moved;
 }
 @Test void allThreeTurbinesPass100000MbThroughSecondExhaust(){
  var first=new LeviathanSteamCircuit(20_000_000,100_000_000);
  var second=new LeviathanSteamCircuit(20_000_000,100_000_000);
  var third=new LeviathanSteamCircuit(20_000_000,100_000_000);
  assertEquals(1_000,first.fill(SteamGrade.ULTRA,1_000,false));
  convert(first,1_000);
  assertEquals(SteamGrade.SUPER,first.snapshot().exhaustGrade());
  assertEquals(10_000,transfer(first,second,SteamGrade.SUPER,0b111,100));
  convert(second,10_000);
  assertEquals(SteamGrade.DENSE,second.snapshot().exhaustGrade());
  assertEquals(100_000,second.snapshot().exhaustMb());
  // This was stuck entirely on turbine 2. All 3 outlet pipes may be present.
  assertEquals(100_000,transfer(second,third,SteamGrade.DENSE,0b111,101));
  assertEquals(100_000,third.snapshot().inletMb());
  convert(third,100_000);
  assertEquals(SteamGrade.NORMAL,third.snapshot().exhaustGrade());
  assertEquals(1_000_000,third.snapshot().exhaustMb());
  assertEquals(SteamGrade.ULTRA.massUnits(1_000),
               SteamGrade.NORMAL.massUnits(1_000_000));
 }
 @Test void secondTurbineDrainsWhole100000MbViaJustOneDuct(){
  var second=new LeviathanSteamCircuit(20_000_000,100_000_000);
  var third=new LeviathanSteamCircuit(20_000_000,100_000_000);
  second.fill(SteamGrade.SUPER,10_000,false);convert(second,10_000);
  assertEquals(100_000,transfer(second,third,SteamGrade.DENSE,0b010,9));
  assertEquals(100_000,third.snapshot().inletMb());
 }
}
