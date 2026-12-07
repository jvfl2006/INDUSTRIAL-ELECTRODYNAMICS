package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.base.IedEntityBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
final class NativeTeslaBlock extends IedHorizontalDeviceBlock implements IedEntityBlock<IedDeviceBlockEntity>{
 NativeTeslaBlock(Properties p){super(p);}
 void initializeTerminals(){TeslaGeometry.initialize(this);}
 @Override public net.minecraft.world.level.material.PushReaction getPistonPushReaction(BlockState s){return net.minecraft.world.level.material.PushReaction.BLOCK;}
 @Override public Class<IedDeviceBlockEntity> getBlockEntityClass(){return IedDeviceBlockEntity.class;}
 @Override public BlockEntityType<? extends IedDeviceBlockEntity> getBlockEntityType(){return LabRegistry.TESLA_ENTITY.get();}
 @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player pl,InteractionHand h,BlockHitResult hit){if(!pl.getItemInHand(h).isEmpty())return InteractionResult.PASS;if(!l.isClientSide&&pl instanceof ServerPlayer sp)LabNetwork.open(sp,p);return InteractionResult.sidedSuccess(l.isClientSide);}
}
