package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class DcDcMachineTest {
    static UUID id(long n){return new UUID(0,n);}
    static EmbeddedPermanentGrid.Device device(long id,String type,String key,CompoundTag value){var t=new CompoundTag();t.put(key,value);return new EmbeddedPermanentGrid.Device(id(id),new BlockPos((int)id,64,0).asLong(),type,t);}
    static EmbeddedPermanentGrid.Cable cable(long id,long a,int at,long b,int bt){return new EmbeddedPermanentGrid.Cable(id(id),new EmbeddedPermanentGrid.Terminal(id(a),at),new EmbeddedPermanentGrid.Terminal(id(b),bt),.02);}
    @Test void bothRatingsTransferOnlyFundedEnergyAndPersist(){
        for(var rating:DcDcMachine.Rating.values()){
            var src=new CompoundTag();src.putBoolean("Enabled",true);src.putDouble("DC",24);src.putBoolean("EarthReference",false);src.putDouble("RMS",0);src.putDouble("Hz",0);src.putDouble("Phase",0);src.putDouble("Resistance",.25);src.putDouble("TripAmps",100);
            var cfg=new CompoundTag();cfg.putBoolean("enabled",true);cfg.putDouble("target",12);cfg.putDouble("amps",5);cfg.putDouble("watts",100);
            var resistance=new CompoundTag();resistance.putDouble("temperature",20);resistance.putDouble("dissipated",0);resistance.putDouble("damage",0);resistance.putDouble("resistance",10);
            try(var grid=new EmbeddedPermanentGrid()){
                grid.importAll(List.of(device(1,"source","IEDSource",src),device(2,"dc_dc:"+rating,"IEDDcDc",cfg),device(3,"RESISTOR_BENCH","IEDDevice",resistance)),List.of(cable(11,1,0,2,0),cable(12,1,1,2,1),cable(13,2,2,3,0),cable(14,2,3,3,1)));
                for(int t=0;t<60;t++){grid.tick(t,128);assertFalse(grid.suspended(id(2)),rating+" tick="+t+" "+grid.numericalDiagnostic(id(2)));}
                var p=grid.livePanel(id(2));assertTrue(p.getDouble("outputJ")>0);assertTrue(p.getDouble("inputJ")>0);
                assertEquals(p.getDouble("inputJ")+p.getDouble("absorbedJ"),p.getDouble("outputJ")+p.getDouble("lossJ")+p.getDouble("buffer"),1e-5);
                assertTrue(p.getDouble("vout")>0&&p.getDouble("vout")<=12.001);
                try(var restored=EmbeddedPermanentGrid.restore(grid.save())){
                    for(int t=60;t<75;t++){restored.tick(t,128);assertFalse(restored.suspended(id(2)),rating+" reload tick="+t+" "+restored.numericalDiagnostic(id(2)));}
                    var after=restored.livePanel(id(2));assertTrue(after.getDouble("outputJ")>p.getDouble("outputJ"));
                    assertEquals(after.getDouble("inputJ")+after.getDouble("absorbedJ"),after.getDouble("outputJ")+after.getDouble("lossJ")+after.getDouble("buffer"),1e-5);
                }
            }
        }
    }
}
