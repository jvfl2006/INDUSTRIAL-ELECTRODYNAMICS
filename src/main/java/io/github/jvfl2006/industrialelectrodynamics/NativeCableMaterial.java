package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile;
import io.github.jvfl2006.industrialelectrodynamics.visual.CableVisual;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import java.util.UUID;

/** Pinned IED cable data, independent of the legacy WireRegistry.
 * Original texture IDs deliberately retained during compatibility phase. */
public record NativeCableMaterial(CableProfile profile,float thickness,ResourceLocation texture) {
    public static NativeCableMaterial of(CableProfile p){
        float width=switch(p){case IED_COPPER_2_5->.045f;case IED_COPPER_16_INSULATED,IED_COPPER_16_BARE->.075f;case IED_COPPER_70->.1f;case IED_ALUMINIUM_240->.125f;};
        String texture=p.insulated?"insulated_wire":p==CableProfile.IED_ALUMINIUM_240?"iron_wire":"copper_wire";
        return new NativeCableMaterial(p,width,new ResourceLocation("powergrid","textures/special/"+texture+".png"));
    }
    public static NativeCableMaterial fromItem(ResourceLocation id){
        if(!id.getNamespace().equals("industrialelectrodynamics"))throw new IllegalArgumentException("foreign cable item");
        for(var p:CableProfile.values())if(p.id.equals(id.getPath()))return of(p);
        throw new IllegalArgumentException("unknown IED cable "+id);
    }
    public ResourceLocation item(){return new ResourceLocation("industrialelectrodynamics",profile.id);}
    public double horizontal(){return 1.02;}
    public double vertical(){return 1.15;}
    public double itemsPerMetre(){return .5;}
    public double massPerItem(){return profile.thermalCapacity(2);}
    public CableVisual visual(UUID id,Vec3 a,Vec3 b,int color,boolean exposed){
        return new CableVisual(id,a,b,horizontal(),vertical(),thickness,exposed&&profile.insulated?new ResourceLocation("powergrid","textures/special/copper_wire.png"):texture,profile.insulated&&!exposed?color:-1);
    }
}
