package io.github.jvfl2006.industrialelectrodynamics;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.mojang.logging.LogUtils;
import io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile;

/** Dedicated development fixture, reachable only in the named graphical CI world. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class NativeCableRenderFixture {
    private static int phase,age,interfaceIndex,interfaceDelay;
    private static int lastReportedPhase=-1;
    private static String waiting="initial setup";
    private static boolean waitFor(boolean ready,String reason){
        if(!ready)waiting=reason;
        return ready;
    }
    private static BlockPos interfacePos;
    private static BlockPos a,b,console,cabinet,substation,conversion,quality,experimental;
    private static UUID routed;
    private static BlockPos windingMaster;
    private static void placeInterface(ServerLevel level){
        var entry=LotEInterfaceFixture.ENTRIES[interfaceIndex];
        var id=new net.minecraft.resources.ResourceLocation(IndustrialElectrodynamics.MOD_ID,entry.id());
        var block=net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(id);
        require(block!=null&&block!=Blocks.AIR&&level.isEmptyBlock(interfacePos),"interface fixture "+id);
        var state=block.defaultBlockState();
        if(block instanceof NativeConverterBlock converter){
            var layout=CabinetLayout.of(converter.kind);
            if(layout!=null)state=state.setValue(CabinetAssembly.LARGE,true);
            require(level.setBlock(interfacePos,state,3),"place converter fixture "+id);
            block.setPlacedBy(level,interfacePos,state,null,new ItemStack(block));
            require(converter.complete(level,interfacePos,state),"converter fixture footprint "+id);
            return;
        }
        if(state.hasProperty(LargeEquipmentAssembly.LARGE)){
            for(var layout:LargeEquipmentLayout.values())if(layout.id.equals(entry.id())){
                NativeUhvDividerFixture.placeAssembly(level,interfacePos,block,layout);return;
            }
        }
        if(state.hasProperty(CabinetAssembly.LARGE)){
            for(var layout:CabinetLayout.values())if(layout.id.equals(entry.id())){
                state=state.setValue(CabinetAssembly.LARGE,true);
                require(level.setBlock(interfacePos,state,3),"place cabinet fixture "+id);
                block.setPlacedBy(level,interfacePos,state,null,new ItemStack(block));
                require(CabinetAssembly.complete(level,interfacePos,state),"cabinet fixture footprint "+id);return;
            }
        }
        require(level.setBlock(interfacePos,state,3),"place interface fixture "+id);
    }
    private static void require(boolean ok,String reason){if(!ok)throw new IllegalStateException(reason);}
    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent event){
        if(event.phase!=TickEvent.Phase.END||!(event.level instanceof ServerLevel level)||!NativePreviewPolicy.clientSmoke(level)||phase==9)return;
        try{
            require(++age<12000,"graphical fixture timed out in phase "+phase+": "+waiting);
            if(phase!=lastReportedPhase||age%200==0){
                LogUtils.getLogger().info("IED_CABLE_FIXTURE_PROGRESS: phase={} age={} waiting={}",phase,age,waiting);
                lastReportedPhase=phase;
            }
            if(phase<3)require(age<2400,"graphical setup did not become ready: phase="+phase+" "+waiting);
            var owner=NativeAuthorityRuntime.durable(level);
            require(owner!=null&&owner.healthy(),"native graphical owner unhealthy");
            var grid=owner.grid();
            if(phase==0){
                require(level.players().isEmpty(),"client connected before test setup");
                var spawn=level.getSharedSpawnPos();a=new BlockPos((spawn.getX()>>4)*16+4,spawn.getY()+6,(spawn.getZ()>>4)*16+4);b=a.offset(4,0,0);
                if(!waitFor(NativeLoadedWorld.loaded(level,a)&&NativeLoadedWorld.loaded(level,b),"spawn fixture chunks at "+a+" / "+b))return;
                for(int x=-2;x<=6;x++)for(int z=-2;z<=7;z++)level.setBlock(a.offset(x,-2,z),Blocks.STONE.defaultBlockState(),3);
                require(level.setBlock(a,LabRegistry.SOURCE.get().defaultBlockState(),3),"source placement");
                require(level.setBlock(b,LabRegistry.DEVICES.get(LabKind.RESISTOR_BENCH).get().defaultBlockState(),3),"load placement");
                console=a.offset(2,0,3);
                require(level.setBlock(console,LabRegistry.UHV_SUPERVISOR.get().defaultBlockState(),3),"monumental console placement");
                for(int x=1;x<=3;x++)for(int y=-1;y<=1;y++){
                    if(x==2&&y==0)continue;
                    var part=y==0?(x==1?LabRegistry.LINKED_PRIMARY.get():LabRegistry.LINKED_SECONDARY.get()):LabRegistry.PARTS.get("module_core_straight").get();
                    require(level.setBlock(console.offset(x,y,0),part.defaultBlockState(),3),"unpowered graphical core placement");
                }
                substation=a.offset(0,0,3);conversion=a.offset(0,0,2);cabinet=a.offset(-1,0,5);
                require(level.setBlock(substation,LabRegistry.PARTS.get("substation_operations_console").get().defaultBlockState(),3),"substation console placement");
                require(level.setBlock(conversion,LabRegistry.PARTS.get("conversion_operations_console").get().defaultBlockState(),3),"conversion console placement");
                quality=a.offset(1,0,4);
                require(level.setBlock(quality,LabRegistry.DEVICES.get(LabKind.QUALITY_RECORDER).get().defaultBlockState(),3),"quality recorder placement");
                var block=LabRegistry.CONVERTERS.get(ConverterKind.LAB_EXTENDED_RECTIFIER_SINGLE).get();
                var state=block.defaultBlockState().setValue(CabinetAssembly.LARGE,true)
                    .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING,net.minecraft.core.Direction.NORTH);
                require(level.setBlock(cabinet,state,3),"unpowered extended cabinet placement");
                block.setPlacedBy(level,cabinet,state,null,new ItemStack(block));
                require(CabinetAssembly.complete(level,cabinet,state),"graphical cabinet footprint");
                // Separate architectural scene behind the original test camera.
                for(int x=0;x<=5;x++)for(int z=8;z<=10;z++)
                    require(level.setBlock(a.offset(x,-2,z),Blocks.STONE.defaultBlockState(),3),"access floor");
                var ladder=LabRegistry.PARTS.get("uhv_access_ladder").get();
                var catwalk=LabRegistry.PARTS.get("uhv_guarded_catwalk").get();
                for(int y=-1;y<=1;y++){
                    require(level.setBlock(a.offset(1,y,9),ladder.defaultBlockState(),3),"graphical ladder");
                    level.setBlock(a.offset(1,y,10),Blocks.STONE.defaultBlockState(),3);
                }
                for(int z=9;z<=10;z++)
                    require(level.setBlock(a.offset(3,-1,z),catwalk.defaultBlockState(),3),"graphical catwalk");
                var logger=LabRegistry.PARTS.get("station_event_logger").get();
                require(level.setBlock(a.offset(2,-1,9),logger.defaultBlockState(),3),"graphical station event recorder");
                experimental=a.offset(5,0,8);
                require(level.setBlock(experimental,LabRegistry.EXPERIMENTAL_SUPERVISOR.get().defaultBlockState(),3),"graphical experimental console");
                // Keep the branched core outside the four-block discovery sphere
                // of the two intentionally unformed HV/EHV diagnostic consoles.
                // Universal admission now lets those legacy consoles find ordinary cores.
                // Use the same X/Y plane as the passing native restart fixture.
                for(int x=1;x<=3;x++)for(int y=-1;y<=13;y++){
                    if(x==2&&y!=-1&&y!=11&&y!=13)continue;
                    var part=(x!=2&&(y==0||y==4))?(x==1?LabRegistry.LINKED_PRIMARY.get():LabRegistry.LINKED_SECONDARY.get()):LabRegistry.PARTS.get("module_core_straight").get();
                    var cell=experimental.offset(x,y,0);
                    require(cell.distSqr(a.offset(1,0,7))>16&&cell.distSqr(a.offset(2,0,7))>16&&cell.distSqr(console)>16,"experimental fixture overlaps another supervisor discovery sphere");
                    require(NativeLoadedWorld.loaded(level,cell)&&level.isEmptyBlock(cell)&&level.setBlock(cell,part.defaultBlockState(),3),"graphical experimental unpowered loop "+cell);
                }
                // Separate read-only phase instrument scene, ordinary game source.
                var phasePos=a.offset(4,0,6);var observerPos=phasePos.south();
                require(level.setBlock(phasePos,LabRegistry.PHASE.get(PhaseKind.SOURCE).get().defaultBlockState(),3),"graphical phase device");
                var observer=LabRegistry.PARTS.get("three_phase_observation_panel").get();
                require(level.setBlock(observerPos,observer.defaultBlockState().setValue(IndustrialPartBlock.FACING,net.minecraft.core.Direction.NORTH),3),"graphical phase observer");
                var station=a.offset(5,0,5);
                var hvdc=LabRegistry.HVDC.get(HvdcRating.HV69).get();
                require(level.isEmptyBlock(station)&&level.setBlock(station,hvdc.defaultBlockState(),3),"graphical HVDC console");
                // Additional new consoles in reach of the fixed fixture camera.
                // They deliberately remain unformed to exercise diagnostic UI.
                var hvPos=a.offset(1,0,7);var ehvPos=a.offset(2,0,7);
                require(level.isEmptyBlock(hvPos)&&level.setBlock(hvPos,LabRegistry.HV_INDUSTRIAL_SUPERVISOR.get().defaultBlockState(),3),"industrial HV model scene");
                require(level.isEmptyBlock(ehvPos)&&level.setBlock(ehvPos,LabRegistry.EHV_INDUSTRIAL_SUPERVISOR.get().defaultBlockState(),3),"industrial EHV model scene");
                var dividerPos=a.offset(3,0,7);
                require(level.isEmptyBlock(dividerPos)&&level.setBlock(dividerPos,LabRegistry.GRID.get(GridKind.UHV_DIVIDER).get().defaultBlockState(),3),"voltage divider model scene");
                var disconnectPos=a.offset(-5,0,-13);
                var disconnect=LabRegistry.GRID.get(GridKind.DISCONNECT_UHV).get();
                var disconnectState=disconnect.defaultBlockState().setValue(LargeEquipmentAssembly.LARGE,true)
                    .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING,net.minecraft.core.Direction.NORTH);
                var disconnectLayout=LargeEquipmentLayout.of(GridKind.DISCONNECT_UHV);
                for(int i=0;i<disconnectLayout.cells();i++){
                    var cell=disconnectLayout.cell(disconnectPos,net.minecraft.core.Direction.NORTH,i);
                    require(NativeLoadedWorld.loaded(level,cell)&&level.isEmptyBlock(cell),"graphical disconnector footprint "+cell);
                }
                require(level.setBlock(disconnectPos,disconnectState,3),"UHV disconnector model scene");
                disconnect.setPlacedBy(level,disconnectPos,disconnectState,null,new ItemStack(disconnect));
                require(CabinetAssembly.complete(level,cabinet,state),"industrial scene disturbed existing cabinet");
                phase=1;return;
            }
            if(phase==1){
                if(!waitFor(grid.deviceAt(a.asLong()).isPresent()&&grid.deviceAt(b.asLong()).isPresent(),"source and load registration"))return;
                var material=NativeCableMaterial.of(CableProfile.IED_COPPER_16_INSULATED);
                for(int i=0;i<2;i++){
                    var from=NativeCablePlacement.select(level,new CableSavedState.Endpoint(a,i));
                    var to=NativeCablePlacement.select(level,new CableSavedState.Endpoint(b,i));
                    var view=NativeCablePlacement.prepare(level,from,to,material,i==0?0x55cc55:0x3355dd);
                    if(i==1){
                        var path=NativeCableRoute.plan(view.visual().a(),view.visual().b(),java.util.List.of(),material.profile().maxSpan,p->true);
                        view=NativeCableInstallation.routed(view.id(),from.endpoint(),to.endpoint(),path,material,0x3355dd);routed=view.id();
                    }
                    require(NativeAuthorityRuntime.installNativeCable(level,view),"graphical cable installation");
                }
                phase=2;return;
            }
            if(phase==2){
                if(!waitFor(grid.physicalCableIds().stream().noneMatch(id->!(level.getEntity(id) instanceof NativeHangingCableEntity cable)||!cable.attached()),"physical cable attachment"))return;
                var id=grid.deviceAt(console.asLong());
                if(!waitFor(id.isPresent()&&grid.livePanel(id.get()).getBoolean("formed"),"monumental supervisor formation: "+id.map(grid::livePanel)))return;
                var ex=grid.deviceAt(experimental.asLong());
                if(!waitFor(ex.isPresent(),"experimental supervisor registration"))return;
                var experimentalPanel=grid.livePanel(ex.get());
                if(!waitFor(experimentalPanel.getBoolean("formed")&&experimentalPanel.getInt("magneticCycles")==2&&experimentalPanel.getList("coils",10).size()==4,"experimental supervisor: formed="+experimentalPanel.getBoolean("formed")+" cycles="+experimentalPanel.getInt("magneticCycles")+" coils="+experimentalPanel.getList("coils",10).size())){
                    if(age%200==0){
                        var scan=NativeSupervisorStructure.scanDetailed(level,grid,ex.get(),experimental);
                        LogUtils.getLogger().info("IED_CABLE_EXPERIMENTAL_SCAN: choices={} issues={}",scan.choices().size(),scan.issues());
                    }
                    return;
                }
                var cv=grid.deviceAt(cabinet.asLong());
                if(!waitFor(cv.isPresent()&&grid.livePanel(cv.get()).getBoolean("extendedLab"),"extended converter registration"))return;
                require(!grid.livePanel(cv.get()).getBoolean("enabled"),"graphical cabinet must remain unpowered");
                var qr=grid.deviceAt(quality.asLong());
                if(!waitFor(qr.isPresent()&&grid.livePanel(qr.get()).contains("qualityHistory",10),"quality recorder history"))return;
                if(!waitFor(!GameOperationsPanel.read(level,substation,"substation_operations_console").getList("entries",10).isEmpty(),"substation operations observations"))return;
                if(!waitFor(!GameOperationsPanel.read(level,conversion,"conversion_operations_console").getList("entries",10).isEmpty(),"conversion operations observations"))return;
                var phasePos=a.offset(4,0,6);
                if(!(level.getBlockEntity(phasePos) instanceof IedDeviceBlockEntity phaseSource)
                        ||grid.deviceAt(phasePos.asLong()).isEmpty()){waiting="phase source registration";return;}
                var settings=grid.livePanel(grid.deviceAt(phasePos.asLong()).orElseThrow());
                settings.putBoolean("redstoneStart",true);
                settings.putDouble("phase",30);
                require(NativeAuthorityRuntime.configureFamily(level,phaseSource,settings),"graphical phase source configuration");
                for(var pos:java.util.List.of(a.offset(1,0,7),a.offset(2,0,7))){
                    var family=grid.deviceAt(pos.asLong());if(!waitFor(family.isPresent(),"industrial diagnostic supervisor at "+pos))return;
                    require(!grid.livePanel(family.get()).getBoolean("formed"),"unformed industrial diagnostic scene unexpectedly formed");
                }
                LogUtils.getLogger().info("IED_CABLE_CLIENT_READY: native hanging and routed entities installed; unpowered supervisor formed");
                phase=3;return;
            }
            if(phase==3){
                if(level.players().isEmpty())return;
                var player=level.players().get(0);player.setGameMode(GameType.CREATIVE);
                // The disposable offline fixture exercises the real lab operator interface.
                level.getServer().getPlayerList().op(player.getGameProfile());
                player.teleportTo(level,a.getX()+2.5,a.getY()-1,a.getZ()+5.5,180,0);
                player.getInventory().clearContent();
                player.getInventory().setItem(0,new ItemStack(Items.RED_DYE,1));player.getInventory().selected=0;
                player.containerMenu.broadcastChanges();
                phase=4;return;
            }
            if(phase==4){
                var rgb=Items.RED_DYE;
                var dye=((net.minecraft.world.item.DyeItem)rgb).getDyeColor().getTextureDiffuseColors();
                int expected=((int)(dye[0]*255)<<16)|((int)(dye[1]*255)<<8)|(int)(dye[2]*255);
                if((grid.cableView(routed).orElseThrow().visual().color()&0xffffff)!=expected)return;
                LogUtils.getLogger().info("IED_CABLE_CLIENT_SERVER_PASS: actual connected client recolored routed cable through authoritative interaction");
                phase=5;return;
            }
            if(phase==5){
                if(level.players().isEmpty()||!level.players().get(0).isShiftKeyDown())return;
                // The client requests the second camera only after capturing the last panel.
                var player=level.players().get(0);
                player.setShiftKeyDown(false);
                player.teleportTo(level,a.getX()+2.5,a.getY()+4.5,a.getZ()-23.5,0,4);
                player.getAbilities().flying=true;
                player.onUpdateAbilities();
                phase=6;return;
            }
            if(phase==6){
                if(level.players().isEmpty()||!level.players().get(0).isShiftKeyDown())return;
                var source=a.offset(16,0,-13);
                var divider=source.south(7);
                NativeUhvDividerFixture.placeAssembly(level,source,LabRegistry.WIDE_SOURCE.get(),LargeEquipmentLayout.WIDE_SOURCE);
                NativeUhvDividerFixture.placeAssembly(level,divider,LabRegistry.GRID.get(GridKind.UHV_DIVIDER).get(),
                    LargeEquipmentLayout.UHV_DIVIDER);
                level.players().get(0).setShiftKeyDown(false);
                phase=7;return;
            }
            if(phase==7){
                var source=a.offset(16,0,-13);
                var divider=source.south(7);
                if(grid.deviceAt(source.asLong()).isEmpty()||grid.deviceAt(divider.asLong()).isEmpty()||level.players().isEmpty())return;
                NativeCreateGameChainFixture.wire(level,source,0,divider,0);
                NativeCreateGameChainFixture.wire(level,source,1,divider,1);
                level.players().get(0).teleportTo(level,a.getX()+31.5,a.getY()+4.5,a.getZ()-9.5,90,5);
                phase=8;return;
            }
            if(phase==8){
                if(level.players().isEmpty()||!level.players().get(0).isShiftKeyDown())return;
                var player=level.players().get(0);player.setShiftKeyDown(false);
                interfacePos=a.offset(35,4,-10);interfaceIndex=0;
                player.teleportTo(level,interfacePos.getX()+.5,interfacePos.getY()+1.5,interfacePos.getZ()+3.5,180,10);
                placeInterface(level);interfaceDelay=0;phase=10;return;
            }
            if(phase==10){
                if(level.players().isEmpty()||++interfaceDelay<24)return;
                var view=level.getBlockEntity(interfacePos);
                if(view instanceof IedDeviceBlockEntity&&grid.deviceAt(interfacePos.asLong()).isEmpty())return;
                LabNetwork.open(level.players().get(0),interfacePos);
                LogUtils.getLogger().info("IED_INTERFACE_SERVER_OPEN: "+LotEInterfaceFixture.ENTRIES[interfaceIndex].id());
                phase=11;return;
            }
            if(phase==11){
                if(level.players().isEmpty()||!level.players().get(0).isShiftKeyDown())return;
                level.players().get(0).setShiftKeyDown(false);
                level.removeBlock(interfacePos,false);
                if(++interfaceIndex==LotEInterfaceFixture.ENTRIES.length){
                    level.players().get(0).getInventory().setItem(0,new ItemStack(LabRegistry.DM300.get()));
                    level.players().get(0).containerMenu.broadcastChanges();
                    LogUtils.getLogger().info("IED_INTERFACE_SERVER_PASS: "+interfaceIndex+" real equipment panels");phase=12;return;
                }
                placeInterface(level);interfaceDelay=0;phase=10;return;
            }
            if(phase>=12&&phase<=16){
                if(level.players().isEmpty())return;
                var player=level.players().get(0);
                if(phase==13){
                    var id=grid.deviceAt(windingMaster.asLong());
                    if(id.isEmpty()||!grid.livePanel(id.get()).getBoolean("formed"))return;
                    require(grid.livePanel(id.get()).getList("windingExtensions",10).size()>=20,"multi-face winding fixture not bound");
                    WindingGraphicalFixture.camera(level,windingMaster,0);phase=14;return;
                }
                if(!player.isShiftKeyDown())return;
                player.setShiftKeyDown(false);
                switch(phase){
                    case 12->{windingMaster=a.offset(40,4,-10);WindingGraphicalFixture.place(level,windingMaster);phase=13;}
                    case 14->{WindingGraphicalFixture.fullTurns(level,windingMaster,grid);phase=15;}
                    case 15->{WindingGraphicalFixture.camera(level,windingMaster,1);phase=16;}
                    case 16->{WindingGraphicalFixture.camera(level,windingMaster,2);phase=9;
                        LogUtils.getLogger().info("IED_WINDING_GRAPHICAL_SERVER_PASS: multi-face/nested extensions, supervisor turn edit and three cameras");}
                }
                return;
            }
        }catch(RuntimeException|LinkageError ex){
            phase=9;LogUtils.getLogger().error("IED_CABLE_CLIENT_SERVER_FAIL",ex);level.getServer().halt(false);
        }
    }
}
