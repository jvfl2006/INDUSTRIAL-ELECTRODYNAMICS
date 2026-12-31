package io.github.jvfl2006.industrialelectrodynamics;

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

/** Auto-expanding multiblock read-only SCADA monitor for the Leviathan Steam Turbine. */
final class LeviathanMonitor extends Block implements EntityBlock {
    static final String ID = "leviathan_monitor";
    static final RegistryObject<LeviathanMonitor> BLOCK = LabRegistry.BLOCKS.register(ID, LeviathanMonitor::new);
    static final RegistryObject<Item> ITEM = LabRegistry.ITEMS.register(ID, () -> new BlockItem(BLOCK.get(), new Item.Properties()));
    static final RegistryObject<BlockEntityType<Tile>> TYPE = LabRegistry.ENTITIES.register(ID,
        () -> BlockEntityType.Builder.of(Tile::new, BLOCK.get()).build(null));

    private static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(IndustrialElectrodynamics.MOD_ID, "leviathan_monitor"), () -> "3", "3"::equals, "3"::equals);

    enum WidgetType {
        SCHEMATIC("Diagrama"),
        READOUT("Leitor"),
        GAUGE("Barra"),
        GRAPH("Gráfico"),
        STATUS("Status LED");

        final String display;
        WidgetType(String display) { this.display = display; }
        WidgetType next() { var v = values(); return v[(ordinal() + 1) % v.length]; }
    }

    static final class Widget {
        WidgetType type;
        float x, y, w, h;
        String label;
        String metric;
        float min, max;
        int colorIdx;

        Widget(WidgetType type, float x, float y, float w, float h, String label, String metric, float min, float max, int colorIdx) {
            this.type = type;
            this.x = x; this.y = y; this.w = w; this.h = h;
            this.label = label;
            this.metric = metric;
            this.min = min; this.max = max;
            this.colorIdx = colorIdx;
        }

        Widget copy() {
            return new Widget(type, x, y, w, h, label, metric, min, max, colorIdx);
        }

        boolean contains(float u, float v) {
            return u >= x && u <= x + w && v >= y && v <= y + h;
        }

        CompoundTag toNbt() {
            var t = new CompoundTag();
            t.putString("T", type.name());
            t.putFloat("X", x); t.putFloat("Y", y); t.putFloat("W", w); t.putFloat("H", h);
            t.putString("L", label);
            t.putString("G", metric);
            t.putFloat("Min", min); t.putFloat("Max", max);
            t.putInt("Col", colorIdx);
            return t;
        }

        static Widget fromNbt(CompoundTag t) {
            String raw = t.getString("T");
            if ("BUTTON".equals(raw) || "LEVER".equals(raw)) return null;
            WidgetType wt = WidgetType.READOUT;
            try { wt = WidgetType.valueOf(raw); } catch (IllegalArgumentException ignored) {}
            return new Widget(wt, t.getFloat("X"), t.getFloat("Y"),
                Math.max(0.08f, t.getFloat("W")), Math.max(0.06f, t.getFloat("H")),
                t.getString("L"), t.getString("G"), t.getFloat("Min"), t.getFloat("Max"), t.getInt("Col"));
        }

        void put(FriendlyByteBuf b) {
            b.writeEnum(type);
            b.writeFloat(x); b.writeFloat(y); b.writeFloat(w); b.writeFloat(h);
            b.writeUtf(label, 32); b.writeUtf(metric, 48);
            b.writeFloat(min); b.writeFloat(max); b.writeVarInt(colorIdx);
        }

        static Widget read(FriendlyByteBuf b) {
            return new Widget(b.readEnum(WidgetType.class), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(),
                b.readUtf(32), b.readUtf(48), b.readFloat(), b.readFloat(), b.readVarInt());
        }
    }

    static List<Widget> defaultWidgets() {
        return List.of(
            // Row 1: 5 Status LEDs
            new Widget(WidgetType.STATUS,    0.03f, 0.04f, 0.18f, 0.08f, "TRIPPED", "tripped", 0f, 1f, 3),
            new Widget(WidgetType.STATUS,    0.22f, 0.04f, 0.18f, 0.08f, "MAINT", "maintenance", 0f, 1f, 2),
            new Widget(WidgetType.STATUS,    0.41f, 0.04f, 0.18f, 0.08f, "BRAKE", "shaft_brake", 0f, 1f, 2),
            new Widget(WidgetType.STATUS,    0.60f, 0.04f, 0.18f, 0.08f, "VENT IN", "vent_inlet", 0f, 1f, 1),
            new Widget(WidgetType.STATUS,    0.79f, 0.04f, 0.18f, 0.08f, "VENT EX", "vent_exhaust", 0f, 1f, 1),
            // Row 2: Full-span Animated Turbine Schematic
            new Widget(WidgetType.SCHEMATIC, 0.03f, 0.14f, 0.94f, 0.34f, "LEVIATHAN TURBINE", "schematic", 0f, 100f, 1),
            // Row 3: Primary Readouts & Gauges
            new Widget(WidgetType.READOUT,   0.03f, 0.50f, 0.23f, 0.13f, "RPM", "rpm", 0f, 3600f, 0),
            new Widget(WidgetType.READOUT,   0.27f, 0.50f, 0.23f, 0.13f, "TARGET RPM", "target_rpm", 0f, 3600f, 1),
            new Widget(WidgetType.READOUT,   0.51f, 0.50f, 0.23f, 0.13f, "POWER", "power_w", 0f, 1000000f, 2),
            new Widget(WidgetType.GAUGE,     0.75f, 0.50f, 0.22f, 0.13f, "OPENING", "opening", 0f, 100f, 4),
            // Row 4: Flow, Load & Steam Inventories
            new Widget(WidgetType.GAUGE,     0.03f, 0.65f, 0.23f, 0.13f, "STEAM FLOW", "steam_flow", 0f, 100f, 1),
            new Widget(WidgetType.GAUGE,     0.27f, 0.65f, 0.23f, 0.13f, "SHAFT LOAD", "shaft_load", 0f, 100f, 5),
            new Widget(WidgetType.READOUT,   0.51f, 0.65f, 0.23f, 0.13f, "INLET STEAM", "inlet_mb", 0f, 64000f, 1),
            new Widget(WidgetType.READOUT,   0.75f, 0.65f, 0.22f, 0.13f, "EXHAUST", "exhaust_mb", 0f, 64000f, 4),
            // Row 5: Live Trend Graphs
            new Widget(WidgetType.GRAPH,     0.03f, 0.80f, 0.46f, 0.16f, "RPM TREND", "rpm", 0f, 3600f, 0),
            new Widget(WidgetType.GRAPH,     0.51f, 0.80f, 0.46f, 0.16f, "POWER TREND", "power_w", 0f, 1000000f, 2)
        );
    }

    record LeviathanFrame(
        UUID owner, String device, long tick,
        float rpm, float targetRpm, float opening, float powerW,
        float shaftLoad, float steamFlow,
        float inletMb, float inletCap, float exhaustMb, float exhaustCap,
        int flags
    ) {
        static LeviathanFrame read(FriendlyByteBuf b) {
            return new LeviathanFrame(
                b.readUUID(), b.readUtf(32), b.readLong(),
                b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(),
                b.readFloat(), b.readFloat(),
                b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(),
                b.readVarInt()
            );
        }
        void put(FriendlyByteBuf b) {
            b.writeUUID(owner); b.writeUtf(device, 32); b.writeLong(tick);
            b.writeFloat(rpm); b.writeFloat(targetRpm); b.writeFloat(opening); b.writeFloat(powerW);
            b.writeFloat(shaftLoad); b.writeFloat(steamFlow);
            b.writeFloat(inletMb); b.writeFloat(inletCap); b.writeFloat(exhaustMb); b.writeFloat(exhaustCap);
            b.writeVarInt(flags);
        }
        float metric(String name) {
            if (name == null) return 0f;
            return switch (name.trim().toLowerCase(Locale.ROOT)) {
                case "rpm" -> rpm;
                case "target_rpm" -> targetRpm;
                case "opening" -> opening;
                case "power_w" -> powerW;
                case "shaft_load" -> shaftLoad;
                case "steam_flow" -> steamFlow;
                case "inlet_mb" -> inletMb;
                case "inlet_capacity_mb" -> inletCap;
                case "exhaust_mb" -> exhaustMb;
                case "exhaust_capacity_mb" -> exhaustCap;
                case "tripped" -> (flags & 1) != 0 ? 1f : 0f;
                case "maintenance" -> (flags & 2) != 0 ? 1f : 0f;
                case "shaft_brake" -> (flags & 4) != 0 ? 1f : 0f;
                case "vent_inlet" -> (flags & 8) != 0 ? 1f : 0f;
                case "vent_exhaust" -> (flags & 16) != 0 ? 1f : 0f;
                default -> 0f;
            };
        }
    }

    record OpenEditor(BlockPos pos, String device, List<String> devices, List<String> metrics, List<Widget> widgets) {
        static OpenEditor read(FriendlyByteBuf b) {
            BlockPos p = b.readBlockPos();
            String dev = b.readUtf(32);
            var ds = readStrList(b, 128, 32);
            var mets = readStrList(b, 64, 48);
            int wc = Math.min(24, b.readVarInt()); var ws = new ArrayList<Widget>(wc);
            for (int i = 0; i < wc; i++) ws.add(Widget.read(b));
            return new OpenEditor(p, dev, ds, mets, List.copyOf(ws));
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(pos); b.writeUtf(device, 32);
            writeStrList(b, devices, 128, 32);
            writeStrList(b, metrics, 64, 48);
            int wc = Math.min(24, widgets.size()); b.writeVarInt(wc);
            for (int i = 0; i < wc; i++) widgets.get(i).put(b);
        }
        private static List<String> readStrList(FriendlyByteBuf b, int max, int len) {
            int n = Math.min(max, b.readVarInt()); var out = new ArrayList<String>(n);
            for (int i = 0; i < n; i++) out.add(b.readUtf(len));
            return List.copyOf(out);
        }
        private static void writeStrList(FriendlyByteBuf b, List<String> list, int max, int len) {
            int n = Math.min(max, list.size()); b.writeVarInt(n);
            for (int i = 0; i < n; i++) b.writeUtf(list.get(i), len);
        }
    }

    record SaveEditor(BlockPos pos, String device, List<Widget> widgets) {
        static SaveEditor read(FriendlyByteBuf b) {
            BlockPos p = b.readBlockPos(); String dev = b.readUtf(32);
            int wc = Math.min(24, b.readVarInt()); var ws = new ArrayList<Widget>(wc);
            for (int i = 0; i < wc; i++) ws.add(Widget.read(b));
            return new SaveEditor(p, dev, List.copyOf(ws));
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(pos); b.writeUtf(device, 32);
            int wc = Math.min(24, widgets.size()); b.writeVarInt(wc);
            for (int i = 0; i < wc; i++) widgets.get(i).put(b);
        }
    }

    static void init() {
        NET.registerMessage(0, LeviathanFrame.class, LeviathanFrame::put, LeviathanFrame::read,
            (m, c) -> {
                var ctx = c.get();
                ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> LeviathanMonitorClient.frame(m)));
                ctx.setPacketHandled(true);
            }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        NET.registerMessage(1, OpenEditor.class, OpenEditor::put, OpenEditor::read,
            (m, c) -> {
                var ctx = c.get();
                ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> LeviathanMonitorClient.openEditor(m)));
                ctx.setPacketHandled(true);
            }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        NET.registerMessage(2, SaveEditor.class, SaveEditor::put, SaveEditor::read,
            LeviathanMonitor::onSaveEditor, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    static void submitSave(BlockPos pos, String device, List<Widget> widgets) {
        NET.sendToServer(new SaveEditor(pos, device, widgets));
    }

    private static void onSaveEditor(SaveEditor msg, Supplier<NetworkEvent.Context> supplier) {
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
            Direction face = tile.getBlockState().getValue(BlockStateProperties.FACING);
            var wall = collectWall(sp.serverLevel(), msg.pos(), face);
            for (Tile t : wall.values()) {
                t.owner = who;
                t.device = dev;
                t.widgets.clear();
                for (Widget w : msg.widgets()) t.widgets.add(w.copy());
                t.sync();
            }
            sampleNow(sp.serverLevel(), tile, true);
            sp.displayClientMessage(Component.translatable("ied.mp.saved"), true);
        });
        ctx.setPacketHandled(true);
    }

    private static void sendEditor(ServerPlayer sp, Tile tile) {
        UUID who = tile.owner != null ? tile.owner : sp.getUUID();
        var state = UniversalLinkChannels.get(sp.serverLevel());
        var devs = state.ownedDevices(who);
        List<String> metrics = List.of("rpm", "target_rpm", "opening", "power_w", "shaft_load", "steam_flow",
            "inlet_mb", "inlet_capacity_mb", "exhaust_mb", "exhaust_capacity_mb",
            "tripped", "maintenance", "shaft_brake", "vent_inlet", "vent_exhaust");
        if (!tile.device.isEmpty() && UniversalLinkChannels.validName(tile.device)) {
            var snap = state.inspectDevice(sp.serverLevel(), who, tile.device);
            if (!snap.metrics().isEmpty()) metrics = new ArrayList<>(snap.metrics());
        }
        var ws = tile.widgets.isEmpty() ? defaultWidgets() : tile.widgets;
        NET.send(PacketDistributor.PLAYER.with(() -> sp),
            new OpenEditor(tile.getBlockPos(), tile.device, devs, metrics, ws));
    }

    private LeviathanMonitor() {
        super(BlockBehaviour.Properties.of().strength(2.5f).sound(SoundType.METAL));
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

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        if (l.isClientSide || t != TYPE.get()) return null;
        return (level, pos, state, entity) -> {
            if (entity instanceof Tile tile) sample((ServerLevel) level, tile);
        };
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState s, LivingEntity by, ItemStack stack) {
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof Tile tile)) return;
        if (by instanceof Player player) tile.owner = player.getUUID();
        Direction face = s.getValue(BlockStateProperties.FACING);
        Direction right = ModularPanel.right(face), down = ModularPanel.down(face);
        for (BlockPos n : List.of(pos.relative(right), pos.relative(right.getOpposite()), pos.relative(down), pos.relative(down.getOpposite()))) {
            if (level.getBlockEntity(n) instanceof Tile other
                && other.getBlockState().getValue(BlockStateProperties.FACING) == face
                && (!other.device.isEmpty() || !other.widgets.isEmpty())) {
                tile.owner = other.owner;
                tile.device = other.device;
                tile.widgets.clear();
                for (Widget w : other.widgets) tile.widgets.add(w.copy());
                break;
            }
        }
        if (tile.widgets.isEmpty()) tile.widgets.addAll(defaultWidgets());
        tile.sync();
    }

    @Override public InteractionResult use(BlockState s, Level l, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (l.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp) || !(l.getBlockEntity(pos) instanceof Tile tile) || !tile.allowed(sp)) {
            return InteractionResult.FAIL;
        }
        Direction face = s.getValue(BlockStateProperties.FACING);
        var wall = collectWall(sp.serverLevel(), pos, face);
        var layout = ThermalWall.compute(wall.keySet(), new ThermalWall.Cell(0, 0));

        ItemStack held = player.getItemInHand(hand);
        if (held.getItem() instanceof UniversalLinkItem tool && !tool.viewer()) {
            if (player.isShiftKeyDown()) {
                for (Tile t : wall.values()) {
                    t.device = "";
                    t.sync();
                }
                sp.displayClientMessage(Component.translatable("ied.leviathan_mon.unlinked"), true);
                l.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.35f, 0.8f);
                return InteractionResult.CONSUME;
            }
            String selected = UniversalLinkItem.selected(held);
            String kind = UniversalLinkItem.selectedKind(held);
            if (!UniversalLinkItem.KIND_DEVICE.equals(kind) || selected.isEmpty()) {
                sp.displayClientMessage(Component.translatable("ied.leviathan_mon.need_device"), true);
                return InteractionResult.CONSUME;
            }
            UUID who = tile.owner != null ? tile.owner : sp.getUUID();
            if (UniversalLinkChannels.get(sp.serverLevel()).ownedDevice(who, selected) == null) {
                sp.displayClientMessage(Component.translatable("ied.link.denied"), true);
                return InteractionResult.CONSUME;
            }
            for (Tile t : wall.values()) {
                t.owner = who;
                t.device = selected;
                if (t.widgets.isEmpty()) t.widgets.addAll(defaultWidgets());
                t.sync();
            }
            sampleNow(sp.serverLevel(), tile, true);
            sp.displayClientMessage(Component.translatable("ied.leviathan_mon.linked", selected, layout.width() + "x" + layout.height()), true);
            l.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.4f, 1.15f);
            return InteractionResult.CONSUME;
        }

        if (player.isShiftKeyDown() || tile.device.isEmpty()) {
            sendEditor(sp, tile);
            return InteractionResult.CONSUME;
        }

        sp.displayClientMessage(Component.translatable("ied.leviathan_mon.status", tile.device, layout.width() + "x" + layout.height()), true);
        return InteractionResult.CONSUME;
    }

    static Map<ThermalWall.Cell, Tile> collectWall(Level level, BlockPos origin, Direction face) {
        Map<ThermalWall.Cell, Tile> out = new LinkedHashMap<>();
        if (!(level.getBlockEntity(origin) instanceof Tile startTile)) return out;
        Direction right = ModularPanel.right(face), down = ModularPanel.down(face);
        var originCell = new ThermalWall.Cell(0, 0);
        out.put(originCell, startTile);
        var queue = new ArrayDeque<Map.Entry<ThermalWall.Cell, BlockPos>>();
        queue.add(Map.entry(originCell, origin));
        int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!queue.isEmpty() && out.size() < ThermalWall.MAX_SPAN * ThermalWall.MAX_SPAN) {
            var cur = queue.remove();
            var c = cur.getKey();
            var p = cur.getValue();
            for (int[] step : steps) {
                int nu = c.u() + step[0], nv = c.v() + step[1];
                if (Math.abs(nu) >= ThermalWall.MAX_SPAN || Math.abs(nv) >= ThermalWall.MAX_SPAN) continue;
                var nextCell = new ThermalWall.Cell(nu, nv);
                if (out.containsKey(nextCell)) continue;
                BlockPos np = p.relative(right, step[0]).relative(down, step[1]);
                if (!level.hasChunkAt(np)) continue;
                if (level.getBlockEntity(np) instanceof Tile nt && !nt.isRemoved()
                    && nt.getBlockState().getValue(BlockStateProperties.FACING) == face) {
                    out.put(nextCell, nt);
                    queue.add(Map.entry(nextCell, np));
                }
            }
        }
        return out;
    }

    private record DeviceKey(UUID owner, String device) {}
    private static final class LevelCache {
        long tick = -1;
        final Map<DeviceKey, LeviathanFrame> frames = new HashMap<>();
        final Map<BlockPos, Long> lastSentPosTick = new HashMap<>();
    }
    private static final Map<ServerLevel, LevelCache> CACHE = new WeakHashMap<>();

    static void sample(ServerLevel level, Tile tile) {
        if (((level.getGameTime() + tile.getBlockPos().hashCode()) & 3) == 0) {
            sampleNow(level, tile, false);
        }
    }

    private static float readVal(UniversalLinkChannels ledger, ServerLevel level, UUID owner, String device, String metric, long now, float fallback) {
        IcsSignalBus.Reading r = ledger.deviceReading(level, owner, device, metric, now);
        if (r != null && r.value().isPresent()) {
            return (float) r.value().getAsDouble();
        }
        return fallback;
    }

    static void sampleNow(ServerLevel level, Tile tile, boolean force) {
        if (tile.owner == null || tile.device.isEmpty()) return;
        long now = level.getGameTime();
        LevelCache c = CACHE.computeIfAbsent(level, k -> new LevelCache());
        if (c.tick != now) {
            c.tick = now;
            c.frames.clear();
        }
        var key = new DeviceKey(tile.owner, tile.device);
        LeviathanFrame frame = c.frames.get(key);
        if (frame == null && !c.frames.containsKey(key)) {
            var ledger = UniversalLinkChannels.get(level);
            var devEntry = ledger.ownedDevice(tile.owner, tile.device);
            if (devEntry != null) {
                for (var target : devEntry.targets()) {
                    UniversalLinkChannels.observe(level, BlockPos.of(target.pos()));
                }
            }
            float rpm = readVal(ledger, level, tile.owner, tile.device, "rpm", now, Float.NaN);
            float trippedVal = readVal(ledger, level, tile.owner, tile.device, "tripped", now, Float.NaN);
            if (Float.isFinite(rpm) || Float.isFinite(trippedVal)) {
                if (!Float.isFinite(rpm)) rpm = 0f;
                float targetRpm = readVal(ledger, level, tile.owner, tile.device, "target_rpm", now, 0f);
                float opening = readVal(ledger, level, tile.owner, tile.device, "opening", now, 0f);
                float powerW = readVal(ledger, level, tile.owner, tile.device, "power_w", now, 0f);
                float shaftLoad = readVal(ledger, level, tile.owner, tile.device, "shaft_load", now, 0f);
                float steamFlow = readVal(ledger, level, tile.owner, tile.device, "steam_flow", now, 0f);
                float inletMb = readVal(ledger, level, tile.owner, tile.device, "inlet_mb", now, 0f);
                float inletCap = Math.max(1f, readVal(ledger, level, tile.owner, tile.device, "inlet_capacity_mb", now, 1000f));
                float exhaustMb = readVal(ledger, level, tile.owner, tile.device, "exhaust_mb", now, 0f);
                float exhaustCap = Math.max(1f, readVal(ledger, level, tile.owner, tile.device, "exhaust_capacity_mb", now, 1000f));
                int flags = 0;
                if ((Float.isFinite(trippedVal) ? trippedVal : 0f) >= 0.5f) flags |= 1;
                if (readVal(ledger, level, tile.owner, tile.device, "maintenance", now, 0f) >= 0.5f) flags |= 2;
                if (readVal(ledger, level, tile.owner, tile.device, "shaft_brake", now, 0f) >= 0.5f) flags |= 4;
                if (readVal(ledger, level, tile.owner, tile.device, "vent_inlet", now, 0f) >= 0.5f) flags |= 8;
                if (readVal(ledger, level, tile.owner, tile.device, "vent_exhaust", now, 0f) >= 0.5f) flags |= 16;
                frame = new LeviathanFrame(tile.owner, tile.device, now, rpm, targetRpm, opening, powerW,
                    shaftLoad, steamFlow, inletMb, inletCap, exhaustMb, exhaustCap, flags);
            }
            c.frames.put(key, frame);
        }
        if (frame == null) return;
        var pos = tile.getBlockPos();
        long prevTick = c.lastSentPosTick.getOrDefault(pos, Long.MIN_VALUE);
        if (!force && now - prevTick < 4) return;
        c.lastSentPosTick.put(pos, now);
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk != null) {
            NET.send(PacketDistributor.TRACKING_CHUNK.with(() -> chunk), frame);
        }
    }

    static final class Tile extends BlockEntity {
        UUID owner;
        String device = "";
        final List<Widget> widgets = new ArrayList<>();
        ThermalWall.Layout cachedLayout;
        long layoutTick = Long.MIN_VALUE;

        Tile(BlockPos p, BlockState s) { super(TYPE.get(), p, s); }

        boolean allowed(ServerPlayer p) {
            return p.serverLevel() == level && !p.isSpectator() && p.getAbilities().mayBuild
                && p.distanceToSqr(Vec3.atCenterOf(worldPosition)) <= 64
                && p.serverLevel().mayInteract(p, worldPosition)
                && (owner == null || owner.equals(p.getUUID()) || p.hasPermissions(2));
        }

        void sync() {
            setChanged();
            if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }

        private void writeView(CompoundTag tag) {
            if (owner != null) tag.putUUID("Owner", owner);
            if (!device.isEmpty()) tag.putString("Device", device);
            var list = new ListTag();
            for (Widget w : widgets) list.add(w.toNbt());
            tag.put("Widgets", list);
        }

        @Override public CompoundTag getUpdateTag() { var t = new CompoundTag(); writeView(t); return t; }
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
        @Override protected void saveAdditional(CompoundTag t) { super.saveAdditional(t); writeView(t); }

        @Override public void load(CompoundTag tag) {
            super.load(tag);
            owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
            device = tag.getString("Device");
            widgets.clear();
            boolean legacyControlFound = false;
            if (tag.contains("Widgets", Tag.TAG_LIST)) {
                var list = tag.getList("Widgets", Tag.TAG_COMPOUND);
                for (int i = 0; i < list.size(); i++) {
                    Widget w = Widget.fromNbt(list.getCompound(i));
                    if (w == null) legacyControlFound = true;
                    else widgets.add(w);
                }
            }
            if (legacyControlFound) {
                widgets.clear();
                widgets.addAll(defaultWidgets());
            }
            cachedLayout = null;
        }
    }
}
