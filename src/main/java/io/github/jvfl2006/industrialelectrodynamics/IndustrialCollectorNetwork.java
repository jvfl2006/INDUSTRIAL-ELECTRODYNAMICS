package io.github.jvfl2006.industrialelectrodynamics;

import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * Explicit, server-authenticated interactions with an over-size ONE-block model.
 * No fake BlockHitResult outside the anchor, no secondary BlockStates or grid nodes.
 * All actions are revalidated against authoritative world/terminal geometry.
 */
final class IndustrialCollectorNetwork {
    private static final String VERSION="1";
    private static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(
        new ResourceLocation(IndustrialElectrodynamics.MOD_ID,"industrial_collector"),
        ()->VERSION,VERSION::equals,VERSION::equals);
    record Click(BlockPos master,int port,InteractionHand hand,Vec3 point){}
    private IndustrialCollectorNetwork(){}
    static void init(){
        CHANNEL.registerMessage(0,Click.class,IndustrialCollectorNetwork::encode,
            IndustrialCollectorNetwork::decode,IndustrialCollectorNetwork::handle,
            Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }
    private static void encode(Click c,FriendlyByteBuf b){
        b.writeBlockPos(c.master);b.writeByte(c.port);b.writeEnum(c.hand);
        b.writeDouble(c.point.x);b.writeDouble(c.point.y);b.writeDouble(c.point.z);
    }
    private static Click decode(FriendlyByteBuf b){
        return new Click(b.readBlockPos(),b.readByte(),b.readEnum(InteractionHand.class),
            new Vec3(b.readDouble(),b.readDouble(),b.readDouble()));
    }
    static void send(BlockPos master,int port,InteractionHand hand,Vec3 point){
        CHANNEL.sendToServer(new Click(master,port,hand,point));
    }
    private static void handle(Click click,Supplier<NetworkEvent.Context> supplier){
        var context=supplier.get();
        context.enqueueWork(()->{
            ServerPlayer player=context.getSender();
            if(player==null||player.isSpectator()||!player.getAbilities().mayBuild)return;
            ServerLevel level=player.serverLevel();
            BlockPos master=click.master;
            if(!level.hasChunkAt(master)||!level.mayInteract(player,master))return;
            var state=level.getBlockState(master);
            if(!(state.getBlock() instanceof GeneratorElectricalBlock.AcPickup pickup)
                ||!pickup.industrial)return;
            if(click.port < -1 || click.port > 3)return;
            Vec3 eye=player.getEyePosition();
            Vec3 point=click.point;
            if(!Double.isFinite(point.x)||!Double.isFinite(point.y)||!Double.isFinite(point.z)
                ||eye.distanceToSqr(point)>64)return;
            var geometry=click.port>=0
                ? pickup.nativeTerminal(state,click.port).getOutline()
                    .move(master).inflate(.2)
                : IndustrialCollectorGeometry.bounds(
                    state.getValue(GeneratorElectricalBlock.AXIS)).move(master).inflate(.15);
            if(!geometry.contains(point))return;
            // Verify the player's actual sight direction, not the client's claimed
            // terminal number or block position alone.
            Vec3 direction=point.subtract(eye);
            if(direction.lengthSqr()<.01
                ||direction.normalize().dot(player.getLookAngle())<.78)return;
            var sight=level.clip(new ClipContext(eye,point,
                ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player));
            if(sight.getType()!=net.minecraft.world.phys.HitResult.Type.MISS
                &&!sight.getBlockPos().equals(master)
                &&eye.distanceToSqr(sight.getLocation())+0.10<eye.distanceToSqr(point))return;
            if(click.port<0) {
                if(!player.getItemInHand(click.hand).isEmpty())return;
                LabNetwork.open(player,master);
            }else{
                if(!(player.getItemInHand(click.hand).getItem() instanceof NativeIndustrialCableItem))
                    return;
                var result=NativeCablePlacement.useCollector(level,player,
                    click.hand,master,click.port);
                if(result==net.minecraft.world.InteractionResult.FAIL)
                    player.displayClientMessage(Component.literal(
                        "IED: electrical terminal unavailable; check native circuit and cable."),true);
            }
        });
        context.setPacketHandled(true);
    }
}
