package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IedTerminalBoxTest {
    @Test void nativeGeometryRotatesAndOffsetsWithoutMutatingOriginal(){
        var label=Component.literal("A / LINE");
        var own=new IedTerminalBox(label,2.5,3,0,6.5,7,2).withColor(0xc96c4e).withOrigin(4,5,1);
        assertEquals(new Vec3(.25,.3125,.0625),own.getOrigin());
        assertTrue(own.check(own.getOrigin()));
        assertFalse(own.check(new Vec3(-2,-2,-2)));
        for(var axis:Direction.Axis.values())for(int angle:new int[]{0,90,180,270,-90}){
            var moved=own.rotate(axis,angle).offset(.25,1,-.5);
            assertTrue(moved.check(moved.getOrigin()));
            assertEquals(label,moved.getName());assertEquals(0xc96c4e,moved.getColor());
            var restored=moved.offset(-.25,-1,.5).rotate(axis,-angle);
            assertTrue(restored.getOrigin().distanceTo(own.getOrigin())<1e-12);
            var x=restored.getShape().bounds();var y=own.getShape().bounds();
            assertEquals(y.minX,x.minX,1e-12);assertEquals(y.maxX,x.maxX,1e-12);
            assertEquals(y.minY,x.minY,1e-12);assertEquals(y.maxY,x.maxY,1e-12);
            assertEquals(y.minZ,x.minZ,1e-12);assertEquals(y.maxZ,x.maxZ,1e-12);
        }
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
    }
}
