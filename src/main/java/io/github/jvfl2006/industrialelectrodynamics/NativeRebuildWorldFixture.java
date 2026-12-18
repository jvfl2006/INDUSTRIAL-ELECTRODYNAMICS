package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.logging.LogUtils;
import io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings;
import io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile;
import java.nio.file.Files;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Real Forge startup/restart regression for detached admission and accepted publication.
 * Explicit CI opt-in, never runs in production or a user world. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class NativeRebuildWorldFixture {
    private static int age,phase,acks;
    private static long startTick;
    private static UUID sourceId,loadId;
    private static final UUID[] cables=new UUID[2];
    static boolean enabled(){return "1".equals(System.getenv("IED_REBUILD_SMOKE"));}
    private static void require(boolean ok,String why){if(!ok)throw new IllegalStateException(why);}
    private static BlockPos source(ServerLevel l){var s=l.getSharedSpawnPos();return new BlockPos((s.getX()>>4)*16+4,s.getY()+6,(s.getZ()>>4)*16+4);}
    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent e){
        if(!enabled()||e.phase!=TickEvent.Phase.END||!(e.level instanceof ServerLevel l)||!NativePreviewPolicy.freshFixture(l)||phase==99)return;
        try{
            require(++age<1800,"async world smoke deadline phase="+phase);
            require(l.players().isEmpty(),"unexpected players");
            var owner=NativeAuthorityRuntime.durable(l);
            require(owner!=null&&owner.healthy(),"authority unhealthy "+(owner==null?"absent":owner.failure()));
            var a=source(l);var b=a.offset(4,0,0);var g=owner.grid();
            var receipt=l.getServer().getWorldPath(LevelResource.ROOT).resolve("ied-rebuild-test-receipt.txt");
            if(!NativeLoadedWorld.loaded(l,a)||!NativeLoadedWorld.loaded(l,b))return;
            if(NativePreviewPolicy.freshRestart()){
                if(owner.totalTicks()<owner.restoredTicks()+10)return;
                var saved=Files.readAllLines(receipt);
                require(owner.generation().toString().equals(saved.get(0)),"generation changed");
                sourceId=UUID.fromString(saved.get(1));loadId=UUID.fromString(saved.get(2));
                require(g.deviceAt(a.asLong()).orElseThrow().equals(sourceId)&&g.deviceAt(b.asLong()).orElseThrow().equals(loadId),"device identity changed");
                require(g.cableSpec(UUID.fromString(saved.get(3))).isPresent()&&g.cableSpec(UUID.fromString(saved.get(4))).isPresent(),"cable identity changed");
                require(!g.suspended(sourceId)&&!g.suspended(loadId)&&g.suspendedIslandCount()==0,"restored network suspended");
                require(g.observeSource(sourceId).snapshot().orElseThrow().deliveredJoules()>Double.parseDouble(saved.get(5)),"energy history did not advance");
                LogUtils.getLogger().info("IED_REBUILD_RESTART_PASS");
                phase=99;l.getDataStorage().save();l.getServer().halt(false);return;
            }
            if(phase==0){
                require(g.status().devices()==0&&g.status().cables()==0,"not a fresh graph");
                require(l.setBlock(a,LabRegistry.SOURCE.get().defaultBlockState(),3),"source placement");
                require(l.setBlock(b,LabRegistry.DEVICES.get(LabKind.RESISTOR_BENCH).get().defaultBlockState(),3),"load placement");
                phase=1;return;
            }
            if(phase==1){
                var sa=g.deviceAt(a.asLong());var sb=g.deviceAt(b.asLong());
                if(sa.isEmpty()||sb.isEmpty())return;
                var av=(NativeProgrammableSourceEntity)l.getBlockEntity(a);var bv=(NativeLabDeviceEntity)l.getBlockEntity(b);
                sourceId=sa.get();loadId=sb.get();
                if(!owner.deviceViews().matches(a.asLong(),sourceId,av)||!owner.deviceViews().matches(b.asLong(),loadId,bv))return;
                av.configure(new SourceSettings(true,24,0,0,0,.25,100));bv.configure(0,10);
                phase=2;return;
            }
            if(phase==2){
                if(owner.editing())return;
                require(owner.projectDevice(a.asLong(),sourceId,"source").orElseThrow().getCompound("IEDSource").getDouble("DC")==24,"source configuration not accepted");
                var material=NativeCableMaterial.of(CableProfile.IED_COPPER_16_INSULATED);
                for(int i=0;i<2;i++){
                    var from=NativeCablePlacement.select(l,new CableSavedState.Endpoint(a,i));var to=NativeCablePlacement.select(l,new CableSavedState.Endpoint(b,i));
                    var cable=NativeCablePlacement.prepare(l,from,to,material,-1);cables[i]=cable.id();
                    require(NativeAuthorityRuntime.queueNativeInstall(l,cable,null,error->{if(error!=null)throw error;acks++;}),"cable queue rejected");
                }
                phase=3;return;
            }
            if(phase==3){
                if(acks!=2)return;
                require(g.cableSpec(cables[0]).isPresent()&&g.cableSpec(cables[1]).isPresent(),"accepted cables absent");
                startTick=owner.totalTicks();phase=4;return;
            }
            if(phase==4&&owner.totalTicks()>=startTick+12){
                require(g.suspendedIslandCount()==0&&!g.suspended(sourceId),"energized network suspended");
                double energy=g.observeSource(sourceId).snapshot().orElseThrow().deliveredJoules();
                require(energy>0&&Double.isFinite(energy),"no accepted energy");
                Files.write(receipt,java.util.List.of(owner.generation().toString(),sourceId.toString(),loadId.toString(),cables[0].toString(),cables[1].toString(),Double.toString(energy)));
                LogUtils.getLogger().info("IED_REBUILD_FRESH_PASS");
                phase=99;l.getDataStorage().save();l.getServer().halt(false);
            }
        }catch(Exception|LinkageError ex){phase=99;LogUtils.getLogger().error("IED_REBUILD_SMOKE_FAIL",ex);l.getServer().halt(false);}
    }
}
