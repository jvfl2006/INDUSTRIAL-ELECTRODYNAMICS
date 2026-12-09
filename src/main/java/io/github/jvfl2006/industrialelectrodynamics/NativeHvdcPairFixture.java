package io.github.jvfl2006.industrialelectrodynamics;

import static io.github.jvfl2006.industrialelectrodynamics.NativeCreateGameChainFixture.id;
import static io.github.jvfl2006.industrialelectrodynamics.NativeCreateGameChainFixture.put;
import static io.github.jvfl2006.industrialelectrodynamics.NativeCreateGameChainFixture.wire;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Placed Minecraft station pair lifecycle, deliberately unpowered.
 * Loaded high-range conversion is covered separately by the graph tests. */
final class NativeHvdcPairFixture {
    private final BlockPos rectifier,inverter;
    private final List<BlockPos> modules=new ArrayList<>();
    private final int originalDevices,originalCables;
    private final BlockPos removed;
    private long started;
    private int stage;
    NativeHvdcPairFixture(ServerLevel level,BlockPos origin,EmbeddedPermanentGrid grid,long tick){
        rectifier=origin;inverter=origin.west(3);
        originalDevices=grid.status().devices();originalCables=grid.status().cables();
        place(level,rectifier,Direction.NORTH);
        place(level,inverter,Direction.SOUTH);
        removed=modules.get(0);started=tick;
    }
    private void place(ServerLevel level,BlockPos pos,Direction facing){
        var rating=HvdcRating.HV69;
        put(level,pos,LabRegistry.HVDC.get(rating).get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,facing));
        for(var slot:HvdcStructure.slots(rating)){
            var cell=HvdcStructure.position(pos,facing,slot);
            put(level,cell,LabRegistry.HVDC_MODULES.get(slot.role()).get().defaultBlockState());
            modules.add(cell);
        }
    }
    private static void require(boolean condition,String reason){
        if(!condition)throw new IllegalStateException("Placed game HVDC pair: "+reason);
    }
    private static void command(ServerLevel level,BlockPos pos,CompoundTag cmd){
        require(NativeAuthorityRuntime.configureFamily(level,(IedDeviceBlockEntity)level.getBlockEntity(pos),cmd),"command "+pos);
    }
    private static CompoundTag run(boolean rectify){
        var cmd=new CompoundTag();
        cmd.putBoolean("enabled",true);cmd.putBoolean("acToDc",rectify);
        cmd.putDouble("acTarget",120);cmd.putDouble("dcTarget",240);cmd.putDouble("hz",60);
        return cmd;
    }
    boolean step(ServerLevel level,NativeAuthoritySavedData owner){
        var g=owner.grid();long tick=owner.totalTicks();
        if(stage==0){
            if(g.deviceAt(rectifier.asLong()).isEmpty()||g.deviceAt(inverter.asLong()).isEmpty()){
                require(tick-started<100,"registration");return false;
            }
            if(!g.livePanel(id(g,rectifier)).getBoolean("formed")||!g.livePanel(id(g,inverter)).getBoolean("formed")){
                require(tick-started<100,"formation");return false;
            }
            wire(level,rectifier,3,inverter,3);wire(level,rectifier,4,inverter,4);
            require(g.status().cables()==originalCables+2,"paired cable registration");
            command(level,rectifier,run(true));command(level,inverter,run(false));
            require(g.livePanel(id(g,rectifier)).getBoolean("enabled")&&g.livePanel(id(g,inverter)).getBoolean("enabled"),"independent direction commands");
            stage=1;started=tick;return false;
        }
        if(stage==1){
            if(tick-started<5)return false;
            var stop=new CompoundTag();stop.putBoolean("stop",true);
            command(level,inverter,stop);
            require("STOPPED".equals(g.livePanel(id(g,inverter)).getString("status")),"immediate STOP");
            require(level.removeBlock(removed,false),"valve removal");
            stage=2;started=tick;return false;
        }
        var panel=g.livePanel(id(g,rectifier));
        if(panel.getBoolean("formed")){
            require(tick-started<40,"missing module not detected");return false;
        }
        require(!panel.getBoolean("enabled")&&"STRUCTURE LOST".equals(panel.getString("fault")),"structure loss latch "+panel);
        require(g.livePanel(id(g,inverter)).getBoolean("formed")&&!g.livePanel(id(g,inverter)).getBoolean("enabled"),"independent station state");
        require(level.removeBlock(rectifier,false)&&level.removeBlock(inverter,false),"controller cleanup");
        for(var pos:modules)if(!pos.equals(removed))require(level.removeBlock(pos,false),"module cleanup "+pos);
        require(g.status().devices()==originalDevices&&g.status().cables()==originalCables,"orphan graph entries");
        LogUtils.getLogger().info("IED_NATIVE_HVDC_PAIR_LIFECYCLE_PASS: two placed virtual stations, paired DC terminals, STOP, missing module trip and cleanup; no powered transfer");
        return true;
    }
}
