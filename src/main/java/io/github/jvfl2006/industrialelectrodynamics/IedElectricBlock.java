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
// IED owns the Minecraft block superclass; PG interfaces remain transitional.
package io.github.jvfl2006.industrialelectrodynamics;

import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.base.ITerminalPlacement;
import org.patryk3211.powergrid.electricity.base.ElectricBehaviour;

import com.google.common.collect.ImmutableMap;
import com.simibubi.create.foundation.block.IBE;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.patryk3211.powergrid.advancements.PGAdvancementBehaviour;
import org.patryk3211.powergrid.config.ResistanceValues;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public abstract class IedElectricBlock extends Block implements IElectric {
    private IedTerminalCollection terminals = null;
    private ImmutableMap<BlockState, VoxelShape> outlines = null;

    public IedElectricBlock(Properties settings) {
        super(settings);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if(level instanceof net.minecraft.server.level.ServerLevel server&&NativeAuthorityRuntime.durableOwns(server)){
            if(level.getBlockEntity(pos) instanceof IedElectricBlockEntity view)NativeAuthorityRuntime.placed(server,view);
            return;
        }
        PGAdvancementBehaviour.setPlacedBy(level, pos, placer);
    }

    protected void setTerminalCollection(IedTerminalCollection terminals) {
        this.terminals = terminals;
        var mapper = terminals.shapeMapper();
        if(mapper != null)
            outlines = getShapeForEachState(mapper);
    }

    @Override
    public void onRemove(BlockState state, Level world, BlockPos pos, BlockState newState, boolean moved) {
        if(!state.is(newState.getBlock())&&world instanceof net.minecraft.server.level.ServerLevel server&&NativeAuthorityRuntime.durableOwns(server)
                &&world.getBlockEntity(pos) instanceof IedElectricBlockEntity view)NativeAuthorityRuntime.removing(server,view);
        IBE.onRemove(state, world, pos, newState);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        if(outlines != null)
            return outlines.get(state);
        return super.getShape(state, world, pos, context);
    }

    @Override
    public ITerminalPlacement terminal(BlockState state, int index) {
        return LegacyTerminalAdapter.single(nativeTerminal(state,index));
    }
    public IedTerminalBox nativeTerminal(BlockState state,int index){
        return terminals==null?null:terminals.get(state,index);
    }
    @Override public int terminalIndexAt(BlockState state,net.minecraft.world.phys.Vec3 point){
        for(int i=0;i<terminalCount();i++){
            var t=nativeTerminal(state,i);
            if(t!=null&&t.check(point))return i;
        }
        return -1;
    }
    @Override public ITerminalPlacement terminalAt(BlockState state,net.minecraft.world.phys.Vec3 point){
        return terminal(state,terminalIndexAt(state,point));
    }

    @Override
    public int terminalCount() {
        if(terminals != null)
            return terminals.count();
        return 0;
    }

    @Override public InteractionResult onWire(BlockState state,UseOnContext context){
        var result=IedCablePlacement.use(this,state,context);
        return result!=null?result:IElectric.super.onWire(state,context);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        var result = IElectric.super.onWrenched(state, context);
        if(result == InteractionResult.SUCCESS && !context.getLevel().isClientSide)
            refreshConnectionEntities(context.getLevel(), context.getClickedPos());
        return result;
    }

    public static void refreshConnectionEntities(Level world, BlockPos pos) {
        var behaviour = BlockEntityBehaviour.get(world, pos, ElectricBehaviour.TYPE);
        if(behaviour != null) {
            behaviour.refreshConnectionEntities();
        }
    }

    public float resistance() {
        return ResistanceValues.get(this);
    }

    public float resistance(String suffix) {
        return ResistanceValues.get(this, suffix);
    }
}
