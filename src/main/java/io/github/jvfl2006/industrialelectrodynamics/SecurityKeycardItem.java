package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

/**
 * Unique player-bound security keycard used in SecurityCardReaderBlock (substitute or 2FA).
 */
public final class SecurityKeycardItem extends Item {
    public static final String ID = "security_keycard";
    static final net.minecraftforge.registries.RegistryObject<Item> ITEM = LabRegistry.ITEMS.register(ID, () -> new SecurityKeycardItem(new Item.Properties()));
    static void init() {}

    private static final String TAG_CARD_UUID = "CardUUID";
    private static final String TAG_SERIAL = "CardSerial";
    private static final String TAG_OWNER_UUID = "OwnerUUID";
    private static final String TAG_OWNER_NAME = "OwnerName";

    public SecurityKeycardItem(Properties props) {
        super(props.stacksTo(1));
    }

    public static void ensureBound(ItemStack stack, Player player) {
        CompoundTag tag = stack.getOrCreateTag();
        if (!tag.hasUUID(TAG_CARD_UUID)) {
            UUID id = UUID.randomUUID();
            tag.putUUID(TAG_CARD_UUID, id);
            tag.putString(TAG_SERIAL, "IED-" + id.toString().substring(0, 8).toUpperCase(Locale.ROOT));
        }
        if (!tag.hasUUID(TAG_OWNER_UUID) && player != null) {
            tag.putUUID(TAG_OWNER_UUID, player.getUUID());
            tag.putString(TAG_OWNER_NAME, player.getGameProfile().getName());
        }
    }

    public static UUID ownerUuid(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.hasUUID(TAG_OWNER_UUID) ? tag.getUUID(TAG_OWNER_UUID) : null;
    }

    public static String ownerName(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null ? tag.getString(TAG_OWNER_NAME) : "";
    }

    public static String serial(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null ? tag.getString(TAG_SERIAL) : "";
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            boolean wasBound = ownerUuid(stack) != null;
            ensureBound(stack, player);
            if (!wasBound) {
                level.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6f, 1.4f);
                player.displayClientMessage(Component.literal(
                    "Cartão vinculado a " + ownerName(stack) + " [" + serial(stack) + "]")
                    .withStyle(ChatFormatting.AQUA), true);
            } else {
                player.displayClientMessage(Component.literal(
                    "Titular: " + ownerName(stack) + " | Serial: " + serial(stack))
                    .withStyle(ChatFormatting.GRAY), true);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tip, TooltipFlag flag) {
        UUID owner = ownerUuid(stack);
        if (owner != null) {
            tip.add(Component.literal("Titular: " + ownerName(stack)).withStyle(ChatFormatting.GREEN));
            tip.add(Component.literal("Serial: " + serial(stack)).withStyle(ChatFormatting.DARK_AQUA));
        } else {
            tip.add(Component.literal("Não vinculado (clique direito no ar ou no leitor)").withStyle(ChatFormatting.YELLOW));
        }
        tip.add(Component.literal("Uso: Leitor de Cartão de Segurança (2FA / Substituto)").withStyle(ChatFormatting.GRAY));
    }
}
