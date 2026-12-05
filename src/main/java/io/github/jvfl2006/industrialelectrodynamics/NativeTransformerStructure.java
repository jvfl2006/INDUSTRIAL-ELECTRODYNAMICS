package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
/** Original bounded rectangular-core scan, with explicit unloaded-cell refusal. */
final class NativeTransformerStructure {
    record Layout(int width,int height,int primary,int secondary,PersistentGridFootprint footprint){}
    private NativeTransformerStructure(){}
    private static BlockState state(ServerLevel l,BlockPos p){return NativeLoadedWorld.state(l,p);}
    static Layout scan(ServerLevel l,BlockPos master){
        BlockPos start=null;
        for(var dir:Direction.values()){var p=master.relative(dir);var s=state(l,p);if(s==null)return null;if(IndustrialPartBlock.magnetic(s)){if(start!=null)return null;start=p;}}
        if(start==null)return null;
        var ring=new HashSet<BlockPos>();var queue=new ArrayDeque<BlockPos>();ring.add(start);queue.add(start);
        int pc=0,sc=0,minX=start.getX(),maxX=minX,minY=start.getY(),maxY=minY,minZ=start.getZ(),maxZ=minZ;
        while(!queue.isEmpty()){
            var p=queue.removeFirst();var st=state(l,p);if(st==null)return null;int k=IndustrialPartBlock.winding(st);if(k==1)pc++;else if(k==2)sc++;
            minX=Math.min(minX,p.getX());maxX=Math.max(maxX,p.getX());minY=Math.min(minY,p.getY());maxY=Math.max(maxY,p.getY());minZ=Math.min(minZ,p.getZ());maxZ=Math.max(maxZ,p.getZ());
            int neighbors=0;boolean up=false,down=false;
            for(var dir:Direction.values()){
                var q=p.relative(dir);var s=state(l,q);if(s==null)return null;
                if(s.is(LabRegistry.CONTROLLER.get())&&!q.equals(master))return null;
                if(IndustrialPartBlock.magnetic(s)){neighbors++;up|=dir==Direction.UP;down|=dir==Direction.DOWN;if(ring.add(q)){if(ring.size()>124)return null;queue.add(q);}}
            }
            if(neighbors!=2||k!=0&&!(up&&down))return null;
        }
        int w=Math.max(maxX-minX,maxZ-minZ)+1,h=maxY-minY+1;
        if(w<3||h<3||w>32||h>32||maxX!=minX&&maxZ!=minZ||ring.size()!=2*(w+h)-4||pc==0||sc==0)return null;
        for(var p:ring){int u=maxX!=minX?p.getX()-minX:p.getZ()-minZ,y=p.getY()-minY;if(u!=0&&u!=w-1&&y!=0&&y!=h-1)return null;}
        var checked=new HashSet<BlockPos>(ring);for(var q:ring)for(var dir:Direction.values())checked.add(q.relative(dir));for(var dir:Direction.values())checked.add(master.relative(dir));checked.remove(master);
        var cells=new ArrayList<PersistentGridFootprint.Cell>();var root=state(l,master);if(root==null)return null;
        cells.add(PersistentGridFootprint.Cell.expected(master,root.getBlock(),root.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING),-1,-1));
        var ordered=new ArrayList<>(checked);ordered.sort(Comparator.comparingLong(BlockPos::asLong));for(var q:ordered){var st=state(l,q);if(st==null)return null;cells.add(PersistentGridFootprint.Cell.expected(q,st.getBlock(),null,-1,-1));}
        return new Layout(w,h,pc,sc,new PersistentGridFootprint(cells));
    }
}
