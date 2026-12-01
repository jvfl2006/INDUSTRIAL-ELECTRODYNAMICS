package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.Level;
final class ElectricalDamage{
 static final ResourceKey<DamageType> SHOCK=key("electric_shock"),ARC=key("arc_flash"),STEP=key("step_voltage");
 private static ResourceKey<DamageType> key(String id){return ResourceKey.create(Registries.DAMAGE_TYPE,new ResourceLocation(IndustrialElectrodynamics.MOD_ID,id));}
 static DamageSource source(Level level,ResourceKey<DamageType> key){return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(key));}
}
