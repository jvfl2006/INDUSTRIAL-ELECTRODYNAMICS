package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;
import io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings;
import static org.junit.jupiter.api.Assertions.*;

/** Synthetic Minecraft graph regressions, complementary to placed Create fixtures. */
class LotCGameEnergyTest {
    private static UUID id(long n){return new UUID(0,n);}
    private static EmbeddedPermanentGrid.Device device(long n,String type,CompoundTag data){
        return new EmbeddedPermanentGrid.Device(id(n),new BlockPos((int)n,64,0).asLong(),type,data);
    }
    private static CompoundTag root(String key,CompoundTag n){var t=new CompoundTag();t.put(key,n);return t;}
    private static EmbeddedPermanentGrid.Cable cable(long n,long a,int ap,long b,int bp){
        return new EmbeddedPermanentGrid.Cable(id(n),new EmbeddedPermanentGrid.Terminal(id(a),ap),new EmbeddedPermanentGrid.Terminal(id(b),bp),.25);
    }
    private static void pair(List<EmbeddedPermanentGrid.Cable> wires,long n,long a,int ap,long b,int bp){
        wires.add(cable(n,a,ap,b,bp));wires.add(cable(n+1,a,ap+1,b,bp+1));
    }
    private static CompoundTag config(double volts,boolean enabled){
        var t=new CompoundTag();t.putDouble("volts",volts);t.putDouble("hz",60);t.putBoolean("enabled",enabled);return t;
    }
    private static EmbeddedPermanentGrid.Device load(long n){
        var t=new CompoundTag();t.putDouble("temperature",20);t.putDouble("dissipated",0);
        t.putDouble("damage",0);t.putDouble("resistance",100000);
        return device(n,"RESISTOR_BANK",root("IEDDevice",t));
    }
    private static double loadEnergy(EmbeddedPermanentGrid g,long n){
        return g.deviceState(id(n)).getCompound("IEDDevice").getDouble("dissipated");
    }
    private static void converterLedger(CompoundTag panel){
        double input=panel.getDouble("inputJ"),output=panel.getDouble("outputJ");
        double stored=panel.getDouble("storedJ"),loss=panel.getDouble("lossJ");
        assertTrue(Double.isFinite(input)&&Double.isFinite(output)&&Double.isFinite(stored)&&Double.isFinite(loss),panel.toString());
        assertTrue(input>0&&output>0&&stored>=0&&loss>=0,panel.toString());
        assertEquals(input,output+stored+loss,Math.max(.01,Math.abs(input)*.005),panel.toString());
        assertEquals("",panel.getString("faultCode"),panel.toString());
    }
    @Test void highRangeGameInvertersDeliverAndRetainOvervoltageLockout(){
        for(var kind:ConverterKind.values()){
            if(kind.mode!=ConverterKind.Mode.INVERT)continue;
            var devices=new ArrayList<EmbeddedPermanentGrid.Device>();
            var wires=new ArrayList<EmbeddedPermanentGrid.Cable>();
            var source=new CompoundTag();source.putBoolean("Enabled",false);
            source.putBoolean("EarthReference",false);source.putDouble("DC",24);
            source.putDouble("RMS",0);source.putDouble("Hz",0);source.putDouble("Phase",0);
            source.putDouble("Resistance",.25);source.putDouble("TripAmps",1000);
            devices.add(device(1,"source",root("IEDSource",source)));
            devices.add(device(2,"converter:"+kind.name(),new CompoundTag()));
            pair(wires,100,1,0,2,0);
            for(int j=0;j<kind.phases;j++){
                devices.add(load(3+j));wires.add(cable(102+2*j,2,kind.inputCount()+j,3+j,0));
                wires.add(cable(103+2*j,3+j,1,2,kind.terminals()-1));
            }
            try(var g=new EmbeddedPermanentGrid()){
                g.importAll(devices,wires);
                g.configureSource(id(1),new SourceSettings(true,kind.dcRating*.8,0,0,0,.25,1000));
                var cfg=config(kind.acRating*.5,true);g.configureFamily(id(2),cfg);
                for(int tick=0;tick<60;tick++){
                    g.tick(tick,128);assertFalse(g.suspended(id(2)),kind.id+" tick "+tick);
                }
                var panel=g.livePanel(id(2));converterLedger(panel);
                assertTrue(panel.getDouble("outV")>kind.acRating*.1,kind.id+" "+panel);
                double delivered=0;
                for(int j=0;j<kind.phases;j++){double e=loadEnergy(g,3+j);assertTrue(e>0,kind.id);delivered+=e;}
                assertTrue(delivered<=panel.getDouble("outputJ")+Math.max(.01,panel.getDouble("outputJ")*.005),kind.id);
                g.configureSource(id(1),new SourceSettings(true,kind.dcRating*1.2,0,0,0,.25,1000));
                for(int tick=60;tick<65;tick++){g.tick(tick,128);assertFalse(g.suspended(id(2)),kind.id+" overrange");}
                var fault=g.livePanel(id(2));
                assertEquals("DC OVERVOLTAGE",fault.getString("faultCode"),kind.id+" "+fault);
                assertFalse(fault.getBoolean("enabled"),kind.id);
                try(var restored=EmbeddedPermanentGrid.restore(g.save())){
                    assertEquals("FAULT",restored.livePanel(id(2)).getString("status"),kind.id);
                    restored.configureFamily(id(2),cfg);
                    assertFalse(restored.livePanel(id(2)).getBoolean("enabled"),kind.id);
                }
            }
        }
    }
    @Test void syntheticHighRangeGameCollectorTransfersThroughVolumeAndConversion(){
        var generator=new CompoundTag();generator.putDouble("voltageLimit",50000);
        var tx=new CompoundTag();tx.putBoolean("formed",true);tx.putString("assemblyClass","INDUSTRIAL");
        tx.putInt("segments",18);tx.putInt("p",40000);tx.putInt("s",400);
        var coils=new ListTag();
        for(int j=0;j<2;j++){
            var c=new CompoundTag();c.putBoolean("secondary",j==1);c.putInt("sign",1);
            c.putLong("pos",new BlockPos(j,64,5).asLong());c.putInt("sections",j==0?4:1);
            if(j==0){c.putIntArray("windingCells",new int[]{25,25,25,25});c.putIntArray("windingLanes",new int[]{1,1,1,1});}
            else c.putIntArray("windingLanes",new int[]{1});
            coils.add(c);
        }
        tx.put("coils",coils);
        var rect=ConverterKind.LAB_EXTENDED_RECTIFIER_SINGLE;
        var inv=ConverterKind.LAB_EXTENDED_INVERTER_SINGLE;
        var devices=List.of(device(1,EmbeddedGeneratorDevices.AC_SINGLE,root("IEDGenerator",generator)),
            device(2,"supervisor",root("IEDSupervisor",tx)),device(3,"converter:"+rect.name(),new CompoundTag()),
            device(4,"converter:"+inv.name(),new CompoundTag()),load(5));
        var wires=new ArrayList<EmbeddedPermanentGrid.Cable>();
        pair(wires,100,1,0,2,0);pair(wires,102,2,2,3,0);
        pair(wires,104,3,2,4,0);pair(wires,106,4,2,5,0);
        try(var g=new EmbeddedPermanentGrid()){
            g.importAll(devices,wires);
            g.configureFamily(id(3),config(400,true));g.configureFamily(id(4),config(12,true));
            for(int tick=0;tick<100;tick++){
                // Existing synthetic high-range game shaft profile, not a Create placement test.
                g.generatorDrive(id(1),1800,1000,244,.5);
                g.tick(tick,128);
                assertFalse(g.suspended(id(1)),"game high-range chain tick "+tick);
            }
            var armature=g.livePanel(id(1));var supervisor=g.livePanel(id(2));
            var bridge=g.livePanel(id(3));var inverter=g.livePanel(id(4));
            assertEquals("",armature.getString("fault"),armature.toString());
            assertTrue(armature.getDouble("v0")>40000,armature.toString());
            assertFalse(supervisor.getBoolean("insulationTripped"),supervisor.toString());
            assertEquals(40000,supervisor.getList("coils",10).getCompound(0).getInt("capacity"));
            converterLedger(bridge);converterLedger(inverter);
            double shaft=armature.getDouble("mechanicalJ"),generated=armature.getDouble("electricalJ");
            assertTrue(shaft>0&&generated>0);
            assertEquals(shaft,generated+armature.getDouble("lossJ")+armature.getDouble("unresolvedJ")+armature.getDouble("armatureStoredJ")+armature.getDouble("armatureDampingJ")-armature.getDouble("armatureStructureJ"),Math.max(.01,shaft*.005));
            assertTrue(loadEnergy(g,5)>0);
            assertTrue(loadEnergy(g,5)<=inverter.getDouble("outputJ")+.01);
            assertTrue(bridge.getDouble("inputJ")+supervisor.getDouble("copperLossJ")
                +supervisor.getDouble("magnetizingLossJ")<=generated+Math.max(.01,generated*.03));
            assertTrue(inverter.getDouble("inputJ")<=bridge.getDouble("outputJ")+Math.max(.01,bridge.getDouble("outputJ")*.03));
            try(var restored=EmbeddedPermanentGrid.restore(g.save())){
                var after=restored.livePanel(id(4));
                assertEquals(inverter.getDouble("storedJ"),after.getDouble("storedJ"),0);
                var stop=new CompoundTag();stop.putBoolean("stop",true);restored.configureFamily(id(4),stop);
                assertFalse(restored.livePanel(id(4)).getBoolean("enabled"));
            }
        }
    }
    @Test void retryRestoresThePreTickCheckpointAndUsesOnlyAcceptedEnergy() throws ReflectiveOperationException{
        var tx=new CompoundTag();tx.putBoolean("formed",true);tx.putString("assemblyClass","STANDARD");
        tx.putInt("segments",18);tx.putInt("p",100);tx.putInt("s",100);
        var coils=new ListTag();
        for(int j=0;j<2;j++){
            var c=new CompoundTag();c.putBoolean("secondary",j==1);c.putInt("sign",1);
            c.putLong("pos",new BlockPos(j,64,5).asLong());c.putInt("sections",1);
            coils.add(c);
        }
        tx.put("coils",coils);
        var devices=List.of(device(1,EmbeddedGeneratorDevices.AC_SINGLE,new CompoundTag()),
            device(2,"supervisor",root("IEDSupervisor",tx)),load(3));
        var wires=new ArrayList<EmbeddedPermanentGrid.Cable>();
        pair(wires,100,1,0,2,0);pair(wires,102,2,2,3,0);
        try(var failed=new EmbeddedPermanentGrid();var expected=new EmbeddedPermanentGrid()){
            failed.importAll(devices,wires);expected.importAll(devices,wires);
            failed.generatorDrive(id(1),1800,1000,.25,.5);expected.generatorDrive(id(1),1800,1000,.25,.5);
            var field=EmbeddedPermanentGrid.class.getDeclaredField("byDevice");field.setAccessible(true);
            var island=((Map<?,?>)field.get(failed)).get(id(1));
            var net=island.getClass().getDeclaredField("network");net.setAccessible(true);
            var network=(io.github.jvfl2006.industrialelectrodynamics.solverlab.ElectricalNetwork)net.get(island);
            int start=network.getStamp();
            network.innerHooks.add(new io.github.jvfl2006.industrialelectrodynamics.solverlab.ISolverHook(){
                public Collection<io.github.jvfl2006.industrialelectrodynamics.solverlab.IElectricNode> coupledNodes(){return List.of();}
                public void addResidual(io.github.jvfl2006.industrialelectrodynamics.solverlab.IResidualAdder residual){
                    if(network.getStamp()>=start+2)residual.add(0,Double.NaN);
                }
            });
            failed.tick(0,128);expected.tick(0,256);
            assertFalse(failed.suspended(id(1)));assertFalse(expected.suspended(id(1)));
            assertTrue(failed.lastWorkload().attemptedSubsteps()>256);
            for(int device=1;device<=3;device++)
                assertEquivalentCheckpoint(expected.deviceState(id(device)),failed.deviceState(id(device)),"device "+device);
            var armature=failed.livePanel(id(1));
            double shaft=armature.getDouble("mechanicalJ"),output=armature.getDouble("electricalJ");
            assertTrue(shaft>0&&output>0);
            double audit=armature.getDouble("armatureAuditJ");
            // The physical ledger must close within the sum of accepted MNA
            // equation residuals plus floating-point summation roundoff.
            // Independently cap that sum; a bad solve cannot expand the tolerance.
            double scale=Math.max(1,Math.abs(shaft));
            assertTrue(audit>=0&&audit<=1e-7*scale,"accepted armature equation error "+audit);
            assertEquals(shaft,output+armature.getDouble("lossJ")+armature.getDouble("unresolvedJ")+armature.getDouble("armatureStoredJ")+armature.getDouble("armatureDampingJ")-armature.getDouble("armatureStructureJ"),
                audit+1e-10*scale,"accepted shaft energy balance");
        }
    }

