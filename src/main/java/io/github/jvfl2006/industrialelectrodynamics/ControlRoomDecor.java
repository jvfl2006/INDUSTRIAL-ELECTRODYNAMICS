package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.registries.RegistryObject;

/** Control room 3D architectural decor blocks: desk trim, hazard warning plate, and cable conduit tray. */
public final class ControlRoomDecor {
    private ControlRoomDecor() {}

    public static final String ID_DESK = "control_desk_trim";
    public static final String ID_HAZARD = "hazard_warning_plate";
    public static final String ID_CONDUIT = "cable_conduit_tray";

    static final RegistryObject<DecorBlock> DESK_BLOCK = LabRegistry.BLOCKS.register(ID_DESK, () -> new DecorBlock(Kind.DESK));
    static final RegistryObject<Item> DESK_ITEM = LabRegistry.ITEMS.register(ID_DESK, () -> new BlockItem(DESK_BLOCK.get(), new Item.Properties()));

    static final RegistryObject<DecorBlock> HAZARD_BLOCK = LabRegistry.BLOCKS.register(ID_HAZARD, () -> new DecorBlock(Kind.HAZARD));
    static final RegistryObject<Item> HAZARD_ITEM = LabRegistry.ITEMS.register(ID_HAZARD, () -> new BlockItem(HAZARD_BLOCK.get(), new Item.Properties()));

    static final RegistryObject<DecorBlock> CONDUIT_BLOCK = LabRegistry.BLOCKS.register(ID_CONDUIT, () -> new DecorBlock(Kind.CONDUIT));
    static final RegistryObject<Item> CONDUIT_ITEM = LabRegistry.ITEMS.register(ID_CONDUIT, () -> new BlockItem(CONDUIT_BLOCK.get(), new Item.Properties()));

    static final RegistryObject<BlockEntityType<Tile>> TYPE = LabRegistry.ENTITIES.register("control_room_decor",
        () -> BlockEntityType.Builder.of(Tile::new, DESK_BLOCK.get(), HAZARD_BLOCK.get(), CONDUIT_BLOCK.get()).build(null));

    static void init() {}

    enum Kind { DESK, HAZARD, CONDUIT }

    static final class DecorBlock extends Block implements EntityBlock {
        final Kind kind;
        private static final VoxelShape SHAPE_HAZARD = Block.box(1, 1, 1, 15, 15, 15);
        private static final VoxelShape SHAPE_CONDUIT = Block.box(0, 10, 0, 16, 16, 16);

        DecorBlock(Kind kind) {
            super(BlockBehaviour.Properties.of().strength(2.0f).sound(SoundType.METAL).noOcclusion());
            this.kind = kind;
            registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(BlockStateProperties.HORIZONTAL_FACING);
        }

        @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
            return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, c.getHorizontalDirection().getOpposite());
        }

        @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return switch (kind) {
                case CONDUIT -> SHAPE_CONDUIT;
                case HAZARD -> SHAPE_HAZARD;
                default -> super.getShape(s, l, p, c);
            };
        }

        @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new Tile(p, s); }
    }

    static final class Tile extends BlockEntity {
        Tile(BlockPos p, BlockState s) { super(TYPE.get(), p, s); }
        Kind kind() {
            return getBlockState().getBlock() instanceof DecorBlock d ? d.kind : Kind.DESK;
        }
    }
}
