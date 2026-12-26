package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.StartupSequencerLogic.*;
import static io.github.jvfl2006.industrialelectrodynamics.StartupSequencerLogic.MAX_STAGES;
import io.github.jvfl2006.industrialelectrodynamics.ics.IcsRorControl;
import io.github.jvfl2006.industrialelectrodynamics.ics.IcsServerTelemetry;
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

/** Modular multi-block Startup Sequencer & Permissive Interlock system with Master Key, LOTO, Self-Test, Hot Restart, and Audit Log. */
public final class StartupSequencer {
    private StartupSequencer() {}

    public static final String ID_MASTER = "sequencer_master_console";
    public static final String ID_STAGE = "sequencer_stage_module";

    static final RegistryObject<MasterBlock> MASTER_BLOCK = LabRegistry.BLOCKS.register(ID_MASTER, MasterBlock::new);
    static final RegistryObject<Item> MASTER_ITEM = LabRegistry.ITEMS.register(ID_MASTER, () -> new BlockItem(MASTER_BLOCK.get(), new Item.Properties()));
    static final RegistryObject<BlockEntityType<MasterTile>> MASTER_TYPE = LabRegistry.ENTITIES.register(ID_MASTER,
        () -> BlockEntityType.Builder.of(MasterTile::new, MASTER_BLOCK.get()).build(null));

    static final RegistryObject<StageBlock> STAGE_BLOCK = LabRegistry.BLOCKS.register(ID_STAGE, StageBlock::new);
    static final RegistryObject<Item> STAGE_ITEM = LabRegistry.ITEMS.register(ID_STAGE, () -> new BlockItem(STAGE_BLOCK.get(), new Item.Properties()));
    static final RegistryObject<BlockEntityType<StageTile>> STAGE_TYPE = LabRegistry.ENTITIES.register(ID_STAGE,
        () -> BlockEntityType.Builder.of(StageTile::new, STAGE_BLOCK.get()).build(null));

