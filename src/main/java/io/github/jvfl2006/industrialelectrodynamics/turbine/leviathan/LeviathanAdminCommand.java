package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.github.jvfl2006.industrialelectrodynamics.LeviathanRegistry;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/** Administrative test deployment; uses the same transactional path as the item. */
public final class LeviathanAdminCommand {
    private LeviathanAdminCommand() {}
    private static Direction facing(CommandSourceStack source) {
        return Direction.fromYRot(source.getRotation().y);
    }
    public static LiteralArgumentBuilder<CommandSourceStack> tree() {
        var spawn = Commands.literal("spawn").requires(s -> s.hasPermission(2))
            .executes(c -> {
                var source = c.getSource();
                if (!(source.getEntity() instanceof Player)) {
                    source.sendFailure(Component.literal("Specify a supervisor position and direction from the server console."));
                    return 0;
                }
                var direction = facing(source);
                return deploy(c, BlockPos.containing(source.getPosition()).relative(direction, 2), direction);
            });
        var pos = Commands.argument("pos", BlockPosArgument.blockPos())
            .executes(c -> deploy(c, BlockPosArgument.getLoadedBlockPos(c,"pos"),facing(c.getSource())));
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            pos.then(Commands.literal(direction.getName()).executes(c ->
                deploy(c, BlockPosArgument.getLoadedBlockPos(c,"pos"),direction)));
        }
        return Commands.literal("leviathan").then(spawn.then(pos));
    }
    private static int deploy(CommandContext<CommandSourceStack> c, BlockPos pos, Direction direction) {
        var source = c.getSource();
        var level = source.getLevel();
        Player player = source.getEntity() instanceof Player p ? p : null;
        if (player != null && (!player.isCreative() || !player.mayBuild() || player.isSpectator())) {
            source.sendFailure(Component.literal("Leviathan administrative deployment requires creative mode."));
            return 0;
        }
        if (!level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos)
                || !level.hasChunkAt(pos) || !level.getBlockState(pos).isAir()
                || (player != null && (!level.mayInteract(player,pos)
                    || player.getBoundingBox().intersects(new AABB(pos))))) {
            source.sendFailure(Component.translatable("ied.leviathan.deploy_obstructed"));
            return 0;
        }
        var block = LeviathanRegistry.part(LeviathanBlueprint.Part.SUPERVISOR);
        if (!level.setBlock(pos,block.defaultBlockState().setValue(LeviathanPartBlock.FACING,direction),3)) {
            source.sendFailure(Component.translatable("ied.leviathan.formation_failed"));
            return 0;
        }
        boolean success = false;
        try {
            if (level.getBlockEntity(pos) instanceof LeviathanPartEntity entity) {
                entity.enableGroundLayout();
                success = entity.deploy(player);
            }
        } finally {
            if (!success && level.getBlockState(pos).is(block)) level.removeBlock(pos,false);
        }
        if (!success) {
            source.sendFailure(Component.literal("Leviathan deployment rejected: inspect loaded chunks, permissions and the 43 x 11 x 11 clear footprint."));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("ied.leviathan.formed_preview"),false);
        return 1;
    }
}
