package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class LeadChargerModelTest {
    static CompoundTag settings(){
        var t=new CompoundTag();t.putDouble("volts",14.4);t.putDouble("floatV",13.6);t.putDouble("amps",20);t.putBoolean("enabled",true);return t;
    }
    @Test void energyAccountingAndRestoration(){
        var m=new LeadChargerModel();m.configure(settings());
        double dt=.001;
        assertEquals(0,m.prepare(dt).limit());
        m.finish(dt,true,24,0,0,0);
        var p=m.prepare(dt);assertTrue(p.inputAmps()>0);assertEquals(0,p.limit());
        m.finish(dt,true,24,10,0,0);
        double stored=m.panelData().getDouble("storedJ");assertEquals(24*10*dt,stored,1e-9); // efficiency is charged on export, not buffer input
        var next=m.prepare(dt);assertTrue(next.limit()>0);
        double outputJ=12*Math.min(next.limit(),1)*dt;
        m.finish(dt,true,24,10,12,-Math.min(next.limit(),1));
        var panel=m.panelData();
        assertEquals(stored+24*10*dt-outputJ/.92,panel.getDouble("storedJ"),1e-9);
        assertEquals(outputJ*(1/.92-1),panel.getDouble("lossJ"),1e-9);
        var data=new CompoundTag();m.writeState(data);
        var restored=new LeadChargerModel();restored.readState(data);
        var round=new CompoundTag();restored.writeState(round);assertEquals(data,round);
        assertFalse(restored.panelData().getBoolean("measured"));
        assertEquals(m.prepare(dt),restored.prepare(dt),"restoration must retain input feedback and control stage");
    }
    @Test void applyingIdenticalSettingsPreservesAcceptedControlHistory(){
        var m=new LeadChargerModel();m.configure(settings());m.prepare(.001);m.finish(.001,true,24,0,0,0);
        var before=new CompoundTag();m.writeState(before);
        m.configure(settings());
        var after=new CompoundTag();m.writeState(after);assertEquals(before,after);
    }
    @Test void noInputNoFreeOutputAndBadInputLatchesFault(){
        var m=new LeadChargerModel();m.configure(settings());
        for(int j=0;j<20;j++){assertEquals(0,m.prepare(.001).limit());m.finish(.001,true,0,0,0,0);}
        assertEquals(0,m.panelData().getDouble("storedJ"));
        m.prepare(.001);m.finish(.001,true,-24,0,0,0);
        assertEquals("REVERSED INPUT",m.panelData().getString("fault"));
        assertFalse(m.panelData().getBoolean("enabled"));
    }
    @Test void nativeCatalogueRecognizesFourTerminalCharger(){
        var m=new LeadChargerModel();m.configure(settings());var t=new CompoundTag();m.writeState(t);
        assertEquals(4,EmbeddedPersistentGridDevice.terminals("lead_charger"));
        var nativeModel=EmbeddedPersistentGridDevice.create("lead_charger",t);
        assertEquals(t,nativeModel.snapshot());
    }
}
