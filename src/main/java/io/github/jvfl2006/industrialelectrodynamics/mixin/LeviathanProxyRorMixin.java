package io.github.jvfl2006.industrialelectrodynamics.mixin;

import com.hbm_m.api.redstoneoverradio.IRORInteractive;
import com.hbm_m.api.redstoneoverradio.IRORValueProvider;
import io.github.jvfl2006.industrialelectrodynamics.IedRorBridge;
import io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.LeviathanProxyEntity;
import org.spongepowered.asm.mixin.Mixin;

/** A HBM torch on any generated Leviathan casing cell reads the supervisor. */
@Mixin(value=LeviathanProxyEntity.class,remap=false)
public abstract class LeviathanProxyRorMixin implements IRORValueProvider,IRORInteractive {
    private LeviathanProxyEntity ied$rorCore(){
        return (LeviathanProxyEntity)(Object)this;
    }
    @Override public String[] getFunctionInfo(){
        var core=ied$rorCore().assemblyController();
        return core==null?new String[0]:IedRorBridge.functions(core);
    }
    @Override public String provideRORValue(String name){
        var core=ied$rorCore().assemblyController();
        return core==null?null:IedRorBridge.read(core,name);
    }
    @Override public String runRORFunction(String name,String[] params){
        var core=ied$rorCore().assemblyController();
        return core==null?"Exception: IED Leviathan supervisor offline":IedRorBridge.command(core,name,params);
    }
}
