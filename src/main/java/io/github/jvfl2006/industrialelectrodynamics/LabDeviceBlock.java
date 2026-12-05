package io.github.jvfl2006.industrialelectrodynamics;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;

public class LabDeviceBlock extends IedHorizontalElectricBlock implements IBE<IedDeviceBlockEntity> {
    public final LabKind kind;
    public LabDeviceBlock(BlockBehaviour.Properties properties, LabKind kind) { super(properties); this.kind=kind; }
    public void initializeTerminals(){LabDeviceGeometry.initialize(this);}
    @Override public Class<IedDeviceBlockEntity> getBlockEntityClass(){return IedDeviceBlockEntity.class;}
    @Override public BlockEntityType<? extends IedDeviceBlockEntity> getBlockEntityType(){return LabRegistry.DEVICE_ENTITY.get();}
    @Override public InteractionResult use(BlockState state,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
        if(!player.getItemInHand(hand).isEmpty()) return InteractionResult.PASS;
        if(!level.isClientSide && player instanceof ServerPlayer sp) LabNetwork.open(sp,pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
