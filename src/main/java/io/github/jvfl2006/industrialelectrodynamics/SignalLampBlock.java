package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.ics.IcsRorControl;
import io.github.jvfl2006.industrialelectrodynamics.ics.IcsSignalBus;
import io.github.jvfl2006.industrialelectrodynamics.ics.UniversalLinkChannels;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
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

/** Single 3D Raised-Relief Indicator Lamp with animations, ready-made presets, Universal Link support, and 0-4 optional mini buttons. */
public final class SignalLampBlock extends Block implements EntityBlock {
    public static final String ID = "signal_lamp";
    static final int MAX_BUTTONS = 4;

    static final String[] ANIM_NAMES = {"FIXA", "PULSO", "PISCA LENTO", "PISCA RÁPIDO", "ESTROBO"};
    static final String[] COLOR_NAMES = {"VERDE", "ÂMBAR", "VERMELHO", "CIANO", "AZUL", "BRANCO"};
    static final int[] COLORS = {0x00e676, 0xffab00, 0xff1744, 0x00e5ff, 0x2979ff, 0xf5f7fa};

    record LampPreset(String name, String metric, boolean geq, double threshold, int colorIdx, int animMode) {}
    static final LampPreset[] LAMP_PRESETS = {
        new LampPreset("Sync Ready", "ready", true, 1.0, 0, 1),
        new LampPreset("Sync Fechado", "closed", true, 1.0, 3, 0),
        new LampPreset("Turbina Trip", "tripped", true, 1.0, 2, 4),
        new LampPreset("Sobrevelocidade", "rpm", true, 1550.0, 2, 3),
        new LampPreset("Temp. Reator Alta", "temp", true, 600.0, 2, 3),
        new LampPreset("Coolant Baixo", "coolant", false, 20.0, 1, 2),
        new LampPreset("Falha na Rede", "fault", true, 1.0, 2, 4),
        new LampPreset("Energia Ativa", "watts", true, 1000.0, 0, 0),
        new LampPreset("Sinal Redstone", "", true, 1.0, 1, 0)
    };

    record ButtonPreset(String label, String action, int colorIdx) {}
    static final ButtonPreset[] BTN_PRESETS = {
        new ButtonPreset("ARM", "arm", 1),
        new ButtonPreset("CLOSE", "close", 0),
        new ButtonPreset("OPEN", "open", 2),
        new ButtonPreset("RESET", "reset", 4),
        new ButtonPreset("STOP", "stop", 1),
        new ButtonPreset("TRIP", "trip", 2),
        new ButtonPreset("ON", "enable", 0),
        new ButtonPreset("OFF", "disable", 2)
    };

    static final RegistryObject<SignalLampBlock> BLOCK = LabRegistry.BLOCKS.register(ID, SignalLampBlock::new);
    static final RegistryObject<Item> ITEM = LabRegistry.ITEMS.register(ID, () -> new BlockItem(BLOCK.get(), new Item.Properties()));
    static final RegistryObject<BlockEntityType<Tile>> TYPE = LabRegistry.ENTITIES.register(ID,
        () -> BlockEntityType.Builder.of(Tile::new, BLOCK.get()).build(null));

