package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.patryk3211.powergrid.electricity.wire.WireItem;

/** IED-owned cable profile; the legacy PG placement adapter is deliberately retained. */
public final class IndustrialCableItem extends WireItem {
    public final CableProfile profile;
    public IndustrialCableItem(Properties properties,CableProfile profile){super(properties);this.profile=profile;}
    @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flag){
        super.appendHoverText(stack,level,lines,flag);
        lines.add(Component.translatable("ied.cable.section",profile.areaMm2));
        lines.add(Component.translatable("ied.cable.resistance",String.format(Locale.ROOT,"%.4f",profile.resistance(1,20)*1000)));
        lines.add(Component.translatable("ied.cable.ampacity",(int)profile.nominalAmps));
        lines.add(Component.translatable(profile.insulated?"ied.cable.insulated":"ied.cable.bare"));
    }
}
