package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EmbeddedCableThermalTest {
    static UUID id(long n){return new UUID(0,n);}
    static EmbeddedPermanentGrid.Terminal t(long n,int i){return new EmbeddedPermanentGrid.Terminal(id(n),i);}
    static EmbeddedPermanentGrid make(){
        var s=new CompoundTag();s.putBoolean("Enabled",true);s.putBoolean("EarthReference",false);
        s.putDouble("DC",240);s.putDouble("RMS",0);s.putDouble("Hz",0);s.putDouble("Phase",0);
        s.putDouble("Resistance",.25);s.putDouble("TripAmps",1000);
        var st=new CompoundTag();st.put("IEDSource",s);
        var r=new CompoundTag();r.putDouble("temperature",20);r.putDouble("dissipated",0);r.putDouble("damage",0);r.putDouble("resistance",10);
        var rt=new CompoundTag();rt.put("IEDDevice",r);
        var g=new EmbeddedPermanentGrid();
        g.importAll(List.of(new EmbeddedPermanentGrid.Device(id(1),0,"source",st),
            new EmbeddedPermanentGrid.Device(id(2),1,"RESISTOR_BENCH",rt)),
            List.of(new EmbeddedPermanentGrid.Cable(id(3),t(1,0),t(2,0),.25),
                new EmbeddedPermanentGrid.Cable(id(4),t(1,1),t(2,1),.25)));
        return g;
    }
    static RemoteCableThermal.State initial(double capacity,int limit){
        return new RemoteCableThermal.State(CableProfile.IED_COPPER_16_INSULATED,100,20,capacity,0,20,100,0,limit,false,false);
    }
    @Test void matchesOriginalRemoteModelAndPersists(){
        try(var g=make()){
            var expected=initial(100,5);
            g.attachThermal(id(3),expected);g.attachThermal(id(4),expected);
            for(int tick=0;tick<20;tick++){
                g.tick(tick,8,true);
                var sample=g.lastThermalSample(id(3));
                expected=RemoteCableThermal.advance(expected,sample.map(EmbeddedPermanentGrid.CableSample::amps).orElse(0d),.05,true);
                assertEquals(expected,g.cableThermal(id(3)).orElseThrow());
                assertEquals(expected.temperature(),g.cableThermal(id(4)).orElseThrow().temperature(),1e-7);
            }
            assertTrue(expected.temperature()>20);
            try(var restored=EmbeddedPermanentGrid.restore(g.save())){
                assertEquals(expected,restored.cableThermal(id(3)).orElseThrow());
                assertTrue(restored.lastThermalSample(id(3)).isEmpty());
            }
        }
    }
    @Test void disabledHeatingAndConductorFailure(){
        try(var g=make()){
            var start=initial(.001,1);g.attachThermal(id(3),start);
            for(int i=0;i<10;i++)g.tick(i,8,false);
            assertEquals(start,g.cableThermal(id(3)).orElseThrow());
            for(int i=10;i<20;i++)g.tick(i,8,true);
            var failed=g.cableThermal(id(3)).orElseThrow();
            assertTrue(failed.insulationFailed());assertTrue(failed.conductorFailed());
            assertEquals(RemoteCableThermal.OPEN_R,failed.resistance());
            try(var restored=EmbeddedPermanentGrid.restore(g.save())){
                assertTrue(restored.cableThermal(id(3)).orElseThrow().conductorFailed());
                restored.disconnect(id(3));
                assertThrows(IllegalArgumentException.class,()->restored.cableThermal(id(3)));
            }
        }
    }
    @Test void rejectsInvalidThermalData(){
        var tag=EmbeddedCableThermal.save(initial(100,5));tag.remove("Capacity");
        assertThrows(IllegalArgumentException.class,()->EmbeddedCableThermal.load(tag));
    }
}
