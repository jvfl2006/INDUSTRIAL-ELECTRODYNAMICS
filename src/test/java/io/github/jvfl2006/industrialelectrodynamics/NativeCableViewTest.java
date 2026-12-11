package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeCableViewTest {
    private static UUID id(long n){return new UUID(0,n);}
    private static final BlockPos A=new BlockPos(0,64,0),B=new BlockPos(16,64,0);
    private static NativeCableViewState install(long id,CableProfile p){
        return NativeCableInstallation.create(id(id),new CableSavedState.Endpoint(A,0),new CableSavedState.Endpoint(B,0),A.getCenter(),B.getCenter(),NativeCableMaterial.of(p),0x413c31);
    }
    private static EmbeddedGridSavedData fixture(){
        var data=new EmbeddedGridSavedData();var s=new CompoundTag();s.putBoolean("Enabled",true);s.putBoolean("EarthReference",false);s.putDouble("DC",24);s.putDouble("RMS",0);s.putDouble("Hz",0);s.putDouble("Phase",0);s.putDouble("Resistance",.25);s.putDouble("TripAmps",1000);
        var src=new CompoundTag();src.put("IEDSource",s);
        var r=new CompoundTag();r.putDouble("resistance",10);r.putDouble("temperature",20);r.putDouble("dissipated",0);r.putDouble("damage",0);
        var load=new CompoundTag();load.put("IEDDevice",r);
        data.grid().importAll(List.of(new EmbeddedPermanentGrid.Device(id(1),A.asLong(),"source",src),new EmbeddedPermanentGrid.Device(id(2),B.asLong(),"RESISTOR_BENCH",load)),List.of(new EmbeddedPermanentGrid.Cable(id(12),new EmbeddedPermanentGrid.Terminal(id(1),1),new EmbeddedPermanentGrid.Terminal(id(2),1),.01)));
        return data;
    }
    @Test void allFiveMaterialsRetainPlacementAndThermalParameters(){
        for(var p:CableProfile.values()){
            if(p.legacy())continue;
            var m=NativeCableMaterial.of(p);var s=install(10,p);
            assertEquals(8,s.installation().count());assertEquals(p,NativeCableMaterial.fromItem(m.item()).profile());
            assertEquals(p.resistance(16*Math.sqrt(1.02),22),s.physical().resistance(),1e-9);
            assertEquals(p.thermalCapacity(16),s.physical().thermal().capacity(),.001);
            assertEquals(s,NativeCableViewState.read(s.write()));
            assertThrows(IllegalArgumentException.class,()->NativeCableInstallation.create(id(11),s.installation().a(),s.installation().b(),Vec3.ZERO,new Vec3(1000,0,0),m,0));
        }
    }
    @Test void unloadReloadKeepsGraphAndStaleLeaseCannotDestroyReplacement(){
        try(var data=fixture()){
            var owner=new NativeCableViewOwner(data);var state=install(10,CableProfile.IED_COPPER_16_INSULATED);
            owner.install(state);var first=owner.attach(state);
            assertThrows(IllegalStateException.class,()->owner.attach(state));
            data.tick(1,32);assertTrue(owner.current(first).orElseThrow()>0);
            assertTrue(owner.detach(first));assertTrue(data.grid().cableSpec(id(10)).isPresent());
            var second=owner.attach(state);assertFalse(owner.destroy(first));assertTrue(owner.owns(second));
            data.tick(2,32);assertTrue(owner.current(second).orElseThrow()>0);
            data.disconnectPhysical(id(10));owner.install(state);
            var replacement=owner.attach(state);assertFalse(owner.destroy(second));assertTrue(owner.owns(replacement));
            assertTrue(owner.destroy(replacement));assertTrue(data.grid().cableSpec(id(10)).isEmpty());
        }
    }
    @Test void checkpointContainsInstallationButNoResidentLeaseAndPreservesDye(){
        try(var data=fixture()){
            var owner=new NativeCableViewOwner(data);var state=install(10,CableProfile.IED_COPPER_16_INSULATED);owner.install(state);var lease=owner.attach(state);
            assertTrue(owner.recolor(lease,0x123456));data.tick(1,32);
            var saved=data.save(new CompoundTag());
            try(var restored=EmbeddedGridSavedData.load(saved)){
                assertFalse(restored.quarantined(),restored.error());
                var view=restored.grid().cableView(id(10)).orElseThrow();assertEquals(0x123456,view.installation().color());assertEquals(0x123456,view.visual().color());
                assertEquals(state.installation().count(),view.installation().count());assertEquals(state.installation().a(),view.installation().a());
                var next=new NativeCableViewOwner(restored);assertFalse(next.destroy(lease));var reloaded=next.attach(view);assertTrue(next.owns(reloaded));
                assertEquals(saved,restored.save(new CompoundTag()));
            }
        }
    }
    @Test void invalidAndDuplicateInstallationNeverAddsAnEdge(){
        try(var data=fixture()){
            var owner=new NativeCableViewOwner(data);var state=install(10,CableProfile.IED_COPPER_70);owner.install(state);
            assertThrows(IllegalArgumentException.class,()->owner.install(install(11,CableProfile.IED_COPPER_2_5)));
            assertEquals(2,data.grid().status().cables());
            var tag=state.write();tag.getCompound("Installation").putInt("Count",0);
            assertThrows(IllegalArgumentException.class,()->NativeCableViewState.read(tag));
        }
    }
    @Test void cutRequiresSolvedCurrentAndRecoversMaterialOnlyOnce(){
        try(var data=fixture()){
            var owner=new NativeCableViewOwner(data);var state=install(10,CableProfile.IED_COPPER_16_INSULATED);owner.install(state);var lease=owner.attach(state);
            assertTrue(owner.cut(lease,true,.2f).isEmpty());
            assertTrue(data.grid().cableSpec(id(10)).isPresent());
            data.tick(1,32);var result=owner.cut(lease,false,.2f).orElseThrow();
            assertEquals(6,result.result().recovered());assertTrue(result.result().damage()>0);
            assertTrue(owner.cut(lease,true,.2f).isEmpty());assertTrue(data.grid().cableSpec(id(10)).isEmpty());
        }
    }
    @Test void migrationKeepsExactCountAndOrientationAndNeverInfersMissingMetadata(){
        var state=install(10,CableProfile.IED_COPPER_16_INSULATED);
        var a=new EmbeddedWorldSnapshot.Endpoint(A.asLong(),0);var b=new EmbeddedWorldSnapshot.Endpoint(B.asLong(),0);
        var part=new EmbeddedWorldSnapshot.Part(id(10),b,a,state.physical().resistance(),true,state.physical().thermal(),state.visual());
        assertNull(EmbeddedWorldSnapshot.withInstallation(part,null).installation());
        var converted=EmbeddedWorldSnapshot.withInstallation(part,state.installation().write());
        assertEquals(a,converted.a());assertEquals(b,converted.b());assertEquals(state.installation().count(),converted.installation().count());
        assertEquals(state.id(),converted.id());
        var wrong=state.installation().write();wrong.getCompound("A").putLong("Pos",BlockPos.ZERO.asLong());
        assertNull(EmbeddedWorldSnapshot.withInstallation(part,wrong).installation());
    }
    @Test void rejectedPublicationRollsBackEdgeAndLeaseWithoutCheckpoint(){
        try(var data=fixture()){
            var changes=new java.util.concurrent.atomic.AtomicInteger();var owner=new NativeCableViewOwner(data,changes::incrementAndGet);
            var state=install(10,CableProfile.IED_COPPER_70);var stale=new NativeCableViewOwner.Lease[1];
            assertFalse(owner.install(state,()->{stale[0]=owner.attach(state);return false;}));
            assertFalse(owner.owns(stale[0]));assertTrue(data.grid().cableSpec(id(10)).isEmpty());assertEquals(0,changes.get());
            assertThrows(IllegalStateException.class,()->owner.install(state,()->{throw new IllegalStateException("spawn exception");}));
            assertTrue(data.grid().cableSpec(id(10)).isEmpty());assertEquals(0,changes.get());
            assertTrue(owner.install(state,()->true));assertEquals(1,changes.get());assertTrue(data.grid().cableView(id(10)).isPresent());
            assertFalse(owner.destroy(stale[0]));
        }
    }
    @Test void burntUnloadedCableRetiredByAuthorityNotByEntityTick(){
        try(var data=fixture();var owner=new NativeAuthoritySavedData()){
            var view=install(10,CableProfile.IED_COPPER_70);
            var h=view.physical().thermal();var failed=new RemoteCableThermal.State(h.profile(),h.length(),200,h.capacity(),h.cooling(),h.ambient(),h.threshold(),h.limit(),h.limit(),false,true);
            var physical=new PhysicalCableSnapshot(id(10),RemoteCableThermal.OPEN_R,failed,view.visual());
            data.grid().connect(new EmbeddedPermanentGrid.Cable(id(10),new EmbeddedPermanentGrid.Terminal(id(1),0),new EmbeddedPermanentGrid.Terminal(id(2),0),RemoteCableThermal.OPEN_R));
            data.grid().attachPhysical(physical);data.grid().attachInstallation(view.withPhysical(physical));
            owner.commit(data.save(new CompoundTag()),id(100),0);
            assertTrue(owner.advance(1,32,true),owner.failure());
            assertTrue(owner.retiredCable(id(10)));assertTrue(owner.grid().cableSpec(id(10)).isEmpty());
            try(var restored=NativeAuthoritySavedData.load(owner.save(new CompoundTag()))){
                assertTrue(restored.healthy(),restored.failure());assertTrue(restored.retiredCable(id(10)));assertTrue(restored.grid().cableSpec(id(10)).isEmpty());
            }
        }
    }
    @Test void routedSplitConservesStockAndResistanceAndPersistsSingleJunction(){
        var a=A.getCenter();var b=B.getCenter();var material=NativeCableMaterial.of(CableProfile.IED_COPPER_16_INSULATED);
        var view=NativeCableInstallation.routed(id(10),new CableSavedState.Endpoint(A,0),new CableSavedState.Endpoint(B,0),List.of(a,b),material,0x123456);
        try(var data=fixture()){
            var owner=new NativeCableViewOwner(data);owner.install(view);var lease=owner.attach(view);data.tick(1,32);
            var old=owner.snapshot(lease).orElseThrow();var split=NativeCableSplit.prepare(old,0,.5);
            assertTrue(owner.split(lease,split));assertFalse(owner.owns(lease));assertTrue(data.grid().cableSpec(old.id()).isEmpty());
            assertEquals(old.installation().count(),split.left.installation().count()+split.right.installation().count());
            assertEquals(old.physical().resistance(),split.left.physical().resistance()+split.right.physical().resistance(),1e-12);
            assertEquals(old.physical().thermal().capacity(),split.left.physical().thermal().capacity()+split.right.physical().thermal().capacity(),1e-9);
            for(int tick=2;tick<=10;tick++)data.tick(tick,32);assertEquals(data.grid().cableCurrent(split.left.id()).orElseThrow(),data.grid().cableCurrent(split.right.id()).orElseThrow(),1e-8);
            assertEquals(3,data.grid().status().devices());assertEquals(3,data.grid().status().cables());
            try(var restored=EmbeddedGridSavedData.load(data.save(new CompoundTag()))){
                assertFalse(restored.quarantined(),restored.error());assertEquals(split.junction.id(),restored.grid().resolveCableEndpoint(split.left.installation().b()).device());
                var views=new NativeCableViewOwner(restored);assertTrue(views.destroy(views.attach(restored.grid().cableView(split.left.id()).orElseThrow())));
                assertTrue(views.destroy(views.attach(restored.grid().cableView(split.right.id()).orElseThrow())));
                assertTrue(restored.grid().deviceSpec(split.junction.id()).isEmpty());
            }
        }
    }
    @Test void nativeOpenPlacementRollsBackAndCanBeContinuedIntoCompleteCircuit(){
        var a=A.getCenter();var b=B.getCenter();var mid=a.lerp(b,.5);var open=NativeCableJunction.device(id(80),mid);
        var endpoint=NativeCableJunction.endpoint(open);var material=NativeCableMaterial.of(CableProfile.IED_COPPER_16_INSULATED);
        var stub=NativeCableInstallation.routed(id(81),new CableSavedState.Endpoint(A,0),endpoint,List.of(a,mid),material,0x413c31);
        var continuation=NativeCableInstallation.routed(id(82),endpoint,new CableSavedState.Endpoint(B,0),List.of(mid,b),material,0x413c31);
        try(var data=fixture()){
            var owner=new NativeCableViewOwner(data);
            assertFalse(owner.installOpen(stub,open,()->false));assertTrue(data.grid().deviceSpec(open.id()).isEmpty());assertTrue(data.grid().cableSpec(stub.id()).isEmpty());
            assertTrue(owner.installOpen(stub,open,()->true));var first=owner.attach(stub);
            data.tick(1,32);assertEquals(0,owner.current(first).orElseThrow(),1e-7);
            owner.install(continuation);var second=owner.attach(continuation);
            data.tick(2,32);assertTrue(Math.abs(owner.current(first).orElseThrow())>0);
            assertEquals(owner.current(first).orElseThrow(),owner.current(second).orElseThrow(),1e-7);
            try(var restored=EmbeddedGridSavedData.load(data.save(new CompoundTag()))){
                assertFalse(restored.quarantined(),restored.error());assertEquals(2,restored.grid().incidentCables(open.id()).size());
            }
        }
    }
    @Test void lateLegacyOpenStubCannotDuplicateOrReconnectRetiredIdentity(){
        try(var data=fixture();var authority=new NativeAuthoritySavedData()){
            var complete=install(10,CableProfile.IED_COPPER_16_INSULATED);
            new NativeCableViewOwner(data).install(complete);
            authority.commit(data.save(new CompoundTag()),id(100),0);
            var pa=A.getCenter();var pb=pa.add(0,0,4);var stubId=id(90);
            var endId=EmbeddedWorldSnapshot.openEndId(stubId,1);
            var device=NativeCableJunction.device(endId,pb);
            var a=new EmbeddedWorldSnapshot.Endpoint(A.asLong(),0);
            var b=new EmbeddedWorldSnapshot.Endpoint(device.position(),0,endId,pb);
            var material=NativeCableMaterial.of(CableProfile.LEGACY_CONTROL_CABLE);
            var view=NativeCableInstallation.routed(stubId,a.installation(),b.installation(),List.of(pa,pb),material,0x413c31);
            var part=new EmbeddedWorldSnapshot.Part(stubId,a,b,view.physical().resistance(),true,view.physical().thermal(),view.visual(),view.installation());
            authority.importLegacyStub(part);
            assertEquals(1,authority.grid().incidentCables(endId).size());
            assertThrows(IllegalArgumentException.class,()->authority.importLegacyStub(part));
            assertTrue(authority.advance(1,32,true),authority.failure());
            assertEquals(0,authority.grid().cableCurrent(stubId).orElseThrow(),1e-7);
            try(var restored=NativeAuthoritySavedData.load(authority.save(new CompoundTag()))){
                assertTrue(restored.healthy(),restored.failure());
                var owner=restored.cableOwner();var lease=owner.attach(restored.grid().cableView(stubId).orElseThrow());
                assertTrue(owner.destroy(lease));assertTrue(restored.retiredCable(stubId));
                assertThrows(IllegalArgumentException.class,()->restored.importLegacyStub(part));
            }
        }
    }
    @Test void legacyJunctionCheckpointRetainsSharedIdentityAndExactCablePaths(){
        var pa=A.getCenter();var pb=B.getCenter();var point=pa.lerp(pb,.5);
        var junction=NativeCableJunction.device(id(70),point);var endpoint=NativeCableJunction.endpoint(junction);
        var a=new EmbeddedWorldSnapshot.Endpoint(A.asLong(),0);var b=new EmbeddedWorldSnapshot.Endpoint(B.asLong(),0);
        var middle=new EmbeddedWorldSnapshot.Endpoint(junction.position(),0,junction.id(),point);
        var material=NativeCableMaterial.of(CableProfile.IED_COPPER_16_INSULATED);
        var left=NativeCableInstallation.routed(id(10),new CableSavedState.Endpoint(A,0),endpoint,List.of(pa,point),material,0x123456);
        var right=NativeCableInstallation.routed(id(11),endpoint,new CableSavedState.Endpoint(B,0),List.of(point,pb),material,0x123456);
        var p=new EmbeddedWorldSnapshot.Part(left.id(),middle,a,left.physical().resistance(),true,left.physical().thermal(),left.visual());
        var q=new EmbeddedWorldSnapshot.Part(right.id(),middle,b,right.physical().resistance(),true,right.physical().thermal(),right.visual());
        p=EmbeddedWorldSnapshot.withInstallation(p,left.installation().write());q=EmbeddedWorldSnapshot.withInstallation(q,right.installation().write());
        assertEquals(left.installation(),p.installation());assertEquals(right.installation(),q.installation());
        try(var original=fixture()){
            var catalog=original.grid().deviceSpecs().stream().map(d->new EmbeddedWorldSnapshot.Entry(d.id(),d.position(),d.type(),d.state(),true,false)).toList();
            var parts=List.of(p,q);assertEquals(0,EmbeddedTopologyAudit.inspect(catalog,parts).problems());
            try(var capture=EmbeddedWorldSnapshot.buildAll(catalog,parts)){
                assertEquals(3,capture.grid().status().devices());assertEquals(2,capture.grid().status().cables());
                assertEquals(junction,capture.grid().deviceSpec(junction.id()).orElseThrow());
                assertEquals(left.visual(),capture.grid().cableView(left.id()).orElseThrow().visual());
                assertEquals(right.visual(),capture.grid().cableView(right.id()).orElseThrow().visual());
                try(var restored=EmbeddedGridSavedData.load(capture.grid().save())){
                    assertFalse(restored.quarantined(),restored.error());
                    assertEquals(junction.id(),restored.grid().resolveCableEndpoint(endpoint).device());
                }
            }
            var conflict=new EmbeddedWorldSnapshot.Endpoint(junction.position(),0,junction.id(),point.add(.1,0,0));
            var bad=new EmbeddedWorldSnapshot.Part(right.id(),conflict,b,right.physical().resistance(),true,right.physical().thermal(),right.visual());
            assertTrue(EmbeddedTopologyAudit.inspect(catalog,List.of(p,bad)).problems()>0);
        }
    }
    @Test void routedSeriesMergePreservesStockResistanceHeatAndRejectsBranch(){
        var a=A.getCenter();var b=B.getCenter();var material=NativeCableMaterial.of(CableProfile.IED_COPPER_16_INSULATED);
        var view=NativeCableInstallation.routed(id(10),new CableSavedState.Endpoint(A,0),new CableSavedState.Endpoint(B,0),List.of(a,b),material,0x123456);
        try(var data=fixture()){
            var retired=new LinkedHashSet<UUID>();var owner=new NativeCableViewOwner(data,()->{},retired::add);
            owner.install(view);var lease=owner.attach(view);data.tick(1,32);
            var old=owner.snapshot(lease).orElseThrow();var current=owner.current(lease).orElseThrow();
            var split=NativeCableSplit.prepare(old,0,.5);assertTrue(owner.split(lease,split));
            var l=owner.attach(split.left);var r=owner.attach(split.right);var endpoint=NativeCableJunction.endpoint(split.junction);
            var plan=NativeCableSplit.merge(owner.snapshot(r).orElseThrow(),owner.snapshot(l).orElseThrow(),endpoint);
            assertEquals(old.installation().count(),plan.merged().installation().count());
            assertEquals(old.physical().resistance(),plan.merged().physical().resistance(),1e-12);
            assertEquals(old.physical().thermal().capacity(),plan.merged().physical().thermal().capacity(),1e-9);
            assertEquals(old.physical().thermal().temperature(),plan.merged().physical().thermal().temperature(),1e-9);
            assertEquals(List.of(b,a.lerp(b,.5),a),plan.merged().visual().route());
            var branch=NativeCableInstallation.routed(id(11),new CableSavedState.Endpoint(A,1),endpoint,List.of(a,a.lerp(b,.5)),material,0x123456);
            owner.install(branch);var branchLease=owner.attach(branch);
            assertThrows(IllegalArgumentException.class,()->owner.merge(r,l,plan));
            assertTrue(owner.owns(l));assertTrue(owner.owns(r));assertTrue(owner.destroy(branchLease));
            assertTrue(owner.merge(r,l,plan));assertFalse(owner.merge(r,l,plan));assertFalse(owner.owns(l));assertFalse(owner.owns(r));
            assertTrue(retired.containsAll(Set.of(split.left.id(),split.right.id())));assertTrue(data.grid().deviceSpec(split.junction.id()).isEmpty());
            var merged=owner.attach(plan.merged());data.tick(2,32);
            assertEquals(Math.abs(current),Math.abs(owner.current(merged).orElseThrow()),1e-4);
            try(var restored=EmbeddedGridSavedData.load(data.save(new CompoundTag()))){
                assertFalse(restored.quarantined(),restored.error());
                assertEquals(plan.merged().visual().route(),restored.grid().cableView(plan.merged().id()).orElseThrow().visual().route());
                assertTrue(restored.grid().cableSpec(split.left.id()).isEmpty());assertTrue(restored.grid().cableSpec(split.right.id()).isEmpty());
            }
        }
    }
    @Test void routedIntervalCutConservesStockAndCreatesTwoDisconnectedPersistentEnds(){
        var a=A.getCenter();var b=B.getCenter();var material=NativeCableMaterial.of(CableProfile.IED_COPPER_16_INSULATED);
        var view=NativeCableInstallation.routed(id(10),new CableSavedState.Endpoint(A,0),new CableSavedState.Endpoint(B,0),List.of(a,b),material,0x123456);
        try(var data=fixture()){
            var retired=new LinkedHashSet<UUID>();
            var owner=new NativeCableViewOwner(data,()->{},retired::add);owner.install(view);var lease=owner.attach(view);
            assertFalse(owner.cutSegment(lease,NativeCableSplit.cut(owner.snapshot(lease).orElseThrow(),0,.25,0,.75)));
            data.tick(1,32);var old=owner.snapshot(lease).orElseThrow();
            assertThrows(IllegalArgumentException.class,()->NativeCableSplit.cut(old,0,.5,0,.5));
            var plan=NativeCableSplit.cut(old,0,.75,0,.25);
            assertEquals(old.installation().count(),plan.left().installation().count()+plan.right().installation().count()+plan.recovered());
            assertEquals(4,plan.recovered());
            assertNotEquals(plan.leftEnd().id(),plan.rightEnd().id());
            assertTrue(owner.cutSegment(lease,plan));assertFalse(owner.cutSegment(lease,plan));assertEquals(Set.of(id(10)),retired);
            for(int tick=2;tick<=10;tick++)data.tick(tick,32);
            // Each disconnected end now has real shunt capacitance. At settled
            // DC the residual must be negligible relative to the intact 24 V
            // / 10 ohm branch (below one part per million of its current).
            // Topology checks below independently prove that neither end rejoins the other.
            assertEquals(0,data.grid().cableCurrent(plan.left().id()).orElseThrow(),2.4e-6);
            assertEquals(0,data.grid().cableCurrent(plan.right().id()).orElseThrow(),2.4e-6);
            assertEquals(1,data.grid().incidentCables(plan.leftEnd().id()).size());
            assertEquals(1,data.grid().incidentCables(plan.rightEnd().id()).size());
            try(var restored=EmbeddedGridSavedData.load(data.save(new CompoundTag()))){
                assertFalse(restored.quarantined(),restored.error());
                assertEquals(plan.leftEnd().id(),restored.grid().resolveCableEndpoint(plan.left().installation().b()).device());
                assertEquals(plan.rightEnd().id(),restored.grid().resolveCableEndpoint(plan.right().installation().a()).device());
                assertTrue(restored.grid().cableSpec(id(10)).isEmpty());
            }
        }
    }
    @Test void legacyCableRetainsOriginalPaidResistanceAndMass(){
        for(var p:CableProfile.values())if(p.legacy()){
            var view=install(10,p);var h=view.physical().thermal();
            assertEquals(8,h.paidItems());assertEquals(p.paidResistance(8),view.physical().resistance());
            assertEquals(p.legacyMassPerItem*8,h.capacity());
            var next=RemoteCableThermal.advance(h,2,.05,true);
            assertEquals(h.resistance(),next.resistance());assertFalse(next.insulationFailed());
            assertEquals(view,NativeCableViewState.read(view.write()));
            assertEquals(p,NativeCableMaterial.fromItem(view.installation().item()).profile());
        }
    }
    @Test void nativeRouteValidatesObstaclesLengthAndMaterialAccounting(){
        var a=new Vec3(.5,64.5,.5);var b=a.add(4,0,4);var way=a.add(0,0,4);
        var route=NativeCableRoute.plan(a,b,List.of(way),10,p->true);
        assertEquals(List.of(a,way,b),route);assertEquals(8,NativeCableRoute.length(route),1e-9);
        assertThrows(IllegalArgumentException.class,()->NativeCableRoute.plan(a,b,List.of(way),7,p->true));
        assertThrows(IllegalArgumentException.class,()->NativeCableRoute.plan(a,b,List.of(way),10,p->p.z<2));
        var detour=NativeCableRoute.plan(a,b,List.of(),10,p->!(p.x>1&&p.x<3&&p.z<1));
        assertEquals(way,detour.get(1));
        var tag=new CompoundTag();NativeCableRoute.write(tag,List.of(way));assertEquals(List.of(way),NativeCableRoute.read(tag));
        var material=NativeCableMaterial.of(CableProfile.IED_COPPER_16_INSULATED);
        var view=NativeCableInstallation.routed(id(10),new CableSavedState.Endpoint(A,0),new CableSavedState.Endpoint(B,0),route,material,0x123456);
        assertEquals(4,view.installation().count());assertEquals(8,view.physical().thermal().length());assertEquals(material.profile().resistance(8,22),view.physical().resistance(),1e-12);
        assertEquals(view,NativeCableViewState.read(view.write()));
    }
    @Test void routedVisualRetainsExactPathAcrossRestoreAndColorChanges(){
        var base=install(10,CableProfile.IED_COPPER_16_INSULATED);var v=base.visual();
        var route=List.of(v.a(),v.a().add(0,0,4),v.b().add(0,0,4),v.b());
        var visual=new io.github.jvfl2006.industrialelectrodynamics.visual.CableVisual(v.id(),v.a(),v.b(),v.horizontal(),v.vertical(),v.thickness(),v.texture(),v.color(),route);
        assertEquals(visual,io.github.jvfl2006.industrialelectrodynamics.visual.CableVisual.read(visual.write()));
        assertEquals(route,visual.exposed().route());
        assertEquals(24,visual.mesh(.5).columns().values().stream().flatMap(Collection::stream).mapToDouble(x->x.length()).sum(),1e-6);
        var h=base.physical().thermal();var heat=new RemoteCableThermal.State(h.profile(),24,h.temperature(),h.capacity(),h.cooling(),h.ambient(),h.threshold(),h.overheatTicks(),h.limit(),false,false);
        var view=new NativeCableViewState(base.id(),base.installation(),new PhysicalCableSnapshot(base.id(),heat.resistance(),heat,visual));
        try(var data=fixture()){
            var owner=new NativeCableViewOwner(data);owner.install(view);var lease=owner.attach(view);assertTrue(owner.recolor(lease,0xabcdef));
            try(var restored=EmbeddedGridSavedData.load(data.save(new CompoundTag()))){
                assertFalse(restored.quarantined(),restored.error());var saved=restored.grid().cableView(id(10)).orElseThrow();
                assertEquals(route,saved.visual().route());assertEquals(0xabcdef,saved.visual().color());assertEquals(24,saved.physical().thermal().length());
            }
        }
        assertThrows(IllegalArgumentException.class,()->new io.github.jvfl2006.industrialelectrodynamics.visual.CableVisual(v.id(),v.a(),v.b(),v.horizontal(),v.vertical(),v.thickness(),v.texture(),v.color(),List.of(v.a(),v.a().add(1,1,0),v.b())));
    }
    @Test void explicitCableDestructionRecordsIdentityBeforeCheckpoint(){
        try(var data=fixture()){
            var retired=new LinkedHashSet<UUID>();var observed=new java.util.concurrent.atomic.AtomicBoolean();
            var owner=new NativeCableViewOwner(data,()->{if(data.grid().cableSpec(id(10)).isEmpty())observed.set(retired.contains(id(10)));},retired::add);
            var state=install(10,CableProfile.IED_COPPER_70);owner.install(state);var lease=owner.attach(state);
            assertTrue(owner.detach(lease));assertTrue(retired.isEmpty());
            var next=owner.attach(state);assertTrue(owner.destroy(next));assertTrue(observed.get());assertEquals(Set.of(id(10)),retired);
            assertFalse(owner.destroy(next));
        }
    }
    @Test void retiredOwnerCannotDeleteOrReattachAView(){
        try(var data=fixture()){
            var owner=new NativeCableViewOwner(data);var state=install(10,CableProfile.IED_COPPER_70);owner.install(state);var lease=owner.attach(state);
            owner.close();assertFalse(owner.available());assertFalse(owner.owns(lease));assertFalse(owner.destroy(lease));
            assertThrows(IllegalStateException.class,()->owner.attach(state));assertTrue(data.grid().cableSpec(id(10)).isPresent());
        }
    }
}
