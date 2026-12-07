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

import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.CenteredSideValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import com.simibubi.create.foundation.gui.AllIcons;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.apache.commons.lang3.mutable.MutableFloat;
import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.IRotorAssemblyPart;
import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.rotor.RotorBehaviour;

import java.util.List;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.CreateStressCalibration;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.RotationalDynamics;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.infrastructure.config.AllConfigs;


public class GeneratorClutchBlockEntity extends GeneratingKineticBlockEntity implements RotorBehaviour.IForceSource {
    protected RotorBehaviour rotorBehaviour;

    private ScrollOptionBehaviour<ClutchMode> mode;

    private int currentRedstonePower;

    public float load;
    private float motorLoad;
    private float transmittedTorqueNm;
    private boolean recalculateStress = false;
    private int generatedSpeed;
    private int prevRedstoneOut;

    public GeneratorClutchBlockEntity(BlockEntityType<?> typeIn, BlockPos pos, BlockState state) {
        super(typeIn, pos, state);
        currentRedstonePower = 0;
        setLazyTickRate(10);
    }

    public void changeMode() {
        transmittedTorqueNm=0;
        load=0;
        recalculateStress=true;
        if(level!=null && !level.isClientSide && hasNetwork()) {
            var network = getOrCreateNetwork();
            network.remove(this);
            if(mode.get() == ClutchMode.GENERATOR)
                generatedSpeed = 0;
            network.add(this);
            updateGeneratedRotation();
        }
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        rotorBehaviour = new RotorBehaviour(this, ((IRotorAssemblyPart) getBlockState().getBlock()).getInertia(), 0);
        rotorBehaviour.forceSource(this);
        rotorBehaviour.setChangeCallback(this::assemblyChanged);
        behaviours.add(rotorBehaviour);

        mode = new ScrollOptionBehaviour<>(ClutchMode.class, net.minecraft.network.chat.Component.translatable("industrialelectrodynamics.gui.clutch_mode"), this, new Box());
        mode.setValue(0);
        mode.withCallback(i -> changeMode());
        behaviours.add(mode);
    }

    private void assemblyChanged() {
        recalculateStress = true;
    }

    private float couplingStrength() {
        return Mth.clamp((15-currentRedstonePower)/15f,0,1);
    }

    private float nominalTorqueNm() {
        return (float)CreateStressCalibration.torqueForImpact(stressSum()*couplingStrength());
    }

    @Override
    public float sourceForce(float velocity) {
        if(mode.get()!=ClutchMode.GENERATOR || getSpeed()==0 || !hasNetwork()) return 0;
        float nominal=nominalTorqueNm();
        if(!IRotate.StressImpact.isEnabled()) return nominal;
        var network=getOrCreateNetwork();
        if(!network.members.containsKey(this)) return 0;
        float own=network.members.getOrDefault(this,0f);
        double allowed=CreateStressCalibration.availableTorque(capacity,stress,own,getTheoreticalSpeed());
        return (float)Math.min(nominal,Math.max(0,allowed*.999999));
    }

    @Override
    public float forceSpeed() {
        return mode.get()==ClutchMode.GENERATOR ? getSpeed() : 0;
    }

    @Override
    public void receiveAppliedTorque(float torqueNm,float maximumNm) {
        if(mode.get()!=ClutchMode.GENERATOR) return;
        transmittedTorqueNm=Float.isFinite(torqueNm)?Math.abs(torqueNm):0;
        float nominal=nominalTorqueNm();
        load=nominal>0 ? Mth.clamp(transmittedTorqueNm/nominal,0,1):0;
        if(level!=null&&!level.isClientSide&&hasNetwork()) {
            var network=getOrCreateNetwork();
            if(network.members.containsKey(this)) {
                float impact=calculateStressApplied();
                if(Math.abs(network.members.get(this)-impact)>1e-5f)
                    network.updateStressFor(this,impact);
            }
        }
    }

    public void updateStrength(int receivedRedstonePower) {
        if(currentRedstonePower != receivedRedstonePower) {
            currentRedstonePower = receivedRedstonePower;
            if(couplingStrength()==0){transmittedTorqueNm=0;load=0;}
            recalculateStress = true;
        }
    }

    @Override
    public float getGeneratedSpeed() {
        return generatedSpeed;
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if(mode.get() == ClutchMode.MOTOR && !level.isClientSide) {
            var newSpeed = (int) rotorBehaviour.getAngularVelocity();
            // Max speed constraints.
            int limit=Math.min(RotorBehaviour.getMaxRotationSpeed(),AllConfigs.server().kinetics.maxRotationSpeed.get());
            newSpeed=Mth.clamp(newSpeed,-limit,limit);
            if(couplingStrength()==0) newSpeed=0;

            // Update speed from average power.
            if(newSpeed != generatedSpeed) {
                generatedSpeed = newSpeed;
                updateGeneratedRotation();
            }
        }
    }

    @Override
    public void updateFromNetwork(float maxStress, float currentStress, int networkSize) {
        super.updateFromNetwork(maxStress, currentStress, networkSize);
        motorLoad = maxStress == 0 ? 0 : currentStress / maxStress;
    }

