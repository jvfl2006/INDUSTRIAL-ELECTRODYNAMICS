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
import net.minecraft.world.level.BlockGetter;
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

/** 3D animated industrial push button and selector lever with FULL_BRIGHT LEDs and redstone output. */
final class DeskControlBlock extends Block implements EntityBlock {
    static final String ID_BUTTON = "industrial_button";
    static final String ID_LEVER = "industrial_lever";

    static final RegistryObject<DeskControlBlock> BUTTON_BLOCK = LabRegistry.BLOCKS.register(ID_BUTTON, () -> new DeskControlBlock(false));
    static final RegistryObject<Item> BUTTON_ITEM = LabRegistry.ITEMS.register(ID_BUTTON, () -> new BlockItem(BUTTON_BLOCK.get(), new Item.Properties()));
    static final RegistryObject<DeskControlBlock> LEVER_BLOCK = LabRegistry.BLOCKS.register(ID_LEVER, () -> new DeskControlBlock(true));
    static final RegistryObject<Item> LEVER_ITEM = LabRegistry.ITEMS.register(ID_LEVER, () -> new BlockItem(LEVER_BLOCK.get(), new Item.Properties()));

    static final RegistryObject<BlockEntityType<Tile>> TYPE = LabRegistry.ENTITIES.register("desk_control",
        () -> BlockEntityType.Builder.of(Tile::new, BUTTON_BLOCK.get(), LEVER_BLOCK.get()).build(null));

