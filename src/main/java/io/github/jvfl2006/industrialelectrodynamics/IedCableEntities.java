package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Additive registry: old powergrid:hanging_wire entities remain readable. */
public final class IedCableEntities {
    public static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,IndustrialElectrodynamics.MOD_ID);
    public static final RegistryObject<EntityType<NativeHangingCableEntity>> NATIVE_HANGING=TYPES.register("native_hanging_cable",
        ()->EntityType.Builder.<NativeHangingCableEntity>of(NativeHangingCableEntity::new,MobCategory.MISC)
            .sized(.6f,1.8f).clientTrackingRange(8).updateInterval(3)
            .build(IndustrialElectrodynamics.MOD_ID+":native_hanging_cable"));
    // Internal physics shape for one visually 5x4x3 block. Not an item,
    // not a world block and never a second electrical solver device.
    static final RegistryObject<EntityType<IndustrialCollectorCollisionEntity>> COLLECTOR_COLLIDER=
        TYPES.register("industrial_collector_collision",()->
            EntityType.Builder.<IndustrialCollectorCollisionEntity>of(
                IndustrialCollectorCollisionEntity::new,MobCategory.MISC)
                .sized(5f,4f).clientTrackingRange(8).updateInterval(20)
                .build(IndustrialElectrodynamics.MOD_ID+":industrial_collector_collision"));
    private IedCableEntities(){}
}
