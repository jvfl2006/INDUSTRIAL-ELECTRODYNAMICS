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
    private static BlockPos a,b,large;
    private static UUID sourceId,oldLoad;
    private static long startTick;
    private static void require(boolean pass,String reason){if(!pass)throw new IllegalStateException(reason);}
    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent ev){
        if(ev.phase!=TickEvent.Phase.END||!(ev.level instanceof ServerLevel level)||!NativePreviewPolicy.fresh(level)||phase==9)return;
        try{
            require(++age<600,"fresh fixture timeout");require(level.players().isEmpty(),"unexpected players");
            var owner=NativeAuthorityRuntime.durable(level);
            require(owner!=null&&owner.healthy(),"fresh native owner missing or quarantined: "+(owner==null?"absent":owner.failure()));
            var grid=owner.grid();
            if(phase==0){
                require(owner.initial().getList("Devices",10).isEmpty()&&owner.initial().getList("Cables",10).isEmpty(),"fresh authority imported legacy graph");
                var spawn=level.getSharedSpawnPos();int x=(spawn.getX()>>4)*16+4,z=(spawn.getZ()>>4)*16+4;
                a=new BlockPos(x,spawn.getY()+6,z);b=a.offset(4,0,0);large=a.offset(0,0,4);
                if(!level.hasChunkAt(a)||!level.hasChunkAt(b)||!level.hasChunkAt(large))return;
                require(level.isEmptyBlock(a)&&level.isEmptyBlock(b)&&level.isEmptyBlock(large),"fresh fixture occupied");
                require(level.setBlock(a,LabRegistry.SOURCE.get().defaultBlockState(),3),"fresh source placement");
                require(level.setBlock(b,LabRegistry.DEVICES.get(LabKind.RESISTOR_BENCH).get().defaultBlockState(),3),"fresh resistor placement");
                var block=LabRegistry.DEVICES.get(LabKind.RESISTOR_INDUSTRIAL).get();
                var state=block.defaultBlockState().setValue(LargeEquipmentAssembly.LARGE,true);
                require(level.setBlock(large,state,3),"fresh large resistor placement");
                block.setPlacedBy(level,large,state,null,new ItemStack(block));
                phase=1;return;
            }
            if(phase==1){
                require(grid.status().devices()==3&&grid.status().residentViews()==3,"queued devices not admitted");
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
                ((LabDeviceEntity)level.getBlockEntity(b)).configure(0,10);
                require(source.saveWithoutMetadata().getCompound("IEDSource").getDouble("DC")==24,"fresh source projection stale");
                var material=NativeCableMaterial.of(io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile.IED_COPPER_16_INSULATED);
                for(int i=0;i<2;i++){
                    var from=NativeCablePlacement.select(level,new CableSavedState.Endpoint(a,i));
                    var to=NativeCablePlacement.select(level,new CableSavedState.Endpoint(b,i));
                    require(NativeAuthorityRuntime.installNativeCable(level,NativeCablePlacement.prepare(level,from,to,material,-1)),"fresh native cable install");
                }
                startTick=owner.totalTicks();phase=2;return;
            }
            if(phase==2&&owner.totalTicks()>=startTick+5){
                require(grid.observeSource(sourceId).snapshot().orElseThrow().deliveredJoules()>0,"fresh source energy not delivered");
                require(level.getBlockEntity(a) instanceof NativeProgrammableSourceEntity,"fresh source view replaced by legacy implementation");
                require(((NativeProgrammableSourceEntity)level.getBlockEntity(a)).report().getString().contains("24.000 V"),"native source report stale");
                require(level.removeBlock(b,false)&&grid.status().devices()==1&&grid.status().cables()==0,"fresh connected removal failed");
                require(level.setBlock(b,LabRegistry.DEVICES.get(LabKind.RESISTOR_BENCH).get().defaultBlockState(),3),"fresh replacement placement failed");
                phase=3;return;
            }
            if(phase==3){
                require(grid.status().devices()==2&&grid.status().residentViews()==2&&grid.status().cables()==0,"fresh replacement topology invalid");
                require(!grid.deviceAt(b.asLong()).orElseThrow().equals(oldLoad),"replacement reused device identity");
                LogUtils.getLogger().info("IED_NATIVE_FRESH_PASS: native source registration, empty authority, direct placement, verified multiblock lifecycle, real native solve, connected destruction and replacement");
                phase=9;level.getDataStorage().save();level.getServer().halt(false);
            }
        }catch(RuntimeException|LinkageError ex){
            phase=9;LogUtils.getLogger().error("IED_AUTHORITY_SMOKE_FAIL",ex);level.getServer().halt(false);
        }
    }
}
