package io.github.jvfl2006.industrialelectrodynamics;

import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/** Client requests validated on the authoritative server; no client-side broadcast. */
final class PortableRadioNetwork {
    private static final String VERSION="1";
    private static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(
        new ResourceLocation(IndustrialElectrodynamics.MOD_ID,"portable_radio"),
        ()->VERSION,VERSION::equals,VERSION::equals);
    // 0 = save channel; 1 = ON; 2 = OFF
    record Command(InteractionHand hand,String channel,int action){}
    static void init(){
        CHANNEL.registerMessage(0,Command.class,
            (m,b)->{b.writeEnum(m.hand);b.writeUtf(m.channel,48);b.writeVarInt(m.action);},
            b->new Command(b.readEnum(InteractionHand.class),b.readUtf(48),b.readVarInt()),
            PortableRadioNetwork::receive,Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }
    static void send(InteractionHand hand,String channel,int action){
        CHANNEL.sendToServer(new Command(hand,channel,action));
    }
    private static void receive(Command msg,Supplier<NetworkEvent.Context> supplier){
        var ctx=supplier.get();
        ctx.enqueueWork(()->{
            var player=ctx.getSender();
            if(player==null||player.isSpectator()||msg.action<0||msg.action>2)return;
            var item=player.getItemInHand(msg.hand);
            if(!(item.getItem() instanceof PortableRadioItem))return;
            String channel=PortableRadioRules.normalize(msg.channel);
            if(!PortableRadioRules.valid(channel)){
                player.displayClientMessage(Component.translatable("ied.portable_radio.invalid"),true);
                return;
            }
            PortableRadioItem.channel(item,channel);
            player.getInventory().setChanged();
            if(msg.action==0){
                player.displayClientMessage(Component.translatable("ied.portable_radio.saved",channel),true);
                return;
            }
            set(player,channel,msg.action==1);
        });
        ctx.setPacketHandled(true);
    }
    private static void set(ServerPlayer player,String channel,boolean on){
        if(!PortableRadioState.available()){
            player.displayClientMessage(Component.translatable("ied.portable_radio.no_hbm"),true);
            return;
        }
        if(player.getCooldowns().isOnCooldown(LabRegistry.PORTABLE_RADIO_REMOTE.get()))return;
        if(!PortableRadioState.get(player.serverLevel()).set(player.serverLevel(),channel,on)){
            player.displayClientMessage(Component.translatable("ied.portable_radio.limit"),true);
            return;
        }
        player.getCooldowns().addCooldown(LabRegistry.PORTABLE_RADIO_REMOTE.get(),3);
        player.displayClientMessage(Component.translatable(on?"ied.portable_radio.on":"ied.portable_radio.off",channel),true);
    }
    static void toggle(ServerPlayer player,InteractionHand hand){
        var item=player.getItemInHand(hand);
        if(!(item.getItem() instanceof PortableRadioItem))return;
        String channel=PortableRadioItem.channel(item);
        if(!PortableRadioState.available()){
            player.displayClientMessage(Component.translatable("ied.portable_radio.no_hbm"),true);
            return;
        }
        if(player.getCooldowns().isOnCooldown(LabRegistry.PORTABLE_RADIO_REMOTE.get()))return;
        set(player,channel,!PortableRadioState.get(player.serverLevel()).isOn(channel));
    }
}
