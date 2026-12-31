package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Per-block manual security & dual-PIN state for IndustrialKeypads.
 * Only blocks manually added to a keypad's target set are affected;
 * all other panels and machines remain completely independent.
 */
public final class KeypadSecurity extends SavedData {
    public static final int ROLE_SEQUENCER = 0;
    public static final int ROLE_EDIT_LOCK = 1;
    public static final int ROLE_UNSAFE_TEST = 2;

    private static final String DATA_NAME = "ied_keypad_security_v1";

    public static final int MODE_SUBSTITUTE = 0;
    public static final int MODE_COMPLEMENT_2FA = 1;

    public static final class Entry {
        public int role = ROLE_SEQUENCER;
        public boolean unlocked = false;
        public boolean isCardReader = false;
        public int mode = MODE_SUBSTITUTE;
        public BlockPos partnerPos;
        public BlockPos masterPos;
        public final LinkedHashSet<BlockPos> targets = new LinkedHashSet<>();
    }

    public record EditCheck(boolean allowed, String reason) {}

    private final Map<BlockPos, Entry> keypads = new LinkedHashMap<>();

    public static KeypadSecurity get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(KeypadSecurity::load, KeypadSecurity::new, DATA_NAME);
    }

    public static KeypadSecurity load(CompoundTag tag) {
        var data = new KeypadSecurity();
        ListTag list = tag.getList("Keypads", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag eTag = list.getCompound(i);
            BlockPos pos = BlockPos.of(eTag.getLong("Pos"));
            Entry e = new Entry();
            e.role = eTag.getInt("Role");
            e.unlocked = eTag.getBoolean("Unlocked");
            e.isCardReader = eTag.getBoolean("CardReader");
            e.mode = eTag.getInt("Mode");
            if (eTag.contains("Partner")) e.partnerPos = BlockPos.of(eTag.getLong("Partner"));
            if (eTag.contains("Master")) e.masterPos = BlockPos.of(eTag.getLong("Master"));
            long[] arr = eTag.getLongArray("Targets");
            for (long l : arr) e.targets.add(BlockPos.of(l));
            data.keypads.put(pos, e);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (var kv : keypads.entrySet()) {
            CompoundTag eTag = new CompoundTag();
            eTag.putLong("Pos", kv.getKey().asLong());
            Entry e = kv.getValue();
            eTag.putInt("Role", e.role);
            eTag.putBoolean("Unlocked", e.unlocked);
            eTag.putBoolean("CardReader", e.isCardReader);
            eTag.putInt("Mode", e.mode);
            if (e.partnerPos != null) eTag.putLong("Partner", e.partnerPos.asLong());
            if (e.masterPos != null) eTag.putLong("Master", e.masterPos.asLong());
            long[] arr = new long[e.targets.size()];
            int idx = 0;
            for (BlockPos p : e.targets) arr[idx++] = p.asLong();
            eTag.putLongArray("Targets", arr);
            list.add(eTag);
        }
        tag.put("Keypads", list);
        return tag;
    }

    public Entry entry(BlockPos keypadPos) {
        return keypads.get(keypadPos);
    }

    public Entry getOrCreate(BlockPos keypadPos) {
        return keypads.computeIfAbsent(keypadPos.immutable(), k -> {
            setDirty();
            return new Entry();
        });
    }

    public void removeKeypad(BlockPos keypadPos) {
        if (keypads.remove(keypadPos) != null) {
            for (Entry e : keypads.values()) {
                if (keypadPos.equals(e.partnerPos)) e.partnerPos = null;
            }
            setDirty();
        }
    }

    public void setRole(BlockPos keypadPos, int role) {
        Entry e = getOrCreate(keypadPos);
        if (e.role != role) {
            e.role = Math.max(0, Math.min(2, role));
            e.unlocked = false;
            setDirty();
        }
    }

    public boolean toggleUnlocked(BlockPos keypadPos) {
        Entry e = getOrCreate(keypadPos);
        e.unlocked = !e.unlocked;
        // Locking EDIT_LOCK also locks its linked UNSAFE_TEST partner for safety
        if (!e.unlocked && e.role == ROLE_EDIT_LOCK && e.partnerPos != null) {
            Entry partner = keypads.get(e.partnerPos);
            if (partner != null && partner.role == ROLE_UNSAFE_TEST) {
                partner.unlocked = false;
            }
        }
        setDirty();
        return e.unlocked;
    }

    public void setLocked(BlockPos keypadPos) {
        Entry e = keypads.get(keypadPos);
        if (e != null && e.unlocked) {
            e.unlocked = false;
            if (e.role == ROLE_EDIT_LOCK && e.partnerPos != null) {
                Entry partner = keypads.get(e.partnerPos);
                if (partner != null && partner.role == ROLE_UNSAFE_TEST) {
                    partner.unlocked = false;
                }
            }
            setDirty();
        }
    }

    public boolean toggleTarget(BlockPos keypadPos, BlockPos targetPos) {
        Entry e = getOrCreate(keypadPos);
        BlockPos imm = targetPos.immutable();
        boolean added;
        if (e.targets.contains(imm)) {
            e.targets.remove(imm);
            added = false;
        } else {
            e.targets.add(imm);
            added = true;
        }
        setDirty();
        return added;
    }

    public void removeTarget(BlockPos keypadPos, BlockPos targetPos) {
        Entry e = keypads.get(keypadPos);
        if (e != null && e.targets.remove(targetPos)) {
            setDirty();
        }
    }

    public void clearTargets(BlockPos keypadPos) {
        Entry e = keypads.get(keypadPos);
        if (e != null && !e.targets.isEmpty()) {
            e.targets.clear();
            setDirty();
        }
    }

    public void linkPartners(BlockPos a, BlockPos b) {
        if (a.equals(b)) return;
        Entry ea = getOrCreate(a);
        Entry eb = getOrCreate(b);
        ea.partnerPos = b.immutable();
        eb.partnerPos = a.immutable();
        setDirty();
    }

    public void setMaster(BlockPos keypadPos, BlockPos masterPos) {
        Entry e = getOrCreate(keypadPos);
        e.masterPos = masterPos == null ? null : masterPos.immutable();
        setDirty();
    }

    public void setCardState(BlockPos pos, boolean inserted, int role, int mode) {
        Entry e = getOrCreate(pos);
        e.isCardReader = true;
        e.unlocked = inserted;
        e.role = Math.max(0, Math.min(2, role));
        e.mode = mode == MODE_COMPLEMENT_2FA ? MODE_COMPLEMENT_2FA : MODE_SUBSTITUTE;
        setDirty();
    }

    public boolean isEntrySatisfied(Entry e) {
        if (e == null || !e.unlocked) return false;
        if (e.isCardReader) {
            if (e.mode == MODE_COMPLEMENT_2FA) {
                Entry partner = e.partnerPos == null ? null : keypads.get(e.partnerPos);
                return partner != null && partner.unlocked;
            }
            return true;
        }
        if (e.partnerPos != null) {
            Entry partner = keypads.get(e.partnerPos);
            if (partner != null && partner.isCardReader && partner.mode == MODE_COMPLEMENT_2FA) {
                return partner.unlocked;
            }
        }
        return true;
    }

    public static EditCheck canEdit(ServerLevel level, BlockPos targetPos) {
        if (level == null || targetPos == null) return new EditCheck(true, "");
        KeypadSecurity sec = get(level);
        for (var kv : sec.keypads.entrySet()) {
            Entry e = kv.getValue();
            if (e.role == ROLE_EDIT_LOCK && e.targets.contains(targetPos) && !sec.isEntrySatisfied(e)) {
                if (e.isCardReader) {
                    String msg = e.mode == MODE_COMPLEMENT_2FA
                        ? "2FA BLOQUEADO: Insira o Cartão + PIN no Keypad (" + kv.getKey().toShortString() + ")"
                        : "EDIÇÃO BLOQUEADA: Insira o Cartão de Segurança (" + kv.getKey().toShortString() + ")";
                    return new EditCheck(false, msg);
                }
                return new EditCheck(false, "EDIÇÃO BLOQUEADA: Digite o PIN no Keypad (" + kv.getKey().toShortString() + ")");
            }
        }
        return new EditCheck(true, "");
    }

    public static boolean isUnsafeTestActive(ServerLevel level, BlockPos targetPos, BlockPos masterPos) {
        if (level == null) return false;
        KeypadSecurity sec = get(level);
        for (var kv : sec.keypads.entrySet()) {
            Entry e = kv.getValue();
            if (e.role != ROLE_UNSAFE_TEST || !sec.isEntrySatisfied(e)) continue;
            if (targetPos != null && e.targets.contains(targetPos)) return true;
            if (masterPos != null && masterPos.equals(e.masterPos)) return true;
            if (targetPos != null && e.partnerPos != null) {
                Entry partner = sec.keypads.get(e.partnerPos);
                if (partner != null && partner.targets.contains(targetPos)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static String roleName(int role) {
        return switch (role) {
            case ROLE_EDIT_LOCK -> "TRAVA DE EDIÇÃO";
            case ROLE_UNSAFE_TEST -> "MODO NÃO SEGURO (TESTE)";
            default -> "SEQUENCER / CMD";
        };
    }

    @net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = IndustrialElectrodynamics.MOD_ID)
    public static final class Events {
        @net.minecraftforge.eventbus.api.SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGH)
        public static void onRightClickBlock(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) {
            if (e.getLevel().isClientSide || !(e.getEntity() instanceof net.minecraft.server.level.ServerPlayer sp)) return;
            var stack = e.getItemStack();
            if (!(stack.getItem() instanceof ReactorMasterKeyItem)) return;
            BlockPos keypadPos = ReactorMasterKeyItem.selectedKeypad(stack);
            if (keypadPos == null) return;
            BlockPos targetPos = e.getPos();
            var state = e.getLevel().getBlockState(targetPos);
            if (state.is(IndustrialKeypad.BLOCK.get()) || state.is(SecurityCardReaderBlock.BLOCK.get())) return;
            ServerLevel sl = sp.serverLevel();
            if (!sl.hasChunkAt(keypadPos) || (!(sl.getBlockEntity(keypadPos) instanceof IndustrialKeypad.Tile)
                    && !(sl.getBlockEntity(keypadPos) instanceof SecurityCardReaderBlock.Tile))) {
                ReactorMasterKeyItem.setSelectedKeypad(stack, null);
                sp.displayClientMessage(net.minecraft.network.chat.Component.literal("Dispositivo de segurança selecionado não existe mais; seleção limpa."), true);
                return;
            }
            KeypadSecurity sec = get(sl);
            if (sp.isShiftKeyDown() && state.is(StartupSequencer.MASTER_BLOCK.get())) {
                sec.setMaster(keypadPos, targetPos);
                sp.displayClientMessage(net.minecraft.network.chat.Component.literal("Dispositivo vinculado ao Console Mestre: " + targetPos.toShortString()), true);
            } else {
                boolean added = sec.toggleTarget(keypadPos, targetPos);
                int count = sec.getOrCreate(keypadPos).targets.size();
                String name = state.getBlock().getName().getString();
                sp.displayClientMessage(net.minecraft.network.chat.Component.literal(
                    (added ? "+ ADICIONADO (" : "- REMOVIDO (") + count + "): " + name + " @ " + targetPos.toShortString()), true);
            }
            sl.playSound(null, targetPos, net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP,
                net.minecraft.sounds.SoundSource.BLOCKS, 0.45f, 1.3f);
            e.setCanceled(true);
            e.setCancellationResult(net.minecraft.world.InteractionResult.CONSUME);
        }
    }
}
