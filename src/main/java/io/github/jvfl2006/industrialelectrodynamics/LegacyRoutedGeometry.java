package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import net.minecraft.world.phys.Vec3;
import io.github.jvfl2006.industrialelectrodynamics.visual.CableVisual;
import org.patryk3211.powergrid.electricity.wire.BlockWireEntity;
/** Legacy decoder only. Preserve the exact 1/16-block path, never infer a
 * hanging catenary from the endpoints of a routed wire. */
public final class LegacyRoutedGeometry {
    private LegacyRoutedGeometry(){}
    public static CableVisual capture(BlockWireEntity wire){
        var entry=wire.getWireEntry();if(entry==null||wire.segments.isEmpty()||wire.segments.size()>4095)return null;
        var points=new ArrayList<Vec3>();var position=wire.position();points.add(position);
        for(var part:wire.segments){if(part.gridLength<=0)return null;position=position.add(part.vector());points.add(position);}
        try{return new CableVisual(wire.getUUID(),points.get(0),points.get(points.size()-1),entry.horizontalCoefficient(),entry.verticalCoefficient(),(float)entry.wireThickness(),entry.texture(),wire.getColor()|0xff000000,points);}
        catch(IllegalArgumentException ex){return null;}
    }
}
