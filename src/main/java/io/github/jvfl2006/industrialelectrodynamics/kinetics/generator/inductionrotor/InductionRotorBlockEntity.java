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
// Modified for IED: native field-provider boundary and shared geometry.
package io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.inductionrotor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.rotor.RotorBlockEntity;
import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.winding.GeneratorFieldProvider;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.GeneratorExcitation;

public class InductionRotorBlockEntity extends RotorBlockEntity {
    public InductionRotorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type,pos,state); }
    public boolean large() { return getBlockState().getBlock() instanceof InductionRotorBlock block && block.large(); }
    @Override protected float damageRadius() { return large() ? 1.3f : .55f; }
    // A future native graph adapter supplies winding readings. No chunk is force-loaded here.
    public double totalField() {
        if(level == null) return 0;
        var axis = getBlockState().getValue(InductionRotorBlock.AXIS);
        boolean large=large();
        double[] fields=new double[large ? 12 : 4];
        int index=0;
        for(Direction dir:Direction.values()) {
            if(dir.getAxis()==axis) continue;
            if(!large) fields[index++]=readField(worldPosition.relative(dir),dir.getAxis());
            else {
                Direction.Axis transverse=null;
                for(Direction.Axis a:Direction.Axis.values()) if(a!=axis && a!=dir.getAxis()) { transverse=a; break; }
                for(int offset=-1;offset<=1;offset++) fields[index++]=readField(worldPosition.relative(dir,2).relative(transverse,offset),dir.getAxis());
            }
        }
        return GeneratorExcitation.rotorField(large,fields);
    }
    private double readField(BlockPos pos,Direction.Axis expectedAxis) {
        if(!level.hasChunkAt(pos)) return 0;
        if(level.getBlockEntity(pos) instanceof GeneratorFieldProvider winding && winding.magneticAxis()==expectedAxis) {
            double field=winding.solvedField();
            return Double.isFinite(field)?field:0;
        }
        return 0;
    }
    public void neighborsChanged() { if(level!=null && !level.isClientSide && rotorBehaviour!=null) rotorBehaviour.checkConnectivity(null); }
}
