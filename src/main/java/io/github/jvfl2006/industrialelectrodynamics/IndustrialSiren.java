package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.ics.IcsRorControl;
import io.github.jvfl2006.industrialelectrodynamics.ics.IcsServerTelemetry;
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

/** 3D Industrial Siren & Beacon with all 25 HBM alarm/siren sounds, Redstone/Rule triggers, Test Sound, and ACK mute. */
public final class IndustrialSiren extends Block implements EntityBlock {
    static final String ID = "industrial_siren";
    static final String[] SOUND_NAMES = {
        "HBM Regular Siren", "HBM Classic Siren", "HBM AMS Siren", "HBM Beep Siren",
        "HBM Sweep Siren", "HBM Strider Siren", "HBM Nostromo", "HBM Air Raid",
        "HBM Klaxon", "HBM FO Klaxon A", "HBM FO Klaxon B", "HBM EAS Alarm",
        "HBM Hatch Alarm", "HBM Autopilot", "HBM Blast Door", "HBM APC Loop",
        "HBM APC Pass", "HBM Bank Alarm", "HBM Container", "HBM Razortrain",
        "HBM Chime", "HBM Siren Choir", "HBM Soyuz Alarm", "HBM Gambit",
        "HBM Train Horn"
    };

    static final RegistryObject<IndustrialSiren> BLOCK = LabRegistry.BLOCKS.register(ID, IndustrialSiren::new);
    static final RegistryObject<Item> ITEM = LabRegistry.ITEMS.register(ID, () -> new BlockItem(BLOCK.get(), new Item.Properties()));
    static final RegistryObject<BlockEntityType<Tile>> TYPE = LabRegistry.ENTITIES.register(ID,
        () -> BlockEntityType.Builder.of(Tile::new, BLOCK.get()).build(null));

