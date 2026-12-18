package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.base.IedEntityBlock;
import io.github.jvfl2006.industrialelectrodynamics.physics.DcDcControl;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
final class NativeDcDcBlock extends IedHorizontalDeviceBlock implements IedEntityBlock<IedDeviceBlockEntity>{
    final DcDcControl.Rating rating;
    NativeDcDcBlock(Properties p,DcDcControl.Rating r){
        super(p);rating=r;
        setTerminalCollection(horizontalNorthTerminals(this,new IedTerminalBox[]{
            terminal("IN +",3,2,0xc94040),terminal("IN -",11,2,0x444444),
            terminal("OUT +",3,12,0xc94040),terminal("OUT -",11,12,0x444444)
        },r==DcDcControl.Rating.COMPACT ? box(1,0,1,15,12,15) : box(0,0,0,16,12,16)));
    }
    private static IedTerminalBox terminal(String name,int x,int z,int color){
        return new IedTerminalBox(Component.literal(name),x,12,z,x+2,16,z+2).withColor(color);
    }
    public Class<IedDeviceBlockEntity> getBlockEntityClass(){return IedDeviceBlockEntity.class;}
    public BlockEntityType<? extends IedDeviceBlockEntity> getBlockEntityType(){return LabRegistry.DC_DC_ENTITY.get();}
    @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand hand,BlockHitResult hit){
        if(!player.getItemInHand(hand).isEmpty())return InteractionResult.PASS;
        if(!l.isClientSide&&player instanceof net.minecraft.server.level.ServerPlayer sp)LabNetwork.open(sp,p);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}
