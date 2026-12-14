package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Regression for HBM's advertised-then-debited provider protocol. */
class LeviathanExhaustManifoldTest {
 @Test void stressEveryMaskAndArbitraryPollOrderWithoutGhostSteam() {
  var random=new java.util.Random(17260042L);
  var budget=new LeviathanExhaustBudget();
  for(long tick=1;tick<=1500;tick++){
   int stock=random.nextInt(120_000);
   int mask=1+random.nextInt(7);
   int[] shares=new int[3];int total=0;
   int[] order={0,1,2};
   for(int i=2;i>0;i--){
    int j=random.nextInt(i+1),tmp=order[i];order[i]=order[j];order[j]=tmp;
   }
   for(int i:order){
    int q=budget.available(tick,i,mask,stock);
    assertTrue(q>=0);
    assertEquals(q,budget.available(tick,i,mask,stock),"SIMULATE must be immutable");
    shares[i]=q;total+=q;
   }
   assertEquals(stock,total,"HBM all-adapters provider sum must not overstate tank");
   int drained=0;
   for(int i:order){
    int n=shares[i]==0?0:random.nextInt(shares[i]+1);
    if(n>0)budget.consumed(tick,i,n);
    drained+=n;
    assertEquals(shares[i]-n,budget.available(tick,i,mask,stock-drained));
   }
   assertTrue(drained<=stock);
   int remaining=0;
   for(int i=0;i<3;i++)remaining+=budget.available(tick,i,mask,stock-drained);
   assertEquals(stock-drained,remaining,"no vapor may disappear or multiply in the per-nozzle quotas");
  }
 }
 @Test void singleConnectedNozzleCanTransferEntire100000MbToNextStage(){
  var budget=new LeviathanExhaustBudget();
  long tick=42;
  assertEquals(100_000,budget.available(tick,1,0b010,100_000));
  assertEquals(0,budget.available(tick,0,0b010,100_000));
  assertEquals(0,budget.available(tick,2,0b010,100_000));
  // HBM getFluidAvailable() and useUpFluid() both call SIMULATE.
  assertEquals(100_000,budget.available(tick,1,0b010,100_000));
  assertEquals(100_000,budget.available(tick,1,0b010,100_000));
  budget.consumed(tick,1,100_000);
  assertEquals(0,budget.available(tick,1,0b010,0));
  assertEquals(0,budget.available(tick+1,1,0b010,0));
 }
 @Test void allThreeAdaptersNeverOveradvertiseOrStarveOnSimulation(){
  var budget=new LeviathanExhaustBudget();
  long tick=50;
  int[] advertisement=new int[3];
  int total=0;
  for(int i=0;i<3;i++){
   advertisement[i]=budget.available(tick,i,0b111,100_000);
   total+=advertisement[i];
  }
  assertEquals(100_000,total);
  assertTrue(advertisement[0]>0&&advertisement[1]>0&&advertisement[2]>0);
  // Repeating simulate and polling ports in arbitrary order never elects a winner.
  for(int i:new int[]{2,1,0,1,2,0}){
   assertEquals(advertisement[i],budget.available(tick,i,0b111,100_000));
  }
  budget.consumed(tick,2,advertisement[2]);
  assertEquals(0,budget.available(tick,2,0b111,66_667));
  assertEquals(advertisement[1],budget.available(tick,1,0b111,66_667));
  budget.consumed(tick,0,advertisement[0]);
  budget.consumed(tick,1,advertisement[1]);
  for(int i=0;i<3;i++)assertEquals(0,budget.available(tick,i,0b111,0));
 }
 @Test void twoConnectedNozzlesShareOneTankAndDisconnectedOneIsNotProvider(){
  var budget=new LeviathanExhaustBudget();
  int a=budget.available(800,0,0b101,100_000);
  int b=budget.available(800,1,0b101,100_000);
  int c=budget.available(800,2,0b101,100_000);
  assertEquals(100_000,a+c);assertEquals(0,b);
  budget.consumed(800,0,a);
  assertEquals(c,budget.available(800,2,0b101,100_000-a));
 }
 @Test void oneMbRemainderEventuallyMovesOnAnyConnection(){
  var budget=new LeviathanExhaustBudget();
  int drained=0;
  for(long tick=0;tick<9;tick++){
   int stock=1-drained;
   for(int i=0;i<3;i++){
    int n=budget.available(tick,i,0b111,stock);
    if(i==2 && n>0){budget.consumed(tick,i,n);drained+=n;}
   }
  }
  assertEquals(1,drained);
 }
 @Test void budgetCannotBeExecutedTwiceOrUseStaleTick(){
  var b=new LeviathanExhaustBudget();
  assertEquals(100,b.available(5,0,1,100));
  b.consumed(5,0,50);
  assertThrows(IllegalStateException.class,()->b.consumed(5,0,51));
  assertThrows(IllegalStateException.class,()->b.consumed(4,0,1));
  assertEquals(50,b.available(5,0,1,100));
  assertEquals(50,b.available(6,0,1,50));
 }
 @Test void fluidInventoryIsNotMutatedByBudgetReadsOrNozzleClaims(){
  var op=new LeviathanWorldOperation();
  var before=op.save();
  for(int i=0;i<3;i++)assertEquals(0,op.exhaustAvailable(200,i,0b111));
  var after=op.save();
  assertEquals(before.getCompound("Simulation"),after.getCompound("Simulation"));
  assertEquals(before.getLong("VentedExhaustMb"),after.getLong("VentedExhaustMb"));
 }
}
