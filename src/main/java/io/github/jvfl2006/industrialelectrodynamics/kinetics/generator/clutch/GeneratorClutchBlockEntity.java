/*
 * Copyright 2025 patryk3211
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
// Modified for IED: native namespace, provisional mechanical constants and UI labels.
package io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.clutch;

import java.util.*;
import io.github.jvfl2006.industrialelectrodynamics.base.*;
import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.rotor.RotorBehaviour;
import io.github.jvfl2006.industrialelectrodynamics.mechanics.*;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.AcShaftDrive;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class GeneratorClutchBlockEntity extends IedBaseBlockEntity implements RotorBehaviour.IForceSource {
    protected RotorBehaviour rotorBehaviour;
    private boolean motor;
    private int currentRedstonePower,previousSignal;
    private float load,appliedTorque;
    private double sourceRpm,governedTorque,governedTarget,sampledLimit,lastVisualRpm=Double.NaN;
    private double solvedRotorPower,solvedSlipPower;private boolean solvedAcReport;
    private float sourceAngle;
    public float sourceVisualAngle(float partial){
        if(motor)return rotorBehaviour.getAngle()+rotorBehaviour.getAngularVelocity()*.3f*partial;
        return (float)((sourceAngle+sourceRpm*.3*Math.max(0,Math.min(1,partial)))%360);
    }
    private NativeMechanicalTransmission.Link link;
    public GeneratorClutchBlockEntity(BlockEntityType<?> t,BlockPos p,BlockState s){super(t,p,s);}
    @Override public void addBehaviours(List<IedEntityBehaviour> b){
        rotorBehaviour=new RotorBehaviour(this,.1f,0);rotorBehaviour.forceSource(this);b.add(rotorBehaviour);
    }
    public void rebuildRotor(){if(level!=null&&!level.isClientSide&&rotorBehaviour!=null)rotorBehaviour.checkConnectivity(null);}
    public void updateStrength(int p){currentRedstonePower=Math.max(0,Math.min(15,p));setChanged();}
    public void toggleMode(){motor=!motor;load=0;appliedTorque=0;solvedAcReport=false;notifyUpdate();}
    private double nominalTorque(){
        final double[] sum={0};rotorBehaviour.forEachSegment(s->sum[0]+=s.nominalStressImpact());
        return sum[0]*(Math.PI/2)*(15-currentRedstonePower)/15;
    }
    private NativeMechanicalTransmission.Link resolve(){
        return NativeMechanicalTransmission.resolve(level,worldPosition,getBlockState().getValue(GeneratorClutchBlock.FACING));
    }
    @Override public float forceSpeed(){
        if(level!=null)currentRedstonePower=level.getBestNeighborSignal(worldPosition);
        link=motor?null:resolve();
        var drive=link==null?MechanicalEndpoint.Drive.OFF:link.drive();
        sourceRpm=drive.rpm();sampledLimit=Math.min(nominalTorque(),Math.max(0,drive.torqueLimitNm()));
        if(!Double.isFinite(sourceRpm)||Math.abs(sourceRpm)>30000||!Double.isFinite(sampledLimit)){sourceRpm=sampledLimit=0;return 0;}
        governedTarget=sourceRpm;governedTorque=0;
        if(link!=null&&link.governor()!=null){var command=link.governor().regulate(rotorBehaviour.getAngularVelocity(),sourceRpm,sampledLimit,appliedTorque);
            governedTarget=command.targetRpm();governedTorque=command.torqueLimit();
        }
        return (float)governedTarget;
    }
    @Override public float sourceForce(float velocity){
        if(motor||link==null)return 0;
        if(link.governor()!=null)return (float)governedTorque;
        return (float)sampledLimit;
    }
    @Override public void receiveAppliedTorque(float torque,float limit){
        if(motor)return;
        solvedAcReport=false;
        appliedTorque=Math.abs(torque);double nominal=nominalTorque();load=nominal>0?(float)Math.min(1,appliedTorque/nominal):0;
        if(link!=null){link.draw(appliedTorque,sourceRpm);
            if(link.governor()!=null)link.governor().governorSlip(Math.max(0,appliedTorque*(Math.abs(sourceRpm)-Math.abs(rotorBehaviour.getAngularVelocity()))*Math.PI/30*.05));
        }
    }
    @Override public float sampledSourceRpm(float targetRpm){return (float)sourceRpm;}
    @Override public void receiveSolvedDrive(AcShaftDrive.Input input,AcShaftDrive.Work work){
        if(motor)return;
        appliedTorque=(float)Math.abs(work.averageTorque());double nominal=nominalTorque();
        load=nominal>0?(float)Math.min(1,appliedTorque/nominal):0;
        solvedAcReport=true;solvedRotorPower=work.rotorJ()/.05;solvedSlipPower=work.slipJ()/.05;
        if(link!=null){
            link.draw(appliedTorque,input.sourceRpm());
            if(link.governor()!=null)link.governor().governorSlip(work.slipJ());
        }
    }
    public int getRedstoneOutput(){return Math.min(15,(int)Math.ceil(load*15));}
    @Override public void tick(){
        super.tick();
        if(level==null)return;
        if(level.isClientSide){
            sourceAngle=(float)((sourceAngle+sourceRpm*.3)%360);return;
        }
        currentRedstonePower=level.getBestNeighborSignal(worldPosition);
        if(motor&&rotorBehaviour.assemblyReady()){
            var path=resolve();double rpm=rotorBehaviour.getAngularVelocity(),limit=nominalTorque();
            double demand=path==null?0:path.load(rpm,limit);
            double brake=RotationalDynamics.brakeTorque(RotationalDynamics.radiansPerSecond(rpm),rotorBehaviour.getInertia(),Math.min(limit,Math.max(0,demand)),.05);
            rotorBehaviour.applyTickForce((float)brake);appliedTorque=(float)Math.abs(brake);sourceRpm=rpm;
            load=limit>0?(float)Math.min(1,appliedTorque/limit):0;
            if(path!=null)path.delivered(appliedTorque,rpm);
        }
        if(!rotorBehaviour.assemblyReady())sourceRpm=0;
        if(!Double.isFinite(sourceRpm)||Math.abs(sourceRpm)>30000)sourceRpm=0;
        // Independent source-side shaft speed. Send only changes at a bounded
        // cadence, including stop transitions; the rotor retains its own angle.
        if(Math.floorMod(level.getGameTime()+worldPosition.asLong(),5)==0&&(!Double.isFinite(lastVisualRpm)||Math.abs(sourceRpm-lastVisualRpm)>.25||(sourceRpm==0)!=(lastVisualRpm==0))){lastVisualRpm=sourceRpm;sendData();}
        int signal=getRedstoneOutput();if(signal!=previousSignal){previousSignal=signal;level.updateNeighbourForOutputSignal(worldPosition,getBlockState().getBlock());}
    }
    public String report(){
        double rpm=rotorBehaviour.getAngularVelocity();
        return String.format(Locale.ROOT,"%s | shaft %.1f RPM | rotor %.1f RPM | %.2f N m | %.1f W | slip %.1f W",
            motor?"Motor":"Generator",sourceRpm,rpm,appliedTorque,solvedAcReport&&!motor?solvedRotorPower:Math.abs(appliedTorque*rpm*Math.PI/30),
            motor?0:solvedAcReport?solvedSlipPower:Math.max(0,appliedTorque*(Math.abs(sourceRpm)-Math.abs(rpm))*Math.PI/30));
    }
    @Override public void remove(){rotorBehaviour.remove();super.remove();}
    @Override protected void read(CompoundTag t,boolean client){super.read(t,client);motor=t.getBoolean("IEDMotorMode")||!t.contains("IEDMotorMode")&&t.getInt("ScrollValue")==1;currentRedstonePower=t.getByte("Power");if(client){double rpm=t.getDouble("IEDSourceVisualRPM");sourceRpm=Double.isFinite(rpm)&&Math.abs(rpm)<=30000?rpm:0;}}
    @Override protected void write(CompoundTag t,boolean client){super.write(t,client);t.putBoolean("IEDMotorMode",motor);t.putByte("Power",(byte)currentRedstonePower);if(client)t.putDouble("IEDSourceVisualRPM",sourceRpm);}
}
