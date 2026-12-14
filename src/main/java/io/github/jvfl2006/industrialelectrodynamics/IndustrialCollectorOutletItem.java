package io.github.jvfl2006.industrialelectrodynamics;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Placement assistant for the four distinct AC_STAR industrial outlets.
 *
 * Right-click the actual industrial collector master with an A/B/C/N item.
 * We create a virtual hit on the exact corresponding empty outlet cell and
 * delegate to the vanilla BlockItem placement pipeline. This preserves
 * item consumption, placement events, permissions and the existing strict
 * native-topology anti-spoofing checks.
 *
 * The old manual placement at the exact expected cells still works.
 */
final class IndustrialCollectorOutletItem extends BlockItem {
    private final int port;

    IndustrialCollectorOutletItem(Block block, Item.Properties properties, int port) {
        super(block, properties);
        if(port < 0 || port > 3) throw new IllegalArgumentException("industrial outlet port");
        this.port = port;
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos master = context.getClickedPos();
        var state = level.getBlockState(master);

        if(state.getBlock() instanceof GeneratorElectricalBlock.AcPickup pickup && pickup.industrial) {
            Direction.Axis axis = state.getValue(GeneratorElectricalBlock.AXIS);
            BlockPos outlet = IndustrialCollectorLayout.position(master, axis, port);

            // Never load chunks or overwrite a block in order to place a terminal.
            if(!level.hasChunkAt(outlet) || !level.isEmptyBlock(outlet)) {
                if(!level.isClientSide && context.getPlayer() != null)
                    context.getPlayer().displayClientMessage(
                        Component.translatable("ied.generator.industrial_outlet.blocked",
                            outlet.getX(), outlet.getY(), outlet.getZ()), true);
                return InteractionResult.FAIL;
            }

            // An AIR cell is considered replaceable by BlockPlaceContext;
            // the simulated click therefore retains the exact AIR-cell position.
            // Delegating to BlockItem is important: do NOT call setBlock directly.
            BlockHitResult intendedHit = new BlockHitResult(
                Vec3.atCenterOf(outlet), Direction.UP, outlet, false);
            return super.useOn(new UseOnContext(
                context.getPlayer(), context.getHand(), intendedHit));
        }

        // Keep existing manual positional placement for prebuilt cabinet bases.
        return super.useOn(context);
    }

    @Override public void appendHoverText(ItemStack stack, Level level,
                                           List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable("ied.generator.industrial_outlet.place_hint")
            .withStyle(ChatFormatting.AQUA));
    }
}
