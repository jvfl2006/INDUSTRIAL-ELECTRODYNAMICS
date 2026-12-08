package io.github.jvfl2006.industrialelectrodynamics;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile;
import io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings;

/** Ordinary, low-energy sandbox test scene, not a rating or design test.
 * Real registered Minecraft blocks and native cable ownership; no solver
 * injection, simulated mechanical input, or changes to protection settings. */
final class NativeIndustrialGameChainFixture {
    private final BlockPos first,second,source,load,meter;
    private final List<BlockPos> placed=new ArrayList<>();
    private final int baselineDevices,baselineCables;
    private long started;
    private int phase;
    NativeIndustrialGameChainFixture(BlockPos base,EmbeddedPermanentGrid grid){
        first=base;second=base.east(7);
        source=base.offset(-2,0,2);load=base.offset(12,0,2);meter=base.offset(14,0,2);
        baselineDevices=grid.status().devices();baselineCables=grid.status().cables();
    }
    private static void require(boolean ok,String why){if(!ok)throw new IllegalStateException("Industrial game chain: "+why);}
    private void put(ServerLevel level,BlockPos p,BlockState state){
        require(NativeLoadedWorld.loaded(level,p)&&level.isEmptyBlock(p)&&level.setBlock(p,state,3),"placement "+p);
        placed.add(p);
    }
    private void assembly(ServerLevel level,BlockPos base,boolean heavy){
        var console=heavy?LabRegistry.EHV_INDUSTRIAL_SUPERVISOR.get():LabRegistry.HV_INDUSTRIAL_SUPERVISOR.get();
        put(level,base,console.defaultBlockState());
        int top=heavy?7:3;
        for(int x=1;x<=3;x++)for(int y=-1;y<=top;y++){
            if(x==2&&y!=-1&&y!=top)continue;
            var part=x!=2&&(y==0||heavy&&x==1&&y==4)?(x==1?LabRegistry.LINKED_PRIMARY.get():LabRegistry.LINKED_SECONDARY.get()):LabRegistry.PARTS.get("module_core_straight").get();
            put(level,base.offset(x,y,0),part.defaultBlockState());
        }
        var pack=LabRegistry.PARTS.get("uhv_core_pack").get();
        put(level,base.offset(2,-2,0),pack.defaultBlockState().setValue(UhvCorePackBlock.FACING,Direction.UP));
        if(heavy)put(level,base.offset(2,-1,1),pack.defaultBlockState().setValue(UhvCorePackBlock.FACING,Direction.NORTH));
    }
    void place(ServerLevel level,long tick){
        assembly(level,first,false);assembly(level,second,true);
        put(level,source,LabRegistry.SOURCE.get().defaultBlockState());
        put(level,load,LabRegistry.DEVICES.get(LabKind.RESISTOR_BENCH).get().defaultBlockState());
        put(level,meter,LabRegistry.DEVICES.get(LabKind.QUALITY_RECORDER).get().defaultBlockState());
        started=tick;phase=1;
    }
    private static UUID id(EmbeddedPermanentGrid g,BlockPos p){return g.deviceAt(p.asLong()).orElseThrow();}
    private static boolean formed(EmbeddedPermanentGrid g,BlockPos p){return g.deviceAt(p.asLong()).map(id->g.livePanel(id).getBoolean("formed")).orElse(false);}
    private static void wire(ServerLevel level,BlockPos a,BlockPos b,int index){
        var mat=NativeCableMaterial.of(CableProfile.IED_COPPER_16_INSULATED);
        var from=NativeCablePlacement.select(level,new CableSavedState.Endpoint(a,index));
        var to=NativeCablePlacement.select(level,new CableSavedState.Endpoint(b,index));
        require(NativeAuthorityRuntime.installNativeCable(level,NativeCablePlacement.prepare(level,from,to,mat,-1)),"native cable installation");
    }
    boolean step(ServerLevel level,NativeAuthoritySavedData owner){
        var g=owner.grid();long now=owner.totalTicks();
        if(phase==1){
            if(!formed(g,first)||!formed(g,second)||List.of(source,load,meter).stream().anyMatch(p->g.deviceAt(p.asLong()).isEmpty())){
                require(now-started<60,"formed game machines or devices unavailable");return false;
            }
            for(int j=0;j<2;j++){
                wire(level,source,first.east(),j);
                wire(level,first.east(3),second.east(),j);
                wire(level,second.east(3),load,j);
                wire(level,load,meter,j);
            }
            require(NativeAuthorityRuntime.configureResistor(level,(IedDeviceBlockEntity)level.getBlockEntity(load),100),"load settings");
            ((NativeProgrammableSourceEntity)level.getBlockEntity(source)).configure(new SourceSettings(true,0,24,60,0,.25,100));
            started=now;phase=2;return false;
        }
        if(phase==2){
            if(now-started<60)return false;
            var a=g.livePanel(id(g,first));var b=g.livePanel(id(g,second));var reading=g.livePanel(id(g,meter));
            double delivered=g.observeSource(id(g,source)).snapshot().orElseThrow().deliveredJoules();
            double absorbed=g.deviceState(id(g,load)).getCompound("IEDDevice").getDouble("dissipated");
            double copper=a.getDouble("copperLossJ")+b.getDouble("copperLossJ");
            if(!reading.getBoolean("measured")||reading.getDouble("vrms")<=.01||absorbed<=.001){
                require(now-started<160,"no measured sandbox load delivery: "+reading.getDouble("vrms")+" / "+absorbed);return false;
            }
            require(!g.suspended(id(g,source))&&a.getBoolean("formed")&&b.getBoolean("formed"),"cascade lost native island");
            require(delivered>0&&copper>=0&&Double.isFinite(copper),"invalid game energy ledger");
            require(absorbed+copper<=delivered+Math.max(.02,Math.abs(delivered)*.03),"sandbox energy budget exceeded");
            require(reading.getCompound("qualityHistory").getList("windows",10).size()>0,"missing historical measurement");
            ((NativeProgrammableSourceEntity)level.getBlockEntity(source)).setEnabled(false);
            started=now;phase=3;return false;
        }
        if(phase==3){
            if(now-started<20)return false;
            for(int j=placed.size()-1;j>=0;j--)require(level.removeBlock(placed.get(j),false),"cleanup "+placed.get(j));
            require(g.status().devices()==baselineDevices&&g.status().cables()==baselineCables,"orphan native topology");
            com.mojang.logging.LogUtils.getLogger().info("IED_NATIVE_INDUSTRIAL_CHAIN_PASS: ordinary sandbox two-stage assembly, physical cables, measured load, energy budget, source stop and cleanup");
            phase=4;return true;
        }
        return phase==4;
    }
}
