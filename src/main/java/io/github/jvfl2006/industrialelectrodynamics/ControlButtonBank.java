package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.ics.IcsRorControl;
import io.github.jvfl2006.industrialelectrodynamics.ics.UniversalLinkChannels;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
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

/** 2x2 3D Raised-Relief Push Button Bank with independent labels, devices, actions, colors, and Interlock. */
public final class ControlButtonBank extends Block implements EntityBlock {
    public static final String ID = "control_button_bank";
    static final int SLOTS = 4;

    static final RegistryObject<ControlButtonBank> BLOCK = LabRegistry.BLOCKS.register(ID, ControlButtonBank::new);
    static final RegistryObject<Item> ITEM = LabRegistry.ITEMS.register(ID, () -> new BlockItem(BLOCK.get(), new Item.Properties()));
    static final RegistryObject<BlockEntityType<Tile>> TYPE = LabRegistry.ENTITIES.register(ID,
        () -> BlockEntityType.Builder.of(Tile::new, BLOCK.get()).build(null));

    private static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(IndustrialElectrodynamics.MOD_ID, "button_bank"), () -> "1", "1"::equals, "1"::equals);

    record SlotConfig(String label, String device, String action, int colorIdx) {
        static SlotConfig def(int i) {
            return switch (i) {
                case 0 -> new SlotConfig("OPEN 100", "", "set_opening!100", 0); // Green
                case 1 -> new SlotConfig("GOVERNOR", "", "governor_auto", 1);   // Cyan
                case 2 -> new SlotConfig("RESET",    "", "reset_trip", 2);      // Amber
                default -> new SlotConfig("TRIP",    "", "trip", 3);            // Red
            };
        }
        SlotConfig normalized(int idx) {
            return new SlotConfig(
                label == null || label.isBlank() ? ("BTN " + (idx + 1)) : label.trim(),
                device == null ? "" : device.trim(),
                action == null ? "" : action.trim(),
                Math.max(0, Math.min(PanelLayout.ACCENTS.length - 1, colorIdx))
            );
        }
    }

    record OpenScreen(BlockPos pos, BlockPos interlockPos, List<BlockPos> masters, List<SlotConfig> slots, List<String> devices) {
        static OpenScreen read(FriendlyByteBuf b) {
            BlockPos p = b.readBlockPos();
            BlockPos il = b.readBoolean() ? b.readBlockPos() : null;
            int mc = Math.min(32, b.readVarInt()); var ms = new ArrayList<BlockPos>(mc);
            for (int i = 0; i < mc; i++) ms.add(b.readBlockPos());
            var sl = new ArrayList<SlotConfig>(SLOTS);
            for (int i = 0; i < SLOTS; i++) sl.add(new SlotConfig(b.readUtf(16), b.readUtf(32), b.readUtf(64), b.readVarInt()));
            int dc = Math.min(128, b.readVarInt()); var ds = new ArrayList<String>(dc);
            for (int i = 0; i < dc; i++) ds.add(b.readUtf(32));
            return new OpenScreen(p, il, List.copyOf(ms), List.copyOf(sl), List.copyOf(ds));
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(pos);
            b.writeBoolean(interlockPos != null); if (interlockPos != null) b.writeBlockPos(interlockPos);
            int mc = Math.min(32, masters.size()); b.writeVarInt(mc);
            for (int i = 0; i < mc; i++) b.writeBlockPos(masters.get(i));
            for (int i = 0; i < SLOTS; i++) {
                SlotConfig s = i < slots.size() ? slots.get(i) : SlotConfig.def(i);
                b.writeUtf(s.label(), 16); b.writeUtf(s.device(), 32); b.writeUtf(s.action(), 64); b.writeVarInt(s.colorIdx());
            }
            int dc = Math.min(128, devices.size()); b.writeVarInt(dc);
            for (int i = 0; i < dc; i++) b.writeUtf(devices.get(i), 32);
        }
    }

    record QueryDevice(BlockPos pos, String device) {
        QueryDevice(FriendlyByteBuf b) { this(b.readBlockPos(), b.readUtf(32)); }
        void put(FriendlyByteBuf b) { b.writeBlockPos(pos); b.writeUtf(device, 32); }
    }

    record DeviceActions(BlockPos pos, String device, List<String> actions) {
        static DeviceActions read(FriendlyByteBuf b) {
            BlockPos p = b.readBlockPos(); String d = b.readUtf(32);
            int ac = Math.min(128, b.readVarInt()); var as = new ArrayList<String>(ac);
            for (int i = 0; i < ac; i++) as.add(b.readUtf(64));
            return new DeviceActions(p, d, List.copyOf(as));
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(pos); b.writeUtf(device, 32);
            int ac = Math.min(128, actions.size()); b.writeVarInt(ac);
            for (int i = 0; i < ac; i++) b.writeUtf(actions.get(i), 64);
        }
    }

    record SaveBank(BlockPos pos, BlockPos interlockPos, List<SlotConfig> slots) {
        static SaveBank read(FriendlyByteBuf b) {
            BlockPos p = b.readBlockPos();
            BlockPos il = b.readBoolean() ? b.readBlockPos() : null;
            var sl = new ArrayList<SlotConfig>(SLOTS);
            for (int i = 0; i < SLOTS; i++) sl.add(new SlotConfig(b.readUtf(16), b.readUtf(32), b.readUtf(64), b.readVarInt()));
            return new SaveBank(p, il, List.copyOf(sl));
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(pos);
            b.writeBoolean(interlockPos != null); if (interlockPos != null) b.writeBlockPos(interlockPos);
            for (int i = 0; i < SLOTS; i++) {
                SlotConfig s = i < slots.size() ? slots.get(i) : SlotConfig.def(i);
                b.writeUtf(s.label(), 16); b.writeUtf(s.device(), 32); b.writeUtf(s.action(), 64); b.writeVarInt(s.colorIdx());
            }
        }
    }

    static void init() {
        NET.registerMessage(0, OpenScreen.class, OpenScreen::put, OpenScreen::read,
            (m, c) -> {
                var ctx = c.get();
                ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ControlButtonBankClient.open(m)));
                ctx.setPacketHandled(true);
            }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        NET.registerMessage(1, QueryDevice.class, QueryDevice::put, QueryDevice::new,
            ControlButtonBank::onQuery, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        NET.registerMessage(2, DeviceActions.class, DeviceActions::put, DeviceActions::read,
            (m, c) -> {
                var ctx = c.get();
                ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ControlButtonBankClient.actions(m)));
                ctx.setPacketHandled(true);
            }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        NET.registerMessage(3, SaveBank.class, SaveBank::put, SaveBank::read,
            ControlButtonBank::onSave, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    static void queryDevice(BlockPos pos, String device) { NET.sendToServer(new QueryDevice(pos, device)); }
    static void submitSave(BlockPos pos, BlockPos interlockPos, List<SlotConfig> slots) {
        NET.sendToServer(new SaveBank(pos, interlockPos, slots));
    }

    private static void onQuery(QueryDevice msg, Supplier<NetworkEvent.Context> supplier) {
        var ctx = supplier.get();
        ctx.enqueueWork(() -> {
            var sp = ctx.getSender();
            if (sp == null || !sp.serverLevel().hasChunkAt(msg.pos())) return;
            if (!(sp.serverLevel().getBlockEntity(msg.pos()) instanceof Tile tile) || !tile.allowed(sp)) return;
            UUID who = tile.owner != null ? tile.owner : sp.getUUID();
            String dev = msg.device().trim();
            List<String> acts = List.of();
            if (!dev.isEmpty() && UniversalLinkChannels.validName(dev)) {
                var state = UniversalLinkChannels.get(sp.serverLevel());
                if (state.ownedDevice(who, dev) != null) {
                    acts = IcsRorControl.presetActions(state.inspectDevice(sp.serverLevel(), who, dev).commands());
                }
            }
            NET.send(PacketDistributor.PLAYER.with(() -> sp), new DeviceActions(msg.pos(), dev, acts));
        });
        ctx.setPacketHandled(true);
    }

    private static void onSave(SaveBank msg, Supplier<NetworkEvent.Context> supplier) {
        var ctx = supplier.get();
        ctx.enqueueWork(() -> {
            var sp = ctx.getSender();
            if (sp == null || !sp.serverLevel().hasChunkAt(msg.pos())) return;
            if (!(sp.serverLevel().getBlockEntity(msg.pos()) instanceof Tile tile) || !tile.allowed(sp)) return;
            UUID who = tile.owner != null ? tile.owner : sp.getUUID();
            var ledger = UniversalLinkChannels.get(sp.serverLevel());
            for (int i = 0; i < SLOTS; i++) {
                SlotConfig sc = msg.slots().get(i).normalized(i);
                if (!sc.device().isEmpty() && ledger.ownedDevice(who, sc.device()) == null) {
                    sp.displayClientMessage(Component.translatable("ied.link.denied"), true);
                    return;
                }
                tile.slots[i] = sc;
            }
            tile.owner = who;
            tile.interlockPos = msg.interlockPos();
            tile.sync();
            sp.displayClientMessage(Component.translatable("ied.mp.saved"), true);
        });
        ctx.setPacketHandled(true);
    }

    private static void sendOpen(ServerPlayer sp, Tile tile) {
        UUID who = tile.owner != null ? tile.owner : sp.getUUID();
        var devs = UniversalLinkChannels.get(sp.serverLevel()).ownedDevices(who);
        var masters = StartupSequencer.findNearbyMasters(sp.serverLevel(), tile.getBlockPos(), 32);
        NET.send(PacketDistributor.PLAYER.with(() -> sp),
            new OpenScreen(tile.getBlockPos(), tile.interlockPos, masters, Arrays.asList(tile.slots), devs));
    }

    private ControlButtonBank() {
        super(BlockBehaviour.Properties.of().strength(3.0f).sound(SoundType.METAL).noOcclusion());
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(BlockStateProperties.FACING);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(BlockStateProperties.FACING, c.getClickedFace());
    }

    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new Tile(p, s); }

    @Override public void setPlacedBy(Level l, BlockPos p, BlockState s, LivingEntity by, ItemStack st) {
        if (!l.isClientSide && by instanceof Player pl && l.getBlockEntity(p) instanceof Tile tile) {
            tile.owner = pl.getUUID();
            tile.sync();
        }
    }

    @Override public InteractionResult use(BlockState s, Level l, BlockPos pos, Player pl, InteractionHand hand, BlockHitResult hit) {
        if (l.isClientSide) return InteractionResult.SUCCESS;
        if (!(pl instanceof ServerPlayer sp) || !(l.getBlockEntity(pos) instanceof Tile tile) || !tile.allowed(sp)) {
            return InteractionResult.FAIL;
        }
        if (pl.isShiftKeyDown() || pl.getItemInHand(hand).getItem() instanceof UniversalLinkItem) {
            var ed = KeypadSecurity.canEdit(sp.serverLevel(), pos);
            if (!ed.allowed()) {
                l.playSound(null, pos, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.7f, 0.6f);
                sp.displayClientMessage(Component.literal(ed.reason()), true);
                return InteractionResult.CONSUME;
            }
            sendOpen(sp, tile);
            return InteractionResult.CONSUME;
        }
        Vec3 rel = hit.getLocation().subtract(Vec3.atLowerCornerOf(pos));
        Direction face = s.getValue(BlockStateProperties.FACING);
        double lx = switch (face) {
            case NORTH -> 1.0 - rel.x;
            case SOUTH -> rel.x;
            case EAST -> 1.0 - rel.z;
            case WEST -> rel.z;
            default -> rel.x;
        };
        double ly = (face == Direction.UP) ? (1.0 - rel.z) : (face == Direction.DOWN) ? rel.z : rel.y;
        int col = lx < 0.5 ? 0 : 1;
        int row = ly >= 0.5 ? 0 : 1;
        int idx = row * 2 + col;
        SlotConfig sc = tile.slots[idx];
        if (sc.device().isEmpty() || sc.action().isEmpty()) {
            var ed = KeypadSecurity.canEdit(sp.serverLevel(), pos);
            if (!ed.allowed()) {
                l.playSound(null, pos, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.7f, 0.6f);
                sp.displayClientMessage(Component.literal(ed.reason()), true);
                return InteractionResult.CONSUME;
            }
            sendOpen(sp, tile);
            return InteractionResult.CONSUME;
        }
        if (tile.interlockPos != null) {
            var il = StartupSequencer.checkInterlock(sp.serverLevel(), tile.interlockPos);
            if (!il.released() && !KeypadSecurity.isUnsafeTestActive(sp.serverLevel(), pos, tile.interlockPos)) {
                l.playSound(null, pos, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.7f, 0.6f);
                sp.displayClientMessage(Component.literal("INTERLOCK BLOQUEADO: " + il.blocker()), true);
                return InteractionResult.CONSUME;
            }
        }
        tile.pressedUntil[idx] = l.getGameTime() + 10;
        tile.sync();
        l.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.5f, 1.15f);
        UUID who = tile.owner != null ? tile.owner : sp.getUUID();
        var res = UniversalLinkChannels.get(sp.serverLevel()).dispatchDeviceControl(sp.serverLevel(), who, sc.device(), sc.action(), "1");
        sp.displayClientMessage(Component.literal("[" + sc.label() + "] " + res.message()), true);
        return InteractionResult.CONSUME;
    }

    static final class Tile extends BlockEntity {
        UUID owner;
        BlockPos interlockPos;
        final SlotConfig[] slots = {SlotConfig.def(0), SlotConfig.def(1), SlotConfig.def(2), SlotConfig.def(3)};
        final long[] pressedUntil = new long[SLOTS];

        Tile(BlockPos p, BlockState s) { super(TYPE.get(), p, s); }

        boolean allowed(ServerPlayer p) {
            return p.serverLevel() == level && !p.isSpectator() && p.getAbilities().mayBuild
                && p.distanceToSqr(Vec3.atCenterOf(worldPosition)) <= 64
                && (owner == null || owner.equals(p.getUUID()) || p.hasPermissions(2));
        }

        void sync() {
            setChanged();
            if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }

        private void writeView(CompoundTag tag) {
            if (owner != null) tag.putUUID("Owner", owner);
            if (interlockPos != null) tag.putLong("InterlockPos", interlockPos.asLong());
            var list = new ListTag();
            for (int i = 0; i < SLOTS; i++) {
                var st = new CompoundTag();
                st.putString("L", slots[i].label());
                st.putString("D", slots[i].device());
                st.putString("A", slots[i].action());
                st.putInt("C", slots[i].colorIdx());
                st.putLong("P", pressedUntil[i]);
                list.add(st);
            }
            tag.put("Slots", list);
        }

        @Override public CompoundTag getUpdateTag() { var t = new CompoundTag(); writeView(t); return t; }
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
        @Override protected void saveAdditional(CompoundTag t) { super.saveAdditional(t); writeView(t); }

        @Override public void load(CompoundTag tag) {
            super.load(tag);
            owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
            interlockPos = tag.contains("InterlockPos") ? BlockPos.of(tag.getLong("InterlockPos")) : null;
            if (tag.contains("Slots", Tag.TAG_LIST)) {
                var list = tag.getList("Slots", Tag.TAG_COMPOUND);
                for (int i = 0; i < Math.min(SLOTS, list.size()); i++) {
                    var st = list.getCompound(i);
                    slots[i] = new SlotConfig(st.getString("L"), st.getString("D"), st.getString("A"), st.getInt("C")).normalized(i);
                    pressedUntil[i] = st.getLong("P");
                }
            }
        }
    }
}
