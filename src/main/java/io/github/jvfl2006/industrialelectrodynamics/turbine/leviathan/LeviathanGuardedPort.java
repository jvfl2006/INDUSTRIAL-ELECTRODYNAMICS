package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;

import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.IntConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.registries.ForgeRegistries;

/** Existing LazyOptional handles cannot bypass current readiness. Read-only trace
 * is gated before string formatting and never invokes a second fluid transaction. */
public final class LeviathanGuardedPort implements IFluidHandler {
 private final Supplier<LeviathanFluidPort> current;
 private final Runnable changed;
 private final BooleanSupplier tracing;
 private final IntSupplier exhaustQuota;
 private final IntConsumer exhaustConsumed;
 private final Consumer<String> report;
 public LeviathanGuardedPort(Supplier<LeviathanFluidPort> current,Runnable changed){
  this(current,changed,()->false,s->{});
 }
 public LeviathanGuardedPort(Supplier<LeviathanFluidPort> current,Runnable changed,
                            BooleanSupplier tracing,Consumer<String> report){
  this(current,changed,tracing,report,()->Integer.MAX_VALUE,amount->{});
 }
 public LeviathanGuardedPort(Supplier<LeviathanFluidPort> current,Runnable changed,
                            BooleanSupplier tracing,Consumer<String> report,
                            IntSupplier exhaustQuota,IntConsumer exhaustConsumed){
  this.current=current;this.changed=changed;this.tracing=tracing;this.report=report;
  this.exhaustQuota=exhaustQuota;this.exhaustConsumed=exhaustConsumed;
 }
 private static String fluid(FluidStack stack){
  if(stack==null||stack.isEmpty())return "EMPTY";
  ResourceLocation id=ForgeRegistries.FLUIDS.getKey(stack.getFluid());
  return id==null?"UNREGISTERED":id.toString();
 }
 private void trace(String operation,FluidAction action,String grade,int requested,int actual,
                    LeviathanSteamCircuit.Snapshot before,LeviathanSteamCircuit.Snapshot after){
  report.accept("op="+operation+" action="+action+" fluid="+grade+" requested_mb="+requested
    +" actual_mb="+actual+" inlet="+before.inletMb()+"->"+after.inletMb()
    +" inlet_grade="+before.inletGrade()+"->"+after.inletGrade()
    +" exhaust="+before.exhaustMb()+"->"+after.exhaustMb()
    +" exhaust_grade="+before.exhaustGrade()+"->"+after.exhaustGrade()
    +" revision="+before.revision()+"->"+after.revision());
 }
 @Override public int getTanks(){return 1;}
 @Override public FluidStack getFluidInTank(int tank){
  var p=current.get();if(p==null||tank!=0)return FluidStack.EMPTY;
  var stack=p.getFluidInTank(tank);if(stack.isEmpty())return stack;
  int allowed=Math.min(stack.getAmount(),Math.max(0,exhaustQuota.getAsInt()));
  if(allowed<=0)return FluidStack.EMPTY;
  var copy=stack.copy();copy.setAmount(allowed);return copy;
 }
 @Override public int getTankCapacity(int tank){var p=current.get();return p==null?0:p.getTankCapacity(tank);}
 @Override public boolean isFluidValid(int tank,FluidStack stack){var p=current.get();return p!=null&&p.isFluidValid(tank,stack);}
 @Override public int fill(FluidStack stack,FluidAction action){
  var p=current.get();boolean log=p!=null&&tracing.getAsBoolean();
  var before=log?p.diagnosticSnapshot():null;
  int accepted=p==null?0:p.fill(stack,action);
  if(accepted>0&&action.execute())changed.run();
  if(log)trace("fill",action,fluid(stack),stack==null?0:stack.getAmount(),accepted,before,p.diagnosticSnapshot());
  return accepted;
 }
 /**
  * All three nozzles now advertise disjoint, stable shares. HBM may call
  * SIMULATE several times; only EXECUTE drains or decrements quota.
  */
 @Override public FluidStack drain(FluidStack resource,FluidAction action){
  var p=current.get();if(p==null||resource==null||resource.isEmpty())return FluidStack.EMPTY;
  int allowed=Math.min(resource.getAmount(),Math.max(0,exhaustQuota.getAsInt()));
  if(allowed<=0)return FluidStack.EMPTY;
  var request=resource.copy();request.setAmount(allowed);
  boolean log=tracing.getAsBoolean();
  var before=log?p.diagnosticSnapshot():null;
  var out=p.drain(request,action);
  if(action.execute()&&!out.isEmpty()){exhaustConsumed.accept(out.getAmount());changed.run();}
  if(log)trace("drain_matching",action,fluid(resource),resource.getAmount(),out.getAmount(),before,p.diagnosticSnapshot());
  return out;
 }
 @Override public FluidStack drain(int max,FluidAction action){
  var p=current.get();if(p==null||max<=0)return FluidStack.EMPTY;
  int allowed=Math.min(max,Math.max(0,exhaustQuota.getAsInt()));
  if(allowed<=0)return FluidStack.EMPTY;
  boolean log=tracing.getAsBoolean();
  var before=log?p.diagnosticSnapshot():null;
  var out=p.drain(allowed,action);
  if(action.execute()&&!out.isEmpty()){exhaustConsumed.accept(out.getAmount());changed.run();}
  if(log)trace("drain_any",action,fluid(out),max,out.getAmount(),before,p.diagnosticSnapshot());
  return out;
 }
}
