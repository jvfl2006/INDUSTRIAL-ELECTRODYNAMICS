package io.github.jvfl2006.industrialelectrodynamics;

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

/** Dedicated auto-expanding 15x15 RBMK Thermal Camera wall block. */
final class ThermalMonitor extends Block implements EntityBlock {
    static final String ID = "rbmk_thermal_monitor";
    static final RegistryObject<ThermalMonitor> BLOCK = LabRegistry.BLOCKS.register(ID, ThermalMonitor::new);
    static final RegistryObject<Item> ITEM = LabRegistry.ITEMS.register(ID, () -> new BlockItem(BLOCK.get(), new Item.Properties()));
    static final RegistryObject<BlockEntityType<Tile>> TYPE = LabRegistry.ENTITIES.register(ID,
        () -> BlockEntityType.Builder.of(Tile::new, BLOCK.get()).build(null));

    private static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(IndustrialElectrodynamics.MOD_ID, "thermal_monitor"), () -> "1", "1"::equals, "1"::equals);

    record ThermalFrame(UUID owner, String device, long tick, byte[] grid) {
        static ThermalFrame read(FriendlyByteBuf b) {
            return new ThermalFrame(b.readUUID(), b.readUtf(32), b.readLong(), b.readByteArray(ThermalWall.CELLS));
        }
        void put(FriendlyByteBuf b) {
            b.writeUUID(owner); b.writeUtf(device, 32); b.writeLong(tick); b.writeByteArray(grid);
        }
    }

    static void init() {
        NET.registerMessage(0, ThermalFrame.class, ThermalFrame::put, ThermalFrame::read,
            (m, c) -> {
                var ctx = c.get();
                ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ThermalMonitorClient.frame(m)));
                ctx.setPacketHandled(true);
            }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    private ThermalMonitor() {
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
        ItemStack held = player.getItemInHand(hand);
        if (!(held.getItem() instanceof UniversalLinkItem tool) || tool.viewer()) {
            if (tile.device.isEmpty()) {
                sp.displayClientMessage(Component.translatable("ied.thermal.not_linked"), true);
            } else {
                var wall = collectWall(sp.serverLevel(), pos, s.getValue(BlockStateProperties.FACING));
                var layout = ThermalWall.compute(wall.keySet(), new ThermalWall.Cell(0, 0));
                sp.displayClientMessage(Component.translatable("ied.thermal.status", tile.device, layout.width() + "x" + layout.height()), true);
            }
            return InteractionResult.CONSUME;
        }

        Direction face = s.getValue(BlockStateProperties.FACING);
        var wall = collectWall(sp.serverLevel(), pos, face);
        if (player.isShiftKeyDown()) {
            for (Tile t : wall.values()) {
                t.device = "";
                t.sync();
            }
            sp.displayClientMessage(Component.translatable("ied.thermal.unlinked"), true);
            l.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.35f, 0.8f);
            return InteractionResult.CONSUME;
        }

        String selected = UniversalLinkItem.selected(held);
        String kind = UniversalLinkItem.selectedKind(held);
        if (!UniversalLinkItem.KIND_DEVICE.equals(kind) || selected.isEmpty()) {
            sp.displayClientMessage(Component.translatable("ied.thermal.need_device"), true);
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
        var layout = ThermalWall.compute(wall.keySet(), new ThermalWall.Cell(0, 0));
        sampleNow(sp.serverLevel(), tile, true);
        sp.displayClientMessage(Component.translatable("ied.thermal.linked", selected, layout.width() + "x" + layout.height()), true);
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
        final Map<DeviceKey, byte[]> grids = new HashMap<>();
        final Map<DeviceKey, byte[]> lastSent = new HashMap<>();
        final Map<DeviceKey, Long> lastSentTick = new HashMap<>();
    }
    private static final Map<ServerLevel, LevelCache> CACHE = new WeakHashMap<>();

    static void sample(ServerLevel level, Tile tile) {
        if (((level.getGameTime() + tile.getBlockPos().hashCode()) & 3) == 0) {
            sampleNow(level, tile, false);
        }
    }

    static void sampleNow(ServerLevel level, Tile tile, boolean force) {
        if (tile.owner == null || tile.device.isEmpty()) return;
        long now = level.getGameTime();
        LevelCache c = CACHE.computeIfAbsent(level, k -> new LevelCache());
        if (c.tick != now) {
            c.tick = now;
            c.grids.clear();
        }
        var key = new DeviceKey(tile.owner, tile.device);
        byte[] grid = c.grids.get(key);
        if (grid == null && !c.grids.containsKey(key)) {
            grid = UniversalLinkChannels.get(level).deviceThermalGrid(level, tile.owner, tile.device);
            c.grids.put(key, grid);
        }
        if (grid == null) return;
        byte[] prev = c.lastSent.get(key);
        long prevTick = c.lastSentTick.getOrDefault(key, Long.MIN_VALUE);
        if (!force && prev != null && Arrays.equals(prev, grid) && now - prevTick < 40) return;
        c.lastSent.put(key, grid.clone());
        c.lastSentTick.put(key, now);
        var pos = tile.getBlockPos();
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk != null) {
            NET.send(PacketDistributor.TRACKING_CHUNK.with(() -> chunk), new ThermalFrame(tile.owner, tile.device, now, grid));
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