    private static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(IndustrialElectrodynamics.MOD_ID, "signal_lamp"), () -> "1", "1"::equals, "1"::equals);

    record MiniButton(String label, String device, String action, int colorIdx) {
        static MiniButton def(int i) {
            ButtonPreset p = BTN_PRESETS[i % BTN_PRESETS.length];
            return new MiniButton(p.label(), "", p.action(), p.colorIdx());
        }
    }

    record OpenScreen(BlockPos pos, String label, String device, String metric, boolean geq, double threshold,
                      int colorIdx, int animMode, boolean invert, int buttonCount,
                      List<MiniButton> buttons, List<String> devices, List<String> metrics, List<String> actions) {
        static OpenScreen read(FriendlyByteBuf b) {
            BlockPos p = b.readBlockPos();
            String lbl = b.readUtf(24), dev = b.readUtf(32), met = b.readUtf(48);
            boolean geq = b.readBoolean(); double thr = b.readDouble();
            int col = b.readVarInt(), anim = b.readVarInt();
            boolean inv = b.readBoolean(); int bc = b.readVarInt();
            var btns = new ArrayList<MiniButton>(MAX_BUTTONS);
            for (int i = 0; i < MAX_BUTTONS; i++) {
                btns.add(new MiniButton(b.readUtf(10), b.readUtf(32), b.readUtf(64), b.readVarInt()));
            }
            return new OpenScreen(p, lbl, dev, met, geq, thr, col, anim, inv, bc,
                List.copyOf(btns), readStrList(b, 32), readStrList(b, 48), readStrList(b, 64));
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(pos);
            b.writeUtf(label, 24); b.writeUtf(device, 32); b.writeUtf(metric, 48);
            b.writeBoolean(geq); b.writeDouble(threshold);
            b.writeVarInt(colorIdx); b.writeVarInt(animMode);
            b.writeBoolean(invert); b.writeVarInt(buttonCount);
            for (int i = 0; i < MAX_BUTTONS; i++) {
                MiniButton mb = i < buttons.size() ? buttons.get(i) : MiniButton.def(i);
                b.writeUtf(mb.label(), 10); b.writeUtf(mb.device(), 32);
                b.writeUtf(mb.action(), 64); b.writeVarInt(mb.colorIdx());
            }
            writeStrList(b, devices, 32); writeStrList(b, metrics, 48); writeStrList(b, actions, 64);
        }
        private static List<String> readStrList(FriendlyByteBuf b, int maxLen) {
            int n = Math.min(128, b.readVarInt()); var out = new ArrayList<String>(n);
            for (int i = 0; i < n; i++) out.add(b.readUtf(maxLen));
            return List.copyOf(out);
        }
        private static void writeStrList(FriendlyByteBuf b, List<String> list, int maxLen) {
            int n = Math.min(128, list.size()); b.writeVarInt(n);
            for (int i = 0; i < n; i++) b.writeUtf(list.get(i), maxLen);
        }
    }

    record QueryDevice(BlockPos pos, String device) {
        QueryDevice(FriendlyByteBuf b) { this(b.readBlockPos(), b.readUtf(32)); }
        void put(FriendlyByteBuf b) { b.writeBlockPos(pos); b.writeUtf(device, 32); }
    }

    record DeviceInfo(BlockPos pos, List<String> metrics, List<String> actions) {
        static DeviceInfo read(FriendlyByteBuf b) {
            return new DeviceInfo(b.readBlockPos(), OpenScreen.readStrList(b, 48), OpenScreen.readStrList(b, 64));
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(pos); OpenScreen.writeStrList(b, metrics, 48); OpenScreen.writeStrList(b, actions, 64);
        }
    }

    record SaveConfig(BlockPos pos, String label, String device, String metric, boolean geq, double threshold,
                      int colorIdx, int animMode, boolean invert, int buttonCount, List<MiniButton> buttons) {
        static SaveConfig read(FriendlyByteBuf b) {
            BlockPos p = b.readBlockPos();
            String lbl = b.readUtf(24), dev = b.readUtf(32), met = b.readUtf(48);
            boolean geq = b.readBoolean(); double thr = b.readDouble();
            int col = b.readVarInt(), anim = b.readVarInt();
            boolean inv = b.readBoolean(); int bc = b.readVarInt();
            var btns = new ArrayList<MiniButton>(MAX_BUTTONS);
            for (int i = 0; i < MAX_BUTTONS; i++) {
                btns.add(new MiniButton(b.readUtf(10), b.readUtf(32), b.readUtf(64), b.readVarInt()));
            }
            return new SaveConfig(p, lbl, dev, met, geq, thr, col, anim, inv, bc, List.copyOf(btns));
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(pos);
            b.writeUtf(label, 24); b.writeUtf(device, 32); b.writeUtf(metric, 48);
            b.writeBoolean(geq); b.writeDouble(threshold);
            b.writeVarInt(colorIdx); b.writeVarInt(animMode);
            b.writeBoolean(invert); b.writeVarInt(buttonCount);
            for (int i = 0; i < MAX_BUTTONS; i++) {
                MiniButton mb = i < buttons.size() ? buttons.get(i) : MiniButton.def(i);
                b.writeUtf(mb.label(), 10); b.writeUtf(mb.device(), 32);
                b.writeUtf(mb.action(), 64); b.writeVarInt(mb.colorIdx());
            }
        }
    }

    static void init() {
        NET.registerMessage(0, OpenScreen.class, OpenScreen::put, OpenScreen::read,
            (m, c) -> {
                var ctx = c.get();
                ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> SignalLampClient.open(m)));
                ctx.setPacketHandled(true);
            }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        NET.registerMessage(1, QueryDevice.class, QueryDevice::put, QueryDevice::new,
            SignalLampBlock::onQuery, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        NET.registerMessage(2, DeviceInfo.class, DeviceInfo::put, DeviceInfo::read,
            (m, c) -> {
                var ctx = c.get();
                ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> SignalLampClient.info(m)));
                ctx.setPacketHandled(true);
            }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        NET.registerMessage(3, SaveConfig.class, SaveConfig::put, SaveConfig::read,
            SignalLampBlock::onSave, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    static void queryDevice(BlockPos pos, String device) { NET.sendToServer(new QueryDevice(pos, device)); }
    static void submitSave(SaveConfig pkt) { NET.sendToServer(pkt); }

    private static void onQuery(QueryDevice msg, Supplier<NetworkEvent.Context> supplier) {
        var ctx = supplier.get();
        ctx.enqueueWork(() -> {
            var sp = ctx.getSender();
            if (sp == null || !sp.serverLevel().hasChunkAt(msg.pos())) return;
            if (!(sp.serverLevel().getBlockEntity(msg.pos()) instanceof Tile tile) || !tile.allowed(sp)) return;
            UUID who = tile.owner != null ? tile.owner : sp.getUUID();
            var info = UniversalLinkChannels.get(sp.serverLevel()).inspectDevice(sp.serverLevel(), who, msg.device().trim());
            NET.send(PacketDistributor.PLAYER.with(() -> sp),
                new DeviceInfo(msg.pos(), info.metrics(), IcsRorControl.presetActions(info.commands())));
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
            var ledger = UniversalLinkChannels.get(sp.serverLevel());
            String dev = msg.device().trim();
            if (!dev.isEmpty() && ledger.ownedDevice(who, dev) == null) {
                sp.displayClientMessage(Component.translatable("ied.link.denied"), true);
                return;
            }
            for (int i = 0; i < Math.min(MAX_BUTTONS, msg.buttons().size()); i++) {
                String bDev = msg.buttons().get(i).device().trim();
                if (!bDev.isEmpty() && ledger.ownedDevice(who, bDev) == null) {
                    sp.displayClientMessage(Component.translatable("ied.link.denied"), true);
                    return;
                }
            }
            tile.owner = who;
            tile.label = msg.label().trim();
            tile.device = dev;
            tile.metric = msg.metric().trim();
            tile.geq = msg.geq();
            tile.threshold = Double.isFinite(msg.threshold()) ? msg.threshold() : 1.0;
            tile.colorIdx = Math.floorMod(msg.colorIdx(), COLORS.length);
            tile.animMode = Math.floorMod(msg.animMode(), ANIM_NAMES.length);
            tile.invert = msg.invert();
            tile.buttonCount = Math.max(0, Math.min(MAX_BUTTONS, msg.buttonCount()));
            for (int i = 0; i < MAX_BUTTONS; i++) {
                MiniButton mb = i < msg.buttons().size() ? msg.buttons().get(i) : MiniButton.def(i);
                tile.buttons[i] = new MiniButton(mb.label().trim(), mb.device().trim(), mb.action().trim(),
                    Math.floorMod(mb.colorIdx(), COLORS.length));
            }
            tile.evaluate(sp.serverLevel());
            tile.sync();
            sp.displayClientMessage(Component.translatable("ied.mp.saved"), true);
        });
        ctx.setPacketHandled(true);
    }

    private static void sendOpen(ServerPlayer sp, Tile tile, String overrideDev) {
        UUID who = tile.owner != null ? tile.owner : sp.getUUID();
        var ledger = UniversalLinkChannels.get(sp.serverLevel());
        var devs = ledger.ownedDevices(who);
        String dev = overrideDev != null ? overrideDev.trim() : tile.device;
        List<String> mets = List.of(), acts = List.of();
        if (!dev.isEmpty() && UniversalLinkChannels.validName(dev)) {
            var info = ledger.inspectDevice(sp.serverLevel(), who, dev);
            mets = info.metrics();
            acts = IcsRorControl.presetActions(info.commands());
        }
        NET.send(PacketDistributor.PLAYER.with(() -> sp),
            new OpenScreen(tile.getBlockPos(), tile.label, dev, tile.metric, tile.geq, tile.threshold,
                tile.colorIdx, tile.animMode, tile.invert, tile.buttonCount,
                Arrays.asList(tile.buttons), devs, mets, acts));
    }

    private SignalLampBlock() {
        super(BlockBehaviour.Properties.of().strength(2.5f).sound(SoundType.METAL).noOcclusion());
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(BlockStateProperties.FACING);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(BlockStateProperties.FACING, c.getNearestLookingDirection().getOpposite());
    }

    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new Tile(p, s); }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        return l.isClientSide || t != TYPE.get() ? null : (lvl, pos, st, be) -> ((Tile) be).tickServer((ServerLevel) lvl);
    }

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
        ItemStack held = pl.getItemInHand(hand);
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
        // Check if clicking one of the optional lower mini buttons (Y < 0.34 when buttonCount > 0 and not sneaking)
        if (!pl.isShiftKeyDown() && tile.buttonCount > 0) {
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
            if (ly <= 0.36) {
                int idx = Math.min(tile.buttonCount - 1, Math.max(0, (int) Math.floor((lx - 0.10) / 0.80 * tile.buttonCount)));
                MiniButton mb = tile.buttons[idx];
                String targetDev = mb.device().isEmpty() ? tile.device : mb.device();
                if (!targetDev.isEmpty() && !mb.action().isEmpty()) {
                    tile.pressedUntil[idx] = l.getGameTime() + 8;
                    tile.sync();
                    l.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.5f, 1.2f);
                    UUID who = tile.owner != null ? tile.owner : sp.getUUID();
                    var res = UniversalLinkChannels.get(sp.serverLevel()).dispatchDeviceControl(sp.serverLevel(), who, targetDev, mb.action(), "1");
                    sp.displayClientMessage(Component.literal("[" + mb.label() + "] " + res.message()), true);
                    return InteractionResult.CONSUME;
                }
            }
        }
        var ed = KeypadSecurity.canEdit(sp.serverLevel(), pos);
        if (!ed.allowed()) {
            l.playSound(null, pos, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.7f, 0.6f);
            sp.displayClientMessage(Component.literal(ed.reason()), true);
            return InteractionResult.CONSUME;
        }
        sendOpen(sp, tile, null);
        return InteractionResult.CONSUME;
    }

    static final class Tile extends BlockEntity {
        UUID owner;
        String label = "STATUS";
        String device = "";
        String metric = "";
        boolean geq = true;
        double threshold = 1.0;
        int colorIdx = 0;
        int animMode = 0;
        boolean invert = false;
        boolean lit = false;
        int buttonCount = 0;
        final MiniButton[] buttons = {MiniButton.def(0), MiniButton.def(1), MiniButton.def(2), MiniButton.def(3)};
        final long[] pressedUntil = new long[MAX_BUTTONS];
        private int tickCounter = 0;

        Tile(BlockPos p, BlockState s) { super(TYPE.get(), p, s); }

        boolean allowed(ServerPlayer p) {
            return p.serverLevel() == level && !p.isSpectator() && p.getAbilities().mayBuild
                && p.distanceToSqr(Vec3.atCenterOf(worldPosition)) <= 64
                && (owner == null || owner.equals(p.getUUID()) || p.hasPermissions(2));
        }

        void tickServer(ServerLevel sl) {
            if (++tickCounter % 10 != 0) return;
            boolean prev = lit;
            evaluate(sl);
            if (prev != lit) sync();
        }

        void evaluate(ServerLevel sl) {
            boolean match;
            if (device.isEmpty() || metric.isEmpty()) {
                match = sl.hasNeighborSignal(worldPosition);
            } else if (owner != null) {
                var r = UniversalLinkChannels.get(sl).deviceReading(sl, owner, device, metric, sl.getGameTime());
                match = r != null && r.value().isPresent()
                    && (geq ? r.value().getAsDouble() >= threshold : r.value().getAsDouble() <= threshold);
            } else {
                match = false;
            }
            lit = invert ? !match : match;
        }

        void sync() {
            setChanged();
            if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }

        private void writeView(CompoundTag tag) {
            if (owner != null) tag.putUUID("Owner", owner);
            tag.putString("Label", label);
            tag.putString("Device", device);
            tag.putString("Metric", metric);
            tag.putBoolean("Geq", geq);
            tag.putDouble("Threshold", threshold);
            tag.putInt("Color", colorIdx);
            tag.putInt("Anim", animMode);
            tag.putBoolean("Invert", invert);
            tag.putBoolean("Lit", lit);
            tag.putInt("BtnCount", buttonCount);
            for (int i = 0; i < MAX_BUTTONS; i++) {
                var b = new CompoundTag();
                b.putString("Label", buttons[i].label());
                b.putString("Device", buttons[i].device());
                b.putString("Action", buttons[i].action());
                b.putInt("Color", buttons[i].colorIdx());
                b.putLong("Until", pressedUntil[i]);
                tag.put("Btn" + i, b);
            }
        }

        @Override public CompoundTag getUpdateTag() { var t = new CompoundTag(); writeView(t); return t; }
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
        @Override protected void saveAdditional(CompoundTag t) { super.saveAdditional(t); writeView(t); }

        @Override public void load(CompoundTag tag) {
            super.load(tag);
            owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
            label = tag.contains("Label") ? tag.getString("Label") : "STATUS";
            device = tag.getString("Device");
            metric = tag.getString("Metric");
            geq = !tag.contains("Geq") || tag.getBoolean("Geq");
            threshold = tag.contains("Threshold") ? tag.getDouble("Threshold") : 1.0;
            colorIdx = Math.floorMod(tag.getInt("Color"), COLORS.length);
            animMode = Math.floorMod(tag.getInt("Anim"), ANIM_NAMES.length);
            invert = tag.getBoolean("Invert");
            lit = tag.getBoolean("Lit");
            buttonCount = Math.max(0, Math.min(MAX_BUTTONS, tag.getInt("BtnCount")));
            for (int i = 0; i < MAX_BUTTONS; i++) {
                if (tag.contains("Btn" + i, Tag.TAG_COMPOUND)) {
                    var b = tag.getCompound("Btn" + i);
                    buttons[i] = new MiniButton(b.getString("Label"), b.getString("Device"), b.getString("Action"),
                        Math.floorMod(b.getInt("Color"), COLORS.length));
                    pressedUntil[i] = b.getLong("Until");
                } else {
                    buttons[i] = MiniButton.def(i);
                }
            }
        }
    }
}
