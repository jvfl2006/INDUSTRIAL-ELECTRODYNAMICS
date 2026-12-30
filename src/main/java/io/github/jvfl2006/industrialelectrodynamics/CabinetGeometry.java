package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
/** Shared terminal positions and collision shapes from the original equipment. */
final class CabinetGeometry {
    private CabinetGeometry(){}
 static void initialize(IedDeviceBlock block,PhaseKind kind){
   var shape=Block.box(0,0,0,16,12,16);
   IedTerminalBox[] t=new IedTerminalBox[kind.count];int[] color={0xbd6650,0xd7b958,0x6f96c3,0x999a8c};String[] phases={"A","B","C","N"};
   for(int j=0;j<t.length;j++){int x=2+4*(j%4),z=j<4?3:13;
     if(kind.board()){boolean delta=kind==PhaseKind.DELTA;String[] names=delta?new String[]{"A / U1","B / V1","C / W1","U2","V2","W2"}:new String[]{"A / U1","B / V1","C / W1","N","U2","V2","W2"};if(delta){x=2+4*(j%3);z=j<3?3:13;}t[j]=new IedTerminalBox(Component.literal(names[j]),x-1.5,12,z-1.5,x+1.5,16,z+1.5).withColor(color[delta?j%3:j%4]);shape=net.minecraft.world.phys.shapes.Shapes.or(shape,Block.box(x-1.5,12,z-1.5,x+1.5,16,z+1.5));continue;}
     t[j]=new IedTerminalBox(Component.literal((kind==PhaseKind.SOURCE?"":j<4?"IN ":"OUT ")+phases[j%4]),x-1.5,12,z-1.5,x+1.5,16,z+1.5).withColor(color[j%4]);}
   var large=new IedTerminalBox[t.length];
        for(int j=0;j<large.length;j++){
            int cols=Math.min(4,large.length>4?(large.length+1)/2:large.length);
            int column=j%cols,row=j/cols;
            double xx=cols==4?2+4*column:cols==3?3+5*column:4+8*column;
            double yy=row==0?12:5;
            var label=t[j].getName();
            large[j]=new IedTerminalBox(label,xx-1.5,yy-1.8,0,xx+1.5,yy+1.8,3).withColor(new int[]{0xbd6650,0xd7b958,0x6f96c3,0x999a8c}[column]);
        }
        var legacyShape=io.github.jvfl2006.industrialelectrodynamics.base.IedVoxelShaper.forHorizontal(shape,net.minecraft.core.Direction.NORTH);
        var largeShape=io.github.jvfl2006.industrialelectrodynamics.base.IedVoxelShaper.forHorizontal(Block.box(0,0,3,16,16,16),net.minecraft.core.Direction.NORTH);
        block.setTerminalCollection(IedTerminalCollection.builder(block)
            .forAllStatesExcept(state->IedTerminalCollection.each(state.getValue(CabinetAssembly.LARGE)?large:t,terminal->switch(state.getValue(HORIZONTAL_FACING)){
                case NORTH->terminal;case EAST->terminal.rotateAroundY(90);case SOUTH->terminal.rotateAroundY(180);case WEST->terminal.rotateAroundY(-90);default->throw new IllegalStateException();
            }),EquipmentMotionProperties.MOTION)
            .withShapeMapper(state->(state.getValue(CabinetAssembly.LARGE)?largeShape:legacyShape).get(state.getValue(HORIZONTAL_FACING))).build());
 }
    static void initialize(IedDeviceBlock block,ConverterKind kind){
        if(kind.advanced()){
            var t=new IedTerminalBox[kind.terminals()];var shape=Block.box(0,0,3,16,16,16);
            for(int j=0;j<t.length;j++){
                boolean input=j<kind.inputCount();int index=input?j:j-kind.inputCount(),count=input?kind.inputCount():kind.outputCount();
                double x=count==6?1.5+2.6*index:count==4?2+4*index:count==3?3+5*index:5+6*index,y=input?11:4,half=count==6?1.15:1.5;
                boolean dc=input?kind.mode==ConverterKind.Mode.INVERT:kind.mode==ConverterKind.Mode.RECTIFY;
                String label=(input?"IN ":"OUT ")+(dc?index==0?"DC +":"DC -":count==6?"SEC "+(1+index/3)+" "+(char)('A'+index%3):index==3?"N":count==2?"AC "+(index+1):"AC "+(char)('A'+index));
                t[j]=new IedTerminalBox(Component.literal(label),x-half,y-2,0,x+half,y+2,3).withColor(new int[]{0xbd6650,0xd7b958,0x6f96c3,0x999a8c}[count==6?index%3:index]);
                shape=Shapes.or(shape,Block.box(x-half,y-2,0,x+half,y+2,3));
            }
            block.setTerminalCollection(IedHorizontalDeviceBlock.horizontalNorthTerminals(block,t,shape));return;
        }
        var t=new IedTerminalBox[kind.terminals()];
        var shape=Block.box(0,0,3,16,16,16);
        int[] colors={0xbd6650,0xd7b958,0x6f96c3,0x999a8c};
        for(int j=0;j<kind.ac;j++){
            int x=kind.ac==4?2+4*j:3+5*j;
            t[j]=new IedTerminalBox(Component.literal(kind.ac==2?"AC "+(j+1):j==3?"N":"AC "+(char)('A'+j)),x-1.5,9,0,x+1.5,13,3).withColor(colors[j]);
            shape=Shapes.or(shape,Block.box(x-1.5,9,0,x+1.5,13,3));
        }
        t[kind.ac]=new IedTerminalBox(Component.literal("DC +"),3,2,0,7,6,3).withColor(0xc54e43);
        t[kind.ac+1]=new IedTerminalBox(Component.literal("DC -"),9,2,0,13,6,3).withColor(0x567eaf);
        shape=Shapes.or(shape,Block.box(3,2,0,7,6,3),Block.box(9,2,0,13,6,3));
        block.setTerminalCollection(IedHorizontalDeviceBlock.horizontalNorthTerminals(block,t,shape));
    }
    static void initialize(IedDeviceBlock block,ProtectionKind kind){
        var terminals=new IedTerminalBox[kind.terminals()];var shape=Block.box(0,0,0,16,12,16);
        int[] colors={0xbd6650,0xd7b958,0x6f96c3,0x999a8c};
        for(int j=0;j<terminals.length;j++){
            int pole=kind.surge()?j:j%kind.poles;
            int x=kind.surge()?4+8*j:kind.x(pole),z=kind.surge()?8:j<kind.poles?3:13;
            String label=kind.surge()?(j==0?"SURGE A":"SURGE B"):(j<kind.poles?"LINE ":"LOAD ")+(kind.poles==2?(pole==0?"L / A":"N / B"):pole==3?"N":String.valueOf((char)('A'+pole)));
            terminals[j]=new IedTerminalBox(Component.literal(label),x-1.5,12,z-1.5,x+1.5,16,z+1.5).withColor(colors[kind.poles==2&&pole==1?3:pole]);
            shape=Shapes.or(shape,Block.box(x-1.5,12,z-1.5,x+1.5,16,z+1.5));
        }
        var large=new IedTerminalBox[terminals.length];
        for(int j=0;j<large.length;j++){
            int cols=large.length>4?large.length/2:large.length;
            int column=j%cols,row=j/cols;
            double xx=cols==4?2+4*column:cols==3?3+5*column:4+8*column;
            double yy=row==0?12:5;
            var label=terminals[j].getName();
            large[j]=new IedTerminalBox(label,xx-1.5,yy-1.8,0,xx+1.5,yy+1.8,3).withColor(new int[]{0xbd6650,0xd7b958,0x6f96c3,0x999a8c}[column]);
        }
        var legacyShape=io.github.jvfl2006.industrialelectrodynamics.base.IedVoxelShaper.forHorizontal(shape,net.minecraft.core.Direction.NORTH);
        var largeShape=io.github.jvfl2006.industrialelectrodynamics.base.IedVoxelShaper.forHorizontal(
            kind==ProtectionKind.SYNC?Block.box(0,0,0,16,16,16):Block.box(0,0,3,16,16,16),net.minecraft.core.Direction.NORTH);
        block.setTerminalCollection(IedTerminalCollection.builder(block)
            .forAllStatesExcept(state->{
                var facing=state.getValue(HORIZONTAL_FACING);
                if(kind==ProtectionKind.SYNC&&state.getValue(CabinetAssembly.LARGE)){
                    var syncBoxes=new IedTerminalBox[6];
                    for(int j=0;j<6;j++)syncBoxes[j]=syncBushingCanonicalTerminal(j,facing);
                    return IedTerminalCollection.each(syncBoxes,t->t);
                }
                return IedTerminalCollection.each(state.getValue(CabinetAssembly.LARGE)?large:terminals,terminal->switch(facing){
                    case NORTH->terminal;case EAST->terminal.rotateAroundY(90);case SOUTH->terminal.rotateAroundY(180);case WEST->terminal.rotateAroundY(-90);default->throw new IllegalStateException();
                });
            },EquipmentMotionProperties.MOTION,EquipmentMotionProperties.TRIPPED)
            .withShapeMapper(state->(state.getValue(CabinetAssembly.LARGE)?largeShape:legacyShape).get(state.getValue(HORIZONTAL_FACING))).build());
    }