    /** Reconstruction can change floating-point operation order. Require exact
     * structure, types and discrete state, and compare only finite doubles with
     * a roundoff-scale bound. This is not the solver convergence tolerance. */
    private static void assertEquivalentCheckpoint(Tag expected,Tag actual,String path){
        assertNotNull(actual,path);
        assertEquals(expected.getId(),actual.getId(),path+" type");
        if(expected instanceof CompoundTag a && actual instanceof CompoundTag b){
            assertEquals(a.getAllKeys(),b.getAllKeys(),path+" keys");
            for(String key:a.getAllKeys())assertEquivalentCheckpoint(a.get(key),b.get(key),path+"."+key);
        }else if(expected instanceof ListTag a && actual instanceof ListTag b){
            assertEquals(a.size(),b.size(),path+" size");
            for(int j=0;j<a.size();j++)assertEquivalentCheckpoint(a.get(j),b.get(j),path+"["+j+"]");
        }else if(expected instanceof DoubleTag a && actual instanceof DoubleTag b){
            double x=a.getAsDouble(),y=b.getAsDouble();
            assertTrue(Double.isFinite(x)&&Double.isFinite(y),path+" nonfinite");
            assertEquals(x,y,1e-12*Math.max(1,Math.max(Math.abs(x),Math.abs(y))),path);
        }else assertEquals(expected,actual,path);
    }

