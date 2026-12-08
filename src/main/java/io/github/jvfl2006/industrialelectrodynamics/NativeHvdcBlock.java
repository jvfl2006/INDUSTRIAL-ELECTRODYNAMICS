package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.base.IedEntityBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
final class NativeHvdcBlock extends IedHorizontalDeviceBlock implements IedEntityBlock<IedDeviceBlockEntity>{
    final HvdcRating rating;
    NativeHvdcBlock(Properties p,HvdcRating rating){super(p);this.rating=rating;}
    void initializeTerminals(){
        var t=new IedTerminalBox[5];var shape=Block.box(0,0,3,16,16,16);int[] xs={3,8,13,4,12};
        for(int j=0;j<5;j++){int x=xs[j],y=j<3?11:4;
            t[j]=new IedTerminalBox(Component.literal(new String[]{"AC A","AC B","AC C","DC +","DC -"}[j]),x-1.5,y-2,0,x+1.5,y+2,3).withColor(new int[]{0xbd6650,0xd7b958,0x6f96c3,0xc54e43,0x567eaf}[j]);shape=net.minecraft.world.phys.shapes.Shapes.or(shape,Block.box(x-1.5,y-2,0,x+1.5,y+2,3));}
        setTerminalCollection(horizontalNorthTerminals(this,t,shape));
    }
    @Override public Class<IedDeviceBlockEntity> getBlockEntityClass(){return IedDeviceBlockEntity.class;}
    @Override public BlockEntityType<? extends IedDeviceBlockEntity> getBlockEntityType(){return LabRegistry.HVDC_ENTITY.get();}
    @Override public net.minecraft.world.level.material.PushReaction getPistonPushReaction(BlockState s){return net.minecraft.world.level.material.PushReaction.BLOCK;}
    @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player pl,InteractionHand h,BlockHitResult hit){
        if(!pl.getItemInHand(h).isEmpty())return InteractionResult.PASS;
        if(!l.isClientSide&&pl instanceof ServerPlayer sp)LabNetwork.open(sp,p);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}
