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
    @Test void physicalPayloadRoundTripAndOldSchemaRemainReadable(){
        var profile=io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile.IED_COPPER_16_INSULATED;
        var thermal=new io.github.jvfl2006.industrialelectrodynamics.physics.RemoteCableThermal.State(
            profile,10,70,profile.thermalCapacity(10),1,20,150,0,20,true,false);
        var v=new io.github.jvfl2006.industrialelectrodynamics.visual.CableVisual(id(3),
            new net.minecraft.world.phys.Vec3(0,64,0),new net.minecraft.world.phys.Vec3(10,64,0),
            1.04,1.04,.035f,new net.minecraft.resources.ResourceLocation("powergrid","textures/special/copper_wire.png"),-1);
        var physical=new PhysicalCableSnapshot(id(3),thermal.resistance(),thermal,v);
        var data=new WorldTopologySavedData();
        data.reconcile(List.of(device(1,1),device(2,2)),
            List.of(new WorldTopologySavedData.Cable(id(3),ep(1,0),ep(2,1),physical)),0);
        var saved=data.save(new CompoundTag());
        assertEquals(physical,WorldTopologySavedData.load(saved).graph().cables().get(id(3)).physical());
        assertThrows(IllegalArgumentException.class,()->new WorldTopologySavedData.Cable(id(4),ep(1,0),ep(2,1),physical));
        var old=saved.copy();old.putInt("Schema",1);old.getList("Cables",10).getCompound(0).remove("Physical");
        var restored=WorldTopologySavedData.load(old);
        assertFalse(restored.quarantined());assertNull(restored.graph().cables().get(id(3)).physical());
        var bad=saved.copy();bad.getList("Cables",10).getCompound(0).getCompound("Physical").putDouble("R",Double.NaN);
        assertTrue(WorldTopologySavedData.load(bad).quarantined());
    }
}
