package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.clutch.*;
import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.housing.*;
import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.inductionrotor.*;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.registries.RegistryObject;

/** Experimental mechanical components only; no electrical source admitted here. */
final class GeneratorRegistry {
    private GeneratorRegistry(){}
    private static BlockBehaviour.Properties props(){return BlockBehaviour.Properties.of().strength(3).noOcclusion();}
    static final RegistryObject<GeneratorClutchBlock> CLUTCH=LabRegistry.BLOCKS.register("generator_clutch",()->new GeneratorClutchBlock(props(),GeneratorRegistry::clutchType));
    static final RegistryObject<InductionRotorBlock> ROTOR=LabRegistry.BLOCKS.register("generator_induction_rotor",()->new InductionRotorBlock(props(),GeneratorRegistry::rotorType));
    static final RegistryObject<LargeInductionRotorBlock> LARGE_ROTOR=LabRegistry.BLOCKS.register("generator_large_induction_rotor",()->new LargeInductionRotorBlock(props(),GeneratorRegistry::rotorType));
    static final RegistryObject<GeneratorHousing> HOUSING=LabRegistry.BLOCKS.register("generator_housing",()->new GeneratorHousing(props(),GeneratorRegistry::vertical));
    static final RegistryObject<VerticalGeneratorHousing> VERTICAL_HOUSING=LabRegistry.BLOCKS.register("vertical_generator_housing",()->new VerticalGeneratorHousing(props(),HOUSING::get));
    static final RegistryObject<BlockEntityType<GeneratorClutchBlockEntity>> CLUTCH_ENTITY=LabRegistry.ENTITIES.register("generator_clutch",()->BlockEntityType.Builder.of((p,s)->new GeneratorClutchBlockEntity(clutchType(),p,s),CLUTCH.get()).build(null));
    static final RegistryObject<BlockEntityType<InductionRotorBlockEntity>> ROTOR_ENTITY=LabRegistry.ENTITIES.register("generator_induction_rotor",()->BlockEntityType.Builder.of((p,s)->new InductionRotorBlockEntity(rotorType(),p,s),ROTOR.get(),LARGE_ROTOR.get()).build(null));
    private static BlockEntityType<GeneratorClutchBlockEntity> clutchType(){return CLUTCH_ENTITY.get();}
    private static BlockEntityType<InductionRotorBlockEntity> rotorType(){return ROTOR_ENTITY.get();}
    private static Block vertical(){return VERTICAL_HOUSING.get();}
    private static void item(String id,RegistryObject<? extends Block> block){LabRegistry.ITEMS.register(id,()->new BlockItem(block.get(),new Item.Properties()));}
    static void register(){
        item("generator_clutch",CLUTCH);item("generator_induction_rotor",ROTOR);item("generator_large_induction_rotor",LARGE_ROTOR);
        item("generator_housing",HOUSING);item("vertical_generator_housing",VERTICAL_HOUSING);
    }
}
