package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
import java.util.function.Supplier;
import io.github.jvfl2006.industrialelectrodynamics.base.IedEntityBlock;
import net.minecraft.core.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
public final class LeviathanPartBlock extends Block implements IedEntityBlock<LeviathanPartEntity>{
 public static final DirectionProperty FACING=BlockStateProperties.HORIZONTAL_FACING;
 public static final BooleanProperty FORMED=BooleanProperty.create("formed");
 public final LeviathanBlueprint.Part role;
 private final Supplier<BlockEntityType<LeviathanPartEntity>> type;
 public LeviathanPartBlock(Properties properties,LeviathanBlueprint.Part role,Supplier<BlockEntityType<LeviathanPartEntity>> type){
  super(properties);this.role=role;this.type=type;registerDefaultState(defaultBlockState().setValue(FACING,Direction.EAST).setValue(FORMED,false));
 }
 @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACING,FORMED);}
 @Override public BlockState getStateForPlacement(BlockPlaceContext context){return defaultBlockState().setValue(FACING,context.getHorizontalDirection());}
 @Override public BlockState rotate(BlockState s,Rotation r){return s.setValue(FACING,r.rotate(s.getValue(FACING)));}
 @Override public BlockState mirror(BlockState s,Mirror m){return rotate(s,m.getRotation(s.getValue(FACING)));}
 @Override public Class<LeviathanPartEntity> getBlockEntityClass(){return LeviathanPartEntity.class;}
 @Override public BlockEntityType<LeviathanPartEntity> getBlockEntityType(){return type.get();}
 @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand hand,BlockHitResult hit){
  if(!player.getItemInHand(hand).isEmpty())return InteractionResult.PASS;
  if(!l.isClientSide&&l.getBlockEntity(p) instanceof LeviathanPartEntity part)part.interact(player);
  return InteractionResult.sidedSuccess(l.isClientSide);
 }
 @Override public void setPlacedBy(Level level,BlockPos pos,BlockState state,net.minecraft.world.entity.LivingEntity placer,net.minecraft.world.item.ItemStack stack){
  super.setPlacedBy(level,pos,state,placer,stack);
  if(!level.isClientSide&&role==LeviathanBlueprint.Part.SUPERVISOR&&placer instanceof Player p&&level.getBlockEntity(pos) instanceof LeviathanPartEntity part){part.enableGroundLayout();part.deploy(p);}
 }
 @Override public java.util.List<net.minecraft.world.item.ItemStack> getDrops(BlockState state,net.minecraft.world.level.storage.loot.LootParams.Builder params){
  if(role!=LeviathanBlueprint.Part.SUPERVISOR&&state.getValue(FORMED))return java.util.List.of();
  return super.getDrops(state,params);
 }
 @Override public void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moved){
  if(!s.is(next.getBlock())&&!l.isClientSide&&l.getBlockEntity(p) instanceof LeviathanPartEntity part)part.onBroken();
  IedEntityBlock.onRemove(s,l,p,next);super.onRemove(s,l,p,next,moved);
 }
}
