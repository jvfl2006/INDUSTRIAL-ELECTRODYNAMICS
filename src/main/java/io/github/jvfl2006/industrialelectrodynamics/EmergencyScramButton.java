package io.github.jvfl2006.industrialelectrodynamics;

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

/** 3D Mushroom Emergency SCRAM Button that latches and triggers up to 3 targets simultaneously + Redstone 15. */
public final class EmergencyScramButton extends Block implements EntityBlock {
    public static final String ID = "emergency_scram_button";
    static final int TARGETS = 3;

    static final RegistryObject<EmergencyScramButton> BLOCK = LabRegistry.BLOCKS.register(ID, EmergencyScramButton::new);
    static final RegistryObject<Item> ITEM = LabRegistry.ITEMS.register(ID, () -> new BlockItem(BLOCK.get(), new Item.Properties()));
    static final RegistryObject<BlockEntityType<Tile>> TYPE = LabRegistry.ENTITIES.register(ID,
        () -> BlockEntityType.Builder.of(Tile::new, BLOCK.get()).build(null));

    private static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(IndustrialElectrodynamics.MOD_ID, "scram_mushroom"), () -> "1", "1"::equals, "1"::equals);

    record OpenScreen(BlockPos pos, boolean latched, List<String> targetDevs, List<String> targetCmds, List<String> devices) {
        static OpenScreen read(FriendlyByteBuf b) {
            BlockPos p = b.readBlockPos(); boolean l = b.readBoolean();
            var td = new ArrayList<String>(TARGETS); var tc = new ArrayList<String>(TARGETS);
            for (int i = 0; i < TARGETS; i++) { td.add(b.readUtf(32)); tc.add(b.readUtf(64)); }
            int dc = Math.min(128, b.readVarInt()); var ds = new ArrayList<String>(dc);
            for (int i = 0; i < dc; i++) ds.add(b.readUtf(32));
            return new OpenScreen(p, l, List.copyOf(td), List.copyOf(tc), List.copyOf(ds));
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(pos); b.writeBoolean(latched);
            for (int i = 0; i < TARGETS; i++) {
                b.writeUtf(i < targetDevs.size() ? targetDevs.get(i) : "", 32);
                b.writeUtf(i < targetCmds.size() ? targetCmds.get(i) : "", 64);
            }
            int dc = Math.min(128, devices.size()); b.writeVarInt(dc);
            for (int i = 0; i < dc; i++) b.writeUtf(devices.get(i), 32);
        }
    }

    record SaveScram(BlockPos pos, boolean resetLatch, List<String> targetDevs, List<String> targetCmds) {
        static SaveScram read(FriendlyByteBuf b) {
            BlockPos p = b.readBlockPos(); boolean r = b.readBoolean();
            var td = new ArrayList<String>(TARGETS); var tc = new ArrayList<String>(TARGETS);
            for (int i = 0; i < TARGETS; i++) { td.add(b.readUtf(32)); tc.add(b.readUtf(64)); }
            return new SaveScram(p, r, List.copyOf(td), List.copyOf(tc));
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(pos); b.writeBoolean(resetLatch);
            for (int i = 0; i < TARGETS; i++) {
                b.writeUtf(i < targetDevs.size() ? targetDevs.get(i) : "", 32);
                b.writeUtf(i < targetCmds.size() ? targetCmds.get(i) : "", 64);
            }
        }
    }

    static void init() {
        NET.registerMessage(0, OpenScreen.class, OpenScreen::put, OpenScreen::read,
            (m, c) -> {
                var ctx = c.get();
                ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> EmergencyScramClient.open(m)));
                ctx.setPacketHandled(true);
            }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        NET.registerMessage(1, SaveScram.class, SaveScram::put, SaveScram::read,
            EmergencyScramButton::onSave, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    static void submitSave(BlockPos pos, boolean resetLatch, List<String> devs, List<String> cmds) {
        NET.sendToServer(new SaveScram(pos, resetLatch, devs, cmds));
    }

    private static void onSave(SaveScram msg, Supplier<NetworkEvent.Context> supplier) {
        var ctx = supplier.get();
        ctx.enqueueWork(() -> {
            var sp = ctx.getSender();
            if (sp == null || !sp.serverLevel().hasChunkAt(msg.pos())) return;
            if (!(sp.serverLevel().getBlockEntity(msg.pos()) instanceof Tile tile) || !tile.allowed(sp)) return;
            UUID who = tile.owner != null ? tile.owner : sp.getUUID();
            var ledger = UniversalLinkChannels.get(sp.serverLevel());
            for (int i = 0; i < TARGETS; i++) {
                String d = i < msg.targetDevs().size() ? msg.targetDevs().get(i).trim() : "";
                if (!d.isEmpty() && ledger.ownedDevice(who, d) == null) {
                    sp.displayClientMessage(Component.translatable("ied.link.denied"), true);
                    return;
                }
                tile.devs[i] = d;
                tile.cmds[i] = i < msg.targetCmds().size() ? msg.targetCmds().get(i).trim() : "";
            }
            tile.owner = who;
            if (msg.resetLatch()) tile.latched = false;
            tile.sync();
            sp.serverLevel().updateNeighborsAt(msg.pos(), BLOCK.get());
            sp.displayClientMessage(Component.translatable("ied.mp.saved"), true);
        });
        ctx.setPacketHandled(true);
    }

    private static void sendOpen(ServerPlayer sp, Tile tile) {
        UUID who = tile.owner != null ? tile.owner : sp.getUUID();
        var devs = UniversalLinkChannels.get(sp.serverLevel()).ownedDevices(who);
        NET.send(PacketDistributor.PLAYER.with(() -> sp),
            new OpenScreen(tile.getBlockPos(), tile.latched, Arrays.asList(tile.devs), Arrays.asList(tile.cmds), devs));
    }

    private EmergencyScramButton() {
        super(BlockBehaviour.Properties.of().strength(3.5f).sound(SoundType.METAL).noOcclusion());
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(BlockStateProperties.FACING);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(BlockStateProperties.FACING, c.getClickedFace());
    }

    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new Tile(p, s); }
    @Override public boolean isSignalSource(BlockState s) { return true; }
    @Override public int getSignal(BlockState s, BlockGetter l, BlockPos p, Direction d) {
        return l.getBlockEntity(p) instanceof Tile t && t.latched ? 15 : 0;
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
        if (pl.isShiftKeyDown() || pl.getItemInHand(hand).getItem() instanceof UniversalLinkItem) {
            var ed = KeypadSecurity.canEdit(sp.serverLevel(), pos);
            if (!ed.allowed()) {
                l.playSound(null, pos, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.7f, 0.6f);
                sp.displayClientMessage(Component.literal(ed.reason()), true);
                return InteractionResult.CONSUME;
            }
            sendOpen(sp, tile);
            return InteractionResult.CONSUME;
        }
        if (tile.latched) {
            tile.latched = false;
            tile.sync();
            l.updateNeighborsAt(pos, this);
            l.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.7f, 1.3f);
            sp.displayClientMessage(Component.literal("SCRAM destravado / resetado."), true);
            return InteractionResult.CONSUME;
        }
        tile.latched = true;
        tile.sync();
        l.updateNeighborsAt(pos, this);
        l.playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.9f, 0.6f);
        l.playSound(null, pos, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS, 0.9f, 0.5f);
        UUID who = tile.owner != null ? tile.owner : sp.getUUID();
        var ch = UniversalLinkChannels.get(sp.serverLevel());
        int hits = 0;
        for (int i = 0; i < TARGETS; i++) {
            if (!tile.devs[i].isEmpty() && !tile.cmds[i].isEmpty()) {
                var res = ch.dispatchDeviceControl(sp.serverLevel(), who, tile.devs[i], tile.cmds[i], "1");
                if (res.ok()) hits++;
            }
        }
        sp.displayClientMessage(Component.literal("SCRAM ACIONADO! (" + hits + " alvos disparados)"), true);
        return InteractionResult.CONSUME;
    }

    static final class Tile extends BlockEntity {
        UUID owner;
        boolean latched;
        final String[] devs = {"", "", ""};
        final String[] cmds = {"rbmk_az5", "trip", "test"};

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
            tag.putBoolean("Latched", latched);
            for (int i = 0; i < TARGETS; i++) {
                tag.putString("D" + i, devs[i]);
                tag.putString("C" + i, cmds[i]);
            }
        }

        @Override public CompoundTag getUpdateTag() { var t = new CompoundTag(); writeView(t); return t; }
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
        @Override protected void saveAdditional(CompoundTag t) { super.saveAdditional(t); writeView(t); }

        @Override public void load(CompoundTag tag) {
            super.load(tag);
            owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
            latched = tag.getBoolean("Latched");
            for (int i = 0; i < TARGETS; i++) {
                if (tag.contains("D" + i)) devs[i] = tag.getString("D" + i);
                if (tag.contains("C" + i)) cmds[i] = tag.getString("C" + i);
            }
        }
    }
}
