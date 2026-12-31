package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.ics.UniversalLinkChannels;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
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

/**
 * Modular auto-expanding RBMK Control Rod Console (ThermalWall multiblock).
 * Auto-detects HBM MachineRbmkConsoleBlockEntity 15x15 matrix and separates
 * CONTROL rods, FUEL channels, BOILERs, and other structural columns.
 */
public final class RbmkRodConsoleBlock extends Block implements EntityBlock {
    public static final String ID = "rbmk_rod_console";
    static void init() {}

    public static final byte COL_EMPTY = 0;
    public static final byte COL_ROD = 1;
    public static final byte COL_FUEL = 2;
    public static final byte COL_BOILER = 3;
    public static final byte COL_OTHER = 4;

    static final RegistryObject<RbmkRodConsoleBlock> BLOCK = LabRegistry.BLOCKS.register(ID, RbmkRodConsoleBlock::new);
    static final RegistryObject<Item> ITEM = LabRegistry.ITEMS.register(ID, () -> new BlockItem(BLOCK.get(), new Item.Properties()));
    static final RegistryObject<BlockEntityType<Tile>> TYPE = LabRegistry.ENTITIES.register(ID,
        () -> BlockEntityType.Builder.of(Tile::new, BLOCK.get()).build(null));

    private static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(IndustrialElectrodynamics.MOD_ID, "rbmk_rod_console"), () -> "1", "1"::equals, "1"::equals);

    record OpenScreen(BlockPos masterPos, String device, int activeGroup, byte[] colTypes, byte[] colLevels,
                      byte[] groupMask, byte[] selected, boolean locked) {
        static OpenScreen read(FriendlyByteBuf b) {
            return new OpenScreen(b.readBlockPos(), b.readUtf(32), b.readVarInt(),
                b.readByteArray(225), b.readByteArray(225), b.readByteArray(225), b.readByteArray(225), b.readBoolean());
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(masterPos); b.writeUtf(device, 32); b.writeVarInt(activeGroup);
            b.writeByteArray(colTypes); b.writeByteArray(colLevels); b.writeByteArray(groupMask); b.writeByteArray(selected);
            b.writeBoolean(locked);
        }
    }

    record RodAction(BlockPos masterPos, int kind, int arg, byte[] maskOrSelected) {
        // kind: 0=setPct(arg 0..100), 1=deltaPct(arg -100..100), 2=az5, 3=setActiveGroup(arg 0..5), 4=saveGroups(mask)
        static RodAction read(FriendlyByteBuf b) {
            return new RodAction(b.readBlockPos(), b.readVarInt(), b.readVarInt(), b.readByteArray(225));
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(masterPos); b.writeVarInt(kind); b.writeVarInt(arg); b.writeByteArray(maskOrSelected);
        }
    }

    static {
        NET.registerMessage(0, OpenScreen.class, OpenScreen::put, OpenScreen::read, (msg, ctx) -> {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> RbmkRodConsoleClient.openScreen(msg)));
            ctx.get().setPacketHandled(true);
        });
        NET.registerMessage(1, RodAction.class, RodAction::put, RodAction::read, (msg, ctx) -> {
            ctx.get().enqueueWork(() -> {
                ServerPlayer sp = ctx.get().getSender();
                if (sp == null) return;
                ServerLevel sl = sp.serverLevel();
                if (!sl.hasChunkAt(msg.masterPos) || !(sl.getBlockEntity(msg.masterPos) instanceof Tile t)) return;
                handleAction(sl, sp, t, msg.kind, msg.arg, msg.maskOrSelected);
            });
            ctx.get().setPacketHandled(true);
        });
    }

    static void sendAction(BlockPos masterPos, int kind, int arg, byte[] payload) {
        NET.sendToServer(new RodAction(masterPos, kind, arg, payload == null ? new byte[0] : payload));
    }

    /** Pure classifier for HBM RBMK ColumnType enum names (safe for unit tests). */
    public static byte classifyColumnType(String typeName) {
        return ThermalWall.classifyColumnType(typeName);
    }

    public RbmkRodConsoleBlock() {
        super(Properties.of().strength(3.0f).sound(SoundType.METAL));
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
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof Tile t && placer != null) {
            t.owner = placer.getUUID();
            t.setChanged();
        }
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
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        ServerLevel sl = sp.serverLevel();
        Direction face = state.getValue(BlockStateProperties.HORIZONTAL_FACING);

        Map<ThermalWall.Cell, Tile> wall = collectWall(sl, pos, face);
        ThermalWall.Layout layout = ThermalWall.compute(wall.keySet(), new ThermalWall.Cell(0, 0));
        Tile master = wall.get(new ThermalWall.Cell(layout.minU(), layout.minV()));
        if (master == null) return InteractionResult.PASS;

        ItemStack stack = player.getItemInHand(hand);
        if (stack.getItem() instanceof UniversalLinkItem) {
            String selected = UniversalLinkItem.selected(stack);
            if (selected.isEmpty()) {
                sp.displayClientMessage(Component.literal("Selecione um Console RBMK (ou dispositivo ROR) com a Linking Tool primeiro.").withStyle(ChatFormatting.YELLOW), true);
                return InteractionResult.CONSUME;
            }
            UUID owner = master.owner != null ? master.owner : sp.getUUID();
            master.owner = owner;
            master.device = selected;
            var entry = UniversalLinkChannels.get(sl).ownedDevice(owner, selected);
            master.consolePos = (entry == null || entry.targets().isEmpty()) ? null : BlockPos.of(entry.targets().get(0).pos());
            master.sampleConsole(sl, true);
            master.setChanged();
            master.sync();
            sp.displayClientMessage(Component.literal("Console de Barras vinculado a: " + selected + " (" + layout.width() + "x" + layout.height() + ")").withStyle(ChatFormatting.GREEN), true);
            sl.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.5f, 1.2f);
            return InteractionResult.CONSUME;
        }

        // Shift + empty hand: open configuration & group editor screen
        if (player.isShiftKeyDown() || hit.getDirection() != face) {
            master.sampleConsole(sl, true);
            boolean locked = isEditLocked(sl, master.getBlockPos(), master);
            NET.send(PacketDistributor.PLAYER.with(() -> sp),
                new OpenScreen(master.getBlockPos(), master.device, master.activeGroup,
                    master.colTypes, master.colLevels, master.groupMask, master.selected, locked));
            return InteractionResult.CONSUME;
        }

        // Compute normalized (wallU, wallV) across the full multiblock face (0..1 left->right, 0..1 bottom->top)
        Vec3 local = hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        Direction right = ModularPanel.right(face);
        double uLocal = 0.5 + (local.x - 0.5) * right.getStepX() + (local.z - 0.5) * right.getStepZ();
        double vLocal = local.y; // 0 = bottom, 1 = top
        double wallU = (layout.localU() + Math.max(0, Math.min(1, uLocal))) / layout.width();
        double wallV = ((layout.height() - 1 - layout.localV()) + Math.max(0, Math.min(1, vLocal))) / layout.height();

        // Bottom Control Dock: wallV in [0.03, 0.20]
        if (wallV >= 0.02 && wallV <= 0.21) {
            handleDockClick(sl, sp, master, wallU);
            return InteractionResult.CONSUME;
        }

        // 15x15 Reactor Matrix: wallV in [0.23, 0.89]
        if (wallV >= 0.23 && wallV <= 0.89) {
            double aspect = (double) layout.width() / Math.max(1, layout.height());
            double gridH = 0.66;
            double gridW = Math.min(0.92, gridH / Math.max(0.25, aspect));
            double leftU = 0.5 - gridW / 2.0;
            if (wallU >= leftU && wallU <= leftU + gridW) {
                int col = Math.max(0, Math.min(14, (int) (((wallU - leftU) / gridW) * 15.0)));
                int row = Math.max(0, Math.min(14, (int) (((0.89 - wallV) / gridH) * 15.0)));
                int idx = row * 15 + col;
                if (master.colTypes[idx] == COL_ROD) {
                    master.selected[idx] = (byte) (master.selected[idx] == 0 ? 1 : 0);
                    master.activeGroup = 5; // switch to SEL
                    master.setChanged();
                    master.sync();
                    sl.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.35f, 1.4f);
                }
            }
        }
        return InteractionResult.CONSUME;
    }

    private static void handleDockClick(ServerLevel sl, ServerPlayer sp, Tile master, double wallU) {
        // 10 button zones across 0.04..0.96
        if (wallU < 0.12) {
            handleAction(sl, sp, master, 3, (master.activeGroup + 5) % 6, null);
        } else if (wallU < 0.22) {
            handleAction(sl, sp, master, 3, (master.activeGroup + 1) % 6, null);
        } else if (wallU < 0.31) {
            handleAction(sl, sp, master, 0, 0, null);
        } else if (wallU < 0.40) {
            handleAction(sl, sp, master, 0, 25, null);
        } else if (wallU < 0.49) {
            handleAction(sl, sp, master, 0, 50, null);
        } else if (wallU < 0.58) {
            handleAction(sl, sp, master, 0, 75, null);
        } else if (wallU < 0.67) {
            handleAction(sl, sp, master, 0, 100, null);
        } else if (wallU < 0.76) {
            handleAction(sl, sp, master, 1, -5, null);
        } else if (wallU < 0.85) {
            handleAction(sl, sp, master, 1, 5, null);
        } else {
            handleAction(sl, sp, master, 2, 0, null);
        }
    }

    private static boolean isEditLocked(ServerLevel sl, BlockPos masterPos, Tile master) {
        KeypadSecurity.EditCheck chk = KeypadSecurity.canEdit(sl, masterPos);
        return !chk.allowed();
    }

    private static void handleAction(ServerLevel sl, ServerPlayer sp, Tile master, int kind, int arg, byte[] payload) {
        if (kind == 3) {
            master.activeGroup = Math.max(0, Math.min(5, arg));
            master.setChanged();
            master.sync();
            sl.playSound(null, master.getBlockPos(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.4f, 1.3f);
            return;
        }
        if (kind == 4 && payload != null && payload.length == 225) {
            KeypadSecurity.EditCheck chk = KeypadSecurity.canEdit(sl, master.getBlockPos());
            if (!chk.allowed()) {
                sp.displayClientMessage(Component.literal(chk.reason()).withStyle(ChatFormatting.RED), true);
                return;
            }
            System.arraycopy(payload, 0, master.groupMask, 0, 225);
            master.setChanged();
            master.sync();
            return;
        }
        if (kind == 2) {
            // AZ-5 SCRAM is ALWAYS permitted for safety
            if (executeHbmControl(sl, master, 1, 0.0, new int[0])) {
                master.scramActive = true;
                master.sampleConsole(sl, true);
                sl.playSound(null, master.getBlockPos(), SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.6f, 0.8f);
                sp.displayClientMessage(Component.literal("AZ-5 SCRAM ACIONADO! Todas as barras inseridas (0%).").withStyle(ChatFormatting.RED), true);
            } else {
                sp.displayClientMessage(Component.literal("Console RBMK não encontrado ou offline.").withStyle(ChatFormatting.YELLOW), true);
            }
            return;
        }

        KeypadSecurity.EditCheck chk = KeypadSecurity.canEdit(sl, master.getBlockPos());
        if (!chk.allowed()) {
            sp.displayClientMessage(Component.literal(chk.reason()).withStyle(ChatFormatting.RED), true);
            sl.playSound(null, master.getBlockPos(), SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.5f, 0.7f);
            return;
        }

        master.sampleConsole(sl, true);
        List<Integer> targets = new ArrayList<>();
        for (int i = 0; i < 225; i++) {
            if (master.colTypes[i] != COL_ROD) continue;
            boolean match = switch (master.activeGroup) {
                case 0 -> true;
                case 1, 2, 3, 4 -> (master.groupMask[i] & (1 << (master.activeGroup - 1))) != 0;
                case 5 -> master.selected[i] != 0;
                default -> false;
            };
            if (match) targets.add(i);
        }
        if (targets.isEmpty()) {
            sp.displayClientMessage(Component.literal("Nenhuma barra de controle no grupo/seleção atual.").withStyle(ChatFormatting.YELLOW), true);
            return;
        }

        double targetPct;
        if (kind == 0) {
            targetPct = Math.max(0, Math.min(100, arg));
        } else {
            double avg = 0;
            for (int idx : targets) avg += master.colLevels[idx] & 0xFF;
            avg /= targets.size();
            targetPct = Math.max(0, Math.min(100, Math.round(avg + arg)));
        }

        int[] arr = targets.stream().mapToInt(Integer::intValue).toArray();
        if (executeHbmControl(sl, master, 0, targetPct / 100.0, arr)) {
            master.scramActive = false;
            master.sampleConsole(sl, true);
            sl.playSound(null, master.getBlockPos(), SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.45f, 1.25f);
            sp.displayClientMessage(Component.literal("Barras (" + arr.length + ") ajustadas para " + (int) targetPct + "%").withStyle(ChatFormatting.AQUA), true);
        } else {
            sp.displayClientMessage(Component.literal("Console RBMK não encontrado ou offline.").withStyle(ChatFormatting.YELLOW), true);
        }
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
                    && nt.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING) == face) {
                    out.put(nextCell, nt);
                    queue.add(Map.entry(nextCell, np));
                }
            }
        }
        return out;
    }

    // --- Reflection Bridge to HBM MachineRbmkConsoleBlockEntity ---
    private record HbmConsoleApi(Class<?> type, Field columns, Field colType, Field colData, Method handleControl) {}
    private static volatile HbmConsoleApi hbmApi;
    private static volatile boolean hbmAttempted;

    private static HbmConsoleApi getHbmApi(ClassLoader loader) {
        if (hbmAttempted) return hbmApi;
        synchronized (RbmkRodConsoleBlock.class) {
            if (!hbmAttempted) {
                try {
                    Class<?> type = Class.forName("com.hbm_m.blockentity.machines.MachineRbmkConsoleBlockEntity", false, loader);
                    Field cols = type.getField("columns");
                    Class<?> colClass = cols.getType().getComponentType();
                    Field cType = colClass.getField("type");
                    Field cData = colClass.getField("data");
                    Method handle = type.getMethod("handleControl", ServerLevel.class, int.class, double.class, int.class, int[].class);
                    hbmApi = new HbmConsoleApi(type, cols, cType, cData, handle);
                } catch (ReflectiveOperationException | LinkageError | SecurityException ignored) {}
                hbmAttempted = true;
            }
        }
        return hbmApi;
    }

    private static BlockEntity resolveConsole(ServerLevel sl, Tile master) {
        if (master.consolePos == null && master.owner != null && !master.device.isEmpty()) {
            var entry = UniversalLinkChannels.get(sl).ownedDevice(master.owner, master.device);
            master.consolePos = (entry == null || entry.targets().isEmpty()) ? null : BlockPos.of(entry.targets().get(0).pos());
        }
        if (master.consolePos == null || !sl.hasChunkAt(master.consolePos)) return null;
        return sl.getBlockEntity(master.consolePos);
    }

    private static boolean executeHbmControl(ServerLevel sl, Tile master, int type, double value, int[] cols) {
        HbmConsoleApi api = getHbmApi(sl.getClass().getClassLoader());
        BlockEntity be = resolveConsole(sl, master);
        if (api == null || be == null || !api.type.isInstance(be)) return false;
        try {
            api.handleControl.invoke(be, sl, type, value, 0, cols);
            return true;
        } catch (ReflectiveOperationException ignored) {
            return false;
        }
    }

    public static final class Tile extends BlockEntity {
        UUID owner;
        String device = "";
        BlockPos consolePos;
        int activeGroup = 0; // 0=ALL, 1..4=GRP1..4, 5=SEL
        boolean scramActive = false;
        boolean lockedBySecurity = false;
        final byte[] colTypes = new byte[225];
        final byte[] colLevels = new byte[225];
        final byte[] colHeats = new byte[225];
        final byte[] groupMask = new byte[225];
        final byte[] selected = new byte[225];

        public Tile(BlockPos pos, BlockState state) {
            super(TYPE.get(), pos, state);
        }

        void tickServer(ServerLevel sl) {
            if (((sl.getGameTime() + worldPosition.hashCode()) & 7) == 0) {
                sampleConsole(sl, false);
            }
        }

        void sampleConsole(ServerLevel sl, boolean force) {
            boolean prevLock = lockedBySecurity;
            lockedBySecurity = !KeypadSecurity.canEdit(sl, worldPosition).allowed();
            HbmConsoleApi api = getHbmApi(sl.getClass().getClassLoader());
            BlockEntity be = resolveConsole(sl, this);
            boolean changed = prevLock != lockedBySecurity || force;
            if (api != null && be != null && api.type.isInstance(be)) {
                try {
                    if (api.columns.get(be) instanceof Object[] cols && cols.length == 225) {
                        for (int i = 0; i < 225; i++) {
                            byte nt = COL_EMPTY, nl = 0, nh = 0;
                            if (cols[i] != null) {
                                nt = classifyColumnType(String.valueOf(api.colType.get(cols[i])));
                                if (api.colData.get(cols[i]) instanceof CompoundTag tag) {
                                    if (nt == COL_ROD) {
                                        nl = (byte) Math.max(0, Math.min(100, Math.round(tag.getDouble("level") * 100.0)));
                                    }
                                    double heat = tag.getDouble("heat");
                                    nh = (byte) Math.max(0, Math.min(100, Math.round(heat / 15.0)));
                                }
                            }
                            if (colTypes[i] != nt || colLevels[i] != nl || colHeats[i] != nh) {
                                colTypes[i] = nt;
                                colLevels[i] = nl;
                                colHeats[i] = nh;
                                changed = true;
                            }
                        }
                    }
                } catch (ReflectiveOperationException ignored) {}
            }
            if (changed) sync();
        }

        void sync() {
            if (level != null && !level.isClientSide) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            }
        }

        @Override
        protected void saveAdditional(CompoundTag tag) {
            super.saveAdditional(tag);
            if (owner != null) tag.putUUID("Owner", owner);
            if (!device.isEmpty()) tag.putString("Device", device);
            if (consolePos != null) tag.putLong("ConsolePos", consolePos.asLong());
            tag.putInt("ActiveGroup", activeGroup);
            tag.putBoolean("Scram", scramActive);
            tag.putByteArray("GroupMask", groupMask);
            tag.putByteArray("Selected", selected);
        }

        @Override
        public void load(CompoundTag tag) {
            super.load(tag);
            owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
            device = tag.getString("Device");
            consolePos = tag.contains("ConsolePos") ? BlockPos.of(tag.getLong("ConsolePos")) : null;
            activeGroup = tag.getInt("ActiveGroup");
            scramActive = tag.getBoolean("Scram");
            lockedBySecurity = tag.getBoolean("Locked");
            copyArr(tag.getByteArray("GroupMask"), groupMask);
            copyArr(tag.getByteArray("Selected"), selected);
            copyArr(tag.getByteArray("ColTypes"), colTypes);
            copyArr(tag.getByteArray("ColLevels"), colLevels);
            copyArr(tag.getByteArray("ColHeats"), colHeats);
        }

        private static void copyArr(byte[] src, byte[] dst) {
            if (src != null && src.length == dst.length) System.arraycopy(src, 0, dst, 0, dst.length);
        }

        @Override
        public CompoundTag getUpdateTag() {
            CompoundTag tag = super.getUpdateTag();
            tag.putBoolean("Locked", lockedBySecurity);
            tag.putByteArray("ColTypes", colTypes);
            tag.putByteArray("ColLevels", colLevels);
            tag.putByteArray("ColHeats", colHeats);
            return tag;
        }

        @Override
        public ClientboundBlockEntityDataPacket getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }
    }
}
