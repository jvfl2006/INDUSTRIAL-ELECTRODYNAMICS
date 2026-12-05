package io.github.jvfl2006.industrialelectrodynamics;

import java.util.Objects;
import java.util.function.Function;
import java.util.function.BiFunction;
import net.minecraft.world.item.Item;
import io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile;

/** Registry IDs and catalog stay independent of the cable implementation.
 * Batch C must supply the native factories before PG becomes optional. */
final class IedCableItemFactories {
    private record Backend(Function<Item.Properties,Item> legacy,BiFunction<Item.Properties,CableProfile,Item> industrial){}
    private static volatile Backend backend;
    private IedCableItemFactories(){}
    static void install(Function<Item.Properties,Item> legacy,BiFunction<Item.Properties,CableProfile,Item> industrial){
        if(backend!=null)throw new IllegalStateException("cable item factories already installed");
        backend=new Backend(Objects.requireNonNull(legacy),Objects.requireNonNull(industrial));
    }
    private static Backend require(){
        var selected=backend;
        if(selected==null)throw new IllegalStateException("cable item implementation unavailable; migration not complete");
        return selected;
    }
    static Item legacy(Item.Properties properties,String id){return NativePreviewPolicy.freshRegistration()?new NativeIndustrialCableItem(properties,NativeCableMaterial.fromItem(new net.minecraft.resources.ResourceLocation("industrialelectrodynamics",id)).profile()):Objects.requireNonNull(require().legacy().apply(properties));}
    static Item industrial(Item.Properties properties,CableProfile profile){return NativePreviewPolicy.freshRegistration()?new NativeIndustrialCableItem(properties,profile):Objects.requireNonNull(require().industrial().apply(properties,profile));}
}
