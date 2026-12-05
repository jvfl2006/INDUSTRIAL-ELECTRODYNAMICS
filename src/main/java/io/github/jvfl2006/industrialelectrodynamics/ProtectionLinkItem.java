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
   if(!(c.getLevel().getBlockEntity(c.getClickedPos()) instanceof IedDeviceBlockEntity g)||g.nativeDeviceType()==null||!g.nativeDeviceType().startsWith("grid:"))return InteractionResult.PASS;
   var kind=GridKind.valueOf(g.nativeDeviceType().substring(5));
   var t=c.getItemInHand().getOrCreateTag();String dim=c.getLevel().dimension().location().toString();
   if(kind.pilot()){t.putLong("pilot",c.getClickedPos().asLong());t.putString("dimension",dim);p.displayClientMessage(Component.literal("Pilot selected; click a breaker."),true);return InteractionResult.SUCCESS;}
   if(kind.breaker()&&t.contains("pilot")&&dim.equals(t.getString("dimension"))){
     BlockPos source=BlockPos.of(t.getLong("pilot"));
     if(source.distSqr(c.getClickedPos())>4096||!c.getLevel().hasChunkAt(source)||!(c.getLevel().getBlockEntity(source) instanceof IedDeviceBlockEntity relay)||!"grid:PILOT".equals(relay.nativeDeviceType()))return InteractionResult.FAIL;
     if(!NativeAuthorityRuntime.linkPilot(p.serverLevel(),relay,c.getClickedPos())){if(!(relay instanceof GridEntity legacy))return InteractionResult.FAIL;legacy.linkBreaker(c.getClickedPos());}t.remove("pilot");p.displayClientMessage(Component.literal("Pilot linked. Connect CT secondary and arm relay."),true);return InteractionResult.SUCCESS;
   }return InteractionResult.PASS;
 }
}