    private static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(IndustrialElectrodynamics.MOD_ID, "desk_control"), () -> "2", "2"::equals, "2"::equals);

    record OpenScreen(BlockPos pos, boolean isLever, String device, String action, int colorIdx,
                      BlockPos interlockPos, List<BlockPos> masters, List<String> devices, List<String> actions) {
        static OpenScreen read(FriendlyByteBuf b) {
            BlockPos p = b.readBlockPos(); boolean lev = b.readBoolean();
            String d = b.readUtf(32), a = b.readUtf(64); int c = b.readVarInt();
            BlockPos il = b.readBoolean() ? b.readBlockPos() : null;
            int mc = Math.min(32, b.readVarInt()); var ms = new ArrayList<BlockPos>(mc);
            for (int i = 0; i < mc; i++) ms.add(b.readBlockPos());
            return new OpenScreen(p, lev, d, a, c, il, List.copyOf(ms), readList(b, 128, 32), readList(b, 128, 64));
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(pos); b.writeBoolean(isLever); b.writeUtf(device, 32); b.writeUtf(action, 64); b.writeVarInt(colorIdx);
            b.writeBoolean(interlockPos != null); if (interlockPos != null) b.writeBlockPos(interlockPos);
            int mc = Math.min(32, masters.size()); b.writeVarInt(mc);
            for (int i = 0; i < mc; i++) b.writeBlockPos(masters.get(i));
            writeList(b, devices, 128, 32); writeList(b, actions, 128, 64);
        }
        private static List<String> readList(FriendlyByteBuf b, int max, int strMax) {
            int n = Math.min(max, b.readVarInt()); var out = new ArrayList<String>(n);
            for (int i = 0; i < n; i++) out.add(b.readUtf(strMax));
            return List.copyOf(out);
        }
        private static void writeList(FriendlyByteBuf b, List<String> list, int max, int strMax) {
            int n = Math.min(max, list.size()); b.writeVarInt(n);
            for (int i = 0; i < n; i++) b.writeUtf(list.get(i), strMax);
        }
    }

    record QueryDevice(BlockPos pos, String device) {
        QueryDevice(FriendlyByteBuf b) { this(b.readBlockPos(), b.readUtf(32)); }
        void put(FriendlyByteBuf b) { b.writeBlockPos(pos); b.writeUtf(device, 32); }
    }

    record SaveControl(BlockPos pos, String device, String action, int colorIdx, BlockPos interlockPos) {
        SaveControl(FriendlyByteBuf b) {
            this(b.readBlockPos(), b.readUtf(32), b.readUtf(64), b.readVarInt(), b.readBoolean() ? b.readBlockPos() : null);
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(pos); b.writeUtf(device, 32); b.writeUtf(action, 64); b.writeVarInt(colorIdx);
            b.writeBoolean(interlockPos != null); if (interlockPos != null) b.writeBlockPos(interlockPos);
        }
    }

    static void init() {
        NET.registerMessage(0, OpenScreen.class, OpenScreen::put, OpenScreen::read,
            (m, c) -> {
                var ctx = c.get();
                ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> DeskControlClient.open(m)));
                ctx.setPacketHandled(true);
            }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        NET.registerMessage(1, QueryDevice.class, QueryDevice::put, QueryDevice::new,
            DeskControlBlock::onQuery, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        NET.registerMessage(2, SaveControl.class, SaveControl::put, SaveControl::new,
            DeskControlBlock::onSave, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    static void queryDevice(BlockPos pos, String device) { NET.sendToServer(new QueryDevice(pos, device)); }
    static void submitSave(BlockPos pos, String device, String action, int colorIdx, BlockPos interlockPos) {
        NET.sendToServer(new SaveControl(pos, device, action, colorIdx, interlockPos));
    }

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

    private static void onSave(SaveControl msg, Supplier<NetworkEvent.Context> supplier) {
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
            tile.device = dev;
            tile.action = msg.action().trim();
            tile.colorIdx = Math.max(0, Math.min(PanelLayout.ACCENTS.length - 1, msg.colorIdx()));
            tile.interlockPos = msg.interlockPos();
            tile.sync();
            sp.displayClientMessage(Component.translatable("ied.mp.saved"), true);
        });
        ctx.setPacketHandled(true);
    }

    private static void sendOpen(ServerPlayer sp, Tile tile, String overrideDevice) {
        UUID who = tile.owner != null ? tile.owner : sp.getUUID();
        var state = UniversalLinkChannels.get(sp.serverLevel());
        var devs = state.ownedDevices(who);
        var masters = StartupSequencer.findNearbyMasters(sp.serverLevel(), tile.getBlockPos(), 32);
        String dev = overrideDevice != null ? overrideDevice.trim() : tile.device;
        List<String> actions = List.of();
        if (!dev.isEmpty() && UniversalLinkChannels.validName(dev)) {
            actions = IcsRorControl.presetActions(state.inspectDevice(sp.serverLevel(), who, dev).commands());
        }
        NET.send(PacketDistributor.PLAYER.with(() -> sp),
            new OpenScreen(tile.getBlockPos(), tile.isLever(), dev, tile.action, tile.colorIdx, tile.interlockPos, masters, devs, actions));
    }

    final boolean isLever;

    private DeskControlBlock(boolean isLever) {
        super(BlockBehaviour.Properties.of().strength(2.5f).sound(SoundType.METAL).noOcclusion());
        this.isLever = isLever;
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(BlockStateProperties.FACING);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(BlockStateProperties.FACING, c.getClickedFace());
    }

    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
        return new Tile(p, s);
    }

    @Override public boolean isSignalSource(BlockState state) { return true; }

    @Override public int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction dir) {
        if (level.getBlockEntity(pos) instanceof Tile tile) {
            return tile.isLit() ? 15 : 0;
        }
        return 0;
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        if (l.isClientSide || t != TYPE.get() || isLever) return null;
        return (level, pos, state, entity) -> {
            if (entity instanceof Tile tile && tile.pressedUntil > 0 && level.getGameTime() >= tile.pressedUntil) {
                tile.pressedUntil = 0;
                tile.sync();
                level.updateNeighborsAt(pos, this);
            }
        };
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState s, LivingEntity by, ItemStack stack) {
        if (!level.isClientSide && by instanceof Player player && level.getBlockEntity(pos) instanceof Tile tile) {
            tile.owner = player.getUUID();
            tile.colorIdx = isLever ? 0 : 3; // Green default for lever, Red default for button
            tile.sync();
        }
    }

    @Override public InteractionResult use(BlockState s, Level l, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (l.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp) || !(l.getBlockEntity(pos) instanceof Tile tile) || !tile.allowed(sp)) {
            return InteractionResult.FAIL;
        }
        ItemStack held = player.getItemInHand(hand);
        if (held.getItem() instanceof UniversalLinkItem tool && !tool.viewer()) {
            String sel = UniversalLinkItem.selected(held);
            String kind = UniversalLinkItem.selectedKind(held);
            if (UniversalLinkItem.KIND_DEVICE.equals(kind) && !sel.isEmpty()) {
                var ed = KeypadSecurity.canEdit(sp.serverLevel(), pos);
                if (!ed.allowed()) {
                    l.playSound(null, pos, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.7f, 0.6f);
                    sp.displayClientMessage(Component.literal(ed.reason()), true);
                    return InteractionResult.CONSUME;
                }
                UUID who = tile.owner != null ? tile.owner : sp.getUUID();
                if (UniversalLinkChannels.get(sp.serverLevel()).ownedDevice(who, sel) != null) {
                    tile.owner = who;
                    tile.device = sel;
                    tile.sync();
                    sendOpen(sp, tile, sel);
                    return InteractionResult.CONSUME;
                }
            }
        }
        if (player.isShiftKeyDown() || tile.device.isEmpty() || tile.action.isEmpty()) {
            var ed = KeypadSecurity.canEdit(sp.serverLevel(), pos);
            if (!ed.allowed()) {
                l.playSound(null, pos, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.7f, 0.6f);
                sp.displayClientMessage(Component.literal(ed.reason()), true);
                return InteractionResult.CONSUME;
            }
            sendOpen(sp, tile, null);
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

        // Actuate!
        boolean signalOn;
        if (isLever) {
            tile.active = !tile.active;
            signalOn = tile.active;
        } else {
            tile.pressedUntil = l.getGameTime() + 10;
            signalOn = true;
        }
        tile.sync();
        l.updateNeighborsAt(pos, this);
        l.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.45f, signalOn ? 1.1f : 0.85f);

        UUID who = tile.owner != null ? tile.owner : sp.getUUID();
        var res = UniversalLinkChannels.get(sp.serverLevel())
            .dispatchDeviceControl(sp.serverLevel(), who, tile.device, tile.action, signalOn ? "1" : "0");
        if (!res.ok()) {
            sp.displayClientMessage(Component.literal("[ERR] " + res.message()), true);
        } else {
            sp.displayClientMessage(Component.literal(tile.device + " -> " + tile.action + " (" + res.message() + ")"), true);
        }
        return InteractionResult.CONSUME;
    }

    static final class Tile extends BlockEntity {
        UUID owner;
        String device = "";
        String action = "";
        int colorIdx = 3;
        boolean active;
        long pressedUntil;
        BlockPos interlockPos;

        Tile(BlockPos p, BlockState s) {
            super(TYPE.get(), p, s);
        }

        boolean isLever() {
            return getBlockState().getBlock() instanceof DeskControlBlock b && b.isLever;
        }

        boolean isLit() {
            if (isLever()) return active;
            return level != null && pressedUntil > level.getGameTime();
        }

        boolean allowed(ServerPlayer p) {
            return p.serverLevel() == level && !p.isSpectator() && p.getAbilities().mayBuild
                && p.distanceToSqr(Vec3.atCenterOf(worldPosition)) <= 64
                && p.serverLevel().mayInteract(p, worldPosition)
                && (owner == null || owner.equals(p.getUUID()) || p.hasPermissions(2));
        }

        void sync() {
            setChanged();
            if (level != null) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            }
        }

        private void writeView(CompoundTag tag) {
            if (owner != null) tag.putUUID("Owner", owner);
            if (!device.isEmpty()) tag.putString("Device", device);
            if (!action.isEmpty()) tag.putString("Action", action);
            tag.putInt("ColorIdx", colorIdx);
            tag.putBoolean("Active", active);
            tag.putLong("PressedUntil", pressedUntil);
            if (interlockPos != null) tag.putLong("InterlockPos", interlockPos.asLong());
        }

        @Override public CompoundTag getUpdateTag() {
            var tag = new CompoundTag();
            writeView(tag);
            return tag;
        }

        @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }

        @Override protected void saveAdditional(CompoundTag tag) {
            super.saveAdditional(tag);
            writeView(tag);
        }

        @Override public void load(CompoundTag tag) {
            super.load(tag);
            owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
            device = tag.getString("Device");
            action = tag.getString("Action");
            colorIdx = Math.max(0, Math.min(PanelLayout.ACCENTS.length - 1, tag.getInt("ColorIdx")));
            active = tag.getBoolean("Active");
            pressedUntil = tag.getLong("PressedUntil");
            interlockPos = tag.contains("InterlockPos") ? BlockPos.of(tag.getLong("InterlockPos")) : null;
        }
    }
}
