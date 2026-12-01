package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
/** User-placed structural parts. No hidden controller or auto-generated cells. */
final class TeslaModuleBlock extends Block {
 enum Role { BASE, PRIMARY, SECONDARY, TOP }
 final Role role;
 TeslaModuleBlock(Properties p,Role role){super(p);this.role=role;}
 @Override public PushReaction getPistonPushReaction(BlockState s){return PushReaction.BLOCK;}
}
