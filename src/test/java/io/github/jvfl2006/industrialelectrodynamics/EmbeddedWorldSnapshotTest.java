package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EmbeddedWorldSnapshotTest {
    private static UUID id(long i){return new UUID(0,i);}
    private static final long A=new BlockPos(0,64,0).asLong(),B=new BlockPos(0,64,1750).asLong(),C=new BlockPos(500,64,500).asLong();
    private static EmbeddedWorldSnapshot.Entry source(){
        var c=new CompoundTag();c.putBoolean("Enabled",true);c.putBoolean("EarthReference",false);
        c.putDouble("DC",240);c.putDouble("RMS",0);c.putDouble("Hz",0);c.putDouble("Phase",0);c.putDouble("Resistance",.25);c.putDouble("TripAmps",1000);
        var t=new CompoundTag();t.put("IEDSource",c);return new EmbeddedWorldSnapshot.Entry(id(1),A,"source",t,true,true);
    }
    private static EmbeddedWorldSnapshot.Entry resistor(){
        var c=new CompoundTag();c.putDouble("temperature",20);c.putDouble("dissipated",0);c.putDouble("damage",0);c.putDouble("resistance",100);
        var t=new CompoundTag();t.put("IEDDevice",c);return new EmbeddedWorldSnapshot.Entry(id(2),B,"RESISTOR_BENCH",t,true,false);
    }
    private static EmbeddedWorldSnapshot.Endpoint ep(long pos,int terminal){return new EmbeddedWorldSnapshot.Endpoint(pos,terminal);}
    private static EmbeddedWorldSnapshot.Part part(long id,int t){return new EmbeddedWorldSnapshot.Part(id(id),ep(A,t),ep(B,t),.25,true);}
    @Test void captureEntireConnectedComponentIncludingUnloadedView(){
        var s=source();var r=resistor();var initial=s.state();
        try(var c=EmbeddedWorldSnapshot.build(A,List.of(s,r),List.of(part(11,0),part(12,1),
            new EmbeddedWorldSnapshot.Part(id(99),ep(C,0),null,1,false)))){
            assertEquals(2,c.grid().status().devices());assertEquals(2,c.grid().status().cables());
            assertEquals(1,c.grid().status().residentViews());assertEquals(id(2),c.positions().get(B));
            for(int i=0;i<20;i++)c.grid().tick(i,8);
            var a=new EmbeddedPermanentGrid.Terminal(id(2),0);var b=new EmbeddedPermanentGrid.Terminal(id(2),1);
            assertTrue(c.grid().voltage(a,b).orElseThrow()>230);
            assertTrue(Math.abs(c.grid().cableCurrent(id(11)).orElseThrow())>1);
            assertEquals(initial,s.state(),"input checkpoint must not mutate");
            assertEquals(0,initial.getCompound("IEDSource").getDouble("DeliveredJ"),0);
        }
    }
    @Test void rejectPartialCaptureInsteadOfSilentlyDroppingConnections(){
        var s=source();var r=resistor();
        assertThrows(IllegalArgumentException.class,()->EmbeddedWorldSnapshot.build(A,List.of(s),List.of(part(11,0))));
        assertThrows(IllegalArgumentException.class,()->EmbeddedWorldSnapshot.build(A,List.of(s,r),List.of(part(11,0),
            new EmbeddedWorldSnapshot.Part(id(12),ep(B,1),null,1,false))));
        assertThrows(IllegalArgumentException.class,()->EmbeddedWorldSnapshot.build(A,List.of(s,r),List.of(
            new EmbeddedWorldSnapshot.Part(id(12),ep(A,99),ep(B,1),1,true))));
        assertThrows(IllegalArgumentException.class,()->EmbeddedWorldSnapshot.build(A,List.of(s,r),List.of()));
    }
    @Test void preflightChecksAllSavedPartsIncludingDisconnectedNetworks(){
        var s=source();var r=resistor();
        var bad=new EmbeddedWorldSnapshot.Part(id(99),ep(C,0),null,Double.NaN,false);
        var audit=EmbeddedTopologyAudit.inspect(List.of(s,r),List.of(part(11,0),bad,part(11,1)));
        assertEquals(2,audit.devices());assertEquals(3,audit.cables());assertEquals(1,audit.resident());
        assertTrue(audit.problems()>=5);
        assertTrue(audit.details().stream().anyMatch(v->v.contains("duplicate cable")));
        assertTrue(audit.details().stream().anyMatch(v->v.contains("unresolved terminal")));
        assertTrue(audit.details().stream().anyMatch(v->v.contains("external/unknown endpoint")));
        assertTrue(audit.summary().contains("ownership unchanged"));
    }
    @Test void preflightDoesNotMutateCheckpointAndRejectsDuplicateIdentity(){
        var s=source();var before=s.state();
        var duplicate=new EmbeddedWorldSnapshot.Entry(s.token(),C,s.type(),s.state(),false,false);
        var audit=EmbeddedTopologyAudit.inspect(List.of(s,duplicate),List.of());
        assertEquals(2,audit.problems());
        assertEquals(before,s.state());
        var clean=EmbeddedTopologyAudit.inspect(List.of(s,resistor()),List.of());
        assertEquals(0,clean.problems());
        assertTrue(clean.summary().contains("not an activation authorization"));
    }
    @Test void fullMigrationIncludesIsolatedDevicesAndRejectsIncompleteParts(){
        var s=source();var r=resistor();
        var isolated=new EmbeddedWorldSnapshot.Entry(id(3),C,r.type(),r.state(),true,false);
        var profile=io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile.IED_COPPER_16_INSULATED;
        var heat=new io.github.jvfl2006.industrialelectrodynamics.physics.RemoteCableThermal.State(
            profile,1750,20,profile.thermalCapacity(1750),1,20,175,0,2,false,false);
        var parts=List.of(new EmbeddedWorldSnapshot.Part(id(11),ep(A,0),ep(B,0),.25,true,heat),
            new EmbeddedWorldSnapshot.Part(id(12),ep(A,1),ep(B,1),.25,true,heat));
        try(var capture=EmbeddedWorldSnapshot.buildAll(List.of(s,r,isolated),parts)){
            assertEquals(3,capture.grid().status().devices());
            assertEquals(2,capture.grid().status().cables());
            assertEquals(2,capture.grid().status().islands());
            assertEquals(0,capture.grid().status().solvedTicks());
            var saved=capture.grid().save();
            var checkpoint=new EmbeddedMigrationCheckpoint();
            checkpoint.replace(saved);
            var before=checkpoint.save(new CompoundTag());
            var bad=saved.copy();bad.putInt("Schema",999);
            assertThrows(IllegalArgumentException.class,()->checkpoint.replace(bad));
            assertEquals(before,checkpoint.save(new CompoundTag()));
            assertEquals(before,EmbeddedMigrationCheckpoint.load(before).save(new CompoundTag()));
        }
        assertThrows(IllegalArgumentException.class,()->EmbeddedWorldSnapshot.buildAll(List.of(s,r,isolated),List.of(part(11,0))));
    }
}
