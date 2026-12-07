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
// Backend-neutral block geometry and explicit placement/removal hooks extracted from IED.
package io.github.jvfl2006.industrialelectrodynamics;

import com.google.common.collect.ImmutableMap;
import io.github.jvfl2006.industrialelectrodynamics.base.IedEntityBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public abstract class IedDeviceBlock extends Block implements IedTerminalProvider {
    private IedTerminalCollection terminals = null;
    private ImmutableMap<BlockState, VoxelShape> outlines = null;

    protected IedDeviceBlock(Properties settings) {
        super(settings);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if(level instanceof net.minecraft.server.level.ServerLevel server&&NativeAuthorityRuntime.durableOwns(server)){
            if(level.getBlockEntity(pos) instanceof IedDeviceBlockEntity view)NativeAuthorityRuntime.placed(server,view);
            return;
        }

    }

    @Override public void onPlace(BlockState state,Level level,BlockPos pos,BlockState old,boolean moving){
        super.onPlace(state,level,pos,old,moving);
        if(!state.is(old.getBlock())&&level instanceof net.minecraft.server.level.ServerLevel server&&NativeAuthorityRuntime.durableOwns(server))
            NativeAuthorityRuntime.queuePlacement(server,pos);
    }

    protected void setTerminalCollection(IedTerminalCollection terminals) {
        this.terminals = terminals;
        var mapper = terminals.shapeMapper();
        if(mapper != null)
            outlines = getShapeForEachState(mapper);
    }

    @Override
    public void onRemove(BlockState state, Level world, BlockPos pos, BlockState newState, boolean moved) {
        if(!state.is(newState.getBlock())&&world instanceof net.minecraft.server.level.ServerLevel server&&NativeAuthorityRuntime.durableOwns(server)){
            if(world.getBlockEntity(pos) instanceof IedDeviceBlockEntity view)NativeAuthorityRuntime.removing(server,view);
            else NativeAuthorityRuntime.cancelPlacement(server,pos);
        }
        IedEntityBlock.onRemove(state, world, pos, newState);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        if(outlines != null)
            return outlines.get(state);
        return super.getShape(state, world, pos, context);
    }

    public IedTerminalBox nativeTerminal(BlockState state,int index){
        return terminals==null?null:terminals.get(state,index);
    }
    @Override
    public int terminalCount() {
        if(terminals != null)
            return terminals.count();
        return 0;
    }

}
