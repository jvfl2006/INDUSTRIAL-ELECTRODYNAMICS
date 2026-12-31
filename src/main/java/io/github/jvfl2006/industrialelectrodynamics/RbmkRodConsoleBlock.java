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
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.RegistryObject;

/**
 * Modular auto-expanding RBMK Control Rod Selector Console (ThermalWall multiblock).
 * Visualizes the 15x15 reactor and stores rod selection for RbmkRodRotorBlock;
 * never executes direct rod movement on the panel itself.
 */
public final class RbmkRodConsoleBlock extends Block implements EntityBlock {
    public static final String ID = "rbmk_rod_console";
    static void init() {}

    public static final byte COL_EMPTY = ThermalWall.COL_EMPTY;
    public static final byte COL_ROD = ThermalWall.COL_ROD;
    public static final byte COL_FUEL = ThermalWall.COL_FUEL;
    public static final byte COL_BOILER = ThermalWall.COL_BOILER;
    public static final byte COL_OTHER = ThermalWall.COL_OTHER;

    static final RegistryObject<RbmkRodConsoleBlock> BLOCK = LabRegistry.BLOCKS.register(ID, RbmkRodConsoleBlock::new);
    static final RegistryObject<Item> ITEM = LabRegistry.ITEMS.register(ID, () -> new BlockItem(BLOCK.get(), new Item.Properties()));
    static final RegistryObject<BlockEntityType<Tile>> TYPE = LabRegistry.ENTITIES.register(ID,
        () -> BlockEntityType.Builder.of(Tile::new, BLOCK.get()).build(null));