    @Test void checkpointComparisonRejectsEnergyAndDiscreteStateDifferences(){
        var a=new CompoundTag();a.putDouble("energy",2);a.putBoolean("tripped",false);
        var b=a.copy();b.putDouble("energy",2+5e-14);
        assertEquivalentCheckpoint(a,b,"roundoff");
        b.putDouble("energy",2.001);
        assertThrows(AssertionError.class,()->assertEquivalentCheckpoint(a,b,"energy"));
        b.putDouble("energy",2);b.putBoolean("tripped",true);
        assertThrows(AssertionError.class,()->assertEquivalentCheckpoint(a,b,"protection"));
    }

    private static CompoundTag station(HvdcRating rating){
        var state=new EmbeddedHvdcConverter(rating,new CompoundTag()).snapshot();
        state.getCompound("IEDHvdc").putBoolean("formed",true);
        return state;
    }
    private static CompoundTag stationCommand(HvdcRating rating,boolean rectify){
        var c=new CompoundTag();c.putBoolean("enabled",true);c.putBoolean("acToDc",rectify);
        c.putDouble("acTarget",rectify?rating.ac*.2:120);
        c.putDouble("dcTarget",rating.dc*.2);c.putDouble("hz",60);return c;
    }
    @Test void virtualHvdcStationPairsTransferEnergyAndKeepStopAcrossReload(){
        // Model-level Minecraft fixture. No physical station rating is inferred.
        for(var rating:HvdcRating.values()){
            var devices=new ArrayList<EmbeddedPermanentGrid.Device>();
            devices.add(device(1,"phase:SOURCE",new CompoundTag()));
            devices.add(device(2,"hvdc:"+rating.name(),station(rating)));
            devices.add(device(3,"hvdc:"+rating.name(),station(rating)));
            var wires=new ArrayList<EmbeddedPermanentGrid.Cable>();
            for(int j=0;j<3;j++){
                wires.add(cable(100+j,1,j,2,j));
                devices.add(load(4+j));
                wires.add(cable(110+2*j,3,j,4+j,0));
                wires.add(cable(111+2*j,4+j,1,3,(j+1)%3));
            }
            pair(wires,103,2,3,3,3);
            try(var g=new EmbeddedPermanentGrid()){
                g.importAll(devices,wires);
                var source=config(rating.ac*.2/Math.sqrt(3),true);
                source.putDouble("phase",0);source.putDouble("resistance",.25);
                source.putDouble("trip",Math.min(10000,rating.amps*2));
                g.configureFamily(id(1),source);
                g.configureFamily(id(2),stationCommand(rating,true));
                g.configureFamily(id(3),stationCommand(rating,false));
                for(int tick=0;tick<100;tick++){
                    g.tick(tick,128);
                    assertFalse(g.suspended(id(2)),rating.id+" game transfer tick "+tick);
                }
                var rect=g.livePanel(id(2));var inv=g.livePanel(id(3));
                for(var panel:List.of(rect,inv)){
                    assertEquals("",panel.getString("fault"),rating.id+" "+panel);
                    assertTrue(panel.getDouble("inputJ")>0&&panel.getDouble("outputJ")>0,rating.id+" "+panel);
                    double in=panel.getDouble("inputJ");
                    assertEquals(in,panel.getDouble("outputJ")+panel.getDouble("storedJ")+panel.getDouble("lossJ"),
                        Math.max(.01,in*.005),rating.id+" station ledger");
                }
                double loadJ=0;for(int j=0;j<3;j++){double delivered=loadEnergy(g,4+j);assertTrue(delivered>0,rating.id);loadJ+=delivered;}
                assertTrue(loadJ<=inv.getDouble("outputJ")+Math.max(.01,inv.getDouble("outputJ")*.005),rating.id);
                assertTrue(inv.getDouble("inputJ")<=rect.getDouble("outputJ")+Math.max(.01,rect.getDouble("outputJ")*.01),rating.id);
                try(var restored=EmbeddedPermanentGrid.restore(g.save())){
                    var stop=new CompoundTag();stop.putBoolean("stop",true);
                    restored.configureFamily(id(3),stop);
                    assertFalse(restored.livePanel(id(3)).getBoolean("enabled"));
                    assertEquals("STOPPED",restored.livePanel(id(3)).getString("status"));
                    for(int tick=100;tick<105;tick++)restored.tick(tick,128);
                    assertFalse(restored.suspended(id(3)),rating.id);
                    assertFalse(restored.livePanel(id(3)).getBoolean("enabled"));
                }
            }
        }
    }


