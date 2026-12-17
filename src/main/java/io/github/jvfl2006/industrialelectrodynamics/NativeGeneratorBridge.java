package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.IRotorAssemblyPart;
import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.inductionrotor.*;
import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.rotor.RotorBehaviour;
import io.github.jvfl2006.industrialelectrodynamics.base.IedEntityBehaviour;
import io.github.jvfl2006.industrialelectrodynamics.mechanics.MechanicalMachineEntity;
import io.github.jvfl2006.industrialelectrodynamics.compat.CreateMechanicalCompat;
import net.minecraftforge.fml.ModList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

/** Samples only resident assemblies. Unloaded or ambiguous shafts are de-energized;
 * no duplicate source or chunk ticket is created. */
final class NativeGeneratorBridge {
    private NativeGeneratorBridge(){}
    record Drive(UUID id,RotorBehaviour rotor){}
    // Main-thread-only association between detached solver inputs and live rotors.
    record DetachedDrives(List<NativeOwnedGrid.GeneratorInput> inputs,List<Drive> rotors,List<NativeOwnedGrid.GeneratorAux> auxiliary) {
        DetachedDrives { inputs=List.copyOf(inputs); rotors=List.copyOf(rotors); auxiliary=List.copyOf(auxiliary); }
    }
    static void settleDetached(DetachedDrives prepared,NativeOwnedGrid.CoupledFrame frame,long expectedTick) {
        if(frame.electrical().tick()!=expectedTick)throw new IllegalArgumentException("stale generator frame");
        var outputs=new HashMap<UUID,NativeOwnedGrid.GeneratorOutput>();
        for(var output:frame.generators()) {
            if(outputs.put(output.id(),output)!=null)throw new IllegalArgumentException("duplicate generator output");
        }
        for(var drive:prepared.rotors()) {
            var output=outputs.get(drive.id());
            if(output==null||output.suspended())continue;
            if(Double.isFinite(output.torque())&&drive.rotor().assemblyReady())
                drive.rotor().applyTickForce((float)output.torque());
            if(output.commutator())GeneratorWorldEffects.commutator(drive.rotor(),output.current());
        }
    }
    // Same geometry and weights as InductionRotorBlockEntity.totalField.
    // Keep identities, not a world lambda or a sampled tick-boundary scalar.
    private static void collectExcitation(ServerLevel level,EmbeddedPermanentGrid grid,BlockPos pos,Direction.Axis axis,boolean large,Map<UUID,Double> weights){
        for(var dir:Direction.values()){
            if(dir.getAxis()==axis)continue;
            if(!large)addExcitation(level,grid,pos.relative(dir),dir.getAxis(),.25,weights);
            else{
                Direction.Axis transverse=null;
                for(var a:Direction.Axis.values())if(a!=axis&&a!=dir.getAxis()){transverse=a;break;}
                for(int offset=-1;offset<=1;offset++)addExcitation(level,grid,pos.relative(dir,2).relative(transverse,offset),dir.getAxis(),1.0/3,weights);
            }
        }
    }
    private static void addExcitation(ServerLevel level,EmbeddedPermanentGrid grid,BlockPos pos,Direction.Axis axis,double weight,Map<UUID,Double> weights){
        if(!(NativeLoadedWorld.entity(level,pos) instanceof GeneratorElectricalEntity w)||!w.nativeDeviceType().equals(EmbeddedGeneratorDevices.WINDING)||w.magneticAxis()!=axis)return;
        var id=w.nativeDeviceToken();
        if(grid.deviceAt(pos.asLong()).equals(Optional.of(id)))weights.merge(id,weight,Double::sum);
    }
    static List<Drive> prepare(ServerLevel level,EmbeddedPermanentGrid grid){
        return prepare(level,grid,null,null);
    }
    // Capture the same sampled inputs used by the synchronous path. The
    // projection grid remains main-thread owned during migration.
    static DetachedDrives prepareDetached(ServerLevel level,EmbeddedPermanentGrid projection) {
        var inputs=new ArrayList<NativeOwnedGrid.GeneratorInput>();
        var auxiliary=new ArrayList<NativeOwnedGrid.GeneratorAux>();
        var rotors=prepare(level,projection,inputs,auxiliary);
        return new DetachedDrives(inputs,rotors,auxiliary);
    }
    private static List<Drive> prepare(ServerLevel level,EmbeddedPermanentGrid grid,
            List<NativeOwnedGrid.GeneratorInput> detached,List<NativeOwnedGrid.GeneratorAux> auxiliary){
        if(detached==null)grid.clearGeneratorSamples();
        List<Drive> active=new ArrayList<>();
        for(var d:grid.deviceSpecs()){
            if(grid.suspended(d.id()))continue;
            if(!EmbeddedGeneratorDevices.output(d.type())&&!d.type().equals(EmbeddedGeneratorDevices.CARBON)&&!d.type().equals(EmbeddedGeneratorDevices.RHEOSTAT))continue;
            var pos=BlockPos.of(d.position());
            if(!(NativeLoadedWorld.entity(level,pos) instanceof GeneratorElectricalEntity view)||!view.matchesNativeIdentity(d.id(),d.type()))continue;
            if(d.type().equals(EmbeddedGeneratorDevices.RHEOSTAT)){
                Float speed=null;boolean conflict=false;
                for(var dir:List.of(Direction.UP,Direction.DOWN)){
                    var neighbor=pos.relative(dir);var state=NativeLoadedWorld.state(level,neighbor);
                    Float next=null;
                    var be=NativeLoadedWorld.entity(level,neighbor);
                    if(be instanceof MechanicalMachineEntity m&&m.facing().getAxis()==dir.getAxis())next=(float)m.speed();
                    else if(ModList.get().isLoaded("create"))next=CreateMechanicalCompat.speedAt(level,neighbor,dir.getOpposite());
                    if(next!=null){if(speed!=null&&Math.abs(speed-next)>.001f)conflict=true;speed=next;}
                }
                if(!conflict&&speed!=null&&Float.isFinite(speed)&&speed!=0){if(detached!=null)auxiliary.add(new NativeOwnedGrid.GeneratorAux(d.id(),true,speed/1200.0));else {double arm=grid.livePanel(d.id()).getDouble("arm");grid.generatorArm(d.id(),Math.max(0,Math.min(1,arm+speed/1200.0)));}}
                continue;
            }
            if(d.type().equals(EmbeddedGeneratorDevices.CARBON)){
                int count=0;for(int j=1;j<=5;j++){var state=NativeLoadedWorld.state(level,pos.above(j));if(state==null||!state.is(GeneratorRegistry.CARBON_STACK.get()))break;count++;}
                if(detached!=null)auxiliary.add(new NativeOwnedGrid.GeneratorAux(d.id(),false,count*20.0));else grid.generatorStack(d.id(),count*20.0);continue;
            }
            var rotor=view.rotor();if(rotor==null||!rotor.assemblyReady())continue;
            var axis=view.magneticAxis();
            var members=new LinkedHashSet<BlockPos>();members.add(pos);
            boolean complete=true;
            for(var sign:Direction.AxisDirection.values()){
                var direction=Direction.fromAxisAndDirection(axis,sign);BlockPos last=pos;
                for(int j=1;j<=12;j++){
                    var next=last.relative(direction);var a=NativeLoadedWorld.state(level,last);var b=NativeLoadedWorld.state(level,next);
                    if(a==null||b==null){complete=false;break;}
                    if(!(a.getBlock() instanceof IRotorAssemblyPart part)||!part.canConnect(a,direction)||!(b.getBlock() instanceof IRotorAssemblyPart other)||!other.canConnect(b,direction.getOpposite()))break;
                    members.add(next);last=next;if(j==12)complete=false;
                }
            }
            if(!complete)continue;
            double field=0,resistance=0;int rotors=0,commutators=0,largeRotors=0;
            var excitation=new LinkedHashMap<UUID,Double>();
            for(var p:members){
                var state=NativeLoadedWorld.state(level,p);var entity=NativeLoadedWorld.entity(level,p);
                var behavior=IedEntityBehaviour.get(level,p,RotorBehaviour.TYPE);
                if(behavior==null||!behavior.assemblyReady()||behavior.getControllerOrThis()!=rotor.getControllerOrThis()){complete=false;break;}
                if(state.getBlock() instanceof GeneratorElectricalBlock b&&EmbeddedGeneratorDevices.output(b.type))commutators++;
                if(state.getBlock() instanceof InductionRotorBlock block&&entity instanceof InductionRotorBlockEntity induction){
                    field+=induction.totalField();resistance+=block.armatureResistance();rotors++;if(induction.large())largeRotors++;
                    if(EmbeddedGeneratorDevices.acOutput(d.type()))collectExcitation(level,grid,p,state.getValue(InductionRotorBlock.AXIS),induction.large(),excitation);
                }
            }
            if(grid.timelineActive()){
                grid.traceMechanical(level.getGameTime()+" generator="+d.id()+" complete="+complete+" rotors="+rotors+" collectors="+commutators);
                for(var member:members){
                    var entity=NativeLoadedWorld.entity(level,member);
                    var state=NativeLoadedWorld.state(level,member);
                    if(state==null)continue;
                    String detail=" block="+net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock())+" state="+state;
                    if(entity instanceof io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.clutch.GeneratorClutchBlockEntity clutch)
                        detail+=" "+clutch.timelineDiagnostic();
                    if(entity instanceof InductionRotorBlockEntity induction)detail+=" large="+induction.large()+" field="+induction.totalField();
                    grid.traceMechanical(level.getGameTime()+" generator="+d.id()+" pos="+member.toShortString()+detail);
                }
            }
            if(!complete||rotors<1||rotors>8||commutators!=1)continue;
            double rpm=rotor.getAngularVelocity(),inertia=rotor.getInertia();
            if(!Double.isFinite(rpm)||Math.abs(rpm)>30000||!Double.isFinite(inertia)||inertia<=0||!Double.isFinite(field)||Math.abs(field)>1e5)continue;
            var thermal=EmbeddedGeneratorDevices.acOutput(d.type())?io.github.jvfl2006.industrialelectrodynamics.physics.IndustrialCollectorThermal.forAssembly(rotors-largeRotors,largeRotors):null;
            if(detached!=null)detached.add(new NativeOwnedGrid.GeneratorInput(d.id(),rpm,inertia,field,resistance,excitation,thermal));
            else {
                grid.generatorDriveExcited(d.id(),rpm,inertia,field,resistance,excitation);
                if(thermal!=null)grid.generatorThermal(d.id(),thermal);
            }
            active.add(new Drive(d.id(),rotor));
        }
        return active;
    }
    static void settle(ServerLevel level,EmbeddedPermanentGrid grid,List<Drive> active){
        // The held rotor handle is main-thread-only. Recheck that it still
        // belongs to the same loaded device before applying delayed reaction.
        for(var drive:active){
            var spec=grid.deviceSpec(drive.id()).orElse(null);
            if(spec==null||grid.suspended(drive.id()))continue;
            var entity=NativeLoadedWorld.entity(level,BlockPos.of(spec.position()));
            if(!(entity instanceof GeneratorElectricalEntity view)
                    ||!view.matchesNativeIdentity(drive.id(),spec.type())||view.rotor()!=drive.rotor())continue;
            settle(grid,List.of(drive));
        }
    }
    static void settle(EmbeddedPermanentGrid grid,List<Drive> active){
        for(var d:active){if(grid.suspended(d.id()))continue;double torque=grid.generatorReaction(d.id());if(Double.isFinite(torque)&&d.rotor().assemblyReady())d.rotor().applyTickForce((float)torque);var panel=grid.acceptedPanel(d.id());if(!panel.getString("kind").equals("generator_ac"))GeneratorWorldEffects.commutator(d.rotor(),panel.getDouble("current"));}
    }
}

