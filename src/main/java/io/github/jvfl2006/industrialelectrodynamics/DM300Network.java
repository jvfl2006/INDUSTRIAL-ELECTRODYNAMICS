package io.github.jvfl2006.industrialelectrodynamics;

import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

final class DM300Network {
    private static final String VERSION="2";
    private static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(new ResourceLocation(IndustrialElectrodynamics.MOD_ID,"dm300"),()->VERSION,VERSION::equals,VERSION::equals);
    record Config(int slot,CompoundTag data){}
    record Snapshot(int slot,boolean open,CompoundTag data){}
    static void init(){
        CHANNEL.registerMessage(0,Config.class,(m,b)->{b.writeVarInt(m.slot);b.writeNbt(m.data);},b->new Config(b.readVarInt(),b.readNbt()),DM300Network::config,Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1,Snapshot.class,(m,b)->{b.writeVarInt(m.slot);b.writeBoolean(m.open);b.writeNbt(m.data);},b->new Snapshot(b.readVarInt(),b.readBoolean(),b.readNbt()),DM300Network::receive,Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    static void send(int slot,CompoundTag t){CHANNEL.sendToServer(new Config(slot,t));}
    static void snapshot(ServerPlayer p,int slot,CompoundTag t){CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new Snapshot(slot,false,t));}
    static void open(ServerPlayer p,int slot){CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new Snapshot(slot,true,new CompoundTag()));}
    private static void config(Config m,Supplier<NetworkEvent.Context> context){
        var c=context.get();c.enqueueWork(()->{
            var p=c.getSender();if(p==null||p.isSpectator()||m.data==null||m.slot<0||(m.slot>=36&&m.slot!=40))return;
            var stack=p.getInventory().getItem(m.slot);if(!(stack.getItem() instanceof DM300Item))return;
            var t=DM300Item.edit(stack);var in=m.data;
            if(in.hasUUID("instrument")&&t.hasUUID("instrument")&&!in.getUUID("instrument").equals(t.getUUID("instrument")))return;
            if(!t.hasUUID("instrument"))t.putUUID("instrument",java.util.UUID.randomUUID());
            String mode=in.getString("mode");
            if(!mode.isEmpty())t.putString("mode",DM300Mode.read(mode).name());
            if(in.contains("rate"))t.putInt("rate",DM300Item.rate(in));
            for(String key:new String[]{"hudOff","reverse","hold","manual","backlightOff"})if(in.contains(key))t.putBoolean(key,in.getBoolean(key));
            for(String key:new String[]{"tc","tp"})if(in.contains(key))t.putDouble(key,DM300Item.ratio(in,key));
            if(in.contains("range"))t.putDouble("range",DM300Item.manualRange(in,DM300Item.mode(stack)));
            if(in.getBoolean("clear")){t.remove("red");t.remove("black");t.remove("wire");}
            if(in.contains("continuity"))t.putDouble("continuity",DM300Item.continuity(in));
            if(in.contains("hudPos"))t.putInt("hudPos",Math.max(0,Math.min(3,in.getInt("hudPos"))));
            if(in.contains("hudSize"))t.putInt("hudSize",Math.max(0,Math.min(2,in.getInt("hudSize"))));
            if(in.getBoolean("clear")||in.getBoolean("reset"))DM300Backend.invalidate(p);p.getInventory().setChanged();
        });c.setPacketHandled(true);
    }
    private static void receive(Snapshot m,Supplier<NetworkEvent.Context> context){
        var c=context.get();c.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->DM300Client.receive(m)));c.setPacketHandled(true);
    }
}
