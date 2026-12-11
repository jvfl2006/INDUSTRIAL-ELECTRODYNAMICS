package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AcExpansionNativeTest {
    @Test void drivenAcShaftReachesSpeedOnlyWhenTorqueIsAvailable(){
        for(double load:new double[]{10_000,100}){
            var n=new ElectricalNetwork(true,true);
            var a=new FloatingNode();var b=new FloatingNode();n.addNodes(a,b);
            var m=new EmbeddedAcGenerator(EmbeddedGeneratorDevices.AC_SINGLE,new CompoundTag());
            m.bind(n,new IElectricNode[]{a,b});n.addWire(new ElectricWire(load,a,b));
            var input=new io.github.jvfl2006.industrialelectrodynamics.physics.AcShaftDrive.Input(-1680,-1680,1671.33);
            double rpm=0,source=0,rotor=0,slip=0,friction=0;
            try{
                for(int tick=0;tick<200;tick++){
                    m.mechanicalSample(rpm,16.2,-211.1,8);
                    m.configureDrive(java.util.List.of(input),2);
                    n.calculate(128);
                    assertTrue(n.lastSolveValid(),"load="+load+" tick="+tick);
                    var result=m.driveResult();rpm=result.endRpm();var w=result.drives().get(0);
                    assertTrue(rpm<=1e-6&&rpm>=-1680.1,"passive load reversed shaft: "+rpm);
                    assertTrue(Math.abs(w.averageTorque())<=1671.33+1e-6);
                    assertTrue(w.slipJ()>=0);
                    assertEquals(w.sourceJ(),w.rotorJ()+w.slipJ(),1e-6);
                    source+=w.sourceJ();rotor+=w.rotorJ();slip+=w.slipJ();friction+=result.frictionJ();
                }
                var p=m.apiPanel();double kinetic=.5*16.2*Math.pow(rpm*Math.PI/30,2);
                assertEquals(rotor,kinetic+p.getDouble("mechanicalJ")+p.getDouble("integrationLossJ")+friction,1e-3);
                assertEquals(source,rotor+slip,1e-3);
                assertTrue(p.getDouble("electricalJ")>0);
                if(load==10_000)assertTrue(Math.abs(rpm)>1600,"sufficient drive must approach target: "+rpm);
                else assertTrue(Math.abs(rpm)<1000,"insufficient drive must not create a rigid speed source: "+rpm);
            }finally{m.unbind();n.cleanup();}
        }
    }
    @Test void sourceOnlyClutchDoesNotInventBackfeedAndAccountsReverseWork(){
        var d=new io.github.jvfl2006.industrialelectrodynamics.physics.AcShaftDrive.Input(-1680,-1680,1671.33);
        var locked=io.github.jvfl2006.industrialelectrodynamics.physics.AcShaftDrive.work(d,d.targetOmega(),1000,.001);
        assertEquals(0,locked.impulse(),0);
        var reversed=io.github.jvfl2006.industrialelectrodynamics.physics.AcShaftDrive.work(d,20,1000,.001);
        assertTrue(reversed.rotorJ()<0);assertTrue(reversed.sourceJ()>0);
        assertEquals(reversed.sourceJ(),reversed.rotorJ()+reversed.slipJ(),1e-9);
    }
    @Test void armatureMagneticHistorySurvivesRebuildAndAccountsItsEnergy(){
        var n=new ElectricalNetwork(true,true);
        var a=new FloatingNode();var b=new FloatingNode();n.addNodes(a,b);
        var m=new EmbeddedAcGenerator(EmbeddedGeneratorDevices.AC_SINGLE,new CompoundTag());
        m.bind(n,new IElectricNode[]{a,b});
        n.addWire(new ElectricWire(20,a,b));
        try{
            m.mechanicalSample(-1680,16.2,-211.1,8);n.calculate(128);
            var p=m.apiPanel();var saved=m.snapshot();
            assertTrue(p.getDouble("armatureInductance")>0);
            assertTrue(p.getDouble("armatureStoredJ")>0);
            assertTrue(p.getDouble("armatureDampingJ")>=0);
            assertEquals(p.getDouble("mechanicalJ"),p.getDouble("electricalJ")+p.getDouble("lossJ")+p.getDouble("armatureStoredJ")+p.getDouble("armatureDampingJ")-p.getDouble("armatureStructureJ"),1e-4);
            var restored=new EmbeddedAcGenerator(EmbeddedGeneratorDevices.AC_SINGLE,saved);
            assertEquals(p.getDouble("armatureStoredJ"),restored.apiPanel().getDouble("armatureStoredJ"),0);
            assertEquals(p.getDouble("armatureDampingJ"),restored.apiPanel().getDouble("armatureDampingJ"),0);
            assertFalse(restored.apiPanel().getBoolean("active"));
        }finally{m.unbind();n.cleanup();}
    }
    @Test void acPickupCannotExportMoreThanRotorEnergy(){
        var n=new ElectricalNetwork(true);var a=new FloatingNode();var b=new FloatingNode();n.addNodes(a,b);
        var m=new EmbeddedAcGenerator(EmbeddedGeneratorDevices.AC_SINGLE,new CompoundTag());m.bind(n,new IElectricNode[]{a,b});n.addWire(new ElectricWire(2,a,b));
        m.mechanicalSample(1800,1,2,.5);
        for(int j=0;j<20;j++)n.calculate(128);
        var s=m.snapshot().getCompound("IEDGenerator");double energy=.5*Math.pow(1800*Math.PI/30,2);
        assertTrue(s.getDouble("shaftJ")<=energy+1e-4);
        assertTrue(s.getDouble("outputJ")>0);
        assertEquals(s.getDouble("shaftJ"),s.getDouble("outputJ")+s.getDouble("lossJ")+s.getDouble("unresolvedJ")+s.getDouble("armatureDampingJ")+.5*s.getDouble("armatureL")*Math.pow(s.getDouble("armatureCurrent0"),2)-s.getDouble("armatureStructureJ"),1e-4);
        var restored=new EmbeddedAcGenerator(EmbeddedGeneratorDevices.AC_SINGLE,m.snapshot());assertFalse(restored.apiPanel().getBoolean("active"));m.unbind();n.cleanup();
    }
    @Test void commonImplicitRotorConservesEnergyForAllWindingConnections(){
        for(String type:new String[]{EmbeddedGeneratorDevices.AC_SINGLE,EmbeddedGeneratorDevices.AC_STAR,EmbeddedGeneratorDevices.AC_DELTA}){
            var n=new ElectricalNetwork(true,true);
            var terminals=new IElectricNode[EmbeddedGeneratorDevices.terminals(type)];
            for(int j=0;j<terminals.length;j++){terminals[j]=new FloatingNode();n.addNode(terminals[j]);}
            var m=new EmbeddedAcGenerator(type,new CompoundTag());
            m.bind(n,terminals);
            int phases=type.equals(EmbeddedGeneratorDevices.AC_SINGLE)?1:3;
            for(int j=0;j<phases;j++)n.addWire(new ElectricWire(8+2*j,terminals[j],
                terminals[phases==1?1:type.equals(EmbeddedGeneratorDevices.AC_DELTA)?(j+1)%3:3]));
            try{
                m.mechanicalSample(-103.3099136352539,16.2,-211.10090157605867,8);
                for(int j=0;j<20;j++){
                    n.calculate(128);
                    assertTrue(n.lastSolveValid(),type+" tick "+j);
                }
                var p=m.apiPanel();
                double initial=.5*16.2*Math.pow(-103.3099136352539*Math.PI/30,2);
                double finalEnergy=.5*16.2*Math.pow(p.getDouble("virtualRpm")*Math.PI/30,2);
                assertEquals(initial,finalEnergy+p.getDouble("mechanicalJ")+p.getDouble("integrationLossJ"),1e-4);
                assertEquals(p.getDouble("mechanicalJ"),p.getDouble("electricalJ")+p.getDouble("lossJ")+p.getDouble("armatureStoredJ")+p.getDouble("armatureDampingJ")-p.getDouble("armatureStructureJ"),1e-4);
                assertTrue(p.getDouble("electricalJ")>0);
                assertTrue(Math.abs(p.getDouble("virtualRpm"))<=103.3099136352539+1e-6);
                assertTrue(p.getDouble("peakVoltage")<4000,type+" "+p);
            }finally{m.unbind();n.cleanup();}
        }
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
    @Test void liveApplyMigratesLegacyOvervoltageWithoutReinstatingLimits(){
        for(String type:new String[]{EmbeddedGeneratorDevices.AC_SINGLE,EmbeddedGeneratorDevices.AC_STAR,EmbeddedGeneratorDevices.AC_DELTA}){
            var m=trippedAc(type,"OVERVOLTAGE",25,36000);
            m.configurePanel(acSettings(50000,true));
            var p=m.apiPanel();assertFalse(p.contains("voltageLimit"));assertFalse(p.contains("currentLimit"));
            assertEquals("",p.getString("fault"));assertTrue(p.getBoolean("enabled"));
            assertTrue(p.getBoolean("active"));assertEquals(1800,p.getDouble("rpm"));
            var saved=m.snapshot().getCompound("IEDGenerator");
            assertFalse(saved.contains("voltageLimit"));assertEquals("",saved.getString("fault"));
        }
    }
    @Test void liveApplyClearsLegacyElectricalTripsButNotNumericalFaultsOrShaftInterlock(){
        for(String fault:new String[]{"OVERCURRENT","OVERHEAT","TIME STEP / FREQUENCY"}){
            var m=trippedAc(EmbeddedGeneratorDevices.AC_SINGLE,fault,25,36000);
            m.configurePanel(acSettings(50000,true));
            assertEquals("",m.apiPanel().getString("fault"));assertTrue(m.apiPanel().getBoolean("enabled"));
        }
        for(String fault:new String[]{"SHAFT ENERGY DEFICIT","INVALID SOLVER SAMPLE"}){
            var m=trippedAc(EmbeddedGeneratorDevices.AC_SINGLE,fault,25,36000);
            m.configurePanel(acSettings(50000,true));
            assertEquals(fault,m.apiPanel().getString("fault"));assertFalse(m.apiPanel().getBoolean("enabled"));
            var reset=new CompoundTag();reset.putBoolean("reset",true);
            assertThrows(IllegalArgumentException.class,()->m.configurePanel(reset));
        }
        var disabled=trippedAc(EmbeddedGeneratorDevices.AC_SINGLE,"OVERVOLTAGE",25,36000);
        disabled.configurePanel(acSettings(50000,false));assertFalse(disabled.apiPanel().getBoolean("enabled"));
        var change=acSettings(50000,true);change.putInt("poles",6);
        assertThrows(IllegalArgumentException.class,()->disabled.configurePanel(change));
    }
    @Test void hotCollectorRemainsEnabledAndRetainsThermalEvidence(){
        var m=trippedAc(EmbeddedGeneratorDevices.AC_SINGLE,"OVERVOLTAGE",1900,50000);
        assertEquals("",m.apiPanel().getString("fault"));assertTrue(m.apiPanel().getBoolean("enabled"));
        assertEquals(1900,m.apiPanel().getDouble("temperature"),0);
        var trace=m.apiPanel().getCompound("thermalTripSample");
        assertEquals("restored_hot_state",trace.getString("origin"));
        assertEquals(1900,trace.getDouble("temperatureAfter"),0);
        assertFalse(trace.contains("lossDeltaJ"));assertFalse(trace.contains("stepSeconds"));
        var saved=m.snapshot();saved.getCompound("IEDGenerator").putDouble("temperature",25);
        var cooled=new EmbeddedAcGenerator(EmbeddedGeneratorDevices.AC_SINGLE,saved);
        cooled.configurePanel(acSettings(60000,true));
        assertTrue(cooled.apiPanel().getBoolean("enabled"));assertEquals("",cooled.apiPanel().getString("fault"));
        assertEquals(trace,cooled.apiPanel().getCompound("thermalTripSample"));
        var reset=new CompoundTag();reset.putBoolean("reset",true);cooled.configurePanel(reset);
        assertTrue(cooled.apiPanel().getBoolean("enabled"));
        assertTrue(cooled.apiPanel().getCompound("thermalTripSample").isEmpty());
    }
    @Test void virtualThermalDiagnosticRecordsAcceptedStepWithoutTrip(){
        var root=new CompoundTag();var state=new CompoundTag();
        state.putDouble("temperature",159.999999);root.put("IEDGenerator",state);
        var n=new ElectricalNetwork(true);var a=new FloatingNode();var b=new FloatingNode();n.addNodes(a,b);
        var m=new EmbeddedAcGenerator(EmbeddedGeneratorDevices.AC_SINGLE,root);
        m.bind(n,new IElectricNode[]{a,b});n.addWire(new ElectricWire(2,a,b));
        try{
            for(int tick=0;tick<20&&m.apiPanel().getCompound("thermalTripSample").isEmpty();tick++){
                m.mechanicalSample(1800,1,2,.5);n.calculate(128);
            }
            var panel=m.apiPanel();assertEquals("",panel.getString("fault"));
            assertTrue(panel.getBoolean("enabled"));
            var trace=panel.getCompound("thermalTripSample");
            assertEquals("solved_game_step",trace.getString("origin"));
            assertTrue(trace.getDouble("temperatureBefore")<160);
            assertTrue(trace.getDouble("temperatureAfter")>=160);
            assertTrue(trace.getDouble("lossDeltaJ")>0);
            assertTrue(trace.getDouble("stepSeconds")>0);
            var restored=new EmbeddedAcGenerator(EmbeddedGeneratorDevices.AC_SINGLE,m.snapshot());
            assertEquals(trace,restored.apiPanel().getCompound("thermalTripSample"));
            assertTrue(restored.apiPanel().getBoolean("enabled"));
        }finally{m.unbind();n.cleanup();}
    }
    @Test void twoHighImpedanceMetersRecordPeakWithoutLegacyVoltageTrip(){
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
            var p=m.apiPanel();assertEquals("",p.getString("fault"));assertTrue(p.getBoolean("enabled"));
            assertTrue(p.getDouble("peakVoltage")>36000*Math.sqrt(2));
            var restored=new EmbeddedAcGenerator(EmbeddedGeneratorDevices.AC_SINGLE,m.snapshot());
            assertEquals(p.getDouble("peakVoltage"),restored.apiPanel().getDouble("peakVoltage"));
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
