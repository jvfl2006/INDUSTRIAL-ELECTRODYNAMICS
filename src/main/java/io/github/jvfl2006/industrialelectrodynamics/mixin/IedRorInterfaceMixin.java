package io.github.jvfl2006.industrialelectrodynamics.mixin;

import com.hbm_m.api.redstoneoverradio.IRORInteractive;
import com.hbm_m.api.redstoneoverradio.IRORValueProvider;
import io.github.jvfl2006.industrialelectrodynamics.base.IedBaseBlockEntity;
import io.github.jvfl2006.industrialelectrodynamics.IedRorBridge;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Make IED machines appear directly to ORIGINAL HBM Radio Torch Reader and
 * Controller without changing their GUI, protocol or radio network.
 * Applying this mixin is conditional on the actual HBM runtime API.
 */
@Mixin(value=IedBaseBlockEntity.class,remap=false)
public abstract class IedRorInterfaceMixin implements IRORValueProvider,IRORInteractive {
    @Override public String[] getFunctionInfo(){
        return IedRorBridge.functions((IedBaseBlockEntity)(Object)this);
    }
    @Override public String provideRORValue(String name){
        return IedRorBridge.read((IedBaseBlockEntity)(Object)this,name);
    }
    @Override public String runRORFunction(String name,String[] params){
        return IedRorBridge.command((IedBaseBlockEntity)(Object)this,name,params);
    }
}
