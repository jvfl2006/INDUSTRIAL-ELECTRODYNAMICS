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
// Modified for IED: native registry injection and rotor parameter access.
package io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.inductionrotor;

import io.github.jvfl2006.industrialelectrodynamics.base.IedEntityBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.rotor.AbstractRotorBlock;

import java.util.List;

public class InductionRotorBlock extends AbstractRotorBlock implements IedEntityBlock<InductionRotorBlockEntity> {
    private final java.util.function.Supplier<BlockEntityType<? extends InductionRotorBlockEntity>> entityType;
    public InductionRotorBlock(Properties properties, java.util.function.Supplier<BlockEntityType<? extends InductionRotorBlockEntity>> entityType) {
        super(properties);
        this.entityType = entityType;
    }

    @Override
    public Class<InductionRotorBlockEntity> getBlockEntityClass() {
        return InductionRotorBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends InductionRotorBlockEntity> getBlockEntityType() {
        return entityType.get();
    }

    @Override
    public float getInertia() {
        return io.github.jvfl2006.industrialelectrodynamics.physics.IndustrialRotorGeometry.segmentInertia(false);
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, BlockPos neighborPos, boolean movedByPiston) {
        withBlockEntityDo(level, pos, InductionRotorBlockEntity::neighborsChanged);
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    public double armatureResistance() { return .5; }
    public boolean large() { return false; }

}
