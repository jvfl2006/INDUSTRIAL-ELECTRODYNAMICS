package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.ChatFormatting;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.RegistryObject;

/**
 * 3D Analog Rotary Aperture Controller for RbmkRodConsoleBlock.
 * 1-click grabs the rotor so moving the mouse left/right (or scrolling) rotates the dial smoothly.
 */
public final class RbmkRodRotorBlock extends Block implements EntityBlock {
    public static final String ID = "rbmk_rod_rotor";
    static void init() {}

    static final RegistryObject<RbmkRodRotorBlock> BLOCK = LabRegistry.BLOCKS.register(ID, RbmkRodRotorBlock::new);
    static final RegistryObject<Item> ITEM = LabRegistry.ITEMS.register(ID, () -> new BlockItem(BLOCK.get(), new Item.Properties()));
    static final RegistryObject<BlockEntityType<Tile>> TYPE = LabRegistry.ENTITIES.register(ID,
        () -> BlockEntityType.Builder.of(Tile::new, BLOCK.get()).build(null));

    private static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(IndustrialElectrodynamics.MOD_ID, "rbmk_rod_rotor"), () -> "1", "1"::equals, "1"::equals);

    record OpenGrab(BlockPos pos, int targetPct, int selectedCount) {
        OpenGrab(FriendlyByteBuf b) { this(b.readBlockPos(), b.readVarInt(), b.readVarInt()); }
        void put(FriendlyByteBuf b) { b.writeBlockPos(pos); b.writeVarInt(targetPct); b.writeVarInt(selectedCount); }
    }

    record SetRotorPct(BlockPos pos, int pct) {
        SetRotorPct(FriendlyByteBuf b) { this(b.readBlockPos(), b.readVarInt()); }
        void put(FriendlyByteBuf b) { b.writeBlockPos(pos); b.writeVarInt(pct); }
    }

    static {
        NET.registerMessage(0, OpenGrab.class, OpenGrab::put, OpenGrab::new, (msg, ctx) -> {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> RbmkRodRotorClient.openGrab(msg)));
            ctx.get().setPacketHandled(true);
        });
        NET.registerMessage(1, SetRotorPct.class, SetRotorPct::put, SetRotorPct::new, (msg, ctx) -> {
            ctx.get().enqueueWork(() -> {
                ServerPlayer sp = ctx.get().getSender();
                if (sp == null) return;
                ServerLevel sl = sp.serverLevel();
                if (!sl.hasChunkAt(msg.pos) || !(sl.getBlockEntity(msg.pos) instanceof Tile t)) return;
                applyPctFromPlayer(sl, sp, t, msg.pct);
            });
            ctx.get().setPacketHandled(true);
        });
    }

    static void sendSetPct(BlockPos pos, int pct) {
        NET.sendToServer(new SetRotorPct(pos, pct));
    }

    private static void applyPctFromPlayer(ServerLevel sl, ServerPlayer sp, Tile t, int rawPct) {
        BlockPos pos = t.getBlockPos();
        KeypadSecurity.EditCheck chk = KeypadSecurity.canEdit(sl, pos);
        if (!chk.allowed()) {
            sp.displayClientMessage(Component.literal(chk.reason()).withStyle(ChatFormatting.RED), true);
            sl.playSound(null, pos, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.7f, 0.6f);
            t.sync();
            return;
        }
        int nextPct = Math.max(0, Math.min(100, rawPct));
        if (t.interlockPos != null && nextPct > 0) {
            var il = StartupSequencer.checkInterlock(sl, t.interlockPos);
            if (!il.released() && !KeypadSecurity.isUnsafeTestActive(sl, pos, t.interlockPos)) {
                sl.playSound(null, pos, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.7f, 0.6f);
                sp.displayClientMessage(Component.literal("INTERLOCK BLOQUEADO: " + il.blocker()).withStyle(ChatFormatting.RED), true);
                t.sync();
                return;
            }
        }
        if (t.consoleMasterPos == null) return;
        boolean changed = t.targetPct != nextPct;
        t.targetPct = nextPct;
        int applied = RbmkRodConsoleBlock.applyRotorToSelected(sl, t.consoleMasterPos, t.targetPct);
        t.refreshStatus(sl);
        t.setChanged();
        t.sync();
        if (changed && applied > 0) {
            sl.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.25f, 0.85f + (t.targetPct / 100f) * 0.6f);
        }
    }

    public RbmkRodRotorBlock() {
        super(Properties.of().strength(3.0f).sound(SoundType.METAL).noOcclusion());
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Tile(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return type == TYPE.get() ? (l, p, s, be) -> ((Tile) be).tickServer((ServerLevel) l) : null;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp) || !(level.getBlockEntity(pos) instanceof Tile t)) {
            return InteractionResult.PASS;
        }
        ServerLevel sl = sp.serverLevel();
        ItemStack stack = player.getItemInHand(hand);

        // 1. Reactor Master Key + Shift: link/unlink StartupSequencer interlock
        if (stack.getItem() instanceof ReactorMasterKeyItem && player.isShiftKeyDown()) {
            if (t.interlockPos != null) {
                t.interlockPos = null;
                sp.displayClientMessage(Component.literal("Rotor Interlock: OFF").withStyle(ChatFormatting.YELLOW), true);
            } else {
                var masters = StartupSequencer.findNearbyMasters(sl, pos, 32);
                if (masters.isEmpty()) {
                    sp.displayClientMessage(Component.literal("Nenhum Console Mestre próximo encontrado.").withStyle(ChatFormatting.RED), true);
                } else {
                    t.interlockPos = masters.get(0);
                    sp.displayClientMessage(Component.literal("Rotor Interlock: ON (" + t.interlockPos.toShortString() + ")").withStyle(ChatFormatting.GREEN), true);
                }
            }
            t.setChanged();
            t.sync();
            sl.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.45f, 1.1f);
            return InteractionResult.CONSUME;
        }

        // 2. UniversalLinkItem OR Shift+Empty: link/cycle to nearby RbmkRodConsoleBlock master
        if (stack.getItem() instanceof UniversalLinkItem || player.isShiftKeyDown()) {
            KeypadSecurity.EditCheck chk = KeypadSecurity.canEdit(sl, pos);
            if (!chk.allowed()) {
                sp.displayClientMessage(Component.literal(chk.reason()).withStyle(ChatFormatting.RED), true);
                sl.playSound(null, pos, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.6f, 0.6f);
                return InteractionResult.CONSUME;
            }
            List<BlockPos> consoles = findNearbyConsoles(sl, pos, 24);
            if (consoles.isEmpty()) {
                sp.displayClientMessage(Component.literal("Nenhum Seletor de Barras RBMK encontrado em 24 blocos.").withStyle(ChatFormatting.YELLOW), true);
                return InteractionResult.CONSUME;
            }
            int curIdx = t.consoleMasterPos == null ? -1 : consoles.indexOf(t.consoleMasterPos);
            BlockPos next = consoles.get((curIdx + 1) % consoles.size());
            t.consoleMasterPos = next;
            t.refreshStatus(sl);
            t.setChanged();
            t.sync();
            sp.displayClientMessage(Component.literal("Rotor vinculado ao Seletor @ " + next.toShortString()).withStyle(ChatFormatting.GREEN), true);
            sl.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.5f, 1.3f);
            return InteractionResult.CONSUME;
        }

        // 3. Check Keypad / 2FA Edit Lock
        KeypadSecurity.EditCheck chk = KeypadSecurity.canEdit(sl, pos);
        if (!chk.allowed()) {
            sp.displayClientMessage(Component.literal(chk.reason()).withStyle(ChatFormatting.RED), true);
            sl.playSound(null, pos, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.7f, 0.6f);
            return InteractionResult.CONSUME;
        }

        if (t.consoleMasterPos == null) {
            sp.displayClientMessage(Component.literal("Vincule este Rotor a um Seletor de Barras RBMK (Shift+Clique ou Linking Tool).").withStyle(ChatFormatting.YELLOW), true);
            return InteractionResult.CONSUME;
        }

        // 4. 1-click grabs the rotor (mouse lock & smooth turn)
        t.refreshStatus(sl);
        t.sync();
        NET.send(PacketDistributor.PLAYER.with(() -> sp), new OpenGrab(pos, t.targetPct, t.selectedCount));
        return InteractionResult.CONSUME;
    }

    private static List<BlockPos> findNearbyConsoles(ServerLevel sl, BlockPos center, int radius) {
        List<BlockPos> masters = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        for (int dx = -radius; dx <= radius; dx += 2) {
            for (int dy = -6; dy <= 6; dy++) {
                for (int dz = -radius; dz <= radius; dz += 2) {
                    BlockPos p = center.offset(dx, dy, dz);
                    if (!sl.hasChunkAt(p)) continue;
                    if (sl.getBlockEntity(p) instanceof RbmkRodConsoleBlock.Tile) {
                        Direction f = sl.getBlockState(p).getValue(BlockStateProperties.HORIZONTAL_FACING);
                        var wall = RbmkRodConsoleBlock.collectWall(sl, p, f);
                        var layout = ThermalWall.compute(wall.keySet(), new ThermalWall.Cell(0, 0));
                        var master = wall.get(new ThermalWall.Cell(layout.minU(), layout.minV()));
                        if (master != null && seen.add(master.getBlockPos())) {
                            masters.add(master.getBlockPos());
                        }
                    }
                }
            }
        }
        masters.sort(Comparator.comparingDouble(p -> p.distSqr(center)));
        return masters;
    }

    public static final class Tile extends BlockEntity {
        BlockPos consoleMasterPos;
        BlockPos interlockPos;
        int targetPct = 0;
        int selectedCount = 0;
        boolean lockedBySecurity = false;
        float clientAngle = 135f;

        public Tile(BlockPos pos, BlockState state) {
            super(TYPE.get(), pos, state);
        }

        void tickServer(ServerLevel sl) {
            if (((sl.getGameTime() + worldPosition.hashCode()) & 15) == 0) {
                int prevSel = selectedCount;
                boolean prevLock = lockedBySecurity;
                refreshStatus(sl);
                if (prevSel != selectedCount || prevLock != lockedBySecurity) sync();
            }
        }

        void refreshStatus(ServerLevel sl) {
            lockedBySecurity = !KeypadSecurity.canEdit(sl, worldPosition).allowed();
            if (consoleMasterPos != null && sl.hasChunkAt(consoleMasterPos)
                    && sl.getBlockEntity(consoleMasterPos) instanceof RbmkRodConsoleBlock.Tile c) {
                selectedCount = RbmkRodConsoleBlock.countSelected(c.selected);
            } else {
                selectedCount = 0;
            }
        }

        void sync() {
            if (level != null && !level.isClientSide) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            }
        }

        @Override
        protected void saveAdditional(CompoundTag tag) {
            super.saveAdditional(tag);
            if (consoleMasterPos != null) tag.putLong("ConsoleMaster", consoleMasterPos.asLong());
            if (interlockPos != null) tag.putLong("Interlock", interlockPos.asLong());
            tag.putInt("TargetPct", targetPct);
        }

        @Override
        public void load(CompoundTag tag) {
            super.load(tag);
            consoleMasterPos = tag.contains("ConsoleMaster") ? BlockPos.of(tag.getLong("ConsoleMaster")) : null;
            interlockPos = tag.contains("Interlock") ? BlockPos.of(tag.getLong("Interlock")) : null;
            targetPct = Math.max(0, Math.min(100, tag.getInt("TargetPct")));
            selectedCount = tag.getInt("SelectedCount");
            lockedBySecurity = tag.getBoolean("Locked");
        }

        @Override
        public CompoundTag getUpdateTag() {
            CompoundTag tag = super.getUpdateTag();
            if (consoleMasterPos != null) tag.putLong("ConsoleMaster", consoleMasterPos.asLong());
            if (interlockPos != null) tag.putLong("Interlock", interlockPos.asLong());
            tag.putInt("TargetPct", targetPct);
            tag.putInt("SelectedCount", selectedCount);
            tag.putBoolean("Locked", lockedBySecurity);
            return tag;
        }

        @Override
        public ClientboundBlockEntityDataPacket getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }
    }
}
