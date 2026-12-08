package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
/** End-to-end solver/graph checkpoint test, independent of Minecraft block ticks. */
class GeneratorNativeIntegrationTest {
    static UUID id(int n){return new UUID(0,n);}
    static EmbeddedPermanentGrid.Terminal t(int n,int port){return new EmbeddedPermanentGrid.Terminal(id(n),port);}
    static EmbeddedPermanentGrid.Cable c(int n,int a,int ap,int b,int bp){return new EmbeddedPermanentGrid.Cable(id(n),t(a,ap),t(b,bp),.01);}
    static CompoundTag envelope(String name,CompoundTag state){var root=new CompoundTag();root.put(name,state);return root;}
    static EmbeddedPermanentGrid.Device device(int n,String type,CompoundTag state){return new EmbeddedPermanentGrid.Device(id(n),new BlockPos(n,64,0).asLong(),type,state);}
    @Test void ordinaryGameChainThroughConversionTransformationAndDistributionSurvivesCheckpoint(){
        // Low-voltage Minecraft integration, not a physical machine design.
        var excitation=new CompoundTag();excitation.putBoolean("Enabled",true);excitation.putBoolean("EarthReference",false);
        excitation.putDouble("DC",15);excitation.putDouble("RMS",0);excitation.putDouble("Hz",0);excitation.putDouble("Phase",0);excitation.putDouble("Resistance",.1);excitation.putDouble("TripAmps",1000);
        var winding=new CompoundTag();winding.putDouble("resistance",7.5);
        var transformer=new CompoundTag();transformer.putInt("p",100);transformer.putInt("s",100);transformer.putInt("segments",12);transformer.putBoolean("formed",true);
        var coils=new net.minecraft.nbt.ListTag();
        for(int i=0;i<2;i++){var n=new CompoundTag();n.putInt("sign",1);n.putBoolean("secondary",i==1);n.putInt("sections",1);n.putLong("pos",new BlockPos(i+20,64,0).asLong());coils.add(n);}
        transformer.put("coils",coils);
        var distribution=new CompoundTag();for(String k:List.of("heat","stress","fuseHeat","loss","insulationWear"))distribution.putDouble(k,0);
        distribution.putDouble("limit",GridKind.LAB_EXTENDED_TERMINAL.rating);
        var load=new CompoundTag();load.putDouble("temperature",20);load.putDouble("dissipated",0);load.putDouble("damage",0);load.putDouble("resistance",100);
        try(var grid=new EmbeddedPermanentGrid()){
            grid.importAll(List.of(device(1,"source",envelope("IEDSource",excitation)),
                device(2,EmbeddedGeneratorDevices.WINDING,envelope("IEDGenerator",winding)),
                device(3,EmbeddedGeneratorDevices.COMMUTATOR,new CompoundTag()),
                device(4,"converter:LAB_EXTENDED_INVERTER_SINGLE",new CompoundTag()),
                device(5,"supervisor",envelope("IEDSupervisor",transformer)),
                device(6,"grid:LAB_EXTENDED_TERMINAL",envelope("IEDGrid",distribution)),
                device(7,"RESISTOR_BENCH",envelope("IEDDevice",load)),
                device(8,"QUALITY_RECORDER",new CompoundTag())),
                List.of(c(10,1,0,2,0),c(11,1,1,2,1),c(12,3,0,4,0),c(13,3,1,4,1),
                    c(14,4,2,5,0),c(15,4,3,5,1),c(16,5,2,6,0),c(17,6,1,7,0),c(18,7,1,5,3),
                    c(19,7,0,8,0),c(20,7,1,8,1)));
            // Warm the existing excitation fixture before enabling conversion.
            for(int t=0;t<20;t++)grid.tick(t,128);
            var cfg=new CompoundTag();cfg.putDouble("volts",12);cfg.putDouble("hz",50);cfg.putBoolean("enabled",true);
            grid.configureFamily(id(4),cfg);
            for(int tick=20;tick<100;tick++){
                grid.clearGeneratorSamples();grid.generatorDrive(id(3),120,1,grid.generatorField(id(2)),.5);grid.tick(tick,128);
                assertTrue(grid.allIslandsConvergedLastTick(),"game chain tick "+tick);
            }
            var converter=grid.livePanel(id(4));assertTrue(converter.getBoolean("enabled"),converter.toString());
            assertTrue(converter.getDouble("inputJ")>0,converter.toString());
            assertTrue(converter.getDouble("outputJ")>0,converter.toString());
            assertTrue(converter.getDouble("outputJ")<=converter.getDouble("inputJ")+1e-6);
            var tx=grid.livePanel(id(5));assertTrue(tx.getBoolean("formed"));assertTrue(tx.getDouble("copperLossJ")>0);
            var meter=grid.livePanel(id(8));assertTrue(meter.getBoolean("measured"),meter.toString());
            assertTrue(meter.getDouble("vrms")>0);
            assertTrue(grid.deviceState(id(7)).getCompound("IEDDevice").getDouble("dissipated")>0);
            var saved=grid.save();
            try(var restored=EmbeddedPermanentGrid.restore(saved)){
                assertEquals(8,restored.status().devices());assertEquals(11,restored.status().cables());
                assertEquals(converter.getDouble("outputJ"),restored.livePanel(id(4)).getDouble("outputJ"));
                assertEquals(tx.getDouble("copperLossJ"),restored.livePanel(id(5)).getDouble("copperLossJ"));
                assertFalse(restored.livePanel(id(8)).getBoolean("measured"));
                assertEquals(meter.getCompound("qualityHistory"),restored.livePanel(id(8)).getCompound("qualityHistory"));
                var stop=new CompoundTag();stop.putBoolean("stop",true);restored.configureFamily(id(4),stop);
                for(int tick=100;tick<105;tick++){restored.clearGeneratorSamples();restored.tick(tick,128);}
                assertTrue(restored.allIslandsConvergedLastTick());
                assertFalse(restored.livePanel(id(4)).getBoolean("enabled"));
            }
        }
    }
    @Test void excitationDriveLoadAndRestart(){
        var src=new CompoundTag();src.putBoolean("Enabled",true);src.putBoolean("EarthReference",false);
        src.putDouble("DC",15);src.putDouble("RMS",0);src.putDouble("Hz",0);src.putDouble("Phase",0);src.putDouble("Resistance",.1);src.putDouble("TripAmps",1000);
        var winding=new CompoundTag();winding.putDouble("resistance",7.5);
        var armature=new CompoundTag();armature.putDouble("resistance",.5);
        var load=new CompoundTag();load.putDouble("temperature",20);load.putDouble("dissipated",0);load.putDouble("damage",0);load.putDouble("resistance",100);
        try(var grid=new EmbeddedPermanentGrid()){
            grid.importAll(List.of(device(1,"source",envelope("IEDSource",src)),device(2,EmbeddedGeneratorDevices.WINDING,envelope("IEDGenerator",winding)),
                    device(3,EmbeddedGeneratorDevices.COMMUTATOR,envelope("IEDGenerator",armature)),device(4,"RESISTOR_BENCH",envelope("IEDDevice",load))),
                List.of(c(10,1,0,2,0),c(11,1,1,2,1),c(12,3,0,4,0),c(13,3,1,4,1)));
            for(int tick=0;tick<30;tick++){
                grid.clearGeneratorSamples();grid.generatorDrive(id(3),120,1,grid.generatorField(id(2)),.5);grid.tick(tick,64);
            }
            assertTrue(grid.allIslandsConvergedLastTick());assertTrue(grid.generatorField(id(2))>5);
            assertTrue(grid.voltage(t(4,0),t(4,1)).orElseThrow()>40);
            assertTrue(grid.generatorReaction(id(3))<0);
            try(var restored=EmbeddedPermanentGrid.restore(grid.save())){
                assertEquals(4,restored.status().devices());assertEquals(4,restored.status().cables());
                for(int tick=30;tick<40;tick++){restored.clearGeneratorSamples();restored.tick(tick,64);}
                assertEquals(0,restored.voltage(t(4,0),t(4,1)).orElseThrow(),1e-5);
                assertTrue(restored.generatorField(id(2))>5);
            }
        }
    }
}
