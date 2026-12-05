package io.github.jvfl2006.industrialelectrodynamics.visual;

import java.util.*;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import io.github.jvfl2006.industrialelectrodynamics.IndustrialElectrodynamics;

public final class CableVisualNetwork {
    private static final int LIMIT=128;
    private static final String VERSION="1";
    private static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(
        new ResourceLocation(IndustrialElectrodynamics.MOD_ID,"cable_visual"),()->VERSION,VERSION::equals,VERSION::equals);
    public static void init(){CHANNEL.registerMessage(0,Delta.class,Delta::encode,Delta::decode,CableVisualNetwork::handle,Optional.of(NetworkDirection.PLAY_TO_CLIENT));}
    public record Delta(ResourceLocation dimension,List<CableVisual> add,List<UUID> remove){
        static void encode(Delta m,FriendlyByteBuf b){
            b.writeResourceLocation(m.dimension);b.writeVarInt(m.add.size());for(var v:m.add)b.writeNbt(v.write());
            b.writeVarInt(m.remove.size());for(var id:m.remove)b.writeUUID(id);
        }
        static Delta decode(FriendlyByteBuf b){
            var dim=b.readResourceLocation();int n=b.readVarInt();
            if(n<0||n>LIMIT)throw new IllegalArgumentException("visual packet length");
            var add=new ArrayList<CableVisual>();for(int i=0;i<n;i++){var t=b.readNbt();if(t==null)throw new IllegalArgumentException("missing visual");add.add(CableVisual.read(t));}
            n=b.readVarInt();if(n<0||n>LIMIT)throw new IllegalArgumentException("visual removal length");
            var remove=new ArrayList<UUID>();for(int i=0;i<n;i++)remove.add(b.readUUID());
            return new Delta(dim,List.copyOf(add),List.copyOf(remove));
        }
    }
    private static void handle(Delta m,Supplier<NetworkEvent.Context> ctx){
        var c=ctx.get();c.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->CableVisualClient.accept(m)));c.setPacketHandled(true);
    }
    static void send(ServerPlayer p,ResourceLocation dim,List<CableVisual> add,List<UUID> remove){
        for(int i=0;i<Math.max(add.size(),remove.size());i+=LIMIT){
            var a=add.subList(Math.min(i,add.size()),Math.min(i+LIMIT,add.size()));
            var r=remove.subList(Math.min(i,remove.size()),Math.min(i+LIMIT,remove.size()));
            CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new Delta(dim,List.copyOf(a),List.copyOf(r)));
        }
    }
}
