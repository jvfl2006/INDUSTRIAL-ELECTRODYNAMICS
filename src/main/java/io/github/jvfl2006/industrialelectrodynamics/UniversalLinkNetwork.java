package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.ics.UniversalLinkChannels;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

final class UniversalLinkNetwork {
    private static final String VERSION="3";
    private static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(new ResourceLocation(IndustrialElectrodynamics.MOD_ID,"universal_link"),()->VERSION,VERSION::equals,VERSION::equals);
    static final int SELECT=0,ASSIGN=1,REMOVE=2,REFRESH=3,SLOT=4;
    record Command(InteractionHand hand,int action,String channel,String metric){}
    record Snapshot(InteractionHand hand,boolean open,CompoundTag data){}
    static void init(){
        CHANNEL.registerMessage(0,Command.class,(m,b)->{b.writeEnum(m.hand());b.writeVarInt(m.action());b.writeUtf(m.channel(),32);b.writeUtf(m.metric(),48);},
            b->new Command(b.readEnum(InteractionHand.class),b.readVarInt(),b.readUtf(32),b.readUtf(48)),UniversalLinkNetwork::receive,Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1,Snapshot.class,(m,b)->{b.writeEnum(m.hand());b.writeBoolean(m.open());b.writeNbt(m.data());},
            b->new Snapshot(b.readEnum(InteractionHand.class),b.readBoolean(),b.readNbt()),UniversalLinkNetwork::accept,Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    static void request(InteractionHand hand,int action,String channel,String metric){CHANNEL.sendToServer(new Command(hand,action,channel,metric));}
    static void sync(ServerPlayer player,InteractionHand hand,boolean open){
        var stack=player.getItemInHand(hand);
        if(!(stack.getItem() instanceof UniversalLinkItem tool))return;
        var state=UniversalLinkChannels.get(player.serverLevel());
        var tag=new CompoundTag();var list=new ListTag();
        for(String channel:state.owned(player.getUUID())){
            var e=state.ownedEntry(player.getUUID(),channel);var row=new CompoundTag();
            row.putString("name",channel);row.putString("metric",e.source().metric());row.putString("block",e.source().block());
            var pos=net.minecraft.core.BlockPos.of(e.source().pos());row.putString("coords",pos.getX()+", "+pos.getY()+", "+pos.getZ());
            putReading(row,state.reading(player.getUUID(),channel,player.serverLevel().getGameTime()));list.add(row);
        }
        tag.put("channels",list);String selected=UniversalLinkItem.selected(stack);
        tag.putString("selected",state.ownedEntry(player.getUUID(),selected)!=null?selected:"");
        var pos=UniversalLinkItem.source(player,stack);var metrics=new ListTag();
        tag.putBoolean("sourceEditable",!tool.viewer()&&pos!=null&&UniversalLinkItem.canEditSource(player,pos));
        if(pos!=null){
            tag.putString("source",UniversalLinkChannels.blockId(player.serverLevel(),pos));
            tag.putString("coords",pos.getX()+", "+pos.getY()+", "+pos.getZ());
            var bus=io.github.jvfl2006.industrialelectrodynamics.ics.IcsServerTelemetry.bus(player.serverLevel());
            for(String metric:UniversalLinkChannels.metrics(player.serverLevel(),pos)){
                var row=new CompoundTag();row.putString("metric",metric);
                putReading(row,bus.current(io.github.jvfl2006.industrialelectrodynamics.ics.IcsServerTelemetry.key(player.serverLevel(),pos,metric),player.serverLevel().getGameTime()));metrics.add(row);
            }
        }
        tag.put("metrics",metrics);tag.putInt("capacity",UniversalLinkChannels.MAX_PER_OWNER);tag.putInt("slot",UniversalLinkItem.slot(stack));tag.putBoolean("viewer",tool.viewer());
        CHANNEL.send(PacketDistributor.PLAYER.with(()->player),new Snapshot(hand,open,tag));
    }
    private static void putReading(CompoundTag tag,io.github.jvfl2006.industrialelectrodynamics.ics.IcsSignalBus.Reading reading){
        boolean good=reading!=null&&reading.quality()==io.github.jvfl2006.industrialelectrodynamics.ics.IcsSignalBus.Quality.GOOD&&reading.value().isPresent();
        tag.putString("quality",reading==null?"OFFLINE":reading.quality().name());tag.putBoolean("available",good);
        if(good){tag.putDouble("value",reading.value().getAsDouble());tag.putString("unit",reading.unit());}
    }
    private static void receive(Command message,Supplier<NetworkEvent.Context> supplier){
        var ctx=supplier.get();
        ctx.enqueueWork(()->{
            var player=ctx.getSender();if(player==null||player.isSpectator()||!player.getAbilities().mayBuild)return;
            var stack=player.getItemInHand(message.hand());if(!(stack.getItem() instanceof UniversalLinkItem tool))return;
            if(tool.viewer()&&message.action()!=REFRESH&&message.action()!=SELECT)return;
            if(message.action()<SELECT||message.action()>SLOT)return;
            if(message.action()==SLOT){try{int slot=Integer.parseInt(message.channel());if(slot>=0&&slot<6){UniversalLinkItem.slot(stack,slot);player.getInventory().setChanged();sync(player,message.hand(),false);}}catch(NumberFormatException ignored){}return;}
            if(message.action()==REFRESH){
                if(player.getCooldowns().isOnCooldown(stack.getItem()))return;
                player.getCooldowns().addCooldown(stack.getItem(),10);
                var pos=UniversalLinkItem.source(player,stack);
                if(pos!=null&&UniversalLinkItem.canEditSource(player,pos))UniversalLinkChannels.observe(player.serverLevel(),pos);
                sync(player,message.hand(),false);return;
            }
            if(!UniversalLinkChannels.validName(message.channel()))return;
            var state=UniversalLinkChannels.get(player.serverLevel());
            boolean ok=false;
            if(message.action()==SELECT)ok=state.ownedEntry(player.getUUID(),message.channel())!=null;
            else if(message.action()==REMOVE){
                ok=state.remove(player.getUUID(),message.channel());
                if(ok&&UniversalLinkItem.selected(stack).equals(message.channel()))UniversalLinkItem.select(stack,"");
            }else if(message.action()==ASSIGN){
                var pos=UniversalLinkItem.source(player,stack);
                if(pos!=null&&UniversalLinkItem.canEditSource(player,pos)&&UniversalLinkChannels.validMetric(message.metric())
                    &&!player.getCooldowns().isOnCooldown(stack.getItem())){
                    player.getCooldowns().addCooldown(stack.getItem(),5);
                    UniversalLinkChannels.observe(player.serverLevel(),pos);
                    var now=player.serverLevel().getGameTime();
                    var reading=io.github.jvfl2006.industrialelectrodynamics.ics.IcsServerTelemetry.bus(player.serverLevel())
                        .current(io.github.jvfl2006.industrialelectrodynamics.ics.IcsServerTelemetry.key(player.serverLevel(),pos,message.metric()),now);
                    if(reading.observedAt(now))
                        ok=state.put(player.getUUID(),message.channel(),new UniversalLinkChannels.Source(pos.asLong(),UniversalLinkChannels.blockId(player.serverLevel(),pos),message.metric()));
                }
            }
            if(ok&&message.action()!=REMOVE)UniversalLinkItem.select(stack,message.channel());
            if(ok)player.getInventory().setChanged();
            else player.displayClientMessage(Component.translatable("ied.link.denied"),true);
            sync(player,message.hand(),false);
        });ctx.setPacketHandled(true);
    }
    private static void accept(Snapshot packet,Supplier<NetworkEvent.Context> supplier){
        var ctx=supplier.get();ctx.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->UniversalLinkScreen.receive(packet)));ctx.setPacketHandled(true);
    }
}
