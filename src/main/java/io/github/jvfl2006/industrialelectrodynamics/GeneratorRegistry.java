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
    static final RegistryObject<GeneratorClutchBlock> HEAVY_CLUTCH=LabRegistry.BLOCKS.register("generator_heavy_clutch",()->new GeneratorClutchBlock(props(),GeneratorRegistry::clutchType,true));
    static final RegistryObject<InductionRotorBlock> ROTOR=LabRegistry.BLOCKS.register("generator_induction_rotor",()->new InductionRotorBlock(props(),GeneratorRegistry::rotorType));
    static final RegistryObject<LargeInductionRotorBlock> LARGE_ROTOR=LabRegistry.BLOCKS.register("generator_large_induction_rotor",()->new LargeInductionRotorBlock(props(),GeneratorRegistry::rotorType));
    static final RegistryObject<GeneratorHousing> HOUSING=LabRegistry.BLOCKS.register("generator_housing",()->new GeneratorHousing(props(),GeneratorRegistry::vertical,GeneratorRegistry::housingType));
    static final RegistryObject<VerticalGeneratorHousing> VERTICAL_HOUSING=LabRegistry.BLOCKS.register("vertical_generator_housing",()->new VerticalGeneratorHousing(props(),HOUSING::get,GeneratorRegistry::housingType));
    static final RegistryObject<BlockEntityType<GeneratorClutchBlockEntity>> CLUTCH_ENTITY=LabRegistry.ENTITIES.register("generator_clutch",()->BlockEntityType.Builder.of((p,s)->new GeneratorClutchBlockEntity(clutchType(),p,s),CLUTCH.get(),HEAVY_CLUTCH.get()).build(null));
    static final RegistryObject<BlockEntityType<InductionRotorBlockEntity>> ROTOR_ENTITY=LabRegistry.ENTITIES.register("generator_induction_rotor",()->BlockEntityType.Builder.of((p,s)->new InductionRotorBlockEntity(rotorType(),p,s),ROTOR.get(),LARGE_ROTOR.get()).build(null));
    static final RegistryObject<GeneratorElectricalBlock.Commutator> COMMUTATOR=LabRegistry.BLOCKS.register("generator_commutator",()->new GeneratorElectricalBlock.Commutator(props(),false));
    static final RegistryObject<GeneratorElectricalBlock.Commutator> VERTICAL_COMMUTATOR=LabRegistry.BLOCKS.register("generator_vertical_commutator",()->new GeneratorElectricalBlock.Commutator(props(),true));
    static final RegistryObject<GeneratorElectricalBlock.AcPickup> AC_SINGLE=LabRegistry.BLOCKS.register("generator_ac_pickup_single",()->new GeneratorElectricalBlock.AcPickup(props(),EmbeddedGeneratorDevices.AC_SINGLE));
    static final RegistryObject<GeneratorElectricalBlock.AcPickup> AC_STAR=LabRegistry.BLOCKS.register("generator_ac_pickup_star",()->new GeneratorElectricalBlock.AcPickup(props(),EmbeddedGeneratorDevices.AC_STAR));
    static final RegistryObject<GeneratorElectricalBlock.AcPickup> AC_STAR_INDUSTRIAL=LabRegistry.BLOCKS.register("generator_ac_pickup_star_industrial",()->new GeneratorElectricalBlock.AcPickup(props(),EmbeddedGeneratorDevices.AC_STAR,true));
    static final RegistryObject<GeneratorElectricalBlock.IndustrialTerminal> INDUSTRIAL_A=LabRegistry.BLOCKS.register("generator_industrial_outlet_a",()->new GeneratorElectricalBlock.IndustrialTerminal(props(),0));
    static final RegistryObject<GeneratorElectricalBlock.IndustrialTerminal> INDUSTRIAL_B=LabRegistry.BLOCKS.register("generator_industrial_outlet_b",()->new GeneratorElectricalBlock.IndustrialTerminal(props(),1));
    static final RegistryObject<GeneratorElectricalBlock.IndustrialTerminal> INDUSTRIAL_C=LabRegistry.BLOCKS.register("generator_industrial_outlet_c",()->new GeneratorElectricalBlock.IndustrialTerminal(props(),2));
    static final RegistryObject<GeneratorElectricalBlock.IndustrialTerminal> INDUSTRIAL_N=LabRegistry.BLOCKS.register("generator_industrial_outlet_n",()->new GeneratorElectricalBlock.IndustrialTerminal(props(),3));
    static final RegistryObject<Block> INDUSTRIAL_BASE=LabRegistry.BLOCKS.register("generator_industrial_cabinet_base",()->new Block(props()));
    static final RegistryObject<GeneratorElectricalBlock.AcPickup> AC_DELTA=LabRegistry.BLOCKS.register("generator_ac_pickup_delta",()->new GeneratorElectricalBlock.AcPickup(props(),EmbeddedGeneratorDevices.AC_DELTA));
    static final RegistryObject<GeneratorElectricalBlock> WINDING=LabRegistry.BLOCKS.register("generator_winding",()->new GeneratorElectricalBlock.Winding(props()));
    static final RegistryObject<GeneratorElectricalBlock> RHEOSTAT=LabRegistry.BLOCKS.register("generator_rheostat",()->new GeneratorElectricalBlock(props(),EmbeddedGeneratorDevices.RHEOSTAT,false));
    static final RegistryObject<GeneratorElectricalBlock> CARBON=LabRegistry.BLOCKS.register("generator_carbon_pile_coil",()->new GeneratorElectricalBlock(props(),EmbeddedGeneratorDevices.CARBON,false));
    static final RegistryObject<GeneratorElectricalBlock> CONNECTOR=LabRegistry.BLOCKS.register("generator_device_connector",()->new GeneratorElectricalBlock.Connector(props()));
    static final RegistryObject<Block> CARBON_STACK=LabRegistry.BLOCKS.register("generator_carbon_pile",()->new CarbonStackBlock(props()));
    static final RegistryObject<BlockEntityType<GeneratorElectricalEntity>> ELECTRIC_ENTITY=LabRegistry.ENTITIES.register("generator_electrical",()->BlockEntityType.Builder.of(GeneratorElectricalEntity::new,COMMUTATOR.get(),VERTICAL_COMMUTATOR.get(),AC_SINGLE.get(),AC_STAR.get(),AC_DELTA.get(),AC_STAR_INDUSTRIAL.get(),INDUSTRIAL_A.get(),INDUSTRIAL_B.get(),INDUSTRIAL_C.get(),INDUSTRIAL_N.get(),WINDING.get(),RHEOSTAT.get(),CARBON.get(),CONNECTOR.get()).build(null));
    static final RegistryObject<BlockEntityType<GeneratorHousingEntity>> HOUSING_ENTITY=LabRegistry.ENTITIES.register("generator_housing",()->BlockEntityType.Builder.of(GeneratorHousingEntity::new,HOUSING.get(),VERTICAL_HOUSING.get()).build(null));
    private static BlockEntityType<GeneratorHousingEntity> housingType(){return HOUSING_ENTITY.get();}
    static void initGeometry(){for(var block:java.util.List.of(COMMUTATOR.get(),VERTICAL_COMMUTATOR.get(),AC_SINGLE.get(),AC_STAR.get(),AC_DELTA.get(),AC_STAR_INDUSTRIAL.get(),INDUSTRIAL_A.get(),INDUSTRIAL_B.get(),INDUSTRIAL_C.get(),INDUSTRIAL_N.get(),WINDING.get(),RHEOSTAT.get(),CARBON.get(),CONNECTOR.get()))block.initGeometry();}
    private static BlockEntityType<GeneratorClutchBlockEntity> clutchType(){return CLUTCH_ENTITY.get();}
    private static BlockEntityType<InductionRotorBlockEntity> rotorType(){return ROTOR_ENTITY.get();}
    private static Block vertical(){return VERTICAL_HOUSING.get();}
    private static void item(String id,RegistryObject<? extends Block> block){LabRegistry.ITEMS.register(id,()->new BlockItem(block.get(),new Item.Properties()));}
    private static void outletItem(String id,RegistryObject<? extends Block> block,int port){LabRegistry.ITEMS.register(id,()->new IndustrialCollectorOutletItem(block.get(),new Item.Properties(),port));}
    static void register(){
        item("generator_clutch",CLUTCH);item("generator_heavy_clutch",HEAVY_CLUTCH);item("generator_induction_rotor",ROTOR);item("generator_large_induction_rotor",LARGE_ROTOR);
        item("generator_housing",HOUSING);item("vertical_generator_housing",VERTICAL_HOUSING);
        item("generator_ac_pickup_single",AC_SINGLE);item("generator_ac_pickup_star",AC_STAR);item("generator_ac_pickup_delta",AC_DELTA);
        item("generator_ac_pickup_star_industrial",AC_STAR_INDUSTRIAL);
        outletItem("generator_industrial_outlet_a",INDUSTRIAL_A,0);outletItem("generator_industrial_outlet_b",INDUSTRIAL_B,1);
        outletItem("generator_industrial_outlet_c",INDUSTRIAL_C,2);outletItem("generator_industrial_outlet_n",INDUSTRIAL_N,3);
        item("generator_industrial_cabinet_base",INDUSTRIAL_BASE);
        item("generator_commutator",COMMUTATOR);item("generator_vertical_commutator",VERTICAL_COMMUTATOR);item("generator_winding",WINDING);item("generator_rheostat",RHEOSTAT);item("generator_carbon_pile_coil",CARBON);item("generator_carbon_pile",CARBON_STACK);LabRegistry.ITEMS.register("generator_device_connector",()->new BlockItem(CONNECTOR.get(),new Item.Properties()){
            @Override public void appendHoverText(net.minecraft.world.item.ItemStack stack,net.minecraft.world.level.Level level,java.util.List<net.minecraft.network.chat.Component> tooltip,net.minecraft.world.item.TooltipFlag flag){super.appendHoverText(stack,level,tooltip,flag);tooltip.add(net.minecraft.network.chat.Component.translatable("ied.generator.connector.hint").withStyle(net.minecraft.ChatFormatting.GRAY));}
        });LabRegistry.ITEMS.register("generator_copper_coil",()->new GeneratorCoilItem(new Item.Properties()));
    }
}
