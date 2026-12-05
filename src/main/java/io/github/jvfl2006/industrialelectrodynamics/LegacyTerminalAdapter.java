package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.network.chat.Component;
import net.createmod.catnip.math.VoxelShaper;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import org.patryk3211.powergrid.electricity.base.terminals.BlockStateTerminalCollection;
import java.util.function.UnaryOperator;

/** The legacy terminal collection receives a delegate, not an independent copy
 * of the geometry. All position and rotation math belongs to IED. */
final class LegacyTerminalAdapter extends TerminalBoundingBox {
    private final IedTerminalBox box;
    private LegacyTerminalAdapter(IedTerminalBox box){
        super(box.getName(),0,0,0,1,1,1);this.box=box;
    }
    static TerminalBoundingBox single(IedTerminalBox box){return box==null?null:new LegacyTerminalAdapter(box);}
    static TerminalBoundingBox[] wrap(IedTerminalBox[] boxes){
        var result=new TerminalBoundingBox[boxes.length];
        for(int i=0;i<boxes.length;i++)if(boxes[i]!=null)result[i]=new LegacyTerminalAdapter(boxes[i]);
        return result;
    }
    static TerminalBoundingBox[] each(IedTerminalBox[] boxes,UnaryOperator<IedTerminalBox> transform){
        var result=new IedTerminalBox[boxes.length];
        for(int i=0;i<boxes.length;i++)if(boxes[i]!=null)result[i]=transform.apply(boxes[i]);
        return wrap(result);
    }
    static BlockStateTerminalCollection horizontal(Block block,IedTerminalBox[] boxes,VoxelShape northShape){
        var shaper=VoxelShaper.forHorizontal(northShape,Direction.NORTH);
        return BlockStateTerminalCollection.builder(block)
            .forAllStates(s->each(boxes,t->switch(s.getValue(BlockStateProperties.HORIZONTAL_FACING)){
                case NORTH->t;case EAST->t.rotateAroundY(90);case SOUTH->t.rotateAroundY(180);
                case WEST->t.rotateAroundY(-90);default->throw new IllegalStateException();
            })).withShapeMapper(s->shaper.get(s.getValue(BlockStateProperties.HORIZONTAL_FACING))).build();
    }
    @Override public VoxelShape getShape(){return box.getShape();}
    @Override public boolean check(Vec3 p){return box.check(p);}
    @Override public Vec3 getOrigin(){return box.getOrigin();}
    @Override public Component getName(){return box.getName();}
    @Override public AABB getOutline(){return box.getOutline();}
    @Override public int getColor(){return box.getColor();}
    @Override public TerminalBoundingBox offset(Vec3 p){return new LegacyTerminalAdapter(box.offset(p));}
    @Override public TerminalBoundingBox offset(double x,double y,double z){return new LegacyTerminalAdapter(box.offset(x,y,z));}
    @Override public TerminalBoundingBox rotateAroundX(Rotation r){return new LegacyTerminalAdapter(box.rotateAroundX(r));}
    @Override public TerminalBoundingBox rotateAroundY(Rotation r){return new LegacyTerminalAdapter(box.rotateAroundY(r));}
    @Override public TerminalBoundingBox rotateAroundZ(Rotation r){return new LegacyTerminalAdapter(box.rotateAroundZ(r));}
    @Override public TerminalBoundingBox rotateAroundX(int a){return new LegacyTerminalAdapter(box.rotateAroundX(a));}
    @Override public TerminalBoundingBox rotateAroundY(int a){return new LegacyTerminalAdapter(box.rotateAroundY(a));}
    @Override public TerminalBoundingBox rotateAroundZ(int a){return new LegacyTerminalAdapter(box.rotateAroundZ(a));}
    @Override public TerminalBoundingBox rotate(Direction.Axis axis,Rotation r){return new LegacyTerminalAdapter(box.rotate(axis,r));}
    @Override public TerminalBoundingBox rotate(Direction.Axis axis,int a){return new LegacyTerminalAdapter(box.rotate(axis,a));}
    @Override public TerminalBoundingBox withOrigin(Vec3 origin){box.withOrigin(origin);return this;}
    @Override public TerminalBoundingBox withOrigin(double x,double y,double z){box.withOrigin(x,y,z);return this;}
    @Override public TerminalBoundingBox withColor(int color){box.withColor(color);return this;}
}
