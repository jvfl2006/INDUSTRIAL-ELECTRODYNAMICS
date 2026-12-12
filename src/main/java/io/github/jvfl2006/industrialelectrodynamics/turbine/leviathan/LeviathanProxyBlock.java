package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
/** Invisible physical collision volume. The visual mesh is drawn by its body anchors. */
public final class LeviathanProxyBlock extends Block implements EntityBlock {
 private final Supplier<BlockEntityType<LeviathanProxyEntity>> type;
 public LeviathanProxyBlock(Properties p,Supplier<BlockEntityType<LeviathanProxyEntity>> type){super(p);this.type=type;}
 @Override public RenderShape getRenderShape(BlockState s){return RenderShape.INVISIBLE;}
 @Override public BlockEntity newBlockEntity(BlockPos p,BlockState s){return type.get().create(p,s);}
 @Override public void tick(BlockState s,net.minecraft.server.level.ServerLevel level,BlockPos pos,net.minecraft.util.RandomSource random){
  if(level.getBlockEntity(pos) instanceof LeviathanProxyEntity e&&!e.checkOwner())level.scheduleTick(pos,this,200+random.nextInt(100));
 }
 @Override public void onRemove(BlockState s,Level level,BlockPos p,BlockState next,boolean moved){
  if(!s.is(next.getBlock())&&!level.isClientSide&&level.getBlockEntity(p) instanceof LeviathanProxyEntity e)e.broken();
  super.onRemove(s,level,p,next,moved);
 }
}
