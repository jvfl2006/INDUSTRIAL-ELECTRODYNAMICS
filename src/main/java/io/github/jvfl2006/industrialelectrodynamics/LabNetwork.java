package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import java.util.Optional;
import java.util.function.Supplier;

public final class LabNetwork {
    private static final String VERSION="4";
    private static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(
        new ResourceLocation(IndustrialElectrodynamics.MOD_ID,"lab"),()->VERSION,VERSION::equals,VERSION::equals);
    public static void init(){
        CHANNEL.registerMessage(0,Request.class,Request::encode,Request::decode,LabNetwork::handleRequest,Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1,Panel.class,Panel::encode,Panel::decode,LabNetwork::handlePanel,Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    public record Request(BlockPos pos,boolean apply,CompoundTag config){
        static void encode(Request m,FriendlyByteBuf b){b.writeBlockPos(m.pos);b.writeBoolean(m.apply);b.writeNbt(m.config);}
        static Request decode(FriendlyByteBuf b){return new Request(b.readBlockPos(),b.readBoolean(),b.readNbt());}
    }
    public record Panel(BlockPos pos,boolean open,CompoundTag data){
        static void encode(Panel m,FriendlyByteBuf b){b.writeBlockPos(m.pos);b.writeBoolean(m.open);b.writeNbt(m.data);}
        static Panel decode(FriendlyByteBuf b){return new Panel(b.readBlockPos(),b.readBoolean(),b.readNbt());}
    }
    private static BlockEntity nearby(ServerPlayer p,BlockPos pos){
        if(p==null||!p.level().hasChunkAt(pos)||pos.distToCenterSqr(p.getX(),p.getY(),p.getZ())>64)return null;
        return p.level().getBlockEntity(pos);
    }
    private static boolean editable(ServerPlayer p){return p.isCreative()&&p.hasPermissions(2);}
    private static void send(ServerPlayer p,BlockPos pos,boolean open){
        var be=nearby(p,pos);CompoundTag data;
        if(be instanceof ProgrammableSourceEntity s)data=s.panelData();
        else if(be instanceof LabDeviceEntity d)data=d.panelData();
        else if(be instanceof TransformerEntity tx)data=tx.panelData();
        else if(be instanceof GridEntity g)data=g.panelData();
        else {
            if(p==null||!p.level().hasChunkAt(pos)||pos.distToCenterSqr(p.getX(),p.getY(),p.getZ())>64)return;
            var block=p.level().getBlockState(pos).getBlock();
            if(!(block instanceof IndustrialPartBlock)&&!(block instanceof MagneticCoreBlock))return;
            data=new CompoundTag();data.putString("kind","part");data.putString("part",block instanceof IndustrialPartBlock part?part.part:"module_core_straight");
        }
        data.putBoolean("editable",editable(p));
        CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new Panel(pos,open,data));
    }
    public static void open(ServerPlayer p,BlockPos pos){send(p,pos,true);}
    public static void request(BlockPos pos,boolean apply,CompoundTag config){CHANNEL.sendToServer(new Request(pos,apply,config));}
    private static void handleRequest(Request m,Supplier<NetworkEvent.Context> ctx){
        var c=ctx.get();c.enqueueWork(()->{
            var p=c.getSender();var be=nearby(p,m.pos);if(be==null)return;
            if(m.apply){
                if(!editable(p)||m.config==null)return;
                try{
                    var t=m.config;
                    if(be instanceof ProgrammableSourceEntity s){
                        boolean ac=t.getBoolean("ac");double v=t.getDouble("volts");
                        s.configure(new SourceSettings(t.getBoolean("enabled"),ac?0:v,ac?v:0,ac?t.getDouble("hz"):0,
                            ac?t.getDouble("phase"):0,t.getDouble("resistance"),t.getDouble("trip")));
                    }else if(be instanceof LabDeviceEntity d)d.configure(t.getDouble("value"),t.getDouble("resistance"));
                    else if(be instanceof TransformerEntity tx)tx.configure(t.getDouble("p"),t.getDouble("s"));
                    else if(be instanceof GridEntity g)g.command(t.getBoolean("closed"),t.getBoolean("reset"),t.getDouble("limit"));
                }catch(IllegalArgumentException e){p.sendSystemMessage(Component.translatable("ied.ui.invalid")); }
            }
            send(p,m.pos,false);
        });c.setPacketHandled(true);
    }
    private static void handlePanel(Panel m,Supplier<NetworkEvent.Context> ctx){
        var c=ctx.get();c.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->{if(m.data()!=null&&"transformer".equals(m.data().getString("kind")))TransformerScreen.receive(m);else if(m.data()!=null&&"grid".equals(m.data().getString("kind")))GridScreen.receive(m);else if(m.data()!=null&&"part".equals(m.data().getString("kind")))IndustrialPartScreen.receive(m);else LabScreen.receive(m);}));c.setPacketHandled(true);
    }
}
