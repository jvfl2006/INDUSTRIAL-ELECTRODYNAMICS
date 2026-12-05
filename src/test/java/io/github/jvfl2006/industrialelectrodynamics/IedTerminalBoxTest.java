package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
import static org.junit.jupiter.api.Assertions.*;

class IedTerminalBoxTest {
    private static void parity(IedTerminalBox own,TerminalBoundingBox old){
        assertEquals(old.getOrigin(),own.getOrigin());
        assertEquals(old.getOutline(),own.getOutline());
        assertEquals(old.getShape().bounds(),own.getShape().bounds());
        assertEquals(old.getColor(),own.getColor());
        assertEquals(old.getName(),own.getName());
        var a=old.getOutline();
        for(var p:new Vec3[]{old.getOrigin(),new Vec3(a.minX,a.minY,a.minZ),
            new Vec3(a.maxX,a.maxY,a.maxZ),new Vec3(-2,-2,-2)})
            assertEquals(old.check(p),own.check(p));
    }
    @Test void terminalGeometryMatchesPinnedBackend(){
        var label=Component.literal("A / LINE");
        var own=new IedTerminalBox(label,2.5,3,0,6.5,7,2).withColor(0xc96c4e).withOrigin(4,5,1);
        var old=new TerminalBoundingBox(label,2.5,3,0,6.5,7,2).withColor(0xc96c4e).withOrigin(4,5,1);
        parity(own,old);
        for(var axis:Direction.Axis.values())for(int angle:new int[]{0,90,180,270,-90}){
            var a=own.rotate(axis,angle).offset(.25,1,-.5);
            var b=old.rotate(axis,angle).offset(.25,1,-.5);
            parity(a,b);
            parity(a,LegacyTerminalAdapter.wrap(new IedTerminalBox[]{a})[0]);
        }
        assertNull(LegacyTerminalAdapter.wrap(new IedTerminalBox[]{null})[0]);
    }
    @Test void nativeCollectionPreservesAbsentPortsAndOrdering(){
        var a=new IedTerminalBox(Component.literal("A"),1,2,3,4,5,6);
        var b=new IedTerminalBox(Component.literal("B"),9,10,11,12,13,14);
        var input=new IedTerminalBox[]{a,null,b};
        var rotated=IedTerminalCollection.each(input,p->p.rotateAroundY(90));
        assertEquals(3,rotated.length);
        assertNull(rotated[1]);
        assertEquals(a.rotateAroundY(90).getOrigin(),rotated[0].getOrigin());
        assertEquals(b.rotateAroundY(90).getOrigin(),rotated[2].getOrigin());
        assertSame(a,input[0]);assertSame(b,input[2]);
        assertEquals(a.getOrigin(),LegacyTerminalAdapter.single(a).getOrigin());
        assertNull(LegacyTerminalAdapter.single(null));
    }
}
