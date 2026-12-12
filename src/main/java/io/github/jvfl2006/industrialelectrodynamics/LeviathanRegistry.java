package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.registries.RegistryObject;
final class LeviathanRegistry {
 private static final Map<LeviathanBlueprint.Part,RegistryObject<LeviathanPartBlock>> PARTS=new EnumMap<>(LeviathanBlueprint.Part.class);
 static final RegistryObject<BlockEntityType<LeviathanPartEntity>> ENTITY=LabRegistry.ENTITIES.register("leviathan_part",()->BlockEntityType.Builder.of((pos,state)->new LeviathanPartEntity(entityType(),pos,state),PARTS.values().stream().map(RegistryObject::get).toArray(Block[]::new)).build(null));
 private static BlockEntityType<LeviathanPartEntity> entityType(){return ENTITY.get();}
 static void register(){
  for(var role:LeviathanBlueprint.Part.values()){
   String id="leviathan_"+role.name().toLowerCase(Locale.ROOT);
   var block=LabRegistry.BLOCKS.register(id,()->new LeviathanPartBlock(BlockBehaviour.Properties.of().strength(5),role,LeviathanRegistry::entityType));
   PARTS.put(role,block);LabRegistry.ITEMS.register(id,()->new BlockItem(block.get(),new Item.Properties()));
  }
 }
}
