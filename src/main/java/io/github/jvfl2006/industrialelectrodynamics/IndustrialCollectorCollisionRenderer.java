package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

/** Invisible server-authoritative collision envelope, not a drawn model. */
final class IndustrialCollectorCollisionRenderer extends EntityRenderer<IndustrialCollectorCollisionEntity> {
    IndustrialCollectorCollisionRenderer(EntityRendererProvider.Context c){super(c);}
    @Override public ResourceLocation getTextureLocation(IndustrialCollectorCollisionEntity entity){
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
