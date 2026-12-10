package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.minecraft.world.phys.shapes.CollisionContext;

/** One repeatable core block, automatically forms straight sections, bends and junctions. */
public final class MagneticCoreBlock extends Block {
    public static final BooleanProperty NORTH=BooleanProperty.create("north"),SOUTH=BooleanProperty.create("south"),EAST=BooleanProperty.create("east"),WEST=BooleanProperty.create("west"),UP=BooleanProperty.create("up"),DOWN=BooleanProperty.create("down");
    public static final BooleanProperty SOLID=BooleanProperty.create("solid");
    static BooleanProperty property(Direction d){return switch(d){case NORTH->NORTH;case SOUTH->SOUTH;case EAST->EAST;case WEST->WEST;case UP->UP;case DOWN->DOWN;};}
    public MagneticCoreBlock(Properties p){super(p);var s=stateDefinition.any();for(Direction d:Direction.values())s=s.setValue(property(d),false);registerDefaultState(s.setValue(SOLID,false));}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(NORTH,SOUTH,EAST,WEST,UP,DOWN,SOLID);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext c){var s=defaultBlockState();for(Direction d:Direction.values())s=s.setValue(property(d),IndustrialPartBlock.magnetic(c.getLevel().getBlockState(c.getClickedPos().relative(d))));return s.setValue(SOLID,solidAt(c.getClickedPos(),q->c.getLevel().getBlockState(q).getBlock() instanceof MagneticCoreBlock));}
    // A single straight run or elbow never becomes a solid cube. A complete
    // occupied 2x2 square does, in any of the three planes.
    static boolean solidAt(BlockPos p,java.util.function.Predicate<BlockPos> core){
        for(Direction a:Direction.values())for(Direction b:Direction.values()){
            if(a.getAxis().ordinal()>=b.getAxis().ordinal())continue;
            if(core.test(p.relative(a))&&core.test(p.relative(b))&&core.test(p.relative(a).relative(b)))return true;
        }
        return false;
    }
    private static void refreshSolid(Level l,BlockPos center){
        if(l.isClientSide)return;
        for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++)for(int z=-1;z<=1;z++){
            if(Math.abs(x)+Math.abs(y)+Math.abs(z)>2)continue;
            var p=center.offset(x,y,z);if(!l.hasChunkAt(p))continue;
            var s=l.getBlockState(p);if(!(s.getBlock() instanceof MagneticCoreBlock))continue;
            boolean solid=solidAt(p,q->l.hasChunkAt(q)&&l.getBlockState(q).getBlock() instanceof MagneticCoreBlock);
            if(s.getValue(SOLID)!=solid)l.setBlock(p,s.setValue(SOLID,solid),Block.UPDATE_CLIENTS);
        }
    }
    @Override public BlockState updateShape(BlockState s,Direction d,BlockState other,LevelAccessor l,BlockPos p,BlockPos q){return s.setValue(property(d),IndustrialPartBlock.magnetic(other));}
    @Override public void onPlace(BlockState s,Level l,BlockPos p,BlockState old,boolean moving){
        super.onPlace(s,l,p,old,moving);
        if(!old.is(this)){
            refreshSolid(l,p);
            NativeAuthorityRuntime.supervisorFootprintChanged(l,p);
        }
    }
    @Override public void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moving){
        if(!next.is(this)){
            refreshSolid(l,p);
            NativeAuthorityRuntime.supervisorFootprintChanged(l,p);
        }
        super.onRemove(s,l,p,next,moving);
    }
    @Override public VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){
        if(s.getValue(SOLID))return Shapes.block();
        VoxelShape v=box(4,4,4,12,12,12);
        for(Direction d:Direction.values())if(s.getValue(property(d)))v=Shapes.or(v,switch(d){
            case NORTH->box(4,4,0,12,12,4);case SOUTH->box(4,4,12,12,12,16);
            case WEST->box(0,4,4,4,12,12);case EAST->box(12,4,4,16,12,12);
            case UP->box(4,12,4,12,16,12);case DOWN->box(4,0,4,12,4,12);
        });return v;
    }
    @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand h,BlockHitResult hit){
        if(!player.getItemInHand(h).isEmpty())return InteractionResult.PASS;
        if(!l.isClientSide&&player instanceof ServerPlayer sp)LabNetwork.open(sp,p);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}
