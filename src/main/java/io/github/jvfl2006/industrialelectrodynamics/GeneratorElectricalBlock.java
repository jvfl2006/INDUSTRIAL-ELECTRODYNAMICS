package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.IRotorAssemblyPart;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Experimental native terminal view. Axis is magnetic axis for a winding, shaft axis for a commutator. */
class GeneratorElectricalBlock extends IedDeviceBlock implements IBE<GeneratorElectricalEntity> {
    static final EnumProperty<Direction.Axis> AXIS=BlockStateProperties.AXIS;
    final String type;
    final boolean vertical;
    GeneratorElectricalBlock(Properties p,String type,boolean vertical){
        super(p);this.type=type;this.vertical=vertical;registerDefaultState(defaultBlockState().setValue(AXIS,vertical?Direction.Axis.Y:Direction.Axis.Z));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(AXIS);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext c){
        var axis=c.getClickedFace().getAxis();
        if(type.equals(EmbeddedGeneratorDevices.COMMUTATOR)){
            if(vertical)axis=Direction.Axis.Y;
            else {axis=c.getHorizontalDirection().getAxis();for(var d:Direction.Plane.HORIZONTAL){
                var n=c.getLevel().getBlockState(c.getClickedPos().relative(d));
                if(n.getBlock() instanceof IRotorAssemblyPart part&&part.canConnect(n,d.getOpposite())){axis=d.getAxis();break;}
            }}
        }
        return defaultBlockState().setValue(AXIS,axis);
    }
    void initGeometry(){
        setTerminalCollection(IedTerminalCollection.builder(this).forAllStates(state->{
            int n=EmbeddedGeneratorDevices.terminals(type);
            IedTerminalBox[] terminals=new IedTerminalBox[n];
            Direction axis=Direction.fromAxisAndDirection(state.getValue(AXIS),Direction.AxisDirection.POSITIVE);
            for(int i=0;i<n;i++){
                int x=i%2==0?2:10,z=i/2==0?2:10;
                terminals[i]=PortGeometry.terminal("Terminal "+(i+1),i%2==0?0xc77d48:0x555555,new int[]{x,13,z,x+4,16,z+4},axis,0);
            }
            return terminals;
        }).build());
    }
    @Override public Class<GeneratorElectricalEntity> getBlockEntityClass(){return GeneratorElectricalEntity.class;}
    @Override public BlockEntityType<? extends GeneratorElectricalEntity> getBlockEntityType(){return GeneratorRegistry.ELECTRIC_ENTITY.get();}
    @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand hand,BlockHitResult hit){
        if(!player.getItemInHand(hand).isEmpty())return InteractionResult.PASS;
        if(l instanceof ServerLevel server&&l.getBlockEntity(p) instanceof GeneratorElectricalEntity e){
            if(player.isShiftKeyDown()&&type.equals(EmbeddedGeneratorDevices.RHEOSTAT))e.adjustRheostat(server);
            if(player.isShiftKeyDown()&&type.equals(EmbeddedGeneratorDevices.CARBON))e.adjustTrim(server);
            player.displayClientMessage(Component.literal(e.report(server)),true);
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
    static final class Winding extends GeneratorElectricalBlock {
        static final EnumProperty<Direction.Axis> SERIES_AXIS=EnumProperty.create("series_axis",Direction.Axis.class);
        static final net.minecraft.world.level.block.state.properties.BooleanProperty SERIES=net.minecraft.world.level.block.state.properties.BooleanProperty.create("series");
        Winding(Properties p){super(p,EmbeddedGeneratorDevices.WINDING,false);registerDefaultState(defaultBlockState().setValue(SERIES_AXIS,Direction.Axis.X).setValue(SERIES,false));}
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(SERIES_AXIS,SERIES);}
    }
    static final class Commutator extends GeneratorElectricalBlock implements IRotorAssemblyPart {
        Commutator(Properties p,boolean vertical){super(p,EmbeddedGeneratorDevices.COMMUTATOR,vertical);}
        @Override public boolean canConnect(BlockState s,Direction d){return s.getValue(AXIS)==d.getAxis();}
        @Override public float getInertia(){return .1f;}
    }
}
