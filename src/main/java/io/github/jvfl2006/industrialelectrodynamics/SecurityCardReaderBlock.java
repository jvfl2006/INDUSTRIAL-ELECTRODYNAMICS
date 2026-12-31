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
 * 3D Security Card Reader supporting unique player-bound keycards as a substitute
 * or 2FA complement to IndustrialKeypad.
 */
public final class SecurityCardReaderBlock extends Block implements EntityBlock {
    public static final String ID = "security_card_reader";
    static void init() {}

    static final RegistryObject<SecurityCardReaderBlock> BLOCK = LabRegistry.BLOCKS.register(ID, SecurityCardReaderBlock::new);
    static final RegistryObject<Item> ITEM = LabRegistry.ITEMS.register(ID, () -> new BlockItem(BLOCK.get(), new Item.Properties()));
    static final RegistryObject<BlockEntityType<Tile>> TYPE = LabRegistry.ENTITIES.register(ID,
        () -> BlockEntityType.Builder.of(Tile::new, BLOCK.get()).build(null));

    private static final SimpleChannel NET = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(IndustrialElectrodynamics.MOD_ID, "security_card_reader"), () -> "1", "1"::equals, "1"::equals);

    record OpenScreen(BlockPos pos, int role, int mode, boolean requireOwner, boolean inserted,
                      String cardOwner, String cardSerial, BlockPos partnerPos, int targetCount) {
        static OpenScreen read(FriendlyByteBuf b) {
            return new OpenScreen(b.readBlockPos(), b.readVarInt(), b.readVarInt(), b.readBoolean(),
                b.readBoolean(), b.readUtf(48), b.readUtf(32),
                b.readBoolean() ? b.readBlockPos() : null, b.readVarInt());
        }
        void put(FriendlyByteBuf b) {
            b.writeBlockPos(pos); b.writeVarInt(role); b.writeVarInt(mode); b.writeBoolean(requireOwner);
            b.writeBoolean(inserted); b.writeUtf(cardOwner, 48); b.writeUtf(cardSerial, 32);
            b.writeBoolean(partnerPos != null); if (partnerPos != null) b.writeBlockPos(partnerPos);
            b.writeVarInt(targetCount);
        }
    }

    record SaveConfig(BlockPos pos, int role, int mode, boolean requireOwner) {
        SaveConfig(FriendlyByteBuf b) { this(b.readBlockPos(), b.readVarInt(), b.readVarInt(), b.readBoolean()); }
        void put(FriendlyByteBuf b) { b.writeBlockPos(pos); b.writeVarInt(role); b.writeVarInt(mode); b.writeBoolean(requireOwner); }
    }

    record ClearTargets(BlockPos pos) {
        ClearTargets(FriendlyByteBuf b) { this(b.readBlockPos()); }
        void put(FriendlyByteBuf b) { b.writeBlockPos(pos); }
    }

    static {
        NET.registerMessage(0, OpenScreen.class, OpenScreen::put, OpenScreen::read, (msg, ctx) -> {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> SecurityCardReaderClient.openScreen(msg)));
            ctx.get().setPacketHandled(true);
        });
        NET.registerMessage(1, SaveConfig.class, SaveConfig::put, SaveConfig::new, (msg, ctx) -> {
            ctx.get().enqueueWork(() -> {
                ServerPlayer sp = ctx.get().getSender();
                if (sp == null) return;
                ServerLevel sl = sp.serverLevel();
                if (!sl.hasChunkAt(msg.pos) || !(sl.getBlockEntity(msg.pos) instanceof Tile t)) return;
                t.role = Math.max(0, Math.min(2, msg.role));
                t.mode = msg.mode == KeypadSecurity.MODE_COMPLEMENT_2FA ? KeypadSecurity.MODE_COMPLEMENT_2FA : KeypadSecurity.MODE_SUBSTITUTE;
                t.requireOwner = msg.requireOwner;
                t.configured = true;
                KeypadSecurity.get(sl).setCardState(msg.pos, !t.insertedCard.isEmpty(), t.role, t.mode);
                t.setChanged();
                t.sync();
            });
            ctx.get().setPacketHandled(true);
        });
        NET.registerMessage(2, ClearTargets.class, ClearTargets::put, ClearTargets::new, (msg, ctx) -> {
            ctx.get().enqueueWork(() -> {
                ServerPlayer sp = ctx.get().getSender();
                if (sp == null) return;
                ServerLevel sl = sp.serverLevel();
                KeypadSecurity.get(sl).clearTargets(msg.pos);
                if (sl.getBlockEntity(msg.pos) instanceof Tile t) t.sync();
            });
            ctx.get().setPacketHandled(true);
        });
    }

    static void sendSave(BlockPos pos, int role, int mode, boolean requireOwner) {
        NET.sendToServer(new SaveConfig(pos, role, mode, requireOwner));
    }

    static void sendClearTargets(BlockPos pos) {
        NET.sendToServer(new ClearTargets(pos));
    }

    public SecurityCardReaderBlock() {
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
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState nextState, boolean moving) {
        if (!state.is(nextState.getBlock()) && !level.isClientSide) {
            if (level.getBlockEntity(pos) instanceof Tile t && !t.insertedCard.isEmpty()) {
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, t.insertedCard);
                t.insertedCard = ItemStack.EMPTY;
            }
            if (level instanceof ServerLevel sl) {
                KeypadSecurity.get(sl).removeKeypad(pos);
            }
        }
        super.onRemove(state, level, pos, nextState, moving);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp) || !(level.getBlockEntity(pos) instanceof Tile t)) {
            return InteractionResult.PASS;
        }
        ServerLevel sl = sp.serverLevel();
        ItemStack stack = player.getItemInHand(hand);
        KeypadSecurity sec = KeypadSecurity.get(sl);

        // 1. Reactor Master Key: select reader or link 2FA partner keypad
        if (stack.getItem() instanceof ReactorMasterKeyItem) {
            BlockPos prev = ReactorMasterKeyItem.selectedKeypad(stack);
            if (player.isShiftKeyDown() && prev != null && !prev.equals(pos) && sl.getBlockEntity(prev) instanceof IndustrialKeypad.Tile) {
                sec.linkPartners(prev, pos);
                sec.setCardState(pos, !t.insertedCard.isEmpty(), t.role, KeypadSecurity.MODE_COMPLEMENT_2FA);
                t.mode = KeypadSecurity.MODE_COMPLEMENT_2FA;
                t.sync();
                sp.displayClientMessage(Component.literal("2FA vinculado! Leitor + Keypad @ " + prev.toShortString()).withStyle(ChatFormatting.GREEN), true);
            } else {
                ReactorMasterKeyItem.setSelectedKeypad(stack, pos);
                sec.setCardState(pos, !t.insertedCard.isEmpty(), t.role, t.mode);
                sp.displayClientMessage(Component.literal("Leitor de Cartão selecionado! Clique nos blocos para adicionar/remover da trava.").withStyle(ChatFormatting.AQUA), true);
            }
            sl.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.5f, 1.3f);
            return InteractionResult.CONSUME;
        }

        // 2. Security Keycard: insert card
        if (stack.getItem() instanceof SecurityKeycardItem) {
            if (!t.insertedCard.isEmpty()) {
                sp.displayClientMessage(Component.literal("Já há um cartão inserido neste leitor.").withStyle(ChatFormatting.YELLOW), true);
                return InteractionResult.CONSUME;
            }
            SecurityKeycardItem.ensureBound(stack, player);
            UUID cardOwner = SecurityKeycardItem.ownerUuid(stack);
            if (t.requireOwner) {
                if (t.authorizedOwner == null) {
                    t.authorizedOwner = cardOwner;
                } else if (!t.authorizedOwner.equals(cardOwner)) {
                    t.rejectUntil = level.getGameTime() + 30;
                    t.sync();
                    sl.playSound(null, pos, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.7f, 0.6f);
                    sp.displayClientMessage(Component.literal("ACESSO NEGADO: Cartão não pertence ao titular autorizado.").withStyle(ChatFormatting.RED), true);
                    return InteractionResult.CONSUME;
                }
            }
            t.insertedCard = stack.split(1);
            sec.setCardState(pos, true, t.role, t.mode);
            t.setChanged();
            t.sync();
            sl.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.45f, 1.6f);
            boolean fullAuth = sec.isEntrySatisfied(sec.entry(pos));
            sp.displayClientMessage(Component.literal(
                fullAuth ? "CARTÃO ACEITO: Acesso liberado [" + SecurityKeycardItem.serial(t.insertedCard) + "]"
                         : "CARTÃO INSERIDO: Aguardando PIN no Keypad 2FA vinculado!")
                .withStyle(fullAuth ? ChatFormatting.GREEN : ChatFormatting.GOLD), true);
            return InteractionResult.CONSUME;
        }

        // 3. Shift + empty hand: open config screen (blocked once configured unless authorized)
        if (player.isShiftKeyDown()) {
            KeypadSecurity.Entry e = sec.getOrCreate(pos);
            sec.setCardState(pos, !t.insertedCard.isEmpty(), t.role, t.mode);
            if (t.configured && !sec.isEntrySatisfied(e)) {
                t.rejectUntil = level.getGameTime() + 30;
                t.sync();
                sl.playSound(null, pos, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.7f, 0.6f);
                sp.displayClientMessage(Component.literal("CONFIGURAÇÃO BLOQUEADA: Autorize com Cartão/2FA antes de editar o Leitor!").withStyle(ChatFormatting.RED), true);
                return InteractionResult.CONSUME;
            }
            String owner = t.insertedCard.isEmpty() ? "" : SecurityKeycardItem.ownerName(t.insertedCard);
            String ser = t.insertedCard.isEmpty() ? "" : SecurityKeycardItem.serial(t.insertedCard);
            NET.send(PacketDistributor.PLAYER.with(() -> sp),
                new OpenScreen(pos, t.role, t.mode, t.requireOwner, !t.insertedCard.isEmpty(), owner, ser, e.partnerPos, e.targets.size()));
            return InteractionResult.CONSUME;
        }

        // 4. Normal right-click with card inserted: eject card
        if (!t.insertedCard.isEmpty()) {
            ItemStack ejected = t.insertedCard.copy();
            t.insertedCard = ItemStack.EMPTY;
            if (!player.getInventory().add(ejected)) {
                player.drop(ejected, false);
            }
            sec.setCardState(pos, false, t.role, t.mode);
            t.setChanged();
            t.sync();
            sl.playSound(null, pos, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.45f, 1.4f);
            sp.displayClientMessage(Component.literal("Cartão ejetado. Trava reativada.").withStyle(ChatFormatting.YELLOW), true);
            return InteractionResult.CONSUME;
        }

        sp.displayClientMessage(Component.literal("Insira um Cartão de Segurança (Shift+Clique para configurar).").withStyle(ChatFormatting.GRAY), true);
        return InteractionResult.CONSUME;
    }

    public static final class Tile extends BlockEntity {
        ItemStack insertedCard = ItemStack.EMPTY;
        UUID authorizedOwner = null;
        boolean requireOwner = true;
        boolean configured = false;
        int role = KeypadSecurity.ROLE_EDIT_LOCK;
        int mode = KeypadSecurity.MODE_SUBSTITUTE;
        long rejectUntil = 0;

        // Client-synced flags
        boolean clientHasCard = false;
        boolean clientPartnerUnlocked = false;
        float clientAnim = 0f;

        public Tile(BlockPos pos, BlockState state) {
            super(TYPE.get(), pos, state);
        }

        void sync() {
            if (level != null && !level.isClientSide) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            }
        }

        @Override
        protected void saveAdditional(CompoundTag tag) {
            super.saveAdditional(tag);
            if (!insertedCard.isEmpty()) tag.put("Card", insertedCard.save(new CompoundTag()));
            if (authorizedOwner != null) tag.putUUID("AuthOwner", authorizedOwner);
            tag.putBoolean("RequireOwner", requireOwner);
            tag.putBoolean("Configured", configured);
            tag.putInt("Role", role);
            tag.putInt("Mode", mode);
        }

        @Override
        public void load(CompoundTag tag) {
            super.load(tag);
            insertedCard = tag.contains("Card") ? ItemStack.of(tag.getCompound("Card")) : ItemStack.EMPTY;
            authorizedOwner = tag.hasUUID("AuthOwner") ? tag.getUUID("AuthOwner") : null;
            requireOwner = !tag.contains("RequireOwner") || tag.getBoolean("RequireOwner");
            configured = tag.getBoolean("Configured");
            role = tag.getInt("Role");
            mode = tag.getInt("Mode");
            clientHasCard = tag.getBoolean("ClientHasCard") || !insertedCard.isEmpty();
            clientPartnerUnlocked = tag.getBoolean("ClientPartnerOk");
            rejectUntil = tag.getLong("RejectUntil");
        }

        @Override
        public CompoundTag getUpdateTag() {
            CompoundTag tag = super.getUpdateTag();
            tag.putBoolean("ClientHasCard", !insertedCard.isEmpty());
            boolean partnerOk = true;
            if (level instanceof ServerLevel sl && mode == KeypadSecurity.MODE_COMPLEMENT_2FA) {
                KeypadSecurity sec = KeypadSecurity.get(sl);
                KeypadSecurity.Entry e = sec.entry(worldPosition);
                partnerOk = e != null && sec.isEntrySatisfied(e);
            }
            tag.putBoolean("ClientPartnerOk", partnerOk);
            tag.putLong("RejectUntil", rejectUntil);
            return tag;
        }

        @Override
        public ClientboundBlockEntityDataPacket getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }
    }
}
