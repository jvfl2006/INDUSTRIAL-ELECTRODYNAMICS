package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.server.level.ServerPlayer;
final class ProtectionLinkItem extends Item{
 ProtectionLinkItem(Properties p){super(p);}
 @Override public InteractionResult useOn(UseOnContext c){
   if(c.getLevel().isClientSide)return InteractionResult.SUCCESS;
   if(!(c.getPlayer() instanceof ServerPlayer p)||!p.isCreative()||!p.hasPermissions(2))return InteractionResult.FAIL;
   if(!(c.getLevel().getBlockEntity(c.getClickedPos()) instanceof GridEntity g))return InteractionResult.PASS;
   var t=c.getItemInHand().getOrCreateTag();String dim=c.getLevel().dimension().location().toString();
   if(g.gridKind().pilot()){t.putLong("pilot",c.getClickedPos().asLong());t.putString("dimension",dim);p.displayClientMessage(Component.literal("Pilot selected; click a breaker."),true);return InteractionResult.SUCCESS;}
   if(g.gridKind().breaker()&&t.contains("pilot")&&dim.equals(t.getString("dimension"))){
     BlockPos source=BlockPos.of(t.getLong("pilot"));
     if(source.distSqr(c.getClickedPos())>4096||!c.getLevel().hasChunkAt(source)||!(c.getLevel().getBlockEntity(source) instanceof GridEntity relay)||!relay.gridKind().pilot())return InteractionResult.FAIL;
     relay.linkBreaker(c.getClickedPos());t.remove("pilot");p.displayClientMessage(Component.literal("Pilot linked. Connect CT secondary and arm relay."),true);return InteractionResult.SUCCESS;
   }return InteractionResult.PASS;
 }
}
