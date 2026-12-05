package io.github.jvfl2006.industrialelectrodynamics;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

final class CableEntityNetwork {
    private static final String VERSION="1";
    private static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(
        new ResourceLocation(IndustrialElectrodynamics.MOD_ID,"cable_entity"),()->VERSION,VERSION::equals,VERSION::equals);
    record Update(ResourceLocation dimension,int entityId,UUID identity,CableEntityFrame frame){}
    static void init(){
        CHANNEL.registerMessage(0,Update.class,CableEntityNetwork::encode,CableEntityNetwork::decode,
            CableEntityNetwork::handle,Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    private static void encode(Update m,FriendlyByteBuf b){
        b.writeResourceLocation(m.dimension());b.writeVarInt(m.entityId());b.writeUUID(m.identity());b.writeNbt(m.frame().write());
    }
    private static Update decode(FriendlyByteBuf b){
        return new Update(b.readResourceLocation(),b.readVarInt(),b.readUUID(),CableEntityFrame.read(b.readNbt()));
    }
    static void send(net.minecraft.world.entity.Entity entity,CableEntityFrame frame){
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(()->entity),
            new Update(entity.level().dimension().location(),entity.getId(),entity.getUUID(),frame));
    }
    private static void handle(Update m,Supplier<NetworkEvent.Context> ctx){
        var c=ctx.get();c.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->CableEntityClient.accept(m)));
        c.setPacketHandled(true);
    }
}
