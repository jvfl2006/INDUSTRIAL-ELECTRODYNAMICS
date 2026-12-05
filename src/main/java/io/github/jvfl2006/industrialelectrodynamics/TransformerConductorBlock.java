package io.github.jvfl2006.industrialelectrodynamics;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;

/** A single pole through a transformer wall or a rigid conductor segment. */
public final class TransformerConductorBlock extends IedElectricBlock implements IBE<IedDeviceBlockEntity> {
 public static final DirectionProperty FACING=BlockStateProperties.FACING;
 private static final int[] INNER={5,0,5,11,2,11},OUTER={5,14,5,11,16,11};
 private static final int[] FLANGE={1,4,1,15,6,15},INSULATOR={3,2,3,13,14,13},BAR={6,2,6,10,14,10};
 final boolean bushing;
 TransformerConductorBlock(Properties p,boolean bushing){super(p);this.bushing=bushing;registerDefaultState(defaultBlockState().setValue(FACING,Direction.UP));}
 @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(FACING);}
 @Override public BlockState getStateForPlacement(BlockPlaceContext c){return defaultBlockState().setValue(FACING,c.getClickedFace());}
 @Override public BlockState rotate(BlockState s,Rotation r){return s.setValue(FACING,r.rotate(s.getValue(FACING)));}
 @Override public BlockState mirror(BlockState s,Mirror m){return s.setValue(FACING,m.mirror(s.getValue(FACING)));}
 int terminalTowards(BlockState s,Direction d){Direction axis=s.getValue(FACING);return d==axis?1:d==axis.getOpposite()?0:-1;}
 double conductorResistance(){return bushing?.0004:.00015;}
 void initializeTerminals(){TransformerConductorGeometry.initialize(this,bushing);}
 @Override public boolean accepts(ItemStack s){return super.accepts(s)||LabRegistry.isIndustrialWire(s);}
 @Override public Class<IedDeviceBlockEntity> getBlockEntityClass(){return IedDeviceBlockEntity.class;}
 @Override public BlockEntityType<? extends IedDeviceBlockEntity> getBlockEntityType(){return LabRegistry.TRANSFORMER_CONDUCTOR_ENTITY.get();}
 @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand hand,BlockHitResult hit){
   if(!player.getItemInHand(hand).isEmpty())return InteractionResult.PASS;
   if(!l.isClientSide&&player instanceof ServerPlayer sp&&l.getBlockEntity(p) instanceof TransformerConductorEntity e)sp.displayClientMessage(Component.literal(e.description()),true);
   return InteractionResult.sidedSuccess(l.isClientSide);
 }
}
