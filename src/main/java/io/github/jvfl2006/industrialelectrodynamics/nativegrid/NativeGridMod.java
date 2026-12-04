package io.github.jvfl2006.industrialelectrodynamics.nativegrid;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

/** Standalone Forge target: intentionally no legacy IED/PG classes on its classpath. */
@Mod(NativeGridMod.MOD_ID)
public final class NativeGridMod {
    public static final String MOD_ID="iednative";
    public NativeGridMod(){
        var bus=FMLJavaModLoadingContext.get().getModEventBus();
        NativeRegistry.BLOCKS.register(bus);NativeRegistry.ITEMS.register(bus);
        NativeRegistry.BLOCK_ENTITIES.register(bus);NativeRegistry.TABS.register(bus);
        NativeCableNetwork.init();
    }
}
