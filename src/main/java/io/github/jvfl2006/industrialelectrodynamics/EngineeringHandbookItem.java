package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
/** A localized, reusable handbook. No saved book NBT or server-only UI dependencies. */
final class EngineeringHandbookItem extends Item {
    private final CreativeCatalog.Section section;
    EngineeringHandbookItem(CreativeCatalog.Section section){super(new Properties().stacksTo(1));this.section=section;}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        if(level.isClientSide)EngineeringHandbookScreen.open(section);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
    }
}
