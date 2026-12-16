package io.github.jvfl2006.industrialelectrodynamics;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** One real handheld item with a durable, per-item ordered channel list. */
final class PortableRadioItem extends Item {
    private static final String OLD_CHANNEL="IEDPortableRORChannel";
    private static final String CHANNEL_LIST="IEDPortableRORChannels";
    private static final String SELECTED="IEDPortableRORSelected";
    PortableRadioItem(Properties properties){super(properties);}

    static List<String> channels(ItemStack stack) {
        var tag=stack.getTag();
        if(tag!=null&&tag.contains(CHANNEL_LIST,Tag.TAG_LIST)) {
            var nbt=tag.getList(CHANNEL_LIST,Tag.TAG_STRING);
            var names=new ArrayList<String>();
            for(int i=0;i<nbt.size();i++)names.add(nbt.getString(i));
            return PortableRadioChannelBook.cleaned(names);
        }
        String old=tag==null?"":tag.getString(OLD_CHANNEL);
        return PortableRadioChannelBook.legacy(old);
    }

    static String selected(ItemStack stack) {
        var tag=stack.getTag();
        var names=channels(stack);
        if(tag!=null) {
            String selected=tag.getString(SELECTED);
            if(names.contains(selected))return selected;
            String legacy=tag.getString(OLD_CHANNEL);
            if(names.contains(legacy))return legacy;
        }
        return PortableRadioChannelBook.selected(names,"");
    }

    static void store(ItemStack stack,List<String> channels,String selected) {
        var list=PortableRadioChannelBook.cleaned(channels);
        var nbt=new ListTag();
        for(String name:list)nbt.add(StringTag.valueOf(name));
        var root=stack.getOrCreateTag();
        root.put(CHANNEL_LIST,nbt);
        String choice=PortableRadioChannelBook.selected(list,selected);
        root.putString(SELECTED,choice);
        if(!choice.isEmpty())root.putString(OLD_CHANNEL,choice);
        else root.remove(OLD_CHANNEL);
    }

    static boolean add(ItemStack stack,String channel) {
        var original=channels(stack);
        var next=PortableRadioChannelBook.add(original,channel);
        if(next.size()==original.size())return false;
        store(stack,next,selected(stack));
        return true;
    }

    static boolean remove(ItemStack stack,String channel) {
        var original=channels(stack);
        var next=PortableRadioChannelBook.remove(original,channel);
        if(next.size()==original.size())return false;
        store(stack,next,selected(stack));
        return true;
    }

    static boolean select(ItemStack stack,String channel) {
        if(!channels(stack).contains(channel))return false;
        store(stack,channels(stack),channel);
        return true;
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        ItemStack stack=player.getItemInHand(hand);
        if(player instanceof ServerPlayer server&&!server.isSpectator()) {
            if(player.isShiftKeyDown())PortableRadioNetwork.quickToggle(server,hand);
            else PortableRadioNetwork.open(server,hand);
        }
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
    }

    @Override public void appendHoverText(ItemStack stack,Level level,List<Component> tooltip,TooltipFlag flag) {
        var channels=channels(stack);
        tooltip.add(Component.translatable("ied.portable_radio.count",channels.size(),PortableRadioChannelBook.MAX_ON_REMOTE).withStyle(ChatFormatting.AQUA));
        String selected=selected(stack);
        if(!selected.isEmpty())tooltip.add(Component.translatable("ied.portable_radio.selected",selected).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("ied.portable_radio.tooltip_multi").withStyle(ChatFormatting.DARK_GRAY));
    }
}
