package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import io.github.jvfl2006.industrialelectrodynamics.battery.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CellPackNativeIntegrationTest {
    static UUID id(long n){return new UUID(0,n);}
    static EmbeddedPermanentGrid.Terminal t(long n,int i){return new EmbeddedPermanentGrid.Terminal(id(n),i);}
    static EmbeddedPermanentGrid.Device d(long n,String type,CompoundTag state){return new EmbeddedPermanentGrid.Device(id(n),new BlockPos((int)n,64,0).asLong(),type,state);}
    static EmbeddedPermanentGrid.Cable cable(long n,long a,int at,long b,int bt,double r){return new EmbeddedPermanentGrid.Cable(id(n),t(a,at),t(b,bt),r);}
    static CompoundTag resistor(){var root=new CompoundTag();var c=new CompoundTag();c.putDouble("temperature",20);c.putDouble("dissipated",0);c.putDouble("damage",0);c.putDouble("resistance",100);root.put("IEDDevice",c);return root;}
    static CompoundTag source(){var root=new CompoundTag();var c=new CompoundTag();c.putBoolean("Enabled",true);c.putBoolean("EarthReference",false);c.putDouble("DC",24);c.putDouble("RMS",0);c.putDouble("Hz",0);c.putDouble("Phase",0);c.putDouble("Resistance",.25);c.putDouble("TripAmps",1000);root.put("IEDSource",c);return root;}
    @Test void allCellCaseIdentitiesAndRegistrationGeometryAgree(){
        int variants=0;
        for(var kind:LabKind.values())if(kind.cellBattery()){
            variants++;var layout=LargeEquipmentLayout.of(kind.id);var enclosure=kind.cellEnclosure();
            assertNotNull(layout);assertEquals(enclosure.width,layout.width);assertEquals(enclosure.height,layout.height);assertEquals(enclosure.depth,layout.depth);
            var model=EmbeddedPersistentGridDevice.create(kind.name(),new CompoundTag());assertEquals(kind.cellChemistry().name(),model.livePanel(false).getString("chemistry"));assertFalse(model.livePanel(false).getBoolean("configured"));
        }
        assertEquals(42,variants);
    }
    @Test void cellPackDischargesThroughNativeGraphAndRestores(){
        try(var g=new EmbeddedPermanentGrid()){
            var design=CellPackDesign.auto(BatteryChemistry.LFP,LeadAcidDesign.Case.COMPACT,4,1,5,50,false);
            var pack=new EmbeddedCellPackDevice(BatteryChemistry.LFP,design.enclosure(),new CompoundTag());
            pack.setDesign(design,false,true);
            var soc=new CompoundTag();soc.putDouble("creativeSoc",.5);pack.configure(soc,true,true,false);
            g.importAll(List.of(d(1,"CELL_LFP_COMPACT",pack.snapshot()),d(2,"RESISTOR_BENCH",resistor())),
                List.of(cable(11,1,0,2,0,.01),cable(12,1,1,2,1,.01)));
            for(int k=0;k<20;k++)g.tick(k,128);
            var observation=g.observeDevice(id(1));assertEquals("cell_battery_lfp_compact",observation.kind());
            assertTrue(observation.numbers().get("soc_fraction")<.5);
            assertTrue(observation.numbers().get("terminal_J")>0);
            assertTrue(g.voltage(t(2,0),t(2,1)).orElseThrow()>10);
            try(var restored=EmbeddedPermanentGrid.restore(g.save())){assertEquals(g.deviceState(id(1)),restored.deviceState(id(1)));}
        }
    }
    @Test void nativeChargerFeedsPassiveLoadAndReportsMeasurements(){
        try(var g=new EmbeddedPermanentGrid()){
            var charger=new CompoundTag();var model=new CellChargerModel(CellChargerModel.Rating.BENCH);
            var config=new CompoundTag();config.putString("chemistry","LFP");config.putInt("series",4);config.putInt("parallel",1);config.putDouble("amps",20);config.putBoolean("enabled",true);
            model.configure(config);model.write(charger);
            g.importAll(List.of(d(1,"source",source()),d(2,"cell_charger:BENCH",charger),d(3,"RESISTOR_BENCH",resistor())),
                List.of(cable(11,1,0,2,0,.01),cable(12,1,1,2,1,.01),cable(13,2,2,3,0,.01),cable(14,2,3,3,1,.01)));
            for(int k=0;k<80;k++)g.tick(k,128);
            var observation=g.observeDevice(id(2));assertEquals("cell_charger_bench",observation.kind());assertEquals(4,observation.terminalCount());
            assertTrue(observation.numbers().get("output_J")>0);assertTrue(observation.numbers().get("input_J")>=observation.numbers().get("output_J"));
            assertTrue(g.voltage(t(3,0),t(3,1)).orElseThrow()>10);
            try(var restored=EmbeddedPermanentGrid.restore(g.save())){assertEquals(g.deviceState(id(2)),restored.deviceState(id(2)));}
        }
    }
}
