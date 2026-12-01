package io.github.jvfl2006.industrialelectrodynamics;
import com.simibubi.create.foundation.block.IBE;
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
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
final class TeslaBlock extends HorizontalElectricBlock implements IBE<TeslaEntity>{
 TeslaBlock(Properties p){super(p);}
 void initializeTerminals(){
  var a=new TerminalBoundingBox(Component.literal("AC / DC input 1"),2,4,0,6,9,3).withColor(0xc96c4e);
  var b=new TerminalBoundingBox(Component.literal("AC / DC input 2"),10,4,0,14,9,3).withColor(0x658cc1);
  setTerminalCollection(horizontalNorthTerminals(this,new TerminalBoundingBox[]{a,b},box(0,0,0,16,16,16)));
 }
 @Override public boolean accepts(ItemStack s){return super.accepts(s)||LabRegistry.isIndustrialWire(s);}
 @Override public net.minecraft.world.level.material.PushReaction getPistonPushReaction(BlockState s){return net.minecraft.world.level.material.PushReaction.BLOCK;}
 @Override public InteractionResult onWrenched(BlockState s,net.minecraft.world.item.context.UseOnContext c){return InteractionResult.FAIL;}
 @Override public Class<TeslaEntity> getBlockEntityClass(){return TeslaEntity.class;}
 @Override public BlockEntityType<? extends TeslaEntity> getBlockEntityType(){return LabRegistry.TESLA_ENTITY.get();}
 @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player pl,InteractionHand h,BlockHitResult hit){if(!pl.getItemInHand(h).isEmpty())return InteractionResult.PASS;if(!l.isClientSide&&pl instanceof ServerPlayer sp)LabNetwork.open(sp,p);return InteractionResult.sidedSuccess(l.isClientSide);}
}
