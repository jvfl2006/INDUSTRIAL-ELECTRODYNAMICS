package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.nbt.CompoundTag;
import org.patryk3211.powergrid.electricity.base.IElectricEntity.CircuitBuilder;
final class PersistentTeslaDevice extends PersistentGridDevice.Built {
    final TeslaGridModel model;
    PersistentTeslaDevice(CompoundTag state){super(state);model=new TeslaGridModel(saved,false);}
    void build(CircuitBuilder nativeBuilder){
        var b=new PowerGridCircuitAccess(nativeBuilder);
        b.setTerminalCount(2);b.addWire(new TeslaInputWire(b.terminalNode(0),b.terminalNode(1),model.input));
    }
    void endTick(long tick){model.endTick();}
    CompoundTag apiPanel(){return model.panel();}
    CompoundTag snapshot(){return model.snapshot(saved);}
}
