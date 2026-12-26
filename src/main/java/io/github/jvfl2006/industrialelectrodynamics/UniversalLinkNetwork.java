package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.ics.IcsRorControl;
import io.github.jvfl2006.industrialelectrodynamics.ics.IcsServerTelemetry;
import io.github.jvfl2006.industrialelectrodynamics.ics.IcsSignalBus;
import io.github.jvfl2006.industrialelectrodynamics.ics.UniversalLinkChannels;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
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
    private static final String VERSION="6";
    private static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(
        new ResourceLocation(IndustrialElectrodynamics.MOD_ID,"universal_link"),()->VERSION,VERSION::equals,VERSION::equals);

    static final int SELECT=0, ASSIGN=1, REMOVE=2, REFRESH=3, SLOT=4,
                     SELECT_CTRL=5, ASSIGN_CTRL=6, REMOVE_CTRL=7, TEST_CTRL=8,
                     SELECT_DEV=9, ASSIGN_DEV=10, REMOVE_DEV=11, ADD_TO_DEV=12;

    record Command(InteractionHand hand,int action,String channel,String metric,String extra){}
    record Snapshot(InteractionHand hand,boolean open,CompoundTag data){}

    static void init(){
        CHANNEL.registerMessage(0,Command.class,
            (m,b)->{b.writeEnum(m.hand());b.writeVarInt(m.action());b.writeUtf(m.channel(),32);b.writeUtf(m.metric(),48);b.writeUtf(m.extra(),64);},
            b->new Command(b.readEnum(InteractionHand.class),b.readVarInt(),b.readUtf(32),b.readUtf(48),b.readUtf(64)),
            UniversalLinkNetwork::receive,Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1,Snapshot.class,
            (m,b)->{b.writeEnum(m.hand());b.writeBoolean(m.open());b.writeNbt(m.data());},
            b->new Snapshot(b.readEnum(InteractionHand.class),b.readBoolean(),b.readNbt()),
            UniversalLinkNetwork::accept,Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    static void request(InteractionHand hand,int action,String channel,String metric){
        request(hand,action,channel,metric,"");
    }
    static void request(InteractionHand hand,int action,String channel,String metric,String extra){
        CHANNEL.sendToServer(new Command(hand,action,channel,metric,extra==null?"":extra));
    }

    static void sync(ServerPlayer player,InteractionHand hand,boolean open){
        var stack=player.getItemInHand(hand);
        if(!(stack.getItem() instanceof UniversalLinkItem tool))return;
        var level=player.serverLevel();
        var state=UniversalLinkChannels.get(level);
        var tag=new CompoundTag();

        var list=new ListTag();
        for(String channel:state.owned(player.getUUID())){
            var e=state.ownedEntry(player.getUUID(),channel);
            if(e==null)continue;
            var row=new CompoundTag();
            row.putString("name",channel);row.putString("metric",e.source().metric());row.putString("block",e.source().block());
            var pos=BlockPos.of(e.source().pos());row.putString("coords",pos.getX()+", "+pos.getY()+", "+pos.getZ());
            putReading(row,state.reading(player.getUUID(),channel,level.getGameTime()));
            list.add(row);
        }
        tag.put("channels",list);

        var ctrlList=new ListTag();
        for(String cname:state.ownedControls(player.getUUID())){
            var e=state.ownedControl(player.getUUID(),cname);
            if(e==null)continue;
            var row=new CompoundTag();
            row.putString("name",cname);
            row.putString("command",e.target().command());
            row.putString("params",e.target().params());
            row.putString("block",e.target().block());
            var pos=BlockPos.of(e.target().pos());
            row.putString("coords",pos.getX()+", "+pos.getY()+", "+pos.getZ());
            boolean loaded=e.target().block().equals(UniversalLinkChannels.blockId(level,pos));
            row.putBoolean("available",loaded);
            ctrlList.add(row);
        }
        tag.put("controls",ctrlList);

        var devList=new ListTag();
        for(String dname:state.ownedDevices(player.getUUID())){
            var e=state.ownedDevice(player.getUUID(),dname);
            if(e==null)continue;
            var row=new CompoundTag();
            row.putString("name",dname);
            row.putString("block",e.target().block());
            row.putInt("count",e.targets().size());
            var pos=BlockPos.of(e.target().pos());
            row.putString("coords",pos.getX()+", "+pos.getY()+", "+pos.getZ());
            boolean loaded=e.targets().stream().anyMatch(t->t.block().equals(UniversalLinkChannels.blockId(level,BlockPos.of(t.pos()))));
            row.putBoolean("available",loaded);
            devList.add(row);
        }
        tag.put("devices",devList);

        String selected=UniversalLinkItem.selected(stack);
        String selectedKind=UniversalLinkItem.selectedKind(stack);
        boolean validSelection=UniversalLinkItem.KIND_CTRL.equals(selectedKind)
            ? state.ownedControl(player.getUUID(),selected)!=null
            : UniversalLinkItem.KIND_DEVICE.equals(selectedKind)
                ? state.ownedDevice(player.getUUID(),selected)!=null
                : state.ownedEntry(player.getUUID(),selected)!=null;
        tag.putString("selected",validSelection?selected:"");
        tag.putString("selectedKind",validSelection?selectedKind:UniversalLinkItem.KIND_READ);

        var pos=UniversalLinkItem.source(player,stack);
        var metrics=new ListTag();
        var commands=new ListTag();
        tag.putBoolean("sourceEditable",!tool.viewer()&&pos!=null&&UniversalLinkItem.canEditSource(player,pos));
        if(pos!=null){
            tag.putString("source",UniversalLinkChannels.blockId(level,pos));
            tag.putString("coords",pos.getX()+", "+pos.getY()+", "+pos.getZ());
            var bus=IcsServerTelemetry.bus(level);
            for(String metric:UniversalLinkChannels.metrics(level,pos)){
                var row=new CompoundTag();row.putString("metric",metric);
                putReading(row,bus.current(IcsServerTelemetry.key(level,pos,metric),level.getGameTime()));
                metrics.add(row);
            }
            for(var spec:IcsRorControl.discover(level,pos)){
                var row=new CompoundTag();
                row.putString("command",spec.name());
                row.putString("paramSpec",spec.paramSpec());
                row.putString("raw",spec.raw());
                commands.add(row);
            }
        }
        tag.put("metrics",metrics);
        tag.put("commands",commands);
        tag.putInt("capacity",UniversalLinkChannels.MAX_PER_OWNER);
        tag.putInt("controlCapacity",UniversalLinkChannels.MAX_CONTROLS_PER_OWNER);
        tag.putInt("deviceCapacity",UniversalLinkChannels.MAX_DEVICES_PER_OWNER);
        tag.putInt("slot",UniversalLinkItem.slot(stack));
        tag.putBoolean("viewer",tool.viewer());
        CHANNEL.send(PacketDistributor.PLAYER.with(()->player),new Snapshot(hand,open,tag));
    }

    private static void putReading(CompoundTag tag,IcsSignalBus.Reading reading){
        boolean good=reading!=null&&reading.quality()==IcsSignalBus.Quality.GOOD&&reading.value().isPresent();
        tag.putString("quality",reading==null?"OFFLINE":reading.quality().name());tag.putBoolean("available",good);
        if(good){tag.putDouble("value",reading.value().getAsDouble());tag.putString("unit",reading.unit());}
    }

    private static void receive(Command message,Supplier<NetworkEvent.Context> supplier){
        var ctx=supplier.get();
        ctx.enqueueWork(()->{
            var player=ctx.getSender();if(player==null||player.isSpectator()||!player.getAbilities().mayBuild)return;
            var stack=player.getItemInHand(message.hand());if(!(stack.getItem() instanceof UniversalLinkItem tool))return;
            if(tool.viewer()&&message.action()!=REFRESH&&message.action()!=SELECT&&message.action()!=SELECT_CTRL&&message.action()!=SELECT_DEV)return;
            if(message.action()<SELECT||message.action()>ADD_TO_DEV)return;

            if(message.action()==SLOT){
                try{
                    int slot=Integer.parseInt(message.channel());
                    if(slot>=0&&slot<6){UniversalLinkItem.slot(stack,slot);player.getInventory().setChanged();sync(player,message.hand(),false);}
                }catch(NumberFormatException ignored){}
                return;
            }
            if(message.action()==REFRESH){
                if(player.getCooldowns().isOnCooldown(stack.getItem()))return;
                player.getCooldowns().addCooldown(stack.getItem(),10);
                var pos=UniversalLinkItem.source(player,stack);
                if(pos!=null&&UniversalLinkItem.canEditSource(player,pos))UniversalLinkChannels.observe(player.serverLevel(),pos);
                sync(player,message.hand(),false);
                return;
            }
            if(message.action()==TEST_CTRL){
                if(player.getCooldowns().isOnCooldown(stack.getItem()))return;
                player.getCooldowns().addCooldown(stack.getItem(),5);
                var pos=UniversalLinkItem.source(player,stack);
                IcsRorControl.ExecutionResult res;
                if(pos!=null&&UniversalLinkItem.canEditSource(player,pos)&&UniversalLinkChannels.validCommand(message.metric())){
                    String resolved=UniversalLinkChannels.resolvePayloadParams(message.extra(),"1");
                    res=IcsRorControl.execute(player.serverLevel(),pos,message.metric(),resolved==null?"":resolved);
                }else if(UniversalLinkChannels.validName(message.channel())){
                    res=UniversalLinkChannels.get(player.serverLevel()).dispatchControl(player.serverLevel(),player.getUUID(),message.channel(),"1");
                }else{
                    res=new IcsRorControl.ExecutionResult(false,"No valid control target");
                }
                player.displayClientMessage(Component.literal((res.ok()?"[OK] ":"[ERR] ")+res.message()),true);
                if(pos!=null)UniversalLinkChannels.observe(player.serverLevel(),pos);
                sync(player,message.hand(),false);
                return;
            }

            if(!UniversalLinkChannels.validName(message.channel()))return;
            var state=UniversalLinkChannels.get(player.serverLevel());
            boolean ok=false;
            String kind=UniversalLinkItem.KIND_READ;

            if(message.action()==SELECT){
                ok=state.ownedEntry(player.getUUID(),message.channel())!=null;
            }else if(message.action()==SELECT_CTRL){
                ok=state.ownedControl(player.getUUID(),message.channel())!=null;
                kind=UniversalLinkItem.KIND_CTRL;
            }else if(message.action()==SELECT_DEV){
                ok=state.ownedDevice(player.getUUID(),message.channel())!=null;
                kind=UniversalLinkItem.KIND_DEVICE;
            }else if(message.action()==REMOVE){
                ok=state.remove(player.getUUID(),message.channel());
                if(ok&&UniversalLinkItem.selected(stack).equals(message.channel())&&UniversalLinkItem.KIND_READ.equals(UniversalLinkItem.selectedKind(stack)))
                    UniversalLinkItem.select(stack,"",UniversalLinkItem.KIND_READ);
            }else if(message.action()==REMOVE_CTRL){
                ok=state.removeControl(player.getUUID(),message.channel());
                if(ok&&UniversalLinkItem.selected(stack).equals(message.channel())&&UniversalLinkItem.KIND_CTRL.equals(UniversalLinkItem.selectedKind(stack)))
                    UniversalLinkItem.select(stack,"",UniversalLinkItem.KIND_READ);
                kind=UniversalLinkItem.KIND_CTRL;
            }else if(message.action()==REMOVE_DEV){
                ok=state.removeDevice(player.getUUID(),message.channel());
                if(ok&&UniversalLinkItem.selected(stack).equals(message.channel())&&UniversalLinkItem.KIND_DEVICE.equals(UniversalLinkItem.selectedKind(stack)))
                    UniversalLinkItem.select(stack,"",UniversalLinkItem.KIND_READ);
                kind=UniversalLinkItem.KIND_DEVICE;
            }else if(message.action()==ASSIGN){
                var pos=UniversalLinkItem.source(player,stack);
                if(pos!=null&&UniversalLinkItem.canEditSource(player,pos)&&UniversalLinkChannels.validMetric(message.metric())
                    &&!player.getCooldowns().isOnCooldown(stack.getItem())){
                    player.getCooldowns().addCooldown(stack.getItem(),5);
                    UniversalLinkChannels.observe(player.serverLevel(),pos);
                    var now=player.serverLevel().getGameTime();
                    var reading=IcsServerTelemetry.bus(player.serverLevel())
                        .current(IcsServerTelemetry.key(player.serverLevel(),pos,message.metric()),now);
                    if(reading.observedAt(now))
                        ok=state.put(player.getUUID(),message.channel(),new UniversalLinkChannels.Source(pos.asLong(),UniversalLinkChannels.blockId(player.serverLevel(),pos),message.metric()));
                }
            }else if(message.action()==ASSIGN_CTRL){
                var pos=UniversalLinkItem.source(player,stack);
                if(pos!=null&&UniversalLinkItem.canEditSource(player,pos)&&UniversalLinkChannels.validCommand(message.metric())
                    &&UniversalLinkChannels.validParams(message.extra())&&!player.getCooldowns().isOnCooldown(stack.getItem())){
                    player.getCooldowns().addCooldown(stack.getItem(),5);
                    boolean advertised=IcsRorControl.discover(player.serverLevel(),pos).stream().anyMatch(s->s.name().equals(message.metric()));
                    if(advertised){
                        ok=state.putControl(player.getUUID(),message.channel(),
                            new UniversalLinkChannels.ControlTarget(pos.asLong(),UniversalLinkChannels.blockId(player.serverLevel(),pos),message.metric(),message.extra().trim()));
                        kind=UniversalLinkItem.KIND_CTRL;
                    }
                }
            }else if(message.action()==ASSIGN_DEV||message.action()==ADD_TO_DEV){
                var pos=UniversalLinkItem.source(player,stack);
                if(pos!=null&&UniversalLinkItem.canEditSource(player,pos)&&!player.getCooldowns().isOnCooldown(stack.getItem())){
                    player.getCooldowns().addCooldown(stack.getItem(),5);
                    UniversalLinkChannels.observe(player.serverLevel(),pos);
                    String block=UniversalLinkChannels.blockId(player.serverLevel(),pos);
                    if(!block.isEmpty()){
                        var dt=new UniversalLinkChannels.DeviceTarget(pos.asLong(),block);
                        ok=message.action()==ADD_TO_DEV
                            ? state.addDeviceTarget(player.getUUID(),message.channel(),dt)
                            : state.putDevice(player.getUUID(),message.channel(),dt);
                        kind=UniversalLinkItem.KIND_DEVICE;
                    }
                }
            }

            if(ok&&message.action()!=REMOVE&&message.action()!=REMOVE_CTRL&&message.action()!=REMOVE_DEV){
                UniversalLinkItem.select(stack,message.channel(),kind);
            }
            if(ok)player.getInventory().setChanged();
            else player.displayClientMessage(Component.translatable("ied.link.denied"),true);
            sync(player,message.hand(),false);
        });
        ctx.setPacketHandled(true);
    }

    private static void accept(Snapshot packet,Supplier<NetworkEvent.Context> supplier){
        var ctx=supplier.get();
        ctx.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->UniversalLinkScreen.receive(packet)));
        ctx.setPacketHandled(true);
    }
}
