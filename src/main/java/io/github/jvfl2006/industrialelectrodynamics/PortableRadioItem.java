package io.github.jvfl2006.industrialelectrodynamics;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

final class PortableRadioItem extends Item {
    private static final String KEY="IEDPortableRORChannel";
    PortableRadioItem(Properties p){super(p);}
    static String channel(ItemStack stack){
        String saved=stack.hasTag()?stack.getTag().getString(KEY):"";
        return PortableRadioRules.valid(saved)?saved:PortableRadioRules.DEFAULT_CHANNEL;
    }
    static void channel(ItemStack stack,String value){
        if(!PortableRadioRules.valid(value))throw new IllegalArgumentException("Invalid ROR channel");
        stack.getOrCreateTag().putString(KEY,value);
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        var stack=player.getItemInHand(hand);
        if(player.isShiftKeyDown()){
            if(level.isClientSide)
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->PortableRadioScreen.open(hand));
        }else if(player instanceof ServerPlayer server&&!server.isSpectator()){
            PortableRadioNetwork.toggle(server,hand);
        }
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
    }
    @Override public void appendHoverText(ItemStack stack,Level level,List<Component> tooltip,TooltipFlag flag){
        tooltip.add(Component.translatable("ied.portable_radio.frequency",channel(stack)).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("ied.portable_radio.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
