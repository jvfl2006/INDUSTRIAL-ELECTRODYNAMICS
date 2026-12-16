package io.github.jvfl2006.industrialelectrodynamics;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.nio.file.Files;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.DyeItem;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.mojang.logging.LogUtils;

/** Actual client/render-thread CI harness. It never connects in normal play. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class NativeCableClientSmoke {
    private static final boolean ENABLED=NativePreviewPolicy.clientSmokeEnabled();
    private static final Map<UUID,Integer> DRAWN=new HashMap<>();
    private static int phase,ticks,settle,supervisorTab,detailTarget,detailTab,industrialTarget;
    private static UUID routed;
    private static String vanillaOptions;
    private static final String PREF_PT="Fonte de teste programável CA/CC", PREF_EN="Programmable AC/DC Test Source";
    private static void settingsPress(net.minecraft.client.gui.screens.Screen s,int i){((net.minecraft.client.gui.components.Button)s.children().get(i)).onPress();}
    private static net.minecraft.core.BlockPos windingFixture;
    private static final Map<net.minecraft.core.BlockPos,Integer> WINDING_DRAWN=new HashMap<>();
    static void windingDrawn(net.minecraft.core.BlockPos pos,int cells,int bands){if(ENABLED)WINDING_DRAWN.put(pos,cells*100+bands);}
    private static final String IMAGE="ied-cable-client-smoke.png";
    public static void drawn(UUID id,int color){if(ENABLED){require((color>>>24)==255,"managed cable vertex alpha must be opaque");DRAWN.put(id,color&0xffffff);}}
    private static void windingAdvance(Minecraft mc){
        mc.player.connection.send(new net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket(mc.player,
            net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action.PRESS_SHIFT_KEY));
    }
    private static void windingCapture(Minecraft mc,String name){
        Screenshot.grab(mc.gameDirectory,"ied-winding-"+name+".png",mc.getMainRenderTarget(),msg->LogUtils.getLogger().info("IED winding capture: "+msg.getString()));
    }
    private static boolean windingImageReady(Minecraft mc,String name)throws java.io.IOException{
        var p=mc.gameDirectory.toPath().resolve("screenshots").resolve("ied-winding-"+name+".png");
        return Files.isRegularFile(p)&&Files.size(p)>1024;
    }
    private static String tabImage(int tab){return "ied-monumental-tab-"+tab+".png";}
    private static String detailImage(){
        if(detailTarget<2)return (detailTarget==0?"ied-substation-operations":"ied-conversion-operations")+(detailTab==0?"":"-filter-"+detailTab)+".png";
        return detailTarget==2?"ied-extended-converter-tab-"+detailTab+".png":"ied-quality-recorder-tab-"+detailTab+".png";
    }
    private static void require(boolean ok,String reason){if(!ok)throw new IllegalStateException(reason);}
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
        if(!ENABLED||event.phase!=TickEvent.Phase.END||phase==9)return;
        var mc=Minecraft.getInstance();
        try{
            // Only this isolated test client suppresses vanilla notification overlays.
            mc.getToasts().clear();
            if(ticks==0)mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            require(++ticks<6000,"client fixture timeout phase "+phase);
            if(phase==0){
                if(mc.getOverlay()!=null||mc.screen==null){settle=0;return;}
                if(++settle<40)return;
                // Forge may replace the title screen with its first-run mod
                // warning. This isolated client always connects to loopback.
                LogUtils.getLogger().info("IED_CABLE_CLIENT_CONNECT: screen="+mc.screen.getClass().getName());
                ConnectScreen.startConnecting(new TitleScreen(),mc,ServerAddress.parseString("127.0.0.1:25570"),new ServerData("IED graphical fixture","127.0.0.1:25570",false),false);
                phase=1;settle=0;return;
            }
            if(mc.screen instanceof net.minecraft.client.gui.screens.DisconnectedScreen)throw new IllegalStateException("loopback client disconnected: "+mc.screen.getTitle().getString());
            if(mc.level==null||mc.player==null||mc.gameMode==null)return;
            if(phase==4){
                if(mc.screen instanceof SupervisorScreen screen){
                    require(screen.graphicalFixtureReady(),"unexpected monumental panel payload");
                    screen.graphicalFixtureTab(0);
                    screen.graphicalFixtureFreshness();
                    LogUtils.getLogger().info("IED_SUPERVISOR_FRESHNESS_CLIENT_PASS: timeout disables edits on a real received panel and recovers");
                    supervisorTab=0;settle=0;phase=5;return;
                }
                if(mc.screen!=null)return;
                if(++settle%20!=1)return;
                var center=mc.player.blockPosition();
                for(var p:net.minecraft.core.BlockPos.betweenClosed(center.offset(-5,-3,-5),center.offset(5,3,5))){
                    if(!mc.level.getBlockState(p).is(LabRegistry.UHV_SUPERVISOR.get()))continue;
                    var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(p),net.minecraft.core.Direction.SOUTH,p.immutable(),false);
                    mc.gameMode.useItemOn(mc.player,InteractionHand.OFF_HAND,hit);break;
                }
                return;
            }
            if(phase==5){
                require(mc.screen instanceof SupervisorScreen,"supervisor screen closed unexpectedly");
                if(++settle<20)return;
                Screenshot.grab(mc.gameDirectory,tabImage(supervisorTab),mc.getMainRenderTarget(),msg->LogUtils.getLogger().info("IED supervisor screenshot: "+msg.getString()));
                phase=6;return;
            }
            if(phase==6){
                var file=mc.gameDirectory.toPath().resolve("screenshots").resolve(tabImage(supervisorTab));
                if(!Files.isRegularFile(file)||Files.size(file)<1024)return;
                if(++supervisorTab<10){
                    require(mc.screen instanceof SupervisorScreen,"supervisor screen lost");
                    ((SupervisorScreen)mc.screen).graphicalFixtureTab(supervisorTab);settle=0;phase=5;return;
                }
                LogUtils.getLogger().info("IED_MONUMENTAL_CLIENT_PASS: real server panel rendered in all ten tabs with screenshot evidence");
                mc.setScreen(null);detailTarget=0;detailTab=0;settle=0;phase=7;return;
            }
            if(phase==7){
                if(detailTarget<2&&mc.screen instanceof GameOperationsScreen screen){
                    require(screen.graphicalFixtureReady(detailTarget==0?"substation_operations_console":"conversion_operations_console"),"operations panel payload");
                    detailTab=0;screen.graphicalFixtureFilter(0);settle=0;phase=8;return;
                }
                if(detailTarget==2&&mc.screen instanceof AdvancedConverterScreen screen){
                    require(screen.graphicalFixtureReady(),"extended cabinet panel payload");
                    screen.graphicalFixtureTab(0);detailTab=0;settle=0;phase=8;return;
                }
                if(detailTarget==3&&mc.screen instanceof LabScreen screen){
                    require(screen.graphicalFixtureReady(),"quality recorder panel payload");
                    screen.graphicalFixtureTab(0);detailTab=0;settle=0;phase=8;return;
                }
                if(mc.screen!=null)return;
                if(++settle%20!=1)return;
                var wanted=detailTarget==0?LabRegistry.PARTS.get("substation_operations_console").get():
                    detailTarget==1?LabRegistry.PARTS.get("conversion_operations_console").get():
                        detailTarget==2?LabRegistry.CONVERTERS.get(ConverterKind.LAB_EXTENDED_RECTIFIER_SINGLE).get():LabRegistry.DEVICES.get(LabKind.QUALITY_RECORDER).get();
                var center=mc.player.blockPosition();
                for(var p:net.minecraft.core.BlockPos.betweenClosed(center.offset(-5,-3,-5),center.offset(5,3,5))){
                    if(!mc.level.getBlockState(p).is(wanted))continue;
                    var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(p),net.minecraft.core.Direction.SOUTH,p.immutable(),false);
                    mc.gameMode.useItemOn(mc.player,InteractionHand.OFF_HAND,hit);break;
                }
                return;
            }
            if(phase==8){
                require(detailTarget==3?mc.screen instanceof LabScreen:detailTarget==2?mc.screen instanceof AdvancedConverterScreen:mc.screen instanceof GameOperationsScreen,"additional graphical panel closed");
                if(++settle<20)return;
                Screenshot.grab(mc.gameDirectory,detailImage(),mc.getMainRenderTarget(),msg->LogUtils.getLogger().info("IED equipment screenshot: "+msg.getString()));
                phase=10;return;
            }
            if(phase==10){
                var file=mc.gameDirectory.toPath().resolve("screenshots").resolve(detailImage());
                if(!Files.isRegularFile(file)||Files.size(file)<1024)return;
                if(detailTarget<2){
                    if(++detailTab<3){
                        require(mc.screen instanceof GameOperationsScreen,"operations screen lost");
                        ((GameOperationsScreen)mc.screen).graphicalFixtureFilter(detailTab);settle=0;phase=8;return;
                    }
                    LogUtils.getLogger().info("IED_OPERATIONS_FILTER_CLIENT_PASS: console="+detailTarget+" three filter modes and pagination");
                }
                if(detailTarget==2){
                    if(++detailTab<7){
                        require(mc.screen instanceof AdvancedConverterScreen,"converter screen lost");
                        ((AdvancedConverterScreen)mc.screen).graphicalFixtureTab(detailTab);settle=0;phase=8;return;
                    }
                    LogUtils.getLogger().info("IED_OPERATIONS_CLIENT_PASS: both operations consoles and seven extended converter tabs rendered");
                }
                if(detailTarget==3){
                    if(++detailTab<3){
                        require(mc.screen instanceof LabScreen,"quality recorder screen lost");
                        ((LabScreen)mc.screen).graphicalFixtureTab(detailTab);settle=0;phase=8;return;
                    }
                    LogUtils.getLogger().info("IED_QUALITY_CLIENT_PASS: all three recorder tabs rendered");
                    mc.setScreen(null);settle=0;phase=11;return;
                }
                mc.setScreen(null);detailTarget++;settle=0;phase=7;return;
            }
            if(phase==11){
                if(mc.screen!=null)return;
                if(++settle<30){
                    mc.player.setYRot(0);mc.player.setXRot(0);
                    mc.player.yRotO=0;mc.player.xRotO=0;
                    return;
                }
                var center=mc.player.blockPosition();
                int ladders=0,catwalks=0,recorders=0;
                net.minecraft.core.BlockPos eventPos=null;
                for(var p:net.minecraft.core.BlockPos.betweenClosed(center.offset(-5,-3,1),center.offset(5,4,7))){
                    var state=mc.level.getBlockState(p);
                    boolean ladder=state.is(LabRegistry.PARTS.get("uhv_access_ladder").get());
                    boolean catwalk=state.is(LabRegistry.PARTS.get("uhv_guarded_catwalk").get());
                    boolean recorder=state.is(LabRegistry.PARTS.get("station_event_logger").get());
                    if(!ladder&&!catwalk&&!recorder)continue;
                    require(mc.getBlockRenderer().getBlockModel(state)!=mc.getModelManager().getMissingModel(),"missing service or event recorder baked model");
                    if(ladder)ladders++;else if(catwalk)catwalks++;else{recorders++;eventPos=p.immutable();}
                }
                if(ladders<3||catwalks<2||recorders<1)return;
                Screenshot.grab(mc.gameDirectory,"ied-monumental-service-access.png",mc.getMainRenderTarget(),msg->LogUtils.getLogger().info("IED access screenshot: "+msg.getString()));
                var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(eventPos),net.minecraft.core.Direction.NORTH,eventPos,false);
                require(mc.gameMode.useItemOn(mc.player,InteractionHand.OFF_HAND,hit).consumesAction(),"event recorder interaction not consumed");
                settle=0;phase=12;return;
            }
            if(phase==12){
                var file=mc.gameDirectory.toPath().resolve("screenshots").resolve("ied-monumental-service-access.png");
                if(!Files.isRegularFile(file)||Files.size(file)<1024||++settle<12)return;
                LogUtils.getLogger().info("IED_SERVICE_ACCESS_CLIENT_PASS: placed ladders and guarded catwalks, baked models and screenshot");
                Screenshot.grab(mc.gameDirectory,"ied-station-event-logger.png",mc.getMainRenderTarget(),msg->LogUtils.getLogger().info("IED event recorder screenshot: "+msg.getString()));
                phase=13;return;
            }
            if(phase==13){
                var file=mc.gameDirectory.toPath().resolve("screenshots").resolve("ied-station-event-logger.png");
                if(!Files.isRegularFile(file)||Files.size(file)<1024)return;
                LogUtils.getLogger().info("IED_STATION_EVENT_CLIENT_PASS: placed recorder model and client interaction screenshot");
                settle=0;phase=14;return;
            }
            if(phase==14){
                if(mc.screen instanceof SupervisorScreen screen){
                    require(screen.graphicalFixtureExperimental(),"experimental panel payload");
                    supervisorTab=0;screen.graphicalFixtureTab(0);settle=0;phase=15;return;
                }
                if(mc.screen!=null||++settle%20!=1)return;
                var center=mc.player.blockPosition();
                for(var p:net.minecraft.core.BlockPos.betweenClosed(center.offset(-5,-3,-5),center.offset(5,3,5))){
                    var state=mc.level.getBlockState(p);
                    if(!state.is(LabRegistry.EXPERIMENTAL_SUPERVISOR.get()))continue;
                    require(mc.getBlockRenderer().getBlockModel(state)!=mc.getModelManager().getMissingModel(),"experimental supervisor missing baked model");
                    var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(p),net.minecraft.core.Direction.NORTH,p.immutable(),false);
                    mc.gameMode.useItemOn(mc.player,InteractionHand.OFF_HAND,hit);break;
                }
                return;
            }
            if(phase==15){
                require(mc.screen instanceof SupervisorScreen,"experimental supervisor screen closed");
                if(++settle<20)return;
                Screenshot.grab(mc.gameDirectory,"ied-experimental-supervisor-tab-"+supervisorTab+".png",mc.getMainRenderTarget(),msg->LogUtils.getLogger().info("IED experimental screenshot: "+msg.getString()));
                phase=16;return;
            }
            if(phase==16){
                var file=mc.gameDirectory.toPath().resolve("screenshots").resolve("ied-experimental-supervisor-tab-"+supervisorTab+".png");
                if(!Files.isRegularFile(file)||Files.size(file)<1024)return;
                if(++supervisorTab<10){
                    require(mc.screen instanceof SupervisorScreen,"experimental screen lost");
                    ((SupervisorScreen)mc.screen).graphicalFixtureTab(supervisorTab);settle=0;phase=15;return;
                }
                LogUtils.getLogger().info("IED_EXPERIMENTAL_SUPERVISOR_CLIENT_PASS: four winding groups and ten real panel screenshots");
                mc.setScreen(null);settle=0;phase=17;return;
            }
            if(phase==17){
                if(mc.screen instanceof ThreePhaseObservationScreen screen){
                    require(screen.graphicalFixtureReady(),"phase observer payload");
                    settle=0;phase=18;return;
                }
                if(mc.screen!=null||++settle%20!=1)return;
                var center=mc.player.blockPosition();
                for(var p:net.minecraft.core.BlockPos.betweenClosed(center.offset(-5,-3,-5),center.offset(5,3,5))){
                    var state=mc.level.getBlockState(p);
                    if(!state.is(LabRegistry.PARTS.get("three_phase_observation_panel").get()))continue;
                    require(mc.getBlockRenderer().getBlockModel(state)!=mc.getModelManager().getMissingModel(),"phase observer missing baked model");
                    var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(p),net.minecraft.core.Direction.SOUTH,p.immutable(),false);
                    mc.gameMode.useItemOn(mc.player,InteractionHand.OFF_HAND,hit);break;
                }
                return;
            }
            if(phase==18){
                require(mc.screen instanceof ThreePhaseObservationScreen,"phase observer screen lost");
                if(++settle<25)return;
                Screenshot.grab(mc.gameDirectory,"ied-three-phase-observer.png",mc.getMainRenderTarget(),msg->LogUtils.getLogger().info("IED phase observer screenshot: "+msg.getString()));
                phase=19;return;
            }
            if(phase==19){
                var file=mc.gameDirectory.toPath().resolve("screenshots").resolve("ied-three-phase-observer.png");
                if(!Files.isRegularFile(file)||Files.size(file)<1024)return;
                LogUtils.getLogger().info("IED_PHASE_OBSERVER_CLIENT_PASS: real model and read-only three-row panel");
                mc.setScreen(null);industrialTarget=0;settle=0;phase=20;return;
            }
            if(phase==20){
                String family=industrialTarget==0?"INDUSTRIAL":"HEAVY_INDUSTRIAL";
                if(mc.screen instanceof SupervisorScreen screen){
                    require(screen.graphicalFixtureIndustrial(family),"industrial diagnostic payload");
                    screen.graphicalFixtureTab(2);settle=0;phase=21;return;
                }
                if(mc.screen!=null||++settle%20!=1)return;
                var wanted=industrialTarget==0?LabRegistry.HV_INDUSTRIAL_SUPERVISOR.get():LabRegistry.EHV_INDUSTRIAL_SUPERVISOR.get();
                var center=mc.player.blockPosition();
                for(var p:net.minecraft.core.BlockPos.betweenClosed(center.offset(-5,-3,-5),center.offset(5,3,5))){
                    var state=mc.level.getBlockState(p);if(!state.is(wanted))continue;
                    require(mc.getBlockRenderer().getBlockModel(state)!=mc.getModelManager().getMissingModel(),"industrial console missing baked model");
                    var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(p),net.minecraft.core.Direction.SOUTH,p.immutable(),false);
                    mc.gameMode.useItemOn(mc.player,InteractionHand.OFF_HAND,hit);break;
                }
                return;
            }
            if(phase==21){
                require(mc.screen instanceof SupervisorScreen,"industrial console screen lost");
                if(++settle<20)return;
                Screenshot.grab(mc.gameDirectory,"ied-industrial-supervisor-"+industrialTarget+".png",mc.getMainRenderTarget(),msg->LogUtils.getLogger().info("IED industrial screenshot: "+msg.getString()));
                phase=22;return;
            }
            if(phase==22){
                var file=mc.gameDirectory.toPath().resolve("screenshots").resolve("ied-industrial-supervisor-"+industrialTarget+".png");
                if(!Files.isRegularFile(file)||Files.size(file)<1024)return;
                mc.setScreen(null);
                if(++industrialTarget<2){settle=0;phase=20;return;}
                LogUtils.getLogger().info("IED_INDUSTRIAL_FAMILIES_CLIENT_PASS: both distinct baked models and real diagnostic screens");
                settle=0;phase=23;return;
            }
            if(phase==23){
                if(mc.screen instanceof GridScreen screen){
                    require(screen.graphicalFixtureDivider(),"voltage divider panel payload");
                    settle=0;phase=24;return;
                }
                if(mc.screen!=null||++settle%20!=1)return;
                var wanted=LabRegistry.GRID.get(GridKind.UHV_DIVIDER).get();var center=mc.player.blockPosition();
                for(var p:net.minecraft.core.BlockPos.betweenClosed(center.offset(-5,-3,-5),center.offset(5,3,5))){
                    var state=mc.level.getBlockState(p);if(!state.is(wanted))continue;
                    for(var facing:net.minecraft.core.Direction.Plane.HORIZONTAL){
                        var oriented=state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING,facing);
                        require(mc.getBlockRenderer().getBlockModel(oriented)!=mc.getModelManager().getMissingModel(),"voltage divider missing baked model "+facing);
                    }
                    var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(p),net.minecraft.core.Direction.SOUTH,p.immutable(),false);
                    mc.gameMode.useItemOn(mc.player,InteractionHand.OFF_HAND,hit);break;
                }
                return;
            }
            if(phase==24){
                require(mc.screen instanceof GridScreen,"voltage divider screen lost");
                if(++settle<20)return;
                Screenshot.grab(mc.gameDirectory,"ied-uhv-divider.png",mc.getMainRenderTarget(),msg->LogUtils.getLogger().info("IED UHV divider screenshot: "+msg.getString()));
                phase=25;return;
            }
            if(phase==25){
                var file=mc.gameDirectory.toPath().resolve("screenshots").resolve("ied-uhv-divider.png");
                if(!Files.isRegularFile(file)||Files.size(file)<1024)return;
                LogUtils.getLogger().info("IED_UHV_DIVIDER_CLIENT_PASS: all four baked orientations and real instrument panel");
                mc.setScreen(null);settle=0;phase=26;return;
            }
            if(phase==26){
                if(mc.screen instanceof PhaseScreen screen){
                    require(screen.graphicalFixtureRedstone(),"phase angle and redstone controls");
                    settle=0;phase=27;return;
                }
                if(mc.screen!=null||++settle%20!=1)return;
                var wanted=LabRegistry.PHASE.get(PhaseKind.SOURCE).get();var center=mc.player.blockPosition();
                for(var p:net.minecraft.core.BlockPos.betweenClosed(center.offset(-5,-3,-5),center.offset(5,3,5))){
                    if(!mc.level.getBlockState(p).is(wanted))continue;
                    var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(p),net.minecraft.core.Direction.SOUTH,p.immutable(),false);
                    mc.gameMode.useItemOn(mc.player,InteractionHand.OFF_HAND,hit);break;
                }
                return;
            }
            if(phase==27){
                require(mc.screen instanceof PhaseScreen,"phase source screen lost");
                if(++settle<20)return;
                Screenshot.grab(mc.gameDirectory,"ied-phase-source.png",mc.getMainRenderTarget(),msg->LogUtils.getLogger().info("IED phase source screenshot: "+msg.getString()));
                phase=28;return;
            }
            if(phase==28){
                var file=mc.gameDirectory.toPath().resolve("screenshots").resolve("ied-phase-source.png");
                if(!Files.isRegularFile(file)||Files.size(file)<1024)return;
                LogUtils.getLogger().info("IED_PHASE_SOURCE_CLIENT_PASS: phase offset and common redstone start in the real source screen");
                mc.setScreen(null);
                int checked=0;
                var missing=new java.util.ArrayList<String>();
                for(var section:CreativeCatalog.Section.values())for(String id:CreativeCatalog.items(section)){
                    var key=new net.minecraft.resources.ResourceLocation(IndustrialElectrodynamics.MOD_ID,id);
                    var item=net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(key);
                    require(item!=null&&item!=Items.AIR,"catalog registry "+id);
                    var stack=new net.minecraft.world.item.ItemStack(item);
                    if(mc.getItemRenderer().getModel(stack,mc.level,mc.player,0)==mc.getModelManager().getMissingModel())missing.add(id);
                    checked++;
                }
                LogUtils.getLogger().info("IED_CATALOG_MODEL_CLIENT_AUDIT: "+checked+" items; missing="+missing);
                int checkedStates=0;var missingStates=new java.util.TreeMap<String,Integer>();
                for(var block:net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValues()){
                    var id=net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(block);
                    if(id==null||!id.getNamespace().equals(IndustrialElectrodynamics.MOD_ID))continue;
                    for(var state:block.getStateDefinition().getPossibleStates()){
                        if(state.getRenderShape()!=net.minecraft.world.level.block.RenderShape.MODEL)continue;
                        checkedStates++;
                        if(mc.getBlockRenderer().getBlockModel(state)==mc.getModelManager().getMissingModel())
                            missingStates.merge(id.toString(),1,Integer::sum);
                    }
                }
                LogUtils.getLogger().info("IED_BLOCKSTATE_MODEL_CLIENT_AUDIT: "+checkedStates+" MODEL states; missing="+missingStates);
                settle=0;phase=33;return;
            }
            if(phase==33){
                if(mc.screen instanceof HvdcScreen screen){
                    require(screen.graphicalFixtureReady(),"HVDC panel payload");
                    screen.graphicalFixtureFreshness();detailTab=0;screen.graphicalFixtureTab(0);settle=0;phase=34;return;
                }
                if(mc.screen!=null||++settle%20!=1)return;
                var wanted=LabRegistry.HVDC.get(HvdcRating.HV69).get();var center=mc.player.blockPosition();
                for(var p:net.minecraft.core.BlockPos.betweenClosed(center.offset(-5,-3,-5),center.offset(5,3,5))){
                    if(!mc.level.getBlockState(p).is(wanted))continue;
                    for(var facing:net.minecraft.core.Direction.Plane.HORIZONTAL){
                        var oriented=mc.level.getBlockState(p).setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING,facing);
                        require(mc.getBlockRenderer().getBlockModel(oriented)!=mc.getModelManager().getMissingModel(),"HVDC controller model "+facing);
                    }
                    var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(p),net.minecraft.core.Direction.WEST,p.immutable(),false);
                    mc.gameMode.useItemOn(mc.player,InteractionHand.OFF_HAND,hit);break;
                }
                return;
            }
            if(phase==34){
                require(mc.screen instanceof HvdcScreen,"HVDC screen lost");
                if(++settle<20)return;
                Screenshot.grab(mc.gameDirectory,"ied-hvdc-tab-"+detailTab+".png",mc.getMainRenderTarget(),msg->LogUtils.getLogger().info("IED HVDC screenshot: "+msg.getString()));
                phase=35;return;
            }
            if(phase==35){
                var file=mc.gameDirectory.toPath().resolve("screenshots").resolve("ied-hvdc-tab-"+detailTab+".png");
                if(!Files.isRegularFile(file)||Files.size(file)<1024)return;
                if(++detailTab<9){((HvdcScreen)mc.screen).graphicalFixtureTab(detailTab);settle=0;phase=34;return;}
                LogUtils.getLogger().info("IED_HVDC_CLIENT_PASS: actual controller, nine panels, stale-data controls and four facing models");
                mc.setScreen(new LotEModelGalleryScreen());detailTab=0;settle=0;phase=36;return;
            }
            if(phase==36){
                require(mc.screen instanceof LotEModelGalleryScreen,"catalog contact sheet lost");
                if(++settle<10)return;
                Screenshot.grab(mc.gameDirectory,"ied-catalog-models-"+detailTab+".png",mc.getMainRenderTarget(),msg->LogUtils.getLogger().info("IED gallery screenshot: "+msg.getString()));
                phase=37;return;
            }
            if(phase==37){
                var file=mc.gameDirectory.toPath().resolve("screenshots").resolve("ied-catalog-models-"+detailTab+".png");
                if(!Files.isRegularFile(file)||Files.size(file)<1024)return;
                var gallery=(LotEModelGalleryScreen)mc.screen;
                if(++detailTab<gallery.pageCount()){gallery.select(detailTab);settle=0;phase=36;return;}
                LogUtils.getLogger().info("IED_CATALOG_GALLERY_PASS: "+detailTab+" real item-renderer contact sheets");
                mc.setScreen(null);
                mc.getConnection().send(new net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket(mc.player,
                        net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action.PRESS_SHIFT_KEY));
                settle=0;phase=29;return;
            }
            if(phase==29){
                var wanted=LabRegistry.GRID.get(GridKind.DISCONNECT_UHV).get();var center=mc.player.blockPosition();
                var layout=LargeEquipmentLayout.of(GridKind.DISCONNECT_UHV);
                for(var p:net.minecraft.core.BlockPos.betweenClosed(center.offset(-10,-7,8),center.offset(2,-3,14))){
                    var state=mc.level.getBlockState(p);if(!state.is(wanted))continue;
                    for(var facing:net.minecraft.core.Direction.Plane.HORIZONTAL){
                        var oriented=state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING,facing);
                        require(mc.getBlockRenderer().getBlockModel(oriented)!=mc.getModelManager().getMissingModel(),"UHV disconnector master model "+facing);
                    }
                    for(int port=0;port<2;port++){
                        var section=mc.level.getBlockState(layout.cell(p,net.minecraft.core.Direction.NORTH,layout.portCell(port)));
                        require(LargeEquipmentAssembly.owns(section,layout,net.minecraft.core.Direction.NORTH,layout.portCell(port))
                                &&mc.getBlockRenderer().getBlockModel(section)!=mc.getModelManager().getMissingModel(),"UHV disconnector terminal section "+port);
                    }
                    mc.options.hideGui=true;
                    if(++settle<20)return;
                    Screenshot.grab(mc.gameDirectory,"ied-uhv-disconnector.png",mc.getMainRenderTarget(),msg->LogUtils.getLogger().info("IED UHV disconnector screenshot: "+msg.getString()));
                    phase=30;return;
                }
                return;
            }
            if(phase==30){
                var file=mc.gameDirectory.toPath().resolve("screenshots").resolve("ied-uhv-disconnector.png");
                if(!Files.isRegularFile(file)||Files.size(file)<1024)return;
                LogUtils.getLogger().info("IED_UHV_DISCONNECTOR_CLIENT_PASS: assembled machine, orientation models and terminal sections");
                mc.getConnection().send(new net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket(mc.player,
                        net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action.PRESS_SHIFT_KEY));
                settle=0;phase=31;return;
            }
            if(phase==31){
                var source=LabRegistry.WIDE_SOURCE.get();
                var divider=LabRegistry.GRID.get(GridKind.UHV_DIVIDER).get();
                var center=mc.player.blockPosition();
                for(var p:net.minecraft.core.BlockPos.betweenClosed(center.offset(-17,-6,-6),center.offset(-13,-3,-2))){
                    if(!mc.level.getBlockState(p).is(source))continue;
                    if(!mc.level.getBlockState(p.south(7)).is(divider))return;
                    for(var origin:java.util.List.of(p.immutable(),p.south(7))){
                        var state=mc.level.getBlockState(origin);
                        var layout=LargeEquipmentAssembly.layout(state);
                        require(layout!=null,"wide laboratory assembly not formed");
                        for(int port=0;port<layout.portCount();port++){
                            var section=mc.level.getBlockState(layout.cell(origin,net.minecraft.core.Direction.NORTH,layout.portCell(port)));
                            require(LargeEquipmentAssembly.owns(section,layout,net.minecraft.core.Direction.NORTH,layout.portCell(port))
                                    &&mc.getBlockRenderer().getBlockModel(section)!=mc.getModelManager().getMissingModel(),"wide laboratory terminal model");
                        }
                        var stack=new net.minecraft.world.item.ItemStack(state.getBlock());
                        require(mc.getItemRenderer().getModel(stack,mc.level,mc.player,0)!=mc.getModelManager().getMissingModel(),
                                "wide laboratory inventory model");
                    }
                    if(++settle<30)return;
                    Screenshot.grab(mc.gameDirectory,"ied-wide-span-lab.png",mc.getMainRenderTarget(),msg->LogUtils.getLogger().info("IED wide-span laboratory screenshot: "+msg.getString()));
                    phase=32;return;
                }
                return;
            }
            if(phase==32){
                var file=mc.gameDirectory.toPath().resolve("screenshots").resolve("ied-wide-span-lab.png");
                if(!Files.isRegularFile(file)||Files.size(file)<1024)return;
                LogUtils.getLogger().info("IED_WIDE_LAB_CLIENT_PASS: physical source and divider, terminal models and inventory models");
                mc.player.connection.send(new net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket(mc.player,
                    net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action.PRESS_SHIFT_KEY));
                detailTab=0;interfacePage=0;settle=0;phase=38;return;
            }
            if(phase==38){
                var entry=LotEInterfaceFixture.ENTRIES[detailTab];
                if(mc.screen==null)return;
                require(mc.screen.getClass().getSimpleName().equals(entry.screen()),"panel "+entry.id()+" got "+mc.screen.getClass().getSimpleName());
                if(++settle<16)return;
                Screenshot.grab(mc.gameDirectory,interfaceFilename(entry.id()),mc.getMainRenderTarget(),msg->LogUtils.getLogger().info("IED interface capture: "+msg.getString()));
                phase=39;return;
            }
            if(phase==39){
                var entry=LotEInterfaceFixture.ENTRIES[detailTab];
                var file=mc.gameDirectory.toPath().resolve("screenshots").resolve(interfaceFilename(entry.id()));
                if(!Files.isRegularFile(file)||Files.size(file)<1024)return;
                if(++interfacePage<pages(mc.screen)){
                    selectInterfacePage(mc.screen,interfacePage);settle=0;phase=38;return;
                }
                interfacePage=0;
                mc.setScreen(null);
                mc.player.connection.send(new net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket(mc.player,
                    net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action.PRESS_SHIFT_KEY));
                if(++detailTab<LotEInterfaceFixture.ENTRIES.length){settle=0;phase=38;return;}
                LogUtils.getLogger().info("IED_INTERFACE_CLIENT_PASS: "+detailTab+" real equipment panels");settle=0;phase=40;return;
            }
            if(phase==40){
                if(!mc.player.getInventory().getItem(0).is(LabRegistry.DM300.get()))return;
                mc.setScreen(new DM300Screen(0));interfacePage=0;settle=0;phase=41;return;
            }
            if(phase==41){
                if(++settle<16)return;
                Screenshot.grab(mc.gameDirectory,"ied-dm300-panel-"+interfacePage+".png",mc.getMainRenderTarget(),msg->LogUtils.getLogger().info("IED DM300 capture: "+msg.getString()));
                phase=42;return;
            }
            if(phase==42){
                var file=mc.gameDirectory.toPath().resolve("screenshots").resolve("ied-dm300-panel-"+interfacePage+".png");
                if(!Files.isRegularFile(file)||Files.size(file)<1024)return;
                if(++interfacePage<4){((DM300Screen)mc.screen).graphicalFixtureTab(interfacePage);settle=0;phase=41;return;}
                if(interfacePage==4){mc.setScreen(new DM300HelpScreen(mc.screen));settle=0;phase=41;return;}
                LogUtils.getLogger().info("IED_DM300_CLIENT_PASS: real inventory instrument and five interface captures");
                mc.setScreen(null);windingAdvance(mc);settle=0;phase=43;return;
            }
            if(phase==43){
                var m=mc.player.blockPosition().offset(-3,-2,-10);
                int draw=WINDING_DRAWN.getOrDefault(m.offset(1,2,0),0);
                if(draw/100!=7||draw%100>=10||draw%100<3){settle=0;return;}
                if(++settle<30)return;
                windingFixture=m;windingCapture(mc,"low-front");phase=44;return;
            }
            if(phase==44){
                if(!windingImageReady(mc,"low-front"))return;
                windingAdvance(mc);settle=0;phase=45;return;
            }
            if(phase==45){
                if(WINDING_DRAWN.getOrDefault(windingFixture.offset(1,2,0),0)!=724||
                   WINDING_DRAWN.getOrDefault(windingFixture.offset(5,2,0),0)!=424){settle=0;return;}
                if(++settle<30)return;
                windingCapture(mc,"full-front");phase=46;return;
            }
            if(phase==46){
                if(!windingImageReady(mc,"full-front"))return;
                windingAdvance(mc);settle=0;phase=47;return;
            }
            if(phase==47){
                if(!mc.player.blockPosition().equals(windingFixture.offset(11,3,10))){settle=0;return;}
                if(++settle<30)return;
                windingCapture(mc,"full-oblique");phase=48;return;
            }
            if(phase==48){
                if(!windingImageReady(mc,"full-oblique"))return;
                windingAdvance(mc);settle=0;phase=49;return;
            }
            if(phase==49){
                if(!mc.player.blockPosition().equals(windingFixture.offset(3,2,-11))){settle=0;return;}
                if(++settle<30)return;
                windingCapture(mc,"full-rear");phase=50;return;
            }
            if(phase==50){
                if(!windingImageReady(mc,"full-rear"))return;
                LogUtils.getLogger().info("IED_WINDING_GRAPHICAL_CLIENT_PASS: actual renderer drew seven-cell primary and four-cell secondary with live low/full density; four screenshots");
                require(IedClientSettings.apply(IedClientSettings.LocaleChoice.MINECRAFT,IedClientSettings.Education.BASIC),"reset disposable client settings");
                vanillaOptions=net.minecraft.network.chat.Component.translatable("menu.options").getString();
                mc.setScreen(new IedSettingsScreen(null));settle=0;phase=51;return;
            }
            if(phase==51){
                require(mc.screen instanceof IedSettingsScreen,"settings screen missing");
                if(++settle<12)return;
                settingsPress(mc.screen,0);settingsPress(mc.screen,1);settingsPress(mc.screen,3);
                require(mc.screen==null,"apply must close settings");
                require(IedClientSettings.locale()==IedClientSettings.LocaleChoice.PT_BR,"PT preference not applied");
                require(IedClientSettings.education()==IedClientSettings.Education.FULL,"education preference not applied");
                require(new net.minecraft.world.item.ItemStack(LabRegistry.SOURCE_ITEM.get()).getHoverName().getString().equals(PREF_PT),"Portuguese item name not resolved");
                require(net.minecraft.network.chat.Component.translatable("menu.options").getString().equals(vanillaOptions),"vanilla language changed");
                IedClientSettings.reloadForFixture();
                require(IedClientSettings.locale()==IedClientSettings.LocaleChoice.PT_BR&&IedClientSettings.education()==IedClientSettings.Education.FULL,"preferences not restored from disk");
                mc.setScreen(new IedSettingsScreen(null));settle=0;phase=52;return;
            }
            if(phase==52){
                if(++settle<12)return;
                Screenshot.grab(mc.gameDirectory,"ied-settings-pt.png",mc.getMainRenderTarget(),msg->LogUtils.getLogger().info("IED settings capture: "+msg.getString()));
                phase=53;return;
            }
            if(phase==53){
                if(!Files.isRegularFile(mc.gameDirectory.toPath().resolve("screenshots/ied-settings-pt.png")))return;
                settingsPress(mc.screen,0);settingsPress(mc.screen,3);
                require(IedClientSettings.locale()==IedClientSettings.LocaleChoice.EN_US,"English preference not applied");
                require(new net.minecraft.world.item.ItemStack(LabRegistry.SOURCE_ITEM.get()).getHoverName().getString().equals(PREF_EN),"English item name not resolved");
                require(net.minecraft.network.chat.Component.translatable("menu.options").getString().equals(vanillaOptions),"vanilla language changed");
                mc.setScreen(new EquipmentGuideScreen(null,"programmable_source"));settle=0;phase=54;return;
            }
            if(phase==54){
                require(mc.screen instanceof EquipmentGuideScreen guide&&guide.pageCount()>=8,"full guide pages missing");
                if(++settle<12)return;
                Screenshot.grab(mc.gameDirectory,"ied-equipment-guide-en.png",mc.getMainRenderTarget(),msg->LogUtils.getLogger().info("IED guide capture: "+msg.getString()));
                phase=55;return;
            }
            if(phase==55){
                if(!Files.isRegularFile(mc.gameDirectory.toPath().resolve("screenshots/ied-equipment-guide-en.png")))return;
                var guide=(EquipmentGuideScreen)mc.screen;
                for(int i=1;i<guide.pageCount();i++)settingsPress(guide,1);
                settle=0;phase=56;return;
            }
            if(phase==56){
                if(++settle<12)return;
                Screenshot.grab(mc.gameDirectory,"ied-equipment-guide-specifications.png",mc.getMainRenderTarget(),msg->LogUtils.getLogger().info("IED guide capture: "+msg.getString()));
                phase=57;return;
            }
            if(phase==57){
                if(!Files.isRegularFile(mc.gameDirectory.toPath().resolve("screenshots/ied-equipment-guide-specifications.png")))return;
                mc.setScreen(new IedSettingsScreen(null));
                settingsPress(mc.screen,2);settingsPress(mc.screen,4);
                require(IedClientSettings.locale()==IedClientSettings.LocaleChoice.EN_US,"cancel changed preferences");
                mc.setScreen(new IedSettingsScreen(null));
                settingsPress(mc.screen,2);settingsPress(mc.screen,3);
                require(IedClientSettings.locale()==IedClientSettings.LocaleChoice.MINECRAFT&&IedClientSettings.education()==IedClientSettings.Education.BASIC,"defaults not restored");
                LogUtils.getLogger().info("IED_SETTINGS_CLIENT_PASS: apply, cancel, defaults, disk reload, two IED languages, vanilla isolation and guide pagination");
                phase=9;mc.stop();return;
            }
            if(mc.screen!=null)return;
            NativeHangingCableEntity hanging=null,route=null;
            for(var entity:mc.level.entitiesForRendering())if(entity instanceof NativeHangingCableEntity cable&&cable.visual()!=null){
                if(cable.visual().routed())route=cable;else hanging=cable;
            }
            if(hanging==null||route==null)return;
            if(phase==1){
                if(!mc.player.getMainHandItem().is(Items.RED_DYE)||!DRAWN.containsKey(hanging.getUUID())||!DRAWN.containsKey(route.getUUID()))return;
                if(mc.player.distanceToSqr(route)>36)return;
                routed=route.getUUID();require((route.visual().color()&0xffffff)==0x3355dd,"original routed color not synchronized");
                require(mc.gameMode.interact(mc.player,route,InteractionHand.MAIN_HAND).consumesAction(),"client interaction did not consume");
                phase=2;return;
            }
            if(!route.getUUID().equals(routed))return;
            var dye=((DyeItem)Items.RED_DYE).getDyeColor().getTextureDiffuseColors();
            int expected=((int)(dye[0]*255)<<16)|((int)(dye[1]*255)<<8)|(int)(dye[2]*255);
            if(phase==2){
                if((route.visual().color()&0xffffff)!=expected||!Integer.valueOf(expected).equals(DRAWN.get(routed)))return;
                if(++settle<20)return;
                Screenshot.grab(mc.gameDirectory,IMAGE,mc.getMainRenderTarget(),msg->LogUtils.getLogger().info("IED screenshot: "+msg.getString()));
                phase=3;return;
            }
            if(phase==3){
                var file=mc.gameDirectory.toPath().resolve("screenshots").resolve(IMAGE);
                if(!Files.isRegularFile(file)||Files.size(file)<1024)return;
                LogUtils.getLogger().info("IED_CABLE_CLIENT_PASS: actual chunk mesh render for both cable forms, server interaction, red frame and screenshot");
                phase=4;settle=0;
            }
        }catch(Exception|LinkageError ex){
            phase=9;LogUtils.getLogger().error("IED_CABLE_CLIENT_FAIL",ex);mc.stop();
        }
    }

    private static int interfacePage;
    private static int pages(net.minecraft.client.gui.screens.Screen screen){
        if(screen instanceof LeadAcidScreen)return 5;
        if(screen instanceof CellPackScreen)return 7;
        if(screen instanceof TransformerScreen)return 4;
        if(screen instanceof TeslaScreen)return 2;
        if(screen instanceof AcGeneratorScreen)return 6;
        return 1;
    }
    private static void selectInterfacePage(net.minecraft.client.gui.screens.Screen screen,int page){
        if(screen instanceof LeadAcidScreen s)s.graphicalFixtureTab(page);
        else if(screen instanceof CellPackScreen s)s.graphicalFixtureTab(page);
        else if(screen instanceof TransformerScreen s)s.graphicalFixtureTab(page);
        else if(screen instanceof TeslaScreen s)s.graphicalFixtureTab(page);
        else if(screen instanceof AcGeneratorScreen s)s.graphicalFixtureTab(page);
    }
    private static String interfaceFilename(String id){return "ied-interface-"+id+(interfacePage==0?"":"-tab-"+interfacePage)+".png";}
}
