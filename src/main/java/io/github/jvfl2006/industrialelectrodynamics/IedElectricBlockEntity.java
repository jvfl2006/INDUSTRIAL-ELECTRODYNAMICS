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
// Adapted from pinned PowerGrid v0.6.2 (d681ac986adb92553ed4177c57e2e02bedb01672); Apache-2.0.
// IED owns the entity superclass and tick lifecycle; legacy electrical behaviour remains a compatibility adapter.
package io.github.jvfl2006.industrialelectrodynamics;

import org.patryk3211.powergrid.electricity.base.IElectricEntity;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;
import org.patryk3211.powergrid.electricity.base.ThermalBehaviour;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.advancements.PGAdvancementBehaviour;
import org.patryk3211.powergrid.advancements.PowerGridAdvancement;
import org.patryk3211.powergrid.collections.ModdedAdvancements;
import org.patryk3211.powergrid.electricity.sim.AbstractElectricWire;
import org.patryk3211.powergrid.utility.sound.SoundScapes;

import java.util.List;

public abstract class IedElectricBlockEntity extends IedDeviceBlockEntity implements IElectricEntity {
    protected ElectricBehaviour electricBehaviour;
    @Nullable
    protected ThermalBehaviour thermalBehaviour;

    private float power;

    public IedElectricBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override final String nativeDeviceType(){return DeviceIdentity.type(this);}
    @Override final java.util.UUID nativeDeviceToken(){return DeviceIdentity.token(this);}
    @Override final net.minecraft.nbt.CompoundTag captureNativeInitialState(){return DeviceStateCapture.capture(this,null);}

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        electricBehaviour = specifyElectricBehaviour();
        if(electricBehaviour != null) {
            behaviours.add(electricBehaviour);
        }

        thermalBehaviour = specifyThermalBehaviour();
        if(thermalBehaviour != null) {
            behaviours.add(thermalBehaviour);
            registerAwardables(behaviours, ModdedAdvancements.BLOW_UP);
        }
    }

    public ElectricBehaviour specifyElectricBehaviour() {
        return new IedElectricBehaviour(this);
    }

    @Nullable
    public ThermalBehaviour specifyThermalBehaviour() {
        return null;
    }

    protected void applyPower(@Nullable AbstractElectricWire wire) {
        if(wire != null)
            power += wire.power();
        if(thermalBehaviour != null)
            thermalBehaviour.applyWirePower(wire);
    }

    @Override
    public void tick() {
        if(NativeAuthorityRuntime.suppressed(level))return;
        if(!level.isClientSide || isVirtual())
            electricalTick();
        super.tick();
        if(level.isClientSide) {
            tickAudio();
        }
        power = 0;
        WorldDischargeEngine.observe(this);
    }

    public void electricalTick() {

    }

    public boolean isNoisy() {
        return true;
    }

    public void tickAudio() {
        if(!isNoisy() || thermalBehaviour == null)
            return;
        var percent = power / thermalBehaviour.maxPower();
        SoundScapes.play(SoundScapes.AmbienceGroup.HUM, worldPosition, 1, percent);
    }

    public ElectricBehaviour getElectricBehaviour() {
        return electricBehaviour;
    }

    @Override
    public void remove() {
        super.remove();
        if(electricBehaviour != null) {
            electricBehaviour.remove();
        }
    }

    public void registerAwardables(List<BlockEntityBehaviour> behaviours, PowerGridAdvancement... advancements) {
        for(var behaviour : behaviours) {
            if(behaviour instanceof PGAdvancementBehaviour ab) {
                ab.add(advancements);
                return;
            }
        }
        behaviours.add(new PGAdvancementBehaviour(this, advancements));
    }

    public void award(PowerGridAdvancement advancement) {
        var behaviour = getBehaviour(PGAdvancementBehaviour.TYPE);
        if(behaviour != null)
            behaviour.awardPlayer(advancement);
    }

    public void awardIfNear(PowerGridAdvancement advancement, int range) {
        var behaviour = getBehaviour(PGAdvancementBehaviour.TYPE);
        if(behaviour != null)
            behaviour.awardPlayerIfNear(advancement, range);
    }
}
