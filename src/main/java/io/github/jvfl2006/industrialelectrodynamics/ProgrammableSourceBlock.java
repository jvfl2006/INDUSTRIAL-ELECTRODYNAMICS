package io.github.jvfl2006.industrialelectrodynamics;

import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import org.patryk3211.powergrid.electricity.base.HorizontalElectricBlock;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;

public final class ProgrammableSourceBlock extends HorizontalElectricBlock implements IBE<ProgrammableSourceEntity> {
    public ProgrammableSourceBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    // Power Grid terminal geometry uses Create/Catnip classes; initialize after registries are ready.
    public void initializeTerminals() {
        var positive = new TerminalBoundingBox(Component.literal("+ / A"), 10, 12, 6, 14, 16, 10).withColor(0xff4444);
        var negative = new TerminalBoundingBox(Component.literal("- / B"), 2, 12, 6, 6, 16, 10).withColor(0x4444ff);
        setTerminalCollection(horizontalNorthTerminals(this, new TerminalBoundingBox[]{positive, negative},
                Shapes.or(box(1, 0, 1, 15, 12, 15), box(10, 12, 6, 14, 16, 10), box(2, 12, 6, 6, 16, 10))));
    }

    @Override public Class<ProgrammableSourceEntity> getBlockEntityClass() { return ProgrammableSourceEntity.class; }
    @Override public BlockEntityType<? extends ProgrammableSourceEntity> getBlockEntityType() { return LabRegistry.SOURCE_ENTITY.get(); }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!player.getItemInHand(hand).isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ProgrammableSourceEntity source)
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) LabNetwork.open(sp, pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
