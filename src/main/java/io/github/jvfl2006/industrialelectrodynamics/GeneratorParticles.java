package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.registries.*;
final class GeneratorParticles {
    static final DeferredRegister<net.minecraft.core.particles.ParticleType<?>> TYPES=DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES,IndustrialElectrodynamics.MOD_ID);
    static final RegistryObject<SimpleParticleType> SPARK=TYPES.register("generator_spark",()->new SimpleParticleType(false));
    static final RegistryObject<SimpleParticleType> MAGNETIZATION=TYPES.register("magnetization",()->new SimpleParticleType(false));
}
