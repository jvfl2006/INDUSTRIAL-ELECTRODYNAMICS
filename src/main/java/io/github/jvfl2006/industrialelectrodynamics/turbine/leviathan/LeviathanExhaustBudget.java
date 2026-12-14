package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
import java.util.Arrays;

/**
 * Three separate HBM/Forge endpoints, ONE physical exhaust tank.
 * HBM credits receivers before asking the provider to debit its inventory.
 * Nozzle quotas therefore must be disjoint, stable for an entire game tick,
 * and collectively no greater than the actual initial tank inventory.
 * SIMULATE changes no quota; EXECUTE decrements only its own quota.
 */
public final class LeviathanExhaustBudget {
 private long tick=Long.MIN_VALUE;
 private final int[] remaining=new int[3];

 public int available(long gameTick,int outletIndex,int connectedMask,int realTankMb){
  check(outletIndex);
  if(realTankMb<0)throw new IllegalArgumentException("negative tank");
  if(tick!=gameTick){
   tick=gameTick;Arrays.fill(remaining,0);
   int mask=connectedMask&7;
   if(mask==0)mask=7; // allow direct Forge use if no attached network is detected
   int[] active=new int[3];int n=0;
   for(int i=0;i<3;i++)if((mask&(1<<i))!=0)active[n++]=i;
   int base=realTankMb/n,extra=realTankMb%n;
   for(int i=0;i<n;i++)remaining[active[i]]=base;
   int start=(int)Math.floorMod(gameTick,n);
   for(int i=0;i<extra;i++)remaining[active[(start+i)%n]]++;
  }
  return remaining[outletIndex];
 }

 public void consumed(long gameTick,int outletIndex,int amount){
  check(outletIndex);
  if(amount<0||tick!=gameTick||amount>remaining[outletIndex])
    throw new IllegalStateException("exhaust quota exceeded or stale tick");
  remaining[outletIndex]-=amount;
 }
 private static void check(int index){
  if(index<0||index>=3)throw new IllegalArgumentException("invalid exhaust outlet");
 }
}
