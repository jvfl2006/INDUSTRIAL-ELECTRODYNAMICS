package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.minecraft.core.registries.Registries;

public final class LabRegistry {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, IndustrialElectrodynamics.MOD_ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, IndustrialElectrodynamics.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, IndustrialElectrodynamics.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, IndustrialElectrodynamics.MOD_ID);
    public static final RegistryObject<ProgrammableSourceBlock> SOURCE = BLOCKS.register("programmable_source",
            () -> new ProgrammableSourceBlock(BlockBehaviour.Properties.of().strength(2).noOcclusion()));
    public static final RegistryObject<Item> SOURCE_ITEM = ITEMS.register("programmable_source", () -> new BlockItem(SOURCE.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<ProgrammableSourceEntity>> SOURCE_ENTITY = ENTITIES.register("programmable_source",
            () -> BlockEntityType.Builder.of(ProgrammableSourceEntity::new, SOURCE.get()).build(null));
    public static final java.util.Map<LabKind, RegistryObject<LabDeviceBlock>> DEVICES = new java.util.EnumMap<>(LabKind.class);
    public static final java.util.Map<LabKind, RegistryObject<Item>> DEVICE_ITEMS = new java.util.EnumMap<>(LabKind.class);
    static {
        for (LabKind kind : LabKind.values()) {
            DEVICES.put(kind, BLOCKS.register(kind.id, () -> new LabDeviceBlock(BlockBehaviour.Properties.of().strength(2).noOcclusion(), kind)));
            DEVICE_ITEMS.put(kind, ITEMS.register(kind.id, () -> new BlockItem(DEVICES.get(kind).get(), new Item.Properties())));
        }
    }
    public static final RegistryObject<BlockEntityType<LabDeviceEntity>> DEVICE_ENTITY = ENTITIES.register("laboratory_device",
            () -> BlockEntityType.Builder.of(LabDeviceEntity::new, DEVICES.values().stream().map(RegistryObject::get).toArray(Block[]::new)).build(null));
    public static final RegistryObject<TransformerBlock> TRANSFORMER = BLOCKS.register("transformer_compact",
            () -> new TransformerBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion(), false));
    public static final RegistryObject<TransformerBlock> CONTROLLER = BLOCKS.register("transformer_controller",
            () -> new TransformerBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion(), true));
    public static final RegistryObject<BlockEntityType<TransformerEntity>> TRANSFORMER_ENTITY = ENTITIES.register("transformer",
            () -> BlockEntityType.Builder.of(TransformerEntity::new, TRANSFORMER.get(), CONTROLLER.get()).build(null));
    public static final java.util.Map<String,RegistryObject<Block>> PARTS = new java.util.LinkedHashMap<>();
    public static final java.util.Map<String,RegistryObject<Item>> INDUSTRIAL_ITEMS = new java.util.LinkedHashMap<>();
    static {
        INDUSTRIAL_ITEMS.put("transformer_compact", ITEMS.register("transformer_compact", () -> new BlockItem(TRANSFORMER.get(),new Item.Properties())));
        INDUSTRIAL_ITEMS.put("transformer_controller", ITEMS.register("transformer_controller", () -> new BlockItem(CONTROLLER.get(),new Item.Properties())));
        for(String id : new String[]{"module_core_straight","module_winding","module_secondary_winding","module_tank_panel","module_radiator","module_bushing","module_base","module_stator","module_rotor","module_bearing","module_busbar","module_frame"}) {
            PARTS.put(id,BLOCKS.register(id,()->id.equals("module_core_straight")?new MagneticCoreBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion()):new IndustrialPartBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion(),id)));
            INDUSTRIAL_ITEMS.put(id,ITEMS.register(id,()->new BlockItem(PARTS.get(id).get(),new Item.Properties())));
        }
    }
    public static final RegistryObject<CreativeModeTab> LAB_TAB = TABS.register("laboratory", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.industrialelectrodynamics.laboratory"))
            .icon(() -> new ItemStack(SOURCE_ITEM.get()))
            .displayItems((params, out) -> { out.accept(SOURCE_ITEM.get()); DEVICE_ITEMS.values().forEach(i -> out.accept(i.get())); INDUSTRIAL_ITEMS.values().forEach(i -> out.accept(i.get())); }).build());
    private LabRegistry() {}
}
