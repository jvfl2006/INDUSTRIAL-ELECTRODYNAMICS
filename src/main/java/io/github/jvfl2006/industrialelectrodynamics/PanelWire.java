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
        new ResourceLocation(IndustrialElectrodynamics.MOD_ID,"modular_panel"),()->"4","4"::equals,"4"::equals);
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
    record Open(Edit edit,String selected,String selectedKind){}
    record DeviceQuery(String device){
        DeviceQuery(FriendlyByteBuf b){this(b.readUtf(32));}
        void put(FriendlyByteBuf b){b.writeUtf(device,32);}
    }
    record DeviceInfo(String device,boolean online,List<String> devices,List<String> metrics,List<String> actions){
        static DeviceInfo read(FriendlyByteBuf b){
            String dev=b.readUtf(32);boolean on=b.readBoolean();
            List<String> devs=readList(b,128,32);
            List<String> mets=readList(b,128,48);
            List<String> acts=readList(b,128,64);
            return new DeviceInfo(dev,on,devs,mets,acts);
        }
        void put(FriendlyByteBuf b){
            b.writeUtf(device,32);b.writeBoolean(online);
            writeList(b,devices,128,32);writeList(b,metrics,128,48);writeList(b,actions,128,64);
        }
        private static List<String> readList(FriendlyByteBuf b,int max,int strMax){
            int n=Math.min(max,b.readVarInt());var out=new ArrayList<String>(n);
            for(int i=0;i<n;i++)out.add(b.readUtf(strMax));
            return List.copyOf(out);
        }
        private static void writeList(FriendlyByteBuf b,List<String> list,int max,int strMax){
            int n=Math.min(max,list.size());b.writeVarInt(n);
            for(int i=0;i<n;i++)b.writeUtf(list.get(i),strMax);
        }
    }
    record WallRequest(Address anchor){
        WallRequest(FriendlyByteBuf b){this(new Address(b));}
        void put(FriendlyByteBuf b){anchor.put(b);}
    }
    record WallView(UUID token,byte[] mask){
        WallView(FriendlyByteBuf b){this(b.readUUID(),b.readByteArray(29));}
        void put(FriendlyByteBuf b){b.writeUUID(token);b.writeByteArray(mask);}
    }
    record WallAction(UUID token, int mode, byte[] mask, byte[] template){
        WallAction(FriendlyByteBuf b){this(b.readUUID(),b.readUnsignedByte(),b.readByteArray(29),b.readByteArray(BYTES));}
        void put(FriendlyByteBuf b){b.writeUUID(token);b.writeByte(mode);b.writeByteArray(mask);b.writeByteArray(template);}
    }
    private record WallSession(UUID token,Address anchor,long expires,Map<Integer,Address> cells){}
    private static final Map<ServerPlayer,WallSession> walls=new WeakHashMap<>();
    static void init(){
        NET.registerMessage(0,Edit.class,Edit::put,Edit::new,PanelWire::save,Optional.of(NetworkDirection.PLAY_TO_SERVER));
        NET.registerMessage(1,Open.class,(m,b)->{m.edit.put(b);b.writeUtf(m.selected,32);b.writeUtf(m.selectedKind,16);},
            b->new Open(new Edit(b),b.readUtf(32),b.readUtf(16)),(m,c)->client(c,()->()->PanelClient.open(m)),Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        NET.registerMessage(2,Frame.class,Frame::put,Frame::read,
            (m,c)->client(c,()->()->PanelClient.frame(m)),Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        NET.registerMessage(3,WallRequest.class,WallRequest::put,WallRequest::new,PanelWire::requestWall,Optional.of(NetworkDirection.PLAY_TO_SERVER));
        NET.registerMessage(4,WallView.class,WallView::put,WallView::new,
            (m,c)->client(c,()->()->PanelClient.wall(m)),Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        NET.registerMessage(5,WallAction.class,WallAction::put,WallAction::new,PanelWire::wallAction,Optional.of(NetworkDirection.PLAY_TO_SERVER));
        NET.registerMessage(6,DeviceQuery.class,DeviceQuery::put,DeviceQuery::new,PanelWire::onDeviceQuery,Optional.of(NetworkDirection.PLAY_TO_SERVER));
        NET.registerMessage(7,DeviceInfo.class,DeviceInfo::put,DeviceInfo::read,
            (m,c)->client(c,()->()->PanelClient.deviceInfo(m)),Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    private static void client(Supplier<NetworkEvent.Context> supplier,Supplier<Runnable> task){
        var ctx=supplier.get();ctx.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->task.get()));ctx.setPacketHandled(true);
    }
    static void open(ServerPlayer p,ModularPanel.Tile tile){
        String name="", kind="";
        for(var stack:List.of(p.getMainHandItem(),p.getOffhandItem()))
            if(stack.getItem() instanceof UniversalLinkItem tool&&!tool.viewer()){
                String s=UniversalLinkItem.selected(stack);
                if(UniversalLinkChannels.validName(s)){name=s;kind=UniversalLinkItem.selectedKind(stack);}
            }
        NET.send(PacketDistributor.PLAYER.with(()->p),new Open(new Edit(new Address(tile),tile.layout.encode()),name,kind));
        String initialDev=!tile.layout.device().isEmpty()?tile.layout.device():(UniversalLinkItem.KIND_DEVICE.equals(kind)?name:"");
        sendDeviceInfo(p,initialDev);
    }
    static void queryDevice(String device){NET.sendToServer(new DeviceQuery(device==null?"":device));}
    private static void onDeviceQuery(DeviceQuery m,Supplier<NetworkEvent.Context> supplier){
        var ctx=supplier.get();
        ctx.enqueueWork(()->{
            var p=ctx.getSender();if(p==null||p.isSpectator())return;
            sendDeviceInfo(p,m.device());
        });
        ctx.setPacketHandled(true);
    }
    private static void sendDeviceInfo(ServerPlayer p,String device){
        var state=UniversalLinkChannels.get(p.serverLevel());
        var devs=state.ownedDevices(p.getUUID());
        String clean=device==null?"":device.trim();
        if(!clean.isEmpty()&&UniversalLinkChannels.validName(clean)){
            var caps=state.inspectDevice(p.serverLevel(),p.getUUID(),clean);
            var actions=IcsRorControl.presetActions(caps.commands());
            NET.send(PacketDistributor.PLAYER.with(()->p),new DeviceInfo(clean,caps.online(),devs,caps.metrics(),actions));
        }else{
            NET.send(PacketDistributor.PLAYER.with(()->p),new DeviceInfo("",false,devs,List.of(),List.of()));
        }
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
    static void wall(Address a){NET.sendToServer(new WallRequest(a));}
    static void wallAction(UUID token,BitSet mask,PanelLayout template){
        NET.sendToServer(new WallAction(token,template!=null?1:0,mask.toByteArray(),
            template==null?new byte[0]:template.template().encode()));
    }
    static void wallLabels(UUID token,BitSet mask){
        NET.sendToServer(new WallAction(token,2,mask.toByteArray(),new byte[0]));
    }
    private static ModularPanel.Tile known(ServerPlayer player,Address a){
        var l=player.serverLevel();var pos=a.pos();
        if(!l.dimension().location().equals(a.dimension())||!l.getWorldBorder().isWithinBounds(pos)
            ||pos.getY()<l.getMinBuildHeight()||pos.getY()>=l.getMaxBuildHeight())return null;
        var chunk=l.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        if(chunk==null||!(chunk.getBlockEntity(pos) instanceof ModularPanel.Tile t)
            ||t.isRemoved()||!t.allowed(player)||!a.id().equals(t.identity)||a.revision()!=t.revision)return null;
        return t;
    }
    private static void requestWall(WallRequest m,Supplier<NetworkEvent.Context> supplier){
        var ctx=supplier.get();ctx.enqueueWork(()->{
            var p=ctx.getSender();if(p==null)return;
            if(Objects.equals(edits.put(p,p.serverLevel().getGameTime()),p.serverLevel().getGameTime()))return;
            var anchor=known(p,m.anchor());if(anchor!=null)sendWall(p,anchor);
        });ctx.setPacketHandled(true);
    }
    private static void sendWall(ServerPlayer p,ModularPanel.Tile anchor){
        var l=p.serverLevel();var pos=anchor.getBlockPos();
        var face=anchor.getBlockState().getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING);
        var right=ModularPanel.right(face);var down=ModularPanel.down(face);
        BitSet eligible=new BitSet(PanelWall.MAX);
        Map<Integer,Address> candidates=new HashMap<>();
        for(int i=0;i<PanelWall.MAX;i++){
            var cell=PanelWall.Cell.from(i);var target=pos.relative(right,cell.u()).relative(down,cell.v());
            if(!l.getWorldBorder().isWithinBounds(target)||target.getY()<l.getMinBuildHeight()||target.getY()>=l.getMaxBuildHeight())continue;
            var c=l.getChunkSource().getChunkNow(target.getX()>>4,target.getZ()>>4);
            if(c!=null&&c.getBlockEntity(target) instanceof ModularPanel.Tile t&&!t.isRemoved()&&t.allowed(p)
                &&t.getBlockState().getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING)==face){
                eligible.set(i);candidates.put(i,new Address(t));
            }
        }
        BitSet connected=PanelWall.connected(eligible);candidates.keySet().removeIf(i->!connected.get(i));
        UUID token=UUID.randomUUID();
        walls.put(p,new WallSession(token,new Address(anchor),l.getGameTime()+2400,Map.copyOf(candidates)));
        NET.send(PacketDistributor.PLAYER.with(()->p),new WallView(token,connected.toByteArray()));
    }
    private static void wallAction(WallAction m,Supplier<NetworkEvent.Context> supplier){
        var ctx=supplier.get();ctx.enqueueWork(()->{
            var p=ctx.getSender();if(p==null)return;
            var l=p.serverLevel();if(Objects.equals(edits.put(p,l.getGameTime()),l.getGameTime()))return;
            var session=walls.get(p);
            if(session==null||!session.token().equals(m.token())||l.getGameTime()>session.expires())return;
            var anchor=known(p,session.anchor());
            if(anchor==null){p.displayClientMessage(Component.translatable("ied.mp.denied"),true);return;}
            BitSet selected=BitSet.valueOf(m.mask());
            if(selected.isEmpty()||selected.length()>PanelWall.MAX||(m.mode()==0&&selected.cardinality()!=1)||m.mode()>2)return;
            var tiles=new LinkedHashMap<Integer,ModularPanel.Tile>();
            for(int i=selected.nextSetBit(0);i>=0;i=selected.nextSetBit(i+1)){
                var a=session.cells().get(i);var tile=a==null?null:known(p,a);
                if(tile==null){p.displayClientMessage(Component.translatable("ied.mp.denied"),true);return;}
                tiles.put(i,tile);
            }
            if(m.mode()==0){
                walls.remove(p);open(p,tiles.values().iterator().next());return;
            }
            PanelLayout template=null;
            if(m.mode()==1)try{template=PanelLayout.decode(m.template()).template();}catch(IllegalArgumentException invalid){return;}
            if(m.mode()==2){
                var ledger=UniversalLinkChannels.get(l);
                for(var tile:tiles.values()){
                    UUID who=tile.owner==null?p.getUUID():tile.owner;
                    if(!tile.layout.device().isEmpty()&&ledger.ownedDevice(who,tile.layout.device())==null){
                        p.displayClientMessage(Component.translatable("ied.mp.denied"),true);return;
                    }
                    for(var w:tile.layout.widgets())if(w.source()==Source.IED){
                        boolean valid=w.control()?ledger.ownedControl(who,w.channel())!=null:ledger.ownedEntry(who,w.channel())!=null;
                        if(!valid){p.displayClientMessage(Component.translatable("ied.mp.denied"),true);return;}
                    }
                }
            }
            // Each cell keeps its original title; copied instruments have fresh IDs and no bindings.
            for(var entry:tiles.entrySet()){
                var a=session.cells().get(entry.getKey());var tile=entry.getValue();
                PanelLayout next=m.mode()==2?tile.layout.renamed(PanelWall.coordinate(PanelWall.Cell.from(entry.getKey()))):
                    template.template().renamed(tile.layout.title());
                if(!tile.commit(p,a.id(),a.revision(),next))
                    {p.displayClientMessage(Component.translatable("ied.mp.denied"),true);walls.remove(p);return;}
            }
            walls.remove(p);p.displayClientMessage(Component.translatable("ied.mp.batch_done",tiles.size()),true);
            sendWall(p,anchor);
        });ctx.setPacketHandled(true);
    }
    private record Key(UUID owner,Source source,String device,String name){}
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
                String dev=w.source()==Source.DEVICE?PanelLayout.resolveDevice(tile.layout.device(),w.channel()):"";
                String name=w.source()==Source.DEVICE?PanelLayout.resolveMetric(w.channel()):w.channel();
                if(w.source()!=Source.DEVICE||(!dev.isEmpty()&&!name.isEmpty())){
                    Key k=new Key(w.source()==Source.HBM?null:tile.owner,w.source(),dev,name);
                    v=c.samples.computeIfAbsent(k,key->read(level,key));
                }
            }
            values[i]=v;
        }
        boolean chart=widgets.stream().anyMatch(w->w.kind()==Kind.GRAPH);
        if(tile.lastFrame!=Long.MIN_VALUE&&Arrays.equals(values,tile.values)&&now-tile.lastFrame<(chart?4:20))return;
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
            }else if(key.source==Source.DEVICE){
                var state=UniversalLinkChannels.get(level);
                var sample=state.deviceReading(level,key.owner,key.device,key.name,level.getGameTime());
                if(sample!=null&&sample.quality()==IcsSignalBus.Quality.GOOD)return sample.value().orElse(Double.NaN);
            }else if(key.source==Source.HBM){
                var n=IcsHbmRttyTelemetry.readNumeric(level,key.name);
                if(n!=null)return n.value();
            }
        }catch(RuntimeException|LinkageError ignored){}
        return Double.NaN;
    }
}
