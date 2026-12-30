package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.ics.IcsRorControl;
import io.github.jvfl2006.industrialelectrodynamics.ics.IcsServerTelemetry;
import io.github.jvfl2006.industrialelectrodynamics.ics.IcsSignalBus;
import io.github.jvfl2006.industrialelectrodynamics.ics.UniversalLinkChannels;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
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

/** 3D Reactor Protection Relay (Auto-SCRAM) with 4 configurable rules, Bypass/Test/Reset, and Redstone siren output. */
public final class ProtectionRelay extends Block implements EntityBlock {
    static final String ID = "reactor_protection_relay";
    static final int MAX_RULES = 4;

    static final RegistryObject<ProtectionRelay> BLOCK = LabRegistry.BLOCKS.register(ID, ProtectionRelay::new);
    static final RegistryObject<Item> ITEM = LabRegistry.ITEMS.register(ID, () -> new BlockItem(BLOCK.get(), new Item.Properties()));
    static final RegistryObject<BlockEntityType<Tile>> TYPE = LabRegistry.ENTITIES.register(ID,
        () -> BlockEntityType.Builder.of(Tile::new, BLOCK.get()).build(null));

    private static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(IndustrialElectrodynamics.MOD_ID, "protection_relay"), () -> "2", "2"::equals, "2"::equals);

    record Rule(boolean enabled, String device, String metric, boolean geq, double threshold) {
        static final Rule EMPTY = new Rule(false, "", "", true, 85.0);
        boolean matches(double value) {
            return enabled && Double.isFinite(value) && (geq ? value >= threshold : value <= threshold);
        }
    }

    record OpenRelay(
        BlockPos pos, boolean armed, boolean bypassed, boolean tripped, int trippedMask,
        String outDevice, String outCommand, List<Rule> rules, List<String> devices
    ) {
        static OpenRelay read(FriendlyByteBuf b) {
            BlockPos p = b.readBlockPos();
            boolean a = b.readBoolean(), by = b.readBoolean(), tr = b.readBoolean();
            int mask = b.readVarInt();
            String od = b.readUtf(32), oc = b.readUtf(64);
            var rs = new ArrayList<Rule>(MAX_RULES);
            for (int i = 0; i < MAX_RULES; i++) {
                rs.add(new Rule(b.readBoolean(), b.readUtf(32), b.readUtf(48), b.readBoolean(), b.readDouble()));
            }
            int dc = Math.min(128, b.readVarInt());
            var ds = new ArrayList<String>(dc);
            for (int i = 0; i < dc; i++) ds.add(b.readUtf(32));
            return new OpenRelay(p, a, by, tr, mask, od, oc, List.copyOf(rs), List.copyOf(ds));
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(pos);
            b.writeBoolean(armed); b.writeBoolean(bypassed); b.writeBoolean(tripped);
            b.writeVarInt(trippedMask);
            b.writeUtf(outDevice, 32); b.writeUtf(outCommand, 64);
            for (int i = 0; i < MAX_RULES; i++) {
                Rule r = i < rules.size() ? rules.get(i) : Rule.EMPTY;
                b.writeBoolean(r.enabled()); b.writeUtf(r.device(), 32); b.writeUtf(r.metric(), 48);
                b.writeBoolean(r.geq()); b.writeDouble(r.threshold());
            }
            int dc = Math.min(128, devices.size());
            b.writeVarInt(dc);
            for (int i = 0; i < dc; i++) b.writeUtf(devices.get(i), 32);
        }
    }

    record RelayAction(BlockPos pos, int mode, String outDevice, String outCommand, List<Rule> rules) {
        static final int SAVE = 0, ARM = 1, BYPASS = 2, RESET = 3, TEST = 4;
        static RelayAction read(FriendlyByteBuf b) {
            BlockPos p = b.readBlockPos();
            int m = b.readVarInt();
            String od = b.readUtf(32), oc = b.readUtf(64);
            var rs = new ArrayList<Rule>(MAX_RULES);
            for (int i = 0; i < MAX_RULES; i++) {
                rs.add(new Rule(b.readBoolean(), b.readUtf(32), b.readUtf(48), b.readBoolean(), b.readDouble()));
            }
            return new RelayAction(p, m, od, oc, List.copyOf(rs));
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(pos); b.writeVarInt(mode);
            b.writeUtf(outDevice, 32); b.writeUtf(outCommand, 64);
            for (int i = 0; i < MAX_RULES; i++) {
                Rule r = i < rules.size() ? rules.get(i) : Rule.EMPTY;
                b.writeBoolean(r.enabled()); b.writeUtf(r.device(), 32); b.writeUtf(r.metric(), 48);
                b.writeBoolean(r.geq()); b.writeDouble(r.threshold());
            }
        }
    }

    record QueryDevice(BlockPos pos, String device) {
        QueryDevice(FriendlyByteBuf b) { this(b.readBlockPos(), b.readUtf(32)); }
        void put(FriendlyByteBuf b) { b.writeBlockPos(pos); b.writeUtf(device, 32); }
    }

    record DeviceCaps(String device, List<String> metrics, List<String> actions) {
        static DeviceCaps read(FriendlyByteBuf b) {
            return new DeviceCaps(b.readUtf(32), readList(b, 128, 48), readList(b, 128, 64));
        }
        void put(FriendlyByteBuf b) {
            b.writeUtf(device, 32);
            writeList(b, metrics, 128, 48); writeList(b, actions, 128, 64);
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

    static void init() {
        NET.registerMessage(0, OpenRelay.class, OpenRelay::put, OpenRelay::read,
            (m, c) -> {
                var ctx = c.get();
                ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ProtectionRelayClient.open(m)));
                ctx.setPacketHandled(true);
            }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        NET.registerMessage(1, RelayAction.class, RelayAction::put, RelayAction::read,
            ProtectionRelay::onAction, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        NET.registerMessage(2, QueryDevice.class, QueryDevice::put, QueryDevice::new,
            ProtectionRelay::onQuery, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        NET.registerMessage(3, DeviceCaps.class, DeviceCaps::put, DeviceCaps::read,
            (m, c) -> {
                var ctx = c.get();
                ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ProtectionRelayClient.caps(m)));
                ctx.setPacketHandled(true);
            }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    static void sendAction(RelayAction action) { NET.sendToServer(action); }
    static void queryDevice(BlockPos pos, String device) { NET.sendToServer(new QueryDevice(pos, device == null ? "" : device)); }

    private static void onQuery(QueryDevice msg, Supplier<NetworkEvent.Context> supplier) {
        var ctx = supplier.get();
        ctx.enqueueWork(() -> {
            var sp = ctx.getSender();
            if (sp == null || !sp.serverLevel().hasChunkAt(msg.pos())) return;
            if (!(sp.serverLevel().getBlockEntity(msg.pos()) instanceof Tile tile) || !tile.allowed(sp)) return;
            sendCaps(sp, tile, msg.device());
        });
        ctx.setPacketHandled(true);
    }

    private static void sendCaps(ServerPlayer sp, Tile tile, String device) {
        UUID who = tile.owner != null ? tile.owner : sp.getUUID();
        String dev = device == null ? "" : device.trim();
        if (!dev.isEmpty() && UniversalLinkChannels.validName(dev)) {
            var caps = UniversalLinkChannels.get(sp.serverLevel()).inspectDevice(sp.serverLevel(), who, dev);
            NET.send(PacketDistributor.PLAYER.with(() -> sp),
                new DeviceCaps(dev, caps.metrics(), IcsRorControl.presetActions(caps.commands())));
        } else {
            NET.send(PacketDistributor.PLAYER.with(() -> sp), new DeviceCaps("", List.of(), List.of()));
        }
    }

    private static void onAction(RelayAction msg, Supplier<NetworkEvent.Context> supplier) {
        var ctx = supplier.get();
        ctx.enqueueWork(() -> {
            var sp = ctx.getSender();
            if (sp == null || !sp.serverLevel().hasChunkAt(msg.pos())) return;
            var level = sp.serverLevel();
            if (!(level.getBlockEntity(msg.pos()) instanceof Tile tile) || !tile.allowed(sp)) return;
            UUID who = tile.owner != null ? tile.owner : sp.getUUID();
            switch (msg.mode()) {
                case RelayAction.SAVE -> {
                    tile.owner = who;
                    tile.outDevice = msg.outDevice().trim();
                    tile.outCommand = msg.outCommand().trim();
                    for (int i = 0; i < MAX_RULES; i++) {
                        tile.rules[i] = i < msg.rules().size() ? msg.rules().get(i) : Rule.EMPTY;
                    }
                    tile.sync();
                    sp.displayClientMessage(Component.translatable("ied.mp.saved"), true);
                }
                case RelayAction.ARM -> { tile.setArmed(!tile.armed); sendOpen(sp, tile); }
                case RelayAction.BYPASS -> { tile.setBypassed(!tile.bypassed); sendOpen(sp, tile); }
                case RelayAction.RESET -> { tile.resetTrip(level); sendOpen(sp, tile); }
                case RelayAction.TEST -> { tile.triggerTrip(level, 0x0f, false); sendOpen(sp, tile); }
                default -> {}
            }
        });
        ctx.setPacketHandled(true);
    }

    private static void sendOpen(ServerPlayer sp, Tile tile) {
        UUID who = tile.owner != null ? tile.owner : sp.getUUID();
        var devs = UniversalLinkChannels.get(sp.serverLevel()).ownedDevices(who);
        NET.send(PacketDistributor.PLAYER.with(() -> sp),
            new OpenRelay(tile.getBlockPos(), tile.armed, tile.bypassed, tile.tripped, tile.trippedMask,
                tile.outDevice, tile.outCommand, List.of(tile.rules), devs));
        String initial = !tile.rules[0].device().isEmpty() ? tile.rules[0].device() : tile.outDevice;
        if (!initial.isEmpty()) sendCaps(sp, tile, initial);
    }

    private ProtectionRelay() {
        super(BlockBehaviour.Properties.of().strength(3.0f).sound(SoundType.METAL).noOcclusion());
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
        return (level.getBlockEntity(pos) instanceof Tile tile && tile.tripped) ? 15 : 0;
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        if (l.isClientSide || t != TYPE.get()) return null;
        return (level, pos, state, entity) -> {
            if (entity instanceof Tile tile) tile.tickServer((ServerLevel) level);
        };
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState s, LivingEntity by, ItemStack stack) {
        if (!level.isClientSide && by instanceof Player player && level.getBlockEntity(pos) instanceof Tile tile) {
            tile.owner = player.getUUID();
            tile.sync();
        }
    }

    @Override public InteractionResult use(BlockState s, Level l, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (l.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp) || !(l.getBlockEntity(pos) instanceof Tile tile) || !tile.allowed(sp)) {
            return InteractionResult.FAIL;
        }
        var ed = KeypadSecurity.canEdit(sp.serverLevel(), pos);
        if (!ed.allowed()) {
            l.playSound(null, pos, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.7f, 0.6f);
            sp.displayClientMessage(Component.literal(ed.reason()), true);
            return InteractionResult.CONSUME;
        }
        sendOpen(sp, tile);
        return InteractionResult.CONSUME;
    }

    /** Exposes relay state to UniversalLinkChannels without touching electrical solver. */
    public static void observe(ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof Tile tile) || tile.isRemoved()) return;
        var bus = IcsServerTelemetry.bus(level);
        long now = level.getGameTime();
        bus.publish(IcsServerTelemetry.key(level, pos, "armed"), now, tile.armed ? 1.0 : 0.0, "bool");
        bus.publish(IcsServerTelemetry.key(level, pos, "tripped"), now, tile.tripped ? 1.0 : 0.0, "bool");
        bus.publish(IcsServerTelemetry.key(level, pos, "bypassed"), now, tile.bypassed ? 1.0 : 0.0, "bool");
        bus.publish(IcsServerTelemetry.key(level, pos, "rules_tripped"), now, Integer.bitCount(tile.trippedMask), "");
    }

    public static List<IcsRorControl.CommandSpec> commands(BlockEntity entity) {
        if (!(entity instanceof Tile)) return List.of();
        return List.of(
            new IcsRorControl.CommandSpec("arm", "1|0", "FUN:arm!1|0"),
            new IcsRorControl.CommandSpec("bypass", "1|0", "FUN:bypass!1|0"),
            new IcsRorControl.CommandSpec("reset", "", "FUN:reset"),
            new IcsRorControl.CommandSpec("test_trip", "", "FUN:test_trip")
        );
    }

    public static IcsRorControl.ExecutionResult execute(ServerLevel level, BlockEntity entity, String cmd, String[] params) {
        if (!(entity instanceof Tile tile)) return new IcsRorControl.ExecutionResult(false, "Not a protection relay");
        boolean on = params != null && params.length > 0 && ("1".equals(params[0].trim()) || "on".equalsIgnoreCase(params[0].trim()));
        return switch (cmd) {
            case "arm" -> { tile.setArmed(params == null || params.length == 0 || on); yield new IcsRorControl.ExecutionResult(true, tile.armed ? "ARMED" : "DISARMED"); }
            case "bypass" -> { tile.setBypassed(params != null && params.length > 0 ? on : !tile.bypassed); yield new IcsRorControl.ExecutionResult(true, tile.bypassed ? "BYPASSED" : "NORMAL"); }
            case "reset" -> { tile.resetTrip(level); yield new IcsRorControl.ExecutionResult(true, "RESET OK"); }
            case "test_trip" -> { tile.triggerTrip(level, 0x0f, false); yield new IcsRorControl.ExecutionResult(true, "TEST TRIP"); }
            default -> new IcsRorControl.ExecutionResult(false, "Unknown command");
        };
    }

    static final class Tile extends BlockEntity {
        UUID owner;
        boolean armed = true, bypassed, tripped;
        int trippedMask;
        String outDevice = "", outCommand = "rbmk_az5";
        final Rule[] rules = {Rule.EMPTY, Rule.EMPTY, Rule.EMPTY, Rule.EMPTY};
        private final int[] confirm = new int[MAX_RULES];

        Tile(BlockPos p, BlockState s) {
            super(TYPE.get(), p, s);
        }

        void setArmed(boolean value) {
            armed = value;
            sync();
        }

        void setBypassed(boolean value) {
            bypassed = value;
            sync();
        }

        void resetTrip(ServerLevel level) {
            tripped = false;
            trippedMask = 0;
            Arrays.fill(confirm, 0);
            sync();
            level.updateNeighborsAt(worldPosition, ProtectionRelay.BLOCK.get());
            level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.45f, 1.2f);
        }

        void triggerTrip(ServerLevel level, int mask, boolean dispatchOutput) {
            tripped = true;
            trippedMask |= mask;
            sync();
            level.updateNeighborsAt(worldPosition, ProtectionRelay.BLOCK.get());
            level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_PLING.get(), SoundSource.BLOCKS, 0.8f, 0.5f);
            if (dispatchOutput && owner != null && !outDevice.isEmpty() && !outCommand.isEmpty()) {
                UniversalLinkChannels.get(level).dispatchDeviceControl(level, owner, outDevice, outCommand, "1");
            }
        }

        void tickServer(ServerLevel level) {
            if (((level.getGameTime() + worldPosition.hashCode()) & 3) != 0) return;
            if (!armed || bypassed || tripped || owner == null) return;
            var ledger = UniversalLinkChannels.get(level);
            long now = level.getGameTime();
            int hitMask = 0;
            for (int i = 0; i < MAX_RULES; i++) {
                Rule r = rules[i];
                if (!r.enabled() || r.device().isEmpty() || r.metric().isEmpty()) {
                    confirm[i] = 0;
                    continue;
                }
                var reading = ledger.deviceReading(level, owner, r.device(), r.metric(), now);
                if (reading != null && reading.value().isPresent() && r.matches(reading.value().getAsDouble())) {
                    confirm[i]++;
                    if (confirm[i] >= 2) hitMask |= (1 << i);
                } else {
                    confirm[i] = 0;
                }
            }
            if (hitMask != 0) {
                triggerTrip(level, hitMask, true);
            }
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
            tag.putBoolean("Armed", armed);
            tag.putBoolean("Bypassed", bypassed);
            tag.putBoolean("Tripped", tripped);
            tag.putInt("TrippedMask", trippedMask);
            tag.putString("OutDevice", outDevice);
            tag.putString("OutCommand", outCommand);
            var list = new ListTag();
            for (Rule r : rules) {
                var rt = new CompoundTag();
                rt.putBoolean("On", r.enabled());
                rt.putString("Dev", r.device());
                rt.putString("Met", r.metric());
                rt.putBoolean("Geq", r.geq());
                rt.putDouble("Thr", r.threshold());
                list.add(rt);
            }
            tag.put("Rules", list);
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
            armed = !tag.contains("Armed") || tag.getBoolean("Armed");
            bypassed = tag.getBoolean("Bypassed");
            tripped = tag.getBoolean("Tripped");
            trippedMask = tag.getInt("TrippedMask");
            outDevice = tag.getString("OutDevice");
            outCommand = tag.contains("OutCommand") ? tag.getString("OutCommand") : "rbmk_az5";
            var list = tag.getList("Rules", Tag.TAG_COMPOUND);
            for (int i = 0; i < MAX_RULES; i++) {
                if (i < list.size() && list.get(i) instanceof CompoundTag rt) {
                    rules[i] = new Rule(rt.getBoolean("On"), rt.getString("Dev"), rt.getString("Met"),
                        !rt.contains("Geq") || rt.getBoolean("Geq"), rt.getDouble("Thr"));
                } else {
                    rules[i] = Rule.EMPTY;
                }
            }
        }
    }
}
