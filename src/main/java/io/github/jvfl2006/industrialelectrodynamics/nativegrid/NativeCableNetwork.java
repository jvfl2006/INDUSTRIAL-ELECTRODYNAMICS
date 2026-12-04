package io.github.jvfl2006.industrialelectrodynamics.nativegrid;

import io.github.jvfl2006.industrialelectrodynamics.IndustrialElectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import java.util.*;
import java.util.function.Supplier;

/** Chunk-range subscriptions, not entity tracking. The server is the only source of topology. */
public final class NativeCableNetwork {
    private static final int MAX=8192;
    private static final String VERSION="1";
    private static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(
        new ResourceLocation(IndustrialElectrodynamics.MOD_ID,"native_cables"),()->VERSION,VERSION::equals,VERSION::equals);
    private record Sent(Frame frame,long tick){}
    // ServerPlayer identity is scoped to its connection; weak keys release disconnected players.
    private static final Map<ServerPlayer,Sent> SENT=new WeakHashMap<>();
    public record Visual(UUID id,CableGeometry geometry,CableProfile profile,boolean insulationFailed,boolean conductorFailed){}
    public record Frame(ResourceLocation dimension,List<Visual> wires){
        public Frame{wires=List.copyOf(wires);}
    }
    private NativeCableNetwork(){}
    public static void init(){
        CHANNEL.registerMessage(0,Frame.class,NativeCableNetwork::encode,NativeCableNetwork::decode,NativeCableNetwork::receive,Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    private static void point(FriendlyByteBuf b,CableGeometry.Point p){b.writeDouble(p.x());b.writeDouble(p.y());b.writeDouble(p.z());}
    private static CableGeometry.Point point(FriendlyByteBuf b){return new CableGeometry.Point(b.readDouble(),b.readDouble(),b.readDouble());}
    private static void encode(Frame m,FriendlyByteBuf b){
        b.writeResourceLocation(m.dimension);b.writeVarInt(m.wires.size());
        for(var w:m.wires){b.writeUUID(w.id);point(b,w.geometry.a());point(b,w.geometry.b());b.writeDouble(w.geometry.sag());b.writeEnum(w.profile);b.writeBoolean(w.insulationFailed);b.writeBoolean(w.conductorFailed);}
    }
    private static Frame decode(FriendlyByteBuf b){
        var dim=b.readResourceLocation();int n=b.readVarInt();
        if(n<0||n>MAX)throw new IllegalArgumentException("Native cable packet count");
        var out=new ArrayList<Visual>(n);
        for(int i=0;i<n;i++){
            var id=b.readUUID();var g=new CableGeometry(point(b),point(b),b.readDouble());
            var p=b.readEnum(CableProfile.class);if(g.length()>p.maxSpan+1e-6)throw new IllegalArgumentException("Native cable packet geometry");
            out.add(new Visual(id,g,p,b.readBoolean(),b.readBoolean()));
        }
        return new Frame(dim,out);
    }
    private static void receive(Frame m,Supplier<NetworkEvent.Context> ctx){
        var c=ctx.get();c.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->NativeCableRenderer.accept(m)));c.setPacketHandled(true);
    }
    public static void sync(ServerLevel l,NativeGrid grid){
        long tick=l.getGameTime();if(tick%10!=0)return;
        int radius=Math.max(2,Math.min(32,l.getServer().getPlayerList().getViewDistance()));
        for(var player:l.players()){
            var pos=player.chunkPosition();
            var ids=new ArrayList<>(grid.inChunks(pos.x,pos.z,radius+1));
            var center=new CableGeometry.Point(player.getX(),player.getY(),player.getZ());
            if(ids.size()>MAX){
                ids.sort(Comparator.<UUID>comparingDouble(id->grid.geometry(id).point(.5).distance(center)).thenComparing(Comparator.naturalOrder()));
                ids.subList(MAX,ids.size()).clear();
            }
            ids.sort(Comparator.naturalOrder());
            var wires=new ArrayList<Visual>(ids.size());
            for(var id:ids){
                var c=grid.cable(id).orElseThrow();
                wires.add(new Visual(id,grid.geometry(id),c.profile(),c.insulationFailed(),c.conductorFailed()));
            }
            var frame=new Frame(l.dimension().location(),wires);var old=SENT.get(player);
            if(old!=null&&old.frame.equals(frame)&&tick>=old.tick&&tick-old.tick<100)continue;
            CHANNEL.send(PacketDistributor.PLAYER.with(()->player),frame);SENT.put(player,new Sent(frame,tick));
        }
    }
}