    private static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(IndustrialElectrodynamics.MOD_ID, "rbmk_rod_console"), () -> "3", "3"::equals, "3"::equals);

    record OpenScreen(BlockPos masterPos, String device, byte[] colTypes, byte[] colLevels,
                      byte[] colHeats, byte[] rodColors, byte[] customColors, byte[] selected, boolean locked) {
        static OpenScreen read(FriendlyByteBuf b) {
            return new OpenScreen(b.readBlockPos(), b.readUtf(32),
                b.readByteArray(225), b.readByteArray(225), b.readByteArray(225),
                b.readByteArray(225), b.readByteArray(225), b.readByteArray(225), b.readBoolean());
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(masterPos); b.writeUtf(device, 32);
            b.writeByteArray(colTypes); b.writeByteArray(colLevels); b.writeByteArray(colHeats);
            b.writeByteArray(rodColors); b.writeByteArray(customColors); b.writeByteArray(selected); b.writeBoolean(locked);
        }
    }

    record SaveSelection(BlockPos masterPos, byte[] selected, byte[] customColors) {
        static SaveSelection read(FriendlyByteBuf b) {
            return new SaveSelection(b.readBlockPos(), b.readByteArray(225), b.readByteArray(225));
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(masterPos); b.writeByteArray(selected); b.writeByteArray(customColors);
        }
    }

    static {
        NET.registerMessage(0, OpenScreen.class, OpenScreen::put, OpenScreen::read, (msg, ctx) -> {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> RbmkRodConsoleClient.openScreen(msg)));
            ctx.get().setPacketHandled(true);
        });
        NET.registerMessage(1, SaveSelection.class, SaveSelection::put, SaveSelection::read, (msg, ctx) -> {
            ctx.get().enqueueWork(() -> {
                ServerPlayer sp = ctx.get().getSender();
                if (sp == null) return;
                ServerLevel sl = sp.serverLevel();
                if (!sl.hasChunkAt(msg.masterPos) || !(sl.getBlockEntity(msg.masterPos) instanceof Tile t)) return;
                KeypadSecurity.EditCheck chk = KeypadSecurity.canEdit(sl, msg.masterPos);
                if (!chk.allowed()) {
                    sp.displayClientMessage(Component.literal(chk.reason()).withStyle(ChatFormatting.RED), true);
                    sl.playSound(null, msg.masterPos, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.5f, 0.7f);
                    return;
                }
                if (msg.selected != null && msg.selected.length == 225) {
                    for (int i = 0; i < 225; i++) {
                        t.selected[i] = (t.colTypes[i] == COL_ROD && msg.selected[i] != 0) ? (byte) 1 : 0;
                        if (msg.customColors != null && msg.customColors.length == 225) {
                            byte cc = msg.customColors[i];
                            t.customColors[i] = (t.colTypes[i] == COL_ROD && cc >= 0 && cc <= 4) ? cc : (byte) -1;
                            if (t.customColors[i] >= 0) t.rodColors[i] = t.customColors[i];
                        }
                    }
                    t.sampleConsole(sl, true);
                    t.setChanged();
                    t.sync();
                    sl.playSound(null, msg.masterPos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.45f, 1.3f);
                    int cnt = countSelected(t.selected);
                    sp.displayClientMessage(Component.literal("Seleção e grupos salvos: " + cnt + " barra(s) pronta(s) para o Rotor.").withStyle(ChatFormatting.AQUA), true);
                }
            });
            ctx.get().setPacketHandled(true);
        });
    }

    static void sendSaveSelection(BlockPos masterPos, byte[] selected, byte[] customColors) {
        NET.sendToServer(new SaveSelection(masterPos, selected, customColors));
    }

    public static byte classifyColumnType(String typeName) {
        return ThermalWall.classifyColumnType(typeName);
    }

    static int countSelected(byte[] selected) {
        int c = 0;
        for (byte b : selected) if (b != 0) c++;
        return c;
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
                sp.displayClientMessage(Component.literal("Selecione um Console RBMK (Device) com a Linking Tool primeiro.").withStyle(ChatFormatting.YELLOW), true);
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
            sp.displayClientMessage(Component.literal("Seletor de Barras vinculado a: " + selected + " (" + layout.width() + "x" + layout.height() + ")").withStyle(ChatFormatting.GREEN), true);
            sl.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.5f, 1.2f);
            return InteractionResult.CONSUME;
        }

        // Shift + Right-Click opens the HBM-style Rod Selection GUI
        if (player.isShiftKeyDown()) {
            master.sampleConsole(sl, true);
            boolean locked = !KeypadSecurity.canEdit(sl, master.getBlockPos()).allowed();
            NET.send(PacketDistributor.PLAYER.with(() -> sp),
                new OpenScreen(master.getBlockPos(), master.device,
                    master.colTypes, master.colLevels, master.colHeats,
                    master.rodColors, master.customColors, master.selected, locked));
            return InteractionResult.CONSUME;
        }

        // Normal 1-click on the 3D wall: toggle clicked ROD directly
        if (hit.getDirection() == face) {
            net.minecraft.world.phys.Vec3 local = hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
            Direction right = ModularPanel.right(face);
            double uLocal = 0.5 + (local.x - 0.5) * right.getStepX() + (local.z - 0.5) * right.getStepZ();
            double vLocal = local.y;
            double wallU = (layout.localU() + Math.max(0, Math.min(1, uLocal))) / layout.width();
            double wallV = ((layout.height() - 1 - layout.localV()) + Math.max(0, Math.min(1, vLocal))) / layout.height();

            if (wallV >= 0.04 && wallV <= 0.88) {
                double aspect = (double) layout.width() / Math.max(1, layout.height());
                double gridH = 0.84;
                double gridW = Math.min(0.92, gridH / Math.max(0.25, aspect));
                double leftU = 0.5 - gridW / 2.0;
                if (wallU >= leftU && wallU <= leftU + gridW) {
                    int col = Math.max(0, Math.min(14, (int) (((wallU - leftU) / gridW) * 15.0)));
                    int row = Math.max(0, Math.min(14, (int) (((0.88 - wallV) / gridH) * 15.0)));
                    int idx = row * 15 + col;
                    if (master.colTypes[idx] == COL_ROD) {
                        KeypadSecurity.EditCheck chk = KeypadSecurity.canEdit(sl, master.getBlockPos());
                        if (!chk.allowed()) {
                            sp.displayClientMessage(Component.literal(chk.reason()).withStyle(ChatFormatting.RED), true);
                            sl.playSound(null, pos, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.6f, 0.6f);
                            return InteractionResult.CONSUME;
                        }
                        master.selected[idx] = (byte) (master.selected[idx] == 0 ? 1 : 0);
                        master.setChanged();
                        master.sync();
                        sl.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.4f,
                            master.selected[idx] != 0 ? 1.45f : 1.0f);
                        return InteractionResult.CONSUME;
                    }
                }
            }
        }
        sp.displayClientMessage(Component.literal("Clique em uma ROD para selecionar (Shift+Clique para abrir tela HBM).").withStyle(ChatFormatting.GRAY), true);
        return InteractionResult.CONSUME;
    }

    /** Called by RbmkRodRotorBlock to apply target aperture (%) to selected rods on this console. */
    static int applyRotorToSelected(ServerLevel sl, BlockPos masterPos, double targetPct) {
        if (!sl.hasChunkAt(masterPos) || !(sl.getBlockEntity(masterPos) instanceof Tile master)) return -1;
        master.sampleConsole(sl, true);
        List<Integer> targets = new ArrayList<>();
        for (int i = 0; i < 225; i++) {
            if (master.colTypes[i] == COL_ROD && master.selected[i] != 0) {
                targets.add(i);
            }
        }
        if (targets.isEmpty()) return 0;
        int[] arr = targets.stream().mapToInt(Integer::intValue).toArray();
        double clamped = Math.max(0.0, Math.min(100.0, targetPct));
        if (!executeHbmControl(sl, master, 0, clamped / 100.0, arr)) return -2;
        master.sampleConsole(sl, true);
        return arr.length;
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
        boolean lockedBySecurity = false;
        final byte[] colTypes = new byte[225];
        final byte[] colLevels = new byte[225];
        final byte[] colHeats = new byte[225];
        final byte[] rodColors = new byte[225];
        final byte[] customColors = new byte[225];
        final byte[] selected = new byte[225];

        public Tile(BlockPos pos, BlockState state) {
            super(TYPE.get(), pos, state);
            Arrays.fill(customColors, (byte) -1);
        }

        @Override
        public net.minecraft.world.phys.AABB getRenderBoundingBox() {
            return new net.minecraft.world.phys.AABB(worldPosition).inflate(16);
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
                            byte nt = COL_EMPTY, nl = 0, nh = 0, nc = 0;
                            if (cols[i] != null) {
                                nt = classifyColumnType(String.valueOf(api.colType.get(cols[i])));
                                if (api.colData.get(cols[i]) instanceof CompoundTag tag) {
                                    if (nt == COL_ROD) {
                                        nl = (byte) Math.max(0, Math.min(100, Math.round(tag.getDouble("level") * 100.0)));
                                        byte hbmColor = (byte) Math.max(0, Math.min(4, tag.getInt("color")));
                                        nc = resolveEffectiveColor(customColors[i], hbmColor);
                                    }
                                    double heat = tag.getDouble("heat");
                                    nh = (byte) Math.max(0, Math.min(100, Math.round(heat / 15.0)));
                                }
                            }
                            if (colTypes[i] != nt || colLevels[i] != nl || colHeats[i] != nh || rodColors[i] != nc) {
                                colTypes[i] = nt;
                                colLevels[i] = nl;
                                colHeats[i] = nh;
                                rodColors[i] = nc;
                                changed = true;
                            }
                        }
                    }
                } catch (ReflectiveOperationException ignored) {}
            }
            if (changed) sync();
        }

        static byte resolveEffectiveColor(byte custom, byte hbmColor) {
            return (custom >= 0 && custom <= 4) ? custom : (byte) Math.max(0, Math.min(4, hbmColor));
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
            tag.putByteArray("Selected", selected);
            tag.putByteArray("CustomColors", customColors);
        }

        @Override
        public void load(CompoundTag tag) {
            super.load(tag);
            owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
            device = tag.getString("Device");
            consolePos = tag.contains("ConsolePos") ? BlockPos.of(tag.getLong("ConsolePos")) : null;
            lockedBySecurity = tag.getBoolean("Locked");
            copyArr(tag.getByteArray("Selected"), selected);
            if (tag.contains("CustomColors")) {
                copyArr(tag.getByteArray("CustomColors"), customColors);
            } else {
                Arrays.fill(customColors, (byte) -1);
            }
            copyArr(tag.getByteArray("ColTypes"), colTypes);
            copyArr(tag.getByteArray("ColLevels"), colLevels);
            copyArr(tag.getByteArray("ColHeats"), colHeats);
            copyArr(tag.getByteArray("RodColors"), rodColors);
        }

        private static void copyArr(byte[] src, byte[] dst) {
            if (src != null && src.length == dst.length) System.arraycopy(src, 0, dst, 0, dst.length);
        }

        @Override
        public CompoundTag getUpdateTag() {
            CompoundTag tag = super.getUpdateTag();
            tag.putBoolean("Locked", lockedBySecurity);
            tag.putByteArray("Selected", selected);
            tag.putByteArray("ColTypes", colTypes);
            tag.putByteArray("ColLevels", colLevels);
            tag.putByteArray("ColHeats", colHeats);
            tag.putByteArray("RodColors", rodColors);
            return tag;
        }

        @Override
        public ClientboundBlockEntityDataPacket getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }
    }
}
