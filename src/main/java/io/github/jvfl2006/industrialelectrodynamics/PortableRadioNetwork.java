package io.github.jvfl2006.industrialelectrodynamics;

import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Server owns the channel list and power; client sends only validated UI requests. */
final class PortableRadioNetwork {
    private static final String VERSION="3";
    private static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(
        new ResourceLocation(IndustrialElectrodynamics.MOD_ID,"portable_radio"),
        ()->VERSION,VERSION::equals,VERSION::equals);
    static final int REFRESH=0,ADD=1,REMOVE=2,ON=3,OFF=4,SELECT=5,OPEN=6;
    record Command(InteractionHand hand,int action,String channel){}
    record Snapshot(InteractionHand hand,boolean open,CompoundTag data){}

    static void init() {
        CHANNEL.registerMessage(0,Command.class,
            (m,b)->{b.writeEnum(m.hand);b.writeVarInt(m.action);b.writeUtf(m.channel,48);},
            b->new Command(b.readEnum(InteractionHand.class),b.readVarInt(),b.readUtf(48)),
            PortableRadioNetwork::receive,Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1,Snapshot.class,
            (m,b)->{b.writeEnum(m.hand);b.writeBoolean(m.open);b.writeNbt(m.data);},
            b->new Snapshot(b.readEnum(InteractionHand.class),b.readBoolean(),b.readNbt()),
            PortableRadioNetwork::accept,Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    static void request(InteractionHand hand,int action,String channel){
        CHANNEL.sendToServer(new Command(hand,action,channel));
    }

    static void open(ServerPlayer player,InteractionHand hand){
        sync(player,hand,true);
    }

    private static void sync(ServerPlayer player,InteractionHand hand,boolean open) {
        var held=player.getItemInHand(hand);
        if(!(held.getItem() instanceof PortableRadioItem))return;
        var data=new CompoundTag();
        var nbt=new ListTag();
        var ledger=PortableRadioState.get(player.serverLevel());
        for(String channel:PortableRadioItem.channels(held)){
            var row=new CompoundTag();
            row.putString("name",channel);
            row.putBoolean("on",ledger.isOn(channel));
            nbt.add(row);
        }
        data.put("channels",nbt);
        data.putString("selected",PortableRadioItem.selected(held));
        data.putString("dimension",player.serverLevel().dimension().location().toString());
        data.putBoolean("hbm",PortableRadioState.available());
        data.putInt("capacity",PortableRadioChannelBook.MAX_ON_REMOTE);
        CHANNEL.send(PacketDistributor.PLAYER.with(()->player),new Snapshot(hand,open,data));
    }

    private static void receive(Command message,Supplier<NetworkEvent.Context> supplier){
        var ctx=supplier.get();
        ctx.enqueueWork(()->{
            var player=ctx.getSender();
            if(player==null||player.isSpectator()||message.action<REFRESH||message.action>OPEN)return;
            var held=player.getItemInHand(message.hand);
            if(!(held.getItem() instanceof PortableRadioItem))return;
            if(message.action==OPEN){open(player,message.hand);return;}
            if(message.action==REFRESH){sync(player,message.hand,false);return;}
            String channel=PortableRadioRules.normalize(message.channel);
            if(!PortableRadioRules.valid(channel)) {
                player.displayClientMessage(Component.translatable("ied.portable_radio.invalid"),true);
                sync(player,message.hand,false);
                return;
            }
            if(message.action==ADD) {
                if(!PortableRadioItem.add(held,channel))
                    player.displayClientMessage(Component.translatable("ied.portable_radio.duplicate_or_full"),true);
                else player.getInventory().setChanged();
            } else if(message.action==REMOVE) {
                if(PortableRadioItem.remove(held,channel))player.getInventory().setChanged();
            } else if(message.action==SELECT) {
                if(PortableRadioItem.select(held,channel))player.getInventory().setChanged();
            } else {
                // Deliberately reject forged commands to channels absent from this handheld.
                if(!PortableRadioItem.channels(held).contains(channel))return;
                if(!PortableRadioState.available()){
                    player.displayClientMessage(Component.translatable("ied.portable_radio.no_hbm"),true);
                }else if(!player.getCooldowns().isOnCooldown(LabRegistry.PORTABLE_RADIO_REMOTE.get())){
                    if(PortableRadioState.get(player.serverLevel()).set(player.serverLevel(),channel,message.action==ON))
                        player.getCooldowns().addCooldown(LabRegistry.PORTABLE_RADIO_REMOTE.get(),2);
                    else player.displayClientMessage(Component.translatable("ied.portable_radio.limit"),true);
                }
            }
            sync(player,message.hand,false);
        });
        ctx.setPacketHandled(true);
    }

    static void quickToggle(ServerPlayer player,InteractionHand hand) {
        if(!PortableRadioState.available()){
            player.displayClientMessage(Component.translatable("ied.portable_radio.no_hbm"),true);
            return;
        }
        if(player.getCooldowns().isOnCooldown(LabRegistry.PORTABLE_RADIO_REMOTE.get()))return;
        var item=player.getItemInHand(hand);
        if(!(item.getItem() instanceof PortableRadioItem))return;
        String channel=PortableRadioItem.selected(item);
        if(channel.isEmpty())return;
        var ledger=PortableRadioState.get(player.serverLevel());
        boolean next=!ledger.isOn(channel);
        if(!ledger.set(player.serverLevel(),channel,next)){
            player.displayClientMessage(Component.translatable("ied.portable_radio.limit"),true);
            return;
        }
        player.getCooldowns().addCooldown(LabRegistry.PORTABLE_RADIO_REMOTE.get(),2);
        player.displayClientMessage(Component.translatable(next?"ied.portable_radio.on":"ied.portable_radio.off",channel),true);
    }

    private static void accept(Snapshot packet,Supplier<NetworkEvent.Context> supplier){
        var ctx=supplier.get();
        ctx.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
            ()->()->PortableRadioScreen.receive(packet)));
        ctx.setPacketHandled(true);
    }
}
