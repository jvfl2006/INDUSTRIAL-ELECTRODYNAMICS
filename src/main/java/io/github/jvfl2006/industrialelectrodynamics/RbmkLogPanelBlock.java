package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.ics.UniversalLinkChannels;
import java.lang.reflect.Field;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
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
import net.minecraftforge.registries.RegistryObject;

/**
 * Modular auto-expanding RBMK Event Log Panel (ThermalWall multiblock).
 * Connects once to an HBM RBMK Console and streams real-time [INFO], [WARN], and [CRIT] alerts.
 */
public final class RbmkLogPanelBlock extends Block implements EntityBlock {
    public static final String ID = "rbmk_log_panel";
    static void init() {}
    static final int MAX_LOGS = 40;

    static final RegistryObject<RbmkLogPanelBlock> BLOCK = LabRegistry.BLOCKS.register(ID, RbmkLogPanelBlock::new);
    static final RegistryObject<Item> ITEM = LabRegistry.ITEMS.register(ID, () -> new BlockItem(BLOCK.get(), new Item.Properties()));
    static final RegistryObject<BlockEntityType<Tile>> TYPE = LabRegistry.ENTITIES.register(ID,
        () -> BlockEntityType.Builder.of(Tile::new, BLOCK.get()).build(null));

    public record LogEntry(byte level, String text) {}

