package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;

import java.util.List;

/** Shared game-space anchors for future structure, collision and mesh producers.
 * Local coordinates are metres/blocks, not manufacturing dimensions. */
public final class LeviathanGeometry {
    private LeviathanGeometry(){}
    public static final int LENGTH=43, WIDTH=11, HEIGHT=11;
    public static final double AXIS_Y=5.5,AXIS_Z=5.5;
    public record Body(String id,double from,double to,double radius,boolean doubleFlow){
        public double center(){return (from+to)*.5;}
    }
    public static final List<Body> BODIES=List.of(new Body("HP/IP",3,11,2.6,false),
        new Body("LP-A",13,21,4.1,true),new Body("LP-B",23,31,4.1,true),new Body("LP-C",33,41,4.1,true));
    public static final List<Double> BEARINGS=List.of(1.5,12.0,22.0,32.0,42.0);
    public record Point(double x,double y,double z){}
    public static Point rotate(Point p,int quarterTurns){
        return switch(Math.floorMod(quarterTurns,4)){
            case 0 -> p;
            case 1 -> new Point(WIDTH-p.z(),p.y(),p.x());
            case 2 -> new Point(LENGTH-p.x(),p.y(),WIDTH-p.z());
            default -> new Point(p.z(),p.y(),LENGTH-p.x());
        };
    }
    public static Point shaftStart(){return new Point(0,AXIS_Y,AXIS_Z);}
    public static Point shaftEnd(){return new Point(LENGTH,AXIS_Y,AXIS_Z);}
    public static Point inlet(){return new Point(5,10,AXIS_Z);}
    public static Point exhaust(Body body){return new Point(body.center(),1,AXIS_Z);}
}
