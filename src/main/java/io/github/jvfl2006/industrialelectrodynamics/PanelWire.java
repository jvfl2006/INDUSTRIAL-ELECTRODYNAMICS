package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import io.github.jvfl2006.industrialelectrodynamics.ics.*;
import static io.github.jvfl2006.industrialelectrodynamics.PanelLayout.*;

final class PanelWire {
    private static final SimpleChannel NET=NetworkRegistry.newSimpleChannel(
        new ResourceLocation(IndustrialElectrodynamics.MOD_ID,"modular_panel"),()->"1","1"::equals,"1"::equals);
    record Address(ResourceLocation dimension,BlockPos pos,UUID id,long revision){
        Address(ModularPanel.Tile t){this(t.getLevel().dimension().location(),t.getBlockPos(),t.identity,t.revision);}
        Address(FriendlyByteBuf b){this(b.readResourceLocation(),b.readBlockPos(),b.readUUID(),b.readLong());}
        void put(FriendlyByteBuf b){b.writeResourceLocation(dimension);b.writeBlockPos(pos);b.writeUUID(id);b.writeLong(revision);}
    }
    record Edit(Address target,byte[] data){
        Edit(FriendlyByteBuf b){this(new Address(b),b.readByteArray(BYTES));}
        void put(FriendlyByteBuf b){target.put(b);b.writeByteArray(data);}
    }
    record Frame(Address target,long tick,double[] values){
        static Frame read(FriendlyByteBuf b){
            Address a=new Address(b);long t=b.readLong();int n=b.readUnsignedByte();
            if(n>MAX)throw new IllegalArgumentException("count");
            double[] values=new double[n];for(int i=0;i<n;i++)values[i]=b.readDouble();
            return new Frame(a,t,values);
        }
        void put(FriendlyByteBuf b){target.put(b);b.writeLong(tick);b.writeByte(values.length);for(double v:values)b.writeDouble(v);}
    }
    record Open(Edit edit,String selected){}
    static void init(){
        NET.registerMessage(0,Edit.class,Edit::put,Edit::new,PanelWire::save,Optional.of(NetworkDirection.PLAY_TO_SERVER));
        NET.registerMessage(1,Open.class,(m,b)->{m.edit.put(b);b.writeUtf(m.selected,32);},
            b->new Open(new Edit(b),b.readUtf(32)),(m,c)->client(c,()->()->PanelClient.open(m)),Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        NET.registerMessage(2,Frame.class,Frame::put,Frame::read,
            (m,c)->client(c,()->()->PanelClient.frame(m)),Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    private static void client(Supplier<NetworkEvent.Context> supplier,Supplier<Runnable> task){
        var ctx=supplier.get();ctx.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->task.get()));ctx.setPacketHandled(true);
    }
    static void open(ServerPlayer p,ModularPanel.Tile tile){
        String name="";
        for(var stack:List.of(p.getMainHandItem(),p.getOffhandItem()))
            if(stack.getItem() instanceof UniversalLinkItem tool&&!tool.viewer()){
                String s=UniversalLinkItem.selected(stack);
                if(UniversalLinkChannels.validName(s))name=s;
            }
        NET.send(PacketDistributor.PLAYER.with(()->p),new Open(new Edit(new Address(tile),tile.layout.encode()),name));
    }
    static void submit(Address a,PanelLayout layout){NET.sendToServer(new Edit(a,layout.encode()));}
    private static final Map<ServerPlayer,Long> edits=new WeakHashMap<>();
    private static void save(Edit m,Supplier<NetworkEvent.Context> supplier){
        var ctx=supplier.get();
        ctx.enqueueWork(()->{
            var p=ctx.getSender();if(p==null)return;
            var l=p.serverLevel();var a=m.target;var pos=a.pos;
            if(!l.dimension().location().equals(a.dimension)||!l.hasChunkAt(pos)||!l.getWorldBorder().isWithinBounds(pos))return;
            if(!(l.getBlockEntity(pos) instanceof ModularPanel.Tile t)||!t.allowed(p))return;
            if(Objects.equals(edits.put(p,l.getGameTime()),l.getGameTime()))return;
            boolean ok=false;
            try{ok=t.commit(p,a.id,a.revision,PanelLayout.decode(m.data));}catch(IllegalArgumentException ignored){}
            p.displayClientMessage(Component.translatable(ok?"ied.mp.saved":"ied.mp.denied"),true);
        });ctx.setPacketHandled(true);
    }
    private record Key(UUID owner,Source source,String name){}
    private static final class Cache {
        long tick=-1;final Map<Key,Double> samples=new HashMap<>();
    }
    private static final Map<ServerLevel,Cache> cache=new WeakHashMap<>();
    static void sample(ServerLevel level,ModularPanel.Tile tile){
        if(((level.getGameTime()+tile.getBlockPos().hashCode())&3)==0)sampleNow(level,tile);
    }
    static void sampleNow(ServerLevel level,ModularPanel.Tile tile){
        if(tile.unsupported!=null||tile.layout.widgets().isEmpty())return;
        long now=level.getGameTime();var pos=tile.getBlockPos();
        Cache c=cache.computeIfAbsent(level,k->new Cache());
        if(c.tick!=now){c.tick=now;c.samples.clear();}
        var widgets=tile.layout.widgets();double[] values=new double[widgets.size()];
        for(int i=0;i<values.length;i++){
            var w=widgets.get(i);double v=Double.NaN;
            if(w.control())v=(tile.levers.contains(w.id())||tile.until.getOrDefault(w.id(),-1L)>now)?1:0;
            else if(w.source()!=Source.LOCAL&&tile.owner!=null){
                Key k=new Key(w.source()==Source.IED?tile.owner:null,w.source(),w.channel());
                v=c.samples.computeIfAbsent(k,key->read(level,key));
            }
            values[i]=v;
        }
        boolean chart=widgets.stream().anyMatch(w->w.kind()==Kind.GRAPH);
        if(Arrays.equals(values,tile.values)&&now-tile.lastFrame<(chart?4:20))return;
        tile.values=values;tile.lastFrame=now;
        if(level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)==null)return;
        NET.send(PacketDistributor.TRACKING_CHUNK.with(()->level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)),new Frame(new Address(tile),now,values));
    }
    private static double read(ServerLevel level,Key key){
        try{
            if(key.source==Source.IED){
                var state=UniversalLinkChannels.get(level);
                var entry=state.ownedEntry(key.owner,key.name);
                if(entry==null||!entry.source().block().equals(UniversalLinkChannels.blockId(level,BlockPos.of(entry.source().pos()))))return Double.NaN;
                var sample=state.reading(key.owner,key.name,level.getGameTime());
                if(sample!=null&&sample.quality()==IcsSignalBus.Quality.GOOD)return sample.value().orElse(Double.NaN);
            }else if(key.source==Source.HBM){
                var n=IcsHbmRttyTelemetry.readNumeric(level,key.name);
                if(n!=null)return n.value();
            }
        }catch(RuntimeException|LinkageError ignored){}
        return Double.NaN;
    }
}
