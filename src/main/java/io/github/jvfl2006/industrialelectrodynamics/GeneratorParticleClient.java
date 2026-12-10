package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
/** Native variants of the Power Grid spark and magnetization visuals. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class GeneratorParticleClient {
    @SubscribeEvent public static void register(RegisterParticleProvidersEvent e){
        e.registerSpriteSet(GeneratorParticles.SPARK.get(),s->new Provider(s,false));
        e.registerSpriteSet(GeneratorParticles.MAGNETIZATION.get(),s->new Provider(s,true));
    }
    private record Provider(SpriteSet sprites,boolean magnetic) implements ParticleProvider<SimpleParticleType>{
        public Particle createParticle(SimpleParticleType type,ClientLevel world,double x,double y,double z,double vx,double vy,double vz){
            return IedClientSettings.sparks()?new Effect(world,x,y,z,vx,vy,vz,sprites,magnetic):null;
        }
    }
    private static final class Effect extends TextureSheetParticle {
        private final boolean magnetic;
        Effect(ClientLevel w,double x,double y,double z,double vx,double vy,double vz,SpriteSet sprites,boolean magnetic){
            super(w,x,y,z);this.magnetic=magnetic;setSprite(sprites.get(w.random));
            xd=vx;yd=vy;zd=vz;hasPhysics=!magnetic;gravity=0;friction=.97f;
            lifetime=magnetic?20:2+w.random.nextInt(3);quadSize=magnetic?.16f:.10f+w.random.nextFloat()*.10f;
            if(!magnetic){rCol=1;gCol=1;bCol=.3f+w.random.nextFloat()*.3f;}
        }
        @Override protected int getLightColor(float tick){return magnetic?super.getLightColor(tick):0xF000F0;}
        @Override public ParticleRenderType getRenderType(){return ParticleRenderType.PARTICLE_SHEET_OPAQUE;}
        @Override public void tick(){if(magnetic){xd=(random.nextFloat()-.5)*.05;yd=(random.nextFloat()-.5)*.05;zd=(random.nextFloat()-.5)*.05;}super.tick();if(magnetic)quadSize=.25f*Math.max(0,1-(float)age/lifetime);}
    }
}
