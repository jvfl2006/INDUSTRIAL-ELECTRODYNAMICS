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
