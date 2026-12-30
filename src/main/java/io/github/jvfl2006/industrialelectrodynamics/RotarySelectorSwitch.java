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

/** 5-Position 3D Animated Rotary Selector Switch (e.g., 0/25/50/75/100% turbine opening or RBMK rod level). */
public final class RotarySelectorSwitch extends Block implements EntityBlock {
    public static final String ID = "rotary_selector_switch";
    static final int POSITIONS = 5;

    static final RegistryObject<RotarySelectorSwitch> BLOCK = LabRegistry.BLOCKS.register(ID, RotarySelectorSwitch::new);
    static final RegistryObject<Item> ITEM = LabRegistry.ITEMS.register(ID, () -> new BlockItem(BLOCK.get(), new Item.Properties()));
    static final RegistryObject<BlockEntityType<Tile>> TYPE = LabRegistry.ENTITIES.register(ID,
        () -> BlockEntityType.Builder.of(Tile::new, BLOCK.get()).build(null));

    private static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(IndustrialElectrodynamics.MOD_ID, "rotary_switch"), () -> "1", "1"::equals, "1"::equals);

    record OpenScreen(BlockPos pos, String device, int colorIdx, BlockPos interlockPos, List<BlockPos> masters,
                      List<String> labels, List<String> actions, List<String> devices, List<String> availActions) {
        static OpenScreen read(FriendlyByteBuf b) {
            BlockPos p = b.readBlockPos(); String dev = b.readUtf(32); int col = b.readVarInt();
            BlockPos il = b.readBoolean() ? b.readBlockPos() : null;
            int mc = Math.min(32, b.readVarInt()); var ms = new ArrayList<BlockPos>(mc);
            for (int i = 0; i < mc; i++) ms.add(b.readBlockPos());
            var lbls = readList(b, POSITIONS, 12);
            var acts = readList(b, POSITIONS, 64);
            var devs = readList(b, 128, 32);
            var avail = readList(b, 128, 64);
            return new OpenScreen(p, dev, col, il, List.copyOf(ms), lbls, acts, devs, avail);
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(pos); b.writeUtf(device, 32); b.writeVarInt(colorIdx);
            b.writeBoolean(interlockPos != null); if (interlockPos != null) b.writeBlockPos(interlockPos);
            int mc = Math.min(32, masters.size()); b.writeVarInt(mc);
            for (int i = 0; i < mc; i++) b.writeBlockPos(masters.get(i));
            writeList(b, labels, POSITIONS, 12);
            writeList(b, actions, POSITIONS, 64);
            writeList(b, devices, 128, 32);
            writeList(b, availActions, 128, 64);
        }
        private static List<String> readList(FriendlyByteBuf b, int max, int len) {
            int n = Math.min(max, b.readVarInt()); var out = new ArrayList<String>(n);
            for (int i = 0; i < n; i++) out.add(b.readUtf(len));
            return List.copyOf(out);
        }
        private static void writeList(FriendlyByteBuf b, List<String> list, int max, int len) {
            int n = Math.min(max, list.size()); b.writeVarInt(n);
            for (int i = 0; i < n; i++) b.writeUtf(list.get(i), len);
        }
    }

    record QueryDevice(BlockPos pos, String device) {
        QueryDevice(FriendlyByteBuf b) { this(b.readBlockPos(), b.readUtf(32)); }
        void put(FriendlyByteBuf b) { b.writeBlockPos(pos); b.writeUtf(device, 32); }
    }

    record SaveSwitch(BlockPos pos, String device, int colorIdx, BlockPos interlockPos, List<String> labels, List<String> actions) {
        static SaveSwitch read(FriendlyByteBuf b) {
            BlockPos p = b.readBlockPos(); String dev = b.readUtf(32); int col = b.readVarInt();
            BlockPos il = b.readBoolean() ? b.readBlockPos() : null;
            var lbls = new ArrayList<String>(POSITIONS);
            var acts = new ArrayList<String>(POSITIONS);
            for (int i = 0; i < POSITIONS; i++) { lbls.add(b.readUtf(12)); acts.add(b.readUtf(64)); }
            return new SaveSwitch(p, dev, col, il, List.copyOf(lbls), List.copyOf(acts));
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(pos); b.writeUtf(device, 32); b.writeVarInt(colorIdx);
            b.writeBoolean(interlockPos != null); if (interlockPos != null) b.writeBlockPos(interlockPos);
            for (int i = 0; i < POSITIONS; i++) {
                b.writeUtf(i < labels.size() ? labels.get(i) : "", 12);
                b.writeUtf(i < actions.size() ? actions.get(i) : "", 64);
            }
        }
    }

    static void init() {
        NET.registerMessage(0, OpenScreen.class, OpenScreen::put, OpenScreen::read,
            (m, c) -> {
                var ctx = c.get();
                ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> RotarySelectorClient.open(m)));
                ctx.setPacketHandled(true);
            }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        NET.registerMessage(1, QueryDevice.class, QueryDevice::put, QueryDevice::new,
            RotarySelectorSwitch::onQuery, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        NET.registerMessage(2, SaveSwitch.class, SaveSwitch::put, SaveSwitch::read,
            RotarySelectorSwitch::onSave, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    static void queryDevice(BlockPos pos, String device) { NET.sendToServer(new QueryDevice(pos, device)); }
    static void submitSave(BlockPos pos, String device, int colorIdx, BlockPos interlockPos, List<String> labels, List<String> actions) {
        NET.sendToServer(new SaveSwitch(pos, device, colorIdx, interlockPos, labels, actions));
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

    private static void onSave(SaveSwitch msg, Supplier<NetworkEvent.Context> supplier) {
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
            tile.colorIdx = Math.max(0, Math.min(PanelLayout.ACCENTS.length - 1, msg.colorIdx()));
            tile.interlockPos = msg.interlockPos();
            for (int i = 0; i < POSITIONS; i++) {
                String lbl = i < msg.labels().size() ? msg.labels().get(i).trim() : "";
                tile.labels[i] = lbl.isEmpty() ? ((i * 25) + "%") : lbl;
                tile.actions[i] = i < msg.actions().size() ? msg.actions().get(i).trim() : "";
            }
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
        List<String> avail = List.of();
        if (!dev.isEmpty() && UniversalLinkChannels.validName(dev)) {
            avail = IcsRorControl.presetActions(state.inspectDevice(sp.serverLevel(), who, dev).commands());
        }
        NET.send(PacketDistributor.PLAYER.with(() -> sp), new OpenScreen(
            tile.getBlockPos(), dev, tile.colorIdx, tile.interlockPos, masters,
            Arrays.asList(tile.labels), Arrays.asList(tile.actions), devs, avail
        ));
    }

    private RotarySelectorSwitch() {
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
        if (pl.isShiftKeyDown() || pl.getItemInHand(hand).getItem() instanceof UniversalLinkItem || tile.device.isEmpty()) {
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
        tile.position = (tile.position + 1) % POSITIONS;
        tile.sync();
        l.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.5f, 0.85f + tile.position * 0.1f);
        String act = tile.actions[tile.position];
        String lbl = tile.labels[tile.position];
        if (!act.isEmpty()) {
            UUID who = tile.owner != null ? tile.owner : sp.getUUID();
            var res = UniversalLinkChannels.get(sp.serverLevel()).dispatchDeviceControl(sp.serverLevel(), who, tile.device, act, "1");
            sp.displayClientMessage(Component.literal("[" + lbl + "] " + res.message()), true);
        } else {
            sp.displayClientMessage(Component.literal("Posição: " + lbl), true);
        }
        return InteractionResult.CONSUME;
    }

    static final class Tile extends BlockEntity {
        UUID owner;
        String device = "";
        int colorIdx = 1;
        int position = 0;
        BlockPos interlockPos;
        final String[] labels = {"0%", "25%", "50%", "75%", "100%"};
        final String[] actions = {"set_opening!0", "set_opening!25", "set_opening!50", "set_opening!75", "set_opening!100"};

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
            if (!device.isEmpty()) tag.putString("Device", device);
            tag.putInt("ColorIdx", colorIdx);
            tag.putInt("Pos", position);
            if (interlockPos != null) tag.putLong("InterlockPos", interlockPos.asLong());
            var ll = new ListTag();
            var al = new ListTag();
            for (int i = 0; i < POSITIONS; i++) {
                ll.add(StringTag.valueOf(labels[i]));
                al.add(StringTag.valueOf(actions[i]));
            }
            tag.put("Labels", ll);
            tag.put("Actions", al);
        }

        @Override public CompoundTag getUpdateTag() { var t = new CompoundTag(); writeView(t); return t; }
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
        @Override protected void saveAdditional(CompoundTag t) { super.saveAdditional(t); writeView(t); }

        @Override public void load(CompoundTag tag) {
            super.load(tag);
            owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
            device = tag.getString("Device");
            colorIdx = Math.max(0, Math.min(PanelLayout.ACCENTS.length - 1, tag.getInt("ColorIdx")));
            position = Math.max(0, Math.min(POSITIONS - 1, tag.getInt("Pos")));
            interlockPos = tag.contains("InterlockPos") ? BlockPos.of(tag.getLong("InterlockPos")) : null;
            if (tag.contains("Labels", Tag.TAG_LIST)) {
                var ll = tag.getList("Labels", Tag.TAG_STRING);
                for (int i = 0; i < Math.min(POSITIONS, ll.size()); i++) labels[i] = ll.getString(i);
            }
            if (tag.contains("Actions", Tag.TAG_LIST)) {
                var al = tag.getList("Actions", Tag.TAG_STRING);
                for (int i = 0; i < Math.min(POSITIONS, al.size()); i++) actions[i] = al.getString(i);
            }
        }
    }
}
