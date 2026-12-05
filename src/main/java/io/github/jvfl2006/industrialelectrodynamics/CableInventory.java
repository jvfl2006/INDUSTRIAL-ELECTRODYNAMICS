package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Item accounting for IED cable placement; preserve legacy inventory-wide
 * matching and creative mode behavior. Only consume after a successful spawn. */
final class CableInventory {
    private CableInventory(){}
    static boolean hasEnough(@Nullable Player player,ItemStack stack,int count){
        if(count<=0||stack.isEmpty())return false;
        return player==null?stack.getCount()>=count:
            player.isCreative()||player.getInventory().countItem(stack.getItem())>=count;
    }
    static void consume(@Nullable Player player,ItemStack stack,int count){
        if(count<=0)throw new IllegalArgumentException("invalid cable item count");
        if(player==null){stack.shrink(Math.min(count,stack.getCount()));return;}
        if(player.isCreative())return;
        var item=stack.getItem();
        ContainerHelper.clearOrCountMatchingItems(player.getInventory(),s->s.is(item),count,false);
    }
}
