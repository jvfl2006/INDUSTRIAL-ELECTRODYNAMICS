package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeEquipmentConstructionTest {
    private static CompoundTag tag(String key,CompoundTag payload){var t=new CompoundTag();t.put(key,payload);return t;}
    @Test void allModelVariantsConstructAndDetach(){
        for(var kind:PhaseKind.values()){
            var b=EmbeddedCircuitAccess.isolated(kind.count);var m=new EmbeddedPhaseModel(kind);m.buildCircuit(b);
            attachDetach(b);
        }
        for(var kind:ConverterKind.values()){
            var b=EmbeddedCircuitAccess.isolated(kind.terminals());if(kind.advanced())new EmbeddedAdvancedConverter(kind,new CompoundTag()).build(b);else new EmbeddedConverterModel(kind).buildCircuit(b);
            attachDetach(b);
        }
        for(var kind:ProtectionKind.values()){
            var b=EmbeddedCircuitAccess.isolated(kind.terminals());if(kind==ProtectionKind.SYNC)new EmbeddedSynchronizer(new CompoundTag()).build(b);else new EmbeddedProtectionModel(kind).buildCircuit(b);
            attachDetach(b);
        }
        for(var r:HvdcRating.values()){
            var b=EmbeddedCircuitAccess.isolated(5);new EmbeddedHvdcConverter(r,new CompoundTag()).build(b);attachDetach(b);
            var state=new EmbeddedHvdcConverter(r,new CompoundTag()).snapshot();state.getCompound("IEDHvdc").putBoolean("formed",true);
            var formed=EmbeddedCircuitAccess.isolated(5);new EmbeddedHvdcConverter(r,state).build(formed);attachDetach(formed);
        }
        for(var type:List.of(EmbeddedGeneratorDevices.AC_SINGLE,EmbeddedGeneratorDevices.AC_STAR,EmbeddedGeneratorDevices.AC_DELTA)){var b=EmbeddedCircuitAccess.isolated(EmbeddedGeneratorDevices.terminals(type));new EmbeddedAcGenerator(type,new CompoundTag()).build(b);attachDetach(b);}
        for(var kind:GridKind.values()){
            var cfg=new CompoundTag();cfg.putDouble("heat",20);cfg.putDouble("fuseHeat",0);cfg.putDouble("loss",0);cfg.putDouble("insulationWear",0);cfg.putDouble("limit",kind.rating);
            var d=EmbeddedPersistentGridDevice.create("grid:"+kind.name(),tag("IEDGrid",cfg));
            var n=new ElectricalNetwork(true);var nodes=new IElectricNode[kind.terminals];
            for(int i=0;i<nodes.length;i++){nodes[i]=new FloatingNode();n.addNode(nodes[i]);}
            d.bind(n,nodes);d.unbind();assertEquals(nodes.length,n.size(),kind.name());n.cleanup();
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
