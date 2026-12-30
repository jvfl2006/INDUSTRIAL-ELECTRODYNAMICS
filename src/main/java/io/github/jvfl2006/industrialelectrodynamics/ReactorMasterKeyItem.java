package io.github.jvfl2006.industrialelectrodynamics;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.RegistryObject;

/** Unique physical Master Authorization Key required to unlock/release a bound Startup Sequencer Console. */
public final class ReactorMasterKeyItem extends Item {
    public static final String ID = "reactor_master_key";
    static final RegistryObject<ReactorMasterKeyItem> ITEM = LabRegistry.ITEMS.register(ID, ReactorMasterKeyItem::new);

    private ReactorMasterKeyItem() {
        super(new Item.Properties().stacksTo(1));
    }

    public static String ensureBoundSerial(ItemStack stack, Player player) {
        if (stack.isEmpty() || !(stack.getItem() instanceof ReactorMasterKeyItem)) return "";
        CompoundTag tag = stack.getOrCreateTag();
        if (!tag.hasUUID("KeyUUID")) {
            UUID id = UUID.randomUUID();
            tag.putUUID("KeyUUID", id);
            String serial = "IED-KEY-" + id.toString().substring(0, 4).toUpperCase(Locale.ROOT);
            tag.putString("KeySerial", serial);
            if (player != null) {
                tag.putString("OwnerName", player.getGameProfile().getName());
            }
        }
        return tag.getString("KeySerial");
    }

    public static UUID keyId(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof ReactorMasterKeyItem) || !stack.hasTag()) return null;
        CompoundTag tag = stack.getTag();
        return tag != null && tag.hasUUID("KeyUUID") ? tag.getUUID("KeyUUID") : null;
    }

    public static String keySerial(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof ReactorMasterKeyItem) || !stack.hasTag()) return "";
        CompoundTag tag = stack.getTag();
        return tag != null ? tag.getString("KeySerial") : "";
    }

    public static net.minecraft.core.BlockPos selectedKeypad(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof ReactorMasterKeyItem) || !stack.hasTag()) return null;
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains("SelectedKeypad") ? net.minecraft.core.BlockPos.of(tag.getLong("SelectedKeypad")) : null;
    }

    public static void setSelectedKeypad(ItemStack stack, net.minecraft.core.BlockPos pos) {
        if (stack.isEmpty() || !(stack.getItem() instanceof ReactorMasterKeyItem)) return;
        CompoundTag tag = stack.getOrCreateTag();
        if (pos == null) tag.remove("SelectedKeypad");
        else tag.putLong("SelectedKeypad", pos.asLong());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            if (player.isShiftKeyDown() && selectedKeypad(stack) != null) {
                setSelectedKeypad(stack, null);
                player.displayClientMessage(Component.literal("Seleção de teclado limpa (Modo Chave Mestra normal)").withStyle(ChatFormatting.YELLOW), true);
            } else {
                String serial = ensureBoundSerial(stack, player);
                player.displayClientMessage(Component.literal("Chave Mestre: " + serial).withStyle(ChatFormatting.GOLD), true);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        String serial = keySerial(stack);
        if (serial.isEmpty()) {
            tooltip.add(Component.literal("Não inicializada (clique para gravar serial único)").withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(Component.literal("Serial: " + serial).withStyle(ChatFormatting.GOLD));
            String owner = stack.getTag() != null ? stack.getTag().getString("OwnerName") : "";
            if (!owner.isEmpty()) {
                tooltip.add(Component.literal("Operador: " + owner).withStyle(ChatFormatting.AQUA));
            }
        }
        var kp = selectedKeypad(stack);
        if (kp != null) {
            tooltip.add(Component.literal("Selecionando blocos p/ Keypad: " + kp.toShortString()).withStyle(ChatFormatting.GREEN));
            tooltip.add(Component.literal("Shift+Clique no ar para limpar").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return keyId(stack) != null;
    }
}
