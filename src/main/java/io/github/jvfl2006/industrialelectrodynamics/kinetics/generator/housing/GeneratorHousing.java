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
// Modified for IED: native namespace and registry injection.
package io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.housing;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.winding.IWindingConnectable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class GeneratorHousing extends io.github.jvfl2006.industrialelectrodynamics.IedDeviceBlock implements IWindingConnectable, io.github.jvfl2006.industrialelectrodynamics.base.IedEntityBlock<io.github.jvfl2006.industrialelectrodynamics.GeneratorHousingEntity> {
    public static final EnumProperty<Direction> HORIZONTAL_FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty UP = BlockStateProperties.UP;

    private static final VoxelShape SHAPE = box(1, 1, 1, 15, 15, 15);

    private final java.util.function.Supplier<? extends Block> vertical;
    private final java.util.function.Supplier<net.minecraft.world.level.block.entity.BlockEntityType<? extends io.github.jvfl2006.industrialelectrodynamics.GeneratorHousingEntity>> entityType;
    public GeneratorHousing(Properties settings, java.util.function.Supplier<? extends Block> vertical, java.util.function.Supplier<net.minecraft.world.level.block.entity.BlockEntityType<? extends io.github.jvfl2006.industrialelectrodynamics.GeneratorHousingEntity>> entityType) {
        super(settings);
        this.vertical = vertical;
        this.entityType=entityType;
    }

    @Override public Class<io.github.jvfl2006.industrialelectrodynamics.GeneratorHousingEntity> getBlockEntityClass(){return io.github.jvfl2006.industrialelectrodynamics.GeneratorHousingEntity.class;}
    @Override public net.minecraft.world.level.block.entity.BlockEntityType<? extends io.github.jvfl2006.industrialelectrodynamics.GeneratorHousingEntity> getBlockEntityType(){return entityType.get();}
    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HORIZONTAL_FACING, UP);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        var facing = ctx.getHorizontalDirection();
        var up = (ctx.getClickLocation().y - ctx.getClickedPos().getY()) > 0.5f;
        return defaultBlockState().setValue(HORIZONTAL_FACING, facing).setValue(UP, up);
    }

    @Override
    public boolean canConnect(BlockState state, Direction side) {
        if(side.getAxis() == Direction.Axis.Y) {
            var up = state.getValue(UP);
            return (up && side == Direction.UP) ||
                   (!up && side == Direction.DOWN);
        } else {
            return side == state.getValue(HORIZONTAL_FACING);
        }
    }

    @Override
    public Direction getOtherSide(BlockState state, Direction sideIn) {
        if(sideIn.getAxis() == Direction.Axis.Y) {
            return state.getValue(HORIZONTAL_FACING);
        } else {
            return state.getValue(UP) ? Direction.UP : Direction.DOWN;
        }
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rot) {
        return state.setValue(HORIZONTAL_FACING, rot.rotate(state.getValue(HORIZONTAL_FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirrorIn) {
        return state.rotate(mirrorIn.getRotation(state.getValue(HORIZONTAL_FACING)));
    }

}
