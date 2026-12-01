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
    public static final RegistryObject<CreativeModeTab> LAB_TAB = TABS.register("laboratory", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.industrialelectrodynamics.laboratory"))
            .icon(() -> new ItemStack(SOURCE_ITEM.get()))
            .displayItems((params, out) -> { out.accept(SOURCE_ITEM.get()); DEVICE_ITEMS.values().forEach(i -> out.accept(i.get())); }).build());
    private LabRegistry() {}
}
