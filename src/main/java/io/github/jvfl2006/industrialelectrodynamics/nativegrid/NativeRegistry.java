package io.github.jvfl2006.industrialelectrodynamics.nativegrid;

import io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.registries.*;
import java.util.EnumMap;
import java.util.Map;

final class NativeRegistry {
    static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(ForgeRegistries.BLOCKS,NativeGridMod.MOD_ID);
    static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,NativeGridMod.MOD_ID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES=DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES,NativeGridMod.MOD_ID);
    static final DeferredRegister<CreativeModeTab> TABS=DeferredRegister.create(Registries.CREATIVE_MODE_TAB,NativeGridMod.MOD_ID);
    static final Map<NativeDeviceBlock.Kind,RegistryObject<NativeDeviceBlock>> DEVICES=new EnumMap<>(NativeDeviceBlock.Kind.class);
    static final Map<NativeDeviceBlock.Kind,RegistryObject<Item>> DEVICE_ITEMS=new EnumMap<>(NativeDeviceBlock.Kind.class);
    static final Map<CableProfile,RegistryObject<Item>> CABLES=new EnumMap<>(CableProfile.class);
    static{
        for(var kind:NativeDeviceBlock.Kind.values()){
            DEVICES.put(kind,BLOCKS.register(kind.id,()->new NativeDeviceBlock(BlockBehaviour.Properties.of().strength(3),kind)));
            DEVICE_ITEMS.put(kind,ITEMS.register(kind.id,()->new BlockItem(DEVICES.get(kind).get(),new Item.Properties())));
        }
        for(var profile:CableProfile.values())
            CABLES.put(profile,ITEMS.register(profile.id,()->new NativeCableItem(new Item.Properties().stacksTo(1),profile)));
    }
    static final RegistryObject<BlockEntityType<NativeDeviceEntity>> DEVICE=BLOCK_ENTITIES.register("native_device",
        ()->BlockEntityType.Builder.of(NativeDeviceEntity::new,DEVICES.values().stream().map(RegistryObject::get).toArray(Block[]::new)).build(null));
    static final RegistryObject<CreativeModeTab> TAB=TABS.register("native_grid",()->CreativeModeTab.builder()
        .title(Component.literal("IED Native Grid - 130 prototype"))
        .icon(()->new ItemStack(DEVICE_ITEMS.get(NativeDeviceBlock.Kind.SOURCE).get()))
        .displayItems((p,out)->{DEVICE_ITEMS.values().forEach(i->out.accept(i.get()));CABLES.values().forEach(i->out.accept(i.get()));}).build());
}
