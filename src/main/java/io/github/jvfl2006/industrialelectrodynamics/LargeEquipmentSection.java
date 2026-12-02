package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import org.patryk3211.powergrid.electricity.base.*;
/** Sections never own circuit nodes; all placement forwards to original master. */
final class LargeEquipmentSection extends Block implements IElectric {
 static final IntegerProperty CELL=IntegerProperty.create("cell",1,LargeEquipmentLayout.MAX_CELLS-1);
 static final DirectionProperty FACING=BlockStateProperties.HORIZONTAL_FACING;
 final LargeEquipmentLayout layout;
 LargeEquipmentSection(Properties p,LargeEquipmentLayout k){super(p);layout=k;registerDefaultState(defaultBlockState().setValue(FACING,Direction.NORTH).setValue(CELL,1));}
 @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACING,CELL);}
 BlockPos master(BlockPos p,BlockState s){return layout.master(p,s.getValue(FACING),s.getValue(CELL));}
 private boolean valid(Level l,BlockPos p,BlockState s){var q=master(p,s);return s.getValue(CELL)<layout.cells()&&l.hasChunkAt(q)&&LargeEquipmentAssembly.layout(l.getBlockState(q))==layout&&LargeEquipmentAssembly.facing(l.getBlockState(q))==s.getValue(FACING);}
 @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){return layout.shape(s.getValue(CELL),s.getValue(FACING));}
 @Override public int terminalCount(){return layout.portCount();}
 @Override public ITerminalPlacement terminal(BlockState s,int i){return layout.localTerminal(i,s.getValue(FACING),s.getValue(CELL));}
 @Override public boolean accepts(ItemStack stack){return !layout.tower&&(LabRegistry.isIndustrialWire(stack)||IElectric.super.accepts(stack));}
 @Override public ElectricBehaviour getBehaviour(Level l,BlockPos p,BlockState s){if(!valid(l,p,s))return null;var q=master(p,s);var e=IElectric.getAt(l,q);return e==null?null:e.getBehaviour(l,q,l.getBlockState(q));}
 @Override public InteractionResult onWire(BlockState s,UseOnContext c){
  if(layout.tower||!valid(c.getLevel(),c.getClickedPos(),s))return InteractionResult.PASS;
  int i=terminalIndexAt(s,c.getClickLocation().subtract(c.getClickedPos().getX(),c.getClickedPos().getY(),c.getClickedPos().getZ()));if(i<0)return InteractionResult.PASS;
  var q=master(c.getClickedPos(),s);var hit=new BlockHitResult(c.getClickLocation(),c.getClickedFace(),q,false);var electric=IElectric.getAt(c.getLevel(),q);
  return electric==null?InteractionResult.FAIL:electric.onWire(c.getLevel().getBlockState(q),new UseOnContext(c.getPlayer(),c.getHand(),hit));
 }
 @Override public void onPlace(BlockState s,Level l,BlockPos p,BlockState old,boolean moving){super.onPlace(s,l,p,old,moving);if(!l.isClientSide)l.scheduleTick(p,this,40);}
 @Override public void tick(BlockState s,ServerLevel l,BlockPos p,RandomSource random){var q=master(p,s);if(l.hasChunkAt(q)&&!valid(l,p,s)){l.removeBlock(p,false);return;}l.scheduleTick(p,this,200);}
 @Override public void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moving){if(!s.is(next.getBlock())&&!l.isClientSide&&!LargeEquipmentAssembly.removing(l)&&valid(l,p,s))l.destroyBlock(master(p,s),true);super.onRemove(s,l,p,next,moving);}
 @Override public PushReaction getPistonPushReaction(BlockState s){return PushReaction.BLOCK;}
 @Override public InteractionResult onWrenched(BlockState s,UseOnContext c){return InteractionResult.FAIL;}
 @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player pl,InteractionHand h,BlockHitResult hit){
  if(!valid(l,p,s))return InteractionResult.PASS;var q=master(p,s);var state=l.getBlockState(q);
  if(state.getBlock() instanceof GridBlock g)return g.use(state,l,q,pl,h,hit);return InteractionResult.PASS;
 }
}