    public RbmkLogPanelBlock() {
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
            t.addLog((byte) 0, "[INFO] RBMK LOG TERMINAL INICIADO");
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
                sp.displayClientMessage(Component.literal("Selecione um Console RBMK com a Linking Tool primeiro.").withStyle(ChatFormatting.YELLOW), true);
                return InteractionResult.CONSUME;
            }
            master.owner = master.owner != null ? master.owner : sp.getUUID();
            master.device = selected;
            var entry = UniversalLinkChannels.get(sl).ownedDevice(master.owner, selected);
            master.consolePos = (entry == null || entry.targets().isEmpty()) ? null : BlockPos.of(entry.targets().get(0).pos());
            master.addLog((byte) 0, "[INFO] CONECTADO A: " + selected.toUpperCase(Locale.ROOT));
            master.sampleAndLog(sl, true);
            master.setChanged();
            master.sync();
            sp.displayClientMessage(Component.literal("Painel de Log conectado a: " + selected).withStyle(ChatFormatting.GREEN), true);
            sl.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.5f, 1.2f);
            return InteractionResult.CONSUME;
        }

        Vec3 local = hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        Direction right = ModularPanel.right(face);
        double uLocal = 0.5 + (local.x - 0.5) * right.getStepX() + (local.z - 0.5) * right.getStepZ();
        double wallU = (layout.localU() + Math.max(0, Math.min(1, uLocal))) / layout.width();
        double wallV = ((layout.height() - 1 - layout.localV()) + Math.max(0, Math.min(1, local.y))) / layout.height();

        if (wallV >= 0.85) {
            if (wallU >= 0.58 && wallU < 0.74) {
                master.filterWarnCrit = !master.filterWarnCrit;
                sp.displayClientMessage(Component.literal("Filtro: " + (master.filterWarnCrit ? "WARN+CRIT" : "TODOS")).withStyle(ChatFormatting.AQUA), true);
            } else if (wallU >= 0.74 && wallU < 0.87) {
                master.paused = !master.paused;
                sp.displayClientMessage(Component.literal(master.paused ? "Log PAUSADO" : "Log AO VIVO").withStyle(ChatFormatting.YELLOW), true);
            } else if (wallU >= 0.87) {
                master.logs.clear();
                master.addLog((byte) 0, "[INFO] LOG LIMPO");
            }
            master.setChanged();
            master.sync();
            sl.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.4f, 1.3f);
        }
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
                    && nt.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING) == face) {
                    out.put(nextCell, nt);
                    queue.add(Map.entry(nextCell, np));
                }
            }
        }
        return out;
    }

    private record HbmApi(Class<?> type, Field columns, Field colType, Field colData) {}
    private static volatile HbmApi hbmApi;
    private static volatile boolean hbmAttempted;

    private static HbmApi getHbmApi(ClassLoader loader) {
        if (hbmAttempted) return hbmApi;
        synchronized (RbmkLogPanelBlock.class) {
            if (!hbmAttempted) {
                try {
                    Class<?> type = Class.forName("com.hbm_m.blockentity.machines.MachineRbmkConsoleBlockEntity", false, loader);
                    Field cols = type.getField("columns");
                    Class<?> colClass = cols.getType().getComponentType();
                    hbmApi = new HbmApi(type, cols, colClass.getField("type"), colClass.getField("data"));
                } catch (ReflectiveOperationException | LinkageError | SecurityException ignored) {}
                hbmAttempted = true;
            }
        }
        return hbmApi;
    }

    public static final class Tile extends BlockEntity {
        UUID owner;
        String device = "";
        BlockPos consolePos;
        boolean filterWarnCrit = false;
        boolean paused = false;
        final List<LogEntry> logs = new ArrayList<>();

        private boolean lastOnline = false;
        private int lastAlertState = 0; // 0=ok, 1=warn, 2=crit
        private int lastLowWater = 0;
        private int lastHighXenon = 0;
        private double lastAvgRod = -1;
        private int heartbeat = 0;

        public Tile(BlockPos pos, BlockState state) {
            super(TYPE.get(), pos, state);
        }

        @Override
        public net.minecraft.world.phys.AABB getRenderBoundingBox() {
            return new net.minecraft.world.phys.AABB(worldPosition).inflate(16);
        }

        void addLog(byte level, String text) {
            if (paused) return;
            if (logs.size() >= MAX_LOGS) logs.remove(0);
            logs.add(new LogEntry(level, text));
        }

        void tickServer(ServerLevel sl) {
            if (((sl.getGameTime() + worldPosition.hashCode()) % 20) == 0) {
                sampleAndLog(sl, false);
            }
        }

        void sampleAndLog(ServerLevel sl, boolean force) {
            if (consolePos == null && owner != null && !device.isEmpty()) {
                var entry = UniversalLinkChannels.get(sl).ownedDevice(owner, device);
                consolePos = (entry == null || entry.targets().isEmpty()) ? null : BlockPos.of(entry.targets().get(0).pos());
            }
            HbmApi api = getHbmApi(sl.getClass().getClassLoader());
            BlockEntity be = (consolePos != null && sl.hasChunkAt(consolePos)) ? sl.getBlockEntity(consolePos) : null;
            boolean online = api != null && be != null && api.type.isInstance(be);
            boolean changed = force;

            if (!online) {
                if (lastOnline && !device.isEmpty()) {
                    addLog((byte) 1, "[WARN] CONSOLE RBMK OFFLINE");
                    changed = true;
                }
                lastOnline = false;
                if (changed) sync();
                return;
            }

            try {
                if (!(api.columns.get(be) instanceof Object[] cols) || cols.length != 225) return;
                int fuel = 0, rods = 0, boilers = 0, lowWater = 0, highXenon = 0;
                double maxHeat = 0, sumHeat = 0, sumRod = 0;
                for (int i = 0; i < 225; i++) {
                    if (cols[i] == null) continue;
                    byte ct = RbmkRodConsoleBlock.classifyColumnType(String.valueOf(api.colType.get(cols[i])));
                    if (!(api.colData.get(cols[i]) instanceof CompoundTag tag)) continue;
                    double h = tag.getDouble("heat");
                    if (h > maxHeat) maxHeat = h;
                    if (ct == RbmkRodConsoleBlock.COL_FUEL) {
                        fuel++;
                        sumHeat += h;
                        if (tag.getDouble("xenon") > 50.0) highXenon++;
                    } else if (ct == RbmkRodConsoleBlock.COL_ROD) {
                        rods++;
                        sumRod += tag.getDouble("level") * 100.0;
                    } else if (ct == RbmkRodConsoleBlock.COL_BOILER) {
                        boilers++;
                        if (tag.contains("water") && tag.getDouble("water") < 200.0) lowWater++;
                    }
                }

                double avgHeat = fuel > 0 ? sumHeat / fuel : 0;
                double avgRod = rods > 0 ? sumRod / rods : 0;

                if (!lastOnline) {
                    addLog((byte) 0, "[INFO] RBMK ONLINE: " + fuel + " FUEL | " + rods + " RODS | " + boilers + " BOIL");
                    changed = true;
                }
                lastOnline = true;

                int alertState = maxHeat >= 1200 ? 2 : (maxHeat >= 800 ? 1 : 0);
                if (alertState != lastAlertState) {
                    if (alertState == 2) addLog((byte) 2, "[CRIT] PERIGO TERMICO! PICO " + (int) maxHeat + "C");
                    else if (alertState == 1) addLog((byte) 1, "[WARN] TEMP ELEVADA: " + (int) maxHeat + "C");
                    else addLog((byte) 0, "[INFO] TEMPERATURA NORMALIZADA (" + (int) maxHeat + "C)");
                    lastAlertState = alertState;
                    changed = true;
                }

                if (lowWater > 0 && lowWater != lastLowWater) {
                    addLog((byte) 2, "[CRIT] AGUA BAIXA EM " + lowWater + " BOILER(S)!");
                    changed = true;
                }
                lastLowWater = lowWater;

                if (highXenon > 0 && highXenon != lastHighXenon) {
                    addLog((byte) 1, "[WARN] ENVENENAMENTO XENON (" + highXenon + " CANAIS)");
                    changed = true;
                }
                lastHighXenon = highXenon;

                if (lastAvgRod > 5.0 && avgRod < 0.5 && rods > 0) {
                    addLog((byte) 2, "[CRIT] SCRAM / AZ-5: BARRAS EM 0%");
                    changed = true;
                }
                lastAvgRod = avgRod;

                if (++heartbeat >= 15 || force) {
                    heartbeat = 0;
                    addLog((byte) 0, "[INFO] MED:" + (int) avgHeat + "C PICO:" + (int) maxHeat + "C ROD:" + (int) Math.round(avgRod) + "%");
                    changed = true;
                }
                if (changed) sync();
            } catch (ReflectiveOperationException ignored) {}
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
            tag.putBoolean("Filter", filterWarnCrit);
            tag.putBoolean("Paused", paused);
            ListTag list = new ListTag();
            for (LogEntry e : logs) {
                CompoundTag lt = new CompoundTag();
                lt.putByte("L", e.level);
                lt.putString("T", e.text);
                list.add(lt);
            }
            tag.put("Logs", list);
        }

        @Override
        public void load(CompoundTag tag) {
            super.load(tag);
            owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
            device = tag.getString("Device");
            consolePos = tag.contains("ConsolePos") ? BlockPos.of(tag.getLong("ConsolePos")) : null;
            filterWarnCrit = tag.getBoolean("Filter");
            paused = tag.getBoolean("Paused");
            logs.clear();
            ListTag list = tag.getList("Logs", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag lt = list.getCompound(i);
                logs.add(new LogEntry(lt.getByte("L"), lt.getString("T")));
            }
        }

        @Override
        public CompoundTag getUpdateTag() {
            CompoundTag tag = new CompoundTag();
            saveAdditional(tag);
            return tag;
        }

        @Override
        public ClientboundBlockEntityDataPacket getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }
    }
}