    private static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(IndustrialElectrodynamics.MOD_ID, "startup_sequencer"), () -> "2", "2"::equals, "2"::equals);

    public record InterlockResult(boolean released, String blocker) {}

    public static InterlockResult checkInterlock(ServerLevel level, BlockPos masterPos) {
        if (level == null || masterPos == null || !level.hasChunkAt(masterPos)) {
            return new InterlockResult(false, "Console Mestre offline");
        }
        if (!(level.getBlockEntity(masterPos) instanceof MasterTile master)) {
            return new InterlockResult(false, "Console Mestre não encontrado");
        }
        if (master.lotoLockout) {
            return new InterlockResult(false, "LOTO ATIVO (Em manutenção)");
        }
        if (master.masterReleased && master.masterPermissive) {
            return new InterlockResult(true, "");
        }
        String reason = master.blockingReason.isEmpty() ? "Sequência de partida pendente" : master.blockingReason;
        return new InterlockResult(false, reason);
    }

    public static List<BlockPos> findNearbyMasters(ServerLevel level, BlockPos origin, int radius) {
        var found = new ArrayList<BlockPos>();
        if (level == null || origin == null) return found;
        int r = Math.min(32, Math.max(4, radius));
        BlockPos min = origin.offset(-r, -8, -r);
        BlockPos max = origin.offset(r, 8, r);
        for (BlockPos p : BlockPos.betweenClosed(min, max)) {
            if (level.hasChunkAt(p) && level.getBlockEntity(p) instanceof MasterTile) {
                found.add(p.immutable());
                if (found.size() >= 16) break;
            }
        }
        return found;
    }

    /** Called by IndustrialKeypad when a valid authorization PIN is entered. */
    public static void notifyPinAuthorized(ServerLevel level, BlockPos keypadPos, String playerName) {
        for (BlockPos p : findNearbyMasters(level, keypadPos, 16)) {
            if (level.getBlockEntity(p) instanceof MasterTile master) {
                master.pinAuthorizedUntil = level.getGameTime() + 1200; // 60s window
                master.log(level, playerName, "PIN autorizado no teclado");
                master.sync();
            }
        }
    }

    // -------------------------------------------------------------------------
    // Network Packets
    // -------------------------------------------------------------------------

    record StageSummary(int index, String label, String device, String metric, StageState state,
                        double value, boolean hasValue, int holdTicks, int requiredTicks) {}

    record OpenMaster(BlockPos pos, String linkedDevice, boolean sequentialMode, boolean hotRestartMode,
                      boolean lotoLockout, boolean selfTestDone, boolean masterPermissive,
                      boolean masterReleased, String boundKeySerial, String blockingReason,
                      int windowSecondsLeft, List<StageSummary> stages, List<String> devices, List<String> auditLog) {
        static OpenMaster read(FriendlyByteBuf b) {
            BlockPos pos = b.readBlockPos();
            String dev = b.readUtf(32);
            boolean seq = b.readBoolean(), hot = b.readBoolean(), loto = b.readBoolean(), stOk = b.readBoolean();
            boolean perm = b.readBoolean(), rel = b.readBoolean();
            String keySer = b.readUtf(24), blk = b.readUtf(96);
            int win = b.readVarInt();
            int sc = Math.min(MAX_STAGES, b.readVarInt());
            var st = new ArrayList<StageSummary>(sc);
            for (int i = 0; i < sc; i++) {
                st.add(new StageSummary(b.readVarInt(), b.readUtf(32), b.readUtf(32), b.readUtf(48),
                    b.readEnum(StageState.class), b.readDouble(), b.readBoolean(), b.readVarInt(), b.readVarInt()));
            }
            int dc = Math.min(128, b.readVarInt());
            var ds = new ArrayList<String>(dc);
            for (int i = 0; i < dc; i++) ds.add(b.readUtf(32));
            int lc = Math.min(10, b.readVarInt());
            var logs = new ArrayList<String>(lc);
            for (int i = 0; i < lc; i++) logs.add(b.readUtf(96));
            return new OpenMaster(pos, dev, seq, hot, loto, stOk, perm, rel, keySer, blk, win, List.copyOf(st), List.copyOf(ds), List.copyOf(logs));
        }

        void put(FriendlyByteBuf b) {
            b.writeBlockPos(pos);
            b.writeUtf(linkedDevice, 32);
            b.writeBoolean(sequentialMode); b.writeBoolean(hotRestartMode);
            b.writeBoolean(lotoLockout); b.writeBoolean(selfTestDone);
            b.writeBoolean(masterPermissive); b.writeBoolean(masterReleased);
            b.writeUtf(boundKeySerial, 24); b.writeUtf(blockingReason, 96);
            b.writeVarInt(windowSecondsLeft);
            b.writeVarInt(stages.size());
            for (var s : stages) {
                b.writeVarInt(s.index()); b.writeUtf(s.label(), 32); b.writeUtf(s.device(), 32); b.writeUtf(s.metric(), 48);
                b.writeEnum(s.state()); b.writeDouble(s.value()); b.writeBoolean(s.hasValue());
                b.writeVarInt(s.holdTicks()); b.writeVarInt(s.requiredTicks());
            }
            int dc = Math.min(128, devices.size());
            b.writeVarInt(dc);
            for (int i = 0; i < dc; i++) b.writeUtf(devices.get(i), 32);
            int lc = Math.min(10, auditLog.size());
            b.writeVarInt(lc);
            for (int i = 0; i < lc; i++) b.writeUtf(auditLog.get(i), 96);
        }
    }

    record MasterAction(BlockPos pos, int mode, String linkedDevice, boolean sequentialMode, boolean hotRestartMode) {
        static final int SAVE = 0, AUTO_DETECT = 1, LAMP_TEST = 2, RESET = 3, RELEASE = 4, TOGGLE_LOTO = 5;
        MasterAction(FriendlyByteBuf b) { this(b.readBlockPos(), b.readVarInt(), b.readUtf(32), b.readBoolean(), b.readBoolean()); }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(pos); b.writeVarInt(mode); b.writeUtf(linkedDevice, 32);
            b.writeBoolean(sequentialMode); b.writeBoolean(hotRestartMode);
        }
    }

    record OpenStage(BlockPos pos, BlockPos masterPos, int stageIdx, StageConfig cfg, List<String> devices) {
        static OpenStage read(FriendlyByteBuf b) {
            BlockPos pos = b.readBlockPos();
            boolean hasM = b.readBoolean();
            BlockPos mPos = hasM ? b.readBlockPos() : null;
            int idx = b.readVarInt();
            var cfg = new StageConfig(b.readBoolean(), b.readUtf(32), b.readUtf(32), b.readUtf(48),
                b.readEnum(CompareOp.class), b.readDouble(), b.readVarInt());
            int dc = Math.min(128, b.readVarInt());
            var ds = new ArrayList<String>(dc);
            for (int i = 0; i < dc; i++) ds.add(b.readUtf(32));
            return new OpenStage(pos, mPos, idx, cfg, List.copyOf(ds));
        }

        void put(FriendlyByteBuf b) {
            b.writeBlockPos(pos);
            b.writeBoolean(masterPos != null);
            if (masterPos != null) b.writeBlockPos(masterPos);
            b.writeVarInt(stageIdx);
            b.writeBoolean(cfg.enabled()); b.writeUtf(cfg.label(), 32); b.writeUtf(cfg.device(), 32); b.writeUtf(cfg.metric(), 48);
            b.writeEnum(cfg.op()); b.writeDouble(cfg.target()); b.writeVarInt(cfg.holdSeconds());
            int dc = Math.min(128, devices.size());
            b.writeVarInt(dc);
            for (int i = 0; i < dc; i++) b.writeUtf(devices.get(i), 32);
        }
    }

    record StageSave(BlockPos pos, StageConfig cfg) {
        StageSave(FriendlyByteBuf b) {
            this(b.readBlockPos(), new StageConfig(b.readBoolean(), b.readUtf(32), b.readUtf(32), b.readUtf(48),
                b.readEnum(CompareOp.class), b.readDouble(), b.readVarInt()));
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(pos);
            b.writeBoolean(cfg.enabled()); b.writeUtf(cfg.label(), 32); b.writeUtf(cfg.device(), 32); b.writeUtf(cfg.metric(), 48);
            b.writeEnum(cfg.op()); b.writeDouble(cfg.target()); b.writeVarInt(cfg.holdSeconds());
        }
    }

    record QueryStageDevice(BlockPos pos, String device) {
        QueryStageDevice(FriendlyByteBuf b) { this(b.readBlockPos(), b.readUtf(32)); }
        void put(FriendlyByteBuf b) { b.writeBlockPos(pos); b.writeUtf(device, 32); }
    }

    record StageDeviceCaps(BlockPos pos, String device, List<String> metrics) {
        static StageDeviceCaps read(FriendlyByteBuf b) {
            BlockPos p = b.readBlockPos(); String d = b.readUtf(32);
            int mc = Math.min(128, b.readVarInt()); var ms = new ArrayList<String>(mc);
            for (int i = 0; i < mc; i++) ms.add(b.readUtf(48));
            return new StageDeviceCaps(p, d, List.copyOf(ms));
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(pos); b.writeUtf(device, 32);
            int mc = Math.min(128, metrics.size()); b.writeVarInt(mc);
            for (int i = 0; i < mc; i++) b.writeUtf(metrics.get(i), 48);
        }
    }

    static void init() {
        NET.registerMessage(0, OpenMaster.class, OpenMaster::put, OpenMaster::read,
            (m, c) -> {
                var ctx = c.get();
                ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> StartupSequencerClient.openMaster(m)));
                ctx.setPacketHandled(true);
            }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        NET.registerMessage(1, MasterAction.class, MasterAction::put, MasterAction::new,
            StartupSequencer::onMasterAction, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        NET.registerMessage(2, OpenStage.class, OpenStage::put, OpenStage::read,
            (m, c) -> {
                var ctx = c.get();
                ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> StartupSequencerClient.openStage(m)));
                ctx.setPacketHandled(true);
            }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        NET.registerMessage(3, StageSave.class, StageSave::put, StageSave::new,
            StartupSequencer::onStageSave, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        NET.registerMessage(4, QueryStageDevice.class, QueryStageDevice::put, QueryStageDevice::new,
            StartupSequencer::onQueryStageDevice, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        NET.registerMessage(5, StageDeviceCaps.class, StageDeviceCaps::put, StageDeviceCaps::read,
            (m, c) -> {
                var ctx = c.get();
                ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> StartupSequencerClient.stageCaps(m)));
                ctx.setPacketHandled(true);
            }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    static void sendMasterAction(BlockPos pos, int mode, String linkedDevice, boolean sequentialMode, boolean hotRestartMode) {
        NET.sendToServer(new MasterAction(pos, mode, linkedDevice, sequentialMode, hotRestartMode));
    }

    static void sendStageSave(BlockPos pos, StageConfig cfg) {
        NET.sendToServer(new StageSave(pos, cfg));
    }

    static void queryStageDevice(BlockPos pos, String device) {
        NET.sendToServer(new QueryStageDevice(pos, device));
    }

    private static void onMasterAction(MasterAction msg, Supplier<NetworkEvent.Context> supplier) {
        var ctx = supplier.get();
        ctx.enqueueWork(() -> {
            var sp = ctx.getSender();
            if (sp == null || !sp.serverLevel().hasChunkAt(msg.pos())) return;
            if (!(sp.serverLevel().getBlockEntity(msg.pos()) instanceof MasterTile tile) || !tile.allowed(sp)) return;
            UUID who = tile.owner != null ? tile.owner : sp.getUUID();
            String dev = msg.linkedDevice().trim();
            if (!dev.isEmpty() && UniversalLinkChannels.get(sp.serverLevel()).ownedDevice(who, dev) == null) {
                sp.displayClientMessage(Component.translatable("ied.link.denied"), true);
                return;
            }
            tile.owner = who;
            tile.linkedDevice = dev;
            tile.sequentialMode = msg.sequentialMode();
            tile.hotRestartMode = msg.hotRestartMode();
            switch (msg.mode()) {
                case MasterAction.AUTO_DETECT -> tile.runAutoDetect(sp.serverLevel(), who, sp);
                case MasterAction.LAMP_TEST -> tile.triggerLampTest(sp.serverLevel(), sp);
                case MasterAction.RESET -> tile.resetAll(sp.serverLevel(), sp);
                case MasterAction.RELEASE -> tile.tryRelease(sp.serverLevel(), sp);
                case MasterAction.TOGGLE_LOTO -> tile.toggleLoto(sp.serverLevel(), sp);
                default -> {}
            }
            tile.sync();
            sendOpenMaster(sp, tile);
        });
        ctx.setPacketHandled(true);
    }

    private static void onStageSave(StageSave msg, Supplier<NetworkEvent.Context> supplier) {
        var ctx = supplier.get();
        ctx.enqueueWork(() -> {
            var sp = ctx.getSender();
            if (sp == null || !sp.serverLevel().hasChunkAt(msg.pos())) return;
            if (!(sp.serverLevel().getBlockEntity(msg.pos()) instanceof StageTile stage) || !stage.allowed(sp)) return;
            UUID who = stage.owner != null ? stage.owner : sp.getUUID();
            StageConfig cfg = msg.cfg().normalized();
            if (!cfg.device().isEmpty() && UniversalLinkChannels.get(sp.serverLevel()).ownedDevice(who, cfg.device()) == null) {
                sp.displayClientMessage(Component.translatable("ied.link.denied"), true);
                return;
            }
            stage.owner = who;
            if (stage.masterPos != null && sp.serverLevel().getBlockEntity(stage.masterPos) instanceof MasterTile master) {
                master.setStageConfig(stage.stageIdx, cfg);
                master.log(sp.serverLevel(), sp.getGameProfile().getName(), "Editou etapa #" + (stage.stageIdx + 1));
                master.sync();
            }
            stage.sync();
            sp.displayClientMessage(Component.translatable("ied.mp.saved"), true);
        });
        ctx.setPacketHandled(true);
    }

    private static void onQueryStageDevice(QueryStageDevice msg, Supplier<NetworkEvent.Context> supplier) {
        var ctx = supplier.get();
        ctx.enqueueWork(() -> {
            var sp = ctx.getSender();
            if (sp == null || !sp.serverLevel().hasChunkAt(msg.pos())) return;
            if (!(sp.serverLevel().getBlockEntity(msg.pos()) instanceof StageTile stage) || !stage.allowed(sp)) return;
            UUID who = stage.owner != null ? stage.owner : sp.getUUID();
            String dev = msg.device().trim();
            List<String> metrics = List.of();
            if (!dev.isEmpty() && UniversalLinkChannels.validName(dev)) {
                var state = UniversalLinkChannels.get(sp.serverLevel());
                if (state.ownedDevice(who, dev) != null) {
                    metrics = new ArrayList<>(state.inspectDevice(sp.serverLevel(), who, dev).metrics());
                }
            }
            NET.send(PacketDistributor.PLAYER.with(() -> sp), new StageDeviceCaps(msg.pos(), dev, metrics));
        });
        ctx.setPacketHandled(true);
    }

    private static void sendOpenMaster(ServerPlayer sp, MasterTile tile) {
        UUID who = tile.owner != null ? tile.owner : sp.getUUID();
        var devs = UniversalLinkChannels.get(sp.serverLevel()).ownedDevices(who);
        var summaries = new ArrayList<StageSummary>();
        for (int i = 0; i < tile.stageCount; i++) {
            StageConfig c = tile.configs[i];
            StageRuntime r = tile.runtimes[i];
            int holdSec = tile.hotRestartMode ? c.holdSeconds() * 2 : c.holdSeconds();
            summaries.add(new StageSummary(i, c.label(), c.device(), c.metric(), r.state,
                r.lastValue, r.hasValue, r.holdTicks, holdSec * 20));
        }
        int winLeft = 0;
        if (tile.confirmWindowUntil > 0 && tile.masterPermissive && !tile.masterReleased) {
            long diff = tile.confirmWindowUntil - sp.serverLevel().getGameTime();
            winLeft = diff > 0 ? (int) (diff / 20) : 0;
        }
        NET.send(PacketDistributor.PLAYER.with(() -> sp), new OpenMaster(
            tile.getBlockPos(), tile.linkedDevice, tile.sequentialMode, tile.hotRestartMode,
            tile.lotoLockout, tile.selfTestDone, tile.masterPermissive, tile.masterReleased,
            tile.boundKeySerial, tile.blockingReason, winLeft, summaries, devs, List.copyOf(tile.auditLog)
        ));
    }

    private static void sendOpenStage(ServerPlayer sp, StageTile stage) {
        UUID who = stage.owner != null ? stage.owner : sp.getUUID();
        var devs = UniversalLinkChannels.get(sp.serverLevel()).ownedDevices(who);
        StageConfig cfg = StageConfig.EMPTY;
        if (stage.masterPos != null && sp.serverLevel().getBlockEntity(stage.masterPos) instanceof MasterTile master) {
            if (stage.stageIdx >= 0 && stage.stageIdx < MAX_STAGES) cfg = master.configs[stage.stageIdx];
        }
        NET.send(PacketDistributor.PLAYER.with(() -> sp), new OpenStage(
            stage.getBlockPos(), stage.masterPos, stage.stageIdx, cfg, devs
        ));
    }

    // -------------------------------------------------------------------------
    // ROR Integration
    // -------------------------------------------------------------------------

    public static void observe(ServerLevel level, BlockPos pos) {
        if (level == null || pos == null || !(level.getBlockEntity(pos) instanceof MasterTile tile) || tile.isRemoved()) return;
        var bus = IcsServerTelemetry.bus(level);
        long now = level.getGameTime();
        bus.publish(IcsServerTelemetry.key(level, pos, "permissive"), now, tile.masterPermissive ? 1.0 : 0.0, "bool");
        bus.publish(IcsServerTelemetry.key(level, pos, "released"), now, (tile.masterPermissive && tile.masterReleased && !tile.lotoLockout) ? 1.0 : 0.0, "bool");
        bus.publish(IcsServerTelemetry.key(level, pos, "loto_lockout"), now, tile.lotoLockout ? 1.0 : 0.0, "bool");
        bus.publish(IcsServerTelemetry.key(level, pos, "confirmed_stages"), now, (double) tile.confirmedCount(), "");
        bus.publish(IcsServerTelemetry.key(level, pos, "total_stages"), now, (double) tile.enabledCount(), "");
    }

    public static List<IcsRorControl.CommandSpec> commands(BlockEntity target) {
        if (!(target instanceof MasterTile)) return List.of();
        return List.of(
            new IcsRorControl.CommandSpec("release", "", "FUN:release"),
            new IcsRorControl.CommandSpec("reset", "", "FUN:reset"),
            new IcsRorControl.CommandSpec("lamp_test", "", "FUN:lamp_test")
        );
    }

    public static IcsRorControl.ExecutionResult execute(ServerLevel level, BlockEntity target, String cmd) {
        if (!(target instanceof MasterTile tile)) return new IcsRorControl.ExecutionResult(false, "Not a sequencer console");
        String c = cmd == null ? "" : cmd.trim().toLowerCase(Locale.ROOT);
        switch (c) {
            case "release" -> {
                if (tile.boundKeyUuid != null) return new IcsRorControl.ExecutionResult(false, "Physical Master Key required");
                if (!tile.masterPermissive || tile.lotoLockout) return new IcsRorControl.ExecutionResult(false, "Checklist incomplete: " + tile.blockingReason);
                tile.masterReleased = true;
                tile.log(level, "ROR", "MASTER RELEASE remoto");
                tile.sync();
                level.updateNeighborsAt(tile.getBlockPos(), MASTER_BLOCK.get());
                return new IcsRorControl.ExecutionResult(true, "Master permissive released");
            }
            case "reset" -> {
                tile.resetAll(level, null);
                tile.sync();
                return new IcsRorControl.ExecutionResult(true, "Sequencer reset & locked");
            }
            case "lamp_test" -> {
                tile.triggerLampTest(level, null);
                return new IcsRorControl.ExecutionResult(true, "Lamp test active");
            }
            default -> { return new IcsRorControl.ExecutionResult(false, "Unknown command: " + cmd); }
        }
    }

    // -------------------------------------------------------------------------
    // Master Console Block & Tile
    // -------------------------------------------------------------------------

    static final class MasterBlock extends Block implements EntityBlock {
        MasterBlock() {
            super(BlockBehaviour.Properties.of().strength(3.5f).sound(SoundType.METAL).noOcclusion());
            registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(BlockStateProperties.HORIZONTAL_FACING);
        }

        @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
            return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, c.getHorizontalDirection().getOpposite());
        }

        @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new MasterTile(p, s); }

        @Override public boolean isSignalSource(BlockState s) { return true; }

        @Override public int getSignal(BlockState s, BlockGetter l, BlockPos p, Direction d) {
            return l.getBlockEntity(p) instanceof MasterTile t && t.masterPermissive && t.masterReleased && !t.lotoLockout ? 15 : 0;
        }

        @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
            if (l.isClientSide || t != MASTER_TYPE.get()) return null;
            return (lvl, pos, st, be) -> { if (be instanceof MasterTile tile) tile.tickServer((ServerLevel) lvl); };
        }

        @Override public void setPlacedBy(Level l, BlockPos p, BlockState s, LivingEntity by, ItemStack st) {
            if (!l.isClientSide && by instanceof Player pl && l.getBlockEntity(p) instanceof MasterTile tile) {
                tile.owner = pl.getUUID();
                tile.discoverConnectedStages((ServerLevel) l);
                tile.sync();
            }
        }

        @Override public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult hit) {
            if (l.isClientSide) return InteractionResult.SUCCESS;
            if (!(pl instanceof ServerPlayer sp) || !(l.getBlockEntity(p) instanceof MasterTile tile) || !tile.allowed(sp)) {
                return InteractionResult.FAIL;
            }
            ItemStack held = pl.getItemInHand(h);

            // Bind / Unbind unique ReactorMasterKey on Shift+Click
            if (pl.isShiftKeyDown() && held.getItem() instanceof ReactorMasterKeyItem) {
                String serial = ReactorMasterKeyItem.ensureBoundSerial(held, sp);
                UUID keyId = ReactorMasterKeyItem.keyId(held);
                if (tile.boundKeyUuid == null) {
                    tile.boundKeyUuid = keyId;
                    tile.boundKeySerial = serial;
                    tile.log(sp.serverLevel(), sp.getGameProfile().getName(), "Vinculou Chave " + serial);
                    sp.displayClientMessage(Component.literal("Chave Mestre vinculada: " + serial), true);
                } else if (tile.boundKeyUuid.equals(keyId)) {
                    tile.boundKeyUuid = null;
                    tile.boundKeySerial = "";
                    tile.log(sp.serverLevel(), sp.getGameProfile().getName(), "Desvinculou Chave " + serial);
                    sp.displayClientMessage(Component.literal("Chave Mestre desvinculada."), true);
                } else {
                    sp.displayClientMessage(Component.literal("ACESSO NEGADO: Requer Chave " + tile.boundKeySerial), true);
                }
                tile.sync();
                return InteractionResult.CONSUME;
            }

            if (held.getItem() instanceof UniversalLinkItem tool && !tool.viewer()) {
                String sel = UniversalLinkItem.selected(held);
                String kind = UniversalLinkItem.selectedKind(held);
                if (UniversalLinkItem.KIND_DEVICE.equals(kind) && !sel.isEmpty()) {
                    UUID who = tile.owner != null ? tile.owner : sp.getUUID();
                    if (UniversalLinkChannels.get(sp.serverLevel()).ownedDevice(who, sel) != null) {
                        tile.owner = who;
                        tile.linkedDevice = sel;
                        tile.discoverConnectedStages(sp.serverLevel());
                        tile.runAutoDetect(sp.serverLevel(), who, sp);
                        tile.sync();
                        return InteractionResult.CONSUME;
                    }
                }
            }
            if (pl.isShiftKeyDown()) {
                tile.discoverConnectedStages(sp.serverLevel());
                sendOpenMaster(sp, tile);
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
            if (localX < 0.44) {
                if (rel.y >= 0.50) {
                    tile.triggerLampTest(sp.serverLevel(), sp);
                    sp.displayClientMessage(Component.literal("SELF-TEST / LAMP TEST OK (3s)"), true);
                } else {
                    tile.resetAll(sp.serverLevel(), sp);
                }
            } else {
                tile.tryRelease(sp.serverLevel(), sp);
            }
            tile.sync();
            return InteractionResult.CONSUME;
        }
    }

    static final class MasterTile extends BlockEntity {
        UUID owner;
        String linkedDevice = "";
        boolean sequentialMode = true;
        boolean hotRestartMode = false;
        boolean lotoLockout = false;
        boolean selfTestDone = false;
        boolean masterPermissive = false;
        boolean masterReleased = false;
        UUID boundKeyUuid;
        String boundKeySerial = "";
        String blockingReason = "SELF-TEST pendente (aperte LAMP TEST)";
        long lampTestUntil = 0;
        long confirmWindowUntil = 0;
        long pinAuthorizedUntil = 0;
        int telemetryLostTicks = 0;
        int stageCount = 0;
        final StageConfig[] configs = new StageConfig[MAX_STAGES];
        final StageRuntime[] runtimes = new StageRuntime[MAX_STAGES];
        final List<BlockPos> stagePositions = new ArrayList<>();
        final List<String> auditLog = new ArrayList<>();
        private int tickCounter = 0;

        MasterTile(BlockPos p, BlockState s) {
            super(MASTER_TYPE.get(), p, s);
            for (int i = 0; i < MAX_STAGES; i++) {
                configs[i] = StageConfig.EMPTY;
                runtimes[i] = new StageRuntime();
            }
        }

        boolean allowed(ServerPlayer p) {
            return p.serverLevel() == level && !p.isSpectator() && p.getAbilities().mayBuild
                && p.distanceToSqr(Vec3.atCenterOf(worldPosition)) <= 64
                && (owner == null || owner.equals(p.getUUID()) || p.hasPermissions(2));
        }

        void log(ServerLevel level, String actor, String event) {
            long sec = level != null ? (level.getGameTime() / 20) % 86400 : 0;
            String entry = String.format(Locale.ROOT, "%02d:%02d [%s] %s", sec / 60, sec % 60, actor, event);
            if (entry.length() > 96) entry = entry.substring(0, 96);
            auditLog.add(0, entry);
            while (auditLog.size() > 5) auditLog.remove(auditLog.size() - 1);
        }

        boolean hasRequiredKey(ServerPlayer sp) {
            if (boundKeyUuid == null) return true;
            if (sp == null) return false;
            UUID main = ReactorMasterKeyItem.keyId(sp.getMainHandItem());
            UUID off = ReactorMasterKeyItem.keyId(sp.getOffhandItem());
            return boundKeyUuid.equals(main) || boundKeyUuid.equals(off);
        }

        boolean hasNearbyKeypad(ServerLevel level) {
            for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-8, -3, -8), worldPosition.offset(8, 3, 8))) {
                if (level.hasChunkAt(p) && level.getBlockEntity(p) instanceof IndustrialKeypad.Tile kp && kp.pinRequired) {
                    return true;
                }
            }
            return false;
        }

        void setStageConfig(int idx, StageConfig cfg) {
            if (idx >= 0 && idx < MAX_STAGES) {
                configs[idx] = cfg.normalized();
                runtimes[idx].state = StageState.CONDITION_FAILED;
                runtimes[idx].holdTicks = 0;
                masterReleased = false;
                confirmWindowUntil = 0;
            }
        }

        int enabledCount() {
            int c = 0;
            for (int i = 0; i < Math.max(stageCount, MAX_STAGES); i++) if (configs[i].enabled()) c++;
            return c;
        }

        int confirmedCount() {
            int c = 0;
            for (int i = 0; i < Math.max(stageCount, MAX_STAGES); i++) {
                if (configs[i].enabled() && runtimes[i].state == StageState.CONFIRMED) c++;
            }
            return c;
        }

        void discoverConnectedStages(ServerLevel level) {
            stagePositions.clear();
            var visited = new HashSet<BlockPos>();
            var queue = new ArrayDeque<BlockPos>();
            visited.add(worldPosition);
            queue.add(worldPosition);
            while (!queue.isEmpty() && stagePositions.size() < MAX_STAGES) {
                BlockPos cur = queue.poll();
                for (Direction d : Direction.values()) {
                    BlockPos nb = cur.relative(d);
                    if (visited.contains(nb) || !level.hasChunkAt(nb)) continue;
                    visited.add(nb);
                    if (level.getBlockEntity(nb) instanceof StageTile st) {
                        int idx = stagePositions.size();
                        stagePositions.add(nb.immutable());
                        st.masterPos = worldPosition;
                        st.stageIdx = idx;
                        st.sync();
                        queue.add(nb);
                    }
                }
            }
            stageCount = stagePositions.size();
        }

        void runAutoDetect(ServerLevel level, UUID who, ServerPlayer sp) {
            discoverConnectedStages(level);
            var state = UniversalLinkChannels.get(level);
            var probes = new ArrayList<DeviceProbe>();
            if (!linkedDevice.isEmpty() && state.ownedDevice(who, linkedDevice) != null) {
                var snap = state.inspectDevice(level, who, linkedDevice);
                probes.add(new DeviceProbe(linkedDevice, new ArrayList<>(snap.metrics())));
            }
            for (String dev : state.ownedDevices(who)) {
                if (dev.equals(linkedDevice)) continue;
                var snap = state.inspectDevice(level, who, dev);
                probes.add(new DeviceProbe(dev, new ArrayList<>(snap.metrics())));
            }
            int slots = Math.max(1, Math.min(MAX_STAGES, stageCount > 0 ? stageCount : 5));
            var detected = StartupSequencerLogic.autoDetectStages(probes, slots);
            for (int i = 0; i < MAX_STAGES; i++) {
                configs[i] = i < detected.size() ? detected.get(i) : StageConfig.EMPTY;
                runtimes[i].state = StageState.CONDITION_FAILED;
                runtimes[i].holdTicks = 0;
            }
            masterReleased = false;
            masterPermissive = false;
            confirmWindowUntil = 0;
            log(level, sp != null ? sp.getGameProfile().getName() : "SYS", "Auto-Detect (" + detected.size() + " etapas)");
            level.playSound(null, worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.7f, 1.2f);
            if (sp != null) {
                sp.displayClientMessage(Component.literal("Auto-Detect: " + detected.size() + " etapas configuradas!"), true);
            }
        }

        void triggerLampTest(ServerLevel level, ServerPlayer sp) {
            lampTestUntil = level.getGameTime() + 60;
            selfTestDone = true;
            log(level, sp != null ? sp.getGameProfile().getName() : "SYS", "Self-Test / Lamp Test OK");
            level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.7f, 1.5f);
            sync();
        }

        void toggleLoto(ServerLevel level, ServerPlayer sp) {
            if (!hasRequiredKey(sp)) {
                level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.8f, 0.6f);
                log(level, sp.getGameProfile().getName(), "Negado LOTO (sem Chave " + boundKeySerial + ")");
                sp.displayClientMessage(Component.literal("ACESSO NEGADO: Requer Chave " + boundKeySerial), true);
                return;
            }
            lotoLockout = !lotoLockout;
            if (lotoLockout) {
                masterReleased = false;
                masterPermissive = false;
                level.updateNeighborsAt(worldPosition, MASTER_BLOCK.get());
            }
            log(level, sp.getGameProfile().getName(), lotoLockout ? "Ativou LOTO (Manutenção)" : "Removeu LOTO");
            level.playSound(null, worldPosition, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.7f, lotoLockout ? 0.7f : 1.2f);
        }

        void resetAll(ServerLevel level, ServerPlayer sp) {
            for (int i = 0; i < MAX_STAGES; i++) {
                runtimes[i].state = StageState.CONDITION_FAILED;
                runtimes[i].holdTicks = 0;
            }
            masterReleased = false;
            masterPermissive = false;
            selfTestDone = false;
            confirmWindowUntil = 0;
            log(level, sp != null ? sp.getGameProfile().getName() : "SYS", "RESET / SCRAM LOCK");
            level.playSound(null, worldPosition, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.7f, 0.9f);
            level.updateNeighborsAt(worldPosition, MASTER_BLOCK.get());
            if (sp != null) sp.displayClientMessage(Component.literal("Sequenciador RESETADO (Self-Test exigido)."), true);
        }

        void tryRelease(ServerLevel level, ServerPlayer sp) {
            if (lotoLockout) {
                level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.8f, 0.6f);
                if (sp != null) sp.displayClientMessage(Component.literal("BLOQUEADO: LOTO (Manutenção) ativo!"), true);
                return;
            }
            if (!hasRequiredKey(sp)) {
                level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.8f, 0.6f);
                if (sp != null) {
                    log(level, sp.getGameProfile().getName(), "Negado: sem Chave " + boundKeySerial);
                    sp.displayClientMessage(Component.literal("ACESSO NEGADO: Segure a Chave Mestre [" + boundKeySerial + "]"), true);
                }
                return;
            }
            if (masterReleased && masterPermissive) {
                masterReleased = false;
                log(level, sp != null ? sp.getGameProfile().getName() : "SYS", "Desativou MASTER RELEASE");
                level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.7f, 0.8f);
                level.updateNeighborsAt(worldPosition, MASTER_BLOCK.get());
                if (sp != null) sp.displayClientMessage(Component.literal("MASTER RELEASE desativado (travado)."), true);
                return;
            }
            if (!masterPermissive) {
                level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.8f, 0.6f);
                if (sp != null) sp.displayClientMessage(Component.literal("BLOQUEADO: " + blockingReason), true);
                return;
            }
            if (hasNearbyKeypad(level) && level.getGameTime() > pinAuthorizedUntil) {
                level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.8f, 0.6f);
                if (sp != null) {
                    log(level, sp.getGameProfile().getName(), "Negado: PIN do teclado pendente");
                    sp.displayClientMessage(Component.literal("BLOQUEADO: Digite o PIN no Teclado Numérico primeiro!"), true);
                }
                return;
            }
            masterReleased = true;
            confirmWindowUntil = 0;
            log(level, sp != null ? sp.getGameProfile().getName() : "SYS", "MASTER PERMISSIVE LIBERADO");
            // Pre-Start Horn sound!
            level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS, 1.0f, 0.55f);
            level.playSound(null, worldPosition, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.8f, 1.1f);
            level.updateNeighborsAt(worldPosition, MASTER_BLOCK.get());
            if (sp != null) sp.displayClientMessage(Component.literal("MASTER PERMISSIVE LIBERADO!"), true);
        }

        void confirmStage(ServerLevel level, int idx, ServerPlayer sp) {
            if (lotoLockout) {
                if (sp != null) sp.displayClientMessage(Component.literal("BLOQUEADO: LOTO (Manutenção) ativo!"), true);
                return;
            }
            if (!selfTestDone) {
                level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.7f, 0.7f);
                if (sp != null) sp.displayClientMessage(Component.literal("Execute LAMP TEST (Self-Test) no Console Mestre primeiro!"), true);
                return;
            }
            if (idx < 0 || idx >= MAX_STAGES || !configs[idx].enabled()) {
                if (sp != null) sp.displayClientMessage(Component.literal("Etapa não configurada."), true);
                return;
            }
            StageRuntime rt = runtimes[idx];
            if (rt.state == StageState.CONFIRMED) {
                if (sp != null) sp.displayClientMessage(Component.literal(configs[idx].label() + " já confirmada."), true);
                return;
            }
            if (rt.state != StageState.READY_FOR_CONFIRM) {
                level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.7f, 0.7f);
                if (sp != null) {
                    String msg = switch (rt.state) {
                        case LOCKED_PREVIOUS -> "Etapa anterior ainda não confirmada!";
                        case STABILIZING -> String.format(Locale.ROOT, "Estabilizando (%ds/%ds)...", rt.holdTicks / 20, configs[idx].holdSeconds());
                        default -> "Condição não atingida (" + configs[idx].metric() + ")";
                    };
                    sp.displayClientMessage(Component.literal(configs[idx].label() + ": " + msg), true);
                }
                return;
            }
            rt.state = StageState.CONFIRMED;
            if (sp != null) {
                log(level, sp.getGameProfile().getName(), "Confirmou " + configs[idx].label());
                sp.displayClientMessage(Component.literal("Etapa confirmada: " + configs[idx].label()), true);
            }
            level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.8f, 1.4f);
            sync();
        }

        void tickServer(ServerLevel level) {
            tickCounter++;
            if (tickCounter % 10 != 0) return;
            if (stagePositions.isEmpty() || tickCounter % 40 == 0) {
                discoverConnectedStages(level);
            }
            UUID who = owner != null ? owner : new UUID(0, 0);
            var ch = UniversalLinkChannels.get(level);
            long now = level.getGameTime();

            var cfgs = Arrays.asList(configs);
            var rts = Arrays.asList(runtimes);
            StepOutcome out = StartupSequencerLogic.evaluate(cfgs, rts, sequentialMode, masterReleased, hotRestartMode, lotoLockout, selfTestDone, (dev, met) -> {
                var reading = ch.deviceReading(level, who, dev, met, now);
                return (reading != null && reading.value().isPresent()) ? reading.value() : OptionalDouble.empty();
            });

            // Advance holdTicks faster to match 10-tick polling interval
            for (int i = 0; i < MAX_STAGES; i++) {
                if (rts.get(i).state == StageState.STABILIZING) {
                    int holdSec = hotRestartMode ? configs[i].holdSeconds() * 2 : configs[i].holdSeconds();
                    int req = holdSec * 20;
                    rts.get(i).holdTicks = Math.min(req, rts.get(i).holdTicks + 9);
                    if (rts.get(i).holdTicks >= req) rts.get(i).state = StageState.READY_FOR_CONFIRM;
                }
            }

            // 30s confirmation window to turn MASTER RELEASE once checklist is 100% green
            if (out.masterPermissive() && !masterReleased) {
                if (confirmWindowUntil == 0) {
                    confirmWindowUntil = now + 600;
                } else if (now >= confirmWindowUntil) {
                    confirmWindowUntil = 0;
                    for (int i = MAX_STAGES - 1; i >= 0; i--) {
                        if (configs[i].enabled() && runtimes[i].state == StageState.CONFIRMED) {
                            runtimes[i].state = StageState.READY_FOR_CONFIRM;
                            break;
                        }
                    }
                    log(level, "SYS", "Janela 30s expirou — reconfirme última etapa");
                }
            } else {
                confirmWindowUntil = 0;
            }

            // Blackout Fail-Safe: if any enabled stage has no telemetry for > 5s while released
            boolean anyEnabled = false, anyTelemetry = false;
            for (int i = 0; i < MAX_STAGES; i++) {
                if (configs[i].enabled()) {
                    anyEnabled = true;
                    if (runtimes[i].hasValue) anyTelemetry = true;
                }
            }
            if (anyEnabled && !anyTelemetry) {
                telemetryLostTicks += 10;
                if (masterReleased && telemetryLostTicks >= 100) {
                    masterReleased = false;
                    log(level, "SYS", "FAIL-SAFE: Perda de telemetria");
                    level.playSound(null, worldPosition, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.8f, 0.6f);
                    level.updateNeighborsAt(worldPosition, MASTER_BLOCK.get());
                }
            } else {
                telemetryLostTicks = 0;
            }

            boolean changed = (masterPermissive != out.masterPermissive()) || out.revokedMaster() || !blockingReason.equals(out.blockingReason());
            masterPermissive = out.masterPermissive();
            blockingReason = out.blockingReason();
            if (out.revokedMaster()) {
                masterReleased = false;
                log(level, "SYS", "PERMISSIVO REVOGADO: " + blockingReason);
                level.playSound(null, worldPosition, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.8f, 0.7f);
                level.updateNeighborsAt(worldPosition, MASTER_BLOCK.get());
            }

            for (int i = 0; i < stagePositions.size(); i++) {
                BlockPos spPos = stagePositions.get(i);
                if (level.hasChunkAt(spPos) && level.getBlockEntity(spPos) instanceof StageTile st) {
                    StageState ns = configs[i].enabled() ? runtimes[i].state : StageState.LOCKED_PREVIOUS;
                    if (st.cachedState != ns || st.lampTestUntil != lampTestUntil) {
                        st.cachedState = ns;
                        st.lampTestUntil = lampTestUntil;
                        st.sync();
                    }
                }
            }

            if (changed || tickCounter % 20 == 0) sync();
        }

        void sync() {
            setChanged();
            if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }

        private void writeView(CompoundTag tag) {
            if (owner != null) tag.putUUID("Owner", owner);
            if (!linkedDevice.isEmpty()) tag.putString("LinkedDevice", linkedDevice);
            tag.putBoolean("Sequential", sequentialMode);
            tag.putBoolean("HotRestart", hotRestartMode);
            tag.putBoolean("Loto", lotoLockout);
            tag.putBoolean("SelfTest", selfTestDone);
            tag.putBoolean("Permissive", masterPermissive);
            tag.putBoolean("Released", masterReleased);
            if (boundKeyUuid != null) tag.putUUID("BoundKey", boundKeyUuid);
            if (!boundKeySerial.isEmpty()) tag.putString("BoundSerial", boundKeySerial);
            tag.putString("Blocker", blockingReason);
            tag.putLong("LampTestUntil", lampTestUntil);
            tag.putLong("PinAuthUntil", pinAuthorizedUntil);
            tag.putInt("StageCount", stageCount);
            var list = new ListTag();
            for (int i = 0; i < MAX_STAGES; i++) {
                var t = new CompoundTag();
                StageConfig c = configs[i];
                t.putBoolean("En", c.enabled());
                t.putString("Lbl", c.label());
                t.putString("Dev", c.device());
                t.putString("Met", c.metric());
                t.putString("Op", c.op().name());
                t.putDouble("Tgt", c.target());
                t.putInt("Hold", c.holdSeconds());
                t.putString("St", runtimes[i].state.name());
                t.putInt("HT", runtimes[i].holdTicks);
                list.add(t);
            }
            tag.put("Stages", list);
            var logs = new ListTag();
            for (String s : auditLog) logs.add(StringTag.valueOf(s));
            tag.put("AuditLog", logs);
        }

        @Override public CompoundTag getUpdateTag() { var t = new CompoundTag(); writeView(t); return t; }
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
        @Override protected void saveAdditional(CompoundTag t) { super.saveAdditional(t); writeView(t); }

        @Override public void load(CompoundTag tag) {
            super.load(tag);
            owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
            linkedDevice = tag.getString("LinkedDevice");
            sequentialMode = !tag.contains("Sequential") || tag.getBoolean("Sequential");
            hotRestartMode = tag.getBoolean("HotRestart");
            lotoLockout = tag.getBoolean("Loto");
            selfTestDone = tag.getBoolean("SelfTest");
            masterPermissive = tag.getBoolean("Permissive");
            masterReleased = tag.getBoolean("Released");
            boundKeyUuid = tag.hasUUID("BoundKey") ? tag.getUUID("BoundKey") : null;
            boundKeySerial = tag.getString("BoundSerial");
            blockingReason = tag.getString("Blocker");
            lampTestUntil = tag.getLong("LampTestUntil");
            pinAuthorizedUntil = tag.getLong("PinAuthUntil");
            stageCount = tag.getInt("StageCount");
            if (tag.contains("Stages", Tag.TAG_LIST)) {
                var list = tag.getList("Stages", Tag.TAG_COMPOUND);
                for (int i = 0; i < Math.min(MAX_STAGES, list.size()); i++) {
                    var t = list.getCompound(i);
                    CompareOp op = CompareOp.GEQ;
                    try { op = CompareOp.valueOf(t.getString("Op")); } catch (IllegalArgumentException ignored) {}
                    configs[i] = new StageConfig(t.getBoolean("En"), t.getString("Lbl"), t.getString("Dev"),
                        t.getString("Met"), op, t.getDouble("Tgt"), t.getInt("Hold"));
                    StageState st = StageState.CONDITION_FAILED;
                    try { st = StageState.valueOf(t.getString("St")); } catch (IllegalArgumentException ignored) {}
                    runtimes[i].state = st;
                    runtimes[i].holdTicks = t.getInt("HT");
                }
            }
            auditLog.clear();
            if (tag.contains("AuditLog", Tag.TAG_LIST)) {
                var logs = tag.getList("AuditLog", Tag.TAG_STRING);
                for (int i = 0; i < Math.min(5, logs.size()); i++) auditLog.add(logs.getString(i));
            }
        }
    }

    // -------------------------------------------------------------------------
    // Stage Module Block & Tile
    // -------------------------------------------------------------------------

    static final class StageBlock extends Block implements EntityBlock {
        StageBlock() {
            super(BlockBehaviour.Properties.of().strength(3.0f).sound(SoundType.METAL).noOcclusion());
            registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(BlockStateProperties.HORIZONTAL_FACING);
        }

        @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
            return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, c.getHorizontalDirection().getOpposite());
        }

        @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new StageTile(p, s); }

        @Override public void setPlacedBy(Level l, BlockPos p, BlockState s, LivingEntity by, ItemStack st) {
            if (!l.isClientSide && by instanceof Player pl && l.getBlockEntity(p) instanceof StageTile tile) {
                tile.owner = pl.getUUID();
                tile.sync();
            }
        }

        @Override public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult hit) {
            if (l.isClientSide) return InteractionResult.SUCCESS;
            if (!(pl instanceof ServerPlayer sp) || !(l.getBlockEntity(p) instanceof StageTile tile) || !tile.allowed(sp)) {
                return InteractionResult.FAIL;
            }
            if (pl.isShiftKeyDown() || pl.getItemInHand(h).getItem() instanceof UniversalLinkItem) {
                sendOpenStage(sp, tile);
                return InteractionResult.CONSUME;
            }
            tile.pressedUntil = l.getGameTime() + 10;
            tile.sync();
            l.playSound(null, p, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.5f, 1.15f);
            if (tile.masterPos != null && l.getBlockEntity(tile.masterPos) instanceof MasterTile master) {
                master.confirmStage(sp.serverLevel(), tile.stageIdx, sp);
            } else {
                sp.displayClientMessage(Component.literal("Módulo não conectado a um Console Mestre."), true);
            }
            return InteractionResult.CONSUME;
        }
    }

    static final class StageTile extends BlockEntity {
        UUID owner;
        BlockPos masterPos;
        int stageIdx = 0;
        StageState cachedState = StageState.LOCKED_PREVIOUS;
        long pressedUntil = 0;
        long lampTestUntil = 0;

        StageTile(BlockPos p, BlockState s) { super(STAGE_TYPE.get(), p, s); }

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
            if (masterPos != null) tag.putLong("MasterPos", masterPos.asLong());
            tag.putInt("StageIdx", stageIdx);
            tag.putString("State", cachedState.name());
            tag.putLong("PressedUntil", pressedUntil);
            tag.putLong("LampTestUntil", lampTestUntil);
        }

        @Override public CompoundTag getUpdateTag() { var t = new CompoundTag(); writeView(t); return t; }
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
        @Override protected void saveAdditional(CompoundTag t) { super.saveAdditional(t); writeView(t); }

        @Override public void load(CompoundTag tag) {
            super.load(tag);
            owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
            masterPos = tag.contains("MasterPos") ? BlockPos.of(tag.getLong("MasterPos")) : null;
            stageIdx = tag.getInt("StageIdx");
            try { cachedState = StageState.valueOf(tag.getString("State")); } catch (IllegalArgumentException ignored) { cachedState = StageState.LOCKED_PREVIOUS; }
            pressedUntil = tag.getLong("PressedUntil");
            lampTestUntil = tag.getLong("LampTestUntil");
        }
    }
}
