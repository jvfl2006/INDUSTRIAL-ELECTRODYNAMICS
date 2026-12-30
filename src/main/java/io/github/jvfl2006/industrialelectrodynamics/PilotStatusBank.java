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

/** 4-Lamp 3D Raised-Relief Pilot Status Bank monitoring live telemetry conditions with blinking alarm support. */
public final class PilotStatusBank extends Block implements EntityBlock {
    public static final String ID = "pilot_status_bank";
    static final int LAMPS = 4;

    static final RegistryObject<PilotStatusBank> BLOCK = LabRegistry.BLOCKS.register(ID, PilotStatusBank::new);
    static final RegistryObject<Item> ITEM = LabRegistry.ITEMS.register(ID, () -> new BlockItem(BLOCK.get(), new Item.Properties()));
    static final RegistryObject<BlockEntityType<Tile>> TYPE = LabRegistry.ENTITIES.register(ID,
        () -> BlockEntityType.Builder.of(Tile::new, BLOCK.get()).build(null));

    private static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(IndustrialElectrodynamics.MOD_ID, "pilot_bank"), () -> "1", "1"::equals, "1"::equals);

    record LampConfig(String label, String device, String metric, boolean geq, double threshold, int colorIdx, boolean blink) {
        static LampConfig def(int i) {
            return new LampConfig("L" + (i + 1), "", "", true, 1.0, i % PanelLayout.ACCENTS.length, i == 3);
        }
        boolean matches(double val) {
            return Double.isFinite(val) && (geq ? val >= threshold : val <= threshold);
        }
    }

    record OpenScreen(BlockPos pos, List<LampConfig> lamps, List<String> devices) {
        static OpenScreen read(FriendlyByteBuf b) {
            BlockPos p = b.readBlockPos();
            var ls = new ArrayList<LampConfig>(LAMPS);
            for (int i = 0; i < LAMPS; i++) {
                ls.add(new LampConfig(b.readUtf(12), b.readUtf(32), b.readUtf(48), b.readBoolean(), b.readDouble(), b.readVarInt(), b.readBoolean()));
            }
            int dc = Math.min(128, b.readVarInt()); var ds = new ArrayList<String>(dc);
            for (int i = 0; i < dc; i++) ds.add(b.readUtf(32));
            return new OpenScreen(p, List.copyOf(ls), List.copyOf(ds));
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(pos);
            for (int i = 0; i < LAMPS; i++) {
                LampConfig l = i < lamps.size() ? lamps.get(i) : LampConfig.def(i);
                b.writeUtf(l.label(), 12); b.writeUtf(l.device(), 32); b.writeUtf(l.metric(), 48);
                b.writeBoolean(l.geq()); b.writeDouble(l.threshold()); b.writeVarInt(l.colorIdx()); b.writeBoolean(l.blink());
            }
            int dc = Math.min(128, devices.size()); b.writeVarInt(dc);
            for (int i = 0; i < dc; i++) b.writeUtf(devices.get(i), 32);
        }
    }

    record QueryDevice(BlockPos pos, String device) {
        QueryDevice(FriendlyByteBuf b) { this(b.readBlockPos(), b.readUtf(32)); }
        void put(FriendlyByteBuf b) { b.writeBlockPos(pos); b.writeUtf(device, 32); }
    }

    record DeviceMetrics(BlockPos pos, String device, List<String> metrics) {
        static DeviceMetrics read(FriendlyByteBuf b) {
            BlockPos p = b.readBlockPos(); String d = b.readUtf(32);
            int mc = Math.min(128, b.readVarInt()); var ms = new ArrayList<String>(mc);
            for (int i = 0; i < mc; i++) ms.add(b.readUtf(48));
            return new DeviceMetrics(p, d, List.copyOf(ms));
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(pos); b.writeUtf(device, 32);
            int mc = Math.min(128, metrics.size()); b.writeVarInt(mc);
            for (int i = 0; i < mc; i++) b.writeUtf(metrics.get(i), 48);
        }
    }

    record SaveLamps(BlockPos pos, List<LampConfig> lamps) {
        static SaveLamps read(FriendlyByteBuf b) {
            BlockPos p = b.readBlockPos();
            var ls = new ArrayList<LampConfig>(LAMPS);
            for (int i = 0; i < LAMPS; i++) {
                ls.add(new LampConfig(b.readUtf(12), b.readUtf(32), b.readUtf(48), b.readBoolean(), b.readDouble(), b.readVarInt(), b.readBoolean()));
            }
            return new SaveLamps(p, List.copyOf(ls));
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(pos);
            for (int i = 0; i < LAMPS; i++) {
                LampConfig l = i < lamps.size() ? lamps.get(i) : LampConfig.def(i);
                b.writeUtf(l.label(), 12); b.writeUtf(l.device(), 32); b.writeUtf(l.metric(), 48);
                b.writeBoolean(l.geq()); b.writeDouble(l.threshold()); b.writeVarInt(l.colorIdx()); b.writeBoolean(l.blink());
            }
        }
    }

    static void init() {
        NET.registerMessage(0, OpenScreen.class, OpenScreen::put, OpenScreen::read,
            (m, c) -> {
                var ctx = c.get();
                ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> PilotStatusClient.open(m)));
                ctx.setPacketHandled(true);
            }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        NET.registerMessage(1, QueryDevice.class, QueryDevice::put, QueryDevice::new,
            PilotStatusBank::onQuery, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        NET.registerMessage(2, DeviceMetrics.class, DeviceMetrics::put, DeviceMetrics::read,
            (m, c) -> {
                var ctx = c.get();
                ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> PilotStatusClient.metrics(m)));
                ctx.setPacketHandled(true);
            }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        NET.registerMessage(3, SaveLamps.class, SaveLamps::put, SaveLamps::read,
            PilotStatusBank::onSave, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    static void queryDevice(BlockPos pos, String device) { NET.sendToServer(new QueryDevice(pos, device)); }
    static void submitSave(BlockPos pos, List<LampConfig> lamps) { NET.sendToServer(new SaveLamps(pos, lamps)); }

    private static void onQuery(QueryDevice msg, Supplier<NetworkEvent.Context> supplier) {
        var ctx = supplier.get();
        ctx.enqueueWork(() -> {
            var sp = ctx.getSender();
            if (sp == null || !sp.serverLevel().hasChunkAt(msg.pos())) return;
            if (!(sp.serverLevel().getBlockEntity(msg.pos()) instanceof Tile tile) || !tile.allowed(sp)) return;
            UUID who = tile.owner != null ? tile.owner : sp.getUUID();
            String dev = msg.device().trim();
            List<String> mets = List.of();
            if (!dev.isEmpty() && UniversalLinkChannels.validName(dev)) {
                var state = UniversalLinkChannels.get(sp.serverLevel());
                if (state.ownedDevice(who, dev) != null) {
                    mets = new ArrayList<>(state.inspectDevice(sp.serverLevel(), who, dev).metrics());
                }
            }
            NET.send(PacketDistributor.PLAYER.with(() -> sp), new DeviceMetrics(msg.pos(), dev, mets));
        });
        ctx.setPacketHandled(true);
    }

    private static void onSave(SaveLamps msg, Supplier<NetworkEvent.Context> supplier) {
        var ctx = supplier.get();
        ctx.enqueueWork(() -> {
            var sp = ctx.getSender();
            if (sp == null || !sp.serverLevel().hasChunkAt(msg.pos())) return;
            if (!(sp.serverLevel().getBlockEntity(msg.pos()) instanceof Tile tile) || !tile.allowed(sp)) return;
            UUID who = tile.owner != null ? tile.owner : sp.getUUID();
            var ledger = UniversalLinkChannels.get(sp.serverLevel());
            for (int i = 0; i < LAMPS; i++) {
                LampConfig lc = msg.lamps().get(i);
                if (!lc.device().isEmpty() && ledger.ownedDevice(who, lc.device()) == null) {
                    sp.displayClientMessage(Component.translatable("ied.link.denied"), true);
                    return;
                }
                tile.lamps[i] = lc;
            }
            tile.owner = who;
            tile.sync();
            sp.displayClientMessage(Component.translatable("ied.mp.saved"), true);
        });
        ctx.setPacketHandled(true);
    }

    private PilotStatusBank() {
        super(BlockBehaviour.Properties.of().strength(2.5f).sound(SoundType.METAL).noOcclusion());
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(BlockStateProperties.FACING);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(BlockStateProperties.FACING, c.getClickedFace());
    }

    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new Tile(p, s); }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        if (l.isClientSide || t != TYPE.get()) return null;
        return (lvl, pos, st, be) -> { if (be instanceof Tile tile) tile.tickServer((ServerLevel) lvl); };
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
        var ed = KeypadSecurity.canEdit(sp.serverLevel(), pos);
        if (!ed.allowed()) {
            l.playSound(null, pos, net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BASS.value(), net.minecraft.sounds.SoundSource.BLOCKS, 0.7f, 0.6f);
            sp.displayClientMessage(Component.literal(ed.reason()), true);
            return InteractionResult.CONSUME;
        }
        UUID who = tile.owner != null ? tile.owner : sp.getUUID();
        var devs = UniversalLinkChannels.get(sp.serverLevel()).ownedDevices(who);
        NET.send(PacketDistributor.PLAYER.with(() -> sp), new OpenScreen(pos, Arrays.asList(tile.lamps), devs));
        return InteractionResult.CONSUME;
    }

    static final class Tile extends BlockEntity {
        UUID owner;
        int litMask = 0;
        final LampConfig[] lamps = {LampConfig.def(0), LampConfig.def(1), LampConfig.def(2), LampConfig.def(3)};

        Tile(BlockPos p, BlockState s) { super(TYPE.get(), p, s); }

        boolean allowed(ServerPlayer p) {
            return p.serverLevel() == level && !p.isSpectator() && p.getAbilities().mayBuild
                && p.distanceToSqr(Vec3.atCenterOf(worldPosition)) <= 64
                && (owner == null || owner.equals(p.getUUID()) || p.hasPermissions(2));
        }

        void tickServer(ServerLevel level) {
            if (((level.getGameTime() + worldPosition.hashCode()) & 7) != 0 || owner == null) return;
            var ch = UniversalLinkChannels.get(level);
            long now = level.getGameTime();
            int nextMask = 0;
            for (int i = 0; i < LAMPS; i++) {
                LampConfig lc = lamps[i];
                if (lc.device().isEmpty() || lc.metric().isEmpty()) continue;
                IcsSignalBus.Reading r = ch.deviceReading(level, owner, lc.device(), lc.metric(), now);
                if (r != null && r.value().isPresent() && lc.matches(r.value().getAsDouble())) {
                    nextMask |= (1 << i);
                }
            }
            if (nextMask != litMask) {
                litMask = nextMask;
                sync();
            }
        }

        void sync() {
            setChanged();
            if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }

        private void writeView(CompoundTag tag) {
            if (owner != null) tag.putUUID("Owner", owner);
            tag.putInt("LitMask", litMask);
            var list = new ListTag();
            for (int i = 0; i < LAMPS; i++) {
                var lt = new CompoundTag();
                LampConfig l = lamps[i];
                lt.putString("L", l.label()); lt.putString("D", l.device()); lt.putString("M", l.metric());
                lt.putBoolean("G", l.geq()); lt.putDouble("T", l.threshold());
                lt.putInt("C", l.colorIdx()); lt.putBoolean("B", l.blink());
                list.add(lt);
            }
            tag.put("Lamps", list);
        }

        @Override public CompoundTag getUpdateTag() { var t = new CompoundTag(); writeView(t); return t; }
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
        @Override protected void saveAdditional(CompoundTag t) { super.saveAdditional(t); writeView(t); }

        @Override public void load(CompoundTag tag) {
            super.load(tag);
            owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
            litMask = tag.getInt("LitMask");
            if (tag.contains("Lamps", Tag.TAG_LIST)) {
                var list = tag.getList("Lamps", Tag.TAG_COMPOUND);
                for (int i = 0; i < Math.min(LAMPS, list.size()); i++) {
                    var lt = list.getCompound(i);
                    lamps[i] = new LampConfig(lt.getString("L"), lt.getString("D"), lt.getString("M"),
                        !lt.contains("G") || lt.getBoolean("G"), lt.getDouble("T"), lt.getInt("C"), lt.getBoolean("B"));
                }
            }
        }
    }
}
