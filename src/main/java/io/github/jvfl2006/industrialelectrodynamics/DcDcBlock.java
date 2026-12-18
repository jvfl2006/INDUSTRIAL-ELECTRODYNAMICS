package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.base.IedEntityBlock;
import io.github.jvfl2006.industrialelectrodynamics.base.IedEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import java.util.List;
import java.util.UUID;

final class DcDcBlock extends IedHorizontalDeviceBlock implements IedEntityBlock<IedDeviceBlockEntity>{
    final DcDcMachine.Rating rating;
    DcDcBlock(Properties properties,DcDcMachine.Rating rating){
        super(properties);this.rating=rating;
        var base=rating==DcDcMachine.Rating.COMPACT?box(1,0,1,15,12,15):box(0,0,0,16,12,16);
        setTerminalCollection(horizontalNorthTerminals(this,new IedTerminalBox[]{
            pin("Input +",3,2,true),pin("Input −",11,2,false),
            pin("Output +",3,12,true),pin("Output −",11,12,false)},base));
    }
    private static IedTerminalBox pin(String label,int x,int z,boolean positive){
        return new IedTerminalBox(Component.literal(label),x,12,z,x+2,16,z+2).withColor(positive?0xc94040:0x444444);
    }
    @Override public Class<IedDeviceBlockEntity> getBlockEntityClass(){return IedDeviceBlockEntity.class;}
    @Override public BlockEntityType<? extends IedDeviceBlockEntity> getBlockEntityType(){return LabRegistry.DC_DC_ENTITY.get();}
    @Override public InteractionResult use(BlockState state,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
        if(!player.getItemInHand(hand).isEmpty())return InteractionResult.PASS;
        if(player instanceof ServerPlayer server)LabNetwork.open(server,pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    static final class View extends IedDeviceBlockEntity{
        private UUID token;
        private CompoundTag seed=new CompoundTag();
        View(BlockPos pos,BlockState state){super(LabRegistry.DC_DC_ENTITY.get(),pos,state);}
        @Override public void addBehaviours(List<IedEntityBehaviour> list){}
        @Override String nativeDeviceType(){return "dc_dc:"+((DcDcBlock)getBlockState().getBlock()).rating.name();}
        @Override UUID nativeDeviceToken(){if(token==null)token=UUID.randomUUID();return token;}
        @Override void writeNativeInitialState(CompoundTag tag){tag.put("IEDDcDc",seed.copy());}
        @Override protected void read(CompoundTag tag,boolean client){super.read(tag,client);if(!client&&tag.hasUUID("IEDGridToken"))token=tag.getUUID("IEDGridToken");seed=tag.getCompound("IEDDcDc").copy();}
        @Override protected void write(CompoundTag tag,boolean client){super.write(tag,client);if(!client)tag.putUUID("IEDGridToken",nativeDeviceToken());if(!writeNativeProjection(tag,"IEDDcDc"))writeNativeInitialState(tag);}
    }
}