    private static void acSource(List<EmbeddedPermanentGrid.Device> devices,List<EmbeddedPermanentGrid.Cable> wires,
                                 long source,int first,int phases){
        if(phases==1){
            var n=new CompoundTag();n.putBoolean("Enabled",false);n.putBoolean("EarthReference",false);
            n.putDouble("DC",0);n.putDouble("RMS",24);n.putDouble("Hz",60);
            n.putDouble("Phase",0);n.putDouble("Resistance",.25);n.putDouble("TripAmps",1000);
            devices.add(device(source,"source",root("IEDSource",n)));
            pair(wires,200+source*10,source,0,2,first);
        }else{
            devices.add(device(source,"phase:SOURCE",new CompoundTag()));
            for(int j=0;j<3;j++)wires.add(cable(200+source*10+j,source,j,2,first+j));
        }
    }
    private static void configureAc(EmbeddedPermanentGrid grid,long source,int phases,double lineV,double angle){
        if(phases==1){
            grid.configureSource(id(source),new SourceSettings(true,0,lineV,60,0,.25,1000));
        }else{
            var cfg=config(lineV/Math.sqrt(3),true);
            // The fixture source must accommodate the converter precharge, not trip before it is measured.
            cfg.putDouble("phase",angle);cfg.putDouble("resistance",.25);cfg.putDouble("trip",10000);
            grid.configureFamily(id(source),cfg);
        }
    }
    @Test void advancedAcInputFamiliesDeliverUnderLoadAndKeepStopAcrossReload(){
        for(var kind:ConverterKind.values()){
            if(kind.mode!=ConverterKind.Mode.RECTIFY&&kind.mode!=ConverterKind.Mode.FREQUENCY)continue;
            var devices=new ArrayList<EmbeddedPermanentGrid.Device>();
            var wires=new ArrayList<EmbeddedPermanentGrid.Cable>();
            devices.add(device(2,"converter:"+kind.name(),new CompoundTag()));
            acSource(devices,wires,1,0,kind.phases);
            if(kind.twelvePulse())acSource(devices,wires,8,3,3);
            int outputs=kind.mode==ConverterKind.Mode.RECTIFY?1:kind.phases;
            for(int j=0;j<outputs;j++){
                devices.add(load(3+j));
                wires.add(cable(100+j*2,2,kind.inputCount()+j,3+j,0));
                wires.add(cable(101+j*2,3+j,1,2,kind.terminals()-1));
            }
            try(var g=new EmbeddedPermanentGrid()){
                g.importAll(devices,wires);
                double input=kind.secondaryRating()*.4;
                configureAc(g,1,kind.phases,input,0);
                if(kind.twelvePulse())configureAc(g,8,3,input,30);
                var cfg=config(kind.acRating*.15,true);cfg.putDouble("hz",37);
                g.configureFamily(id(2),cfg);
                for(int tick=0;tick<100;tick++){
                    g.tick(tick,128);
                    assertFalse(g.suspended(id(2)),kind.id+" tick "+tick);
                    var sample=g.livePanel(id(2));
                    assertEquals("",sample.getString("faultCode"),kind.id+" tick "+tick+" "+sample);
                    if(kind.phases==3)assertTrue(g.livePanel(id(1)).getBoolean("live"),kind.id+" source tick "+tick+" "+g.livePanel(id(1)));
                }
                var panel=g.livePanel(id(2));
                if(kind.phases==3)assertTrue(g.livePanel(id(1)).getBoolean("live"),kind.id+" supply "+g.livePanel(id(1)));
                converterLedger(panel);
                assertTrue(panel.getBoolean("measured"),kind.id+" "+panel);
                assertTrue(panel.getDouble("outV")>0,kind.id+" "+panel);
                double delivered=0;
                for(int j=0;j<outputs;j++){double e=loadEnergy(g,3+j);assertTrue(e>.001,kind.id+" phase "+j);delivered+=e;}
                assertTrue(delivered<=panel.getDouble("outputJ")+Math.max(.01,panel.getDouble("outputJ")*.005),kind.id);
                if(kind.mode==ConverterKind.Mode.FREQUENCY){
                    assertTrue(panel.contains("outputHz"),kind.id+" "+panel);
                    assertEquals(37,panel.getDouble("outputHz"),4,kind.id);
                }
                try(var restored=EmbeddedPermanentGrid.restore(g.save())){
                    var stop=new CompoundTag();stop.putBoolean("stop",true);
                    restored.configureFamily(id(2),stop);
                    assertFalse(restored.livePanel(id(2)).getBoolean("enabled"),kind.id);
                    try(var stopped=EmbeddedPermanentGrid.restore(restored.save())){
                        assertFalse(stopped.livePanel(id(2)).getBoolean("enabled"),kind.id);
                    }
                }
            }
        }
    }

}
