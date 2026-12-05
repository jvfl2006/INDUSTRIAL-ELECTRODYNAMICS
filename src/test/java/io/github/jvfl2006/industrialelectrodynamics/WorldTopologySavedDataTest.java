package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorldTopologySavedDataTest {
    private static UUID id(long n){return new UUID(0,n);}
    private static WorldTopologySavedData.Device device(long n,long pos){
        return new WorldTopologySavedData.Device(id(n),pos,"source",2);
    }
    private static WorldTopologySavedData.Endpoint ep(long pos,int terminal){
        return new WorldTopologySavedData.Endpoint(pos,terminal);
    }
    private static WorldTopologySavedData.Cable cable(long n,long a,long b){
        return new WorldTopologySavedData.Cable(id(n),ep(a,0),ep(b,1));
    }
    @Test void realRegistryStructureSurvivesSaveAndReconciliation(){
        var data=new WorldTopologySavedData();var a=device(1,1);var b=device(2,50000);
        var c=cable(3,1,50000);
        assertTrue(data.reconcile(List.of(a,b),List.of(c),0));
        assertEquals(1,data.revision());
        assertEquals(List.of(id(3)),data.cablesAt(50000));
        data.setDirty(false);
        assertFalse(data.reconcile(List.of(b,a),List.of(c),0));
        assertFalse(data.isDirty());
        var restored=WorldTopologySavedData.load(data.save(new CompoundTag()));
        assertFalse(restored.quarantined());assertEquals(data.graph(),restored.graph());
        assertEquals(1,restored.revision());assertEquals(List.of(id(3)),restored.cablesAt(1));
        assertTrue(restored.reconcile(List.of(a),List.of(),0));
        assertEquals(2,restored.revision());assertTrue(restored.cablesAt(1).isEmpty());
    }
    @Test void invalidObservationCannotReplacePreviousCheckpoint(){
        var data=new WorldTopologySavedData();var a=device(1,1);
        data.reconcile(List.of(a),List.of(),0);var before=data.save(new CompoundTag());
        data.setDirty(false);
        assertThrows(IllegalArgumentException.class,()->data.reconcile(List.of(a,device(1,2)),List.of(),0));
        assertThrows(IllegalArgumentException.class,()->data.reconcile(List.of(a),List.of(cable(4,1,2),cable(4,1,3)),0));
        assertEquals(before,data.save(new CompoundTag()));assertFalse(data.isDirty());
    }
    @Test void missingAndExternalEndpointsRemainVisible(){
        var data=new WorldTopologySavedData();
        var part=new WorldTopologySavedData.Cable(id(3),ep(1,9),null);
        data.reconcile(List.of(device(1,1)),List.of(part),2);
        assertEquals(2,data.graph().unresolvedEndpoints());assertEquals(2,data.graph().unidentifiedParts());
        var restored=WorldTopologySavedData.load(data.save(new CompoundTag()));
        assertEquals(data.graph(),restored.graph());
        var invalid=data.save(new CompoundTag());invalid.putInt("Schema",999);
        var bad=WorldTopologySavedData.load(invalid);
        assertTrue(bad.quarantined());assertEquals(invalid,bad.save(new CompoundTag()));
        assertThrows(IllegalStateException.class,bad::graph);
    }
}
