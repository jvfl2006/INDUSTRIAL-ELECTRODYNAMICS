package io.github.jvfl2006.industrialelectrodynamics;

import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import org.patryk3211.powergrid.electricity.base.IElectricEntity.CircuitBuilder;
import org.patryk3211.powergrid.electricity.sim.AbstractElectricWire;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.node.INode;
import org.patryk3211.powergrid.electricity.sim.node.OwnedFloatingNode;
import static org.junit.jupiter.api.Assertions.*;

class ApiAdapterTest {
    @Test void forwardsOriginalNodesComponentsAndFloatResistance(){
        var external=new ArrayList<OwnedFloatingNode>();
        var internal=new ArrayList<INode>();
        var wires=new ArrayList<AbstractElectricWire>();
        var nativeBuilder=new CircuitBuilder(BlockPos.ZERO,external,internal,wires);
        var api=new PowerGridCircuitAccess(nativeBuilder);
        api.setTerminalCount(4);
        assertEquals(4,external.size());
        var a=api.terminalNode(0);var b=api.terminalNode(1);
        assertSame(external.get(0),a);assertSame(external.get(1),b);
        var n=api.addInternalNode();assertSame(n,internal.get(0));
        var wire=new ElectricWire(.125f,a,n);api.addWire(wire);assertSame(wire,wires.get(0));
        api.connect(.375f,n,b);
        assertEquals(.375,assertInstanceOf(ElectricWire.class,wires.get(1)).getResistance(),0);
        api.couple(2f,.001f,a,b,api.terminalNode(2),api.terminalNode(3));
        assertEquals(2,internal.size());
        nativeBuilder.rebuildExternal(false);api.setTerminalCount(4);
        assertSame(a,api.terminalNode(0));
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
