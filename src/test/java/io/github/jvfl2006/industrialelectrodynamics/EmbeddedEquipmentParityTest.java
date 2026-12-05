package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EmbeddedEquipmentParityTest {
    private static final class Pair {
        final ElectricalNetwork own=new ElectricalNetwork(true);
        final org.patryk3211.powergrid.electricity.sim.ElectricalNetwork ref=new org.patryk3211.powergrid.electricity.sim.ElectricalNetwork(true);
        final ArrayList<IElectricNode> nodes=new ArrayList<>();
        final ArrayList<org.patryk3211.powergrid.electricity.sim.node.OwnedFloatingNode> nativeNodes=new ArrayList<>();
        final List<EmbeddedPersistentGridDevice> devices=new ArrayList<>();
        final List<PersistentGridDevice> originals=new ArrayList<>();
        final List<ElectricWire> ownLoads=new ArrayList<>();
        final List<org.patryk3211.powergrid.electricity.sim.ElectricWire> refLoads=new ArrayList<>();
        long ownNanos,refNanos;int converged;
        Pair(int count){
            for(int i=0;i<count;i++){
                var a=new FloatingNode();
                var b=new org.patryk3211.powergrid.electricity.sim.node.OwnedFloatingNode(new org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint(BlockPos.ZERO,i));
                nodes.add(a);nativeNodes.add(b);own.addNode(a);ref.addNode(b);
            }
        }
        EmbeddedPersistentGridDevice device(String type,CompoundTag state,int... ix){
            var a=EmbeddedPersistentGridDevice.create(type,state);
            var b=PersistentGridDevice.create(type,state);
            var en=new IElectricNode[ix.length];
            var rn=new org.patryk3211.powergrid.electricity.sim.node.OwnedFloatingNode[ix.length];
            for(int i=0;i<ix.length;i++){en[i]=nodes.get(ix[i]);rn[i]=nativeNodes.get(ix[i]);}
            a.bind(own,en);b.bind(ref,rn);devices.add(a);originals.add(b);return a;
        }
        void load(int a,int b,double resistance){
            var x=new ElectricWire(resistance,nodes.get(a),nodes.get(b));var y=new org.patryk3211.powergrid.electricity.sim.ElectricWire(resistance,nativeNodes.get(a),nativeNodes.get(b));
            ownLoads.add(x);refLoads.add(y);own.addWire(x);ref.addWire(y);
        }
        void solve(int tick,int multi){
            own.prepare(multi);ref.prepare(multi);
            for(int t=0;t<multi;t++){
                long start=System.nanoTime();own.singleTick();ownNanos+=System.nanoTime()-start;
                start=System.nanoTime();ref.singleTick();refNanos+=System.nanoTime()-start;
                assertEquals(ref.isConverged(),own.isConverged(),"convergence "+tick+"/"+t);
                if(own.isConverged()){
                    converged++;
                    for(int i=1;i<nodes.size();i++)near(nativeNodes.get(i).getVoltage()-nativeNodes.get(0).getVoltage(),nodes.get(i).getVoltage()-nodes.get(0).getVoltage(),"terminal "+i);
                    for(int i=0;i<ownLoads.size();i++){
                        var x=ownLoads.get(i);var y=refLoads.get(i);
                        near(y.current(),x.current(),"load current "+i);
                        near(y.potentialDifference()*y.current(),x.potentialDifference()*x.current(),"load power "+i);
                    }
                }
            }
            for(var a:devices)a.endTick(tick);
            for(var b:originals)b.endTick(tick);
        }
        void close(){for(var a:devices)a.unbind();for(var b:originals)b.unbind();own.cleanup();ref.cleanup();}
    }
    private static void near(double a,double b,String label){
        assertTrue(Double.isFinite(a)&&Double.isFinite(b),label);
        assertEquals(a,b,Math.max(1e-6,Math.abs(a)*1e-7),label);
    }
    private static CompoundTag tag(String key,CompoundTag payload){var t=new CompoundTag();t.put(key,payload);return t;}
    private static CompoundTag source(double dc,double rms,double hz){
        var c=new CompoundTag();c.putBoolean("Enabled",true);c.putBoolean("EarthReference",false);
        c.putDouble("DC",dc);c.putDouble("RMS",rms);c.putDouble("Hz",hz);c.putDouble("Phase",0);c.putDouble("Resistance",.25);c.putDouble("TripAmps",1000);
        return tag("IEDSource",c);
    }
    private static CompoundTag resistor(){
        var c=new CompoundTag();c.putDouble("temperature",20);c.putDouble("dissipated",0);c.putDouble("damage",0);c.putDouble("resistance",10);return tag("IEDDevice",c);
    }
    private static CompoundTag reactive(double value){
        var c=new CompoundTag();c.putDouble("value",value);c.putDouble("resistance",.1);c.putDouble("reactiveVoltage",0);c.putDouble("reactiveCurrent",0);return tag("IEDDevice",c);
    }
    private static CompoundTag battery(){
        var c=new CompoundTag();c.putString("chemistry","LEAD_AGM");c.putDouble("soc",.5);c.putDouble("soh",1);c.putDouble("temperature",25);
        for(var key:List.of("polarization","cycles","damage","heatJ","terminalJ"))c.putDouble(key,0);
        return tag("IEDBattery",c);
    }
    @Test void sourceResistorReactiveAndSavedEnergy(){
        var p=new Pair(3);
        try{
            var s=p.device("source",source(24,12,60),0,1);
            var r=p.device("RESISTOR_BENCH",resistor(),0,2);
            var c=p.device("CAPACITOR",reactive(.002),2,1);
            for(int t=0;t<40;t++)p.solve(t,64);
            assertTrue(p.own.isConverged());
            var refSource=p.originals.get(0).snapshot().getCompound("IEDSource");
            var ownSource=s.snapshot().getCompound("IEDSource");
            for(var key:List.of("Angle","DeliveredJ","InternalLossJ"))near(refSource.getDouble(key),ownSource.getDouble(key),key);
            var refRes=p.originals.get(1).snapshot().getCompound("IEDDevice");
            var ownRes=r.snapshot().getCompound("IEDDevice");
            for(var key:List.of("temperature","dissipated","damage"))near(refRes.getDouble(key),ownRes.getDouble(key),key);
            assertTrue(ownRes.getDouble("dissipated")>0);
            var refCap=p.originals.get(2).snapshot().getCompound("IEDDevice");
            var ownCap=c.snapshot().getCompound("IEDDevice");
            near(refCap.getDouble("reactiveVoltage"),ownCap.getDouble("reactiveVoltage"),"capacitor history");
            var saved=c.snapshot();c.unbind();p.originals.get(2).unbind();
            var restored=EmbeddedPersistentGridDevice.create("CAPACITOR",saved);
            assertEquals(saved,restored.snapshot());
        }finally{p.close();}
    }
    @Test void batteryDischargeAndState(){
        var p=new Pair(2);
        try{
            var b=p.device("BATTERY_TEST",battery(),0,1);p.load(0,1,10);
            for(int t=0;t<40;t++)p.solve(t,8);
            assertTrue(p.own.isConverged());
            var a=b.snapshot().getCompound("IEDBattery");var r=p.originals.get(0).snapshot().getCompound("IEDBattery");
            for(var k:List.of("soc","soh","polarization","temperature","cycles","damage","heatJ","terminalJ"))near(r.getDouble(k),a.getDouble(k),k);
            assertTrue(a.getDouble("soc")<.5);
        }finally{p.close();}
    }
    @Test void transformerWithRealIedWindingModel(){
        var p=new Pair(4);
        try{
            p.device("source",source(0,24,60),0,1);
            var cfg=new CompoundTag();cfg.putInt("p",100);cfg.putInt("s",50);
            p.device("transformer:compact",tag("IEDTransformer",cfg),0,1,2,3);p.load(2,3,20);
            for(int t=0;t<40;t++)p.solve(t,64);
            assertTrue(p.own.isConverged());
            assertTrue(Math.abs(p.nodes.get(2).getVoltage()-p.nodes.get(3).getVoltage())>.1);
        }finally{p.close();}
    }
    @Test void allModelVariantsConstructAndDetach(){
        for(var kind:PhaseKind.values()){
            var b=EmbeddedCircuitAccess.isolated(kind.count);var m=new EmbeddedPhaseModel(kind);m.buildCircuit(b);
            attachDetach(b);
        }
        for(var kind:ConverterKind.values()){
            var b=EmbeddedCircuitAccess.isolated(kind.terminals());var m=new EmbeddedConverterModel(kind);m.buildCircuit(b);
            attachDetach(b);
        }
        for(var kind:ProtectionKind.values()){
            var b=EmbeddedCircuitAccess.isolated(kind.terminals());var m=new EmbeddedProtectionModel(kind);m.buildCircuit(b);
            attachDetach(b);
        }
        for(var kind:GridKind.values()){
            var cfg=new CompoundTag();cfg.putDouble("heat",20);cfg.putDouble("fuseHeat",0);cfg.putDouble("loss",0);cfg.putDouble("insulationWear",0);cfg.putDouble("limit",kind.rating);
            var d=EmbeddedPersistentGridDevice.create("grid:"+kind.name(),tag("IEDGrid",cfg));
            var n=new ElectricalNetwork(true);var nodes=new IElectricNode[kind.terminals];
            for(int i=0;i<nodes.length;i++){nodes[i]=new FloatingNode();n.addNode(nodes[i]);}
            d.bind(n,nodes);d.unbind();assertEquals(nodes.length,n.size(),kind.name());n.cleanup();
        }
    }
    @Test void groundAndMeshFiniteCircuitMatchesLegacyModel(){
        var p=new Pair(6);
        try{
            p.device("source",source(24,0,0),0,1);
            p.device("RESISTOR_BENCH",resistor(),0,2);
            var c=new CompoundTag();c.putDouble("heat",0);c.putDouble("stress",0);c.putDouble("fuseHeat",0);c.putDouble("loss",0);c.putDouble("insulationWear",0);c.putDouble("limit",500);
            new GroundElectrodeState(.5,true).write(c);
            p.device("grid:GROUND",tag("IEDGrid",c),1);
            var mesh=c.copy();mesh.putDouble("limit",1800);
            p.device("grid:MESH",tag("IEDGrid",mesh),2,3,4,5);
            new GroundElectrodeState(.8,true).write(c);
            p.device("grid:GROUND",tag("IEDGrid",c),3);
            for(int t=0;t<20;t++)p.solve(t,8);
            assertTrue(p.own.isConverged());
            assertTrue(Math.abs(p.nodes.get(0).getVoltage()-p.nodes.get(2).getVoltage())>10);
        }finally{p.close();}
    }
    @Test void chargerAndApiObservationParity(){
        var p=new Pair(4);
        try{
            p.device("source",source(24,0,0),0,1);
            var m=new LeadChargerModel();m.configure(LeadChargerModelTest.settings());var state=new CompoundTag();m.writeState(state);
            var charger=p.device("lead_charger",state,0,1,2,3);p.load(2,3,10);
            for(int t=0;t<40;t++)p.solve(t,64);
            assertTrue(p.converged>0);
            var residency=io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.Residency.DETACHED_CONNECTED;
            var own=DeviceObservationMapper.panel("lead_charger",4,residency,charger.apiPanel());
            var ref=DeviceObservationMapper.panel("lead_charger",4,residency,p.originals.get(1).apiPanel());
            assertEquals(ref.kind(),own.kind());assertEquals(ref.origin(),own.origin());assertEquals(ref.terminalCount(),own.terminalCount());
            assertEquals(ref.flags(),own.flags());assertEquals(ref.text(),own.text());assertEquals(ref.numbers().keySet(),own.numbers().keySet());
            for(var key:ref.numbers().keySet())near(ref.numbers().get(key),own.numbers().get(key),key);
            assertTrue(own.numbers().containsKey("stored_J"));
        }finally{p.close();}
    }
    @Test void multipleFrequenciesAndLoadPowerParity(){
        for(double hz:new double[]{0,16.7,50,60,120}){
            var p=new Pair(3);
            try{
                var src=p.device("source",source(hz==0?24:0,hz==0?0:24,hz),0,1);
                p.device("REACTOR",reactive(.02),0,2);p.load(2,1,10);
                for(int t=0;t<20;t++)p.solve(t,128);
                assertTrue(p.converged>0,"frequency "+hz);
                assertTrue(src.snapshot().getCompound("IEDSource").getDouble("DeliveredJ")>0,"source must actually deliver energy at "+hz);
            }finally{p.close();}
        }
    }
    @Test void scaledNetworkConvergenceAndTiming(){
        for(int size:new int[]{16,64,256}){
            var p=new Pair(size+2);
            try{
                p.device("source",source(24,0,0),0,1);
                for(int i=2;i<size+2;i++){p.load(i==2?0:i-1,i,.05);p.load(i,1,100);}
                for(int t=0;t<5;t++)p.solve(t,8); // warm-up
                p.ownNanos=p.refNanos=0;p.converged=0;
                for(int t=5;t<25;t++)p.solve(t,8);
                assertEquals(160,p.converged,"all scaled DC substeps converge");
                System.out.printf(java.util.Locale.ROOT,"REGRESSION_BENCH nodes=%d steps=%d native_ms=%.3f pg_ms=%.3f%n",
                    size+2,p.converged,p.ownNanos/1e6,p.refNanos/1e6);
            }finally{p.close();}
        }
    }
    private static void compareSwitchTags(CompoundTag a,CompoundTag b,String label){
        assertEquals(a.getAllKeys(),b.getAllKeys(),label);
        for(var key:a.getAllKeys()){
            var x=a.get(key);var y=b.get(key);assertEquals(x.getId(),y.getId(),label+" "+key);
            if(x instanceof net.minecraft.nbt.DoubleTag)near(a.getDouble(key),b.getDouble(key),label+" "+key);
            else if(x instanceof net.minecraft.nbt.ListTag xs&&y instanceof net.minecraft.nbt.ListTag ys){
                assertEquals(xs.size(),ys.size(),label+" "+key);
                for(int j=0;j<xs.size();j++)compareSwitchTags(xs.getCompound(j),ys.getCompound(j),label+" "+key+"["+j+"]");
            }else assertEquals(x,y,label+" "+key);
        }
    }
    @Test void airSwitchManoeuvresMatchLegacyAtEverySubstep(){
        for(var kind:GridKind.values())if(kind.airSwitch){
            for(boolean large:new boolean[]{false,true}){
                var p=new Pair(3);
                try{
                    var supply=source(24,0,0);var earth=supply.getCompound("IEDSource");
                    earth.putBoolean("EarthReference",true);earth.putDouble("EarthQuality",1);
                    p.device("source",supply,0,1);
                    var c=new CompoundTag();c.putDouble("heat",0);c.putDouble("stress",0);c.putDouble("fuseHeat",0);c.putDouble("loss",0);c.putDouble("insulationWear",0);c.putDouble("limit",kind.rating);
                    AirSwitchGeometry.of(large?LargeEquipmentLayout.of(kind):null).write(c);
                    var own=(EmbeddedPersistentGridSeriesDevice)p.device("grid:"+kind.name(),tag("IEDGrid",c),0,2);
                    var ref=(PersistentGridSeriesDevice)p.originals.get(1);p.load(2,1,10);
                    own.command(true,false,kind.rating);ref.command(true,false,kind.rating);
                    boolean arced=false;
                    for(int t=0;t<70;t++){
                        if(t==25){own.command(false,false,kind.rating);ref.command(false,false,kind.rating);}
                        if(t==30){own.weather(true);ref.weather(true);}
                        if(t==50){own.command(true,false,kind.rating);ref.command(true,false,kind.rating);}
                        p.solve(t,16);
                        compareSwitchTags(ref.snapshot().getCompound("IEDGrid"),own.snapshot().getCompound("IEDGrid"),kind+" "+large+" tick "+t);
                        compareSwitchTags(ref.apiPanel(),own.apiPanel(),"API "+kind);
                        if(t==24)assertTrue(own.apiPanel().getBoolean("closed"));
                        if(t==25)assertFalse(own.apiPanel().getBoolean("closed"));
                        if(t==49)assertEquals(0,own.motion);
                        arced|=own.snapshot().getCompound("IEDGrid").getList("branches",10).getCompound(0).getDouble("Energy")>0;
                    }
                    assertTrue(arced,"opening under load must create arc energy: "+kind);
                    assertTrue(p.converged>0);
                }finally{p.close();}
            }
        }
    }
    @Test void teslaRfEnvelopeMatchesAcrossDcAcAndDetunedDesigns(){
        for(double hz:new double[]{0,60})for(double trim:new double[]{.75,1,1.25}){
            var p=new Pair(2);
            try{
                p.device("source",source(hz==0?100:0,hz==0?0:100,hz),0,1);
                var a=(EmbeddedTeslaDevice)p.device("tesla",TeslaNativeModelTest.formed(true,2,3,trim),0,1);
                var b=(PersistentTeslaDevice)p.originals.get(1);b.model.command(true);
                for(int t=0;t<60;t++){
                    if(t==15){a.model.input.demandW(25);b.model.input.demandW(25);}
                    if(t==45){a.model.command(false);b.model.command(false);}
                    p.solve(t,64);
                    var x=a.model.controller.snapshot();var y=b.model.controller.snapshot();
                    near(y.storedJ(),x.storedJ(),"RF stored");near(y.heatJ(),x.heatJ(),"RF heat");
                    near(y.lossJ(),x.lossJ(),"RF loss");near(y.inputW(),x.inputW(),"RF input");
                    assertEquals(y.fault(),x.fault());
                    var api=a.apiPanel();assertEquals("NO WORLD TARGET",api.getString("arcMode"));
                    assertEquals(0,api.getDouble("discharge"));
                }
                assertTrue(p.converged>0);
                assertTrue(a.model.controller.snapshot().lossJ()>0);
            }finally{p.close();}
        }
    }
    @Test void fixedMetersAndCtPtPublishEquivalentSolvedValues(){
        for(var kind:List.of(LabKind.MULTIMETER,LabKind.AMMETER,LabKind.OSCILLOSCOPE)){
            var p=new Pair(3);
            try{
                p.device("source",source(0,100,60),0,1);
                var cfg=new CompoundTag();cfg.putDouble("value",kind.defaultValue);cfg.putDouble("resistance",kind.defaultResistance);
                var m=p.device(kind.name(),tag("IEDDevice",cfg),0,2);p.load(2,1,100);
                for(int t=0;t<30;t++)p.solve(t,64);
                var a=m.apiPanel();var b=p.originals.get(1).apiPanel();
                assertTrue(a.getBoolean("measured"));
                for(String key:List.of("vrms","irms","watts","va","pf"))near(b.getDouble(key),a.getDouble(key),kind+" "+key);
                if(kind==LabKind.OSCILLOSCOPE){assertTrue(a.getIntArray("trace").length>0);assertEquals(b.getIntArray("trace").length,a.getIntArray("trace").length);}
            }finally{p.close();}
        }
        for(var kind:GridKind.values())if(kind.currentTransformer()||kind.voltageTransformer()){
            var p=new Pair(5);
            try{
                p.device("source",source(0,100,60),0,1);
                var cfg=new CompoundTag();cfg.putDouble("heat",0);cfg.putDouble("stress",0);cfg.putDouble("fuseHeat",0);cfg.putDouble("loss",0);cfg.putDouble("insulationWear",0);cfg.putDouble("limit",kind.rating);
                var m=p.device("grid:"+kind.name(),tag("IEDGrid",cfg),0,2,3,4);
                p.load(2,1,100);p.load(3,4,10);
                for(int t=0;t<30;t++)p.solve(t,64);
                var a=m.apiPanel();var b=p.originals.get(1).apiPanel();
                assertTrue(a.getBoolean("primaryMeasured"));assertTrue(a.getBoolean("secondaryMeasured"));assertTrue(a.getBoolean("aux"));
                for(String key:List.of("primaryV","auxV","auxI","burdenI"))near(b.getDouble(key),a.getDouble(key),kind+" "+key);
            }finally{p.close();}
        }
    }
    @Test void activeProbeCapacitanceAndInductanceCompareToLegacy(){
        for(var mode:List.of(DM300Mode.CAP,DM300Mode.IND)){
            var p=new Pair(2);
            try{
                var a=p.device(mode==DM300Mode.CAP?"CAPACITOR":"REACTOR",reactive(mode==DM300Mode.CAP?.001:.1),0,1);
                p.own.addWire(new ElectricWire(1,p.nodes.get(1),null));
                p.ref.addWire(new org.patryk3211.powergrid.electricity.sim.ElectricWire(1,p.nativeNodes.get(1),null));
                var x=new EmbeddedDM300Probe.Branch(p.nodes.get(0),p.nodes.get(1),mode);
                var y=new DM300ProbeLink.Branch(p.nativeNodes.get(0),p.nativeNodes.get(1),mode);
                p.own.addWire(x);p.ref.addWire(y);
                for(int t=0;t<55;t++)p.solve(t,128);
                var u=x.result();var v=y.result();assertEquals(v.status(),u.status());assertEquals("TEST OK",u.status());
                near(v.value(),u.value(),mode+" reading");
                assertEquals(mode==DM300Mode.CAP?.001:.1,u.value(),mode==DM300Mode.CAP?.0001:.01);
            }finally{p.close();}
        }
    }
    private static void attachDetach(EmbeddedCircuitAccess b){
        var n=new ElectricalNetwork(true);for(var t:b.terminals())n.addNode(t);
        b.attach(n);assertTrue(!b.wires().isEmpty()||!b.internal().isEmpty());
        b.detach();assertEquals(b.terminals().size(),n.size());
        for(var w:b.wires())assertNull(w.getNetwork());
        for(var i:b.internal())assertNull(i.getNetwork());
        assertThrows(IllegalStateException.class,()->b.attach(n));n.cleanup();
    }
}
