package io.github.jvfl2006.industrialelectrodynamics.mixin;

import java.util.List;
import java.util.Set;
import net.minecraftforge.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Early-launch optional HBM integration gate.
 *
 * IMPORTANT: Never use Class.forName/loadClass on a Minecraft Block subtype here!
 * Calling it during mixin PREPARE can define net.minecraft.world.level.block.Block
 * before PuzzlesLib and other mods have prepared their Block-targeted mixins.
 *
 * Forge already knows which mods have been discovered at this stage. Query that
 * metadata instead of loading/linking classes from HBM.
 */
public final class IedRorMixinPlugin implements IMixinConfigPlugin {
    @Override public void onLoad(String packageName) {}
    @Override public String getRefMapperConfig(){return null;}

    private static boolean isHbmInstalled() {
        try {
            var discovered = FMLLoader.getLoadingModList();
            return discovered != null && discovered.getModFileById("hbm_m") != null;
        } catch (RuntimeException | LinkageError unavailable) {
            // During an incomplete discovery phase, fail closed: optional mixins
            // are skipped rather than defining a vanilla Block class prematurely.
            return false;
        }
    }

    @Override public boolean shouldApplyMixin(String target,String name) {
        if(name.endsWith("HbmBoxDuctConnectionMixin")
                || name.endsWith("IedRorInterfaceMixin")
                || name.endsWith("LeviathanProxyRorMixin")
                || name.endsWith("HbmVirtualRttyMixin"))
            return isHbmInstalled();
        return true;
    }
    @Override public void acceptTargets(Set<String> targets,Set<String> others){}
    @Override public List<String> getMixins(){return null;}
    @Override public void preApply(String target,ClassNode targetClass,String mixin,IMixinInfo info){}
    @Override public void postApply(String target,ClassNode targetClass,String mixin,IMixinInfo info){}
}
