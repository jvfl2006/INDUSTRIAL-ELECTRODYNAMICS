package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class EmbeddedInstrumentationTest {
    private static UUID id(long n){return new UUID(0,n);}
    private static EmbeddedPermanentGrid.Terminal t(long n,int i){return new EmbeddedPermanentGrid.Terminal(id(n),i);}
    private static CompoundTag source(double dc,double ac,double hz){
        var c=new CompoundTag();c.putBoolean("Enabled",true);c.putBoolean("EarthReference",false);
        c.putDouble("DC",dc);c.putDouble("RMS",ac);c.putDouble("Hz",hz);c.putDouble("Phase",0);c.putDouble("Resistance",.25);c.putDouble("TripAmps",1000);
        var root=new CompoundTag();root.put("IEDSource",c);return root;
    }
    private static CompoundTag load(double r){
        var c=new CompoundTag();c.putDouble("resistance",r);c.putDouble("temperature",20);c.putDouble("dissipated",0);c.putDouble("damage",0);
        var root=new CompoundTag();root.put("IEDDevice",c);return root;
    }
    private static EmbeddedPermanentGrid grid(double dc,double ac,double hz){
        var g=new EmbeddedPermanentGrid();
        g.importAll(List.of(new EmbeddedPermanentGrid.Device(id(1),0,"source",source(dc,ac,hz)),new EmbeddedPermanentGrid.Device(id(2),1,"RESISTOR_BENCH",load(100))),
            List.of(new EmbeddedPermanentGrid.Cable(id(11),t(1,0),t(2,0),.01),new EmbeddedPermanentGrid.Cable(id(12),t(2,1),t(1,1),.01)));
        return g;
    }
    private static EmbeddedDM300Session.Spec spec(DM300Mode mode,boolean reverse){
        return new EmbeddedDM300Session.Spec(mode,mode.probes?t(2,0):null,mode.probes?t(2,1):null,mode.clamp?id(11):null,reverse,1,1);
    }
    @Test void nativeVoltageCurrentPowerAndPolarity(){
        try(var g=grid(100,0,0)){
            g.connectInstrument(id(20),spec(DM300Mode.DCV,false));
            g.connectInstrument(id(21),spec(DM300Mode.DCA,false));
            g.connectInstrument(id(22),spec(DM300Mode.WATTS,false));
            g.connectInstrument(id(23),spec(DM300Mode.DCA,true));
            assertFalse(g.readInstrument(id(20)).orElseThrow().getBoolean("valid"));
            for(int i=0;i<20;i++)g.tick(i,64);
            double v=g.readInstrument(id(20)).orElseThrow().getDouble("value"),a=g.readInstrument(id(21)).orElseThrow().getDouble("value");
            assertTrue(g.readInstrument(id(20)).orElseThrow().getBoolean("valid"));
            assertTrue(g.readInstrument(id(21)).orElseThrow().getBoolean("valid"));
            assertEquals(100*100/100.27,v,.1);assertEquals(v/100,a,.01);
            assertEquals(v*a,g.readInstrument(id(22)).orElseThrow().getDouble("value"),.1);
            assertEquals(-a,g.readInstrument(id(23)).orElseThrow().getDouble("value"),1e-8);
            g.disconnectInstrument(id(20));assertTrue(g.readInstrument(id(20)).isEmpty());
            try(var restored=EmbeddedPermanentGrid.restore(g.save())){assertTrue(restored.readInstrument(id(21)).isEmpty());assertTrue(restored.readInstrument(id(22)).isEmpty());}
        }
    }
    @Test void nativeAcFrequencyRmsAndUnsupportedModes(){
        try(var g=grid(0,100,60)){
            g.connectInstrument(id(20),spec(DM300Mode.ACV,false));g.connectInstrument(id(21),spec(DM300Mode.HZ,false));
            for(int i=0;i<30;i++)g.tick(i,128);
            var v=g.readInstrument(id(20)).orElseThrow();var f=g.readInstrument(id(21)).orElseThrow();
            assertTrue(v.getBoolean("valid"));assertEquals(100*100/100.27,v.getDouble("value"),.3);
            assertTrue(f.getBoolean("valid"));assertEquals(60,f.getDouble("value"),.2);
            assertThrows(IllegalArgumentException.class,()->spec(DM300Mode.NCV,false));
        }
    }
    @Test void experimentalRecorderReportsCalibratedRangeAndSuppressesOverrangeSamples(){
        var meter = new FixedMeterModel(LabKind.EXPERIMENTAL_RECORDER,new CompoundTag());
        // The trace ring contains 512 samples, but the RMS window is one second.
        for(int i=0;i<512;i++)meter.sample(50_000_000,0.00005,.001,true);
        assertEquals("PENDING",meter.panel().getString("state"));
        assertFalse(meter.panel().contains("vrms"));
        for(int i=512;i<1000;i++)meter.sample(50_000_000,0.00005,.001,true);
        assertTrue(meter.panel().getBoolean("measured"));
        assertEquals(50_000_000,meter.panel().getDouble("vrms"),.1);
        assertTrue(meter.panel().getIntArray("trace").length>1);
        for(int i=0;i<1000;i++)meter.sample(101_000_000,0.000101,.001,true);
        assertEquals("OVERRANGE",meter.panel().getString("state"));
        assertFalse(meter.panel().contains("vrms"));
        assertFalse(meter.panel().contains("trace"));
        meter.sample(0,0,.001,false);
        assertEquals("PENDING",meter.panel().getString("state"));
        for(int i=0;i<1000;i++)meter.sample(24,.000000000024,.001,true);
        assertEquals("ON",meter.panel().getString("state"));
        assertEquals(24,meter.panel().getDouble("vrms"),.0001);
    }
    @Test void recorderEventsAreBoundedAndPersistentWithoutRestoringLiveReadings(){
        var meter=new FixedMeterModel(LabKind.EXPERIMENTAL_RECORDER,new CompoundTag());
        for(int j=0;j<20;j++){
            for(int i=0;i<1000;i++)meter.sample(24,0,.001,true);
            meter.sample(0,0,.001,false);
        }
        var panel=meter.panel();assertEquals(40,panel.getLong("eventCount"));assertEquals(16,panel.getList("events",10).size());
        var root=meter.checkpoint(new CompoundTag());
        var restored=new FixedMeterModel(LabKind.EXPERIMENTAL_RECORDER,root);
        assertEquals(40,restored.panel().getLong("eventCount"));
        assertEquals(panel.getList("events",10),restored.panel().getList("events",10));
        assertFalse(restored.panel().contains("vrms"));
        assertEquals("PENDING",restored.panel().getString("state"));
        for(int i=0;i<1000;i++)restored.sample(24,0,.001,true);
        assertEquals(41,restored.panel().getLong("eventCount"));
    }
    @Test void qualityRecorderRetainsBoundedHistoricalWindowsWithoutPublishingStaleLiveData(){
        var meter=new FixedMeterModel(LabKind.QUALITY_RECORDER,new CompoundTag());
        for(int j=0;j<20;j++)for(int i=0;i<1000;i++)meter.sample(12+j,0,.001,true);
        var history=meter.panel().getCompound("qualityHistory");
        assertEquals(20,history.getLong("count"));assertEquals(16,history.getList("windows",10).size());
        assertEquals(31,history.getList("windows",10).getCompound(15).getDouble("rms"),1e-8);
        meter.sample(0,0,.001,false);assertEquals("PENDING",meter.panel().getString("state"));
        assertEquals(history,meter.panel().getCompound("qualityHistory"));
        var restored=new FixedMeterModel(LabKind.QUALITY_RECORDER,meter.checkpoint(new CompoundTag()));
        assertFalse(restored.panel().getBoolean("measured"));assertEquals(history,restored.panel().getCompound("qualityHistory"));
        for(int i=0;i<1000;i++)restored.sample(24,0,.001,true);
        assertEquals(21,restored.panel().getCompound("qualityHistory").getLong("count"));
        assertEquals(24,restored.panel().getDouble("vrms"),1e-8);
    }
    @Test void fixedMeterSettingsAndReadingsAreNotConfusedWithCheckpoint(){
        for(var kind:List.of(LabKind.MULTIMETER,LabKind.EXPERIMENTAL_RECORDER,LabKind.QUALITY_RECORDER,LabKind.AMMETER,LabKind.OSCILLOSCOPE)){
            try(var g=new EmbeddedPermanentGrid()){
                var cfg=new CompoundTag();cfg.putDouble("resistance",kind.defaultResistance);cfg.putDouble("value",kind.defaultValue);var root=new CompoundTag();root.put("IEDDevice",cfg);
                g.importAll(List.of(new EmbeddedPermanentGrid.Device(id(1),0,"source",source(12,0,0)),new EmbeddedPermanentGrid.Device(id(2),1,kind.name(),root)),List.of(new EmbeddedPermanentGrid.Cable(id(11),t(1,0),t(2,0),.01),new EmbeddedPermanentGrid.Cable(id(12),t(2,1),t(1,1),.01)));
                assertFalse(g.observeDevice(id(2)).numbers().containsKey("main.rms_V"));
                for(int i=0;i<30;i++)g.tick(i,64);
                var observation=g.observeDevice(id(2));assertTrue(observation.numbers().get("main.rms_V")>0);assertTrue(observation.numbers().get("main.rms_A")>0);
                try(var restored=EmbeddedPermanentGrid.restore(g.save())){assertFalse(restored.observeDevice(id(2)).numbers().containsKey("main.rms_V"));}
            }
        }
    }
    @Test void nativePowerFactorApparentPowerEnergyAndSpectralModes(){
        try(var g=grid(0,100,60)){
            var modes=List.of(DM300Mode.PF,DM300Mode.VA,DM300Mode.ENERGY,DM300Mode.VAR,DM300Mode.PHASE,DM300Mode.THD);
            for(int i=0;i<modes.size();i++)g.connectInstrument(id(30+i),spec(modes.get(i),false));
            for(int i=0;i<30;i++)g.tick(i,128);
            for(int i=0;i<modes.size();i++){var reading=g.readInstrument(id(30+i)).orElseThrow();assertTrue(reading.getBoolean("valid"),modes.get(i)+" "+reading);}
            assertEquals(1,g.readInstrument(id(30)).orElseThrow().getDouble("value"),.001);
            assertTrue(g.readInstrument(id(31)).orElseThrow().getDouble("value")>90);
            assertTrue(g.readInstrument(id(32)).orElseThrow().getDouble("value")>0);
            assertEquals(0,g.readInstrument(id(33)).orElseThrow().getDouble("value"),.5);
            assertEquals(0,g.readInstrument(id(34)).orElseThrow().getDouble("value"),.5);
            assertTrue(g.readInstrument(id(35)).orElseThrow().getDouble("value")<2);
        }
    }
}
