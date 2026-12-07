package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.mechanics.MechanicalMachineBlock;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;

/** Two-point winding construction adapted from Power Grid WindingItem. */
final class GeneratorCoilItem extends Item {
    GeneratorCoilItem(Properties p){super(p);}
    private static Direction.Axis shaftAxis(net.minecraft.world.level.block.state.BlockState s){
        if(s.getBlock() instanceof MechanicalMachineBlock m&&m.kind==MechanicalMachineBlock.Kind.SHAFT)return s.getValue(MechanicalMachineBlock.FACING).getAxis();
        var id=ForgeRegistries.BLOCKS.getKey(s.getBlock());
        return id!=null&&id.toString().equals("create:shaft")&&s.hasProperty(BlockStateProperties.AXIS)?s.getValue(BlockStateProperties.AXIS):null;
    }
    @Override public boolean isFoil(net.minecraft.world.item.ItemStack s){return s.getTagElement("Connection")!=null;}
    @Override public InteractionResult useOn(UseOnContext c){
        var level=c.getLevel();var pos=c.getClickedPos();var stack=c.getItemInHand();var player=c.getPlayer();
        if(player==null||!player.mayBuild())return InteractionResult.FAIL;
        if(player.isShiftKeyDown()){if(!level.isClientSide)stack.removeTagKey("Connection");return InteractionResult.SUCCESS;}
        var state=level.getBlockState(pos);if(shaftAxis(state)==null)return InteractionResult.PASS;
        if(level.isClientSide)return InteractionResult.SUCCESS;
        if(!(level instanceof ServerLevel server))return InteractionResult.FAIL;
        var tag=stack.getTagElement("Connection");String dimension=level.dimension().location().toString();
        if(tag==null){tag=stack.getOrCreateTagElement("Connection");tag.putLong("pos",pos.asLong());tag.putString("dimension",dimension);player.displayClientMessage(Component.literal("First winding shaft selected"),true);return InteractionResult.SUCCESS;}
        if(!dimension.equals(tag.getString("dimension"))){stack.removeTagKey("Connection");return InteractionResult.FAIL;}
        var first=BlockPos.of(tag.getLong("pos"));if(!level.hasChunkAt(first))return InteractionResult.FAIL;
        var other=level.getBlockState(first);if(shaftAxis(other)==null){stack.removeTagKey("Connection");return InteractionResult.FAIL;}
        var magnetic=shaftAxis(state);
        if(shaftAxis(other)!=magnetic)return InteractionResult.FAIL;
        int dx=pos.getX()-first.getX(),dy=pos.getY()-first.getY(),dz=pos.getZ()-first.getZ();
        if((dx==0?0:1)+(dy==0?0:1)+(dz==0?0:1)!=1)return InteractionResult.FAIL;
        Direction.Axis axis=dx!=0?Direction.Axis.X:dy!=0?Direction.Axis.Y:Direction.Axis.Z;
        int delta=dx+dy+dz,length=Math.abs(delta)+1;if(axis==magnetic||length>16||length<2||!player.isCreative()&&stack.getCount()<length)return InteractionResult.FAIL;
        Direction direction=Direction.fromAxisAndDirection(axis,delta>0?Direction.AxisDirection.POSITIVE:Direction.AxisDirection.NEGATIVE);
        for(int i=0;i<length;i++){var target=first.relative(direction,i);if(!level.hasChunkAt(target)||!level.mayInteract(player,target)||!player.mayUseItemAt(target,c.getClickedFace(),stack))return InteractionResult.FAIL;if(i>0&&i<length-1&&!level.getBlockState(target).canBeReplaced())return InteractionResult.FAIL;}
        var next=GeneratorRegistry.WINDING.get().defaultBlockState().setValue(GeneratorElectricalBlock.AXIS,magnetic).setValue(GeneratorElectricalBlock.Winding.SERIES_AXIS,axis).setValue(GeneratorElectricalBlock.Winding.SERIES,true);
        // Validate every cell before changing any. No force-loaded chunks.
        for(int i=0;i<length;i++)server.setBlockAndUpdate(first.relative(direction,i),next);
        if(!player.isCreative())stack.shrink(length);stack.removeTagKey("Connection");return InteractionResult.SUCCESS;
    }
}
