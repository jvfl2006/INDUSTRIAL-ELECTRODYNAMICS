package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.IRotorAssemblyPart;
import io.github.jvfl2006.industrialelectrodynamics.base.IedEntityBlock;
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
class GeneratorElectricalBlock extends IedDeviceBlock implements IedEntityBlock<GeneratorElectricalEntity> {
    static final EnumProperty<Direction.Axis> AXIS=BlockStateProperties.AXIS;
    final String type;
    final boolean vertical;
    GeneratorElectricalBlock(Properties p,String type,boolean vertical){
        super(p);this.type=type;this.vertical=vertical;registerDefaultState(defaultBlockState().setValue(AXIS,vertical?Direction.Axis.Y:Direction.Axis.Z));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(AXIS);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext c){
        var axis=c.getClickedFace().getAxis();
        if(type.equals(EmbeddedGeneratorDevices.RHEOSTAT)||type.equals(EmbeddedGeneratorDevices.CARBON))axis=Direction.Axis.Y;
        if(EmbeddedGeneratorDevices.acOutput(type))return defaultBlockState().setValue(AXIS,c.getClickedFace().getAxis());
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
            if(type.equals(EmbeddedGeneratorDevices.COMMUTATOR)){
                var a=new IedTerminalBox(Component.literal("Armature A"),0,14,6,3,16,9).withColor(0xc77d48);
                var b=new IedTerminalBox(Component.literal("Armature B"),13,14,7,16,16,10).withColor(0x555555);
                if(state.getValue(AXIS)==Direction.Axis.X){a=a.rotateAroundY(90);b=b.rotateAroundY(90);}
                return new IedTerminalBox[]{a,b};
            }
            if(type.equals(EmbeddedGeneratorDevices.RHEOSTAT))return new IedTerminalBox[]{
                new IedTerminalBox(Component.literal("End A"),4,2,0,6,4,1),
                new IedTerminalBox(Component.literal("Wiper"),7,2,0,9,4,1),
                new IedTerminalBox(Component.literal("End B"),10,2,0,12,4,1)};
            if(type.equals(EmbeddedGeneratorDevices.CARBON))return new IedTerminalBox[]{
                new IedTerminalBox(Component.literal("Sense A"),4,1,1,7,3,2),
                new IedTerminalBox(Component.literal("Sense B"),9,1,1,12,3,2),
                new IedTerminalBox(Component.literal("Pile A"),0,13,6,1,15,10),
                new IedTerminalBox(Component.literal("Pile B"),15,13,6,16,15,10)};
            if(type.equals(EmbeddedGeneratorDevices.CONNECTOR))return new IedTerminalBox[]{PortGeometry.terminal(state.getValue(Connector.PORT)==0?"Excitation A":"Excitation B",state.getValue(Connector.PORT)==0?0xc77d48:0x555555,new int[]{5,13,5,11,16,11},state.getValue(Connector.TARGET).getOpposite(),0)};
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
    static final class Connector extends GeneratorElectricalBlock {
        static final net.minecraft.world.level.block.state.properties.DirectionProperty TARGET=BlockStateProperties.FACING;
        static final net.minecraft.world.level.block.state.properties.IntegerProperty PORT=net.minecraft.world.level.block.state.properties.IntegerProperty.create("port",0,3);
        Connector(Properties p){super(p,EmbeddedGeneratorDevices.CONNECTOR,false);registerDefaultState(defaultBlockState().setValue(TARGET,Direction.DOWN).setValue(PORT,0));}
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(TARGET,PORT);}
        @Override public BlockState getStateForPlacement(BlockPlaceContext c){
            var face=c.getClickedFace();var target=c.getClickedPos().relative(face.getOpposite());
            var state=c.getLevel().getBlockState(target);
            if((state.getBlock() instanceof Winding&&state.getValue(Winding.SERIES))||state.getBlock() instanceof io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.winding.IWindingConnectable){
                int port=c.getPlayer()!=null&&c.getPlayer().isShiftKeyDown()?1:0;
                return defaultBlockState().setValue(AXIS,face.getAxis()).setValue(TARGET,face.getOpposite()).setValue(PORT,port);
            }
            if(!(state.getBlock() instanceof GeneratorElectricalBlock other)||other.type.equals(EmbeddedGeneratorDevices.CONNECTOR))return null;
            int best=-1;double distance=Double.POSITIVE_INFINITY;
            for(int i=0;i<other.terminalCount();i++){var terminal=other.nativeTerminal(state,i);if(terminal==null)continue;
                var point=terminal.getOrigin().add(target.getX(),target.getY(),target.getZ());double d=point.distanceToSqr(c.getClickLocation());if(d<distance){distance=d;best=i;}}
            return best<0?null:defaultBlockState().setValue(AXIS,face.getAxis()).setValue(TARGET,face.getOpposite()).setValue(PORT,best);
        }
    }
    static final class Winding extends GeneratorElectricalBlock {
        static final EnumProperty<Direction.Axis> SERIES_AXIS=EnumProperty.create("series_axis",Direction.Axis.class);
        static final net.minecraft.world.level.block.state.properties.IntegerProperty PART=net.minecraft.world.level.block.state.properties.IntegerProperty.create("part",0,2);
        static final net.minecraft.world.level.block.state.properties.BooleanProperty LEFT=net.minecraft.world.level.block.state.properties.BooleanProperty.create("left"), RIGHT=net.minecraft.world.level.block.state.properties.BooleanProperty.create("right");
        static final net.minecraft.world.level.block.state.properties.BooleanProperty SERIES=net.minecraft.world.level.block.state.properties.BooleanProperty.create("series");
        Winding(Properties p){super(p,EmbeddedGeneratorDevices.WINDING,false);registerDefaultState(defaultBlockState().setValue(SERIES_AXIS,Direction.Axis.X).setValue(SERIES,false).setValue(PART,1).setValue(LEFT,false).setValue(RIGHT,false));}
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);b.add(SERIES_AXIS,SERIES,PART,LEFT,RIGHT);}
        private static boolean aligned(BlockState a,BlockState b){
            return b.getBlock() instanceof Winding && b.getValue(SERIES)
                && a.getValue(AXIS)==b.getValue(AXIS) && a.getValue(SERIES_AXIS)==b.getValue(SERIES_AXIS);
        }
        private static boolean casing(BlockState a,BlockState b,Direction side){
            if(aligned(a,b))return true;
            return b.getBlock() instanceof io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.winding.IWindingConnectable h && h.canConnect(b,side.getOpposite());
        }
        // Only visual properties; durable circuit identity and both physical axes are unchanged.
        BlockState visualState(BlockState s,Level l,BlockPos p){
            if(!s.getValue(SERIES))return s;
            var along=s.getValue(SERIES_AXIS);var magnetic=s.getValue(AXIS);
            if(along==magnetic)return s;
            Direction.Axis transverse=java.util.Arrays.stream(Direction.Axis.values()).filter(a->a!=along&&a!=magnetic).findFirst().orElseThrow();
            var n=Direction.fromAxisAndDirection(along,Direction.AxisDirection.NEGATIVE);
            var left=Direction.fromAxisAndDirection(transverse,Direction.AxisDirection.NEGATIVE);
            for(var d:new Direction[]{n,n.getOpposite(),left,left.getOpposite()})if(!l.hasChunkAt(p.relative(d)))return s;
            boolean before=aligned(s,l.getBlockState(p.relative(n))),after=aligned(s,l.getBlockState(p.relative(n.getOpposite())));
            int part=before==after?1:before?2:0;
            return s.setValue(PART,part).setValue(LEFT,casing(s,l.getBlockState(p.relative(left)),left)).setValue(RIGHT,casing(s,l.getBlockState(p.relative(left.getOpposite())),left.getOpposite()));
        }
        @Override public void neighborChanged(BlockState s,Level l,BlockPos p,Block b,BlockPos from,boolean moving){
            super.neighborChanged(s,l,p,b,from,moving);
            if(!l.isClientSide&&l.getBlockState(p).is(this)){
                var now=l.getBlockState(p);var next=visualState(now,l,p);
                if(next!=now)l.setBlock(p,next,Block.UPDATE_CLIENTS);
            }
        }
        // Existing save endpoints remain resolvable/removable, but new direct taps
        // on a modular winding are forbidden. Use two group connectors instead.
        @Override public boolean acceptsNativeCable(BlockState s,NativeCableMaterial m){return !s.getValue(SERIES)&&super.acceptsNativeCable(s,m);}
        @Override public int nativeTerminalIndexAt(BlockState s,net.minecraft.world.phys.Vec3 point){return s.getValue(SERIES)?-1:super.nativeTerminalIndexAt(s,point);}
    }
    static final class AcPickup extends GeneratorElectricalBlock implements IRotorAssemblyPart {
        final boolean industrial;
        AcPickup(Properties p,String type){this(p,type,false);}
        AcPickup(Properties p,String type,boolean industrial){super(p,type,false);this.industrial=industrial;}
        @Override public boolean canConnect(BlockState s,Direction d){return s.getValue(AXIS)==d.getAxis();}
        @Override public float getInertia(){return .1f;}
        @Override void initGeometry(){
            if(industrial){
                // Four solver terminals remain on the master. Real cable pads live on the four
                // dedicated enclosure outlets, never on closely spaced legacy block pads.
                setTerminalCollection(IedTerminalCollection.builder(this).forAllStates(s->new IedTerminalBox[4]).build());
                return;
            }
            setTerminalCollection(IedTerminalCollection.builder(this).forAllStates(s->{
                int n=EmbeddedGeneratorDevices.terminals(type);var terminals=new IedTerminalBox[n];var axis=s.getValue(AXIS);
                for(int j=0;j<n;j++){
                    int x=2+7*(j%2),z=2+7*(j/2);
                    var label=type.equals(EmbeddedGeneratorDevices.AC_SINGLE)?(j==0?"L1":"L2"):j==3?"N":String.valueOf((char)('A'+j));
                    var t=new IedTerminalBox(Component.literal(label),x,13,z,x+4,16,z+4).withColor(new int[]{0xc77d48,0xd0b14d,0x9a4f4f,0x82959d}[j]);
                    terminals[j]=axis==Direction.Axis.X?t.rotateAroundY(90):axis==Direction.Axis.Y?t.rotateAroundX(90):t;
                }return terminals;
            }).build());
        }
        @Override public InteractionResult use(BlockState s,Level l,BlockPos p,Player player,InteractionHand hand,BlockHitResult hit){
            if(!player.getItemInHand(hand).isEmpty())return InteractionResult.PASS;
            if(player instanceof net.minecraft.server.level.ServerPlayer sp)LabNetwork.open(sp,p);
            return InteractionResult.sidedSuccess(l.isClientSide);
        }
    }
    /** External industrial bushing, a real connector linked to one immutable core phase.
     * Fixed layout: at master Y+1, lateral offsets -2,-1,+1,+2 for A,B,C,N.
     * No phantom power source or independent winding is created.
     */
    static final class IndustrialTerminal extends GeneratorElectricalBlock {
        static final int[] LATERAL={-2,-1,1,2};
        final int port;
        IndustrialTerminal(Properties p,int port){super(p,EmbeddedGeneratorDevices.CONNECTOR,false);
            if(port<0||port>3)throw new IllegalArgumentException("industrial port");
            this.port=port;
        }
        static BlockPos position(BlockPos master,Direction.Axis axis,int port){
            if(port<0||port>3)throw new IllegalArgumentException("industrial port");
            Direction side=axis==Direction.Axis.X?Direction.SOUTH:Direction.EAST;
            return master.above().relative(side,LATERAL[port]);
        }
        static BlockPos masterPosition(BlockPos terminal,Direction.Axis axis,int port){
            Direction side=axis==Direction.Axis.X?Direction.SOUTH:Direction.EAST;
            return terminal.below().relative(side,-LATERAL[port]);
        }
        private boolean matches(Level world,BlockPos pos,Direction.Axis axis){
            BlockPos master=masterPosition(pos,axis,port);
            if(!world.hasChunkAt(master))return false;
            BlockState target=world.getBlockState(master);
            return target.getBlock() instanceof AcPickup pickup&&pickup.industrial
                &&target.getValue(AXIS)==axis;
        }
        @Override public BlockState getStateForPlacement(BlockPlaceContext context){
            BlockPos pos=context.getClickedPos();
            for(Direction.Axis axis:new Direction.Axis[]{Direction.Axis.Z,Direction.Axis.X,Direction.Axis.Y})
                if(matches(context.getLevel(),pos,axis))return defaultBlockState().setValue(AXIS,axis);
            return null;
        }
        @Override void initGeometry(){
            setTerminalCollection(IedTerminalCollection.builder(this).forAllStates(s->new IedTerminalBox[]{
                new IedTerminalBox(Component.literal(port==3?"N":"Phase "+(char)('A'+port)),4,12,4,12,16,12)
                    .withColor(new int[]{0xc77d48,0xd0b14d,0x9a4f4f,0x82959d}[port]),
                null // Internal connector port; only topology owns the master-facing contact.
            }).build());
        }
        @Override public InteractionResult use(BlockState state,Level world,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
            if(!player.getItemInHand(hand).isEmpty())return InteractionResult.PASS;
            if(world instanceof ServerLevel server) {
                BlockPos master=masterPosition(pos,state.getValue(AXIS),port);
                if(server.getBlockState(master).getBlock() instanceof AcPickup pickup&&pickup.industrial)
                    if(player instanceof net.minecraft.server.level.ServerPlayer sp)LabNetwork.open(sp,master);
            }
            return InteractionResult.sidedSuccess(world.isClientSide);
        }
    }
    static final class Commutator extends GeneratorElectricalBlock implements IRotorAssemblyPart {
        Commutator(Properties p,boolean vertical){super(p,EmbeddedGeneratorDevices.COMMUTATOR,vertical);}
        @Override public boolean canConnect(BlockState s,Direction d){return s.getValue(AXIS)==d.getAxis();}
        @Override public float getInertia(){return .1f;}
    }
}
