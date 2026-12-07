package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.mechanics.*;
import io.github.jvfl2006.industrialelectrodynamics.compat.CreateMechanicalCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.RegistryObject;
final class MechanicalRegistry {
    private MechanicalRegistry(){}
    private static BlockBehaviour.Properties props(){return BlockBehaviour.Properties.of().strength(4).noOcclusion();}
    private static RegistryObject<MechanicalMachineBlock> part(String id,MechanicalMachineBlock.Kind kind){
        return LabRegistry.BLOCKS.register(id,()->new MechanicalMachineBlock(props(),kind,MechanicalRegistry::machineType));
    }
    static final RegistryObject<MechanicalMachineBlock> SHAFT=part("mechanical_shaft",MechanicalMachineBlock.Kind.SHAFT);
    static final RegistryObject<MechanicalMachineBlock> GEARBOX=part("mechanical_gearbox",MechanicalMachineBlock.Kind.GEARBOX);
    static final RegistryObject<MechanicalMachineBlock> DRIVE=part("mechanical_test_drive",MechanicalMachineBlock.Kind.DRIVE);
    static final RegistryObject<MechanicalMachineBlock> BRAKE=part("mechanical_dynamometer",MechanicalMachineBlock.Kind.BRAKE);
    static final RegistryObject<MechanicalMachineBlock> GOVERNOR=part("mechanical_governor",MechanicalMachineBlock.Kind.GOVERNOR);
    static final RegistryObject<BlockEntityType<MechanicalMachineEntity>> ENTITY=LabRegistry.ENTITIES.register("mechanical_machine",()->BlockEntityType.Builder.of(
        (p,s)->new MechanicalMachineEntity(machineType(),p,s),SHAFT.get(),GEARBOX.get(),DRIVE.get(),BRAKE.get(),GOVERNOR.get()).build(null));
    static final RegistryObject<Block> CREATE_PORT=LabRegistry.BLOCKS.register("create_kinetic_adapter",MechanicalRegistry::portBlock);
    static final RegistryObject<BlockEntityType<BlockEntity>> PORT_ENTITY=LabRegistry.ENTITIES.register("create_kinetic_adapter",()->BlockEntityType.Builder.of(
        MechanicalRegistry::portEntity,CREATE_PORT.get()).build(null));
    static BlockEntityType<MechanicalMachineEntity> machineType(){return ENTITY.get();}
    static BlockEntityType<?> portType(){return PORT_ENTITY.get();}
    @SuppressWarnings("unchecked") private static BlockEntityType<? extends MechanicalMachineEntity> inactiveType(){return (BlockEntityType<? extends MechanicalMachineEntity>)(BlockEntityType<?>)portType();}
    private static Block portBlock(){
        return ModList.get().isLoaded("create")?CreateMechanicalCompat.block(props(),MechanicalRegistry::portType):
            new MechanicalMachineBlock(props(),MechanicalMachineBlock.Kind.DISCONNECTED_PORT,MechanicalRegistry::inactiveType);
    }
    private static BlockEntity portEntity(BlockPos pos,BlockState state){
        return ModList.get().isLoaded("create")?CreateMechanicalCompat.entity(portType(),pos,state):new MechanicalMachineEntity(portType(),pos,state);
    }
    static void register(){
        for(var block:java.util.List.of(SHAFT,GEARBOX,DRIVE,BRAKE,CREATE_PORT,GOVERNOR))
            LabRegistry.ITEMS.register(block.getId().getPath(),()->new BlockItem(block.get(),new Item.Properties()));
    }
}
