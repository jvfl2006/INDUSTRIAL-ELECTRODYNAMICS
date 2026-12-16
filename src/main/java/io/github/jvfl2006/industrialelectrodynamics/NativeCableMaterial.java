package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile;
import io.github.jvfl2006.industrialelectrodynamics.visual.CableVisual;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import java.util.UUID;

/** Pinned IED cable data, independent of the legacy WireRegistry.
 * Original pinned texture pixels are vendored under the IED namespace. */
public record NativeCableMaterial(CableProfile profile,float thickness,ResourceLocation texture) {
    public static NativeCableMaterial of(CableProfile p){
        float width=switch(p){case IED_COPPER_2_5->.045f;case IED_COPPER_16_INSULATED,IED_COPPER_16_BARE->.075f;case IED_COPPER_70->.1f;case IED_COPPER_70_INSULATED->.115f;case IED_ALUMINIUM_240->.125f;case LEGACY_OVERHEAD_ALUMINIUM->.1f;case LEGACY_HEAVY_COPPER->.125f;case LEGACY_CONTROL_CABLE->.075f;};
        String texture=p.insulated?"insulated_wire":p.material==CableProfile.Material.ALUMINIUM?"iron_wire":"copper_wire";
        return new NativeCableMaterial(p,width,new ResourceLocation("industrialelectrodynamics","textures/special/"+texture+".png"));
    }
    public static NativeCableMaterial fromItem(ResourceLocation id){
        if(!id.getNamespace().equals("industrialelectrodynamics"))throw new IllegalArgumentException("foreign cable item");
        for(var p:CableProfile.values())if(p.id.equals(id.getPath()))return of(p);
        throw new IllegalArgumentException("unknown IED cable "+id);
    }
    public ResourceLocation item(){return new ResourceLocation("industrialelectrodynamics",profile.id);}
    public double horizontal(){return switch(profile){case LEGACY_OVERHEAD_ALUMINIUM->1.03;case LEGACY_CONTROL_CABLE->1.01;default->1.02;};}
    public double vertical(){return switch(profile){case LEGACY_HEAVY_COPPER,LEGACY_CONTROL_CABLE->1.2;default->1.15;};}
    public double itemsPerMetre(){return .5;}
    public double massPerItem(){return profile.thermalCapacity(2);}
    public CableVisual visual(UUID id,Vec3 a,Vec3 b,int color,boolean exposed){
        return new CableVisual(id,a,b,horizontal(),vertical(),thickness,exposed&&profile.insulated?new ResourceLocation("industrialelectrodynamics","textures/special/copper_wire.png"):texture,profile.insulated&&!exposed?color:-1);
    }
}
