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
            own.addWire(new ElectricWire(resistance,nodes.get(a),nodes.get(b)));
            ref.addWire(new org.patryk3211.powergrid.electricity.sim.ElectricWire(resistance,nativeNodes.get(a),nativeNodes.get(b)));
        }
        void solve(int tick,int multi){
            own.prepare(multi);ref.prepare(multi);
            for(int t=0;t<multi;t++){
                own.singleTick();ref.singleTick();
                assertEquals(ref.isConverged(),own.isConverged(),"convergence "+tick+"/"+t);
                if(own.isConverged())for(int i=1;i<nodes.size();i++)
                    near(nativeNodes.get(i).getVoltage()-nativeNodes.get(0).getVoltage(),nodes.get(i).getVoltage()-nodes.get(0).getVoltage(),"terminal "+i);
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
            if(kind.airSwitch)continue;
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
    private static void attachDetach(EmbeddedCircuitAccess b){
        var n=new ElectricalNetwork(true);for(var t:b.terminals())n.addNode(t);
        b.attach(n);assertTrue(!b.wires().isEmpty()||!b.internal().isEmpty());
        b.detach();assertEquals(b.terminals().size(),n.size());
        for(var w:b.wires())assertNull(w.getNetwork());
        for(var i:b.internal())assertNull(i.getNetwork());
        assertThrows(IllegalStateException.class,()->b.attach(n));n.cleanup();
    }
}
