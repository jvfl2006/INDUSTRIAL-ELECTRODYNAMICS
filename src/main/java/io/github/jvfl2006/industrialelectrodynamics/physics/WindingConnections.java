package io.github.jvfl2006.industrialelectrodynamics.physics;

/** Terminal assignment of a passive winding connection board.
 * 0..2 = U1/V1/W1 (line A/B/C), 3 = N, 4..6 = U2/V2/W2.
 * Delta has no N: winding ends are 3..5. External windings connect matching starts and ends.
 * Fixed boards avoid live star/delta switching and accidental shorts.
 */
public final class WindingConnections {
    private WindingConnections(){}
    public static final double LINK_R=.0005;
    public static int destination(boolean delta,int winding){
        if(winding<0||winding>2)throw new IllegalArgumentException("Winding index");
        return delta?(winding+1)%3:3;
    }
}
