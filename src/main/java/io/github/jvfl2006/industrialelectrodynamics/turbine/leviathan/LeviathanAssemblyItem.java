package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
/** Checks the entire footprint before vanilla commits or consumes the portable item. */
public final class LeviathanAssemblyItem extends BlockItem {
 public LeviathanAssemblyItem(Block block,Properties properties){super(block,properties);}
 private static String cellProblem(Level level,BlockPos pos,Player player){
  if(!level.isInWorldBounds(pos)||!level.getWorldBorder().isWithinBounds(pos))return "ied.leviathan.deploy_obstructed";
  if(!level.hasChunkAt(pos))return "ied.leviathan.deploy_unloaded";
  if(!level.isEmptyBlock(pos)||player!=null&&(!level.mayInteract(player,pos)||player.getBoundingBox().intersects(new AABB(pos))))return "ied.leviathan.deploy_obstructed";
  return null;
 }
 public static String footprintProblem(Level level,BlockPos base,int turns,Player player){
  var origin=LeviathanBlueprint.origin(turns,true);
  for(var r:LeviathanBlueprint.required(turns,true)){
   if(r.part()==LeviathanBlueprint.Part.SUPERVISOR)continue;
   var cell=r.cell();String issue=cellProblem(level,base.offset(cell.x()-origin.x(),cell.y()-origin.y(),cell.z()-origin.z()),player);
   if(issue!=null)return issue;
  }
  for(var cell:LeviathanBlueprint.proxies(turns,true)){
   String issue=cellProblem(level,base.offset(cell.x()-origin.x(),cell.y()-origin.y(),cell.z()-origin.z()),player);
   if(issue!=null)return issue;
  }
  return null;
 }
 @Override public InteractionResult place(BlockPlaceContext context){
  if(!context.getLevel().isClientSide){
   int turns=switch(context.getHorizontalDirection()){case EAST->0;case SOUTH->1;case WEST->2;default->3;};
   var issue=footprintProblem(context.getLevel(),context.getClickedPos(),turns,context.getPlayer());
   if(issue!=null){if(context.getPlayer()!=null)context.getPlayer().displayClientMessage(Component.translatable(issue),true);return InteractionResult.FAIL;}
  }
  return super.place(context);
 }
}
