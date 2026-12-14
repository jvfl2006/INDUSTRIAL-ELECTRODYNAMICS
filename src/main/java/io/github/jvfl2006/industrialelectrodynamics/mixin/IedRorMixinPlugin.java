package io.github.jvfl2006.industrialelectrodynamics.mixin;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Prevents referencing HBM runtime types on worlds without HBM installed. */
public final class IedRorMixinPlugin implements IMixinConfigPlugin {
    @Override public void onLoad(String packageName) {}
    @Override public String getRefMapperConfig(){return null;}
    @Override public boolean shouldApplyMixin(String target,String name){
        if(name.endsWith("HbmBoxDuctConnectionMixin")) {
            try {
                Class.forName("com.hbm_m.block.network.BoxDuctBlock",false,
                    IedRorMixinPlugin.class.getClassLoader());
                return true;
            }catch(ClassNotFoundException|LinkageError error){return false;}
        }
        if(!name.endsWith("IedRorInterfaceMixin")&&!name.endsWith("LeviathanProxyRorMixin"))return true;
        try {
            ClassLoader loader=IedRorMixinPlugin.class.getClassLoader();
            Class.forName("com.hbm_m.api.redstoneoverradio.IRORValueProvider",false,loader);
            Class.forName("com.hbm_m.api.redstoneoverradio.IRORInteractive",false,loader);
            return true;
        }catch(ClassNotFoundException|LinkageError error){return false;}
    }
    @Override public void acceptTargets(Set<String> targets,Set<String> others){}
    @Override public List<String> getMixins(){return null;}
    @Override public void preApply(String target,ClassNode targetClass,String mixin,IMixinInfo info){}
    @Override public void postApply(String target,ClassNode targetClass,String mixin,IMixinInfo info){}
}