    static int syncBushingCellIndex(int index){
        int col=(index%3)*2; // 0=A (x=0), 1=B (x=2), 2=C (x=4) across 5-wide structure
        int z=index<3?2:0; // 0..2 GEN (back z=2), 3..5 BUS (front z=0)
        return 3*(CabinetLayout.SYNC.width*CabinetLayout.SYNC.depth)+z*CabinetLayout.SYNC.width+col;
    }

    static IedTerminalBox syncBushingLocalTerminal(int index,net.minecraft.core.Direction facing){
        int col=index%3;
        boolean gen=index<3;
        String label=(gen?"GEN ":"BUS ")+(char)('A'+col);
        int color=new int[]{0xbd6650,0xd7b958,0x6f96c3}[col];
        double zMin=gen?2.5:8.5,zMax=gen?7.5:13.5;
        var base=new IedTerminalBox(Component.literal(label),5.5,11.5,zMin,10.5,16.0,zMax).withColor(color);
        return switch(facing){
            case NORTH->base;
            case EAST->base.rotateAroundY(90);
            case SOUTH->base.rotateAroundY(180);
            case WEST->base.rotateAroundY(-90);
            default->base;
        };
    }

    static IedTerminalBox syncBushingCanonicalTerminal(int index,net.minecraft.core.Direction facing){
        var local=syncBushingLocalTerminal(index,facing);
        var cell=CabinetAssembly.cell(net.minecraft.core.BlockPos.ZERO,facing,CabinetLayout.SYNC,syncBushingCellIndex(index));
        return local.offset(cell.getX(),cell.getY(),cell.getZ());
    }
}
