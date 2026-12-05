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

public final class ProgrammableSourceBlock extends IedHorizontalElectricBlock implements IBE<IedDeviceBlockEntity> {
    public ProgrammableSourceBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    // Power Grid terminal geometry uses Create/Catnip classes; initialize after registries are ready.
    public void initializeTerminals() {
        SourceBlockGeometry.initialize(this);
    }

    @Override public Class<IedDeviceBlockEntity> getBlockEntityClass() { return IedDeviceBlockEntity.class; }
    @Override public BlockEntityType<? extends IedDeviceBlockEntity> getBlockEntityType() { return LabRegistry.SOURCE_ENTITY.get(); }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!player.getItemInHand(hand).isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ProgrammableSourceEntity source)
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) LabNetwork.open(sp, pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
