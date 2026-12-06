package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings;
import com.mojang.logging.LogUtils;

/** CI-only fixture in a freshly generated, disposable dedicated server.
 * Inert unless BOTH the explicit environment flag and exact test level name match.
 * No public command, player data or production world mutation. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class NativeAuthoritySmokeFixture {
    private static final String MODE=System.getenv("IED_AUTHORITY_SMOKE");
    private static final boolean ENABLED="1".equals(MODE)||"2".equals(MODE);
    static boolean permitted(ServerLevel l){return NativePreviewPolicy.permitted(l);}
    private static int phase,age;
    private static BlockPos a,b,lateStubPos;
    private static java.util.UUID lateStubId;
    private static java.util.List<net.minecraft.world.phys.Vec3> lateStubPath;
    private static net.minecraft.world.level.ChunkPos lateStubChunk;
    private static net.minecraft.server.level.TicketType<net.minecraft.world.level.ChunkPos> STUB_TICKET;
    private static long frozenSamples;
    private static int nativeTicks;
    private static boolean replacedCable;
    private static java.util.UUID routedId,routedSecondId,legacyHangingId,junctionId,stubId;
    private static java.util.List<net.minecraft.world.phys.Vec3> routedPath;
    private static void require(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent ev){
        if(!ENABLED||ev.phase!=TickEvent.Phase.END||!(ev.level instanceof ServerLevel l)||!permitted(l)||phase>=7)return;
        try{
            require(l.players().isEmpty(),"unexpected players in CI fixture");
            age++;
            if("2".equals(MODE)){restart(l);return;}
            require(age<3000,"fixture exceeded tick budget in phase "+phase);
            if(phase==0){
                require(l.getGameTime()<1000,"fixture requires newly generated world");
                var spawn=l.getSharedSpawnPos();int x=(spawn.getX()>>4)*16+4,z=(spawn.getZ()>>4)*16+4;
                a=new BlockPos(x,spawn.getY()+6,z);b=a.offset(4,0,0);
                if(!l.hasChunkAt(a))return;
                require(l.getBlockState(a).isAir()&&l.getBlockState(b).isAir(),"fixture positions occupied");
                require(l.setBlock(a,LabRegistry.SOURCE.get().defaultBlockState(),3),"source placement");
                require(l.setBlock(b,LabRegistry.DEVICES.get(LabKind.RESISTOR_BENCH).get().defaultBlockState(),3),"resistor placement");
                phase=1;age=0;return;
            }
            if(phase==1&&age>=30){
                require(l.getBlockEntity(a) instanceof ProgrammableSourceEntity,"missing source");
                var source=(ProgrammableSourceEntity)l.getBlockEntity(a);
                source.earthReference(false);source.configure(new SourceSettings(true,24,0,0,0,.25,100));
                for(int i=0;i<2;i++){
                    var from=new BlockWireEndpoint(a,i);var to=new BlockWireEndpoint(b,i);
                    require(from.isValid(l)&&to.isValid(l),"fixture terminals not initialized");
                    var item=LabRegistry.GRID_ITEMS.get(i==0?"ied_copper_16_insulated":"insulated_control_cable").get();
                    if(i==0){
                        var cable=IedHangingCableEntity.create(l,from,to,new ItemStack(item,2));
                        require(l.tryAddFreshEntityWithPassengers(cable),"fixture cable spawn");legacyHangingId=cable.getUUID();
                    }else{
                        var start=org.patryk3211.powergrid.utility.BlockTrace.alignPosition(from.getExactPosition(l));
                        var end=org.patryk3211.powergrid.utility.BlockTrace.alignPosition(to.getExactPosition(l));
                        var d=end.subtract(start);
                        var parts=new java.util.ArrayList<org.patryk3211.powergrid.electricity.wire.BlockWireEntity.Point>();
                        parts.add(org.patryk3211.powergrid.electricity.wire.BlockWireEntity.Point.y(1));
                        if(d.x!=0)parts.add(org.patryk3211.powergrid.electricity.wire.BlockWireEntity.Point.x((float)d.x));
                        if(d.z!=0)parts.add(org.patryk3211.powergrid.electricity.wire.BlockWireEntity.Point.z((float)d.z));
                        if(d.y!=1)parts.add(org.patryk3211.powergrid.electricity.wire.BlockWireEntity.Point.y((float)(d.y-1)));
                        var head=parts.remove(0);
                        var junction=new org.patryk3211.powergrid.electricity.wire.JunctionWireEndpoint(start.add(head.vector()));
                        var tag=new net.minecraft.nbt.CompoundTag();junction.write(tag);junctionId=tag.getUUID("Id");
                        var wire=org.patryk3211.powergrid.electricity.wire.BlockWireEntity.create(l,from,new ItemStack(item,1),java.util.List.of(head));
                        wire.setEndpoint2(junction);
                        require(l.tryAddFreshEntityWithPassengers(wire),"fixture routed cable spawn");
                        double length=parts.stream().mapToDouble(p->p.length()).sum();
                        var secondWire=org.patryk3211.powergrid.electricity.wire.BlockWireEntity.create(l,junction,new ItemStack(item,Math.max(1,(int)Math.ceil(length*.5))),parts);
                        secondWire.setEndpoint2(to);
                        require(l.tryAddFreshEntityWithPassengers(secondWire),"fixture second routed cable spawn");
                        routedSecondId=secondWire.getUUID();
                        var visual=LegacyRoutedGeometry.capture(wire);
                        require(visual!=null&&visual.routed(),"legacy route capture");
                        routedId=wire.getUUID();routedPath=visual.route();
                    }
                }
                var stubFrom=new BlockWireEndpoint(a,0);
                var stubItem=LabRegistry.GRID_ITEMS.get("insulated_control_cable").get();
                var stub=org.patryk3211.powergrid.electricity.wire.BlockWireEntity.create(l,stubFrom,new ItemStack(stubItem,1),
                    java.util.List.of(org.patryk3211.powergrid.electricity.wire.BlockWireEntity.Point.z(2)));
                require(l.tryAddFreshEntityWithPassengers(stub),"fixture incomplete legacy cable spawn");stubId=stub.getUUID();
                // An incomplete wire has no legacy solver edge. Keep it in a
                // genuinely unloadable distant chunk during the whole cutover.
                STUB_TICKET=net.minecraft.server.level.TicketType.create("ied_legacy_stub_fixture",java.util.Comparator.comparingLong(net.minecraft.world.level.ChunkPos::toLong));
                lateStubPos=a.offset(1024,0,0);lateStubChunk=new net.minecraft.world.level.ChunkPos(lateStubPos);
                l.getChunkSource().addRegionTicket(STUB_TICKET,lateStubChunk,2,lateStubChunk);
                l.getChunk(lateStubPos);
                var late=org.patryk3211.powergrid.electricity.wire.BlockWireEntity.create(l,lateStubPos.getCenter(),new ItemStack(stubItem,1),
                    java.util.List.of(org.patryk3211.powergrid.electricity.wire.BlockWireEntity.Point.z(2)));
                require(l.tryAddFreshEntityWithPassengers(late),"late stub spawn");
                lateStubId=late.getUUID();lateStubPath=LegacyRoutedGeometry.capture(late).route();
                phase=-1;age=0;return;
            }
            if(phase==-1){
                if(age<20||l.getEntity(lateStubId)==null)return;
                l.getChunkSource().removeRegionTicket(STUB_TICKET,lateStubChunk,2,lateStubChunk);
                phase=-2;age=0;return;
            }
            if(phase==-2){
                if(NativeLoadedWorld.loaded(l,lateStubPos)||l.getEntity(lateStubId)!=null)return;
                require(EmbeddedWorldBridge.savedParts(l).stream().noneMatch(p->lateStubId.equals(p.id())),"unloaded incomplete wire unexpectedly resident");
                phase=2;age=0;return;
            }
            if(phase==2&&age>=40){
                var source=(ProgrammableSourceEntity)l.getBlockEntity(a);
                require(source.sourceModel().solvedSamples()>0,"legacy did not solve");
                require(EmbeddedWorldBridge.preflight(l).problems()==0,"fixture preflight failed");
                frozenSamples=source.sourceModel().solvedSamples();
                // The legacy trial is reachable through the registered compatibility contract.
                NativeAuthorityRuntime.request(l,5,128);phase=3;age=0;return;
            }
            if(phase==3){
                var source=(ProgrammableSourceEntity)l.getBlockEntity(a);
                String status=NativeAuthorityRuntime.status(l);
                if(status.contains("ABORTED"))throw new IllegalStateException(status);
                if(NativeAuthorityRuntime.suppressed(l)){
                    nativeTicks++;require(source.sourceModel().solvedSamples()==frozenSamples,"legacy source advanced during native tick");
                    var grid=NativeAuthorityRuntime.active(l);require(grid!=null,"native authority unavailable");
                    var id=grid.deviceAt(a.asLong()).orElseThrow();
                    var observation=grid.observeSource(id).snapshot().orElseThrow();
                    require(observation.deliveredJoules()>0,"native source did not deliver energy");
                    if(status.contains("COMPLETE")){require(nativeTicks==5,"native tick count "+nativeTicks);phase=4;age=0;}
                }
                return;
            }
            if(phase==4){
                var source=(ProgrammableSourceEntity)l.getBlockEntity(a);
                var journal=NativeAuthorityJournal.open(l).record();
                require("COMPLETE".equals(journal.getString("Phase"))&&journal.getInt("Solved")==5,"journal not complete");
                require(!NativeAuthorityRuntime.suppressed(l),"legacy did not resume");
                require(source.sourceModel().solvedSamples()>frozenSamples,"legacy source did not resume");
                require(journal.contains("Initial",10)&&journal.contains("Result",10)&&!journal.getCompound("Initial").equals(journal.getCompound("Result")),"missing native evidence");
                LogUtils.getLogger().info("IED_AUTHORITY_SMOKE_PASS: 5 native ticks; zero legacy advances while fenced; legacy resumed; checkpoint evidence retained");
                frozenSamples=source.sourceModel().solvedSamples();NativeAuthorityRuntime.commitSmoke(l);phase=5;age=0;return;
            }
            if(phase==5){
                var data=NativeAuthorityRuntime.durable(l);require(data!=null&&data.healthy(),"committed authority unhealthy: "+(data==null?"missing":data.failure()));
                require(NativeAuthorityRuntime.suppressed(l),"durable authority fence absent");
                require(data.grid().status().residentViews()==2,"committed loaded devices not attached");
                require(WorldTopologyRuntime.status(l).contains("native authoritative"),"topology diagnostic fell back to legacy");
                for(var id:data.grid().physicalCableIds())require(l.getEntity(id) instanceof NativeHangingCableEntity nativeCable&&nativeCable.attached(),"native cable entity conversion failed "+id);
                var source=(ProgrammableSourceEntity)l.getBlockEntity(a);require(source.sourceModel().solvedSamples()==frozenSamples,"legacy advanced after commit");
                if(!replacedCable){
                    var grid=data.grid();
                    var route=grid.cableView(routedId).orElseThrow();
                    require(route.visual().route().equals(routedPath),"legacy routed path not retained");
                    require(route.physical().thermal().profile().legacy()&&route.physical().thermal().paidItems()==route.installation().count(),"legacy item paid resistance not preserved");
                    require(Math.abs(route.physical().thermal().length()-java.util.stream.IntStream.range(1,routedPath.size()).mapToDouble(i->routedPath.get(i).distanceTo(routedPath.get(i-1))).sum())<1e-6,"routed length changed");
                    LogUtils.getLogger().info("IED_NATIVE_ROUTED_MIGRATION_PASS: original routed UUID and exact path retained");
                    require(grid.deviceSpec(junctionId).isPresent()&&grid.cableSpec(routedSecondId).isPresent(),"legacy junction or second edge missing");
                    require(grid.incidentCables(junctionId).size()==2,"legacy junction degree changed");
                    LogUtils.getLogger().info("IED_NATIVE_LEGACY_JUNCTION_PASS: original junction UUID and both cable identities retained");
                    var stub=grid.cableView(stubId).orElseThrow();
                    require(stub.installation().b().junction().equals(EmbeddedWorldSnapshot.openEndId(stubId,1))&&stub.installation().count()==1,"legacy open stub identity or stock lost");
                    require(grid.incidentCables(stub.installation().b().junction()).size()==1,"legacy stub accidentally connected");
                    LogUtils.getLogger().info("IED_NATIVE_LEGACY_STUB_PASS: original incomplete entity and floating open end retained");
                    var oldId=legacyHangingId;
                    var old=grid.cableView(oldId).orElseThrow();var install=old.installation();
                    var first=NativeCablePlacement.select(l,install.a());var second=NativeCablePlacement.select(l,install.b());
                    require(first.equals(NativeCablePlacement.Selection.read(first.write())),"native selection codec mismatch");
                    var replacement=NativeCablePlacement.prepare(l,first,second,NativeCableMaterial.fromItem(install.item()),install.color());
                    l.getEntity(oldId).discard();
                    require(grid.cableSpec(oldId).isEmpty()&&data.retiredCable(oldId),"removed native cable still in graph or missing retirement");
                    var late=IedHangingCableEntity.create(l,new BlockWireEndpoint(install.a().pos(),install.a().terminal()),new BlockWireEndpoint(install.b().pos(),install.b().terminal()),new ItemStack(LabRegistry.GRID_ITEMS.get(install.item().getPath()).get(),install.count()));
                    late.setUUID(oldId);
                    require(l.tryAddFreshEntityWithPassengers(late),"late legacy view spawn");
                    LegacyAuthorityBridge.reconcileCables(l,data);
                    require(late.isRemoved()&&grid.cableSpec(oldId).isEmpty(),"retired legacy cable resurrected");
                    require(NativeAuthorityRuntime.installNativeCable(l,replacement),"native installation transaction failed");
                    require(grid.status().cables()==4&&l.getEntity(replacement.id()) instanceof NativeHangingCableEntity newCable&&newCable.attached(),"replacement graph/view mismatch");
                    try{NativeCablePlacement.prepare(l,new NativeCablePlacement.Selection(first.dimension(),java.util.UUID.randomUUID(),first.device(),first.endpoint()),second,NativeCableMaterial.fromItem(install.item()),install.color());throw new IllegalStateException("stale generation accepted");}catch(IllegalArgumentException expected){}
                    source.configure(new SourceSettings(true,36,0,0,0,.25,100));
                    source.setEnabled(false);
                    var sourceId=grid.deviceAt(a.asLong()).orElseThrow();
                    require(!grid.observeSource(sourceId).snapshot().orElseThrow().enabled(),"native source disable failed");
                    source.setEnabled(true);
                    var reading=grid.observeSource(sourceId).snapshot().orElseThrow();
                    require(reading.enabled()&&reading.dcVolts()==36,"native source setting lost on enable");
                    ((LabDeviceEntity)l.getBlockEntity(b)).configure(0,20);
                    var resistorId=grid.deviceAt(b.asLong()).orElseThrow();
                    require(grid.deviceState(resistorId).getCompound("IEDDevice").getDouble("resistance")==20,"native resistor control failed");
                    require(source.panelData().getDouble("volts")==36,"loaded source panel read stale legacy values");
                    require(source.saveWithoutMetadata().getCompound("IEDSource").getDouble("DC")==36,"source NBT projection stale");
                    require(((LabDeviceEntity)l.getBlockEntity(b)).saveWithoutMetadata().getCompound("IEDDevice").getDouble("resistance")==20,"resistor NBT projection stale");
                    require(((LabDeviceEntity)l.getBlockEntity(b)).panelData().getDouble("resistance")==20,"loaded resistor panel read stale legacy values");
                    require(source.sourceModel().solvedSamples()==frozenSamples,"legacy source advanced during native control");
                    var temporary=b.offset(0,0,2);require(l.getBlockState(temporary).isAir(),"lifecycle fixture occupied");
                    var placed=LabRegistry.DEVICES.get(LabKind.RESISTOR_BENCH).get();
                    require(l.setBlock(temporary,placed.defaultBlockState(),3),"native device placement failed");
                    placed.setPlacedBy(l,temporary,l.getBlockState(temporary),null,new ItemStack(placed));
                    require(data.healthy(),"native placement failed: "+data.failure());
                    var temporaryId=grid.deviceAt(temporary.asLong()).orElseThrow();
                    require(placed instanceof IedTerminalProvider,"native terminal contract missing");
                    var terminals=(IedTerminalProvider)placed;
                    require(terminals.terminalCount()==2&&terminals.nativeTerminal(l.getBlockState(temporary),0)!=null,"native terminal geometry unavailable");
                    require(grid.status().devices()==5&&grid.status().residentViews()==3,"native placement not attached");
                    var temporaryView=(LabDeviceEntity)l.getBlockEntity(temporary);var config=new net.minecraft.nbt.CompoundTag();config.putDouble("resistance",30);
                    var stamp=NativePanelDispatch.read(l,temporaryView).getCompound(NativePanelStamp.KEY);
                    config.put(NativePanelStamp.KEY,stamp.copy());
                    var wrong=config.copy();wrong.getCompound(NativePanelStamp.KEY).putUUID("Device",java.util.UUID.randomUUID());
                    try{NativePanelDispatch.apply(l,temporaryView,wrong);throw new IllegalStateException("stale native panel accepted");}catch(IllegalArgumentException expected){}
                    NativePanelDispatch.apply(l,temporaryView,config);
                    require(NativePanelDispatch.read(l,temporaryView).getDouble("resistance")==30,"native placed view control failed");
                    var tempFrom=NativeCablePlacement.select(l,new CableSavedState.Endpoint(temporary,0));
                    var tempTo=NativeCablePlacement.select(l,new CableSavedState.Endpoint(b,0));
                    var temporaryCable=NativeCablePlacement.prepare(l,tempFrom,tempTo,NativeCableMaterial.fromItem(install.item()),install.color());
                    require(NativeAuthorityRuntime.installNativeCable(l,temporaryCable),"temporary cable install failed");
                    require(grid.status().cables()==5,"temporary cable absent");
                    require(l.removeBlock(temporary,false),"native connected device removal failed");
                    require(grid.cableSpec(temporaryCable.id()).isEmpty()&&l.getEntity(temporaryCable.id())==null&&data.retiredCable(temporaryCable.id()),"incident cable remained after device destruction");
                    var staleCable=NativeHangingCableEntity.create(l,temporaryCable);
                    NativeAuthorityRuntime.bindNativeCable(l,staleCable);
                    require(staleCable.isRemoved()&&!NativeAuthorityRuntime.installNativeCable(l,temporaryCable),"retired cable resurrected");
                    require(data.healthy()&&grid.deviceAt(temporary.asLong()).isEmpty()&&grid.status().devices()==4&&grid.status().residentViews()==2&&grid.status().cables()==4,"native removal changed unrelated graph: "+data.failure());
                    // A direct setBlock (no player setPlacedBy callback) is queued for
                    // admission after the complete structure is present. A removed
                    // pending placement must not leave a phantom graph device.
                    var transientPos=temporary.offset(0,0,1);
                    require(l.setBlock(transientPos,placed.defaultBlockState(),3),"queued placement failed");
                    require(l.removeBlock(transientPos,false)&&grid.deviceAt(transientPos.asLong()).isEmpty()&&data.healthy(),"cancelled placement left phantom device");
                    LogUtils.getLogger().info("IED_NATIVE_DEVICE_LIFECYCLE_PASS: real block placement, command, connected removal and pending cancellation");
                    LogUtils.getLogger().info("IED_NATIVE_CONTROL_PASS: source configure, disable, enable and resistor control through loaded block entities");
                    replacedCable=true;
                    LogUtils.getLogger().info("IED_NATIVE_INSTALL_PASS: native graph/entity replacement without legacy placement");
                }
                if(data.totalTicks()>=5){
                    require(data.grid().cableSpec(lateStubId).isEmpty(),"unloaded stub imported before residency");
                    l.getChunkSource().addRegionTicket(STUB_TICKET,lateStubChunk,2,lateStubChunk);
                    l.getChunk(lateStubPos);phase=6;age=0;return;
                }
            }
            if(phase==6){
                var data=NativeAuthorityRuntime.durable(l);
                require(data!=null&&data.healthy(),"late stub conversion failed: "+(data==null?"missing":data.failure()));
                if(!(l.getEntity(lateStubId) instanceof NativeHangingCableEntity cable)||!cable.attached())return;
                var grid=data.grid();var stub=grid.cableView(lateStubId).orElseThrow();
                require(stub.visual().route().equals(lateStubPath)&&stub.installation().count()==1,"late stub geometry or stock changed");
                require(stub.installation().a().junction().equals(EmbeddedWorldSnapshot.openEndId(lateStubId,0))&&stub.installation().b().junction().equals(EmbeddedWorldSnapshot.openEndId(lateStubId,1)),"late stub floating identities lost");
                var current=cable.measuredCurrent();if(current.isEmpty())return;
                require(Math.abs(current.getAsDouble())<1e-7,"unconnected stub conducts");
                cable.discard();require(data.retiredCable(lateStubId)&&grid.cableSpec(lateStubId).isEmpty(),"late stub retirement");
                l.getChunkSource().removeRegionTicket(STUB_TICKET,lateStubChunk,2,lateStubChunk);
                LogUtils.getLogger().info("IED_NATIVE_LATE_STUB_PASS: actual legacy entity chunk unload before takeover, lazy native reload, original stock/path and zero current");
                {
                    require(!data.initial().equals(data.checkpoint()),"durable state did not advance");
                    LogUtils.getLogger().info("IED_AUTHORITY_COMMIT_PASS: native cable UUIDs retained; durable marker and graph saved after "+data.totalTicks()+" exclusive native ticks");
                    phase=7;l.getDataStorage().save();l.getServer().halt(false);
                }
            }
        }catch(RuntimeException|LinkageError ex){
            phase=7;LogUtils.getLogger().error("IED_AUTHORITY_SMOKE_FAIL",ex);l.getServer().halt(false);
        }
    }
    private static void restart(ServerLevel l){
        var data=NativeAuthorityRuntime.durable(l);require(data!=null&&data.owns()&&data.healthy(),"native restart missing or quarantined");
        require(data.restoredTicks()>=5,"restart lost committed tick count");
        require(NativeAuthorityRuntime.suppressed(l),"legacy authority reopened after restart");
        require(age<600,"restart tick budget");
        if(data.totalTicks()<data.restoredTicks()+5)return;
        var grid=data.grid();require(grid!=null&&grid.status().solvedTicks()>=5,"restored grid not solved");
        require(grid.status().devices()==4&&grid.status().cables()==4,"restored topology changed");
        if(grid.status().residentViews()!=2)return;
        for(var id:grid.physicalCableIds())if(!(l.getEntity(id) instanceof NativeHangingCableEntity nativeCable&&nativeCable.attached()))return;
        require(grid.deviceSpecs().stream().anyMatch(d->d.type().equals(NativeCableJunction.TYPE)&&grid.incidentCables(d.id()).size()==2),"restart lost legacy junction");
        require(grid.deviceSpecs().stream().anyMatch(d->d.type().equals(NativeCableJunction.TYPE)&&grid.incidentCables(d.id()).size()==1),"restart lost original open stub");
        for(var d:grid.deviceSpecs())if(d.type().equals("source")){
            var source=grid.observeSource(d.id()).snapshot().orElseThrow();require(source.deliveredJoules()>0,"native restart lost energy");
            require(source.enabled()&&source.dcVolts()==36,"native restart lost source settings");
            if(l.hasChunkAt(BlockPos.of(d.position()))&&l.getBlockEntity(BlockPos.of(d.position())) instanceof ProgrammableSourceEntity legacy){
                var model=legacy.sourceModelIfPresent();require(model==null||model.solvedSamples()==0,"legacy source solved after restart");
            }
        }
        for(var d:grid.deviceSpecs())if(d.type().equals("RESISTOR_BENCH"))require(grid.deviceState(d.id()).getCompound("IEDDevice").getDouble("resistance")==20,"native restart lost resistor settings");
        require(grid.physicalCableIds().stream().anyMatch(id->grid.cableView(id).orElseThrow().visual().routed()),"restart lost routed cable path");
        LogUtils.getLogger().info("IED_AUTHORITY_RESTART_PASS: native cable leases restored; generation="+data.generation()+" restoredTicks="+data.restoredTicks()+" total="+data.totalTicks());
        phase=7;l.getDataStorage().save();l.getServer().halt(false);
    }
}
