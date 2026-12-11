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
// Shared persistent view contract; electrical compatibility is implemented by transitional subclasses.
package io.github.jvfl2006.industrialelectrodynamics;

import java.util.UUID;
import io.github.jvfl2006.industrialelectrodynamics.base.IedBaseBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public abstract class IedDeviceBlockEntity extends IedBaseBlockEntity {
    protected IedDeviceBlockEntity(BlockEntityType<?> type,BlockPos pos,BlockState state){super(type,pos,state);}
    // Dependent views (linked coils, conductors and supervisors) do not own an
    // independent circuit yet. They explicitly remain outside admission.
    String nativeDeviceType(){return null;}
    double legacyElectrodeQuality(){return 0;}
    UUID nativeDeviceToken(){throw new IllegalStateException("view has no independent device identity");}
    void writeNativeInitialState(CompoundTag tag){throw new IllegalStateException("view has no independent device state");}
    PersistentGridFootprint nativeDynamicFootprint(){return null;}
    boolean nativeStructureReady(){return true;}
    final CompoundTag captureNativeInitialState(){return DeviceStateCapture.capture(this,null);}
    final boolean matchesNativeIdentity(UUID id,String type){
        return !isRemoved()&&type!=null&&type.equals(nativeDeviceType())&&id.equals(nativeDeviceToken());
    }
    @Override public void remove(){
        if(level instanceof net.minecraft.server.level.ServerLevel server&&NativeAuthorityRuntime.durableOwns(server))
            NativeAuthorityRuntime.detachResident(server,this);
        super.remove();
    }
    /** Block/chunk/client NBT is a projection of the last verified native
     * checkpoint, not a second source of electrical truth. */
    protected final boolean writeNativeProjection(CompoundTag tag,String key){
        if(!(level instanceof net.minecraft.server.level.ServerLevel server)||!NativeAuthorityRuntime.durableOwns(server))return false;
        var state=NativeAuthorityRuntime.projectedState(server,this);
        if(state.isEmpty())return false; // Not admitted yet; preserve the original local save.
        if(!state.get().contains(key,10))throw new IllegalStateException("missing native device state: "+key);
        tag.put(key,state.get().getCompound(key).copy());return true;
    }
    /** A view-only callback after the single native solve; never tick a legacy model. */
    void nativeVisualTick(net.minecraft.server.level.ServerLevel server,CompoundTag state){
        if(Math.floorMod(server.getGameTime()+worldPosition.asLong(),20)==0){
            setChanged();var block=getBlockState();server.sendBlockUpdated(worldPosition,block,block,2);
        }
    }
    /** Dynamic coils own the geometry of every attached transverse cell.
     * The Forge visibility box must cover that same geometry, not just the
     * anchor's collision shape. This is a client visibility change only. */
    @Override public net.minecraft.world.phys.AABB getRenderBoundingBox(){
        var state=getBlockState();
        if(level!=null&&level.isClientSide&&(state.is(LabRegistry.LINKED_PRIMARY.get())||state.is(LabRegistry.LINKED_SECONDARY.get()))){
            var axis=state.getValue(CoilGeometry.AXIS_DIRECTION);
            int spin=state.getValue(CoilGeometry.PORT_ROTATION);
            int minU=0,minV=0,maxU=1,maxV=1;
            for(var cell:WindingRenderLayout.cells(this)){
                minU=Math.min(minU,cell.u());minV=Math.min(minV,cell.v());
                maxU=Math.max(maxU,cell.u()+1);maxV=Math.max(maxV,cell.v()+1);
            }
            int[] b=PortGeometry.bounds(new int[]{16*minU,0,16*minV,16*maxU,16,16*maxV},axis,spin);
            var pos=getBlockPos();
            return new net.minecraft.world.phys.AABB(pos.getX()+b[0]/16.0,pos.getY()+b[1]/16.0,pos.getZ()+b[2]/16.0,
                pos.getX()+b[3]/16.0,pos.getY()+b[4]/16.0,pos.getZ()+b[5]/16.0).inflate(1.0/16.0);
        }
        return super.getRenderBoundingBox();
    }
    private CompoundTag transformerAudio=new CompoundTag();
    private int transformerAudioAge=100;
    private double lastAudioFrequency;
    private int audioFrequencyMisses;
    final boolean hasTransformerAudio(){return this instanceof NativeSupervisorEntity||this instanceof NativeTransformerEntity;}
    final void updateTransformerAudio(CompoundTag panel){
        var measured=TransformerAcoustics.snapshot(panel,worldPosition);
        if(!measured.isEmpty()){
            lastAudioFrequency=measured.getDouble("frequency");audioFrequencyMisses=0;transformerAudio=measured;
        }else{
            audioFrequencyMisses++;
            transformerAudio=audioFrequencyMisses<=3?TransformerAcoustics.snapshot(panel,worldPosition,lastAudioFrequency):measured;
        }
    }
    final CompoundTag transformerAudio(){return transformerAudioAge<=65?transformerAudio:TransformerAcoustics.SILENT_TAG;}
    @Override public CompoundTag getUpdateTag(){
        var tag=super.getUpdateTag();
        if(hasTransformerAudio())tag.put("IEDTransformerAudio",transformerAudio.copy());
        return tag;
    }
    @Override public void handleUpdateTag(CompoundTag tag){
        super.handleUpdateTag(tag);
        if(hasTransformerAudio()){
            transformerAudio=tag.getCompound("IEDTransformerAudio").copy();
            transformerAudioAge=0;
        }
    }
    @Override public void tick(){
        super.tick();
        if(level!=null&&level.isClientSide&&!isRemoved()&&hasTransformerAudio()){
            transformerAudioAge=Math.min(100,transformerAudioAge+1);
            TransformerAudioHooks.tick(this);
        }
    }
    int visualTurns(){return 100;}
    float visualMotion(float partial){return 0;}
    public void setUnsaved(){
        if(level!=null&&!level.isClientSide)level.blockEntityChanged(worldPosition);
    }
}
