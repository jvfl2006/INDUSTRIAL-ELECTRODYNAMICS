package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.registries.ForgeRegistries;
/** Optional HBM bridge at the Forge capability boundary.
 * Register a capability on a formed world endpoint only after runtime validation.
 * Does not depend on HBM classes or expose an internal tank for arbitrary mutation. */
public final class LeviathanFluidPort implements IFluidHandler {
 public enum Side{INLET,EXHAUST}
 private final LeviathanSteamCircuit circuit;private final Side side;private final int capacity;private final java.util.function.Predicate<SteamGrade> filter;
 public LeviathanFluidPort(LeviathanSteamCircuit circuit,Side side,int capacity){
  this(circuit,side,capacity,g->true);
 }
 public LeviathanFluidPort(LeviathanSteamCircuit circuit,Side side,int capacity,java.util.function.Predicate<SteamGrade> filter){
  this.filter=Objects.requireNonNull(filter);this.circuit=Objects.requireNonNull(circuit);this.side=Objects.requireNonNull(side);
  if(capacity<=0)throw new IllegalArgumentException("capacity");this.capacity=capacity;
 }
 private static SteamGrade grade(Fluid fluid){
  var id=ForgeRegistries.FLUIDS.getKey(fluid);
  if(id!=null)for(var g:SteamGrade.values())if(g.fluidId().equals(id.toString()))return g;
  return null;
 }
 private static FluidStack stack(SteamGrade grade,int mb){
  if(grade==null||mb<=0)return FluidStack.EMPTY;
  var fluid=ForgeRegistries.FLUIDS.getValue(new ResourceLocation(grade.fluidId()));
  return fluid==null?FluidStack.EMPTY:new FluidStack(fluid,mb);
 }
 @Override public int getTanks(){return 1;}
 @Override public FluidStack getFluidInTank(int tank){
  if(tank!=0)return FluidStack.EMPTY;var s=circuit.snapshot();
  return side==Side.INLET?stack(s.inletGrade(),s.inletMb()):stack(s.exhaustGrade(),s.exhaustMb());
 }
 @Override public int getTankCapacity(int tank){return tank==0?capacity:0;}
 @Override public boolean isFluidValid(int tank,FluidStack resource){
  if(tank!=0||side!=Side.INLET||resource.isEmpty()||resource.hasTag())return false;
  var grade=grade(resource.getFluid());return grade!=null&&grade!=SteamGrade.SPENT&&filter.test(grade);
 }
 @Override public int fill(FluidStack resource,FluidAction action){
  if(!isFluidValid(0,resource))return 0;
  return circuit.fill(grade(resource.getFluid()),resource.getAmount(),action.simulate());
 }
 @Override public FluidStack drain(FluidStack resource,FluidAction action){
  if(side!=Side.EXHAUST||resource.isEmpty()||resource.hasTag())return FluidStack.EMPTY;
  var g=grade(resource.getFluid());
  return g==null?FluidStack.EMPTY:stack(g,circuit.drain(g,resource.getAmount(),action.simulate()));
 }
 @Override public FluidStack drain(int maxDrain,FluidAction action){
  if(side!=Side.EXHAUST||maxDrain<=0)return FluidStack.EMPTY;
  var g=circuit.snapshot().exhaustGrade();
  if(g==null)return FluidStack.EMPTY;
  var current=stack(g,1);
  return current.isEmpty()?FluidStack.EMPTY:stack(g,circuit.drain(g,maxDrain,action.simulate()));
 }
}
