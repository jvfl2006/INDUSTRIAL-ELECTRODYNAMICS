package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.ics.IcsRorControl;
import io.github.jvfl2006.industrialelectrodynamics.ics.UniversalLinkChannels;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.RegistryObject;

/** 3D multiblock (1x1 / 1x2 / 1x3) Industrial Numeric Keypad for PIN authorization & quick ROR command codes. */
public final class IndustrialKeypad extends Block implements EntityBlock {
    public static final String ID = "industrial_keypad";

    static final RegistryObject<IndustrialKeypad> BLOCK = LabRegistry.BLOCKS.register(ID, IndustrialKeypad::new);
    static final RegistryObject<Item> ITEM = LabRegistry.ITEMS.register(ID, () -> new BlockItem(BLOCK.get(), new Item.Properties()));
    static final RegistryObject<BlockEntityType<Tile>> TYPE = LabRegistry.ENTITIES.register(ID,
        () -> BlockEntityType.Builder.of(Tile::new, BLOCK.get()).build(null));

    private static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(IndustrialElectrodynamics.MOD_ID, "industrial_keypad"), () -> "1", "1"::equals, "1"::equals);

    record TargetInfo(BlockPos pos, String name) {}

    record OpenScreen(BlockPos pos, String pin, boolean pinRequired, String cmdCode, String device, String action,
                      int role, boolean unlocked, BlockPos partnerPos, BlockPos masterPos,
                      List<TargetInfo> targets, List<String> devices, List<String> actions) {
        static OpenScreen read(FriendlyByteBuf b) {
            BlockPos p = b.readBlockPos();
            String pin = b.readUtf(12); boolean req = b.readBoolean();
            String code = b.readUtf(12), dev = b.readUtf(32), act = b.readUtf(64);
            int role = b.readVarInt();
            boolean unlocked = b.readBoolean();
            BlockPos partner = b.readBoolean() ? b.readBlockPos() : null;
            BlockPos master = b.readBoolean() ? b.readBlockPos() : null;
            int tc = Math.min(256, b.readVarInt()); var ts = new ArrayList<TargetInfo>(tc);
            for (int i = 0; i < tc; i++) ts.add(new TargetInfo(b.readBlockPos(), b.readUtf(48)));
            int dc = Math.min(128, b.readVarInt()); var ds = new ArrayList<String>(dc);
            for (int i = 0; i < dc; i++) ds.add(b.readUtf(32));
            int ac = Math.min(128, b.readVarInt()); var as = new ArrayList<String>(ac);
            for (int i = 0; i < ac; i++) as.add(b.readUtf(64));
            return new OpenScreen(p, pin, req, code, dev, act, role, unlocked, partner, master, List.copyOf(ts), List.copyOf(ds), List.copyOf(as));
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(pos); b.writeUtf(pin, 12); b.writeBoolean(pinRequired);
            b.writeUtf(cmdCode, 12); b.writeUtf(device, 32); b.writeUtf(action, 64);
            b.writeVarInt(role); b.writeBoolean(unlocked);
            b.writeBoolean(partnerPos != null); if (partnerPos != null) b.writeBlockPos(partnerPos);
            b.writeBoolean(masterPos != null); if (masterPos != null) b.writeBlockPos(masterPos);
            int tc = Math.min(256, targets.size()); b.writeVarInt(tc);
            for (int i = 0; i < tc; i++) { b.writeBlockPos(targets.get(i).pos()); b.writeUtf(targets.get(i).name(), 48); }
            int dc = Math.min(128, devices.size()); b.writeVarInt(dc);
            for (int i = 0; i < dc; i++) b.writeUtf(devices.get(i), 32);
            int ac = Math.min(128, actions.size()); b.writeVarInt(ac);
            for (int i = 0; i < ac; i++) b.writeUtf(actions.get(i), 64);
        }
    }

    record QueryDevice(BlockPos pos, String device) {
        QueryDevice(FriendlyByteBuf b) { this(b.readBlockPos(), b.readUtf(32)); }
        void put(FriendlyByteBuf b) { b.writeBlockPos(pos); b.writeUtf(device, 32); }
    }

    record SaveConfig(BlockPos pos, String pin, boolean pinRequired, String cmdCode, String device, String action, int role) {
        SaveConfig(FriendlyByteBuf b) {
            this(b.readBlockPos(), b.readUtf(12), b.readBoolean(), b.readUtf(12), b.readUtf(32), b.readUtf(64), b.readVarInt());
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(pos); b.writeUtf(pin, 12); b.writeBoolean(pinRequired);
            b.writeUtf(cmdCode, 12); b.writeUtf(device, 32); b.writeUtf(action, 64);
            b.writeVarInt(role);
        }
    }

    record TargetOp(BlockPos pos, int mode, BlockPos targetPos) {
        static final int REMOVE = 0, CLEAR = 1;
        TargetOp(FriendlyByteBuf b) {
            this(b.readBlockPos(), b.readVarInt(), b.readBoolean() ? b.readBlockPos() : null);
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(pos); b.writeVarInt(mode);
            b.writeBoolean(targetPos != null); if (targetPos != null) b.writeBlockPos(targetPos);
        }
    }

    static void init() {
        NET.registerMessage(0, OpenScreen.class, OpenScreen::put, OpenScreen::read,
            (m, c) -> {
                var ctx = c.get();
                ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> IndustrialKeypadClient.open(m)));
                ctx.setPacketHandled(true);
            }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        NET.registerMessage(1, QueryDevice.class, QueryDevice::put, QueryDevice::new,
            IndustrialKeypad::onQuery, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        NET.registerMessage(2, SaveConfig.class, SaveConfig::put, SaveConfig::new,
            IndustrialKeypad::onSave, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        NET.registerMessage(3, TargetOp.class, TargetOp::put, TargetOp::new,
            IndustrialKeypad::onTargetOp, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    static void queryDevice(BlockPos pos, String device) { NET.sendToServer(new QueryDevice(pos, device)); }
    static void submitSave(BlockPos pos, String pin, boolean pinRequired, String cmdCode, String device, String action, int role) {
        NET.sendToServer(new SaveConfig(pos, pin, pinRequired, cmdCode, device, action, role));
    }
    static void removeTarget(BlockPos pos, BlockPos target) { NET.sendToServer(new TargetOp(pos, TargetOp.REMOVE, target)); }
    static void clearTargets(BlockPos pos) { NET.sendToServer(new TargetOp(pos, TargetOp.CLEAR, null)); }

    private static void onQuery(QueryDevice msg, Supplier<NetworkEvent.Context> supplier) {
        var ctx = supplier.get();
        ctx.enqueueWork(() -> {
            var sp = ctx.getSender();
            if (sp == null || !sp.serverLevel().hasChunkAt(msg.pos())) return;
            if (!(sp.serverLevel().getBlockEntity(msg.pos()) instanceof Tile tile) || !tile.allowed(sp)) return;
            sendOpen(sp, tile, msg.device());
        });
        ctx.setPacketHandled(true);
    }

    private static void onTargetOp(TargetOp msg, Supplier<NetworkEvent.Context> supplier) {
        var ctx = supplier.get();
        ctx.enqueueWork(() -> {
            var sp = ctx.getSender();
            if (sp == null || !sp.serverLevel().hasChunkAt(msg.pos())) return;
            if (!(sp.serverLevel().getBlockEntity(msg.pos()) instanceof Tile tile) || !tile.allowed(sp)) return;
            KeypadSecurity sec = KeypadSecurity.get(sp.serverLevel());
            if (msg.mode() == TargetOp.CLEAR) sec.clearTargets(msg.pos());
            else if (msg.targetPos() != null) sec.removeTarget(msg.pos(), msg.targetPos());
            tile.syncCluster(sp.serverLevel());
            sendOpen(sp, tile, null);
        });
        ctx.setPacketHandled(true);
    }

    private static void onSave(SaveConfig msg, Supplier<NetworkEvent.Context> supplier) {
        var ctx = supplier.get();
        ctx.enqueueWork(() -> {
            var sp = ctx.getSender();
            if (sp == null || !sp.serverLevel().hasChunkAt(msg.pos())) return;
            if (!(sp.serverLevel().getBlockEntity(msg.pos()) instanceof Tile tile) || !tile.allowed(sp)) return;
            UUID who = tile.owner != null ? tile.owner : sp.getUUID();
            String dev = msg.device().trim();
            if (!dev.isEmpty() && UniversalLinkChannels.get(sp.serverLevel()).ownedDevice(who, dev) == null) {
                sp.displayClientMessage(Component.translatable("ied.link.denied"), true);
                return;
            }
            tile.owner = who;
            tile.pin = msg.pin().replaceAll("[^0-9]", "");
            if (tile.pin.isEmpty()) tile.pin = "1986";
            tile.pinRequired = msg.pinRequired();
            tile.cmdCode = msg.cmdCode().replaceAll("[^0-9]", "");
            tile.device = dev;
            tile.action = msg.action().trim();
            int nextRole = Math.max(0, Math.min(2, msg.role()));
            tile.role = nextRole;
            tile.configured = true;
            KeypadSecurity.get(sp.serverLevel()).setRole(msg.pos(), nextRole);
            tile.unlocked = KeypadSecurity.get(sp.serverLevel()).getOrCreate(msg.pos()).unlocked;
            tile.syncCluster(sp.serverLevel());
            sp.displayClientMessage(Component.translatable("ied.mp.saved"), true);
        });
        ctx.setPacketHandled(true);
    }

    private static void sendOpen(ServerPlayer sp, Tile tile, String overrideDevice) {
        UUID who = tile.owner != null ? tile.owner : sp.getUUID();
        var state = UniversalLinkChannels.get(sp.serverLevel());
        var devs = state.ownedDevices(who);
        String dev = overrideDevice != null ? overrideDevice.trim() : tile.device;
        List<String> actions = List.of();
        if (!dev.isEmpty() && UniversalLinkChannels.validName(dev)) {
            actions = IcsRorControl.presetActions(state.inspectDevice(sp.serverLevel(), who, dev).commands());
        }
        KeypadSecurity.Entry sec = KeypadSecurity.get(sp.serverLevel()).getOrCreate(tile.getBlockPos());
        tile.role = sec.role;
        tile.unlocked = sec.unlocked;
        List<TargetInfo> targets = new ArrayList<>();
        for (BlockPos tp : sec.targets) {
            String name = sp.serverLevel().hasChunkAt(tp)
                ? sp.serverLevel().getBlockState(tp).getBlock().getName().getString()
                : "Descarregado";
            targets.add(new TargetInfo(tp, name));
        }
        NET.send(PacketDistributor.PLAYER.with(() -> sp),
            new OpenScreen(tile.getBlockPos(), tile.pin, tile.pinRequired, tile.cmdCode, dev, tile.action,
                sec.role, sec.unlocked, sec.partnerPos, sec.masterPos, targets, devs, actions));
    }

    private IndustrialKeypad() {
        super(BlockBehaviour.Properties.of().strength(3.0f).sound(SoundType.METAL).noOcclusion());
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, c.getHorizontalDirection().getOpposite());
    }

    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new Tile(p, s); }

    @Override public void setPlacedBy(Level l, BlockPos p, BlockState s, LivingEntity by, ItemStack st) {
        if (!l.isClientSide && by instanceof Player pl && l.getBlockEntity(p) instanceof Tile tile) {
            tile.owner = pl.getUUID();
            tile.sync();
        }
    }

    /** Maps front-face (localX, localY) hit to key index: 0..9 digits, 10 = CLR, 11 = ENT. */
    static int keyFromHit(double localX, double localY) {
        int col = localX < 0.36 ? 0 : localX < 0.64 ? 1 : 2;
        int row = localY >= 0.56 ? 0 : localY >= 0.38 ? 1 : localY >= 0.20 ? 2 : 3;
        return switch (row * 3 + col) {
            case 0 -> 1; case 1 -> 2; case 2 -> 3;
            case 3 -> 4; case 4 -> 5; case 5 -> 6;
            case 6 -> 7; case 7 -> 8; case 8 -> 9;
            case 9 -> 10; // CLR
            case 10 -> 0;
            default -> 11; // ENT
        };
    }

    @Override public void onRemove(BlockState s, Level l, BlockPos p, BlockState ns, boolean isMoving) {
        if (!l.isClientSide && !s.is(ns.getBlock()) && l instanceof ServerLevel sl) {
            KeypadSecurity.get(sl).removeKeypad(p);
        }
        super.onRemove(s, l, p, ns, isMoving);
    }

    @Override public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult hit) {
        if (l.isClientSide) return InteractionResult.SUCCESS;
        if (!(pl instanceof ServerPlayer sp) || !(l.getBlockEntity(p) instanceof Tile tile) || !tile.allowed(sp)) {
            return InteractionResult.FAIL;
        }
        ItemStack held = pl.getItemInHand(h);
        if (held.getItem() instanceof ReactorMasterKeyItem) {
            BlockPos prev = ReactorMasterKeyItem.selectedKeypad(held);
            KeypadSecurity sec = KeypadSecurity.get(sp.serverLevel());
            if (pl.isShiftKeyDown() && prev != null && !prev.equals(p)) {
                sec.linkPartners(prev, p);
                sp.displayClientMessage(Component.literal("Keypads vinculados: " + prev.toShortString() + " <-> " + p.toShortString()), true);
            } else {
                ReactorMasterKeyItem.setSelectedKeypad(held, p);
                int role = sec.getOrCreate(p).role;
                sp.displayClientMessage(Component.literal("Keypad selecionado (" + KeypadSecurity.roleName(role) + ") — clique nos blocos para ADICIONAR/REMOVER"), true);
            }
            l.playSound(null, p, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.5f, 1.2f);
            return InteractionResult.CONSUME;
        }
        if (pl.isShiftKeyDown() || held.getItem() instanceof UniversalLinkItem) {
            KeypadSecurity sec = KeypadSecurity.get(sp.serverLevel());
            if (tile.configured && tile.pinRequired && !sec.isEntrySatisfied(sec.getOrCreate(p))) {
                tile.statusMode = 2;
                tile.statusUntil = l.getGameTime() + 25;
                tile.sync();
                l.playSound(null, p, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.7f, 0.6f);
                sp.displayClientMessage(Component.literal("CONFIGURAÇÃO BLOQUEADA: Digite o PIN no teclado antes de editar!").withStyle(net.minecraft.ChatFormatting.RED), true);
                return InteractionResult.CONSUME;
            }
            sendOpen(sp, tile, null);
            return InteractionResult.CONSUME;
        }

        Vec3 rel = hit.getLocation().subtract(Vec3.atLowerCornerOf(p));
        Direction facing = s.getValue(BlockStateProperties.HORIZONTAL_FACING);
        double localX = switch (facing) {
            case NORTH -> 1.0 - rel.x;
            case SOUTH -> rel.x;
            case EAST -> 1.0 - rel.z;
            case WEST -> rel.z;
            default -> rel.x;
        };
        int key = keyFromHit(localX, rel.y);
        tile.pressKey(sp.serverLevel(), key, sp);
        return InteractionResult.CONSUME;
    }

    static final class Tile extends BlockEntity {
        UUID owner;
        String pin = "1986";
        boolean pinRequired = true;
        String cmdCode = "999";
        String device = "";
        String action = "";
        String buffer = "";
        int role = KeypadSecurity.ROLE_SEQUENCER;
        boolean unlocked = false;
        boolean configured = false;
        int statusMode = 0; // 0 = idle, 1 = ok, 2 = err
        long statusUntil = 0;
        int lastKey = -1;
        long keyUntil = 0;

        Tile(BlockPos p, BlockState s) { super(TYPE.get(), p, s); }

        boolean allowed(ServerPlayer p) {
            return p.serverLevel() == level && !p.isSpectator() && p.getAbilities().mayBuild
                && p.distanceToSqr(Vec3.atCenterOf(worldPosition)) <= 64
                && (owner == null || owner.equals(p.getUUID()) || p.hasPermissions(2));
        }

        void pressKey(ServerLevel level, int key, ServerPlayer sp) {
            long now = level.getGameTime();
            lastKey = key;
            keyUntil = now + 6;
            KeypadSecurity sec = KeypadSecurity.get(level);
            KeypadSecurity.Entry entry = sec.getOrCreate(worldPosition);
            role = entry.role;
            if (key == 10) { // CLR
                if (buffer.isEmpty() && (role == KeypadSecurity.ROLE_EDIT_LOCK || role == KeypadSecurity.ROLE_UNSAFE_TEST) && entry.unlocked) {
                    sec.setLocked(worldPosition);
                    unlocked = false;
                    statusMode = 0;
                    level.playSound(null, worldPosition, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.5f, 1.1f);
                    sp.displayClientMessage(Component.literal(KeypadSecurity.roleName(role) + ": TRAVADO"), true);
                } else {
                    buffer = "";
                    statusMode = 0;
                    level.playSound(null, worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.5f, 0.8f);
                    sp.displayClientMessage(Component.literal("KEYPAD: [LIMPO]"), true);
                }
            } else if (key == 11) { // ENT
                if (buffer.equals(pin)) {
                    if (role == KeypadSecurity.ROLE_EDIT_LOCK) {
                        unlocked = sec.toggleUnlocked(worldPosition);
                        statusMode = unlocked ? 1 : 0;
                        statusUntil = now + 60;
                        level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.8f, unlocked ? 1.5f : 0.8f);
                        sp.displayClientMessage(Component.literal(unlocked ? "EDIÇÃO LIBERADA (" + entry.targets.size() + " blocos)" : "EDIÇÃO BLOQUEADA (Trava ativada)"), true);
                    } else if (role == KeypadSecurity.ROLE_UNSAFE_TEST) {
                        unlocked = sec.toggleUnlocked(worldPosition);
                        statusMode = unlocked ? 1 : 0;
                        statusUntil = now + 60;
                        level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.8f, unlocked ? 1.4f : 0.7f);
                        sp.displayClientMessage(Component.literal(unlocked ? "MODO NÃO SEGURO (TESTE): ATIVO!" : "MODO NÃO SEGURO (TESTE): DESATIVADO"), true);
                    } else {
                        statusMode = 1;
                        statusUntil = now + 60;
                        StartupSequencer.notifyPinAuthorized(level, worldPosition, sp.getGameProfile().getName());
                        level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.8f, 1.5f);
                        sp.displayClientMessage(Component.literal("PIN AUTORIZADO (60s)"), true);
                    }
                } else if (!cmdCode.isEmpty() && buffer.equals(cmdCode) && !device.isEmpty() && !action.isEmpty()) {
                    statusMode = 1;
                    statusUntil = now + 40;
                    UUID who = owner != null ? owner : sp.getUUID();
                    var res = UniversalLinkChannels.get(level).dispatchDeviceControl(level, who, device, action, "1");
                    level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.8f, 1.2f);
                    sp.displayClientMessage(Component.literal("CMD [" + cmdCode + "]: " + res.message()), true);
                } else {
                    statusMode = 2;
                    statusUntil = now + 40;
                    level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.8f, 0.6f);
                    sp.displayClientMessage(Component.literal("CÓDIGO INVÁLIDO: " + (buffer.isEmpty() ? "-" : buffer)), true);
                }
                buffer = "";
            } else {
                if (buffer.length() < 8) buffer += key;
                statusMode = 0;
                level.playSound(null, worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.5f, 1.1f + key * 0.04f);
                sp.displayClientMessage(Component.literal("KEYPAD: " + "*".repeat(buffer.length()) + " (" + buffer + ")"), true);
            }
            syncCluster(level);
        }

        void syncCluster(ServerLevel level) {
            KeypadSecurity.Entry entry = KeypadSecurity.get(level).getOrCreate(worldPosition);
            role = entry.role;
            unlocked = entry.unlocked;
            sync();
            Direction facing = getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
            Direction left = facing.getCounterClockWise(), right = facing.getClockWise();
            for (Direction d : new Direction[]{left, right}) {
                for (int step = 1; step <= 2; step++) {
                    BlockPos nb = worldPosition.relative(d, step);
                    if (level.hasChunkAt(nb) && level.getBlockEntity(nb) instanceof Tile other
                        && other.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING) == facing) {
                        other.pin = pin;
                        other.pinRequired = pinRequired;
                        other.cmdCode = cmdCode;
                        other.device = device;
                        other.action = action;
                        other.role = role;
                        other.unlocked = unlocked;
                        other.buffer = buffer;
                        other.statusMode = statusMode;
                        other.statusUntil = statusUntil;
                        other.sync();
                    } else break;
                }
            }
        }

        void sync() {
            setChanged();
            if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }

        private void writeView(CompoundTag tag) {
            if (owner != null) tag.putUUID("Owner", owner);
            tag.putString("Pin", pin);
            tag.putBoolean("PinReq", pinRequired);
            tag.putString("CmdCode", cmdCode);
            if (!device.isEmpty()) tag.putString("Device", device);
            if (!action.isEmpty()) tag.putString("Action", action);
            tag.putInt("Role", role);
            tag.putBoolean("Unlocked", unlocked);
            tag.putBoolean("Configured", configured);
            tag.putString("Buffer", buffer);
            tag.putInt("StatusMode", statusMode);
            tag.putLong("StatusUntil", statusUntil);
            tag.putInt("LastKey", lastKey);
            tag.putLong("KeyUntil", keyUntil);
        }

        @Override public CompoundTag getUpdateTag() { var t = new CompoundTag(); writeView(t); return t; }
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
        @Override protected void saveAdditional(CompoundTag t) { super.saveAdditional(t); writeView(t); }

        @Override public void load(CompoundTag tag) {
            super.load(tag);
            owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
            pin = tag.contains("Pin") ? tag.getString("Pin") : "1986";
            pinRequired = !tag.contains("PinReq") || tag.getBoolean("PinReq");
            cmdCode = tag.contains("CmdCode") ? tag.getString("CmdCode") : "999";
            device = tag.getString("Device");
            action = tag.getString("Action");
            role = tag.getInt("Role");
            unlocked = tag.getBoolean("Unlocked");
            configured = tag.getBoolean("Configured");
            buffer = tag.getString("Buffer");
            statusMode = tag.getInt("StatusMode");
            statusUntil = tag.getLong("StatusUntil");
            lastKey = tag.contains("LastKey") ? tag.getInt("LastKey") : -1;
            keyUntil = tag.getLong("KeyUntil");
        }
    }
}
