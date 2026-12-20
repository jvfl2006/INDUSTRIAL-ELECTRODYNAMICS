package io.github.jvfl2006.industrialelectrodynamics;

import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings;
import com.mojang.logging.LogUtils;

// CI-only fixture, copied into the development source set by the disposable-world workflow.
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class DeepSaveFixture {
    private static int phase,age;
    private static boolean admissionFault;
    private static final java.util.concurrent.CountDownLatch numericalEntered=new java.util.concurrent.CountDownLatch(1),numericalRelease=new java.util.concurrent.CountDownLatch(1);
    private static final java.util.concurrent.atomic.AtomicReference<String> numericalThread=new java.util.concurrent.atomic.AtomicReference<>();
    private static final java.util.concurrent.atomic.AtomicReference<RuntimeException> numericalEditError=new java.util.concurrent.atomic.AtomicReference<>();
    private static double[] heldEnergy;private static long heldTick;
    private static Object field(Object object,String name){try{var f=object.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(object);}catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}}
    private static final Map<BlockPos,UUID> originalPlacementIds=new HashMap<>();
    private static long tick;
    private static final BlockPos[] sources=new BlockPos[5],loads=new BlockPos[5];
    private static final UUID[] sourceIds=new UUID[5],loadIds=new UUID[5];
    private static CompoundTag manifest;
    private static void require(boolean ok,String why){if(!ok)throw new IllegalStateException(why);}
    private static Path root(ServerLevel l){return l.getServer().getWorldPath(LevelResource.ROOT);}
    private static double energy(EmbeddedPermanentGrid g,UUID id){return g.observeSource(id).snapshot().orElseThrow().deliveredJoules();}
    @SubscribeEvent public static void run(TickEvent.LevelTickEvent ev){
        String mode=System.getenv("IED_DEEP_SAVE_PHASE");
        if(mode==null||FMLEnvironment.production||ev.phase!=TickEvent.Phase.END||
            !(ev.level instanceof ServerLevel l)||l!=l.getServer().overworld()||
            !l.getServer().isDedicatedServer()||!"ied_deep_recovery_world".equals(l.getServer().getWorldData().getLevelName())||phase==99)return;
        try{
            require(++age<1200,"fixture timeout "+phase);
            require(l.players().isEmpty(),"unexpected players");
            var o=NativeAuthorityRuntime.durable(l);
            if(o==null){require(age<100,"authority absent");return;}
            require(o.healthy(),"authority unhealthy: "+o.failure());
            var g=o.grid();
            if("create".equals(mode)){
                if(phase==0){
                    var spawn=l.getSharedSpawnPos();int x=(spawn.getX()>>4)*16+4,z=(spawn.getZ()>>4)*16+4;
                    for(int j=0;j<5;j++){
                        sources[j]=new BlockPos(x+(j%2)*6,spawn.getY()+8+(j/4)*4,z+((j/2)%2)*6);
                        loads[j]=sources[j].offset(3,0,0);
                        if(!l.hasChunkAt(sources[j])||!l.hasChunkAt(loads[j]))return;
                    }
                    for(int j=0;j<5;j++){
                        require(l.isEmptyBlock(sources[j])&&l.isEmptyBlock(loads[j]),"occupied position");
                        require(l.setBlock(sources[j],LabRegistry.SOURCE.get().defaultBlockState(),3),"place source");
                        require(l.setBlock(loads[j],LabRegistry.DEVICES.get(LabKind.RESISTOR_BENCH).get().defaultBlockState(),3),"place resistor");
                    }
                    for(int j=0;j<5;j++){
                        originalPlacementIds.put(sources[j],((IedDeviceBlockEntity)l.getBlockEntity(sources[j])).nativeDeviceToken());
                        originalPlacementIds.put(loads[j],((IedDeviceBlockEntity)l.getBlockEntity(loads[j])).nativeDeviceToken());
                    }
                    phase=1;return;
                }
                if(phase==1){
                    if("1".equals(System.getenv("IED_DEEP_PLACEMENT_REJECT"))&&!admissionFault&&o.editing()){
                        // Roll back a real pending physical placement at the
                        // accepted-frame boundary, without placing the block again.
                        admissionFault=true;o.fail("fixture: rejected pending physical admission");
                        LogUtils.getLogger().info("IED_DEEP_ADMISSION_INJECTED");return;
                    }
                    for(int j=0;j<5;j++){
                        var a=g.deviceAt(sources[j].asLong());var b=g.deviceAt(loads[j].asLong());
                        if(a.isEmpty()||b.isEmpty())return;sourceIds[j]=a.get();loadIds[j]=b.get();
                    }
                    for(var e:originalPlacementIds.entrySet())require(g.deviceAt(e.getKey().asLong()).orElseThrow().equals(e.getValue()),"placement UUID changed");
                    if("1".equals(System.getenv("IED_DEEP_PLACEMENT_REJECT"))){require(admissionFault,"admission fault not exercised");LogUtils.getLogger().info("IED_DEEP_ADMISSION_RETRY_PASS: all original physical IDs admitted without replacement");}
                    var material=NativeCableMaterial.of(io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile.IED_COPPER_16_INSULATED);
                    for(int j=0;j<5;j++){
                        ((NativeProgrammableSourceEntity)l.getBlockEntity(sources[j])).configure(new SourceSettings(true,24,0,0,0,.25,100));
                        ((NativeLabDeviceEntity)l.getBlockEntity(loads[j])).configure(0,100);
                        for(int i=0;i<2;i++){
                            var a=NativeCablePlacement.select(l,new CableSavedState.Endpoint(sources[j],i));var b=NativeCablePlacement.select(l,new CableSavedState.Endpoint(loads[j],i));
                            require(NativeAuthorityRuntime.installNativeCable(l,NativeCablePlacement.prepare(l,a,b,material,-1)),"physical cable");
                        }
                    }
                    phase=2;tick=o.totalTicks();return;
                }
                if(phase==2&&o.totalTicks()>=tick+15){
                    require(g.status().devices()==10&&g.status().cables()==10&&g.status().islands()==5,"wrong baseline graph "+g.status());
                    if("1".equals(System.getenv("IED_DEEP_NUMERICAL_HOLD"))){
                        require(o.queueEdit(owned->{
                            var watched=(Set<?>)field(owned,"effectMonitors");
                            var edge=owned.save().getList("Cables",10).stream().map(t->(CompoundTag)t)
                                .filter(c->sourceIds[2].equals(c.getUUID("A"))||sourceIds[2].equals(c.getUUID("B"))).findFirst().orElseThrow();
                            owned.monitorCable(edge.getUUID("Id"));
                            owned.connectInstrument(new UUID(0,900),new EmbeddedDM300Session.Spec(DM300Mode.DCV,
                                new EmbeddedPermanentGrid.Terminal(sourceIds[2],0),new EmbeddedPermanentGrid.Terminal(sourceIds[2],1),null,false,1,1));
                            require(watched.contains(new EmbeddedPermanentGrid.Terminal(sourceIds[2],0)),"actual effect terminal not watched");
                            var net=(io.github.jvfl2006.industrialelectrodynamics.solverlab.ElectricalNetwork)field(((Map<?,?>)field(owned,"byDevice")).get(sourceIds[2]),"network");
                            int stamp=net.getStamp();
                            net.innerHooks.add(new io.github.jvfl2006.industrialelectrodynamics.solverlab.ISolverHook(){
                                public Collection<io.github.jvfl2006.industrialelectrodynamics.solverlab.IElectricNode> coupledNodes(){return List.of();}
                                public void addResidual(io.github.jvfl2006.industrialelectrodynamics.solverlab.IResidualAdder r){
                                    if(net.getStamp()<stamp+2)return;
                                    numericalThread.set(Thread.currentThread().getName());numericalEntered.countDown();
                                    try{if(!numericalRelease.await(20,java.util.concurrent.TimeUnit.SECONDS))throw new IllegalStateException("fixture latch deadline");}
                                    catch(InterruptedException ex){Thread.currentThread().interrupt();throw new IllegalStateException(ex);}
                                }
                            });
                        },numericalEditError::set),"numerical fixture edit not admitted");
                        tick=o.totalTicks();phase=5;return;
                    }
                    manifest=new CompoundTag();var records=new ListTag();
                    for(int j=0;j<5;j++){
                        var e=new CompoundTag();e.putUUID("Source",sourceIds[j]);e.putUUID("Load",loadIds[j]);e.putLong("SourcePos",sources[j].asLong());e.putLong("LoadPos",loads[j].asLong());
                        double v=energy(g,sourceIds[j]);require(v>0&&!g.suspended(sourceIds[j]),"baseline energy "+j);e.putDouble("J",v);records.add(e);
                    }
                    manifest.put("Circuits",records);manifest.putLong("Ticks",o.totalTicks());
                    NbtIo.writeCompressed(manifest,root(l).resolve("deep-manifest.nbt").toFile());
                    phase=99;l.getDataStorage().save();LogUtils.getLogger().info("IED_DEEP_WORLD_CREATE_PASS: five registered live circuits");l.getServer().halt(false);
                }
                if(phase==5){
                    require(numericalEditError.get()==null,"numerical fixture edit rejected: "+numericalEditError.get());
                    if(numericalEntered.getCount()!=0){require(o.totalTicks()<tick+30,"numerical hook did not execute");return;}
                    require("IED-island-worker".equals(numericalThread.get()),"actual world solve ran on shared owner: "+numericalThread.get());
                    heldTick=o.totalTicks();heldEnergy=new double[5];for(int i:new int[]{0,1,3,4})heldEnergy[i]=energy(g,sourceIds[i]);
                    phase=6;return;
                }
                if(phase==6&&o.totalTicks()>heldTick){
                    require(numericalRelease.getCount()==1&&g.retiredNumericalCount()>0,"old numerical task not held");
                    for(int i:new int[]{0,1,3,4})require(!g.suspended(sourceIds[i])&&energy(g,sourceIds[i])>heldEnergy[i],"healthy circuit did not progress "+i);
                    numericalRelease.countDown();phase=99;l.getDataStorage().save();
                    LogUtils.getLogger().info("IED_DEEP_WORLD_NUMERICAL_HOLD_PASS: actual watched circuits advanced while old solver held");
                    LogUtils.getLogger().info("IED_DEEP_WORLD_CREATE_PASS: five registered live circuits");
                    l.getServer().halt(false);
                }
                return;
            }
            if(phase==0){
                manifest=NbtIo.readCompressed(root(l).resolve("deep-manifest.nbt").toFile());
                tick=o.totalTicks();phase=3;return;
            }
            if(phase==3&&o.totalTicks()>=tick+15){
                var records=manifest.getList("Circuits",10);
                var cp=o.checkpoint();var healthyIds=new HashSet<UUID>();
                for(int j=0;j<5;j++){
                    var e=records.getCompound(j);var a=e.getUUID("Source");var b=e.getUUID("Load");
                    if(e.getBoolean("Damaged"))continue;
                    require(g.deviceAt(e.getLong("SourcePos")).orElseThrow().equals(a),"healthy source UUID changed "+j);
                    require(g.deviceAt(e.getLong("LoadPos")).orElseThrow().equals(b),"healthy load UUID changed "+j);
                    double actual=energy(g,a);
                    require(Double.isFinite(actual)&&actual>e.getDouble("J")&&!g.suspended(a),"healthy source not advancing "+j);
                    e.putDouble("J",actual);healthyIds.add(a);healthyIds.add(b);
                    LogUtils.getLogger().info("IED_DEEP_WORLD_ENERGY: circuit {} source {} J {}",j,a,actual);
                }
                int healthyEdges=0;
                for(var t:cp.getList("Cables",10)){
                    var c=(CompoundTag)t;if(healthyIds.contains(c.getUUID("A"))&&healthyIds.contains(c.getUUID("B")))healthyEdges++;
                }
                require(healthyEdges==2*healthyIds.size()/2,"lost healthy physical cables "+healthyEdges);
                for(var t:manifest.getList("Retire",11))require(o.retiredCable(NbtUtils.loadUUID(t)),"damaged cable not retired");
                for(var t:cp.getList("Devices",10)){
                    String k=((CompoundTag)t).getString("Type");require(!k.startsWith("dc_dc:")&&!k.equals("DEEP_UNKNOWN_DEVICE"),"bad record survived "+k);
                }
                if("upgrade".equals(mode)){
                    require(healthyIds.size()==10&&healthyEdges==10,"incomplete migration");
                    require(o.totalTicks()>manifest.getLong("Ticks"),"nonmonotonic authority time");
                    manifest.putLong("Ticks",o.totalTicks());
                    NbtIo.writeCompressed(manifest,root(l).resolve("deep-manifest.nbt").toFile());
                    phase=99;l.getDataStorage().save();
                    LogUtils.getLogger().info("IED_UPGRADE_PASS devices=10 cables=10 ticks={}",o.totalTicks());
                    l.getServer().halt(false);return;
                }
                byte[] corrupt=Files.readAllBytes(root(l).resolve("deep-corrupt-original.bin"));
                int backups=0;boolean exact=false;
                try(var files=Files.list(root(l).resolve("data"))){
                    for(var f:files.filter(p->p.getFileName().toString().endsWith(".bak")).toList()){
                        backups++;if(Arrays.equals(corrupt,Files.readAllBytes(f)))exact=true;
                    }
                }
                require(exact,"no exact original-file backup");
                if("verify".equals(mode))manifest.putInt("BackupCount",backups);
                else require(backups==manifest.getInt("BackupCount"),"recovery duplicated on second restart");
                manifest.putLong("Ticks",o.totalTicks());NbtIo.writeCompressed(manifest,root(l).resolve("deep-manifest.nbt").toFile());
                phase=99;l.getDataStorage().save();
                LogUtils.getLogger().info("IED_DEEP_WORLD_{}_PASS: healthy devices {}, cables {}, exact backup, accepted ticks {}",mode.toUpperCase(Locale.ROOT),healthyIds.size(),healthyEdges,o.totalTicks());
                l.getServer().halt(false);
            }
        }catch(Throwable t){numericalRelease.countDown();phase=99;LogUtils.getLogger().error("IED_DEEP_WORLD_FAIL",t);l.getServer().halt(false);}
    }
}
