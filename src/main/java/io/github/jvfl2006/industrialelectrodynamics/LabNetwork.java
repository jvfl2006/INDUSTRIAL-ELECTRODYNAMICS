package io.github.jvfl2006.industrialelectrodynamics;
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
    private static final String VERSION="16";
    interface LegacyPanel {
        CompoundTag read(BlockEntity be);
        void apply(BlockEntity be,CompoundTag t,ServerPlayer p);
    }
    private static LegacyPanel legacyPanel;
    static void installLegacyPanel(LegacyPanel panel){
        if(legacyPanel!=null)throw new IllegalStateException("duplicate legacy panel adapter");
        legacyPanel=java.util.Objects.requireNonNull(panel);
    }
    private record OpenNativePanel(BlockPos pos,CompoundTag stamp){}
    // Client-side state only, replaced on explicit panel open; polling must not
    // silently adopt a different device at the same coordinates.
    private static volatile OpenNativePanel openNativePanel;
    private static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(
        new ResourceLocation(IndustrialElectrodynamics.MOD_ID,"lab"),()->VERSION,VERSION::equals,VERSION::equals);
    public static void init(){
        CHANNEL.registerMessage(0,Request.class,Request::encode,Request::decode,LabNetwork::handleRequest,Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1,Panel.class,Panel::encode,Panel::decode,LabNetwork::handlePanel,Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(2,Arc.class,Arc::encode,Arc::decode,LabNetwork::handleArc,Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(3,Hum.class,Hum::encode,Hum::decode,LabNetwork::handleHum,Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(4,Corona.class,Corona::encode,Corona::decode,LabNetwork::handleCorona,Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    public record Request(BlockPos pos,boolean apply,CompoundTag config){
        static void encode(Request m,FriendlyByteBuf b){b.writeBlockPos(m.pos);b.writeBoolean(m.apply);b.writeNbt(m.config);}
        static Request decode(FriendlyByteBuf b){return new Request(b.readBlockPos(),b.readBoolean(),b.readNbt());}
    }
    public record Panel(BlockPos pos,boolean open,CompoundTag data){
        static void encode(Panel m,FriendlyByteBuf b){b.writeBlockPos(m.pos);b.writeBoolean(m.open);b.writeNbt(m.data);}
        static Panel decode(FriendlyByteBuf b){return new Panel(b.readBlockPos(),b.readBoolean(),b.readNbt());}
    }
    public record Arc(long key,net.minecraft.world.phys.Vec3 a,net.minecraft.world.phys.Vec3 b,float intensity,double joules){
        public Arc(long key,net.minecraft.world.phys.Vec3 a,net.minecraft.world.phys.Vec3 b,float intensity){this(key,a,b,intensity,Math.expm1(Math.max(0,Math.min(1,intensity))*8));}
        static void encode(Arc m,FriendlyByteBuf b){b.writeLong(m.key);for(var p:new net.minecraft.world.phys.Vec3[]{m.a,m.b}){b.writeDouble(p.x);b.writeDouble(p.y);b.writeDouble(p.z);}b.writeFloat(m.intensity);b.writeDouble(m.joules);}
        static Arc decode(FriendlyByteBuf b){return new Arc(b.readLong(),new net.minecraft.world.phys.Vec3(b.readDouble(),b.readDouble(),b.readDouble()),new net.minecraft.world.phys.Vec3(b.readDouble(),b.readDouble(),b.readDouble()),b.readFloat(),b.readDouble());}
    }
    static void arc(net.minecraft.server.level.ServerLevel l,BlockPos owner,net.minecraft.world.phys.Vec3 a,net.minecraft.world.phys.Vec3 b,float intensity){arc(l,owner,a,b,intensity,Math.expm1(Math.max(0,Math.min(1,intensity))*8));}
    static void arc(net.minecraft.server.level.ServerLevel l,BlockPos owner,net.minecraft.world.phys.Vec3 a,net.minecraft.world.phys.Vec3 b,float intensity,double joules){
        long key=owner.asLong()^Long.rotateLeft(BlockPos.containing(b).asLong(),7);
        var mid=a.lerp(b,.5);CHANNEL.send(PacketDistributor.NEAR.with(()->new PacketDistributor.TargetPoint(mid.x,mid.y,mid.z,96,l.dimension())),new Arc(key,a,b,intensity,joules));
    }
    public record Hum(long key,net.minecraft.world.phys.Vec3 pos,float amplitude){
        static void encode(Hum m,FriendlyByteBuf b){b.writeLong(m.key);b.writeDouble(m.pos.x);b.writeDouble(m.pos.y);b.writeDouble(m.pos.z);b.writeFloat(m.amplitude);}
        static Hum decode(FriendlyByteBuf b){return new Hum(b.readLong(),new net.minecraft.world.phys.Vec3(b.readDouble(),b.readDouble(),b.readDouble()),b.readFloat());}
    }
    static void hum(net.minecraft.server.level.ServerLevel l,BlockPos owner,net.minecraft.world.phys.Vec3 pos,float amplitude){
        CHANNEL.send(PacketDistributor.NEAR.with(()->new PacketDistributor.TargetPoint(pos.x,pos.y,pos.z,32,l.dimension())),new Hum(owner.asLong(),pos,amplitude));
    }
    public record Corona(long key,net.minecraft.world.phys.Vec3 pos,float amplitude){
        static void encode(Corona m,FriendlyByteBuf b){b.writeLong(m.key);b.writeDouble(m.pos.x);b.writeDouble(m.pos.y);b.writeDouble(m.pos.z);b.writeFloat(m.amplitude);}
        static Corona decode(FriendlyByteBuf b){return new Corona(b.readLong(),new net.minecraft.world.phys.Vec3(b.readDouble(),b.readDouble(),b.readDouble()),b.readFloat());}
    }
    static void corona(net.minecraft.server.level.ServerLevel l,net.minecraft.world.phys.Vec3 pos,float amplitude){
        long key=Double.doubleToLongBits(pos.x)^Long.rotateLeft(Double.doubleToLongBits(pos.y),21)^Long.rotateLeft(Double.doubleToLongBits(pos.z),42);
        CHANNEL.send(PacketDistributor.NEAR.with(()->new PacketDistributor.TargetPoint(pos.x,pos.y,pos.z,24,l.dimension())),new Corona(key,pos,amplitude));
    }
    private static void handleCorona(Corona m,Supplier<NetworkEvent.Context> ctx){var c=ctx.get();c.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->ClientArcRenderer.corona(m)));c.setPacketHandled(true);}
    private static void handleHum(Hum m,Supplier<NetworkEvent.Context> ctx){var c=ctx.get();c.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->ClientArcRenderer.hum(m)));c.setPacketHandled(true);}
    private static void handleArc(Arc m,Supplier<NetworkEvent.Context> ctx){var c=ctx.get();c.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->ClientArcRenderer.accept(m)));c.setPacketHandled(true);}
    private static BlockEntity nearby(ServerPlayer p,BlockPos pos){
        if(p==null||!p.level().hasChunkAt(pos)||!LargeEquipmentAssembly.nearby(p.level(),pos,p.getX(),p.getY(),p.getZ()))return null;
        return p.level().getBlockEntity(pos);
    }
    private static boolean editable(ServerPlayer p,BlockEntity be){
        if(be instanceof io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelEntity ics)return !p.isSpectator()&&p.getAbilities().mayBuild&&p.level().mayInteract(p,be.getBlockPos())&&ics.canEdit(p);
        if(be instanceof io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.LeviathanPartEntity lv&&lv.hasPanel())return !p.isSpectator()&&p.getAbilities().mayBuild&&p.level().mayInteract(p,be.getBlockPos());
        if(be instanceof UrbanPoleTransformer.EntityView||be instanceof UrbanEnergyBridge.EntityView||be instanceof UrbanDistributionBoard.EntityView)return !p.isSpectator()&&p.getAbilities().mayBuild&&p.level().mayInteract(p,be.getBlockPos());
        if(be instanceof IedDeviceBlockEntity view&&"MULTIMETER".equals(view.nativeDeviceType()))return !p.isSpectator()&&p.getAbilities().mayBuild&&p.level().mayInteract(p,be.getBlockPos());
        if(be instanceof io.github.jvfl2006.industrialelectrodynamics.mechanics.MechanicalMachineEntity m&&m.governor())return !p.isSpectator()&&p.getAbilities().mayBuild&&p.level().mayInteract(p,be.getBlockPos());
        if(be instanceof IedDeviceBlockEntity view&&("lead_charger".equals(view.nativeDeviceType())||view.nativeDeviceType()!=null&&view.nativeDeviceType().startsWith("cell_charger:")||view.nativeDeviceType()!=null&&(view.nativeDeviceType().startsWith("LEAD_")||view.nativeDeviceType().startsWith("CELL_"))))return !p.isSpectator()&&p.getAbilities().mayBuild&&p.level().mayInteract(p,be.getBlockPos());
        if(be instanceof IedDeviceBlockEntity view&&view.nativeDeviceType()!=null&&(view.nativeDeviceType().startsWith("dc_dc:")||view.nativeDeviceType().startsWith("hvdc:")||view.nativeDeviceType().startsWith("converter:")&&ConverterKind.valueOf(view.nativeDeviceType().substring(10)).advanced()||EmbeddedGeneratorDevices.acOutput(view.nativeDeviceType())||view.nativeDeviceType().equals("protection:SYNC")))return !p.isSpectator()&&p.getAbilities().mayBuild&&p.level().mayInteract(p,be.getBlockPos());
        return p.isCreative()&&p.hasPermissions(2);
    }
    private static void send(ServerPlayer p,BlockPos pos,boolean open){
        send(p,pos,open,false);
    }
    private static void send(ServerPlayer p,BlockPos pos,boolean open,boolean extendedRbmk){
        var be=nearby(p,pos);CompoundTag data;
        if(be instanceof io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelEntity ics)data=ics.panel(extendedRbmk);
        else if(be instanceof io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.LeviathanPartEntity lv&&lv.hasPanel())data=lv.panel();
        else if(be instanceof io.github.jvfl2006.industrialelectrodynamics.mechanics.MechanicalMachineEntity m&&m.governor())data=m.governorPanel();
        else if(be instanceof IedDeviceBlockEntity view&&NativeAuthorityRuntime.suppressed(p.level())){
            try{data=NativePanelDispatch.read(p.serverLevel(),view);}
            catch(IllegalArgumentException|IllegalStateException ex){if(open)p.sendSystemMessage(Component.literal("IED: "+ex.getMessage()));return;}
        }
        else {
            data=legacyPanel==null?null:legacyPanel.read(be);
            if(data==null){
            if(p==null||!p.level().hasChunkAt(pos)||pos.distToCenterSqr(p.getX(),p.getY(),p.getZ())>64)return;
            var block=p.level().getBlockState(pos).getBlock();
            if(!(block instanceof IndustrialPartBlock)&&!(block instanceof MagneticCoreBlock)&&!(block instanceof UhvCorePackBlock))return;
            if(block instanceof GameOperationsConsole console)data=GameOperationsPanel.read(p.serverLevel(),pos,console.part);
            else if(block instanceof ThreePhaseObservationBlock observer){
                data=observer.observe(p.serverLevel(),pos,p.level().getBlockState(pos));
                data.putString("kind","phase_observation");
            }
            else{data=new CompoundTag();data.putString("kind","part");data.putString("part",block instanceof IndustrialPartBlock part?part.part:block instanceof UhvCorePackBlock?"uhv_core_pack":"module_core_straight");}
            }
        }
        if(be instanceof io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelEntity ics){data.putBoolean("icsCommandAuthorized",ics.canOperate(p));data.putBoolean("icsAccessManage",ics.canManage(p));}
        data.putBoolean("editable",editable(p,be));data.putBoolean("freeBuild",p.isCreative());data.putBoolean("creativeCommission",p.isCreative()&&p.hasPermissions(2));
        CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new Panel(pos,open,data));
    }
    public static void open(ServerPlayer p,BlockPos pos){send(p,pos,true);}
    public static void request(BlockPos pos,boolean apply,CompoundTag config){
        var pending=openNativePanel;var payload=config==null?new CompoundTag():config.copy();
        if(pending!=null&&pending.pos().equals(pos))payload.put(NativePanelStamp.KEY,pending.stamp().copy());
        CHANNEL.sendToServer(new Request(pos,apply,payload));
    }
    private static void handleRequest(Request m,Supplier<NetworkEvent.Context> ctx){
        var c=ctx.get();c.enqueueWork(()->{
            var p=c.getSender();var be=nearby(p,m.pos);
            if(be==null){
                if(!m.apply&&p!=null&&p.level().hasChunkAt(m.pos)&&m.pos.distToCenterSqr(p.getX(),p.getY(),p.getZ())<=64
                    &&(p.level().getBlockState(m.pos).getBlock() instanceof GameOperationsConsole||p.level().getBlockState(m.pos).getBlock() instanceof ThreePhaseObservationBlock))send(p,m.pos,false);
                return;
            }
            boolean nativeOwned=NativeAuthorityRuntime.suppressed(p.level());
            if(nativeOwned&&be instanceof IedDeviceBlockEntity view){
                try{NativePanelDispatch.validate(p.serverLevel(),view,m.config);}
                catch(IllegalArgumentException|IllegalStateException ex){if(m.apply)p.sendSystemMessage(Component.literal("IED: "+ex.getMessage()));return;}
            }else if(m.config!=null&&m.config.contains(NativePanelStamp.KEY))return;
            if(m.apply){
                if(!editable(p,be)||m.config==null)return;
                try{
                    var t=m.config;
                    if(be instanceof io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelEntity ics)ics.configure(p,t);
                    else if(be instanceof io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.LeviathanPartEntity lv&&lv.hasPanel())lv.configurePanel(p,t);
                    else if(be instanceof io.github.jvfl2006.industrialelectrodynamics.mechanics.MechanicalMachineEntity m2&&m2.governor())m2.configureGovernor(t);
                    else if(be instanceof IedDeviceBlockEntity view&&NativeAuthorityRuntime.suppressed(p.level()))NativePanelDispatch.apply(p.serverLevel(),view,t,p);
                    else if(legacyPanel!=null)legacyPanel.apply(be,t,p);
                }catch(IllegalArgumentException|IllegalStateException e){p.sendSystemMessage(e.getMessage()==null||e.getMessage().isBlank()?Component.translatable("ied.ui.invalid"):Component.literal("IED: "+e.getMessage())); }
            }
            send(p,m.pos,false,!m.apply&&m.config!=null&&m.config.getBoolean("rbmkView"));
        });c.setPacketHandled(true);
    }
    private static void handlePanel(Panel m,Supplier<NetworkEvent.Context> ctx){
        var c=ctx.get();c.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->{if(m.open()){openNativePanel=m.data()!=null&&m.data().contains(NativePanelStamp.KEY,10)?new OpenNativePanel(m.pos(),m.data().getCompound(NativePanelStamp.KEY).copy()):null;}if(m.data()!=null&&"ics_panel".equals(m.data().getString("kind")))IcsPanelScreen.receive(m);else if(m.data()!=null&&"leviathan_structure".equals(m.data().getString("kind")))LeviathanStructureScreen.receive(m);else if(m.data()!=null&&"mechanical_governor".equals(m.data().getString("kind")))GovernorScreen.receive(m);else if(m.data()!=null&&"dc_dc".equals(m.data().getString("kind")))DcDcScreen.receive(m);else if(m.data()!=null&&"hvdc".equals(m.data().getString("kind")))HvdcScreen.receive(m);else if(m.data()!=null&&"synchronizer".equals(m.data().getString("kind")))SynchronizerScreen.receive(m);else if(m.data()!=null&&"advanced_converter".equals(m.data().getString("kind")))AdvancedConverterScreen.receive(m);else if(m.data()!=null&&"generator_ac".equals(m.data().getString("kind")))AcGeneratorScreen.receive(m);else if(m.data()!=null&&"lead_battery".equals(m.data().getString("kind")))LeadAcidScreen.receive(m);else if(m.data()!=null&&"cell_pack".equals(m.data().getString("kind")))CellPackScreen.receive(m);else if(m.data()!=null&&"cell_charger".equals(m.data().getString("kind")))CellChargerScreen.receive(m);else if(m.data()!=null&&"lead_charger".equals(m.data().getString("kind")))LeadChargerScreen.receive(m);else if(m.data()!=null&&"battery_core_test".equals(m.data().getString("kind")))BatteryTestScreen.receive(m);else if(m.data()!=null&&"urban_energy_bridge".equals(m.data().getString("kind")))UrbanEnergyScreen.receive(m);else if(m.data()!=null&&"urban_board".equals(m.data().getString("kind")))UrbanBoardScreen.receive(m);else if(m.data()!=null&&"urban_transformer".equals(m.data().getString("kind")))UrbanTransformerScreen.receive(m);else if(m.data()!=null&&"transformer".equals(m.data().getString("kind")))TransformerScreen.receive(m);else if(m.data()!=null&&"tesla".equals(m.data().getString("kind")))TeslaScreen.receive(m);else if(m.data()!=null&&"protection".equals(m.data().getString("kind")))ProtectionScreen.receive(m);else if(m.data()!=null&&"converter".equals(m.data().getString("kind")))ConverterScreen.receive(m);else if(m.data()!=null&&"phase".equals(m.data().getString("kind")))PhaseScreen.receive(m);else if(m.data()!=null&&"supervisor".equals(m.data().getString("kind")))SupervisorScreen.receive(m);else if(m.data()!=null&&"grid".equals(m.data().getString("kind")))GridScreen.receive(m);else if(m.data()!=null&&"phase_observation".equals(m.data().getString("kind")))ThreePhaseObservationScreen.receive(m);else if(m.data()!=null&&"operations_console".equals(m.data().getString("kind")))GameOperationsScreen.receive(m);else if(m.data()!=null&&"part".equals(m.data().getString("kind")))IndustrialPartScreen.receive(m);else LabScreen.receive(m);}));c.setPacketHandled(true);
    }
}
