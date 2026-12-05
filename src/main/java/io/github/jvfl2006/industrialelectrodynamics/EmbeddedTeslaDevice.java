package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.nbt.CompoundTag;

final class EmbeddedTeslaDevice extends EmbeddedPersistentGridDevice.Built {
    final TeslaGridModel model;
    EmbeddedTeslaDevice(CompoundTag state){super(state);model=new TeslaGridModel(saved,true);}
    void build(EmbeddedCircuitAccess b){
        
        b.setTerminalCount(2);b.addWire(new EmbeddedTeslaInputWire(b.terminalNode(0),b.terminalNode(1),model.input));
    }
    void endTick(long tick){model.endTick();}
    CompoundTag apiPanel(){return model.panel();}
    CompoundTag livePanel(boolean wired){return model.livePanel();}
    void configurePanel(CompoundTag t){model.configurePanel(t);}
    CompoundTag snapshot(){return model.snapshot(saved);}
}
