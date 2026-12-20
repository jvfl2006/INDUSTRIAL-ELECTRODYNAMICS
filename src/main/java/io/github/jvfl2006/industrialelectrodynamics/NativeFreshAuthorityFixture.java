package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.mojang.logging.LogUtils;
import io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings;
import java.util.UUID;

/** Fresh native owner integration test, with the current mandatory PG mod still
 * installed. No legacy graph is captured or used to create these devices. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class NativeFreshAuthorityFixture {
    private static int age,phase;
    private static boolean lotBOnly(){return "1".equals(System.getenv("IED_LOT_B_FIXTURE"));}
    private static BlockPos a,b,large,remoteMaster,remoteSection,switchPos,chargerPos,transformerPos,phasePos,protectionPos,converterPos,modularPos;
    private static UUID remoteDevice,modularId;
    private static int remoteTerminal;
    private static net.minecraft.world.level.ChunkPos masterChunk,sectionChunk;
    private static final net.minecraft.server.level.TicketType<net.minecraft.world.level.ChunkPos> FIXTURE_TICKET=
        net.minecraft.server.level.TicketType.create("ied_native_fixture",java.util.Comparator.comparingLong(net.minecraft.world.level.ChunkPos::toLong));
    private static UUID sourceId,oldLoad,remoteCableId,remoteReturnId,remoteSourceId,remoteSplitId,remoteJunction;
    private static BlockPos cableSource,cableLoad;
    private static net.minecraft.world.level.ChunkPos cableChunk;
    private static double remoteEnergy;
    private static long startTick,modularBrokenAt,modularBrokenWorldTick;
    private static net.minecraftforge.common.util.FakePlayer effectActor;
    private static UUID contactPig,clampCable;
    private static BlockPos arcSource,rfSupply,qualityPos;
    private static long rfStarted,teslaRequest;
    private static UUID teslaId;
    private static boolean rfObserved;
    private static int workloadIndex;
    private static final long[] authorityNanos=new long[20],validationNanos=new long[20],solverNanos=new long[20];
    private static long workloadFirstTick;
    private static BlockPos remoteSupervisor;
    private static UUID remoteSupervisorId;
    private static net.minecraft.world.level.ChunkPos supervisorChunk,supervisorFarChunk;
    private static boolean contactObserved,arcObserved;
    private static NativeCreateGameChainFixture createChain;
    private static NativeCreateAcChainFixture createAcChain;
    private static NativeCreateThreePhaseFixture createThreePhase;
    private static NativeLongLineFixture longLine;
    private static NativeUhvDividerFixture dividerFixture;
    private static NativeTwelvePulseFixture twelvePulseFixture;
    private static NativeHvdcPairFixture hvdcPairFixture;
    private static NativeUhvDisconnectorFixture disconnectorFixture;
    private static BlockPos createBase;
    private static net.minecraft.world.level.ChunkPos createTickChunk;
    private static final java.util.Set<net.minecraft.world.level.ChunkPos> createFixtureChunks=new java.util.HashSet<>();
    private static NativeIndustrialGameChainFixture industrialChain;
    private static NativeIndependentCoreFixture independentCore;
    private static NativeCoupledCoreFixture coupledCore;
    private static NativeHighRangeSupervisorFixture highRangeSupervisor;
    private static BlockPos colossalSource,colossalLoadA,colossalLoadB;
    private static int colossalBaselineDevices,colossalBaselineCables;
    private static double colossalInitialCopper,colossalInitialMagnetizing,colossalSinglePathInductance,colossalUnreinforcedResistance;
    // Bounded ordinary Minecraft circuits in the disposable CI world only.
    private static final int GAME_WORKLOAD_COUNT=32;
    private static final BlockPos[] gameSources=new BlockPos[GAME_WORKLOAD_COUNT];
    private static final BlockPos[] gameLoads=new BlockPos[GAME_WORKLOAD_COUNT];
    private static final UUID[] gameSourceIds=new UUID[GAME_WORKLOAD_COUNT];
    private static final UUID[] gameLoadIds=new UUID[GAME_WORKLOAD_COUNT];
    private static final double[] gameInitialEnergy=new double[GAME_WORKLOAD_COUNT];
    private static final long[] gameServerNanos=new long[20],gameAuthorityNanos=new long[20];
    private static final long[] gameSolverNanos=new long[20],gameValidationNanos=new long[20];
    private static int gameWorkloadIndex,gameBaselineDevices,gameBaselineCables;
    private static long gameHeapPeak;
    private static boolean measureGameWorkload;
    private static long gameServerStart,gameServerLast;

    @SubscribeEvent public static void measureServerTick(TickEvent.ServerTickEvent ev){
        if(!measureGameWorkload)return;
        if(ev.phase==TickEvent.Phase.START)gameServerStart=System.nanoTime();
        else if(gameServerStart!=0)gameServerLast=System.nanoTime()-gameServerStart;
    }
    private static void require(boolean pass,String reason){if(!pass)throw new IllegalStateException(reason);}
    private static void releaseCreateFixture(ServerLevel level){
        for(var chunk:createFixtureChunks)level.getChunkSource().removeRegionTicket(FIXTURE_TICKET,chunk,2,chunk);
        createFixtureChunks.clear();
        if(createTickChunk!=null){
            level.setChunkForced(createTickChunk.x,createTickChunk.z,false);
            createTickChunk=null;
        }
    }
    private static void wireColossalFixture(ServerLevel level,BlockPos a,BlockPos b,int index){
        var material=NativeCableMaterial.of(io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile.IED_COPPER_16_INSULATED);
        var from=NativeCablePlacement.select(level,new CableSavedState.Endpoint(a,index));
        var to=NativeCablePlacement.select(level,new CableSavedState.Endpoint(b,index));
        require(NativeAuthorityRuntime.installNativeCable(level,NativeCablePlacement.prepare(level,from,to,material,-1)),"colossal sandbox native cable");
    }
    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent ev){
        if(ev.phase!=TickEvent.Phase.END||!(ev.level instanceof ServerLevel level)||!NativePreviewPolicy.freshFixture(level)||phase==9)return;
        try{
            require(++age<3000,"fresh fixture timeout phase "+phase);require(level.players().isEmpty(),"unexpected players");
            if ("1".equals(System.getenv("IED_REQUIRE_NO_PG"))) {
                require(!net.minecraftforge.fml.ModList.get().isLoaded("powergrid"), "Power Grid is loaded in independent fixture");
                if(age==1)LogUtils.getLogger().info("IED_NO_PG_RUNTIME_PASS: Power Grid absent from Forge mod list");
            }
            var owner=NativeAuthorityRuntime.durable(level);
            require(owner!=null&&owner.healthy(),"fresh native owner missing or quarantined: "+(owner==null?"absent":owner.failure()));
            var grid=owner.grid();
            if(NativePreviewPolicy.freshRestart()){if(lotBOnly())restartB(level,owner);else restart(level,owner);return;}
            if(phase==0){
                require(owner.initial().getList("Devices",10).isEmpty()&&owner.initial().getList("Cables",10).isEmpty(),"fresh authority imported legacy graph");
                var spawn=level.getSharedSpawnPos();int x=(spawn.getX()>>4)*16+4,z=(spawn.getZ()>>4)*16+4;
                a=new BlockPos(x,spawn.getY()+6,z);b=a.offset(4,0,0);large=a.offset(0,0,4);
                if(!level.hasChunkAt(a)||!level.hasChunkAt(b)||!level.hasChunkAt(large))return;
                if(lotBOnly()){
                    modularPos=a.offset(16,1,8);
                    if(!NativeLoadedWorld.loaded(level,modularPos.offset(4,0,5)))return;
                    require(grid.status().devices()==0&&grid.status().cables()==0,"isolated Lot B world not empty");
                    phase=41;return;
                }
                require(level.isEmptyBlock(a)&&level.isEmptyBlock(b)&&level.isEmptyBlock(large),"fresh fixture occupied");
                require(level.setBlock(a,LabRegistry.SOURCE.get().defaultBlockState(),3),"fresh source placement");
                require(level.setBlock(b,LabRegistry.DEVICES.get(LabKind.RESISTOR_BENCH).get().defaultBlockState(),3),"fresh resistor placement");
                var block=LabRegistry.DEVICES.get(LabKind.RESISTOR_INDUSTRIAL).get();
                var state=block.defaultBlockState().setValue(LargeEquipmentAssembly.LARGE,true);
                require(level.setBlock(large,state,3),"fresh large resistor placement");
                block.setPlacedBy(level,large,state,null,new ItemStack(block));
                switchPos=a.offset(0,0,8);
                require(level.isEmptyBlock(switchPos)&&level.setBlock(switchPos,LabRegistry.GRID.get(GridKind.BREAKER).get().defaultBlockState(),3),"fresh breaker placement");
                chargerPos=a.offset(4,0,8);transformerPos=a.offset(6,0,8);phasePos=a.offset(8,0,8);protectionPos=a.offset(10,0,8);
                require(level.isEmptyBlock(chargerPos)&&level.setBlock(chargerPos,LabRegistry.LEAD_CHARGER.get().defaultBlockState(),3),"fresh charger placement");
                require(level.isEmptyBlock(transformerPos)&&level.setBlock(transformerPos,LabRegistry.TRANSFORMER.get().defaultBlockState(),3),"fresh transformer placement");
                require(level.isEmptyBlock(phasePos)&&level.setBlock(phasePos,LabRegistry.PHASE.get(PhaseKind.SOURCE).get().defaultBlockState(),3),"fresh phase source placement");
                require(level.isEmptyBlock(protectionPos)&&level.setBlock(protectionPos,LabRegistry.PROTECTIONS.get(ProtectionKind.BREAKER).get().defaultBlockState(),3),"fresh protection placement");
                converterPos=a.offset(10,0,5);var converter=LabRegistry.CONVERTERS.get(ConverterKind.INVERTER_SINGLE).get();var converterState=converter.defaultBlockState();
                require(level.isEmptyBlock(converterPos)&&level.setBlock(converterPos,converterState,3),"fresh inverter placement");converter.setPlacedBy(level,converterPos,converterState,null,new ItemStack(converter));
                phase=10;return;
            }
            if(phase==10){
                modularPos=a.offset(16,1,8);
                if(!level.hasChunkAt(modularPos)||!level.hasChunkAt(modularPos.offset(4,0,0)))return;
                require(level.isEmptyBlock(modularPos)&&level.setBlock(modularPos,LabRegistry.CONTROLLER.get().defaultBlockState(),3),"native modular controller placement");
                for(int x=1;x<=3;x++)for(int y=-1;y<=1;y++){
                    if(x==2&&y==0)continue;
                    var part=LabRegistry.PARTS.get(y==0?(x==1?"module_winding":"module_secondary_winding"):"module_core_straight").get();
                    require(level.setBlock(modularPos.offset(x,y,0),part.defaultBlockState(),3),"native modular ring placement");
                }
                phase=11;return;
            }
            if(phase==11){
                var registered=grid.deviceAt(modularPos.asLong());if(registered.isEmpty())return;
                var id=registered.get();var panel=grid.livePanel(id);
                if(!panel.getBoolean("formed"))return;
                modularId=id;
                require(level.getBlockEntity(modularPos) instanceof NativeTransformerEntity,"modular legacy view");
                require(PersistentGridFootprint.read(grid.deviceState(id)).verify(level)==PersistentGridFootprint.Status.COMPLETE,"modular footprint incomplete");
                modularBrokenAt=owner.totalTicks();modularBrokenWorldTick=level.getGameTime();
                require(level.removeBlock(modularPos.offset(2,1,0),false),"break core");
                phase=12;return;
            }
            if(phase==12){
                require(grid.deviceAt(modularPos.asLong()).orElseThrow().equals(modularId),"core failure changed identity");
                if(grid.livePanel(modularId).getBoolean("formed")){
                    // One interval already dispatched before block destruction
                    // can finish; no subsequent interval may solve a broken core.
                    require(owner.totalTicks()<=modularBrokenAt+1,"broken core solved after physical destruction");
                    require(level.getGameTime()-modularBrokenWorldTick<=40,"broken core remained active");return;
                }
                modularBrokenAt=owner.totalTicks();modularBrokenWorldTick=level.getGameTime();
                require(level.removeBlock(modularPos,false),"modular removal");
                for(int x=1;x<=3;x++)for(int y=-1;y<=1;y++)if(x!=2||y!=0)level.removeBlock(modularPos.offset(x,y,0),false);
                // Disposable-world fault injection: lose the unaccepted removal
                // transaction. Runtime validation must retire the proven missing
                // master, rather than restore the same ghost graph forever.
                require(grid.deviceSpec(modularId).isPresent(),"expected detached removal before acceptance");
                owner.fail("fixture: interrupted modular removal");
                phase=1120;return;
            }
            if(phase==1120){
                if(grid.deviceSpec(modularId).isPresent()){
                    require(owner.totalTicks()<=modularBrokenAt+1,"retired modular master solved after removal");
                    require(level.getGameTime()-modularBrokenWorldTick<=40,"modular removal left ghost device");return;
                }
                require(grid.deviceAt(modularPos.asLong()).isEmpty(),"modular removal left device");
                LogUtils.getLogger().info("IED_NATIVE_MODULAR_PASS: core formed, invalidated and removed without replacing identity");
                LogUtils.getLogger().info("IED_NATIVE_GHOST_RETIREMENT_PASS: interrupted physical removal recovered without world quarantine");
                phase=157;return;
            }
            if(phase==157){
                var pos=phasePos.south();var block=(ThreePhaseObservationBlock)LabRegistry.PARTS.get("three_phase_observation_panel").get();
                var state=block.defaultBlockState().setValue(IndustrialPartBlock.FACING,net.minecraft.core.Direction.NORTH);
                require(level.isEmptyBlock(pos)&&level.setBlock(pos,state,3),"three-phase observer placement");
                var view=(IedDeviceBlockEntity)level.getBlockEntity(phasePos);
                var config=NativePanelDispatch.read(level,view);config.putBoolean("enabled",true);
                NativePanelDispatch.apply(level,view,config);
                startTick=owner.totalTicks();phase=158;return;
            }
            if(phase==158){
                var pos=phasePos.south();var block=(ThreePhaseObservationBlock)level.getBlockState(pos).getBlock();
                var state=level.getBlockState(pos);var observed=block.observe(level,pos,state);
                if(!observed.getString("status").equals("measured")){
                    require(owner.totalTicks()<startTick+80,"three-phase observer missing measurement "+observed);return;
                }
                var id=grid.deviceAt(phasePos.asLong()).orElseThrow();
                var before=grid.livePanel(id);
                require(observed.equals(ThreePhaseObservationPanel.project(before,false)),"observer did not match native snapshot");
                require(observed.getList("phases",10).size()==3&&grid.deviceAt(pos.asLong()).isEmpty(),"observer topology");
                require(block.observe(level,pos,state.setValue(IndustrialPartBlock.FACING,net.minecraft.core.Direction.SOUTH)).getString("status").equals("unsupported"),"observer missing target");
                var view=(IedDeviceBlockEntity)level.getBlockEntity(phasePos);
                var config=NativePanelDispatch.read(level,view);config.putBoolean("enabled",false);NativePanelDispatch.apply(level,view,config);
                require(level.removeBlock(pos,false),"observer cleanup");
                LogUtils.getLogger().info("IED_NATIVE_PHASE_OBSERVER_PASS: actual native three-phase snapshot and no graph mutation");
                phase=13;return;
            }
            if(phase==13){
                var pos=modularPos.offset(0,0,5);var center=pos.offset(3,0,0);
                if(!level.hasChunkAt(pos)||!level.hasChunkAt(center.offset(1,0,1)))return;
                require(level.setBlock(pos,LabRegistry.TESLA.get().defaultBlockState(),3),"native Tesla controller placement");
                var layout=new TeslaStructure.Layout(center,1,1);
                require(level.setBlock(center,LabRegistry.TESLA_MODULES.get(TeslaModuleBlock.Role.BASE).get().defaultBlockState(),3),"Tesla base");
                for(var q:layout.primary())require(level.setBlock(q,LabRegistry.TESLA_MODULES.get(TeslaModuleBlock.Role.PRIMARY).get().defaultBlockState(),3),"Tesla primary");
                require(level.setBlock(center.above(),LabRegistry.TESLA_MODULES.get(TeslaModuleBlock.Role.SECONDARY).get().defaultBlockState(),3),"Tesla secondary");
                require(level.setBlock(layout.top(),LabRegistry.TESLA_MODULES.get(TeslaModuleBlock.Role.TOP).get().defaultBlockState(),3),"Tesla top");
                phase=14;return;
            }
            if(phase==14){
                var pos=modularPos.offset(0,0,5);var registered=grid.deviceAt(pos.asLong());
                if(registered.isEmpty())return;
                var id=registered.get();
                if(!grid.livePanel(id).getBoolean("formed"))return;
                require(level.getBlockEntity(pos) instanceof NativeTeslaEntity,"Tesla legacy view");
                var view=(IedDeviceBlockEntity)level.getBlockEntity(pos);var config=NativePanelDispatch.read(level,view);config.putBoolean("enabled",true);NativePanelDispatch.apply(level,view,config);
                teslaId=id;teslaRequest=level.getGameTime();phase=1401;return;
            }
            if(phase==1401){
                var pos=modularPos.offset(0,0,5);
                require(grid.deviceAt(pos.asLong()).orElseThrow().equals(teslaId),"Tesla identity changed");
                if(!grid.livePanel(teslaId).getBoolean("enabled")){
                    require(level.getGameTime()-teslaRequest<80,"Tesla enable acknowledgement timeout");return;
                }
                LogUtils.getLogger().info("IED_TESLA_ASYNC_PASS: original identity enabled");
                rfSupply=pos.offset(0,0,4);
                require(level.isEmptyBlock(rfSupply)&&level.setBlock(rfSupply,LabRegistry.SOURCE.get().defaultBlockState(),3),"RF supply placement");
                phase=35;return;
            }
            if(phase==35){
                var pos=modularPos.offset(0,0,5);
                if(grid.deviceAt(rfSupply.asLong()).isEmpty())return;
                ((NativeProgrammableSourceEntity)level.getBlockEntity(rfSupply)).configure(new SourceSettings(true,240,0,0,0,1,100));
                var material=NativeCableMaterial.of(io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile.IED_COPPER_16_INSULATED);
                for(int i=0;i<2;i++){
                    var from=NativeCablePlacement.select(level,new CableSavedState.Endpoint(rfSupply,i));var to=NativeCablePlacement.select(level,new CableSavedState.Endpoint(pos,i));
                    require(NativeAuthorityRuntime.installNativeCable(level,NativeCablePlacement.prepare(level,from,to,material,-1)),"RF supply cable");
                }
                rfStarted=owner.totalTicks();phase=36;return;
            }
            if(phase==36){
                var pos=modularPos.offset(0,0,5);var id=grid.deviceAt(pos.asLong()).orElseThrow();
                if(NativeTeslaRF.lastDelivered(level,id)>0)rfObserved=true;
                if(!rfObserved){require(owner.totalTicks()-rfStarted<400,"Tesla did not emit debited world RF energy: "+grid.livePanel(id));return;}
                require(level.removeBlock(rfSupply,false),"RF supply cleanup");
                require(level.removeBlock(pos.offset(3,2,0),false),"Tesla top removal");
                rfStarted=owner.totalTicks();teslaRequest=level.getGameTime();phase=15;return;
            }
            if(phase==15){
                var pos=modularPos.offset(0,0,5);var center=pos.offset(3,0,0);var id=grid.deviceAt(pos.asLong()).orElseThrow();
                if(grid.livePanel(id).getBoolean("formed")||grid.livePanel(id).getBoolean("enabled")){
                    require(owner.totalTicks()<=rfStarted+1&&level.getGameTime()-teslaRequest<=40,"broken Tesla remained armed");return;
                }
                require(NativeTeslaRF.lastDelivered(level,id)==0,"RF emitted after structure break");
                LogUtils.getLogger().info("IED_NATIVE_D_RF_PASS: loaded coil discharged settled energy and stopped on top removal");
                require(level.removeBlock(pos,false),"Tesla controller removal");
                for(var q:new TeslaStructure.Layout(center,1,1).primary())level.removeBlock(q,false);
                level.removeBlock(center,false);level.removeBlock(center.above(),false);
                teslaRequest=level.getGameTime();phase=1501;return;
            }
            if(phase==1501){
                var pos=modularPos.offset(0,0,5);
                if(grid.deviceAt(pos.asLong()).isPresent()){
                    require(level.getGameTime()-teslaRequest<=40,"Tesla graph removal");return;
                }
                require(grid.deviceSpec(teslaId).isEmpty(),"Tesla ghost record");
                LogUtils.getLogger().info("IED_NATIVE_TESLA_STRUCTURE_PASS: registered native controller, formation, enable, break and removal");
                phase=16;return;
            }
            if(phase==16){
                var pos=modularPos.offset(0,0,5);var bus=LabRegistry.PARTS.get("module_busbar").get();
                var bush=LabRegistry.PARTS.get("module_bushing").get();
                require(level.setBlock(pos,bus.defaultBlockState(),3),"native bus placement");
                require(level.setBlock(pos.above(),bush.defaultBlockState(),3),"native bushing placement");
                phase=17;return;
            }
            if(phase==17){
                var pos=modularPos.offset(0,0,5);var first=grid.deviceAt(pos.asLong()).orElseThrow();var second=grid.deviceAt(pos.above().asLong()).orElseThrow();
                require(level.getBlockEntity(pos) instanceof NativeTransformerConductorEntity&&level.getBlockEntity(pos.above()) instanceof NativeTransformerConductorEntity,"conductor legacy views");
                require(grid.meshContactCount()==1,"adjacent axial conductors not joined");
                require(level.removeBlock(pos.above(),false)&&grid.meshContactCount()==0,"conductor contact survived removal");
                require(level.removeBlock(pos,false)&&grid.deviceSpec(first).isEmpty()&&grid.deviceSpec(second).isEmpty(),"conductor graph removal");
                LogUtils.getLogger().info("IED_NATIVE_CONDUCTOR_PASS: native busbar and bushing contact and removal");
                phase=18;return;
            }
            if(phase==18){
                var pos=modularPos.offset(0,0,5);
                require(level.setBlock(pos,LabRegistry.UHV_SUPERVISOR.get().defaultBlockState(),3),"native monumental supervisor placement");
                for(int x=1;x<=3;x++)for(int y=-1;y<=1;y++){
                    if(x==2&&y==0)continue;
                    var part=y==0?(x==1?LabRegistry.LINKED_PRIMARY.get():LabRegistry.LINKED_SECONDARY.get()):LabRegistry.PARTS.get("module_core_straight").get();
                    require(level.setBlock(pos.offset(x,y,0),part.defaultBlockState(),3),"native linked loop placement");
                }
                var pack=LabRegistry.PARTS.get("uhv_core_pack").get();
                require(level.setBlock(pos.offset(2,-2,0),pack.defaultBlockState().setValue(UhvCorePackBlock.FACING,net.minecraft.core.Direction.UP),3),"vertical core reinforcement");
                require(level.setBlock(pos.offset(2,-1,1),pack.defaultBlockState().setValue(UhvCorePackBlock.FACING,net.minecraft.core.Direction.NORTH),3),"horizontal core reinforcement");
                phase=19;return;
            }
            if(phase==19){
                var pos=modularPos.offset(0,0,5);var id=grid.deviceAt(pos.asLong()).orElseThrow();
                if(!grid.livePanel(id).getBoolean("formed"))return;
                require(level.getBlockEntity(pos) instanceof NativeSupervisorEntity,"supervisor legacy view");
                require(level.getBlockEntity(pos.offset(1,0,0)) instanceof NativeLinkedCoilEntity,"coil legacy view");
                require(grid.meshContactCount()==4,"supervisor internal contacts missing");
                require(grid.livePanel(id).getInt("reinforcementCount")==2&&grid.livePanel(id).getList("reinforcements",10).size()==2,"reinforcement footprint or diagram missing");
                var trim=pos.offset(2,1,1);var decor=LabRegistry.PARTS.get("uhv_tank_cladding").get();
                require(level.setBlock(trim,decor.defaultBlockState(),3),"monumental cladding placement");
                var footprint=PersistentGridFootprint.read(grid.deviceState(id));
                require(footprint.verify(level)==PersistentGridFootprint.Status.COMPLETE,"decorative neighbor broke magnetic footprint");
                require(!footprint.contains(trim.asLong()),"supervisor claimed an observation cell");
                require(!footprint.matchesCell(trim.asLong(),level.getBlockState(trim)),"observation cell accepted as owned section");
                require(level.removeBlock(trim,false),"monumental cladding removal");
                require(footprint.verify(level)==PersistentGridFootprint.Status.COMPLETE,"decorative removal broke magnetic footprint");
                var unrelated=LabRegistry.PARTS.get("uhv_core_pack").get();
                require(level.setBlock(trim,unrelated.defaultBlockState().setValue(UhvCorePackBlock.FACING,net.minecraft.core.Direction.SOUTH),3),"unmounted pack placement");
                require(footprint.verify(level)==PersistentGridFootprint.Status.COMPLETE&&!footprint.contains(trim.asLong()),"unmounted pack claimed or invalidated structure");
                require(level.removeBlock(trim,false),"unmounted pack removal");
                var competing=pos.west();require(level.setBlock(competing,LabRegistry.SUPERVISOR.get().defaultBlockState(),3),"competing supervisor placement");
                LabRegistry.SUPERVISOR.get().setPlacedBy(level,competing,level.getBlockState(competing),null,new ItemStack(LabRegistry.SUPERVISOR.get()));
                var competingId=grid.deviceAt(competing.asLong()).orElseThrow();
                require(NativeSupervisorStructure.scan(level,grid,competingId,competing).isEmpty(),"competing supervisor accepted owned loop");
                require(level.removeBlock(competing,false),"competing supervisor cleanup");
                require(NativeAuthorityRuntime.livePanel(level,(IedDeviceBlockEntity)level.getBlockEntity(pos)).getBoolean("monumentalConsole"),"console variant missing");
                var view=(IedDeviceBlockEntity)level.getBlockEntity(pos);var config=NativePanelDispatch.read(level,view);config.putDouble("p",100);config.putDouble("s",200);NativePanelDispatch.apply(level,view,config);
                require(grid.livePanel(id).getDouble("s")==200,"supervisor turns rejected");
                var winding=grid.livePanel(id).getList("coils",10).getCompound(1);
                var individual=NativePanelDispatch.read(level,view);individual.putInt("windingIndex",1);
                individual.putLong("windingPos",winding.getLong("windingPos"));individual.putInt("windingSections",winding.getInt("sections"));individual.putInt("windingTurns",250);
                NativePanelDispatch.apply(level,view,individual);
                require(grid.livePanel(id).getList("coils",10).getCompound(1).getInt("turns")==250,"individual setting rejected");
                var servicePos=pos.west();var service=LabRegistry.PARTS.get("uhv_thermal_service").get();
                require(level.setBlock(servicePos,service.defaultBlockState().setValue(IndustrialPartBlock.FACING,net.minecraft.core.Direction.EAST),3),"game thermal service placement");
                var services=SupervisorServiceBlock.count(level,pos);
                require(services.isPresent()&&services.getAsInt()==1,"game thermal service discovery");
                var serviceShape=level.getBlockState(servicePos).getShape(level,servicePos);
                require(!serviceShape.isEmpty()&&serviceShape.toAabbs().size()>1,"thermal service model collision geometry");
                grid.sampleSupervisorServices(id,services.getAsInt());
                require(grid.livePanel(id).getInt("thermalServices")==1,"thermal service telemetry");
                require(level.removeBlock(servicePos,false),"game thermal service removal");
                grid.sampleSupervisorServices(id,SupervisorServiceBlock.count(level,pos).orElseThrow());
                require(grid.livePanel(id).getInt("thermalServices")==0,"removed service still active");
                var operation=LabRegistry.PARTS.get("substation_operations_console").get();
                require(level.setBlock(servicePos,operation.defaultBlockState(),3),"operations console placement");
                var checkpoint=grid.save();var overview=GameOperationsPanel.read(level,servicePos,"substation_operations_console");
                require(overview.getBoolean("available")&&overview.getList("entries",10).stream().anyMatch(v->((net.minecraft.nbt.CompoundTag)v).getString("device").equals("uhv_supervisor")),"station dashboard missing supervisor");
                require(checkpoint.equals(grid.save()),"read-only dashboard mutated native grid");
                var beaconPos=servicePos.west();var beacon=(StationAlarmBeacon)LabRegistry.PARTS.get("station_alarm_beacon").get();
                require(level.setBlock(beaconPos,beacon.defaultBlockState().setValue(IndustrialPartBlock.FACING,net.minecraft.core.Direction.EAST),3),"station alarm placement");
                require(beacon.sample(level,beaconPos,level.getBlockState(beaconPos))>0,"station alarm did not see loaded equipment");
                require(checkpoint.equals(grid.save()),"station alarm mutated the electrical graph");
                require(level.removeBlock(servicePos,false),"operations console cleanup");
                require(beacon.sample(level,beaconPos,level.getBlockState(beaconPos))==0,"detached station alarm did not clear");
                require(level.removeBlock(beaconPos,false),"station alarm cleanup");
                LogUtils.getLogger().info("IED_NATIVE_ALARM_BEACON_PASS: attached read-only redstone alarm and offline detection");
                LogUtils.getLogger().info("IED_NATIVE_OPERATIONS_CONSOLE_PASS: loaded equipment read-only dashboard and unchanged graph");
                var previous=grid.deviceState(id).getCompound("IEDSupervisor");
                var candidate=NativeSupervisorStructure.choose(NativeSupervisorStructure.scan(level,grid,id,pos),previous);
                require(candidate!=null,"supervisor repair candidate");
                require(NativeSupervisorStructure.diagnosis(java.util.List.of(candidate),previous,false).equals("formed"),"formed diagnosis");
                require(NativeSupervisorStructure.diagnosis(java.util.List.of(candidate),previous,true).equals("solver_suspended"),"suspended diagnosis");
                NativeAuthorityRuntime.durable(level).updateSupervisorStructure(id,null);
                require(!grid.livePanel(id).getBoolean("formed"),"supervisor retirement failed");
                var pending=grid.deviceState(id).getCompound("IEDSupervisor");
                require(NativeSupervisorStructure.diagnosis(java.util.List.of(),pending,false).equals("no_candidate"),"missing candidate diagnosis");
                require(NativeSupervisorStructure.diagnosis(java.util.List.of(candidate),pending,false).equals("awaiting_formation"),"pending formation diagnosis");
                require(NativeSupervisorStructure.fits(candidate,grid.deviceState(id).getCompound("IEDSupervisor")),"repair settings invalid");
                NativeAuthorityRuntime.durable(level).updateSupervisorStructure(id,candidate);
                require(grid.livePanel(id).getList("coils",10).getCompound(1).getInt("turns")==250,"individual setting lost on repair");
                var terminal=NativeCablePlacement.select(level,new CableSavedState.Endpoint(pos.offset(1,0,0),0));require(!terminal.device().equals(id),"coil must own physical terminal identity");
                require(level.removeBlock(pos.offset(1,0,0),false),"coil removal");
                require(!grid.livePanel(id).getBoolean("formed")&&grid.meshContactCount()==0,"removed coil left active magnetic branches");
                require(level.removeBlock(pos,false),"supervisor removal");
                level.removeBlock(pos.offset(2,-2,0),false);level.removeBlock(pos.offset(2,-1,1),false);
                for(int x=1;x<=3;x++)for(int y=-1;y<=1;y++)if(x!=2||y!=0)level.removeBlock(pos.offset(x,y,0),false);
                LogUtils.getLogger().info("IED_NATIVE_SUPERVISOR_PASS: registered supervisor, linked loop, controls, physical coil terminal and atomic invalidation");
                phase=41;return;
            }
            if(phase==41){
                // Unpowered world-geometry regression: a large architectural
                // loop in the same resident chunk. No electrical rating test.
                var pos=modularPos.offset(0,0,5);
                require(pos.getY()+147<level.getMaxBuildHeight(),"large structure exceeds fixture world");
                require(level.setBlock(pos,LabRegistry.UHV_SUPERVISOR.get().defaultBlockState(),3),"large supervisor placement");
                for(int x=1;x<=3;x++)for(int y=-1;y<=147;y++){
                    if(x==2&&y!=-1&&y!=147)continue;
                    var q=pos.offset(x,y,0);
                    require(NativeLoadedWorld.loaded(level,q)&&level.isEmptyBlock(q),"large fixture position unavailable");
                    var part=y==0?(x==1?LabRegistry.LINKED_PRIMARY.get():LabRegistry.LINKED_SECONDARY.get()):LabRegistry.PARTS.get("module_core_straight").get();
                    require(level.setBlock(q,part.defaultBlockState(),3),"large loop placement");
                }
                startTick=owner.totalTicks();phase=42;return;
            }
            if(phase==42){
                var pos=modularPos.offset(0,0,5);
                var id=grid.deviceAt(pos.asLong()).orElseThrow();
                var panel=grid.livePanel(id);
                if(!panel.getBoolean("formed")){
                    require(owner.totalTicks()<startTick+30,"large unpowered loop did not form");return;
                }
                require(panel.getInt("segments")==300,"large loop segment count");
                require(panel.getList("path",10).size()==300,"large loop UI path");
                require(PersistentGridFootprint.read(grid.deviceState(id)).verify(level)==PersistentGridFootprint.Status.COMPLETE,"large loop footprint");
                workloadFirstTick=owner.totalTicks();phase=46;return;
            }
            if(phase==46){
                // Measure the actual Forge authority while a 300-cell virtual
                // assembly remains formed and idle. No wall-clock pass limit.
                var pos=modularPos.offset(0,0,5);var id=grid.deviceAt(pos.asLong()).orElseThrow();
                require(grid.livePanel(id).getBoolean("formed"),"monumental workload lost structure");
                if(owner.totalTicks()<workloadFirstTick+10)return;
                var timing=owner.runtimeTiming();var solver=grid.lastWorkload();
                require(timing!=null&&solver!=null&&timing.tick()==owner.totalTicks(),"missing native timing");
                authorityNanos[workloadIndex]=timing.totalNanos();
                validationNanos[workloadIndex]=timing.validationNanos();
                solverNanos[workloadIndex]=solver.nanos();
                if(++workloadIndex<authorityNanos.length)return;
                java.util.Arrays.sort(authorityNanos);java.util.Arrays.sort(validationNanos);java.util.Arrays.sort(solverNanos);
                LogUtils.getLogger().info(String.format(java.util.Locale.ROOT,
                    "IED_NATIVE_WORKLOAD_PASS: unpowered_cells=300 samples=20 devices=%d islands=%d last_substeps=%d authority_p95_ms=%.3f validation_p95_ms=%.3f solver_p95_ms=%.3f",
                    grid.status().devices(),grid.status().islands(),solver.attemptedSubsteps(),authorityNanos[18]/1e6,validationNanos[18]/1e6,solverNanos[18]/1e6));
                require(level.removeBlock(pos.offset(1,0,0),false),"large loop winding removal");
                require(!grid.livePanel(id).getBoolean("formed"),"large loop failed to retire");
                require(level.removeBlock(pos,false),"large supervisor cleanup");
                for(int x=1;x<=3;x++)for(int y=-1;y<=147;y++){
                    if(x==2&&y!=-1&&y!=147)continue;
                    level.removeBlock(pos.offset(x,y,0),false);
                }
                LogUtils.getLogger().info("IED_NATIVE_MONUMENTAL_LAYOUT_PASS: 300-cell unpowered world structure formation, UI path and cleanup");
                phase=160;return;
            }
            if(phase==160){
                // Actual registered sources, loads and physical native cables.
                // Keep all fixtures in the loaded spawn area and away from
                // existing structures. No synthetic mechanical/electrical samples.
                gameBaselineDevices=grid.status().devices();gameBaselineCables=grid.status().cables();
                for(int j=0;j<GAME_WORKLOAD_COUNT;j++){
                    gameSources[j]=a.offset((j%4)*4,30+(j/16)*4,((j/4)%4)*4);
                    gameLoads[j]=gameSources[j].offset(2,0,0);
                    require(NativeLoadedWorld.loaded(level,gameSources[j])&&NativeLoadedWorld.loaded(level,gameLoads[j]),"game workload chunk unavailable");
                    require(level.isEmptyBlock(gameSources[j])&&level.isEmptyBlock(gameLoads[j]),"game workload occupied");
                }
                for(int j=0;j<GAME_WORKLOAD_COUNT;j++){
                    require(level.setBlock(gameSources[j],LabRegistry.SOURCE.get().defaultBlockState(),3),"game workload source placement");
                    require(level.setBlock(gameLoads[j],LabRegistry.DEVICES.get(LabKind.RESISTOR_BENCH).get().defaultBlockState(),3),"game workload load placement");
                }
                startTick=owner.totalTicks();phase=161;return;
            }
            if(phase==161){
                for(int j=0;j<GAME_WORKLOAD_COUNT;j++){
                    if(grid.deviceAt(gameSources[j].asLong()).isEmpty()||grid.deviceAt(gameLoads[j].asLong()).isEmpty()){
                        require(owner.totalTicks()<startTick+40,"game workload devices did not register");return;
                    }
                }
                var material=NativeCableMaterial.of(io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile.IED_COPPER_16_INSULATED);
                for(int j=0;j<GAME_WORKLOAD_COUNT;j++){
                    gameSourceIds[j]=grid.deviceAt(gameSources[j].asLong()).orElseThrow();
                    gameLoadIds[j]=grid.deviceAt(gameLoads[j].asLong()).orElseThrow();
                    ((NativeProgrammableSourceEntity)level.getBlockEntity(gameSources[j])).configure(new SourceSettings(true,24,0,0,0,.25,100));
                    ((NativeLabDeviceEntity)level.getBlockEntity(gameLoads[j])).configure(0,100);
                    for(int i=0;i<2;i++){
                        var from=NativeCablePlacement.select(level,new CableSavedState.Endpoint(gameSources[j],i));
                        var to=NativeCablePlacement.select(level,new CableSavedState.Endpoint(gameLoads[j],i));
                        var view=NativeCablePlacement.prepare(level,from,to,material,0x413c31);
                        require(NativeAuthorityRuntime.installNativeCable(level,view),"game workload cable installation");
                    }
                }
                require(grid.status().devices()==gameBaselineDevices+2*GAME_WORKLOAD_COUNT,"game workload device count");
                require(grid.status().cables()==gameBaselineCables+2*GAME_WORKLOAD_COUNT,"game workload cable count");
                measureGameWorkload=true;startTick=owner.totalTicks();phase=162;return;
            }
            if(phase==162){
                if(owner.totalTicks()<startTick+12)return;
                for(int j=0;j<GAME_WORKLOAD_COUNT;j++){
                    require(!grid.suspended(gameSourceIds[j]),"ordinary game circuit suspended");
                    gameInitialEnergy[j]=grid.observeSource(gameSourceIds[j]).snapshot().orElseThrow().deliveredJoules();
                    require(gameInitialEnergy[j]>0,"ordinary game circuit not delivering");
                }
                phase=163;return;
            }
            if(phase==163){
                var timing=owner.runtimeTiming();
                var solver=grid.lastWorkload();
                require(timing!=null&&timing.tick()==owner.totalTicks()&&solver!=null
                    &&solver.tick()==level.getServer().getTickCount()&&gameServerLast>0,"game workload timing absent");
                gameServerNanos[gameWorkloadIndex]=gameServerLast;
                gameAuthorityNanos[gameWorkloadIndex]=timing.totalNanos();
                gameSolverNanos[gameWorkloadIndex]=solver.nanos();
                gameValidationNanos[gameWorkloadIndex]=timing.validationNanos();
                var runtime=Runtime.getRuntime();
                gameHeapPeak=Math.max(gameHeapPeak,runtime.totalMemory()-runtime.freeMemory());
                if(++gameWorkloadIndex<gameServerNanos.length)return;
                measureGameWorkload=false;
                for(int j=0;j<GAME_WORKLOAD_COUNT;j++){
                    require(!grid.suspended(gameSourceIds[j]),"game workload lost island");
                    require(grid.observeSource(gameSourceIds[j]).snapshot().orElseThrow().deliveredJoules()>gameInitialEnergy[j],"game workload stalled");
                    require(grid.voltage(new EmbeddedPermanentGrid.Terminal(gameLoadIds[j],0),new EmbeddedPermanentGrid.Terminal(gameLoadIds[j],1)).orElseThrow()>20,"game workload load voltage");
                }
                java.util.Arrays.sort(gameServerNanos);java.util.Arrays.sort(gameAuthorityNanos);
                java.util.Arrays.sort(gameSolverNanos);java.util.Arrays.sort(gameValidationNanos);
                LogUtils.getLogger().info(String.format(java.util.Locale.ROOT,
                    "IED_NATIVE_LOT_A_GAME_WORKLOAD_PASS: active_circuits=%d samples=%d server_event_span_p95_ms=%.3f authority_p95_ms=%.3f solver_p95_ms=%.3f validation_p95_ms=%.3f solver_islands=%d last_substeps=%d sampled_jvm_heap_peak_mib=%.1f",
                    GAME_WORKLOAD_COUNT,gameServerNanos.length,gameServerNanos[18]/1e6,gameAuthorityNanos[18]/1e6,
                    gameSolverNanos[18]/1e6,gameValidationNanos[18]/1e6,solver.attemptedIslands(),
                    solver.attemptedSubsteps(),gameHeapPeak/1048576.0));
                for(int j=0;j<GAME_WORKLOAD_COUNT;j++){
                    require(level.removeBlock(gameLoads[j],false)&&level.removeBlock(gameSources[j],false),"game workload cleanup");
                    require(grid.deviceAt(gameSources[j].asLong()).isEmpty()&&grid.deviceAt(gameLoads[j].asLong()).isEmpty(),"game workload orphan device");
                }
                require(grid.status().devices()==gameBaselineDevices&&grid.status().cables()==gameBaselineCables,"game workload orphan topology");
                phase=164;return;
            }
            if(phase==164){
                // A separate colossal Minecraft platform. Its outer
                // support volume is structural; no new electrical rating.
                var pos=modularPos.offset(0,0,5);
                require(level.setBlock(pos,LabRegistry.EXPERIMENTAL_SUPERVISOR.get().defaultBlockState(),3),"colossal experimental console");
                for(int x=1;x<=3;x++)for(int y=-1;y<=147;y++){
                    if(x==2&&y!=-1&&y!=147)continue;
                    var q=pos.offset(x,y,0);
                    var part=x!=2&&(y==0||y==4)?(x==1?LabRegistry.LINKED_PRIMARY.get():LabRegistry.LINKED_SECONDARY.get()):LabRegistry.PARTS.get("module_core_straight").get();
                    require(NativeLoadedWorld.loaded(level,q)&&level.isEmptyBlock(q)&&level.setBlock(q,part.defaultBlockState(),3),"colossal game cell");
                }
                var pack=LabRegistry.PARTS.get("uhv_core_pack").get();
                for(int y=20;y<60;y++){
                    for(int z=1;z<=2;z++){
                        var q=pos.offset(1,y,z);
                        require(level.isEmptyBlock(q)&&level.setBlock(q,pack.defaultBlockState().setValue(UhvCorePackBlock.FACING,net.minecraft.core.Direction.NORTH),3),"colossal support layer");
                    }
                    var q=pos.offset(0,y,2);
                    require(level.isEmptyBlock(q)&&level.setBlock(q,pack.defaultBlockState().setValue(UhvCorePackBlock.FACING,net.minecraft.core.Direction.EAST),3),"colossal lateral support layer");
                }
                startTick=owner.totalTicks();phase=165;return;
            }
            if(phase==165){
                var pos=modularPos.offset(0,0,5);var id=grid.deviceAt(pos.asLong()).orElseThrow();var panel=grid.livePanel(id);
                if(!panel.getBoolean("formed")){require(owner.totalTicks()<startTick+60,"colossal game assembly did not form");return;}
                require(panel.getInt("segments")==300&&panel.getInt("volumeCells")==420&&panel.getInt("supportCells")==80&&panel.getList("coils",10).size()==4,"colossal assembly counts");
                colossalSinglePathInductance=panel.getDouble("inductance");
                colossalUnreinforcedResistance=panel.getList("coils",10).getCompound(3).getDouble("copperResistance");
                var bridge=pos.offset(2,80,0);
                require(level.isEmptyBlock(bridge)&&level.setBlock(bridge,LabRegistry.PARTS.get("module_core_straight").get().defaultBlockState(),3),"colossal second magnetic return path");
                var pack=LabRegistry.PARTS.get("uhv_core_pack").get();var windingPack=pos.offset(3,4,-1);
                require(level.isEmptyBlock(windingPack)&&level.setBlock(windingPack,pack.defaultBlockState().setValue(UhvCorePackBlock.FACING,net.minecraft.core.Direction.SOUTH),3),"colossal winding cross-section pack");
                modularId=id;startTick=owner.totalTicks();phase=195;return;
            }
            if(phase==195){
                if(owner.totalTicks()<=startTick)return;
                require(!grid.livePanel(modularId).getBoolean("formed"),"old magnetic footprint survived topology change");
                startTick=owner.totalTicks();phase=196;return;
            }
            if(phase==196){
                var pos=modularPos.offset(0,0,5);var id=grid.deviceAt(pos.asLong()).orElseThrow();var panel=grid.livePanel(id);
                if(!panel.getBoolean("formed")){require(owner.totalTicks()<startTick+60,"branched colossal game assembly did not form");return;}
                require(id.equals(modularId)&&panel.getInt("segments")==301&&panel.getInt("volumeCells")==422&&panel.getInt("magneticCycles")==2,"branched colossal assembly counts or identity");
                require(panel.getDouble("inductance")>colossalSinglePathInductance&&panel.getDouble("branchedReluctance")<300,"parallel magnetic return did not change the solver geometry");
                var reinforced=panel.getList("coils",10).getCompound(3);
                require(reinforced.getLong("windingPos")==pos.offset(3,4,0).asLong()&&colossalUnreinforcedResistance>0
                    &&Math.abs(reinforced.getDouble("copperResistance")/colossalUnreinforcedResistance-Math.sqrt(2))<1e-10,"winding reinforcement did not change the native copper resistance");
                var fp=PersistentGridFootprint.read(grid.deviceState(id));require(fp.verify(level)==PersistentGridFootprint.Status.COMPLETE,"branched colossal footprint");
                colossalBaselineDevices=grid.status().devices();colossalBaselineCables=grid.status().cables();
                colossalInitialCopper=panel.getDouble("copperLossJ");
                colossalInitialMagnetizing=panel.getDouble("magnetizingLossJ");
                colossalSource=pos.offset(-2,0,2);colossalLoadA=pos.offset(6,0,2);colossalLoadB=pos.offset(6,4,2);
                require(level.isEmptyBlock(colossalSource)&&level.setBlock(colossalSource,LabRegistry.SOURCE.get().defaultBlockState(),3),"colossal game source");
                for(var load:java.util.List.of(colossalLoadA,colossalLoadB))
                    require(level.isEmptyBlock(load)&&level.setBlock(load,LabRegistry.DEVICES.get(LabKind.RESISTOR_BENCH).get().defaultBlockState(),3),"colossal game load");
                startTick=owner.totalTicks();phase=192;return;
            }
            if(phase==192){
                var pos=modularPos.offset(0,0,5);
                if(java.util.List.of(colossalSource,colossalLoadA,colossalLoadB).stream().anyMatch(p->grid.deviceAt(p.asLong()).isEmpty())){
                    require(owner.totalTicks()<startTick+60,"colossal sandbox devices unavailable");return;
                }
                // Reuse the ordinary in-game test source and resistive load
                // settings of the existing industrial cascade fixture.
                for(int j=0;j<2;j++){
                    wireColossalFixture(level,colossalSource,pos.east(),j);
                    wireColossalFixture(level,pos.east(3),colossalLoadA,j);
                    wireColossalFixture(level,pos.offset(3,4,0),colossalLoadB,j);
                }
                for(var load:java.util.List.of(colossalLoadA,colossalLoadB))
                    require(NativeAuthorityRuntime.configureResistor(level,(IedDeviceBlockEntity)level.getBlockEntity(load),100),"colossal sandbox load settings");
                ((NativeProgrammableSourceEntity)level.getBlockEntity(colossalSource)).configure(new SourceSettings(true,0,24,60,0,.25,100));
                startTick=owner.totalTicks();phase=193;return;
            }
            if(phase==193){
                if(owner.totalTicks()<startTick+60)return;
                var pos=modularPos.offset(0,0,5);var id=grid.deviceAt(pos.asLong()).orElseThrow();
                var source=grid.deviceAt(colossalSource.asLong()).orElseThrow();
                var loadA=grid.deviceAt(colossalLoadA.asLong()).orElseThrow();
                var loadB=grid.deviceAt(colossalLoadB.asLong()).orElseThrow();
                double first=grid.deviceState(loadA).getCompound("IEDDevice").getDouble("dissipated");
                double second=grid.deviceState(loadB).getCompound("IEDDevice").getDouble("dissipated");
                var panel=grid.livePanel(id);
                if(first<=.001||second<=.001){
                    require(owner.totalTicks()<startTick+160,"colossal game secondaries did not both deliver energy: "+first+" / "+second);return;
                }
                double delivered=grid.observeSource(source).snapshot().orElseThrow().deliveredJoules();
                double copper=panel.getDouble("copperLossJ")-colossalInitialCopper;
                double magnetizing=panel.getDouble("magnetizingLossJ")-colossalInitialMagnetizing;
                require(panel.getBoolean("formed")&&!grid.suspended(source),"colossal game circuit lost authority");
                require(Double.isFinite(first)&&Double.isFinite(second)&&Double.isFinite(delivered)&&Double.isFinite(copper)&&delivered>0&&copper>=0,"invalid colossal game energy ledger");
                require(Double.isFinite(magnetizing)&&magnetizing>0&&panel.getDouble("temperature")>20,"colossal magnetic loss or thermal ledger absent");
                var winding=panel.getList("coils",10).getCompound(0);
                double coldResistance=winding.getDouble("coldCopperResistance"),hotResistance=winding.getDouble("copperResistance");
                require(coldResistance>0&&hotResistance>coldResistance,"colossal winding resistance did not respond to heat");
                require(first+second+copper+magnetizing<=delivered+Math.max(.02,Math.abs(delivered)*.03),"colossal sandbox energy budget exceeded");
                ((NativeProgrammableSourceEntity)level.getBlockEntity(colossalSource)).setEnabled(false);
                LogUtils.getLogger().info("IED_NATIVE_COLOSSAL_POWERED_PASS: ordinary game input, two independently connected secondary loads, measured energy and bounded accounting");
                LogUtils.getLogger().info("IED_NATIVE_WINDING_THERMAL_PASS: cold={} ohm, hot={} ohm, temperature={} C",coldResistance,hotResistance,panel.getDouble("temperature"));
                LogUtils.getLogger().info("IED_NATIVE_BRANCHED_CORE_PASS: parallel return changed inductance and supplied two secondary loads within the measured energy budget");
                startTick=owner.totalTicks();phase=194;return;
            }
            if(phase==194){
                if(owner.totalTicks()<startTick+20)return;
                for(var p:java.util.List.of(colossalLoadB,colossalLoadA,colossalSource))require(level.removeBlock(p,false),"colossal sandbox cleanup");
                require(grid.status().devices()==colossalBaselineDevices&&grid.status().cables()==colossalBaselineCables,"colossal sandbox orphan topology");
                var pos=modularPos.offset(0,0,5);var id=grid.deviceAt(pos.asLong()).orElseThrow();
                var fp=PersistentGridFootprint.read(grid.deviceState(id));
                var leaf=pos.offset(0,35,2);
                require(fp.contains(leaf.asLong())&&level.setBlock(leaf,level.getBlockState(leaf).setValue(UhvCorePackBlock.FACING,net.minecraft.core.Direction.WEST),18),"colossal support rotation without neighbor notification");
                require(fp.verify(level)==PersistentGridFootprint.Status.BROKEN,"colossal misaligned support not observed");
                modularId=id;startTick=owner.totalTicks();phase=166;return;
            }
            if(phase==166){
                if(owner.totalTicks()<=startTick)return;
                require(!grid.livePanel(modularId).getBoolean("formed"),"colossal stale structure survived validation");
                startTick=owner.totalTicks();phase=167;return;
            }
            if(phase==167){
                var pos=modularPos.offset(0,0,5);var id=grid.deviceAt(pos.asLong()).orElseThrow();var panel=grid.livePanel(id);
                if(!panel.getBoolean("formed")){require(owner.totalTicks()<startTick+60,"colossal game assembly did not reform");return;}
                require(id.equals(modularId)&&panel.getInt("volumeCells")==421&&panel.getInt("supportCells")==79&&panel.getInt("magneticCycles")==2,"colossal rebuild identity or support count");
                var pack=LabRegistry.PARTS.get("uhv_core_pack").get();
                for(int y=20;y<60;y++)for(int z=3;z<=17;z++){
                    var cell=pos.offset(1,y,z);
                    require(NativeLoadedWorld.loaded(level,cell)&&level.isEmptyBlock(cell)&&level.setBlock(cell,pack.defaultBlockState().setValue(UhvCorePackBlock.FACING,net.minecraft.core.Direction.NORTH),3),"extended game volume cell "+cell);
                }
                startTick=owner.totalTicks();phase=168;return;
            }
            if(phase==168){
                var pos=modularPos.offset(0,0,5);var id=grid.deviceAt(pos.asLong()).orElseThrow();var panel=grid.livePanel(id);
                if(!panel.getBoolean("formed")||panel.getInt("volumeCells")!=1021){require(owner.totalTicks()<startTick+100,"extended game volume formation");return;}
                require(panel.getInt("supportCells")==679&&panel.getInt("magneticCycles")==2,"extended volume counts");
                require(PersistentGridFootprint.read(grid.deviceState(id)).verify(level)==PersistentGridFootprint.Status.COMPLETE,"extended volume footprint");
                require(!grid.suspended(id),"extended volume numerical suspension");
                LogUtils.getLogger().info("IED_NATIVE_LARGE_CORE_BUDGET_PASS: 1021-cell placed game assembly, verified footprint and solver residency");
                require(level.removeBlock(pos,false),"colossal cleanup console");
                for(int y=20;y<60;y++)for(int z=3;z<=17;z++)require(level.removeBlock(pos.offset(1,y,z),false),"extended volume cleanup");
                require(level.removeBlock(pos.offset(2,80,0),false),"colossal return path cleanup");
                require(level.removeBlock(pos.offset(3,4,-1),false),"colossal winding reinforcement cleanup");
                for(int x=1;x<=3;x++)for(int y=-1;y<=147;y++)if(x!=2||y==-1||y==147)level.removeBlock(pos.offset(x,y,0),false);
                for(int y=20;y<60;y++){
                    for(int z=1;z<=2;z++)level.removeBlock(pos.offset(1,y,z),false);
                    level.removeBlock(pos.offset(0,y,2),false);
                }
                LogUtils.getLogger().info("IED_NATIVE_COLOSSAL_VOLUME_PASS: 420/422-cell game platform, four groups, winding resistance, powered test, invalidation and rebuild");
                phase=150;return;
            }
            if(phase==150){
                var pos=modularPos.offset(0,0,5);
                require(level.setBlock(pos,LabRegistry.EXPERIMENTAL_SUPERVISOR.get().defaultBlockState(),3),"experimental console placement");
                for(int x=1;x<=3;x++)for(int y=-1;y<=1;y++){
                    if(x==2&&y==0)continue;
                    var part=y==0?(x==1?LabRegistry.LINKED_PRIMARY.get():LabRegistry.LINKED_SECONDARY.get()):LabRegistry.PARTS.get("module_core_straight").get();
                    require(level.setBlock(pos.offset(x,y,0),part.defaultBlockState(),3),"short experimental loop");
                }
                startTick=owner.totalTicks();phase=151;return;
            }
            if(phase==151){
                if(owner.totalTicks()<startTick+10)return;
                var pos=modularPos.offset(0,0,5);var id=grid.deviceAt(pos.asLong()).orElseThrow();
                require(grid.livePanel(id).getBoolean("formed"),"legacy experimental console must accept valid ordinary loop");
                var panel=NativeAuthorityRuntime.livePanel(level,(IedDeviceBlockEntity)level.getBlockEntity(pos));
                require(panel.getBoolean("experimentalConsole")&&panel.getList("coils",10).size()==2,"ordinary two-winding legacy migration");
                for(int x=1;x<=3;x++)for(int y=-1;y<=1;y++)if(x!=2||y!=0)level.removeBlock(pos.offset(x,y,0),false);
                for(int x=1;x<=3;x++)for(int y=-1;y<=13;y++){
                    if(x==2&&y!=-1&&y!=13)continue;
                    var part=(x!=2&&(y==0||y==4))?(x==1?LabRegistry.LINKED_PRIMARY.get():LabRegistry.LINKED_SECONDARY.get()):LabRegistry.PARTS.get("module_core_straight").get();
                    require(level.isEmptyBlock(pos.offset(x,y,0))&&level.setBlock(pos.offset(x,y,0),part.defaultBlockState(),3),"experimental multi-winding loop");
                }
                startTick=owner.totalTicks();phase=152;return;
            }
            if(phase==152){
                var pos=modularPos.offset(0,0,5);var id=grid.deviceAt(pos.asLong()).orElseThrow();var panel=grid.livePanel(id);
                if(!panel.getBoolean("formed")){require(owner.totalTicks()<startTick+40,"experimental structure did not form");return;}
                require(panel.getInt("segments")==32&&panel.getList("coils",10).size()==4,"experimental group/cell count");
                require(PersistentGridFootprint.read(grid.deviceState(id)).verify(level)==PersistentGridFootprint.Status.COMPLETE,"experimental footprint");
                require(level.removeBlock(pos.offset(1,4,0),false),"experimental winding removal");
                require(!grid.livePanel(id).getBoolean("formed"),"experimental structure retained active topology");
                require(level.removeBlock(pos,false),"experimental console cleanup");
                for(int x=1;x<=3;x++)for(int y=-1;y<=13;y++)if(x!=2||y==-1||y==13)level.removeBlock(pos.offset(x,y,0),false);
                LogUtils.getLogger().info("IED_NATIVE_EXPERIMENTAL_SUPERVISOR_PASS: ordinary-loop admission, 32-cell four-group unpowered assembly, footprint and dismantle");
                independentCore=new NativeIndependentCoreFixture(level,pos,grid,owner.totalTicks());
                phase=210;return;
            }
            if(phase==210){
                if(!independentCore.step(level,owner))return;
                independentCore=null;coupledCore=new NativeCoupledCoreFixture(level,modularPos.offset(0,0,5),grid,owner.totalTicks());phase=211;return;
            }
            if(phase==211){
                if(!coupledCore.step(level,owner))return;
                coupledCore=null;highRangeSupervisor=new NativeHighRangeSupervisorFixture(level,modularPos.offset(0,25,5),grid,owner.totalTicks());phase=212;return;
            }
            if(phase==212){
                if(!highRangeSupervisor.step(level,owner))return;
                highRangeSupervisor=null;phase=170;return;
            }
            if(phase==170||phase==174){
                boolean heavy=phase==174;var pos=modularPos.offset(0,0,5);
                var block=heavy?LabRegistry.EHV_INDUSTRIAL_SUPERVISOR.get():LabRegistry.HV_INDUSTRIAL_SUPERVISOR.get();
                require(level.setBlock(pos,block.defaultBlockState(),3),"industrial supervisor placement");
                int top=heavy?7:3;
                for(int x=1;x<=3;x++)for(int y=-1;y<=top;y++){
                    if(x==2&&y!=-1&&y!=top)continue;
                    var part=(x!=2&&(y==0||heavy&&x==1&&y==4))?(x==1?LabRegistry.LINKED_PRIMARY.get():LabRegistry.LINKED_SECONDARY.get()):LabRegistry.PARTS.get("module_core_straight").get();
                    require(level.setBlock(pos.offset(x,y,0),part.defaultBlockState(),3),"industrial game loop");
                }
                startTick=owner.totalTicks();phase++;return;
            }
            if(phase==171||phase==175){
                if(owner.totalTicks()<startTick+10)return;
                boolean heavy=phase==175;var pos=modularPos.offset(0,0,5);var id=grid.deviceAt(pos.asLong()).orElseThrow();
                require(grid.livePanel(id).getBoolean("formed"),"valid magnetic assembly must not require extra packs");
                var panel=NativeAuthorityRuntime.livePanel(level,(IedDeviceBlockEntity)level.getBlockEntity(pos));
                require(panel.getDouble("insulationLimit")== (heavy?5e6:1.5e6),"legacy insulation default");
                var pack=LabRegistry.PARTS.get("uhv_core_pack").get();
                require(level.setBlock(pos.offset(2,-2,0),pack.defaultBlockState().setValue(UhvCorePackBlock.FACING,net.minecraft.core.Direction.UP),3),"industrial mounted pack");
                if(heavy)require(level.setBlock(pos.offset(2,-1,1),pack.defaultBlockState().setValue(UhvCorePackBlock.FACING,net.minecraft.core.Direction.NORTH),3),"heavy mounted pack");
                startTick=owner.totalTicks();phase++;return;
            }
            if(phase==172||phase==176){
                boolean heavy=phase==176;var pos=modularPos.offset(0,0,5);var id=grid.deviceAt(pos.asLong()).orElseThrow();
                if(!grid.livePanel(id).getBoolean("formed")){require(owner.totalTicks()<startTick+40,"industrial assembly did not form");return;}
                var panel=NativeAuthorityRuntime.livePanel(level,(IedDeviceBlockEntity)level.getBlockEntity(pos));
                require(panel.getString("assemblyFamily").equals(heavy?"HEAVY_INDUSTRIAL":"INDUSTRIAL"),"industrial family panel");
                require(panel.getInt("segments")== (heavy?20:12)&&panel.getList("coils",10).size()==(heavy?3:2),"industrial game layout");
                require(PersistentGridFootprint.read(grid.deviceState(id)).verify(level)==PersistentGridFootprint.Status.COMPLETE,"industrial footprint");
                var footprint=PersistentGridFootprint.read(grid.deviceState(id));
                require(level.removeBlock(pos.offset(2,-2,0),false),"industrial pack removal");
                require(footprint.verify(level)==PersistentGridFootprint.Status.BROKEN,"missing pack not detected by footprint");
                startTick=owner.totalTicks();phase++;return;
            }
            if(phase==173||phase==177){
                if(owner.totalTicks()<=startTick)return;
                boolean heavy=phase==177;var pos=modularPos.offset(0,0,5);var id=grid.deviceAt(pos.asLong()).orElseThrow();
                if(!grid.livePanel(id).getBoolean("formed")){require(owner.totalTicks()<startTick+40,"optional pack removal must allow reformation");return;}
                require(level.removeBlock(pos,false),"industrial console cleanup");
                if(heavy)level.removeBlock(pos.offset(2,-1,1),false);
                int top=heavy?7:3;for(int x=1;x<=3;x++)for(int y=-1;y<=top;y++)if(x!=2||y==-1||y==top)level.removeBlock(pos.offset(x,y,0),false);
                if(heavy){LogUtils.getLogger().info("IED_NATIVE_INDUSTRIAL_FAMILIES_PASS: universal formation and optional reinforcement removal for legacy HV and EHV");phase=178;}else phase=174;
                return;
            }
            if(phase==178){
                industrialChain=new NativeIndustrialGameChainFixture(modularPos.offset(0,20,5),grid);
                industrialChain.place(level,owner.totalTicks());phase=179;return;
            }
            if(phase==179){
                if(!industrialChain.step(level,owner))return;
                industrialChain=null;
                if(lotBOnly()){placeExperimentalRestart(level,modularPos.offset(0,0,5));startTick=owner.totalTicks();phase=156;return;}
                phase=43;return;
            }
            if(phase==43){
                // New functional game parts: verify native registration and
                // cabinet occupancy before entering the remaining smoke tests.
                var pos=modularPos.offset(0,0,5);
                var block=LabRegistry.CONVERTERS.get(ConverterKind.LAB_EXTENDED_RECTIFIER_SINGLE).get();
                var state=block.defaultBlockState().setValue(CabinetAssembly.LARGE,true);
                require(level.setBlock(pos,state,3),"extended lab cabinet placement");
                block.setPlacedBy(level,pos,state,null,new ItemStack(block));
                phase=44;return;
            }
            if(phase==44){
                var pos=modularPos.offset(0,0,5);
                var id=grid.deviceAt(pos.asLong()).orElseThrow();var panel=grid.livePanel(id);
                require(panel.getBoolean("extendedLab")&&!panel.getBoolean("enabled")&&panel.getInt("phases")==1,"extended game cabinet identity");
                require(CabinetAssembly.complete(level,pos,level.getBlockState(pos)),"extended game cabinet footprint");
                var facing=level.getBlockState(pos).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING);
                var pausePos=pos.relative(facing);var signalPos=pausePos.relative(facing);
                require(level.isEmptyBlock(pausePos)&&level.isEmptyBlock(signalPos),"pause fixture occupied");
                var pause=LabRegistry.PARTS.get("converter_pause_module").get();
                require(level.setBlock(pausePos,pause.defaultBlockState().setValue(IndustrialPartBlock.FACING,facing.getOpposite()),3),"pause module placement");
                var view=(IedDeviceBlockEntity)level.getBlockEntity(pos);
                var command=NativePanelDispatch.read(level,view);command.putBoolean("enabled",true);
                NativePanelDispatch.apply(level,view,command);
                require(grid.livePanel(id).getBoolean("enabled"),"pause target not enabled");
                require(grid.deviceAt(pausePos.asLong()).isEmpty(),"pause module created electrical device");
                require(level.setBlock(signalPos,net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(),3),"pause redstone signal");
                startTick=owner.totalTicks();phase=153;return;
            }
            if(phase==153){
                var pos=modularPos.offset(0,0,5);var id=grid.deviceAt(pos.asLong()).orElseThrow();
                if(grid.livePanel(id).getBoolean("enabled")){require(owner.totalTicks()<startTick+20,"redstone pause did not stop converter");return;}
                var facing=level.getBlockState(pos).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING);
                var pausePos=pos.relative(facing);var signalPos=pausePos.relative(facing);
                require(level.removeBlock(signalPos,false),"remove pause signal");
                startTick=owner.totalTicks();phase=154;return;
            }
            if(phase==154){
                if(owner.totalTicks()<startTick+15)return;
                var pos=modularPos.offset(0,0,5);var id=grid.deviceAt(pos.asLong()).orElseThrow();
                require(!grid.livePanel(id).getBoolean("enabled"),"pause module automatically restarted converter");
                var facing=level.getBlockState(pos).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING);
                require(level.removeBlock(pos.relative(facing),false),"pause cleanup");
                LogUtils.getLogger().info("IED_NATIVE_CONVERTER_PAUSE_PASS: redstone stopped loaded game converter, release did not restart, no added electrical device");
                require(level.removeBlock(pos,false),"extended game cabinet cleanup");
                require(grid.deviceSpec(id).isEmpty(),"extended game cabinet graph cleanup");
                var terminal=LabRegistry.GRID.get(GridKind.LAB_EXTENDED_TERMINAL).get();
                var junction=LabRegistry.GRID.get(GridKind.LAB_EXTENDED_JUNCTION).get();
                require(level.setBlock(pos,terminal.defaultBlockState(),3),"extended terminal placement");
                require(level.setBlock(pos.east(),junction.defaultBlockState(),3),"extended junction placement");
                phase=45;return;
            }
            if(phase==45){
                var pos=modularPos.offset(0,0,5);
                var one=grid.deviceAt(pos.asLong()).orElseThrow();var two=grid.deviceAt(pos.east().asLong()).orElseThrow();
                require(grid.deviceSpec(one).orElseThrow().type().equals("grid:LAB_EXTENDED_TERMINAL"),"extended terminal identity");
                require(grid.deviceSpec(two).orElseThrow().type().equals("grid:LAB_EXTENDED_JUNCTION"),"extended junction identity");
                require(NativeCablePlacement.select(level,new CableSavedState.Endpoint(pos,1)).device().equals(one),"extended terminal port identity");
                require(NativeCablePlacement.select(level,new CableSavedState.Endpoint(pos.east(),3)).device().equals(two),"extended junction port identity");
                require(level.removeBlock(pos,false)&&level.removeBlock(pos.east(),false),"extended distribution cleanup");
                require(grid.deviceSpec(one).isEmpty()&&grid.deviceSpec(two).isEmpty(),"extended distribution graph cleanup");
                LogUtils.getLogger().info("IED_NATIVE_EXTENDED_LAB_PASS: game cabinet lifecycle and distribution terminal identities");
                phase=146;return;
            }
            if(phase==146){
                // Physical access modules must not become electrical devices.
                var base=modularPos.offset(0,0,5);
                for(var facing:net.minecraft.core.Direction.Plane.HORIZONTAL){
                    for(String part:new String[]{"uhv_access_ladder","uhv_guarded_catwalk"}){
                        var block=LabRegistry.PARTS.get(part).get();
                        var state=block.defaultBlockState().setValue(IndustrialPartBlock.FACING,facing);
                        require(level.isEmptyBlock(base)&&level.setBlock(base,state,3),"access placement "+part);
                        require(level.getBlockState(base).is(net.minecraft.tags.BlockTags.CLIMBABLE)==part.equals("uhv_access_ladder"),"access climb tag "+part);
                        require(!state.getCollisionShape(level,base).isEmpty(),"access collision "+part);
                        require(grid.deviceAt(base.asLong()).isEmpty(),"access created electrical device");
                        var bounds=state.getCollisionShape(level,base).bounds();
                        require(bounds.minY==0&&bounds.maxY==1,"access full height "+part);
                        require(level.removeBlock(base,false),"access cleanup "+part);
                    }
                }
                LogUtils.getLogger().info("IED_NATIVE_SERVICE_ACCESS_PASS: ladder tag, guarded catwalk, four orientations, collisions and no electrical devices");
                if(!net.minecraftforge.fml.ModList.get().isLoaded("create")){
                    require(!"1".equals(System.getenv("IED_REQUIRE_CREATE")),"Create required by integration fixture");
                    phase=47;return;
                }
                phase=147;return;
            }
            if(phase==147){
                // Keep the motor inside the spawn chunk in this playerless test.
                // The electrical end extends west into a separately ticketed chunk.
                createBase=a.above(12);
                // Vanilla stops ticking block entities after 300 ticks with
                // no players or forced chunks. Region tickets alone do not
                // reset that idle timer in this disposable Forge world.
                var tickingChunk=new net.minecraft.world.level.ChunkPos(createBase);
                require(level.setChunkForced(tickingChunk.x,tickingChunk.z,true),"Create fixture spawn chunk was already forced");
                createTickChunk=tickingChunk;
                for(int x=-8;x<=4;x++)for(int z=-2;z<=5;z++)createFixtureChunks.add(new net.minecraft.world.level.ChunkPos(createBase.offset(x,0,z)));
                for(var chunk:createFixtureChunks)level.getChunkSource().addRegionTicket(FIXTURE_TICKET,chunk,2,chunk);
                startTick=owner.totalTicks();phase=190;return;
            }
            if(phase==190){
                if(owner.totalTicks()<startTick+10)return;
                for(int i=1;i<=4;i++)require(NativeLoadedWorld.loaded(level,createBase.east(i))&&level.isEmptyBlock(createBase.east(i)),"Create integration fixture occupied");
                var motor=createBase.east(4);
                require(level.setBlock(motor,io.github.jvfl2006.industrialelectrodynamics.compat.NativeCreateShaftFixture.motor(level,motor),3),"Create motor placement");
                startTick=owner.totalTicks();phase=191;return;
            }
            if(phase==191){
                var motor=createBase.east(4);
                var speed=io.github.jvfl2006.industrialelectrodynamics.compat.CreateMechanicalCompat.speedAt(level,motor,net.minecraft.core.Direction.WEST);
                if(speed==null||Math.abs(speed)<.1){
                    require(owner.totalTicks()<startTick+100,"isolated Create motor did not rotate: "+io.github.jvfl2006.industrialelectrodynamics.compat.NativeCreateShaftFixture.diagnostics(level,motor));
                    return;
                }
                var shaft=MechanicalRegistry.SHAFT.get();
                var port=MechanicalRegistry.CREATE_PORT.get();
                var property=net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;
                require(level.setBlock(createBase.east(),shaft.defaultBlockState().setValue(property,net.minecraft.core.Direction.EAST),3),"native shaft placement");
                require(level.setBlock(createBase.east(2),port.defaultBlockState().setValue(property,net.minecraft.core.Direction.EAST),3),"Create adapter placement");
                require(level.setBlock(createBase.east(3),io.github.jvfl2006.industrialelectrodynamics.compat.NativeCreateShaftFixture.shaft(level,createBase.east(3)),3),"Create shaft placement");
                startTick=owner.totalTicks();phase=148;return;
            }
            if(phase==148){
                var base=createBase;
                var link=io.github.jvfl2006.industrialelectrodynamics.mechanics.NativeMechanicalTransmission.resolve(level,base,net.minecraft.core.Direction.EAST);
                require(link!=null,"native shaft did not resolve real Create port");
                var drive=link.drive();
                if(Math.abs(drive.rpm())<.1){
                    if(owner.totalTicks()>=startTick+140){
                        var compat=io.github.jvfl2006.industrialelectrodynamics.compat.CreateMechanicalCompat.speedAt(level,base.east(3),net.minecraft.core.Direction.WEST);
                        var motor=io.github.jvfl2006.industrialelectrodynamics.compat.NativeCreateShaftFixture.diagnostics(level,base.east(4));
                        var portSpeed=io.github.jvfl2006.industrialelectrodynamics.compat.CreateMechanicalCompat.speedAt(level,base.east(2),net.minecraft.core.Direction.EAST);
                        throw new IllegalStateException("Create motor did not propagate rotation: motor="+motor+" shaft="+compat+" port="+portSpeed+" native="+drive.rpm());
                    }
                    return;
                }
                var observed=io.github.jvfl2006.industrialelectrodynamics.compat.CreateMechanicalCompat.speedAt(level,base.east(3),net.minecraft.core.Direction.WEST);
                require(observed!=null&&Math.abs(drive.rpm()-observed)<.01,"actual Create shaft speed differs from adapter");
                require(Double.isFinite(drive.torqueLimitNm())&&drive.torqueLimitNm()>=0,"invalid game mechanical budget");
                link.draw(0,drive.rpm());
                var nativeShaft=(io.github.jvfl2006.industrialelectrodynamics.mechanics.MechanicalMachineEntity)level.getBlockEntity(base.east());
                require(nativeShaft!=null&&Math.abs(nativeShaft.speed()-drive.rpm())<.01,"native shaft telemetry missing");
                createChain=new NativeCreateGameChainFixture(base,grid);
                createChain.place(level,owner.totalTicks());phase=155;return;
            }
            if(phase==155){
                if(!createChain.step(level,owner))return;
                createChain=null;
                io.github.jvfl2006.industrialelectrodynamics.compat.NativeCreateShaftFixture.configureSpeed(level,createBase.east(4),128);
                createAcChain=new NativeCreateAcChainFixture(level,createBase,grid,owner.totalTicks());
                phase=197;return;
            }
            if(phase==197){
                if(!createAcChain.step(level,owner))return;
                createAcChain=new NativeCreateAcChainFixture(level,createBase,grid,owner.totalTicks(),true);
                phase=213;return;
            }
            if(phase==213){
                if(!createAcChain.step(level,owner))return;
                createAcChain=null;
                createThreePhase=new NativeCreateThreePhaseFixture(level,createBase,grid,owner.totalTicks(),true);
                phase=202;return;
            }
            if(phase==202){
                if(!createThreePhase.step(level,owner))return;
                createThreePhase=new NativeCreateThreePhaseFixture(level,createBase,grid,owner.totalTicks(),false);
                phase=203;return;
            }
            if(phase==203){
                if(!createThreePhase.step(level,owner))return;
                createThreePhase=null;
                hvdcPairFixture=new NativeHvdcPairFixture(level,createBase.above(18),grid,owner.totalTicks());
                phase=214;return;
            }
            if(phase==214){
                if(!hvdcPairFixture.step(level,owner))return;
                hvdcPairFixture=null;
                var base=createBase;
                require(level.removeBlock(base.east(4),false),"Create motor removal");
                startTick=owner.totalTicks();phase=149;return;
            }
            if(phase==149){
                var base=createBase;
                var link=io.github.jvfl2006.industrialelectrodynamics.mechanics.NativeMechanicalTransmission.resolve(level,base,net.minecraft.core.Direction.EAST);
                require(link!=null,"native shaft link lost before source removal check");
                if(Math.abs(link.drive().rpm())>.01){
                    require(owner.totalTicks()<startTick+140,"Create port retained ghost rotation");return;
                }
                for(int i=3;i>=1;i--)require(level.removeBlock(base.east(i),false),"Create integration cleanup");
                releaseCreateFixture(level);
                LogUtils.getLogger().info("IED_NATIVE_CREATE_SHAFT_PASS: real Create motor, shaft, IED adapter and native shaft telemetry; source removal stopped rotation");
                longLine=new NativeLongLineFixture(level,createBase.above(18),grid,owner.totalTicks());
                phase=198;return;
            }
            if(phase==198){
                if(!longLine.step(level,owner))return;
                longLine=null;
                dividerFixture=new NativeUhvDividerFixture(level,createBase.above(18),grid,owner.totalTicks(),false);
                phase=199;return;
            }
            if(phase==199){
                if(!dividerFixture.step(level,owner))return;
                dividerFixture=new NativeUhvDividerFixture(level,createBase.above(18),grid,owner.totalTicks(),true);
                phase=204;return;
            }
            if(phase==204){
                if(!dividerFixture.step(level,owner))return;
                dividerFixture=null;
                twelvePulseFixture=new NativeTwelvePulseFixture(level,createBase.above(18),grid,owner.totalTicks());
                phase=200;return;
            }
            if(phase==200){
                if(!twelvePulseFixture.step(level,owner))return;
                twelvePulseFixture=null;
                disconnectorFixture=new NativeUhvDisconnectorFixture(level,createBase.above(18),grid,owner.totalTicks());
                phase=201;return;
            }
            if(phase==201){
                if(!disconnectorFixture.step(level,owner))return;
                disconnectorFixture=null;
                phase=47;return;
            }
            if(phase==47){
                // Separate from the spawn region; the loop straddles two
                // genuinely unloadable chunks. All components are unpowered.
                remoteSupervisor=new BlockPos(((a.getX()>>4)+32)*16+13,a.getY(),((a.getZ()>>4)+32)*16+8);
                supervisorChunk=new net.minecraft.world.level.ChunkPos(remoteSupervisor);
                supervisorFarChunk=new net.minecraft.world.level.ChunkPos(remoteSupervisor.offset(3,0,0));
                require(!supervisorChunk.equals(supervisorFarChunk),"remote supervisor did not straddle a chunk border");
                level.getChunkSource().addRegionTicket(FIXTURE_TICKET,supervisorChunk,0,supervisorChunk);
                level.getChunkSource().addRegionTicket(FIXTURE_TICKET,supervisorFarChunk,0,supervisorFarChunk);
                level.getChunk(remoteSupervisor);level.getChunk(remoteSupervisor.offset(3,0,0));
                require(level.isEmptyBlock(remoteSupervisor),"remote supervisor position unavailable");
                require(level.setBlock(remoteSupervisor,LabRegistry.UHV_SUPERVISOR.get().defaultBlockState(),3),"remote supervisor placement");
                for(int x=1;x<=3;x++)for(int y=-1;y<=1;y++){
                    if(x==2&&y==0)continue;
                    var q=remoteSupervisor.offset(x,y,0);
                    require(level.isEmptyBlock(q),"remote loop cell occupied");
                    var part=y==0?(x==1?LabRegistry.LINKED_PRIMARY.get():LabRegistry.LINKED_SECONDARY.get()):LabRegistry.PARTS.get("module_core_straight").get();
                    require(level.setBlock(q,part.defaultBlockState(),3),"remote loop placement");
                }
                startTick=owner.totalTicks();phase=48;return;
            }
            if(phase==48){
                var found=grid.deviceAt(remoteSupervisor.asLong());
                if(found.isEmpty()||!grid.livePanel(found.get()).getBoolean("formed")){
                    require(owner.totalTicks()<startTick+40,"remote loop failed to form");return;
                }
                remoteSupervisorId=found.get();
                require(PersistentGridFootprint.read(grid.deviceState(remoteSupervisorId)).verify(level)==PersistentGridFootprint.Status.COMPLETE,"remote formed footprint");
                level.getChunkSource().removeRegionTicket(FIXTURE_TICKET,supervisorFarChunk,0,supervisorFarChunk);
                phase=49;return;
            }
            if(phase==49){
                var far=remoteSupervisor.offset(3,0,0);
                if(NativeLoadedWorld.loaded(level,far))return;
                require(NativeLoadedWorld.loaded(level,remoteSupervisor),"near supervisor chunk unloaded");
                require(grid.deviceAt(remoteSupervisor.asLong()).orElseThrow().equals(remoteSupervisorId),"remote supervisor identity changed");
                require(grid.livePanel(remoteSupervisorId).getBoolean("formed"),"chunk unload disassembled remote supervisor");
                require(PersistentGridFootprint.read(grid.deviceState(remoteSupervisorId)).verify(level)==PersistentGridFootprint.Status.UNLOADED,"remote footprint not marked unloaded");
                require(!NativeLoadedWorld.loaded(level,far),"remote structure observation loaded distant chunk");
                level.getChunkSource().addRegionTicket(FIXTURE_TICKET,supervisorFarChunk,0,supervisorFarChunk);
                level.getChunk(far);phase=50;return;
            }
            if(phase==50){
                var far=remoteSupervisor.offset(3,0,0);
                require(grid.deviceAt(remoteSupervisor.asLong()).orElseThrow().equals(remoteSupervisorId),"reloaded supervisor identity changed");
                require(grid.livePanel(remoteSupervisorId).getBoolean("formed"),"reloaded remote supervisor disassembled");
                require(PersistentGridFootprint.read(grid.deviceState(remoteSupervisorId)).verify(level)==PersistentGridFootprint.Status.COMPLETE,"remote supervisor footprint not restored");
                require(level.removeBlock(far,false),"remote winding removal");
                require(!grid.livePanel(remoteSupervisorId).getBoolean("formed"),"remote winding left formed structure");
                require(level.removeBlock(remoteSupervisor,false),"remote supervisor cleanup");
                for(int x=1;x<=3;x++)for(int y=-1;y<=1;y++)if(x!=2||y!=0)level.removeBlock(remoteSupervisor.offset(x,y,0),false);
                level.getChunkSource().removeRegionTicket(FIXTURE_TICKET,supervisorChunk,0,supervisorChunk);
                level.getChunkSource().removeRegionTicket(FIXTURE_TICKET,supervisorFarChunk,0,supervisorFarChunk);
                LogUtils.getLogger().info("IED_NATIVE_SUPERVISOR_CHUNK_PASS: real remote chunk unload, preserved identity, reattachment and unpowered teardown");
                phase=20;return;
            }
            if(phase==20){
                var pos=modularPos.offset(0,0,5);var block=LabRegistry.DEVICES.get(LabKind.LEAD_COMMERCIAL).get();
                var state=block.defaultBlockState().setValue(LargeEquipmentAssembly.LARGE,true);
                require(level.setBlock(pos,state,3),"native lead enclosure placement");
                block.setPlacedBy(level,pos,state,null,new ItemStack(block));phase=21;return;
            }
            if(phase==21){
                var pos=modularPos.offset(0,0,5);var id=grid.deviceAt(pos.asLong()).orElseThrow();
                require(level.getBlockEntity(pos) instanceof NativeLabDeviceEntity,"battery legacy view");
                var view=(IedDeviceBlockEntity)level.getBlockEntity(pos);
                var actor=net.minecraftforge.common.util.FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(UUID.fromString("0ac17ee0-2e45-41f2-9000-000000000b21"),"IED_Battery_CI"));
                actor.getInventory().clearContent();actor.getAbilities().mayBuild=true;
                actor.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
                require(!actor.isCreative()&&!actor.isSpectator(),"battery survival fixture actor");
                var box=io.github.jvfl2006.industrialelectrodynamics.battery.LeadAcidDesign.Case.COMMERCIAL;
                var design=new io.github.jvfl2006.industrialelectrodynamics.battery.LeadAcidDesign(6,1,5,12,15,3,2,80,true);
                var layout=io.github.jvfl2006.industrialelectrodynamics.battery.LeadAcidLayout.auto(design,box,50);
                var need=io.github.jvfl2006.industrialelectrodynamics.battery.LeadAcidMaterial.requirements(layout,box);
                var config=LeadAcidNbt.write(layout);config.put(NativePanelStamp.KEY,NativePanelDispatch.read(level,view).getCompound(NativePanelStamp.KEY));
                boolean rejected=false;try{NativePanelDispatch.apply(level,view,config,null);}catch(IllegalArgumentException ex){rejected=true;}require(rejected,"battery accepted missing actor");
                rejected=false;try{NativePanelDispatch.apply(level,view,config,actor);}catch(IllegalArgumentException ex){rejected=true;}require(rejected&&!grid.livePanel(id).getBoolean("configured"),"battery assembled without materials");
                config.putBoolean("saveDraft",true);NativePanelDispatch.apply(level,view,config,actor);
                require(!grid.livePanel(id).getBoolean("configured"),"battery draft assembled prematurely");
                for(var m:io.github.jvfl2006.industrialelectrodynamics.battery.LeadAcidMaterial.values()){
                    int i=m.ordinal();require(need[i]<64,"battery fixture stock too large");
                    actor.getInventory().setItem(i,new ItemStack(LabRegistry.LEAD_MATERIALS.get(m).get(),need[i]+1));
                }
                var deposit=NativePanelDispatch.read(level,view);deposit.putBoolean("deposit",true);
                NativePanelDispatch.apply(level,view,deposit,actor);
                var stock=grid.livePanel(id).getIntArray("stock");
                for(int i=0;i<need.length;i++)require(stock[i]==need[i]+1&&actor.getInventory().getItem(i).isEmpty(),"battery deposit conservation");
                config.remove("saveDraft");NativePanelDispatch.apply(level,view,config,actor);
                require(grid.livePanel(id).getBoolean("configured"),"battery assembly failed");
                for(int n:grid.livePanel(id).getIntArray("stock"))require(n==1,"battery consumption conservation");
                var withdraw=NativePanelDispatch.read(level,view);withdraw.putBoolean("withdraw",true);
                NativePanelDispatch.apply(level,view,withdraw,actor);
                for(int n:grid.livePanel(id).getIntArray("stock"))require(n==0,"battery withdrawal stock");
                for(var m:io.github.jvfl2006.industrialelectrodynamics.battery.LeadAcidMaterial.values()){
                    int count=actor.getInventory().items.stream().filter(stack->stack.is(LabRegistry.LEAD_MATERIALS.get(m).get())).mapToInt(ItemStack::getCount).sum();
                    require(count==1,"battery withdrawal conservation");
                }
                actor.getInventory().clearContent();phase=22;return;
            }
            if(phase==22){
                var pos=modularPos.offset(0,0,5);var id=grid.deviceAt(pos.asLong()).orElseThrow();
                var state=level.getBlockState(pos);var layout=LargeEquipmentAssembly.layout(state);
                var section=layout.cell(pos,LargeEquipmentAssembly.facing(state),1);var part=level.getBlockState(section);
                require(state.getValue(BatteryVisualProperties.SEALED)&&state.getValue(BatteryVisualProperties.REVERSED),"battery master projection");
                require(part.getValue(BatteryVisualProperties.SEALED)&&part.getValue(BatteryVisualProperties.REVERSED),"battery section projection");
                require(PersistentGridFootprint.read(grid.deviceState(id)).verify(level)==PersistentGridFootprint.Status.COMPLETE,"battery footprint");
                require(level.removeBlock(section,false)&&grid.deviceAt(pos.asLong()).isEmpty(),"battery section removal failed");
                LogUtils.getLogger().info("IED_NATIVE_BATTERY_PASS: survival actor authorization, stock conservation, draft, assembly, reversed enclosure projection and removal");
                phase=1;return;
            }
            if(phase==1){
                require(grid.status().devices()==9&&grid.status().residentViews()==9,"queued devices not admitted");
                for(var pos:java.util.List.of(chargerPos,transformerPos,phasePos,protectionPos,converterPos)){
                    var view=(IedDeviceBlockEntity)level.getBlockEntity(pos);var id=grid.deviceAt(pos.asLong()).orElseThrow();var config=NativePanelDispatch.read(level,view);
                    String key,section;double value;
                    if(pos.equals(chargerPos)){require(view instanceof NativeLeadChargerEntity&&level.getBlockState(pos).getBlock() instanceof NativeLeadChargerBlock,"charger still uses legacy inheritance");key="amps";section="IEDLeadCharger";value=15;}
                    else if(pos.equals(transformerPos)){require(view instanceof NativeTransformerEntity,"transformer still uses legacy inheritance");key="p";section="IEDTransformer";value=150;}
                    else if(pos.equals(phasePos)){require(view instanceof NativeCabinetEntity,"phase legacy view");key="volts";section="IEDPhase";value=36;}
                    else if(pos.equals(converterPos)){require(view instanceof NativeCabinetEntity,"inverter legacy view");key="volts";section="IEDConverter";value=48;}
                    else {require(view instanceof NativeCabinetEntity,"protection legacy view");key="amps";section="IEDProtection";value=20;}
                    config.putDouble(key,value);NativePanelDispatch.apply(level,view,config);
                    require(grid.livePanel(id).getDouble(key)==value,"native family panel readback "+section);
                    require(view.saveWithoutMetadata().getCompound(section).getDouble(key)==value,"native family NBT projection "+section);
                    require(level.removeBlock(pos,false)&&grid.deviceAt(pos.asLong()).isEmpty(),"native family removal "+section);
                }
                LogUtils.getLogger().info("IED_NATIVE_FAMILY_CONTROL_PASS: actual charger, transformer, phase source and protection panel commands and projections");
                var switchView=(IedDeviceBlockEntity)level.getBlockEntity(switchPos);
                var switchId=grid.deviceAt(switchPos.asLong()).orElseThrow();
                var control=NativePanelDispatch.read(level,switchView);
                require(control.getString("device").equals("hv_breaker"),"native breaker panel type");
                control.putBoolean("closed",true);control.putBoolean("reset",false);control.putDouble("limit",400);
                NativePanelDispatch.apply(level,switchView,control);
                require(grid.livePanel(switchId).getBoolean("requested")&&grid.livePanel(switchId).getDouble("limit")==400,"native breaker panel command not applied");
                require(switchView.saveWithoutMetadata().getCompound("IEDGrid").getDouble("limit")==400,"native breaker projection stale");
                require(switchView instanceof NativeGridEntity,"grid still uses legacy inheritance");((NativeGridEntity)switchView).toggle();
                require(!grid.livePanel(switchId).getBoolean("requested"),"native breaker direct toggle not applied");
                require(level.removeBlock(switchPos,false)&&grid.deviceAt(switchPos.asLong()).isEmpty(),"native breaker removal failed");
                LogUtils.getLogger().info("IED_NATIVE_SWITCH_CONTROL_PASS: actual placed breaker, stamped panel command, checkpoint projection and direct toggle");
                sourceId=grid.deviceAt(a.asLong()).orElseThrow();oldLoad=grid.deviceAt(b.asLong()).orElseThrow();
                var sourceView=(IedDeviceBlockEntity)level.getBlockEntity(a);
                require(sourceView.nativeDeviceType().equals("source")&&sourceId.equals(sourceView.nativeDeviceToken()),"source contract identity");
                require(sourceView.captureNativeInitialState().contains("IEDSource",10),"source family codec missing");
                var largeId=grid.deviceAt(large.asLong()).orElseThrow();
                var fp=PersistentGridFootprint.read(grid.deviceState(largeId));
                require(fp.verify(level)==PersistentGridFootprint.Status.COMPLETE,"large resistor footprint incomplete");
                var layout=LargeEquipmentAssembly.layout(level.getBlockState(large));
                var section=layout.cell(large,LargeEquipmentAssembly.facing(level.getBlockState(large)),1);
                var sectionState=level.getBlockState(section);
                require(sectionState.getBlock() instanceof IedLargeEquipmentSection,"native section base not registered");
                var provider=(IedTerminalProvider)sectionState.getBlock();
                int terminal=-1;for(int i=0;i<provider.terminalCount();i++)if(provider.nativeTerminal(sectionState,i)!=null){terminal=i;break;}
                require(terminal>=0,"industrial resistor section terminal absent");
                var remote=NativeCablePlacement.select(level,new CableSavedState.Endpoint(section,terminal));
                var canonical=NativeCablePlacement.select(level,new CableSavedState.Endpoint(large,terminal));
                require(remote.equals(canonical)&&remote.device().equals(largeId),"section selection did not resolve to canonical owner");
                var materialForSection=NativeCableMaterial.of(io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile.IED_COPPER_16_INSULATED);
                var sourceTerminal=NativeCablePlacement.select(level,new CableSavedState.Endpoint(a,0));
                var sectionCable=NativeCablePlacement.prepare(level,sourceTerminal,remote,materialForSection,-1);
                require(NativeAuthorityRuntime.installNativeCable(level,sectionCable),"section cable installation");
                require(grid.status().cables()==1,"section cable graph absent");
                require(level.removeBlock(section,false),"large resistor section removal failed");
                require(grid.status().cables()==0&&owner.retiredCable(sectionCable.id()),"section removal did not retire cable");
                require(grid.deviceAt(large.asLong()).isEmpty()&&grid.status().devices()==2,"multiblock removal left graph device");
                require(owner.retiredMasters().isEmpty(),"loaded multiblock should not create remote retirement marker");
                require(level.getBlockState(a).getBlock() instanceof NativeProgrammableSourceBlock&&level.getBlockEntity(a) instanceof NativeProgrammableSourceEntity,"fresh source still using transitional superclass");
                var source=(NativeProgrammableSourceEntity)level.getBlockEntity(a);source.configure(new SourceSettings(true,24,0,0,0,.25,100));
                require(level.getBlockEntity(b) instanceof NativeLabDeviceEntity&&level.getBlockState(b).getBlock() instanceof NativeLabDeviceBlock,"native resistor still uses legacy inheritance");
                ((NativeLabDeviceEntity)level.getBlockEntity(b)).configure(0,10);
                require(source.saveWithoutMetadata().getCompound("IEDSource").getDouble("DC")==24,"fresh source projection stale");
                var material=NativeCableMaterial.of(io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile.IED_COPPER_16_INSULATED);
                var spool=LabRegistry.GRID_ITEMS.get(material.profile().id).get();
                require(spool instanceof NativeIndustrialCableItem,"registered spool still legacy");
                for(var legacy:io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile.values())if(legacy.legacy())
                    require(LabRegistry.GRID_ITEMS.get(legacy.id).get() instanceof NativeIndustrialCableItem,"legacy spool still requires PG");
                var actor=net.minecraftforge.common.util.FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(UUID.fromString("0ac17ee0-2e45-41f2-9000-000000000c01"),"IED_Cable_CI"));
                actor.getInventory().clearContent();actor.getAbilities().mayBuild=true;
                require(!actor.isCreative()&&!actor.isSpectator(),"cable survival actor");
                actor.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(spool,64));
                var stack=actor.getMainHandItem();
                int consumed=0;
                for(int i=0;i<2;i++){
                    for(var pos:java.util.List.of(a,b)){
                        var state=level.getBlockState(pos);var hitTerminal=((IedTerminalProvider)state.getBlock()).nativeTerminal(state,i);
                        var point=hitTerminal.getOrigin().add(pos.getX(),pos.getY(),pos.getZ());
                        actor.setPos(point.x,point.y,point.z+1);
                        var context=new net.minecraft.world.item.context.UseOnContext(actor,net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(point,net.minecraft.core.Direction.UP,pos,false));
                        actor.setShiftKeyDown(i==1&&pos.equals(b));
                        require(spool.onItemUseFirst(stack,context).consumesAction(),"native spool use");
                        actor.setShiftKeyDown(false);
                        require((stack.getTagElement(NativeCablePlacement.KEY)!=null)==pos.equals(a),"native spool selection state");
                    }
                }
                for(var id:grid.physicalCableIds())consumed+=grid.cableView(id).orElseThrow().installation().count();
                require(grid.physicalCableIds().stream().anyMatch(id->grid.cableView(id).orElseThrow().visual().routed()),"native routed spool did not create route");
                LogUtils.getLogger().info("IED_NATIVE_ROUTED_PLACEMENT_PASS: actual routed spool placement");
                require(actor.getInventory().countItem(spool)==64-consumed,"native spool material conservation");
                actor.getInventory().clearContent();
                LogUtils.getLogger().info("IED_NATIVE_SPOOL_PASS: original registered spool, actual two-click survival placement and inventory consumption");
                startTick=owner.totalTicks();phase=2;return;
            }
            if(phase==2&&owner.totalTicks()>=startTick+5){
                require(grid.observeSource(sourceId).snapshot().orElseThrow().deliveredJoules()>0,"fresh source energy not delivered");
                require(level.getBlockEntity(a) instanceof NativeProgrammableSourceEntity,"fresh source view replaced by legacy implementation");
                require(((NativeProgrammableSourceEntity)level.getBlockEntity(a)).report().getString().contains("24.000 V"),"native source report stale");
                // Recolor and cut through a real registered native entity and
                // survival actor. Exact one-time drop accounting is covered by
                // the pure CableCut and NativeCableViewOwner tests as well.
                var id=grid.physicalCableIds().get(0);var entity=(NativeHangingCableEntity)level.getEntity(id);
                var actor=net.minecraftforge.common.util.FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(UUID.fromString("0ac17ee0-2e45-41f2-9000-000000000c01"),"IED_Cable_CI"));
                actor.setPos(entity.getX(),entity.getY(),entity.getZ()+1);actor.getAbilities().mayBuild=true;
                actor.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.RED_DYE));
                require(entity.interact(actor,net.minecraft.world.InteractionHand.MAIN_HAND).consumesAction(),"native dye interaction");
                require(grid.cableView(id).orElseThrow().installation().color()!=0x413c31,"native dye did not change authoritative color");
                actor.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(net.minecraft.world.item.Items.SHEARS));
                require(entity.interact(actor,net.minecraft.world.InteractionHand.MAIN_HAND).consumesAction(),"native cut interaction");
                require(owner.retiredCable(id)&&grid.cableSpec(id).isEmpty()&&entity.isRemoved(),"native cut did not retire edge");
                require(!entity.interact(actor,net.minecraft.world.InteractionHand.MAIN_HAND).consumesAction(),"duplicate cut accepted");
                actor.getInventory().clearContent();
                LogUtils.getLogger().info("IED_NATIVE_CUT_DYE_PASS: actual entity dye, cut and no repeated retirement");
                require(level.removeBlock(b,false)&&grid.status().devices()==1&&grid.status().cables()==0,"fresh connected removal failed");
                require(level.setBlock(b,LabRegistry.DEVICES.get(LabKind.RESISTOR_BENCH).get().defaultBlockState(),3),"fresh replacement placement failed");
                phase=3;return;
            }
            if(phase==3){
                require(grid.status().devices()==2&&grid.status().residentViews()==2&&grid.status().cables()==0,"fresh replacement topology invalid");
                var material=NativeCableMaterial.of(io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile.IED_COPPER_16_INSULATED);
                var spool=LabRegistry.GRID_ITEMS.get(material.profile().id).get();
                var actor=net.minecraftforge.common.util.FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(UUID.fromString("0ac17ee0-2e45-41f2-9000-000000000c01"),"IED_Cable_CI"));
                actor.getInventory().clearContent();actor.getAbilities().mayBuild=true;
                actor.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(spool,64));
                var stack=actor.getMainHandItem();var sourceState=level.getBlockState(a);
                var start=((IedTerminalProvider)sourceState.getBlock()).nativeTerminal(sourceState,0).getOrigin().add(a.getX(),a.getY(),a.getZ());
                actor.setPos(start.x,start.y,start.z+1);
                var context=new net.minecraft.world.item.context.UseOnContext(actor,net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(start,net.minecraft.core.Direction.UP,a,false));
                require(spool.onItemUseFirst(stack,context).consumesAction(),"open stub origin selection");
                var support=a.offset(0,-1,2);require(level.isEmptyBlock(support),"open route fixture support occupied");
                require(level.setBlock(support,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),3),"open route fixture support placement");
                var hit=support.getCenter().add(0,.5,0);
                actor.setPos(hit.x,hit.y,hit.z+1);actor.setShiftKeyDown(true);
                var click=new net.minecraft.world.item.context.UseOnContext(actor,net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(hit,net.minecraft.core.Direction.UP,support,false));
                require(spool.onItemUseFirst(stack,click).consumesAction(),"open route shift waypoint placement");actor.setShiftKeyDown(false);
                require(grid.status().cables()==1&&stack.getTagElement(NativeCablePlacement.KEY)==null,"open placement did not commit");
                var stubId=grid.physicalCableIds().get(0);var stub=grid.cableView(stubId).orElseThrow();
                var endpoint=stub.installation().b();require(endpoint.junction()!=null&&grid.incidentCables(endpoint.junction()).size()==1,"open route endpoint invalid");
                require(NativeCablePlacement.useJunction(level,actor,stack,endpoint).consumesAction(),"continue open endpoint");
                var loadState=level.getBlockState(b);var end=((IedTerminalProvider)loadState.getBlock()).nativeTerminal(loadState,0).getOrigin().add(b.getX(),b.getY(),b.getZ());
                actor.setPos(end.x,end.y,end.z+1);
                var finish=new net.minecraft.world.item.context.UseOnContext(actor,net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(end,net.minecraft.core.Direction.UP,b,false));
                require(spool.onItemUseFirst(stack,finish).consumesAction(),"complete continued routed cable");
                require(grid.status().cables()==2&&grid.incidentCables(endpoint.junction()).size()==2,"continued route topology invalid");
                int consumed=grid.physicalCableIds().stream().mapToInt(id->grid.cableView(id).orElseThrow().installation().count()).sum();
                require(actor.getInventory().countItem(spool)==64-consumed,"continued route material conservation");
                actor.getInventory().clearContent();level.removeBlock(support,false);
                LogUtils.getLogger().info("IED_NATIVE_OPEN_CONTINUATION_PASS: survival spool open placement and continuation to terminal");
                phase=29;return;
            }
            if(phase==29){
                var ids=grid.physicalCableIds();
                for(var id:ids)if(!(level.getEntity(id) instanceof NativeHangingCableEntity entity)||!entity.attached())return;
                for(var id:ids)level.getEntity(id).discard();
                require(grid.status().devices()==2&&grid.status().cables()==0,"open continuation cleanup");
                phase=30;return;
            }
            if(phase==30){
                require(grid.status().devices()==2&&grid.status().residentViews()==2&&grid.status().cables()==0,"fresh replacement topology invalid");
                require(!grid.deviceAt(b.asLong()).orElseThrow().equals(oldLoad),"replacement reused device identity");
                // Exercise an actual distant, cross-chunk multiblock. Radius-zero
                // tickets keep only the designated full chunk resident, rather than
                // using the spawn region (which never unloads during this test).
                var layout=LargeEquipmentLayout.of(LabKind.RESISTOR_INDUSTRIAL.id);
                var facing=net.minecraft.core.Direction.NORTH;
                var offset=layout.cell(BlockPos.ZERO,facing,1);
                require(Math.abs(offset.getX())+Math.abs(offset.getZ())==1,"remote fixture requires adjacent horizontal section");
                int x=((a.getX()>>4)+64)*16+(offset.getX()>0?15:offset.getX()<0?0:8);
                int z=((a.getZ()>>4)+64)*16+(offset.getZ()>0?15:offset.getZ()<0?0:8);
                remoteMaster=new BlockPos(x,a.getY(),z);remoteSection=layout.cell(remoteMaster,facing,1);
                masterChunk=new net.minecraft.world.level.ChunkPos(remoteMaster);sectionChunk=new net.minecraft.world.level.ChunkPos(remoteSection);
                require(!masterChunk.equals(sectionChunk),"remote section did not cross chunk boundary");
                level.getChunkSource().addRegionTicket(FIXTURE_TICKET,masterChunk,0,masterChunk);
                level.getChunkSource().addRegionTicket(FIXTURE_TICKET,sectionChunk,0,sectionChunk);
                level.getChunk(remoteMaster);level.getChunk(remoteSection);
                require(level.isEmptyBlock(remoteMaster)&&level.isEmptyBlock(remoteSection),"remote fixture occupied");
                var block=LabRegistry.DEVICES.get(LabKind.RESISTOR_INDUSTRIAL).get();
                var state=block.defaultBlockState().setValue(LargeEquipmentAssembly.LARGE,true).setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING,facing);
                require(level.setBlock(remoteMaster,state,3),"remote master placement");
                block.setPlacedBy(level,remoteMaster,state,null,new ItemStack(block));
                phase=4;return;
            }
            if(phase==4){
                remoteDevice=grid.deviceAt(remoteMaster.asLong()).orElseThrow();
                require(grid.status().devices()==3&&grid.status().residentViews()==3,"remote master not admitted");
                require(PersistentGridFootprint.read(grid.deviceState(remoteDevice)).verify(level)==PersistentGridFootprint.Status.COMPLETE,"remote footprint incomplete");
                var remoteState=level.getBlockState(remoteSection);var provider=(IedTerminalProvider)remoteState.getBlock();
                remoteTerminal=-1;for(int i=0;i<provider.terminalCount();i++)if(provider.nativeTerminal(remoteState,i)!=null){remoteTerminal=i;break;}
                require(remoteTerminal>=0,"remote physical terminal absent");
                require(NativeTerminalResolver.resolve(level,new CableSavedState.Endpoint(remoteMaster,remoteTerminal)).anchor().equals(remoteSection),"remote physical anchor mismatch");
                level.getChunkSource().removeRegionTicket(FIXTURE_TICKET,sectionChunk,0,sectionChunk);
                phase=7;return;
            }
            if(phase==7){
                if(NativeLoadedWorld.loaded(level,remoteSection))return;
                require(level.hasChunkAt(remoteMaster)&&grid.deviceSpec(remoteDevice).isPresent(),"remote section unload changed owner");
                try{NativeCablePlacement.select(level,new CableSavedState.Endpoint(remoteMaster,remoteTerminal));throw new IllegalStateException("accepted unloaded physical terminal");}
                catch(IllegalArgumentException expected){}
                require(!level.hasChunkAt(remoteSection),"terminal resolution force-loaded section");
                level.getChunkSource().addRegionTicket(FIXTURE_TICKET,sectionChunk,0,sectionChunk);level.getChunk(remoteSection);
                level.getChunkSource().removeRegionTicket(FIXTURE_TICKET,masterChunk,0,masterChunk);
                phase=5;return;
            }
            if(phase==5){
                if(NativeLoadedWorld.loaded(level,remoteMaster))return;
                require(level.hasChunkAt(remoteSection),"section chunk not resident");
                require(grid.deviceSpec(remoteDevice).isPresent(),"unload destroyed persistent master");
                require(grid.status().residentViews()==2,"unloaded device view still attached");
                // Use the actual setBlock/onRemove callback with vanilla neighbor
                // and shape propagation disabled. The ordinary removal path was
                // already verified above. Adjacent vanilla neighbor notifications
                // may themselves request the master chunk independently of IED.
                require(level.setBlock(remoteSection,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),18),"remote section destruction failed");
                require(owner.healthy(),"remote retirement failed: "+owner.failure());
                require(!NativeLoadedWorld.loaded(level,remoteMaster),"section removal force-loaded master");
                require(grid.deviceSpec(remoteDevice).isEmpty()&&owner.retiredMasters().stream().anyMatch(m->m.device().equals(remoteDevice)),"remote circuit retirement absent");
                level.getChunkSource().addRegionTicket(FIXTURE_TICKET,masterChunk,0,masterChunk);
                level.getChunk(remoteMaster);
                phase=6;return;
            }
            if(phase==6){
                require(level.isEmptyBlock(remoteMaster)&&grid.deviceSpec(remoteDevice).isEmpty(),"retired master reappeared after reload");
                require(grid.status().devices()==2&&grid.status().residentViews()==2,"remote teardown changed unrelated topology");
                level.getChunkSource().removeRegionTicket(FIXTURE_TICKET,masterChunk,0,masterChunk);
                level.getChunkSource().removeRegionTicket(FIXTURE_TICKET,sectionChunk,0,sectionChunk);
                LogUtils.getLogger().info("IED_NATIVE_REMOTE_MASTER_PASS: real chunk unload, remote section destruction, deferred master teardown without force-loading");
                // A separate, genuinely unloadable entity-ticking chunk. Both
                // devices and physical cable entities must disappear while the
                // authoritative circuit continues delivering energy.
                cableSource=new BlockPos((masterChunk.x+64)*16+4,a.getY(),masterChunk.z*16+4);
                cableLoad=cableSource.offset(4,0,0);cableChunk=new net.minecraft.world.level.ChunkPos(cableSource);
                level.getChunkSource().addRegionTicket(FIXTURE_TICKET,cableChunk,2,cableChunk);
                level.getChunk(cableSource);
                require(level.isEmptyBlock(cableSource)&&level.isEmptyBlock(cableLoad),"remote cable fixture occupied");
                require(level.setBlock(cableSource,LabRegistry.SOURCE.get().defaultBlockState(),3),"remote cable source");
                require(level.setBlock(cableLoad,LabRegistry.DEVICES.get(LabKind.RESISTOR_BENCH).get().defaultBlockState(),3),"remote cable load");
                phase=23;return;
            }
            if(phase==23){
                remoteSourceId=grid.deviceAt(cableSource.asLong()).orElseThrow();
                ((NativeProgrammableSourceEntity)level.getBlockEntity(cableSource)).configure(new SourceSettings(true,24,0,0,0,.25,100));
                ((NativeLabDeviceEntity)level.getBlockEntity(cableLoad)).configure(0,10);
                var material=NativeCableMaterial.of(io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile.IED_COPPER_16_INSULATED);
                for(int i=0;i<2;i++){
                    var from=NativeCablePlacement.select(level,new CableSavedState.Endpoint(cableSource,i));var to=NativeCablePlacement.select(level,new CableSavedState.Endpoint(cableLoad,i));
                    var view=NativeCablePlacement.prepare(level,from,to,material,0x413c31);
                    if(i==0){
                        var path=NativeCableRoute.plan(view.visual().a(),view.visual().b(),java.util.List.of(),material.profile().maxSpan,p->true);
                        view=NativeCableInstallation.routed(view.id(),from.endpoint(),to.endpoint(),path,material,0x413c31);
                    }
                    require(NativeAuthorityRuntime.installNativeCable(level,view),"remote cable installation");
                    if(i==0)remoteCableId=view.id();else remoteReturnId=view.id();
                }
                phase=27;return;
            }
            if(phase==27){
                if(!(level.getEntity(remoteCableId) instanceof NativeHangingCableEntity entity)||!entity.attached())return;
                var original=remoteCableId;
                var path=grid.physicalCable(original).orElseThrow().visual().route();int segment=0;
                for(int k=1;k+1<path.size();k++)if(path.get(k).distanceToSqr(path.get(k+1))>path.get(segment).distanceToSqr(path.get(segment+1)))segment=k;
                var split=entity.splitAt(segment,.5);remoteCableId=split.left.id();remoteSplitId=split.right.id();remoteJunction=split.junction.id();
                require(owner.retiredCable(original)&&grid.deviceSpec(remoteJunction).isPresent()&&grid.cableSpec(original).isEmpty(),"routed junction transaction");
                LogUtils.getLogger().info("IED_NATIVE_JUNCTION_PASS: actual routed entity split, original cable retired and two graph-owned branches");
                startTick=owner.totalTicks();phase=24;return;
            }
            if(phase==24&&owner.totalTicks()>=startTick+5){
                remoteEnergy=grid.observeSource(remoteSourceId).snapshot().orElseThrow().deliveredJoules();
                require(remoteEnergy>0,"remote cable circuit unsolved");
                level.getChunkSource().removeRegionTicket(FIXTURE_TICKET,cableChunk,2,cableChunk);
                phase=25;return;
            }
            if(phase==25){
                if(NativeLoadedWorld.loaded(level,cableSource)||level.getEntity(remoteCableId)!=null||level.getEntity(remoteReturnId)!=null||level.getEntity(remoteSplitId)!=null)return;
                require(grid.cableSpec(remoteCableId).isPresent()&&grid.cableSpec(remoteReturnId).isPresent()&&grid.cableSpec(remoteSplitId).isPresent()&&grid.deviceSpec(remoteJunction).isPresent(),"chunk unload destroyed cable edges or junction");
                require(!owner.retiredCable(remoteCableId)&&!owner.retiredCable(remoteReturnId),"chunk unload retired cables");
                require(grid.observeSource(remoteSourceId).snapshot().orElseThrow().deliveredJoules()>remoteEnergy,"detached cable circuit stopped delivering energy");
                // Reload naturally after actual eviction, without an explicit
                // flush, entity respawn or test-only graph modification.
                level.getChunkSource().addRegionTicket(FIXTURE_TICKET,cableChunk,2,cableChunk);
                level.getChunk(cableSource);
                startTick=owner.totalTicks();phase=26;return;
            }
            if(phase==26){
                if(owner.totalTicks()-startTick==200||owner.totalTicks()-startTick==600){
                    StringBuilder report=new StringBuilder("remote entity reload: chunkLoaded=").append(NativeLoadedWorld.loaded(level,cableSource));
                    for(var id:java.util.List.of(remoteCableId,remoteReturnId,remoteSplitId)){
                        var e=level.getEntity(id);
                        report.append(" ").append(id).append("=").append(e==null?"absent":e instanceof NativeHangingCableEntity view?(view.attached()?"attached":"unattached"):e.getType().toString());
                    }
                    LogUtils.getLogger().warn(report.toString());
                }
                if(!(level.getEntity(remoteCableId) instanceof NativeHangingCableEntity first)||!first.attached()||!(level.getEntity(remoteReturnId) instanceof NativeHangingCableEntity second)||!second.attached())return;
                if(!(level.getEntity(remoteSplitId) instanceof NativeHangingCableEntity split)||!split.attached())return;
                require(grid.status().cables()==3,"reload duplicated cable branches");
                require(grid.observeSource(remoteSourceId).snapshot().orElseThrow().deliveredJoules()>remoteEnergy,"remote energy state reset on reattachment");
                var endpoint=NativeCableJunction.endpoint(grid.deviceSpec(remoteJunction).orElseThrow());
                var previous=remoteCableId;
                var merged=first.mergeWith(split,endpoint);
                require(owner.retiredCable(previous)&&owner.retiredCable(remoteSplitId)&&grid.deviceSpec(remoteJunction).isEmpty(),"merge did not retire both old edges and junction");
                remoteCableId=merged.merged().id();require(grid.status().cables()==2,"merge topology mismatch");
                LogUtils.getLogger().info("IED_NATIVE_MERGE_PASS: actual server entity merge after remote unload and reload");
                phase=28;return;
            }
            if(phase==28){
                if(!(level.getEntity(remoteCableId) instanceof NativeHangingCableEntity merged)||!merged.attached())return;
                require(level.removeBlock(cableLoad,false)&&level.removeBlock(cableSource,false),"remote cable cleanup");
                require(grid.status().cables()==0&&owner.retiredCable(remoteCableId)&&owner.retiredCable(remoteReturnId)&&owner.retiredCable(remoteSplitId)&&grid.deviceSpec(remoteJunction).isEmpty(),"remote cable retirement failed");
                level.getChunkSource().removeRegionTicket(FIXTURE_TICKET,cableChunk,2,cableChunk);
                LogUtils.getLogger().info("IED_NATIVE_CABLE_UNLOAD_PASS: actual entity unload, detached energy delivery, original UUID reattachment and removal");
                // Save a functioning native-source circuit so restart checks both
                // the stable view identity and continued electrical evolution.
                ((NativeLabDeviceEntity)level.getBlockEntity(b)).configure(0,20);
                var material=NativeCableMaterial.of(io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile.IED_COPPER_16_INSULATED);
                for(int i=0;i<2;i++){
                    var from=NativeCablePlacement.select(level,new CableSavedState.Endpoint(a,i));var to=NativeCablePlacement.select(level,new CableSavedState.Endpoint(b,i));
                    require(NativeAuthorityRuntime.installNativeCable(level,NativeCablePlacement.prepare(level,from,to,material,-1)),"fresh final cable install failed");
                }
                startTick=owner.totalTicks();phase=8;return;
            }
            if(phase==8&&owner.totalTicks()>=startTick+5){
                require(grid.status().devices()==2&&grid.status().cables()==2,"fresh checkpoint graph incomplete");
                effectActor=net.minecraftforge.common.util.FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(UUID.fromString("0ac17ee0-2e45-41f2-9000-000000000d01"),"IED_Effect_CI"));
                effectActor.getInventory().clearContent();
                var meter=new ItemStack(LabRegistry.DM300.get());effectActor.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,meter);
                DM300Item.edit(meter).putString("mode","DCV");
                for(int i=0;i<2;i++){
                    var port=NativeWorldConductors.terminal(level,a,i);require(port!=null,"missing source instrument terminal");
                    effectActor.setPos(port.point().x,port.point().y,port.point().z+1);effectActor.setShiftKeyDown(i==1);
                    require(NativeDM300Runtime.selectProbe(effectActor,meter,a,port.point()),"native instrument probe selection");
                }
                effectActor.setShiftKeyDown(false);effectActor.tickCount=1;
                NativeDM300Runtime.tick(effectActor);
                var pig=net.minecraft.world.entity.EntityType.PIG.create(level);require(pig!=null,"contact fixture mob creation");
                pig.setNoAi(true);pig.setNoGravity(true);pig.setPos(a.getX()+.5,a.getY()+.98,a.getZ()+.5);
                require(level.addFreshEntity(pig),"contact fixture mob spawn");contactPig=pig.getUUID();
                startTick=owner.totalTicks();phase=31;return;
            }
            if(phase==31){
                for(var sample:NativeWorldEffects.lastFrame(level).contacts())if(sample.entity().equals(contactPig)&&sample.joules()>0)contactObserved=true;
                if(owner.totalTicks()<startTick+12)return;
                var reading=grid.readInstrument(effectActor.getUUID()).orElseThrow();
                require(reading.getBoolean("valid")&&Math.abs(reading.getDouble("value")-24)<1,"native DM300 world measurement incorrect: "+reading);
                if(!contactObserved){
                    var mob=level.getEntity(contactPig);
                    LogUtils.getLogger().error("D contact diagnostic: entity="+mob+" box="+(mob==null?"absent":mob.getBoundingBox())+" source="+a+" sample="+NativeWorldEffects.lastFrame(level).contacts()+" active="+grid.hasContactEffect(contactPig));
                }
                require(contactObserved,"loaded mob contact did not draw solved energy");
                NativeDM300Runtime.release(effectActor.getUUID());
                if(level.getEntity(contactPig)!=null)level.getEntity(contactPig).discard();
                LogUtils.getLogger().info("IED_NATIVE_D_METER_CONTACT_PASS: actual probe selection and solved DC reading, living entity contact energy");
                ((NativeProgrammableSourceEntity)level.getBlockEntity(a)).configure(new SourceSettings(true,0,48,60,0,.25,100));
                DM300Item.edit(effectActor.getMainHandItem()).putString("mode","ACV");
                NativeDM300Runtime.tick(effectActor);
                startTick=owner.totalTicks();phase=37;return;
            }
            if(phase==37&&owner.totalTicks()>=startTick+12){
                var reading=grid.readInstrument(effectActor.getUUID()).orElseThrow();
                require(reading.getBoolean("valid")&&Math.abs(reading.getDouble("value")-48)<1,"native AC voltage incorrect: "+reading);
                DM300Item.edit(effectActor.getMainHandItem()).putString("mode","HZ");
                NativeDM300Runtime.tick(effectActor);startTick=owner.totalTicks();phase=38;return;
            }
            if(phase==38&&owner.totalTicks()>=startTick+12){
                var reading=grid.readInstrument(effectActor.getUUID()).orElseThrow();
                require(reading.getBoolean("valid")&&Math.abs(reading.getDouble("value")-60)<1,"native frequency incorrect: "+reading);
                DM300Item.edit(effectActor.getMainHandItem()).putString("mode","ACA");
                boolean selected=false;
                for(var id:grid.physicalCableIds()){
                    var view=NativeWorldConductors.cable(level,grid,id);if(view==null)continue;
                    var segments=NativeWorldConductors.segments(level,view);if(segments.isEmpty())continue;
                    var segment=segments.stream().min(java.util.Comparator.comparingDouble(q->q.a().lerp(q.b(),.5).distanceToSqr(view.visual().a().lerp(view.visual().b(),.5)))).orElseThrow();
                    var target=segment.a().lerp(segment.b(),.5);
                    for(int side:new int[]{1,-1}){
                        var eye=target.add(0,0,side*2);
                        effectActor.setPos(eye.x,eye.y-effectActor.getEyeHeight(),eye.z);
                        effectActor.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,target);
                        if(NativeDM300Runtime.selectClamp(effectActor,effectActor.getMainHandItem())){
                            clampCable=DM300Item.edit(effectActor.getMainHandItem()).getUUID("wire");selected=true;break;
                        }
                    }
                    if(selected)break;
                }
                require(selected&&grid.physicalCableIds().contains(clampCable),"native aimed clamp selection failed");
                NativeDM300Runtime.tick(effectActor);startTick=owner.totalTicks();phase=39;return;
            }
            if(phase==39&&owner.totalTicks()>=startTick+12){
                var reading=grid.readInstrument(effectActor.getUUID()).orElseThrow();
                require(reading.getBoolean("valid")&&Math.abs(reading.getDouble("value")-48.0/20.25)<.15,"native AC clamp incorrect: "+reading);
                DM300Item.edit(effectActor.getMainHandItem()).putString("mode","DCA");
                ((NativeProgrammableSourceEntity)level.getBlockEntity(a)).configure(new SourceSettings(true,24,0,0,0,.25,100));
                NativeDM300Runtime.tick(effectActor);startTick=owner.totalTicks();phase=40;return;
            }
            if(phase==40&&owner.totalTicks()>=startTick+12){
                var reading=grid.readInstrument(effectActor.getUUID()).orElseThrow();
                require(reading.getBoolean("valid")&&Math.abs(Math.abs(reading.getDouble("value"))-24.0/20.25)<.08,"native DC clamp incorrect: "+reading);
                effectActor.setPos(a.getX()+30,a.getY(),a.getZ()+30);NativeDM300Runtime.tick(effectActor);
                require(grid.readInstrument(effectActor.getUUID()).isEmpty()&&!DM300Item.edit(effectActor.getMainHandItem()).contains("wire"),"clamp survived out of range");
                NativeDM300Runtime.release(effectActor.getUUID());effectActor.getInventory().clearContent();
                LogUtils.getLogger().info("IED_NATIVE_D_AC_CLAMP_PASS: actual AC voltage, 60Hz, aimed native cable clamp AC/DC and range invalidation");
                arcSource=a.offset(0,0,12);
                require(level.isEmptyBlock(arcSource)&&level.setBlock(arcSource,LabRegistry.SOURCE.get().defaultBlockState(),3),"arc fixture source placement");
                phase=32;return;
            }
            if(phase==32){
                if(grid.deviceAt(arcSource.asLong()).isEmpty())return;
                require(!grid.hasContactEffect(contactPig)&&grid.readInstrument(effectActor.getUUID()).isEmpty(),"transient contact or instrument survived release");
                ((NativeProgrammableSourceEntity)level.getBlockEntity(arcSource)).configure(new SourceSettings(true,350000,0,0,0,1000,10000));
                startTick=owner.totalTicks();phase=33;return;
            }
            if(phase==33){
                for(var sample:NativeWorldEffects.lastFrame(level).arcs())if(sample.channelJ()>0)arcObserved=true;
                if(!arcObserved){require(owner.totalTicks()<startTick+80,"native arc scheduler never delivered solved channel energy");return;}
                ((NativeProgrammableSourceEntity)level.getBlockEntity(arcSource)).setEnabled(false);
                startTick=owner.totalTicks();phase=34;return;
            }
            if(phase==34&&owner.totalTicks()>=startTick+10){
                require(NativeWorldEffects.lastFrame(level).arcs().stream().noneMatch(s->s.channelJ()>0||s.live()),"arc survived source shutdown");
                require(level.removeBlock(arcSource,false),"arc fixture cleanup");
                require(grid.status().devices()==2&&grid.status().cables()==2,"D fixture changed durable topology");
                LogUtils.getLogger().info("IED_NATIVE_D_ARC_PASS: actual loaded terminals, voltage-driven channel energy and extinction on shutdown");
                require(grid.status().devices()==2&&grid.status().cables()==2,"fresh checkpoint graph incomplete");
                require(grid.observeSource(sourceId).snapshot().orElseThrow().deliveredJoules()>0,"fresh checkpoint has no delivered energy");
                qualityPos=a.offset(0,0,3);
                require(level.isEmptyBlock(qualityPos)&&level.setBlock(qualityPos,LabRegistry.DEVICES.get(LabKind.QUALITY_RECORDER).get().defaultBlockState(),3),"quality recorder placement");
                phase=51;return;
            }
            if(phase==51){
                if(grid.deviceAt(qualityPos.asLong()).isEmpty())return;
                var material=NativeCableMaterial.of(io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile.IED_COPPER_16_INSULATED);
                for(int i=0;i<2;i++){
                    var from=NativeCablePlacement.select(level,new CableSavedState.Endpoint(a,i));var to=NativeCablePlacement.select(level,new CableSavedState.Endpoint(qualityPos,i));
                    require(NativeAuthorityRuntime.installNativeCable(level,NativeCablePlacement.prepare(level,from,to,material,-1)),"quality recorder cable");
                }
                startTick=owner.totalTicks();phase=52;return;
            }
            if(phase==52){
                if(owner.totalTicks()<startTick+40)return;
                var id=grid.deviceAt(qualityPos.asLong()).orElseThrow();
                var view=(IedDeviceBlockEntity)level.getBlockEntity(qualityPos);
                var panel=NativePanelDispatch.read(level,view);
                require(panel.getBoolean("measured")&&Math.abs(panel.getDouble("vrms")-24)<1,"quality recorder native measurement: "+panel);
                require(panel.getCompound("qualityHistory").getList("windows",10).size()>0,"quality recorder did not retain accepted measurement windows");
                require(grid.status().devices()==3&&grid.status().cables()==4,"quality checkpoint topology mismatch");
                LogUtils.getLogger().info("IED_NATIVE_QUALITY_PASS: placed recorder, native panel and measured history");
                var logPos=a.offset(0,0,-2);var alarmPos=a.offset(0,0,-1);
                var logger=(StationEventLoggerBlock)LabRegistry.PARTS.get("station_event_logger").get();
                var beacon=LabRegistry.PARTS.get("station_alarm_beacon").get();
                var loggerState=logger.defaultBlockState().setValue(IndustrialPartBlock.FACING,net.minecraft.core.Direction.SOUTH);
                require(level.isEmptyBlock(logPos)&&level.isEmptyBlock(alarmPos),"event recorder fixture occupied");
                require(level.setBlock(logPos,loggerState,3),"station event logger placement");
                require(level.setBlock(alarmPos,beacon.defaultBlockState(),3),"event logger beacon placement");
                var recorder=(StationEventLoggerEntity)level.getBlockEntity(logPos);
                require(recorder!=null,"event logger block entity missing");
                for(int i=0;i<20;i++){
                    level.setBlock(alarmPos,beacon.defaultBlockState().setValue(StationAlarmBeacon.MODE,i%4),3);
                    logger.sample(level,logPos,loggerState);logger.sample(level,logPos,loggerState);
                }
                require(recorder.events().size()==StationEventLoggerEntity.CAPACITY&&recorder.latest().state()==3,"event history bounds or deduplication");
                require(level.removeBlock(alarmPos,false),"event logger beacon cleanup");
                logger.sample(level,logPos,loggerState);
                require(recorder.latest().state()==StationEventLoggerEntity.ABSENT&&recorder.events().size()==16,"event logger detached observation");
                require(grid.deviceAt(logPos.asLong()).isEmpty()&&grid.status().devices()==3,"event logger entered electrical graph");
                LogUtils.getLogger().info("IED_NATIVE_STATION_EVENT_PASS: observed beacon transitions, deduplication, bounded persistent history and detached state");
                placeExperimentalRestart(level,modularPos.offset(0,0,5));
                startTick=owner.totalTicks();phase=156;return;
            }
            if(phase==156){
                var pos=modularPos.offset(0,0,5);
                var id=grid.deviceAt(pos.asLong()).orElse(null);
                if(id==null||!grid.livePanel(id).getBoolean("formed")){
                    require(owner.totalTicks()<startTick+40,"persistent experimental assembly did not form");return;
                }
                var panel=grid.livePanel(id);
                require(panel.getInt("segments")==33&&panel.getInt("magneticCycles")==2&&panel.getList("coils",10).size()==4,"persistent experimental branched assembly shape");
                require(PersistentGridFootprint.read(grid.deviceState(id)).verify(level)==PersistentGridFootprint.Status.COMPLETE,"persistent experimental footprint");
                var members=NativeWindingTopology.members(grid.deviceState(id));
                require(members.size()==4,"expected four independently registered winding sections");
                require(grid.status().devices()==(lotBOnly()?5:8)&&grid.status().cables()==(lotBOnly()?0:4),"unexpected persistent fixture topology "+grid.status());
                for(var member:members)require(grid.deviceSpec(member).orElseThrow().type().startsWith("coil:"),"invalid retained winding identity");
                LogUtils.getLogger().info("IED_NATIVE_EXPERIMENTAL_CHECKPOINT_PASS: retained formed unpowered four-group branched supervisor for restart");
                placeIndustrialRestart(level,modularPos.offset(0,20,5),false);
                placeIndustrialRestart(level,modularPos.offset(7,20,5),true);
                startTick=owner.totalTicks();phase=180;return;
            }
            if(phase==180){
                var first=modularPos.offset(0,20,5);var second=modularPos.offset(7,20,5);
                if(!formedAt(grid,first)||!formedAt(grid,second)){require(owner.totalTicks()<startTick+60,"industrial restart structures did not form");return;}
                checkRetainedIndustrial(level,grid,first,false);checkRetainedIndustrial(level,grid,second,true);
                require(grid.status().devices()==(lotBOnly()?12:15)&&grid.status().cables()==(lotBOnly()?0:4),"retained industrial graph counts");
                LogUtils.getLogger().info("IED_NATIVE_INDUSTRIAL_CHECKPOINT_PASS: distinct HV/EHV game structures and volumetric support ownership");
                if(lotBOnly())LogUtils.getLogger().info("IED_NATIVE_LOT_B_WORLD_PASS: isolated game assembly lifecycle and ordinary two-stage energy test");
                else LogUtils.getLogger().info("IED_NATIVE_FRESH_PASS: native source registration, empty authority, direct placement, verified multiblock lifecycle, real native solve, connected destruction and replacement");
                phase=9;level.getDataStorage().save();level.getServer().halt(false);
            }
        }catch(RuntimeException|LinkageError ex){
            phase=9;releaseCreateFixture(level);LogUtils.getLogger().error("IED_AUTHORITY_SMOKE_FAIL",ex);level.getServer().halt(false);
        }
    }
    private static void placeExperimentalRestart(ServerLevel level,BlockPos pos){
        require(level.isEmptyBlock(pos)&&level.setBlock(pos,LabRegistry.EXPERIMENTAL_SUPERVISOR.get().defaultBlockState(),3),"persistent experimental console placement");
        for(int x=1;x<=3;x++)for(int y=-1;y<=13;y++){
            if(x==2&&y!=-1&&y!=11&&y!=13)continue;
            var part=(x!=2&&(y==0||y==4))?(x==1?LabRegistry.LINKED_PRIMARY.get():LabRegistry.LINKED_SECONDARY.get()):LabRegistry.PARTS.get("module_core_straight").get();
            var q=pos.offset(x,y,0);
            require(NativeLoadedWorld.loaded(level,q)&&level.isEmptyBlock(q)&&level.setBlock(q,part.defaultBlockState(),3),"persistent experimental assembly placement");
        }
    }
    private static void restartB(ServerLevel level,NativeAuthoritySavedData owner){
        require(owner.restoredTicks()>0&&owner.initial().getList("Devices",10).isEmpty(),"Lot B checkpoint not restored");
        var grid=owner.grid();require(grid.status().devices()==12&&grid.status().cables()==0,"Lot B restart topology");
        if(owner.totalTicks()<owner.restoredTicks()+5||grid.status().residentViews()!=12)return;
        var families=new java.util.HashSet<SupervisorAssemblyClass>();
        for(var spec:grid.deviceSpecs()){
            var pos=BlockPos.of(spec.position());var view=NativeLoadedWorld.entity(level,pos);
            require(view instanceof IedDeviceBlockEntity device&&device.matchesNativeIdentity(spec.id(),spec.type()),"Lot B restored device identity");
            if(spec.type().equals("supervisor")){
                var family=WindingViewFactory.assemblyClass(level.getBlockState(pos).getBlock());
                require(families.add(family),"Lot B duplicate family");
                if(family==SupervisorAssemblyClass.INDUSTRIAL||family==SupervisorAssemblyClass.HEAVY_INDUSTRIAL){
                    boolean heavy=family==SupervisorAssemblyClass.HEAVY_INDUSTRIAL;
                    checkRetainedIndustrial(level,grid,pos,heavy);
                    LogUtils.getLogger().info("IED_NATIVE_INDUSTRIAL_RESTART_PASS: "+(heavy?"EHV":"HV")+" formed identity and outer supports retained");
                }else{
                    require(family==SupervisorAssemblyClass.EXPERIMENTAL,"Lot B unexpected family");
                    var panel=grid.livePanel(spec.id());
                    require(panel.getBoolean("formed")&&panel.getInt("segments")==33&&panel.getInt("magneticCycles")==2&&NativeWindingTopology.members(grid.deviceState(spec.id())).size()==4,"Lot B experimental branched restore");
                    require(PersistentGridFootprint.read(grid.deviceState(spec.id())).verify(level)==PersistentGridFootprint.Status.COMPLETE,"Lot B experimental footprint");
                    LogUtils.getLogger().info("IED_NATIVE_EXPERIMENTAL_RESTART_PASS: formed identity and four groups");
                }
            }else require(spec.type().startsWith("coil:")&&view instanceof NativeLinkedCoilEntity,"Lot B unexpected retained device");
        }
        require(families.size()==3,"Lot B family coverage");
        LogUtils.getLogger().info("IED_NATIVE_LOT_B_RESTART_PASS: original three family assemblies and nine winding identities");
        phase=9;level.getDataStorage().save();level.getServer().halt(false);
    }
    private static boolean formedAt(EmbeddedPermanentGrid grid,BlockPos pos){
        return grid.deviceAt(pos.asLong()).map(id->grid.livePanel(id).getBoolean("formed")).orElse(false);
    }
    private static void placeIndustrialRestart(ServerLevel level,BlockPos pos,boolean heavy){
        var console=heavy?LabRegistry.EHV_INDUSTRIAL_SUPERVISOR.get():LabRegistry.HV_INDUSTRIAL_SUPERVISOR.get();
        require(level.isEmptyBlock(pos)&&level.setBlock(pos,console.defaultBlockState(),3),"retained industrial console");
        int top=heavy?7:3;
        for(int x=1;x<=3;x++)for(int y=-1;y<=top;y++){
            if(x==2&&y!=-1&&y!=top)continue;
            var part=x!=2&&(y==0||heavy&&x==1&&y==4)?(x==1?LabRegistry.LINKED_PRIMARY.get():LabRegistry.LINKED_SECONDARY.get()):LabRegistry.PARTS.get("module_core_straight").get();
            var q=pos.offset(x,y,0);require(NativeLoadedWorld.loaded(level,q)&&level.isEmptyBlock(q)&&level.setBlock(q,part.defaultBlockState(),3),"retained industrial member");
        }
        var pack=LabRegistry.PARTS.get("uhv_core_pack").get();
        require(level.setBlock(pos.offset(2,-2,0),pack.defaultBlockState().setValue(UhvCorePackBlock.FACING,net.minecraft.core.Direction.UP),3),"retained direct pack");
        if(heavy)require(level.setBlock(pos.offset(2,-1,1),pack.defaultBlockState().setValue(UhvCorePackBlock.FACING,net.minecraft.core.Direction.NORTH),3),"retained second direct pack");
        require(level.setBlock(pos.offset(2,-3,0),pack.defaultBlockState().setValue(UhvCorePackBlock.FACING,net.minecraft.core.Direction.UP),3),"retained outer support");
        require(level.setBlock(pos.offset(2,-3,1),pack.defaultBlockState().setValue(UhvCorePackBlock.FACING,net.minecraft.core.Direction.NORTH),3),"retained branching support");
    }
    private static void checkRetainedIndustrial(ServerLevel level,EmbeddedPermanentGrid grid,BlockPos pos,boolean heavy){
        var id=grid.deviceAt(pos.asLong()).orElseThrow();var panel=grid.livePanel(id);
        require(panel.getBoolean("formed")&&panel.getInt("segments")== (heavy?20:12)&&panel.getList("coils",10).size()==(heavy?3:2),"retained industrial layout");
        require(panel.getInt("reinforcementCount")== (heavy?2:1)&&panel.getInt("supportCells")==2&&panel.getInt("volumeCells")== (heavy?24:15),"retained volume ledger");
        var fp=PersistentGridFootprint.read(grid.deviceState(id));
        require(fp.verify(level)==PersistentGridFootprint.Status.COMPLETE&&fp.contains(pos.offset(2,-3,1).asLong()),"retained volume ownership");
        require(NativeWindingTopology.members(grid.deviceState(id)).size()==(heavy?3:2),"retained industrial winding identities");
    }
    private static void restart(ServerLevel level,NativeAuthoritySavedData owner){
        require(owner.restoredTicks()>0&&owner.initial().getList("Devices",10).isEmpty(),"fresh native checkpoint not restored");
        require(owner.retiredMasters().size()==1,"remote retirement checkpoint lost");
        var grid=owner.grid();require(grid.status().devices()==15&&grid.status().cables()==4,"fresh restart topology mismatch");
        if(owner.totalTicks()<owner.restoredTicks()+5||grid.status().residentViews()!=15)return;
        for(var id:grid.physicalCableIds())if(!(level.getEntity(id) instanceof NativeHangingCableEntity cable)||!cable.attached())return;
        for(var spec:grid.deviceSpecs()){
            var pos=BlockPos.of(spec.position());var view=NativeLoadedWorld.entity(level,pos);
            require(view instanceof IedDeviceBlockEntity device&&device.matchesNativeIdentity(spec.id(),spec.type()),"fresh restored device identity mismatch");
            if(spec.type().equals("source")){
                require(view instanceof NativeProgrammableSourceEntity,"fresh source restored using legacy class");
                var state=grid.observeSource(spec.id()).snapshot().orElseThrow();
                require(state.enabled()&&state.dcVolts()==24&&state.deliveredJoules()>0,"fresh restored source state lost");
                var eventPos=pos.offset(0,0,-2);
                var eventView=NativeLoadedWorld.entity(level,eventPos);
                require(eventView instanceof StationEventLoggerEntity,"station event logger missing after restart");
                var eventRecorder=(StationEventLoggerEntity)eventView;
                require(eventRecorder.events().size()==16&&eventRecorder.latest().state()==StationEventLoggerEntity.ABSENT,"station event history lost after restart");
                require(eventRecorder.events().get(14).state()==3,"station event history order changed");
                LogUtils.getLogger().info("IED_NATIVE_STATION_EVENT_RESTART_PASS: bounded beacon event history retained in placed block entity");
            }else if(spec.type().equals("QUALITY_RECORDER")){
                var panel=grid.livePanel(spec.id());
                require(panel.getCompound("qualityHistory").getList("windows",10).size()>0,"quality recorder historical windows lost");
                LogUtils.getLogger().info("IED_NATIVE_QUALITY_RESTART_PASS: persistent historical windows and original device identity");
            }else if(spec.type().equals("supervisor")){
                var block=level.getBlockState(pos);
                if(block.is(LabRegistry.HV_INDUSTRIAL_SUPERVISOR.get())||block.is(LabRegistry.EHV_INDUSTRIAL_SUPERVISOR.get())){
                    boolean heavy=block.is(LabRegistry.EHV_INDUSTRIAL_SUPERVISOR.get());checkRetainedIndustrial(level,grid,pos,heavy);
                    LogUtils.getLogger().info("IED_NATIVE_INDUSTRIAL_RESTART_PASS: "+(heavy?"EHV":"HV")+" formed identity and outer supports retained");continue;
                }
                require(block.is(LabRegistry.EXPERIMENTAL_SUPERVISOR.get()),"experimental console block identity changed");
                var panel=NativeAuthorityRuntime.livePanel(level,(IedDeviceBlockEntity)view);
                require(panel.getBoolean("experimentalConsole")&&panel.getBoolean("formed")&&panel.getInt("segments")==33&&panel.getInt("magneticCycles")==2&&panel.getList("coils",10).size()==4,"experimental branched state lost after restart");
                require(PersistentGridFootprint.read(grid.deviceState(spec.id())).verify(level)==PersistentGridFootprint.Status.COMPLETE,"experimental footprint lost after restart");
                var members=NativeWindingTopology.members(grid.deviceState(spec.id()));
                require(members.size()==4,"retained winding membership lost");
                for(var member:members){
                    var coil=grid.deviceSpec(member).orElseThrow();
                    require(coil.type().startsWith("coil:")&&grid.deviceAt(coil.position()).orElseThrow().equals(member),"restored coil graph identity");
                }
                LogUtils.getLogger().info("IED_NATIVE_EXPERIMENTAL_RESTART_PASS: original device identity and four-group formed unpowered structure retained");
            }else if(spec.type().startsWith("coil:")){
                require(view instanceof NativeLinkedCoilEntity,"restored winding view type changed");
            }else require(grid.deviceState(spec.id()).getCompound("IEDDevice").getDouble("resistance")==20,"fresh restored resistor configuration lost");
        }
        LogUtils.getLogger().info("IED_NATIVE_FRESH_RESTART_PASS: original source ID, native class, settings, cable leases, retired master and continued solving; generation="+owner.generation());
        phase=9;level.getDataStorage().save();level.getServer().halt(false);
    }

}