    @Override
    public void onSpeedChanged(float previousSpeed) {
        super.onSpeedChanged(previousSpeed);
        if(hasNetwork())
            updateFromNetwork(capacity, stress, getOrCreateNetwork().getSize());
    }

    public int getRedstoneOutput() {
        float load = getLoad();
        return Mth.floor(load * 14.0f) + (load > 0.001 ? 1 : 0);
    }

    public float getLoad() {
        float load;
        if(mode.get() == ClutchMode.MOTOR) {
            load = this.motorLoad;
        } else {
            load = this.load;
        }
        return load;
    }

    @Override
    public void tick() {
        super.tick();
        if(recalculateStress) {
            if(hasNetwork() && !level.isClientSide) {
                var network = getOrCreateNetwork();
                network.updateStressFor(this, calculateStressApplied());
                network.updateCapacityFor(this, calculateAddedStressCapacity());
                notifyUpdate();
            }
            recalculateStress = false;
        }
        if(level!=null && !level.isClientSide && mode.get()==ClutchMode.GENERATOR &&
            (getSpeed()==0 || couplingStrength()==0 || !rotorBehaviour.assemblyReady())) {
            receiveAppliedTorque(0,0);
        }
        if(level!=null && !level.isClientSide && mode.get()==ClutchMode.MOTOR &&
            rotorBehaviour.assemblyReady() && rotorBehaviour.getInertia()>0 && getSpeed()!=0) {
            // Create supplies the total load fraction; draw the corresponding SI torque
            // from this rotor. The rotor's stored energy is not an infinite source.
            double maxTorque=CreateStressCalibration.torqueForImpact(
                Mth.clamp(motorLoad,0,1)*lastCapacityProvided);
            double brake=RotationalDynamics.brakeTorque(
                RotationalDynamics.radiansPerSecond(rotorBehaviour.getAngularVelocity()),
                rotorBehaviour.getInertia(),maxTorque,RotationalDynamics.GAME_TICK_SECONDS);
            rotorBehaviour.applyTickForce((float)brake);
        }
        if(getRedstoneOutput() != prevRedstoneOut) {
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
            prevRedstoneOut = getRedstoneOutput();
        }
    }

    @Override
    protected void write(CompoundTag compound, boolean clientPacket) {
        super.write(compound, clientPacket);
        compound.putByte("Power", (byte) currentRedstonePower);
        if(generatedSpeed != 0)
            compound.putInt("GeneratedSpeed", generatedSpeed);
        if(clientPacket && mode.get() == ClutchMode.MOTOR) {
            compound.putFloat("MotorLoad", motorLoad);
        }
    }

    @Override
    protected void read(CompoundTag compound, boolean clientPacket) {
        super.read(compound, clientPacket);
        currentRedstonePower = compound.getByte("Power");
        if(compound.contains("GeneratedSpeed")) {
            generatedSpeed = compound.getInt("GeneratedSpeed");
        } else {
            generatedSpeed = 0;
        }
        if(clientPacket && mode.get() == ClutchMode.MOTOR) {
            motorLoad = compound.getFloat("MotorLoad");
        }
    }

    public float stressSum() {
        if (rotorBehaviour == null) return 0;
        var totalImpact = new MutableFloat(0.0f);
        rotorBehaviour.forEachSegment(segment ->
                totalImpact.add(segment.nominalStressImpact())
        );
        return totalImpact.getValue();
    }

    @Override
    public float calculateStressApplied() {
        if(mode != null && mode.get() == ClutchMode.GENERATOR) {
            this.lastStressApplied = (float)CreateStressCalibration.impactForTorque(
                Math.min(transmittedTorqueNm,nominalTorqueNm()));
            return lastStressApplied;
        } else {
            this.lastStressApplied=0;
            return 0;
        }
    }

    @Override
    public float calculateAddedStressCapacity() {
        if(mode != null && mode.get() == ClutchMode.MOTOR) {
            this.lastCapacityProvided = stressSum()*couplingStrength();
            return lastCapacityProvided;
        } else {
            this.lastCapacityProvided=0;
            return 0;
        }
    }

    @Override
    public void remove() {
        super.remove();
        rotorBehaviour.remove();
    }

    public enum ClutchMode implements INamedIconOptions {
        GENERATOR, MOTOR;

        @Override
        public AllIcons getIcon() {
            return switch(this) {
                case GENERATOR -> AllIcons.I_ROTATE_CCW;
                case MOTOR -> AllIcons.I_PLAY;
            };
        }

        @Override
        public String getTranslationKey() {
            return switch(this) {
                case GENERATOR -> "industrialelectrodynamics.gui.clutch_mode.generator";
                case MOTOR -> "industrialelectrodynamics.gui.clutch_mode.motor";
            };
        }
    }

    public static class Box extends CenteredSideValueBoxTransform {
        public Box() {
            super((state, dir) -> state.getValue(GeneratorClutchBlock.FACING).getAxis() != dir.getAxis());
        }
    }
}
