package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
import java.util.function.Supplier;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
/** Existing LazyOptional handles cannot bypass a controller's current readiness. */
public final class LeviathanGuardedPort implements IFluidHandler{
 private final Supplier<LeviathanFluidPort> current;private final Runnable changed;
 public LeviathanGuardedPort(Supplier<LeviathanFluidPort> current,Runnable changed){this.current=current;this.changed=changed;}
 @Override public int getTanks(){return 1;}
 @Override public FluidStack getFluidInTank(int tank){var p=current.get();return p==null?FluidStack.EMPTY:p.getFluidInTank(tank);}
 @Override public int getTankCapacity(int tank){var p=current.get();return p==null?0:p.getTankCapacity(tank);}
 @Override public boolean isFluidValid(int tank,FluidStack stack){var p=current.get();return p!=null&&p.isFluidValid(tank,stack);}
 @Override public int fill(FluidStack stack,FluidAction action){var p=current.get();int n=p==null?0:p.fill(stack,action);if(n>0&&action.execute())changed.run();return n;}
 @Override public FluidStack drain(FluidStack stack,FluidAction action){var p=current.get();var out=p==null?FluidStack.EMPTY:p.drain(stack,action);if(!out.isEmpty()&&action.execute())changed.run();return out;}
 @Override public FluidStack drain(int max,FluidAction action){var p=current.get();var out=p==null?FluidStack.EMPTY:p.drain(max,action);if(!out.isEmpty()&&action.execute())changed.run();return out;}
}
