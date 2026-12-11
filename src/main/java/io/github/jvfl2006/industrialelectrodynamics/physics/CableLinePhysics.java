package io.github.jvfl2006.industrialelectrodynamics.physics;
/** One lumped pi section for an installed conductor. Approximate electrostatic
 * image-plane geometry; the return height and dielectric are declared estimates,
 * not a measured installation geometry. A pi section is not a traveling-wave line. */
public record CableLinePhysics(double inductanceH,double capacitanceF) {
    public CableLinePhysics{
        if(!Double.isFinite(inductanceH)||inductanceH<=0||!Double.isFinite(capacitanceF)||capacitanceF<=0)throw new IllegalArgumentException("invalid line geometry");
    }
    public static CableLinePhysics forCable(CableProfile profile,double length){
        if(profile==null||profile.legacy()||!Double.isFinite(length)||length<=0)throw new IllegalArgumentException("physical conductor required");
        double radius=Math.sqrt(profile.areaMm2*1e-6/Math.PI),height=profile.insulated?.20:1;
        double ratio=Math.max(1.01,height/radius),log=Math.log(ratio+Math.sqrt(ratio*ratio-1));
        double permittivity=8.8541878128e-12*(profile.insulated?2.3:1);
        return new CableLinePhysics(2e-7*log*length,2*Math.PI*permittivity/log*length);
    }
    public double energy(double i,double va,double vb){
        return .5*inductanceH*i*i+.25*capacitanceF*(va*va+vb*vb);
    }
}
