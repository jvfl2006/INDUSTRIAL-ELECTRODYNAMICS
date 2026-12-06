package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.*;

/** Portable instrument adapter for the committed native graph. No legacy node,
 * probe, network or wire objects. Selection survives only its exact identity. */
final class NativeDM300Runtime {
    private record Binding(ServerLevel level,UUID generation,ItemStack stack,int slot,EmbeddedDM300Session.Spec spec,long serial){}
    private static final Map<UUID,Binding> BINDINGS=new HashMap<>();
    private static long serial;
    private NativeDM300Runtime(){}
    private static EmbeddedPermanentGrid grid(ServerLevel level){
        var data=NativeAuthorityRuntime.durable(level);return data!=null&&data.healthy()?data.grid():null;
    }
    static void release(UUID id){
        var old=BINDINGS.remove(id);
        if(old!=null){var data=NativeAuthorityRuntime.durable(old.level());if(data!=null&&data.healthy()&&data.generation().equals(old.generation())){data.grid().disconnectInstrument(id);data.grid().setWorldInstrument(id,List.of());}}
    }
    static void unload(ServerLevel level){BINDINGS.entrySet().removeIf(e->e.getValue().level()==level);}
    static boolean selectProbe(ServerPlayer p,ItemStack stack,BlockPos pos,Vec3 hit){
        var level=p.serverLevel();var data=NativeAuthorityRuntime.durable(level);if(data==null||!data.healthy()||p.isSpectator())return false;
        var state=NativeLoadedWorld.state(level,pos);if(state==null||!(state.getBlock() instanceof IedTerminalProvider provider))return false;
        NativeTerminalResolver.Resolved best=null;double score=.65*.65;
        for(int i=0;i<Math.min(32,provider.terminalCount());i++){
            try{
                var r=NativeTerminalResolver.resolve(level,new CableSavedState.Endpoint(pos,i));double d=r.point().distanceToSqr(hit);
                if(d<score&&DM300LeadGeometry.reachable(p.getEyePosition(),r.point())){score=d;best=r;}
            }catch(IllegalArgumentException ex){/* absent physical terminal */}
        }
        if(best==null)return false;
        var t=DM300Item.edit(stack);DM300Item.dimension(p,t);var selected=new CompoundTag();
        selected.putLong("pos",best.endpoint().pos().asLong());selected.putInt("terminal",best.endpoint().terminal());
        selected.putUUID("device",best.device().id());selected.putUUID("generation",data.generation());
        selected.putString("block",net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(level.getBlockState(best.endpoint().pos()).getBlock()).toString());
        boolean black=p.isShiftKeyDown();t.put(black?"black":"red",selected);p.getInventory().setChanged();release(p.getUUID());
        p.displayClientMessage(Component.translatable(black?"ied.dm300.black":"ied.dm300.red"),true);return true;
    }
    private static EmbeddedPermanentGrid.Terminal probe(ServerPlayer p,CompoundTag t,String key,UUID generation){
        if(!t.contains(key,10))return null;
        var tag=t.getCompound(key);
        if(!tag.hasUUID("device")||!tag.hasUUID("generation")||!generation.equals(tag.getUUID("generation")))return null;
        var port=NativeWorldConductors.terminal(p.serverLevel(),BlockPos.of(tag.getLong("pos")),tag.getInt("terminal"));
        return port!=null&&port.terminal().device().equals(tag.getUUID("device"))&&DM300LeadGeometry.reachable(p.getEyePosition(),port.point())?port.terminal():null;
    }
    private static boolean reachable(ServerPlayer p,NativeCableViewState state){
        if(state==null)return false;var eye=p.getEyePosition();
        for(var s:NativeWorldConductors.segments(p.serverLevel(),state))
            if(DM300LeadGeometry.reachable(eye,NativeWorldConductors.closest(s.a(),s.b(),eye)))return true;
        return false;
    }
    private static NativeHangingCableEntity aimed(ServerPlayer p,EmbeddedPermanentGrid grid){
        Vec3 eye=p.getEyePosition(),end=eye.add(p.getLookAngle().scale(DM300LeadGeometry.MAX_REACH));
        var hit=p.pick(DM300LeadGeometry.MAX_REACH,1,false);if(hit.getType()!=HitResult.Type.MISS)end=hit.getLocation();
        NativeHangingCableEntity best=null;double score=Double.POSITIVE_INFINITY;int checked=0;
        for(var cable:p.serverLevel().getEntitiesOfClass(NativeHangingCableEntity.class,new AABB(eye,end).inflate(.35))){
            if(++checked>128)break;var state=NativeWorldConductors.cable(p.serverLevel(),grid,cable.getUUID());
            if(state==null)continue;
            var hitOnCable=io.github.jvfl2006.industrialelectrodynamics.visual.CableRaycast.pick(state.visual(),eye,end,false);
            if(hitOnCable.isEmpty()||!NativeLoadedWorld.loaded(p.serverLevel(),BlockPos.containing(hitOnCable.get().point())))continue;
            double d=eye.distanceToSqr(hitOnCable.get().point());
            if(d<score){score=d;best=cable;}
        }return best;
    }
    static boolean selectClamp(ServerPlayer p,ItemStack stack){
        var grid=grid(p.serverLevel());if(grid==null||p.isSpectator()||!DM300Item.mode(stack).clamp)return false;
        var cable=aimed(p,grid);return cable!=null&&bindClamp(p,stack,cable,grid);
    }
    static boolean selectClamp(ServerPlayer p,ItemStack stack,NativeHangingCableEntity cable){
        var grid=grid(p.serverLevel());return grid!=null&&!p.isSpectator()&&DM300Item.mode(stack).clamp&&aimed(p,grid)==cable&&bindClamp(p,stack,cable,grid);
    }
    private static boolean bindClamp(ServerPlayer p,ItemStack stack,NativeHangingCableEntity cable,EmbeddedPermanentGrid grid){
        if(!reachable(p,NativeWorldConductors.cable(p.serverLevel(),grid,cable.getUUID())))return false;
        var t=DM300Item.edit(stack);DM300Item.dimension(p,t);t.putUUID("wire",cable.getUUID());t.putUUID("wireGeneration",NativeAuthorityRuntime.durable(p.serverLevel()).generation());
        t.putLong("jawUntil",p.level().getGameTime()+10);p.getInventory().setChanged();release(p.getUUID());
        p.displayClientMessage(Component.translatable("ied.dm300.clamp"),true);return true;
    }
    static void tick(ServerPlayer p){
        var id=p.getUUID();var data=NativeAuthorityRuntime.durable(p.serverLevel());var grid=grid(p.serverLevel());
        boolean main=p.getMainHandItem().getItem() instanceof DM300Item;var stack=main?p.getMainHandItem():p.getOffhandItem();int slot=main?p.getInventory().selected:40;
        if(grid==null||!(stack.getItem() instanceof DM300Item)||!p.isAlive()||p.isSpectator()){release(id);RuntimeTelemetry.clearMeter(p);return;}
        var t=DM300Item.edit(stack);if(!t.hasUUID("instrument")){t.putUUID("instrument",UUID.randomUUID());p.getInventory().setChanged();}
        DM300Item.dimension(p,t);var generation=data.generation();var mode=DM300Item.mode(stack);var previous=BINDINGS.get(id);
        var red=probe(p,t,"red",generation);var black=probe(p,t,"black",generation);
        boolean changed=false;
        if(t.contains("red")&&red==null){t.remove("red");changed=true;}
        if(t.contains("black")&&black==null){t.remove("black");changed=true;}
        UUID clamp=t.hasUUID("wire")&&t.hasUUID("wireGeneration")&&generation.equals(t.getUUID("wireGeneration"))?t.getUUID("wire"):null;
        if(clamp!=null&&!reachable(p,NativeWorldConductors.cable(p.serverLevel(),grid,clamp)))clamp=null;
        if(t.contains("wire")&&clamp==null){t.remove("wire");t.remove("wireGeneration");changed=true;}
        if(changed){p.getInventory().setChanged();release(id);previous=null;}
        boolean send=changed||p.tickCount%(20/DM300Item.rate(t))==0;
        CompoundTag out;
        if(mode==DM300Mode.OFF||!mode.supported()){release(id);out=DM300Readout.status(mode,mode==DM300Mode.OFF?"OFF":"NOT IMPLEMENTED");}
        else if(mode.probes&&(red==null||black==null)||mode.clamp&&clamp==null){release(id);out=DM300Readout.status(mode,changed?"DISCONNECTED":"CONNECT / RANGE");}
        else{
            try{
                var spec=new EmbeddedDM300Session.Spec(mode,mode.probes?red:null,mode.probes?black:null,mode.clamp?clamp:null,t.getBoolean("reverse"),DM300Item.ratio(t,"tp"),DM300Item.ratio(t,"tc"));
                if(previous==null||previous.level()!=p.serverLevel()||previous.stack()!=stack||previous.slot()!=slot||!previous.generation().equals(generation)||!previous.spec().equals(spec)||grid.readInstrument(id).isEmpty()){
                    if(previous==null||!previous.spec().equals(spec)||previous.level()!=p.serverLevel()||previous.stack()!=stack||previous.slot()!=slot||!previous.generation().equals(generation))release(id);
                    grid.setWorldInstrument(id,mode.probes?List.of(red,black):List.of());
                    grid.connectInstrument(id,spec);previous=new Binding(p.serverLevel(),generation,stack,slot,spec,++serial);BINDINGS.put(id,previous);
                }
                out=grid.readInstrument(id).orElseGet(()->DM300Readout.status(mode,"SAMPLING"));out.putLong("session",previous.serial());
            }catch(IllegalArgumentException ex){release(id);grid.setWorldInstrument(id,List.of());out=DM300Readout.status(mode,"PROBE CONNECTION");}
        }
        if(!send)return;
        out.putUUID("instrument",t.getUUID("instrument"));out.putDouble("tc",DM300Item.ratio(t,"tc"));out.putDouble("tp",DM300Item.ratio(t,"tp"));
        DM300Network.snapshot(p,slot,out);RuntimeTelemetry.meter(p,slot,out);
    }
}
