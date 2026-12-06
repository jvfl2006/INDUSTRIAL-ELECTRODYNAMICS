package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ApiAdapterTest {
    @Test void nativeBuilderPreservesNodesComponentsAndFloatResistance(){
        var api=EmbeddedCircuitAccess.isolated(4);
        api.setTerminalCount(4);
        var a=api.terminalNode(0);var b=api.terminalNode(1);
        assertSame(api.terminals().get(0),a);assertSame(api.terminals().get(1),b);
        var n=api.addInternalNode();assertSame(n,api.internal().get(0));
        var wire=new ElectricWire(.125f,a,n);api.addWire(wire);assertSame(wire,api.wires().get(0));
        api.connect(.375f,n,b);
        assertEquals(.375,assertInstanceOf(ElectricWire.class,api.wires().get(1)).getResistance(),0);
        api.couple(2f,.001f,a,b,api.terminalNode(2),api.terminalNode(3));
        assertEquals(2,api.internal().size());
        api.setTerminalCount(4);assertSame(a,api.terminalNode(0));
        assertThrows(IllegalArgumentException.class,()->api.setTerminalCount(3));
        var network=new ElectricalNetwork(true);
        try{for(var t:api.terminals())network.addNode(t);api.attach(network);api.detach();
            assertEquals(4,network.size());assertNull(wire.getNetwork());
        }finally{network.cleanup();}
    }
    @Test void dm300PublicationDoesNotRecomputeOrInventValue(){
        var out=new CompoundTag();out.putString("mode","ACV");out.putString("status","LIVE");
        out.putBoolean("valid",true);out.putDouble("value",240.25);out.putDouble("v",239.5);
        var before=out.copy();var m=RuntimeTelemetry.instrumentReading(8,0,out);
        assertTrue(m.valid());assertEquals(240.25,m.value().orElseThrow(),0);assertEquals(239.5,m.metrics().get("v"),0);
        assertEquals(before,out);
        out.putBoolean("valid",false);out.putString("status","OL");
        assertTrue(RuntimeTelemetry.instrumentReading(9,0,out).value().isEmpty());
        out.putBoolean("valid",true);out.putDouble("value",Double.NaN);
        assertFalse(RuntimeTelemetry.instrumentReading(10,0,out).valid());
    }
}
