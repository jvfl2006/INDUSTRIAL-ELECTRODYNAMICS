package io.github.jvfl2006.industrialelectrodynamics.visual;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.lang.reflect.Proxy;
import java.util.*;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CableMeshParityTest {
    // Capture the real emitted calls, including transformed coordinates, UV,
    // color, light, normals and winding order. No OpenGL context is required.
    private static VertexConsumer recorder(List<List<Object>> calls){
        return (VertexConsumer)Proxy.newProxyInstance(VertexConsumer.class.getClassLoader(),new Class<?>[]{VertexConsumer.class},
            (proxy,method,args)->{
                var event=new ArrayList<Object>();event.add(method.getName());
                if(args!=null)for(var a:args)event.add(a);
                calls.add(event);
                if(method.getReturnType()==VertexConsumer.class)return proxy;
                if(method.getReturnType()==void.class)return null;
                throw new AssertionError("unexpected vertex call "+method);
            });
    }
    @Test void emittedMeshMatchesPinnedLegacyRenderer(){
        var pose=new PoseStack();pose.translate(.25,1,-.5);
        for(boolean simple:new boolean[]{false,true})for(int color:new int[]{-1,0xffc08040})for(Vec3 end:List.of(new Vec3(5,0,0),new Vec3(4,3,2),new Vec3(0,5,0))){
            var a=new ArrayList<List<Object>>();var b=new ArrayList<List<Object>>();
            var c1=new Vec3(.02,0,.02);var c2=new Vec3(-.02,.02,0);
            org.patryk3211.powergrid.electricity.wire.HangingWireRenderer.renderSegment(pose,recorder(a),0,0,0,end.x,end.y,end.z,c1,c2,15728880,color,.035f,.25f,.8f,1.2f,simple);
            CableMeshRenderer.renderSegment(pose,recorder(b),0,0,0,end.x,end.y,end.z,c1,c2,15728880,color,.035f,.25f,.8f,1.2f,simple);
            assertEquals(a,b);
            assertEquals(simple?8:24,b.stream().filter(e->e.get(0).equals("endVertex")).count());
        }
    }
}
