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
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class GeneratorClutchBlockEntity extends IedBaseBlockEntity implements RotorBehaviour.IForceSource {
    protected RotorBehaviour rotorBehaviour;
    private boolean motor;
    private int currentRedstonePower,previousSignal;
    private float load,appliedTorque;
    private double sourceRpm,availableSourceTorque,governedTorque,governedTarget,lastVisualRpm=Double.NaN;
    private float sourceAngle;
    private double temperature=25,slipJ,slipW,sourceW,rotorW;
    private boolean thermalTrip;
    private io.github.jvfl2006.industrialelectrodynamics.physics.IndustrialClutch rating(){return ((GeneratorClutchBlock)getBlockState().getBlock()).rating();}
    public float sourceVisualAngle(float partial){
        if(motor)return rotorBehaviour.getAngle()+rotorBehaviour.getAngularVelocity()*.3f*partial;
        return (float)((sourceAngle+sourceRpm*.3*Math.max(0,Math.min(1,partial)))%360);
    }
    private NativeMechanicalTransmission.Link link;
    public GeneratorClutchBlockEntity(BlockEntityType<?> t,BlockPos p,BlockState s){super(t,p,s);}
    @Override public void addBehaviours(List<IedEntityBehaviour> b){
        rotorBehaviour=new RotorBehaviour(this,(float)rating().inertia,0);rotorBehaviour.forceSource(this);b.add(rotorBehaviour);
    }
    public void rebuildRotor(){if(level!=null&&!level.isClientSide&&rotorBehaviour!=null)rotorBehaviour.checkConnectivity(null);}
    public void updateStrength(int p){currentRedstonePower=Math.max(0,Math.min(15,p));setChanged();}
    public void toggleMode(){motor=!motor;load=0;appliedTorque=0;notifyUpdate();}
    private double nominalTorque(){
        return rating().capacity(currentRedstonePower,thermalTrip);
    }
    private NativeMechanicalTransmission.Link resolve(){
        return NativeMechanicalTransmission.resolve(level,worldPosition,getBlockState().getValue(GeneratorClutchBlock.FACING));
    }
    @Override public float forceSpeed(){
        link=resolve();
        // A finite-inertia shaft is a genuine two-way coupling regardless of
        // the legacy clutch motor/generator UI mode. Ordinary one-way sources
        // retain their historical behavior.
        if(motor&&(link==null||link.coupledInertia()<=0))link=null;
        var drive=link==null?MechanicalEndpoint.Drive.OFF:link.drive();
        sourceRpm=drive.rpm();availableSourceTorque=Double.isFinite(drive.torqueLimitNm())?Math.max(0,drive.torqueLimitNm()):0;
        if(!Double.isFinite(sourceRpm)||Math.abs(sourceRpm)>30000)return 0;
        governedTarget=sourceRpm;governedTorque=0;
        if(link!=null&&link.coupledInertia()<=0&&link.governor()!=null){var command=link.governor().regulate(rotorBehaviour.getAngularVelocity(),sourceRpm,Math.min(nominalTorque(),availableSourceTorque),appliedTorque);
            governedTarget=command.targetRpm();governedTorque=command.torqueLimit();
        }
        return (float)governedTarget;
    }
    @Override public double coupledInertia(){return link==null||thermalTrip?0:link.coupledInertia();}
    @Override public float sourceForce(float velocity){
        if(link==null)return 0;
        if(link.coupledInertia()>0)return (float)nominalTorque();
        if(motor)return 0;
        if(link.governor()!=null)return (float)governedTorque;
        return (float)rating().transmittedLimit(currentRedstonePower,thermalTrip,availableSourceTorque);
    }
    @Override public void receiveAppliedTorque(float torque,float limit){
        if(motor&&(link==null||link.coupledInertia()<=0))return;
        appliedTorque=Math.abs(torque);double nominal=nominalTorque();load=nominal>0?(float)Math.min(1,appliedTorque/nominal):0;
        double dt=.05,end=RotationalDynamics.radiansPerSecond(rotorBehaviour.getAngularVelocity());
        double rotorInertia=rotorBehaviour.getInertia();
        double start=end-torque*dt/rotorInertia;
        double input=RotationalDynamics.radiansPerSecond(sourceRpm);
        if(link!=null&&link.coupledInertia()>0){
            double sourceInertia=link.coupledInertia();
            double genDelta=.5*rotorInertia*(end*end-start*start);
            link.coupledTorque(torque,sourceRpm,dt);
            double nextRpm=link.coupledRpm();
            double sourceEnd=RotationalDynamics.radiansPerSecond(nextRpm);
            double sourceDelta=.5*sourceInertia*(sourceEnd*sourceEnd-input*input);
            // Dissipated slip work includes gearbox losses and clutch acceleration.
            double heat=Math.max(0,-genDelta-sourceDelta);
            if(!Double.isFinite(heat))throw new IllegalStateException("nonfinite clutch loss");
            slipJ+=heat;slipW=heat/dt;sourceW=-sourceDelta/dt;rotorW=genDelta/dt;
            temperature=rating().heat(temperature,heat);
            if(temperature>=rating().tripC)thermalTrip=true;
            sourceRpm=nextRpm;setChanged();return;
        }
        double clutchInput=link!=null&&link.governor()!=null?RotationalDynamics.radiansPerSecond(governedTarget):input;
        double heat=io.github.jvfl2006.industrialelectrodynamics.physics.IndustrialClutch.slipWork(torque,clutchInput,start,end,dt);
        double governorHeat=io.github.jvfl2006.industrialelectrodynamics.physics.IndustrialClutch.slipWork(torque,input,start,end,dt)-heat;
        slipJ+=heat;slipW=heat/dt;sourceW=torque*input;rotorW=torque*(start+end)*.5;
        temperature=rating().heat(temperature,heat);
        if(temperature>=rating().tripC)thermalTrip=true;
        if(link!=null){link.draw(appliedTorque,sourceRpm);
            if(link.governor()!=null)link.governor().governorSlip(Math.max(0,governorHeat));
        }
        setChanged();
    }
    public int getRedstoneOutput(){return Math.min(15,(int)Math.ceil(load*15));}
    @Override public void tick(){
        super.tick();
        if(level==null)return;
        if(level.isClientSide){
            sourceAngle=(float)((sourceAngle+sourceRpm*.3)%360);return;
        }
        currentRedstonePower=level.getBestNeighborSignal(worldPosition);
        temperature=rating().cool(temperature,.05);
        // Rearm only after cooling and explicit full disengagement.
        if(thermalTrip&&temperature<rating().tripC-30&&currentRedstonePower==15)thermalTrip=false;
        if(motor||!rotorBehaviour.assemblyReady()||thermalTrip){slipW=0;sourceW=0;rotorW=0;if(thermalTrip){appliedTorque=0;load=0;}}
        setChanged();
        if(motor&&rotorBehaviour.assemblyReady()&&(resolve()==null||resolve().coupledInertia()<=0)){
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
    public String timelineDiagnostic(){
        var out=new StringBuilder("clutch=").append(rating().name())
            .append(" pos=").append(worldPosition.toShortString()).append(" motor=").append(motor)
            .append(" source_rpm=").append(sourceRpm).append(" rotor_rpm=").append(rotorBehaviour.getAngularVelocity())
            .append(" inertia_kgm2=").append(rotorBehaviour.getInertia())
            .append(" applied_Nm=").append(appliedTorque).append(" source_limit_Nm=").append(availableSourceTorque)
            .append(" clutch_limit_Nm=").append(nominalTorque()).append(" shared_source_inertia_kgm2=").append(coupledInertia()).append(" redstone=").append(currentRedstonePower)
            .append(" source_W=").append(sourceW).append(" rotor_W=").append(rotorW)
            .append(" slip_W=").append(slipW).append(" slip_J=").append(slipJ)
            .append(" temperature_C=").append(temperature).append(" thermal_trip=").append(thermalTrip);
        if(link!=null)out.append(" ratio=").append(link.ratio()).append(" transmission_efficiency=").append(link.efficiency())
            .append(" endpoint={").append(link.endpoint().diagnostic()).append("}");
        return out.toString();
    }
    public String report(){
        double rpm=rotorBehaviour.getAngularVelocity();
        return String.format(Locale.ROOT,"%s | %.0f -> %.1f RPM | torque %.0f / source %.0f / clutch %.0f Nm | slip %.1f kW | %.1f C%s",
            motor?"Motor":"Generator",sourceRpm,rpm,appliedTorque,motor?nominalTorque():availableSourceTorque,rating().torqueNm,
            motor?0:slipW/1000,temperature,thermalTrip?" | THERMAL TRIP":"");
    }
    @Override public void remove(){rotorBehaviour.remove();super.remove();}
    @Override protected void read(CompoundTag t,boolean client){super.read(t,client);motor=t.getBoolean("IEDMotorMode")||!t.contains("IEDMotorMode")&&t.getInt("ScrollValue")==1;currentRedstonePower=t.getByte("Power");temperature=t.contains("IEDClutchTemperature")?t.getDouble("IEDClutchTemperature"):25;if(!Double.isFinite(temperature)||temperature<25)temperature=25;slipJ=t.getDouble("IEDClutchSlipJ");if(!Double.isFinite(slipJ)||slipJ<0)slipJ=0;thermalTrip=t.getBoolean("IEDClutchThermalTrip")||temperature>=rating().tripC;if(client){double rpm=t.getDouble("IEDSourceVisualRPM");sourceRpm=Double.isFinite(rpm)&&Math.abs(rpm)<=30000?rpm:0;}}
    @Override protected void write(CompoundTag t,boolean client){super.write(t,client);t.putBoolean("IEDMotorMode",motor);t.putByte("Power",(byte)currentRedstonePower);t.putDouble("IEDClutchTemperature",temperature);t.putDouble("IEDClutchSlipJ",slipJ);t.putBoolean("IEDClutchThermalTrip",thermalTrip);if(client)t.putDouble("IEDSourceVisualRPM",sourceRpm);}
}
