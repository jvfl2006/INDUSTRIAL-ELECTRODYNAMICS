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
// Modified for IED: native namespace, registry injection and native comparator output.
package io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.clutch;

import io.github.jvfl2006.industrialelectrodynamics.base.*;
import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.IRotorAssemblyPart;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

public class GeneratorClutchBlock extends Block implements IedEntityBlock<GeneratorClutchBlockEntity>,IRotorAssemblyPart {
    public static final DirectionProperty FACING=BlockStateProperties.FACING;
    public static final BooleanProperty POWERED=BlockStateProperties.POWERED;
    private static final IedVoxelShaper SHAPER=IedVoxelShaper.forHorizontal(Shapes.or(
        box(0,0,0,16,16,10),box(4,4,10,12,12,16)),Direction.NORTH)
        .withVerticalShapes(Shapes.or(box(0,6,0,16,16,16),box(4,0,4,12,6,12)),
                            Shapes.or(box(0,0,0,16,10,16),box(4,10,4,12,16,12)));
    private final java.util.function.Supplier<BlockEntityType<? extends GeneratorClutchBlockEntity>> type;
    public GeneratorClutchBlock(Properties p,java.util.function.Supplier<BlockEntityType<? extends GeneratorClutchBlockEntity>> type){
        super(p);this.type=type;registerDefaultState(defaultBlockState().setValue(FACING,Direction.NORTH).setValue(POWERED,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACING,POWERED);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext c){
        Direction facing=c.getClickedFace().getOpposite();
        for(Direction d:Direction.values()){
            var n=c.getLevel().getBlockState(c.getClickedPos().relative(d));
            if(n.getBlock() instanceof IRotorAssemblyPart a&&a.canConnect(n,d.getOpposite())){facing=d.getOpposite();break;}
        }
        return defaultBlockState().setValue(FACING,facing).setValue(POWERED,c.getLevel().hasNeighborSignal(c.getClickedPos()));
    }
    @Override public VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext c){return SHAPER.get(s.getValue(FACING));}
    @Override public boolean canConnect(BlockState s,Direction d){return s.getValue(FACING)==d.getOpposite();}
    @Override public float getInertia(){return .1f;}
    @Override public Class<GeneratorClutchBlockEntity> getBlockEntityClass(){return GeneratorClutchBlockEntity.class;}
    @Override public BlockEntityType<? extends GeneratorClutchBlockEntity> getBlockEntityType(){return type.get();}
    @Override public BlockState rotate(BlockState s,Rotation r){return s.setValue(FACING,r.rotate(s.getValue(FACING)));}
    @Override public BlockState mirror(BlockState s,Mirror m){return rotate(s,m.getRotation(s.getValue(FACING)));}
    @Override public void neighborChanged(BlockState s,Level l,BlockPos p,Block b,BlockPos other,boolean moving){
        if(l.isClientSide)return;
        boolean powered=l.hasNeighborSignal(p);
        if(powered!=s.getValue(POWERED))l.setBlock(p,s.setValue(POWERED,powered),UPDATE_CLIENTS|UPDATE_KNOWN_SHAPE);
        withBlockEntityDo(l,p,e->{e.updateStrength(l.getBestNeighborSignal(p));e.rebuildRotor();});
    }
    @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand hand,BlockHitResult hit){
        if(!player.getItemInHand(hand).isEmpty())return InteractionResult.PASS;
        if(!l.isClientSide&&getBlockEntity(l,p)!=null){var e=getBlockEntity(l,p);if(player.isShiftKeyDown()&&player.mayBuild())e.toggleMode();player.displayClientMessage(Component.literal(e.report()),true);}
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
    @Override public boolean hasAnalogOutputSignal(BlockState s){return true;}
    @Override public int getAnalogOutputSignal(BlockState s,Level l,BlockPos p){return getBlockEntityOptional(l,p).map(GeneratorClutchBlockEntity::getRedstoneOutput).orElse(0);}
}
