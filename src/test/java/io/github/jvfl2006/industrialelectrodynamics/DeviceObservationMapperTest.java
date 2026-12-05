package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.api.DeviceReadAccess.*;
import io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.*;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DeviceObservationMapperTest {
    @Test void missingMeasurementIsNotZeroAndNoTagMutation(){
        var t=new CompoundTag();t.putString("kind","industrial_resistor");t.putDouble("resistance",10);t.putDouble("vrms",240);
        var before=t.copy();
        var d=DeviceObservationMapper.panel("industrial_resistor",2,Residency.LOADED,t);
        assertEquals(10.0,d.numbers().get("setting_ohm").doubleValue());
        assertFalse(d.numbers().containsKey("main.rms_V"));assertEquals(before,t);
        t.putBoolean("measured",true);t.putDouble("vrms",0);t.putDouble("irms",0);
        d=DeviceObservationMapper.panel("industrial_resistor",2,Residency.LOADED,t);
        assertEquals(0.0,d.numbers().get("main.rms_V").doubleValue());assertFalse(d.numbers().containsKey("main.active_W"));
    }
    @Test void transformerMeasurementsRemainSeparated(){
        var t=new CompoundTag();t.putString("kind","transformer");t.putBoolean("pmeasured",true);t.putDouble("pv",240);t.putDouble("sv",12);
        var d=DeviceObservationMapper.panel("transformer:compact",4,Residency.LOADED,t);
        assertEquals(240.0,d.numbers().get("primary.rms_V").doubleValue());assertFalse(d.numbers().containsKey("secondary.rms_V"));
        t.putBoolean("smeasured",true);
        d=DeviceObservationMapper.panel("transformer:compact",4,Residency.DETACHED_CONNECTED,t);
        assertEquals(12.0,d.numbers().get("secondary.rms_V").doubleValue());
    }
    @Test void checkpointDoesNotInventLiveReadingsOrClosedContacts(){
        var root=new CompoundTag();var t=new CompoundTag();t.putBoolean("closed",true);t.putDouble("heat",12);root.put("IEDGrid",t);var before=root.copy();
        var d=DeviceObservationMapper.checkpoint("hv_breaker",2,Residency.CATALOG_ONLY,root);
        assertEquals(Origin.CHECKPOINT,d.origin());assertTrue(d.flags().get("requested"));assertFalse(d.flags().containsKey("closed"));
        assertFalse(d.numbers().containsKey("main.rms_V"));assertEquals(before,root);
    }
    @Test void immutableValuesAndUnsolvedContracts(){
        var values=new HashMap<String,Double>();values.put("V",12d);
        var d=new DeviceObservation("test",Residency.LOADED,Origin.LIVE_MODEL,2,values,Map.of(),Map.of());
        values.put("V",24d);assertEquals(12.0,d.numbers().get("V").doubleValue());assertThrows(UnsupportedOperationException.class,()->d.numbers().put("V",9d));
        var t=new TerminalRef(new Location("minecraft:overworld",0,0,0),0);
        assertThrows(IllegalArgumentException.class,()->new TerminalObservation(t,TerminalState.UNBOUND,OptionalDouble.of(0)));
        assertThrows(IllegalArgumentException.class,()->new CableObservation(Optional.of(t),Optional.empty(),false,false,false,
            OptionalDouble.empty(),OptionalDouble.of(0),OptionalDouble.empty(),OptionalDouble.empty(),OptionalDouble.empty(),Optional.empty(),Optional.empty(),Optional.empty()));
        assertThrows(IllegalArgumentException.class,()->new DeviceObservation("test",Residency.LOADED,Origin.LIVE_MODEL,2,Map.of("x",Double.NaN),Map.of(),Map.of()));
    }
    @Test void kindIdentifiersAgreeBetweenLoadedAndDetached(){
        assertEquals(LabKind.RESISTOR_BENCH.id,DeviceObservationMapper.kindId("RESISTOR_BENCH"));
        assertEquals(GridKind.BREAKER.id,DeviceObservationMapper.kindId("grid:BREAKER"));
        assertEquals(PhaseKind.SOURCE.id,DeviceObservationMapper.kindId("phase:SOURCE"));
    }
}
