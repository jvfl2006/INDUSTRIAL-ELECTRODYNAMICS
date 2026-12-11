package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AcExpansionNativeTest {
    @Test void configurableCollectorLimitsHaveNoArtificialCeilingAndRoundTrip(){
        for(String type:new String[]{EmbeddedGeneratorDevices.AC_SINGLE,EmbeddedGeneratorDevices.AC_STAR,EmbeddedGeneratorDevices.AC_DELTA}){
            var m=new EmbeddedAcGenerator(type,new CompoundTag());
            var t=acSettings(1e15,true);t.putDouble("currentLimit",1e12);t.putDouble("temperatureLimit",1e9);
            m.configurePanel(t);var restored=new EmbeddedAcGenerator(type,m.snapshot());
            assertEquals(1e15,restored.apiPanel().getDouble("voltageLimit"));
            assertEquals(1e12,restored.apiPanel().getDouble("currentLimit"));
            assertEquals(1e9,restored.apiPanel().getDouble("temperatureLimit"));
            t.putDouble("voltageLimit",Double.POSITIVE_INFINITY);
            assertThrows(IllegalArgumentException.class,()->restored.configurePanel(t));
            assertEquals(1e15,restored.apiPanel().getDouble("voltageLimit"));
            t.putDouble("voltageLimit",Double.MAX_VALUE);t.putDouble("currentLimit",Double.MAX_VALUE);t.putDouble("temperatureLimit",Double.MAX_VALUE);
            restored.configurePanel(t);assertEquals(Double.MAX_VALUE,restored.apiPanel().getDouble("temperatureLimit"));
        }
    }
    @Test void configuredThermalTripIsNotHardcodedAt160(){
        var root=new CompoundTag();var state=new CompoundTag();state.putDouble("temperature",1900);state.putDouble("temperatureLimit",2000);root.put("IEDGenerator",state);
        var m=new EmbeddedAcGenerator(EmbeddedGeneratorDevices.AC_SINGLE,root);assertTrue(m.apiPanel().getBoolean("enabled"));
        var t=acSettings(1e6,true);t.putDouble("temperatureLimit",1800);m.configurePanel(t);
        assertEquals("OVERHEAT",m.apiPanel().getString("fault"));assertFalse(m.apiPanel().getBoolean("enabled"));
        assertEquals(1800,new EmbeddedAcGenerator(EmbeddedGeneratorDevices.AC_SINGLE,m.snapshot()).apiPanel().getDouble("temperatureLimit"));
    }
    @Test void acPickupCannotExportMoreThanRotorEnergy(){
        var n=new ElectricalNetwork(true);var a=new FloatingNode();var b=new FloatingNode();n.addNodes(a,b);
        var m=new EmbeddedAcGenerator(EmbeddedGeneratorDevices.AC_SINGLE,new CompoundTag());m.bind(n,new IElectricNode[]{a,b});n.addWire(new ElectricWire(2,a,b));
        m.mechanicalSample(1800,1,2,.5);
        for(int j=0;j<20;j++)n.calculate(128);
        var s=m.snapshot().getCompound("IEDGenerator");double energy=.5*Math.pow(1800*Math.PI/30,2);
        assertTrue(s.getDouble("shaftJ")<=energy+1e-4);
        assertTrue(s.getDouble("outputJ")>0);
        assertEquals(s.getDouble("shaftJ"),s.getDouble("outputJ")+s.getDouble("lossJ")+s.getDouble("unresolvedJ")+s.getDouble("armatureDampingJ")+m.apiPanel().getDouble("armatureStoredJ")-s.getDouble("armatureStructureJ"),1e-4);
        var restored=new EmbeddedAcGenerator(EmbeddedGeneratorDevices.AC_SINGLE,m.snapshot());assertFalse(restored.apiPanel().getBoolean("active"));m.unbind();n.cleanup();
    }
    @Test void enabledStationaryArmatureAcceptsReturnedEnergyWithoutInventingShaftWork(){
        var n=new ElectricalNetwork(true,true);var a=new FloatingNode();var b=new FloatingNode();n.addNodes(a,b);
        var m=new EmbeddedAcGenerator(EmbeddedGeneratorDevices.AC_SINGLE,new CompoundTag());
        m.bind(n,new IElectricNode[]{a,b});
        n.addNode(new VoltageSourceCoupling(a,b,0,100));
        try{
            m.configurePanel(acSettings(100000,true));
            m.mechanicalSample(0,100,244,2);
            n.calculate(128);
            assertTrue(n.lastSolveValid());
            var p=m.apiPanel();
            assertEquals("",p.getString("fault"));
            assertEquals(0,p.getDouble("mechanicalJ"),1e-8);
            assertTrue(p.getDouble("electricalJ")< -100,"stationary connected winding must absorb returned energy");
            assertEquals(-p.getDouble("electricalJ"),p.getDouble("lossJ")+p.getDouble("armatureStoredJ")+p.getDouble("armatureDampingJ")-p.getDouble("armatureStructureJ"),1e-6);
        }finally{m.unbind();n.cleanup();}
    }
    private static EmbeddedAcGenerator trippedAc(String type,String fault,double temperature,double limit){
        var root=new CompoundTag();var state=new CompoundTag();
        state.putString("fault",fault);state.putBoolean("enabled",false);
        state.putDouble("temperature",temperature);state.putDouble("voltageLimit",limit);
        root.put("IEDGenerator",state);
        var m=new EmbeddedAcGenerator(type,root);m.mechanicalSample(1800,100,244,.5);return m;
    }
    private static CompoundTag acSettings(double limit,boolean enable){
        var t=new CompoundTag();t.putInt("poles",4);t.putDouble("voltageLimit",limit);
        t.putDouble("currentLimit",800);t.putBoolean("enabled",enable);return t;
    }
    @Test void liveApplyRearmsOnlyOvervoltageWithUpdatedLimits(){
        for(String type:new String[]{EmbeddedGeneratorDevices.AC_SINGLE,EmbeddedGeneratorDevices.AC_STAR,EmbeddedGeneratorDevices.AC_DELTA}){
            var m=trippedAc(type,"OVERVOLTAGE",25,36000);
            m.configurePanel(acSettings(50000,true));
            var p=m.apiPanel();assertEquals(50000,p.getDouble("voltageLimit"));
            assertEquals("",p.getString("fault"));assertTrue(p.getBoolean("enabled"));
            assertTrue(p.getBoolean("active"));assertEquals(1800,p.getDouble("rpm"));
            var saved=m.snapshot().getCompound("IEDGenerator");
            assertEquals(50000,saved.getDouble("voltageLimit"));assertEquals("",saved.getString("fault"));
        }
        var alreadyApplied=trippedAc(EmbeddedGeneratorDevices.AC_SINGLE,"OVERVOLTAGE",25,50000);
        alreadyApplied.configurePanel(acSettings(50000,true));assertTrue(alreadyApplied.apiPanel().getBoolean("active"));
    }
    @Test void liveEditsAndResetDoNotRequireStoppedOrColdRotor(){
        for(String type:new String[]{EmbeddedGeneratorDevices.AC_SINGLE,EmbeddedGeneratorDevices.AC_STAR,EmbeddedGeneratorDevices.AC_DELTA}){
            var root=new CompoundTag();var state=new CompoundTag();
            state.putString("fault","OVERHEAT");state.putBoolean("enabled",false);state.putDouble("temperature",1900);
            state.putDouble("shaftJ",12000);state.putDouble("outputJ",10000);state.putDouble("lossJ",2000);
            state.putDouble("angle",1.25);root.put("IEDGenerator",state);
            var m=new EmbeddedAcGenerator(type,root);m.mechanicalSample(1680,306800,211.1,8);
            var t=acSettings(1e9,true);t.putDouble("temperatureLimit",1e6);t.putDouble("currentLimit",100000);t.putInt("poles",8);
            m.configurePanel(t);var p=m.apiPanel();
            assertTrue(p.getBoolean("active"));assertEquals(8,p.getInt("poles"));assertEquals(1680,p.getDouble("rpm"));
            assertEquals(1900,p.getDouble("temperature"));assertEquals(12000,p.getDouble("mechanicalJ"));
            assertEquals(10000,p.getDouble("electricalJ"));assertEquals(2000,p.getDouble("lossJ"));
            assertEquals(Math.toDegrees(1.25),p.getDouble("angle"));
            var reset=new CompoundTag();reset.putBoolean("reset",true);m.configurePanel(reset);
            assertFalse(m.apiPanel().getBoolean("enabled"));assertEquals(1900,m.apiPanel().getDouble("temperature"));
            assertEquals(1680,m.apiPanel().getDouble("rpm"));m.configurePanel(t);assertTrue(m.apiPanel().getBoolean("active"));
            t.putDouble("temperatureLimit",1800);m.configurePanel(t);assertEquals("OVERHEAT",m.apiPanel().getString("fault"));
            m.configurePanel(reset);assertEquals("",m.apiPanel().getString("fault"));m.configurePanel(t);assertEquals("OVERHEAT",m.apiPanel().getString("fault"));
        }
    }
    @Test void liveApplyCanRearmOvercurrentButNumericalFaultRequiresExplicitReset(){
        var m=trippedAc(EmbeddedGeneratorDevices.AC_SINGLE,"OVERCURRENT",25,36000);
        m.configurePanel(acSettings(50000,true));assertTrue(m.apiPanel().getBoolean("active"));
        for(String fault:new String[]{"TIME STEP / FREQUENCY","SHAFT ENERGY DEFICIT","INVALID SOLVER SAMPLE"}){
            var bad=trippedAc(EmbeddedGeneratorDevices.AC_SINGLE,fault,25,36000);
            bad.configurePanel(acSettings(50000,true));assertEquals(fault,bad.apiPanel().getString("fault"));
            var reset=new CompoundTag();reset.putBoolean("reset",true);bad.configurePanel(reset);
            bad.configurePanel(acSettings(50000,true));assertTrue(bad.apiPanel().getBoolean("active"));
        }
    }
    @Test void virtualThermalTripRecordsTheAcceptedStepRatherThanClamping(){
        // Game-state fixture near its existing trip threshold, no rating change.
        var root=new CompoundTag();var state=new CompoundTag();
        state.putDouble("temperature",159.999999);root.put("IEDGenerator",state);
        var n=new ElectricalNetwork(true);var a=new FloatingNode();var b=new FloatingNode();n.addNodes(a,b);
        var m=new EmbeddedAcGenerator(EmbeddedGeneratorDevices.AC_SINGLE,root);
        m.bind(n,new IElectricNode[]{a,b});n.addWire(new ElectricWire(2,a,b));
        try{
            for(int tick=0;tick<20&&m.apiPanel().getString("fault").isEmpty();tick++){
                m.mechanicalSample(1800,1,2,.5);n.calculate(128);
            }
            var panel=m.apiPanel();assertEquals("OVERHEAT",panel.getString("fault"));
            assertFalse(panel.getBoolean("enabled"));
            var trace=panel.getCompound("thermalTripSample");
            assertEquals("solved_game_step",trace.getString("origin"));
            assertTrue(trace.getDouble("temperatureBefore")<160);
            assertTrue(trace.getDouble("temperatureAfter")>=160);
            assertTrue(trace.getDouble("lossDeltaJ")>0);
            assertTrue(trace.getDouble("stepSeconds")>0);
            var restored=new EmbeddedAcGenerator(EmbeddedGeneratorDevices.AC_SINGLE,m.snapshot());
            assertEquals(trace,restored.apiPanel().getCompound("thermalTripSample"));
            assertFalse(restored.apiPanel().getBoolean("enabled"));
        }finally{m.unbind();n.cleanup();}
    }
    @Test void twoHighImpedanceMetersDoNotTripBelowVoltageLimit(){
        var n=new ElectricalNetwork(true);var a=new FloatingNode();var b=new FloatingNode();n.addNodes(a,b);
        var m=new EmbeddedAcGenerator(EmbeddedGeneratorDevices.AC_SINGLE,new CompoundTag());
        m.bind(n,new IElectricNode[]{a,b});m.configurePanel(acSettings(50000,true));
        try{
            for(int j=0;j<12;j++){
                if(j==3||j==6)n.addWire(new ElectricWire(10_000_000,a,b));
                m.mechanicalSample(1800,1000,244,.5);n.calculate(128);
                assertEquals("",m.apiPanel().getString("fault"));
                assertTrue(m.apiPanel().getDouble("temperature")<26);
            }
            m.configurePanel(acSettings(36000,true));
            m.mechanicalSample(1800,1000,244,.5);n.calculate(128);
            var p=m.apiPanel();assertEquals("OVERVOLTAGE",p.getString("fault"));
            var sample=p.getCompound("tripSample");assertTrue(sample.getDouble("peakV")>36000*Math.sqrt(2));
            assertEquals(36000,sample.getDouble("limitV"));
            var restored=new EmbeddedAcGenerator(EmbeddedGeneratorDevices.AC_SINGLE,m.snapshot());
            assertEquals(sample,restored.apiPanel().getCompound("tripSample"));
        }finally{m.unbind();n.cleanup();}
    }
    @Test void unformedHvdcCannotEnableAndKeepsValveHistory(){
        var m=new EmbeddedHvdcConverter(HvdcRating.HV69,new CompoundTag());var t=new CompoundTag();t.putBoolean("enabled",true);t.putBoolean("acToDc",true);t.putDouble("acTarget",69000);t.putDouble("dcTarget",200000);t.putDouble("hz",60);
        assertThrows(IllegalArgumentException.class,()->m.configurePanel(t));assertFalse(m.apiPanel().getBoolean("formed"));
        var circuit=EmbeddedCircuitAccess.isolated(5);m.build(circuit);assertEquals(0,circuit.internal().size());
        var saved=m.snapshot();var list=saved.getCompound("IEDHvdc").getList("valveHistory",10);assertEquals(12,list.size());list.getCompound(0).putDouble("damage",1);
        var restored=new EmbeddedHvdcConverter(HvdcRating.HV69,saved);assertEquals(1,restored.apiPanel().getInt("failedValves"));var reset=new CompoundTag();reset.putBoolean("reset",true);assertThrows(IllegalArgumentException.class,()->restored.configurePanel(reset));
    }
    @Test void allGameHvdcStationsRetainTripAndRejectRestartUntilReset(){
        for(var rating:HvdcRating.values()){
            var seed=new EmbeddedHvdcConverter(rating,new CompoundTag()).snapshot();
            var n=seed.getCompound("IEDHvdc");n.putBoolean("formed",true);
            n.putBoolean("enabled",true);n.putString("fault","VOLTAGE / POLARITY");
            var m=new EmbeddedHvdcConverter(rating,seed);
            assertFalse(m.apiPanel().getBoolean("enabled"),rating.id);
            assertEquals("TRIPPED",m.apiPanel().getString("status"),rating.id);
            var cmd=new CompoundTag();cmd.putBoolean("enabled",true);cmd.putBoolean("acToDc",true);
            cmd.putDouble("acTarget",rating.ac);cmd.putDouble("dcTarget",rating.dc);cmd.putDouble("hz",60);
            m.configurePanel(cmd);assertFalse(m.apiPanel().getBoolean("enabled"),rating.id);
            var stop=new CompoundTag();stop.putBoolean("stop",true);m.configurePanel(stop);
            assertEquals("TRIPPED",m.apiPanel().getString("status"),rating.id);
            var reset=new CompoundTag();reset.putBoolean("reset",true);m.configurePanel(reset);
            assertFalse(m.apiPanel().getBoolean("enabled"),rating.id);
            assertEquals("STOPPED",m.apiPanel().getString("status"),rating.id);
            m.configurePanel(cmd);assertEquals("PRECHARGE",m.apiPanel().getString("status"),rating.id);
            m.configurePanel(stop);assertEquals("STOPPED",m.apiPanel().getString("status"),rating.id);
            var failed=m.snapshot();failed.getCompound("IEDHvdc").putBoolean("enabled",true);
            failed.getCompound("IEDHvdc").getList("valveHistory",10).getCompound(0).putDouble("damage",1);
            var restored=new EmbeddedHvdcConverter(rating,failed);
            assertEquals("TRIPPED",restored.apiPanel().getString("status"),rating.id);
            assertFalse(restored.apiPanel().getBoolean("enabled"),rating.id);
            assertThrows(IllegalArgumentException.class,()->restored.configurePanel(reset),rating.id);
        }
    }
    @Test void regulatedGameRectifiersRequestTheirOwnSolverSubsteps(){
        for(var kind:ConverterKind.values()){
            if(kind.mode!=ConverterKind.Mode.RECTIFY)continue;
            var m=new EmbeddedAdvancedConverter(kind,new CompoundTag());
            var cfg=converterSettings(kind,400,400,500,true);cfg.putBoolean("regulated",true);
            m.configurePanel(cfg);assertTrue(m.requiredSubsteps()>=400,kind.id);
            var stop=new CompoundTag();stop.putBoolean("stop",true);m.configurePanel(stop);
            assertEquals(1,m.requiredSubsteps(),kind.id);
        }
    }
    @Test void advancedConverterStopDoesNotRequireOrChangeSetpoints(){
        for(var kind:ConverterKind.values()){
            if(!kind.advanced())continue;
            var m=new EmbeddedAdvancedConverter(kind,new CompoundTag());
            var config=new CompoundTag();config.putBoolean("enabled",true);config.putDouble("volts",Math.min(400,kind.acRating));
            config.putDouble("hz",50);config.putDouble("dcTarget",500);m.configurePanel(config);
            var before=m.apiPanel();assertTrue(before.getBoolean("enabled"));
            var stop=new CompoundTag();stop.putBoolean("stop",true);stop.putDouble("volts",Double.NaN);
            m.configurePanel(stop);
            var after=m.apiPanel();assertFalse(after.getBoolean("enabled"));assertFalse(after.getBoolean("live"));
            assertFalse(after.getBoolean("measured"));assertEquals("OFF",after.getString("status"));
            for(var key:new String[]{"volts","hz","dcTarget","storedJ","lossJ","inputJ","outputJ"})
                assertEquals(before.getDouble(key),after.getDouble(key),key);
            var restored=new EmbeddedAdvancedConverter(kind,m.snapshot());assertFalse(restored.apiPanel().getBoolean("enabled"));
        }
    }
    @Test void extendedLabVariantsHaveIndependentGameEnvelopeAndValidNativeBindings(){
        int count=0;
        for(var kind:ConverterKind.values()){
            if(!kind.extendedLab())continue;count++;
            assertTrue(kind.advanced());assertTrue(kind.acRating>1000);
            // This progression does not raise the existing small laboratory
            // energy budget. It is a game range, not real equipment sizing.
            assertEquals(kind.phases==1?ConverterKind.FREQUENCY_SINGLE_BT.watts:ConverterKind.FREQUENCY_THREE_BT.watts,kind.watts);
            var m=new EmbeddedAdvancedConverter(kind,new CompoundTag());
            var circuit=EmbeddedCircuitAccess.isolated(kind.terminals());m.build(circuit);
            assertTrue(m.apiPanel().getBoolean("extendedLab"));
            if(kind.mode==ConverterKind.Mode.RECTIFY)assertEquals(kind.phases==1?2:6,m.apiPanel().getInt("pulses"));
            var restored=new EmbeddedAdvancedConverter(kind,m.snapshot());
            assertFalse(restored.apiPanel().getBoolean("enabled"));
            assertEquals(kind.id,restored.apiPanel().getString("device"));
        }
        assertEquals(6,count);
    }
    @Test void rectifierModesCannotChangeWhileRunning(){
        var m=new EmbeddedAdvancedConverter(ConverterKind.MV_RECTIFIER_3K3,new CompoundTag());var t=new CompoundTag();t.putDouble("volts",400);t.putDouble("hz",60);t.putDouble("dcTarget",1000);t.putBoolean("enabled",true);m.configurePanel(t);
        t.putBoolean("regulated",true);assertThrows(IllegalArgumentException.class,()->m.configurePanel(t));
        t.putBoolean("regulated",false);t.putBoolean("enabled",false);m.configurePanel(t);t.putBoolean("regulated",true);m.configurePanel(t);assertTrue(m.apiPanel().getBoolean("regulated"));
    }

    private static CompoundTag converterSettings(ConverterKind kind,double volts,double hz,double dc,boolean enabled){
        var t=new CompoundTag();
        t.putDouble("volts",volts);t.putDouble("hz",hz);t.putDouble("dcTarget",dc);
        t.putBoolean("enabled",enabled);t.putBoolean("reverse",true);
        return t;
    }
    @Test void everyAdvancedConverterRoundTripsValidGameSettingBounds(){
        for(var kind:ConverterKind.values()){
            if(!kind.advanced())continue;
            for(double[] values:new double[][]{{1,1,1},{Math.min(400,kind.acRating),60,kind.dcRating*.5},{kind.acRating,400,kind.dcRating}}){
                var m=new EmbeddedAdvancedConverter(kind,new CompoundTag());
                m.configurePanel(converterSettings(kind,values[0],values[1],values[2],true));
                var restored=new EmbeddedAdvancedConverter(kind,m.snapshot());
                var panel=restored.apiPanel();
                assertEquals(kind.id,panel.getString("device"));
                assertTrue(panel.getBoolean("enabled"),kind.id);
                assertTrue(panel.getBoolean("reverse"),kind.id);
                assertFalse(panel.getBoolean("live"),kind.id);
                assertFalse(panel.getBoolean("measured"),kind.id);
                assertEquals("PRECHARGE",panel.getString("status"),kind.id);
                assertEquals(values[0],panel.getDouble("volts"),0,kind.id);
                assertEquals(values[1],panel.getDouble("hz"),0,kind.id);
                assertEquals(values[2],panel.getDouble("dcTarget"),0,kind.id);
            }
        }
    }
    @Test void everyAdvancedConverterRejectsInvalidGameSettingsAtomically(){
        for(var kind:ConverterKind.values()){
            if(!kind.advanced())continue;
            var m=new EmbeddedAdvancedConverter(kind,new CompoundTag());
            m.configurePanel(converterSettings(kind,400,60,500,true));
            var prior=m.snapshot();
            for(double[] values:new double[][]{{0,60,500},{kind.acRating+1,60,500},{400,0,500},{400,401,500},{400,60,0},{400,60,kind.dcRating+1}}){
                assertThrows(IllegalArgumentException.class,()->m.configurePanel(converterSettings(kind,values[0],values[1],values[2],false)),kind.id);
                assertEquals(prior,m.snapshot(),kind.id);
            }
        }
    }
    @Test void everyAdvancedConverterRetainsFaultStateUntilExplicitReset(){
        for(var kind:ConverterKind.values()){
            if(!kind.advanced())continue;
            var m=new EmbeddedAdvancedConverter(kind,new CompoundTag());
            m.configurePanel(converterSettings(kind,400,60,500,true));
            var root=m.snapshot();
            var state=root.getCompound("IEDConverter");
            state.putString("faultCode","OVERHEAT");
            state.putBoolean("fault",true);
            // Contradictory persisted request must never show an enabled fault.
            state.putBoolean("enabled",true);
            var restored=new EmbeddedAdvancedConverter(kind,root);
            assertFalse(restored.apiPanel().getBoolean("enabled"),kind.id);
            assertEquals("FAULT",restored.apiPanel().getString("status"),kind.id);
            restored.configurePanel(converterSettings(kind,400,60,500,true));
            assertFalse(restored.apiPanel().getBoolean("enabled"),kind.id);
            assertEquals("OVERHEAT",restored.apiPanel().getString("faultCode"),kind.id);
            var reset=new CompoundTag();reset.putBoolean("reset",true);
            restored.configurePanel(reset);
            assertFalse(restored.apiPanel().getBoolean("enabled"),kind.id);
            assertEquals("",restored.apiPanel().getString("faultCode"),kind.id);
            assertEquals("OFF",restored.apiPanel().getString("status"),kind.id);
        }
    }

}
