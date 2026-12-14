package io.github.jvfl2006.industrialelectrodynamics.ics;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Physical low-voltage industrial signal conduit. No energy transfer or chunks forced. */
public final class IcsDataCableBlock extends Block {
    public static final BooleanProperty NORTH=BooleanProperty.create("north");
    public static final BooleanProperty SOUTH=BooleanProperty.create("south");
    public static final BooleanProperty EAST=BooleanProperty.create("east");
    public static final BooleanProperty WEST=BooleanProperty.create("west");
    public static final BooleanProperty UP=BooleanProperty.create("up");
    public static final BooleanProperty DOWN=BooleanProperty.create("down");
    private static final Direction[] DIRECTIONS=Direction.values();
    private static final VoxelShape[] SHAPES=new VoxelShape[64];

    private static BooleanProperty property(Direction direction){
        return switch(direction){
            case NORTH->NORTH;case SOUTH->SOUTH;case EAST->EAST;case WEST->WEST;
            case UP->UP;case DOWN->DOWN;
        };
    }
    private static boolean connects(BlockState state){
        return state.getBlock() instanceof IcsDataCableBlock ||
               state.getBlock() instanceof IcsPanelBlock || state.hasBlockEntity();
    }
    static {
        for(int mask=0;mask<SHAPES.length;mask++){
            VoxelShape shape=Block.box(6,6,6,10,10,10);
            for(Direction direction:DIRECTIONS){
                if((mask&(1<<direction.ordinal()))==0)continue;
                shape=Shapes.or(shape,switch(direction){
                    case DOWN->Block.box(6,0,6,10,8,10);
                    case UP->Block.box(6,8,6,10,16,10);
                    case NORTH->Block.box(6,6,0,10,10,8);
                    case SOUTH->Block.box(6,6,8,10,10,16);
                    case WEST->Block.box(0,6,6,8,10,10);
                    case EAST->Block.box(8,6,6,16,10,10);
                });
            }
            SHAPES[mask]=shape.optimize();
        }
    }
    public IcsDataCableBlock(Properties properties){
        super(properties);
        BlockState state=stateDefinition.any();
        for(Direction direction:DIRECTIONS)state=state.setValue(property(direction),false);
        registerDefaultState(state);
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){
        builder.add(NORTH,SOUTH,EAST,WEST,UP,DOWN);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context){
        BlockState state=defaultBlockState();
        for(Direction direction:DIRECTIONS)
            state=state.setValue(property(direction),
                    connects(context.getLevel().getBlockState(context.getClickedPos().relative(direction))));
        return state;
    }
    @Override public BlockState updateShape(BlockState state,Direction side,BlockState neighbor,
                                           LevelAccessor world,BlockPos position,BlockPos neighborPosition){
        return state.setValue(property(side),connects(neighbor));
    }
    @Override public BlockState rotate(BlockState state,Rotation rotation){
        BlockState next=state;
        for(Direction direction:DIRECTIONS)
            next=next.setValue(property(rotation.rotate(direction)),state.getValue(property(direction)));
        return next;
    }
    @Override public BlockState mirror(BlockState state,Mirror mirror){
        BlockState next=state;
        for(Direction direction:DIRECTIONS)
            next=next.setValue(property(mirror.mirror(direction)),state.getValue(property(direction)));
        return next;
    }
    private static int mask(BlockState state){
        int bits=0;
        for(Direction direction:DIRECTIONS)
            if(state.getValue(property(direction)))bits|=1<<direction.ordinal();
        return bits;
    }
    @Override public VoxelShape getShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext context){
        return SHAPES[mask(state)];
    }
}