    private static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(IndustrialElectrodynamics.MOD_ID, "industrial_siren"), () -> "1", "1"::equals, "1"::equals);

    record OpenSiren(
        BlockPos pos, int soundIdx, int colorIdx, boolean redstoneEnabled, boolean ruleEnabled,
        String device, String metric, boolean geq, double threshold,
        boolean active, boolean muted, List<String> devices, List<String> metrics
    ) {
        static OpenSiren read(FriendlyByteBuf b) {
            BlockPos p = b.readBlockPos();
            int s = b.readVarInt(), c = b.readVarInt();
            boolean rs = b.readBoolean(), re = b.readBoolean();
            String d = b.readUtf(32), m = b.readUtf(48);
            boolean g = b.readBoolean(); double t = b.readDouble();
            boolean a = b.readBoolean(), mu = b.readBoolean();
            return new OpenSiren(p, s, c, rs, re, d, m, g, t, a, mu, readList(b, 128, 32), readList(b, 128, 48));
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(pos);
            b.writeVarInt(soundIdx); b.writeVarInt(colorIdx);
            b.writeBoolean(redstoneEnabled); b.writeBoolean(ruleEnabled);
            b.writeUtf(device, 32); b.writeUtf(metric, 48);
            b.writeBoolean(geq); b.writeDouble(threshold);
            b.writeBoolean(active); b.writeBoolean(muted);
            writeList(b, devices, 128, 32); writeList(b, metrics, 128, 48);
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

    record SirenAction(
        BlockPos pos, int mode, int soundIdx, int colorIdx, boolean redstoneEnabled, boolean ruleEnabled,
        String device, String metric, boolean geq, double threshold
    ) {
        static final int SAVE = 0, TEST = 1, ACK = 2, QUERY = 3;
        static SirenAction read(FriendlyByteBuf b) {
            return new SirenAction(
                b.readBlockPos(), b.readVarInt(), b.readVarInt(), b.readVarInt(),
                b.readBoolean(), b.readBoolean(), b.readUtf(32), b.readUtf(48),
                b.readBoolean(), b.readDouble()
            );
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(pos); b.writeVarInt(mode); b.writeVarInt(soundIdx); b.writeVarInt(colorIdx);
            b.writeBoolean(redstoneEnabled); b.writeBoolean(ruleEnabled);
            b.writeUtf(device, 32); b.writeUtf(metric, 48);
            b.writeBoolean(geq); b.writeDouble(threshold);
        }
    }

    static void init() {
        NET.registerMessage(0, OpenSiren.class, OpenSiren::put, OpenSiren::read,
            (m, c) -> {
                var ctx = c.get();
                ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> IndustrialSirenClient.open(m)));
                ctx.setPacketHandled(true);
            }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        NET.registerMessage(1, SirenAction.class, SirenAction::put, SirenAction::read,
            IndustrialSiren::onAction, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    static void sendAction(SirenAction action) { NET.sendToServer(action); }

    private static void onAction(SirenAction msg, Supplier<NetworkEvent.Context> supplier) {
        var ctx = supplier.get();
        ctx.enqueueWork(() -> {
            var sp = ctx.getSender();
            if (sp == null || !sp.serverLevel().hasChunkAt(msg.pos())) return;
            var level = sp.serverLevel();
            if (!(level.getBlockEntity(msg.pos()) instanceof Tile tile) || !tile.allowed(sp)) return;
            UUID who = tile.owner != null ? tile.owner : sp.getUUID();
            switch (msg.mode()) {
                case SirenAction.SAVE -> {
                    tile.owner = who;
                    tile.soundIdx = Math.max(0, Math.min(ElectricalSounds.SIRENS.size() - 1, msg.soundIdx()));
                    tile.colorIdx = Math.max(0, Math.min(PanelLayout.ACCENTS.length - 1, msg.colorIdx()));
                    tile.redstoneEnabled = msg.redstoneEnabled();
                    tile.ruleEnabled = msg.ruleEnabled();
                    tile.device = msg.device().trim();
                    tile.metric = msg.metric().trim();
                    tile.geq = msg.geq();
                    tile.threshold = Double.isFinite(msg.threshold()) ? msg.threshold() : 85.0;
                    tile.sync();
                    sp.displayClientMessage(Component.translatable("ied.mp.saved"), true);
                }
                case SirenAction.TEST -> {
                    int idx = Math.max(0, Math.min(ElectricalSounds.SIRENS.size() - 1, msg.soundIdx()));
                    tile.playSoundIndex(level, idx);
                }
                case SirenAction.ACK -> {
                    tile.muted = true;
                    tile.sync();
                    sendOpen(sp, tile, null);
                }
                case SirenAction.QUERY -> sendOpen(sp, tile, msg.device());
                default -> {}
            }
        });
        ctx.setPacketHandled(true);
    }

    private static void sendOpen(ServerPlayer sp, Tile tile, String overrideDevice) {
        UUID who = tile.owner != null ? tile.owner : sp.getUUID();
        var state = UniversalLinkChannels.get(sp.serverLevel());
        var devs = state.ownedDevices(who);
        String dev = overrideDevice != null ? overrideDevice.trim() : tile.device;
        List<String> mets = List.of();
        if (!dev.isEmpty() && UniversalLinkChannels.validName(dev)) {
            mets = state.inspectDevice(sp.serverLevel(), who, dev).metrics();
        }
        NET.send(PacketDistributor.PLAYER.with(() -> sp), new OpenSiren(
            tile.getBlockPos(), tile.soundIdx, tile.colorIdx, tile.redstoneEnabled, tile.ruleEnabled,
            dev, tile.metric, tile.geq, tile.threshold, tile.active, tile.muted, devs, mets
        ));
    }

    private IndustrialSiren() {
        super(BlockBehaviour.Properties.of().strength(2.5f).sound(SoundType.METAL).noOcclusion());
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
            if (entity instanceof Tile tile) tile.tickServer((ServerLevel) level);
        };
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState s, LivingEntity by, ItemStack stack) {
        if (!level.isClientSide && by instanceof Player player && level.getBlockEntity(pos) instanceof Tile tile) {
            tile.owner = player.getUUID();
            tile.colorIdx = 3; // Red default
            tile.sync();
        }
    }

    @Override public InteractionResult use(BlockState s, Level l, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (l.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp) || !(l.getBlockEntity(pos) instanceof Tile tile) || !tile.allowed(sp)) {
            return InteractionResult.FAIL;
        }
        sendOpen(sp, tile, null);
        return InteractionResult.CONSUME;
    }

    public static void observe(ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof Tile tile) || tile.isRemoved()) return;
        var bus = IcsServerTelemetry.bus(level);
        long now = level.getGameTime();
        bus.publish(IcsServerTelemetry.key(level, pos, "active"), now, tile.active ? 1.0 : 0.0, "bool");
        bus.publish(IcsServerTelemetry.key(level, pos, "muted"), now, tile.muted ? 1.0 : 0.0, "bool");
    }

    public static List<IcsRorControl.CommandSpec> commands(BlockEntity entity) {
        if (!(entity instanceof Tile)) return List.of();
        return List.of(
            new IcsRorControl.CommandSpec("ack", "", "FUN:ack"),
            new IcsRorControl.CommandSpec("test", "", "FUN:test")
        );
    }

    public static IcsRorControl.ExecutionResult execute(ServerLevel level, BlockEntity entity, String cmd) {
        if (!(entity instanceof Tile tile)) return new IcsRorControl.ExecutionResult(false, "Not a siren");
        return switch (cmd) {
            case "ack" -> { tile.muted = true; tile.sync(); yield new IcsRorControl.ExecutionResult(true, "ACK OK"); }
            case "test" -> { tile.playSoundIndex(level, tile.soundIdx); yield new IcsRorControl.ExecutionResult(true, "TEST SOUND"); }
            default -> new IcsRorControl.ExecutionResult(false, "Unknown command");
        };
    }

    static final class Tile extends BlockEntity {
        UUID owner;
        int soundIdx = 0, colorIdx = 3;
        boolean redstoneEnabled = true, ruleEnabled = false, geq = true;
        String device = "", metric = "";
        double threshold = 85.0;
        boolean active, muted;
        private long lastSoundTick = Long.MIN_VALUE;

        Tile(BlockPos p, BlockState s) {
            super(TYPE.get(), p, s);
        }

        void playSoundIndex(ServerLevel level, int idx) {
            int safe = Math.max(0, Math.min(ElectricalSounds.SIRENS.size() - 1, idx));
            level.playSound(null, worldPosition, ElectricalSounds.SIRENS.get(safe).get(), SoundSource.BLOCKS, 1.4f, 1.0f);
        }

        void tickServer(ServerLevel level) {
            long now = level.getGameTime();
            if (((now + worldPosition.hashCode()) & 3) != 0) return;

            boolean triggered = redstoneEnabled && level.hasNeighborSignal(worldPosition);
            if (!triggered && ruleEnabled && owner != null && !device.isEmpty() && !metric.isEmpty()) {
                var r = UniversalLinkChannels.get(level).deviceReading(level, owner, device, metric, now);
                if (r != null && r.value().isPresent()) {
                    double v = r.value().getAsDouble();
                    triggered = geq ? v >= threshold : v <= threshold;
                }
            }

            if (triggered != active) {
                active = triggered;
                if (!active) muted = false; // auto-reset mute when condition clears
                sync();
            }

            if (active && !muted && (lastSoundTick == Long.MIN_VALUE || now - lastSoundTick >= 34)) {
                lastSoundTick = now;
                playSoundIndex(level, soundIdx);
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
            tag.putInt("SoundIdx", soundIdx);
            tag.putInt("ColorIdx", colorIdx);
            tag.putBoolean("Redstone", redstoneEnabled);
            tag.putBoolean("RuleOn", ruleEnabled);
            if (!device.isEmpty()) tag.putString("Device", device);
            if (!metric.isEmpty()) tag.putString("Metric", metric);
            tag.putBoolean("Geq", geq);
            tag.putDouble("Threshold", threshold);
            tag.putBoolean("Active", active);
            tag.putBoolean("Muted", muted);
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
            soundIdx = Math.max(0, Math.min(ElectricalSounds.SIRENS.size() - 1, tag.getInt("SoundIdx")));
            colorIdx = Math.max(0, Math.min(PanelLayout.ACCENTS.length - 1, tag.contains("ColorIdx") ? tag.getInt("ColorIdx") : 3));
            redstoneEnabled = !tag.contains("Redstone") || tag.getBoolean("Redstone");
            ruleEnabled = tag.getBoolean("RuleOn");
            device = tag.getString("Device");
            metric = tag.getString("Metric");
            geq = !tag.contains("Geq") || tag.getBoolean("Geq");
            threshold = tag.contains("Threshold") ? tag.getDouble("Threshold") : 85.0;
            active = tag.getBoolean("Active");
            muted = tag.getBoolean("Muted");
        }
    }
}
