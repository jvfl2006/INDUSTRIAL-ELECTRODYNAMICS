package io.github.jvfl2006.industrialelectrodynamics;

import java.util.List;
import java.util.Locale;
import io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Real registered IED spool, not a Power Grid WireItem. Original item ID and
 * physical profile are unchanged. Native ownership is required on the server. */
final class NativeIndustrialCableItem extends Item {
    final CableProfile profile;
    NativeIndustrialCableItem(Properties p,CableProfile profile){super(p);this.profile=java.util.Objects.requireNonNull(profile);}
    @Override public InteractionResult onItemUseFirst(ItemStack stack,UseOnContext ctx){
        var level=ctx.getLevel();var state=level.getBlockState(ctx.getClickedPos());
        if(ctx.getPlayer()==null)return InteractionResult.FAIL;
        var provider=state.getBlock() instanceof IedTerminalProvider p?p:null;
        boolean terminal=provider!=null&&provider.nativeTerminalIndexAt(state,ctx.getClickLocation().subtract(ctx.getClickedPos().getX(),ctx.getClickedPos().getY(),ctx.getClickedPos().getZ()))>=0;
        boolean draft=stack.getTagElement(NativeCablePlacement.KEY)!=null;
        if(!terminal&&!draft)return InteractionResult.PASS;
        if(level.isClientSide)return InteractionResult.SUCCESS;
        if(!(level instanceof ServerLevel server)||!NativeAuthorityRuntime.durableOwns(server))return InteractionResult.FAIL;
        return terminal?NativeCablePlacement.use(server,provider,state,ctx):NativeCablePlacement.waypoint(server,ctx);
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        var stack=player.getItemInHand(hand);
        if(player.isShiftKeyDown()&&stack.getTagElement(NativeCablePlacement.KEY)!=null){
            if(!level.isClientSide){stack.removeTagKey(NativeCablePlacement.KEY);stack.removeTagKey(NativeCableRoute.KEY);stack.removeTagKey("Connection");}
            return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
        }
        return InteractionResultHolder.pass(stack);
    }
    @Override public boolean isFoil(ItemStack stack){return super.isFoil(stack)||stack.getTagElement(NativeCablePlacement.KEY)!=null;}
    @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flag){
        super.appendHoverText(stack,level,lines,flag);
        if(profile.legacy()){
            lines.add(Component.literal("Legacy cable | "+profile.legacyResistancePerItem+" ohm / item"));
        }else lines.add(Component.translatable("ied.cable.section",profile.areaMm2));
        lines.add(Component.translatable("ied.cable.resistance",String.format(Locale.ROOT,"%.4f",profile.resistance(1,20)*1000)));
        lines.add(Component.translatable("ied.cable.ampacity",(int)profile.nominalAmps));
        lines.add(Component.translatable(profile.insulated?"ied.cable.insulated":"ied.cable.bare"));
    }
}
