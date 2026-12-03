package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class DM300Keys {
    static final KeyMapping HELP=new KeyMapping("key.ied.dm300.help",GLFW.GLFW_KEY_GRAVE_ACCENT,"key.categories.ied");
    @SubscribeEvent public static void register(RegisterKeyMappingsEvent e){e.register(HELP);}
}
