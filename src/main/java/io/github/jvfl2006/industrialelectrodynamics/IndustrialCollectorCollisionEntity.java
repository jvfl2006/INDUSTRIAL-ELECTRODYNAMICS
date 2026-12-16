package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.network.NetworkHooks;

/**
 * An invisible collision-only ENTITY automatically owned by ONE placed block.
 * It does not register an item, a block, a solver node or a control panel.
 * Needed because vanilla voxel collision scanning only visits the one real
 * block position and ignores distant parts of a 5m-wide BlockEntityRenderer.
 */
final class IndustrialCollectorCollisionEntity extends Entity {
    IndustrialCollectorCollisionEntity(EntityType<? extends IndustrialCollectorCollisionEntity> type,
                                       Level level){
        super(type,level);
        setNoGravity(true);
        setInvisible(true);
        setInvulnerable(true);
    }
    private BlockPos master(){return BlockPos.containing(getX(),getY(),getZ());}
    @Override protected void defineSynchedData(){}
    @Override protected void readAdditionalSaveData(CompoundTag t){}
    @Override protected void addAdditionalSaveData(CompoundTag t){}
    @Override public boolean shouldBeSaved(){return false;}
    @Override public boolean isPickable(){return false;}
    @Override public boolean isPushable(){return false;}
    @Override public boolean canBeCollidedWith(){return true;}
    @Override public boolean canCollideWith(Entity other){return other!=this;}
    @Override public boolean isAttackable(){return false;}
    @Override public void tick(){
        super.tick();
        BlockPos pos=master();
        if(!level().hasChunkAt(pos))return;
        var state=level().getBlockState(pos);
        if(!(state.getBlock() instanceof GeneratorElectricalBlock.AcPickup pickup)
            ||!pickup.industrial) {
            if(!level().isClientSide)discard();
            return;
        }
        setBoundingBox(IndustrialCollectorGeometry.bounds(
            state.getValue(GeneratorElectricalBlock.AXIS)).move(pos));
    }
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket(){
        return NetworkHooks.getEntitySpawningPacket(this);
    }
    static void ensure(ServerLevel level,BlockPos master){
        var state=level.getBlockState(master);
        if(!(state.getBlock() instanceof GeneratorElectricalBlock.AcPickup pickup)
            ||!pickup.industrial)return;
        AABB bounds=IndustrialCollectorGeometry.bounds(
            state.getValue(GeneratorElectricalBlock.AXIS)).move(master);
        var existing=level.getEntitiesOfClass(IndustrialCollectorCollisionEntity.class,
            bounds.inflate(.6),entity->entity.master().equals(master)&&!entity.isRemoved());
        if(!existing.isEmpty())return;
        var collider=new IndustrialCollectorCollisionEntity(
            IedCableEntities.COLLECTOR_COLLIDER.get(),level);
        collider.setPos(master.getX()+.5,master.getY(),master.getZ()+.5);
        collider.setBoundingBox(bounds);
        level.addFreshEntity(collider);
    }
}
