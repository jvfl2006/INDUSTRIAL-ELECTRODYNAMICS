package io.github.jvfl2006.industrialelectrodynamics.nativegrid;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

final class NativeDeviceBlock extends BaseEntityBlock {
    enum Kind {
        SOURCE("source",2),LOAD("load",2),JUNCTION("junction",1);
        final String id;final int terminals;
        Kind(String id,int terminals){this.id=id;this.terminals=terminals;}
    }
    final Kind kind;
    NativeDeviceBlock(Properties p,Kind k){super(p);kind=k;}
    @Override public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new NativeDeviceEntity(p,s);}
    @Override public RenderShape getRenderShape(BlockState s){return RenderShape.MODEL;}
    @Override public void onRemove(BlockState s,Level l,BlockPos p,BlockState replacement,boolean moving){
        if(!s.is(replacement.getBlock())&&l.getBlockEntity(p) instanceof NativeDeviceEntity e)e.destroy();
        super.onRemove(s,l,p,replacement,moving);
    }
    @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand hand,BlockHitResult hit){
        if(!player.getItemInHand(hand).isEmpty())return InteractionResult.PASS;
        if(!l.isClientSide&&l.getBlockEntity(p) instanceof NativeDeviceEntity e){
            try{
                e.ensureRegistered();
                if(kind==Kind.SOURCE&&player.isShiftKeyDown()&&player.isCreative()&&player.hasPermissions(2))e.toggle();
                player.displayClientMessage(Component.literal(e.report()),false);
            }catch(IllegalStateException ex){player.displayClientMessage(Component.literal(ex.getMessage()),false);}
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}
