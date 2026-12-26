package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.ics.IcsSignalBus;
import io.github.jvfl2006.industrialelectrodynamics.ics.UniversalLinkChannels;
import java.util.*;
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

/** Auto-expanding multi-block schematic monitor for the Leviathan Steam Turbine. */
final class LeviathanMonitor extends Block implements EntityBlock {
    static final String ID = "leviathan_monitor";
    static final RegistryObject<LeviathanMonitor> BLOCK = LabRegistry.BLOCKS.register(ID, LeviathanMonitor::new);
    static final RegistryObject<Item> ITEM = LabRegistry.ITEMS.register(ID, () -> new BlockItem(BLOCK.get(), new Item.Properties()));
    static final RegistryObject<BlockEntityType<Tile>> TYPE = LabRegistry.ENTITIES.register(ID,
        () -> BlockEntityType.Builder.of(Tile::new, BLOCK.get()).build(null));

    private static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(IndustrialElectrodynamics.MOD_ID, "leviathan_monitor"), () -> "1", "1"::equals, "1"::equals);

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
    }

    static void init() {
        NET.registerMessage(0, LeviathanFrame.class, LeviathanFrame::put, LeviathanFrame::read,
            (m, c) -> {
                var ctx = c.get();
                ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> LeviathanMonitorClient.frame(m)));
                ctx.setPacketHandled(true);
            }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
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
                && !other.device.isEmpty()) {
                tile.owner = other.owner;
                tile.device = other.device;
                break;
            }
        }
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
        if (!(held.getItem() instanceof UniversalLinkItem tool) || tool.viewer()) {
            if (tile.device.isEmpty()) {
                sp.displayClientMessage(Component.translatable("ied.leviathan_mon.not_linked"), true);
            } else {
                sp.displayClientMessage(Component.translatable("ied.leviathan_mon.status", tile.device, layout.width() + "x" + layout.height()), true);
            }
            return InteractionResult.CONSUME;
        }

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
        var ledger = UniversalLinkChannels.get(sp.serverLevel());
        if (ledger.ownedDevice(who, selected) == null) {
            sp.displayClientMessage(Component.translatable("ied.link.denied"), true);
            return InteractionResult.CONSUME;
        }

        for (Tile t : wall.values()) {
            t.owner = who;
            t.device = selected;
            t.sync();
        }
        sampleNow(sp.serverLevel(), tile, true);
        sp.displayClientMessage(Component.translatable("ied.leviathan_mon.linked", selected, layout.width() + "x" + layout.height()), true);
        l.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.4f, 1.15f);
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
        final Map<DeviceKey, Long> lastSentTick = new HashMap<>();
    }
    private static final Map<ServerLevel, LevelCache> CACHE = new WeakHashMap<>();

    static void sample(ServerLevel level, Tile tile) {
        if (((level.getGameTime() + tile.getBlockPos().hashCode()) & 3) == 0) {
            sampleNow(level, tile, false);
        }
    }

    private static float readVal(UniversalLinkChannels ledger, ServerLevel level, UUID owner, String device, String metric, long now, float fallback) {
        IcsSignalBus.Reading r = ledger.deviceReading(level, owner, device, metric, now);
        if (r != null && r.quality() == IcsSignalBus.Quality.GOOD && r.value().isPresent()) {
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
            float rpm = readVal(ledger, level, tile.owner, tile.device, "rpm", now, Float.NaN);
            if (Float.isFinite(rpm)) {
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
                if (readVal(ledger, level, tile.owner, tile.device, "tripped", now, 0f) >= 0.5f) flags |= 1;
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
        long prevTick = c.lastSentTick.getOrDefault(key, Long.MIN_VALUE);
        if (!force && now - prevTick < 4) return;
        c.lastSentTick.put(key, now);
        var pos = tile.getBlockPos();
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk != null) {
            NET.send(PacketDistributor.TRACKING_CHUNK.with(() -> chunk), frame);
        }
    }

    static final class Tile extends BlockEntity {
        UUID owner;
        String device = "";
        ThermalWall.Layout cachedLayout;
        long layoutTick = Long.MIN_VALUE;

        Tile(BlockPos p, BlockState s) {
            super(TYPE.get(), p, s);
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
            cachedLayout = null;
        }
    }
}
